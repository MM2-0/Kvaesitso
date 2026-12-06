package de.mm20.launcher2.applications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import de.mm20.launcher2.events.PackageAddedEvent
import de.mm20.launcher2.events.PackageChangedEvent
import de.mm20.launcher2.events.PackageRemovedEvent
import de.mm20.launcher2.events.PackagesAvailableEvent
import de.mm20.launcher2.events.PackagesSuspendedEvent
import de.mm20.launcher2.events.PackagesUnavailableEvent
import de.mm20.launcher2.events.PackagesUnsuspendedEvent
import de.mm20.launcher2.events.ShortcutsChangedEvent
import de.mm20.launcher2.events.SystemEventBus
import de.mm20.launcher2.profiles.Profile
import de.mm20.launcher2.profiles.ProfileManager
import de.mm20.launcher2.search.Application
import de.mm20.launcher2.search.ResultScore
import de.mm20.launcher2.search.SearchableRepository
import de.mm20.launcher2.search.StringNormalizer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface AppRepository : SearchableRepository<Application> {
    fun findOne(
        packageName: String,
        user: UserHandle,
    ): Flow<Application?>

    fun findMany(): Flow<ImmutableList<Application>>
}

internal class AppRepositoryImpl(
    private val context: Context,
    private val profileManager: ProfileManager,
    private val systemEventBus: SystemEventBus,
    private val stringNormalizer: StringNormalizer,
) : AppRepository {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    private val installedApps = MutableStateFlow<List<LauncherApp>>(emptyList())

    private val profiles = profileManager.unlockedProfiles

    private val mutex = Mutex()

    init {
        scope.launch {
            systemEventBus.events.collect { event ->
                when(event) {
                    is PackageAddedEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            apps.addAll(getApplications(event.packageName, event.user))
                            installedApps.value = apps
                        }
                    }
                    is PackageChangedEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            apps.removeAll { event.packageName == it.componentName.packageName && it.user == event.user }
                            apps.addAll(getApplications(event.packageName, event.user))
                            installedApps.value = apps
                        }
                    }
                    is PackageRemovedEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            apps.removeAll { event.packageName == it.componentName.packageName && it.user == event.user }
                            installedApps.value = apps

                        }
                    }
                    is PackagesAvailableEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            for (packageName in event.packageNames) {
                                apps.addAll(getApplications(packageName, event.user))
                            }
                            installedApps.value = apps
                        }
                    }
                    is PackagesUnavailableEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            apps.removeAll { event.packageNames.contains(it.componentName.packageName) && it.user == event.user }
                            installedApps.value = apps
                        }
                    }
                    is ShortcutsChangedEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            apps.removeAll { event.packageName == it.componentName.packageName && it.user == event.user }
                            apps.addAll(getApplications(event.packageName, event.user))
                            installedApps.value = apps
                        }
                    }
                    is PackagesSuspendedEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            apps.replaceAll {
                                if (event.packageNames.contains(it.componentName.packageName) && it.user == event.user) {
                                    it.copy(isSuspended = true)
                                } else {
                                    it
                                }
                            }
                            installedApps.value = apps
                        }
                    }
                    is PackagesUnsuspendedEvent -> {
                        mutex.withLock {
                            val apps = installedApps.value.toMutableList()
                            apps.replaceAll {
                                if (event.packageNames.contains(it.componentName.packageName) && it.user == event.user) {
                                    it.copy(isSuspended = false)
                                } else {
                                    it
                                }
                            }
                            installedApps.value = apps
                        }
                    }
                    else -> {}
                }
            }
        }

        scope.launch {
            profiles.runningFold<List<Profile>, Pair<List<Profile>?, List<Profile>?>>(null to null) { acc, value ->
                acc.second to value
            }.collectLatest { (prev, curr) ->
                if (curr == null) return@collectLatest
                if (prev == null) {
                    curr.forEach { addProfile(it) }
                } else {
                    val added = curr - prev
                    val removed = prev - curr
                    added.forEach { addProfile(it) }
                    removed.forEach { removeProfile(it) }
                }
            }
        }
    }

    private suspend fun addProfile(profile: Profile) {
        mutex.withLock {
            val apps = installedApps.value.toMutableList()
            apps.addAll(getApplications(null, profile.userHandle))
            installedApps.value = apps
        }
    }

    private fun removeProfile(profile: Profile) {
        scope.launch {
            mutex.withLock {
                val apps = installedApps.value.toMutableList()
                apps.removeAll { it.user == profile.userHandle }
                installedApps.value = apps
            }
        }
    }

    private fun getApplications(packageName: String?, userHandle: UserHandle): List<LauncherApp> {
        if (packageName == context.packageName) return emptyList()

        return try {
            launcherApps.getActivityList(packageName, userHandle)
                .mapNotNull { getApplication(it) }
        } catch (e: SecurityException) {
            emptyList()
        }
    }


    private fun getApplication(
        launcherActivityInfo: LauncherActivityInfo
    ): LauncherApp? {
        if (launcherActivityInfo.applicationInfo.packageName == context.packageName && !context.packageName.endsWith(
                ".debug"
            )
        ) return null
        return LauncherApp(context, launcherActivityInfo)
    }

    override fun findOne(
        packageName: String,
        user: UserHandle,
    ): Flow<Application?> {
        return installedApps.map {
            it.firstOrNull {
                it.componentName.packageName == packageName && it.user == user
            }
        }
    }

    override fun findMany(): Flow<ImmutableList<Application>> {
        return installedApps.map { it.toImmutableList() }
    }

    override fun search(query: String, allowNetwork: Boolean): Flow<ImmutableList<LauncherApp>> {
        val normalizedQuery = stringNormalizer.normalize(query)

        return installedApps.map { apps ->
            withContext(Dispatchers.Default) {
                val normalizerId = stringNormalizer.id
                val appResults = mutableListOf<LauncherApp>()
                if (query.isEmpty()) {
                    appResults.addAll(apps)
                } else {
                    appResults.addAll(apps.mapNotNull { app ->
                        val cachedLabel = app.cachedNormalizerResult
                        val score = ResultScore.from(
                            query = normalizedQuery,
                            primaryFields = listOf(
                                if (cachedLabel?.first == normalizerId) {
                                    cachedLabel.second
                                } else {
                                    stringNormalizer.normalize(app.label).also {
                                        app.cachedNormalizerResult = normalizerId to it
                                    }
                                }
                            ),
                        )
                        if (score.score < 0.8f) return@mapNotNull null
                        app.copy(
                            score = score
                        )
                    })

                    val componentName = ComponentName.unflattenFromString(query)
                    getActivityByComponentName(componentName)?.let { appResults.add(it) }
                }
                appResults.sort()
                appResults.toImmutableList()
            }
        }
    }

    private fun getActivityByComponentName(componentName: ComponentName?): LauncherApp? {
        componentName ?: return null
        val intent = Intent().setComponent(componentName)
        val lai = launcherApps.resolveActivity(intent, Process.myUserHandle())
        return lai?.let {
            LauncherApp(context, lai)
        }
    }
}