package de.mm20.launcher2.badges

import android.content.Context
import de.mm20.launcher2.badges.providers.AppShortcutBadgeProvider
import de.mm20.launcher2.badges.providers.BadgeProvider
import de.mm20.launcher2.badges.providers.CloudBadgeProvider
import de.mm20.launcher2.badges.providers.HiddenItemBadgeProvider
import de.mm20.launcher2.badges.providers.NotificationBadgeProvider
import de.mm20.launcher2.badges.providers.PluginBadgeProvider
import de.mm20.launcher2.badges.providers.SuspendedAppsBadgeProvider
import de.mm20.launcher2.badges.providers.ProfileBadgeProvider
import de.mm20.launcher2.preferences.ui.BadgeSettings
import de.mm20.launcher2.search.AppShortcut
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.search.File
import de.mm20.launcher2.search.SavableSearchable
import de.mm20.launcher2.search.Searchable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

interface BadgeService {
    fun getBadge(searchable: Searchable): Flow<Badge?>
}

internal class BadgeServiceImpl(
    private val context: Context,
    private val settings: BadgeSettings,
) : BadgeService, KoinComponent {

    private val scope = CoroutineScope(Job() + Dispatchers.Default)
    private val badgeProviders = MutableStateFlow<List<BadgeProvider>>(emptyList())

    init {
        scope.launch {
            settings.distinctUntilChanged().collectLatest {
                val providers = mutableListOf<BadgeProvider>()
                providers += ProfileBadgeProvider()
                providers += HiddenItemBadgeProvider()
                if (it.notifications) {
                    providers += NotificationBadgeProvider()
                }
                if (it.cloudFiles) {
                    providers += CloudBadgeProvider(context)
                }
                if (it.shortcuts) {
                    providers += AppShortcutBadgeProvider(context)
                }
                if (it.suspendedApps) {
                    providers += SuspendedAppsBadgeProvider()
                }
                if (it.plugins) {
                    providers += PluginBadgeProvider(context)
                }
                badgeProviders.value = providers
            }
        }
    }

    override fun getBadge(searchable: Searchable): Flow<Badge?> {
        return badgeProviders.flatMapLatest { providers ->
            if (providers.isEmpty()) return@flatMapLatest flowOf(null)
            val applicable = providers.filter { provider ->
                when (provider) {
                    is NotificationBadgeProvider -> searchable is Application
                    is SuspendedAppsBadgeProvider -> searchable is Application && searchable.isSuspended
                    is CloudBadgeProvider -> searchable is File && searchable.providerIconRes != null
                    is AppShortcutBadgeProvider -> searchable is AppShortcut
                    is ProfileBadgeProvider -> searchable is Application || searchable is AppShortcut
                    is HiddenItemBadgeProvider -> searchable is SavableSearchable
                    is PluginBadgeProvider -> searchable is SavableSearchable && searchable !is Application && searchable !is AppShortcut
                    else -> true
                }
            }
            if (applicable.isEmpty()) return@flatMapLatest flowOf(null)
            if (applicable.size == 1) {
                return@flatMapLatest applicable[0].getBadge(searchable).distinctUntilChanged()
            }
            combine(applicable.map { it.getBadge(searchable) }) { it.filterNotNull() }
                .map { it.combine() }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
        }
    }

}