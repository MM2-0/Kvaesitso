package de.mm20.launcher2.badges.providers

import de.mm20.launcher2.badges.Badge
import de.mm20.launcher2.badges.MutableBadge
import de.mm20.launcher2.notifications.NotificationRepository
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.search.Searchable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class NotificationBadgeProvider : BadgeProvider, KoinComponent {
    private val notificationRepository: NotificationRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val badgesByPackage: Flow<Map<String, Badge>> = notificationRepository.notifications
        .map { notifications ->
            if (notifications.isEmpty()) {
                emptyMap()
            } else {
                val grouped = HashMap<String, MutableList<de.mm20.launcher2.notifications.Notification>>()
                for (n in notifications) {
                    if (n.canShowBadge) {
                        grouped.getOrPut(n.packageName) { mutableListOf() }.add(n)
                    }
                }
                if (grouped.isEmpty()) {
                    emptyMap()
                } else {
                    val result = HashMap<String, Badge>(grouped.size * 2)
                    for ((pkg, list) in grouped) {
                        var totalNumber = 0
                        var progressSum = 0.0
                        var progressCount = 0
                        for (n in list) {
                            if (!n.isGroupSummary) totalNumber += n.number
                            val p = n.progress
                            val pm = n.progressMax
                            if (p != null && pm != null && pm != 0) {
                                progressSum += p.toDouble() / pm.toDouble()
                                progressCount++
                            }
                        }
                        result[pkg] = MutableBadge(
                            number = totalNumber,
                            progress = if (progressCount > 0) (progressSum / progressCount).toFloat() else null,
                        )
                    }
                    result
                }
            }
        }
        .shareIn(scope, SharingStarted.WhileSubscribed(5000), replay = 1)

    override fun getBadge(searchable: Searchable): Flow<Badge?> {
        if (searchable !is Application) return flowOf(null)
        val packageName = searchable.componentName.packageName
        return badgesByPackage.map { it[packageName] }.distinctUntilChanged()
    }
}
