package de.mm20.launcher2.appshortcuts

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Process
import android.os.UserHandle
import android.util.Log
import androidx.core.content.getSystemService
import de.mm20.launcher2.events.PackageAddedEvent
import de.mm20.launcher2.events.PackageChangedEvent
import de.mm20.launcher2.events.PackageRemovedEvent
import de.mm20.launcher2.events.PackagesAvailableEvent
import de.mm20.launcher2.events.PackagesSuspendedEvent
import de.mm20.launcher2.events.PackagesUnavailableEvent
import de.mm20.launcher2.events.PackagesUnsuspendedEvent
import de.mm20.launcher2.events.ShortcutsChangedEvent
import de.mm20.launcher2.events.SystemEventBus
import de.mm20.launcher2.ktx.getSerialNumber
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.permissions.PermissionGroup
import de.mm20.launcher2.permissions.PermissionsManager
import de.mm20.launcher2.preferences.search.ShortcutSearchSettings
import de.mm20.launcher2.profiles.ProfileManager
import de.mm20.launcher2.search.AppShortcut
import de.mm20.launcher2.search.ResultScore
import de.mm20.launcher2.search.SearchableRepository
import de.mm20.launcher2.search.StringNormalizer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface AppShortcutRepository : SearchableRepository<AppShortcut> {

    fun findMany(
        componentName: ComponentName? = null,
        user: UserHandle = Process.myUserHandle(),
        manifest: Boolean = false,
        dynamic: Boolean = false,
        pinned: Boolean = false,
        cached: Boolean = false,
        limit: Int = 5,
    ): Flow<ImmutableList<AppShortcut>>

    suspend fun getShortcutsConfigActivities(): List<AppShortcutConfigActivity>
}

internal class AppShortcutRepositoryImpl(
    private val context: Context,
    private val permissionsManager: PermissionsManager,
    private val settings: ShortcutSearchSettings,
    private val profileManager: ProfileManager,
    private val systemEventBus: SystemEventBus,
    private val stringNormalizer: StringNormalizer,
) : AppShortcutRepository {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val launcherApps = context.getSystemService<LauncherApps>()!!
    private val allShortcuts = MutableStateFlow<List<NormalizedShortcut>>(emptyList())
    private val mutex = Mutex()
    private var activeUsers = emptySet<UserHandle>()

    private class NormalizedShortcut(
        val info: ShortcutInfo,
        val normalizedLabels: List<String>,
    )

    init {
        scope.launch {
            combine(
                profileManager.unlockedProfiles,
                permissionsManager.hasPermission(PermissionGroup.AppShortcuts),
            ) { profiles, permission ->
                if (permission) profiles.map { it.userHandle }.toSet() else emptySet()
            }.collect { users ->
                mutex.withLock {
                    val removed = activeUsers - users
                    val added = users - activeUsers
                    activeUsers = users
                    val shortcuts = allShortcuts.value.filterNot { it.info.userHandle in removed }.toMutableList()
                    for (user in added) {
                        getShortcuts(null, user)?.let { shortcuts.addAll(it) }
                    }
                    allShortcuts.value = shortcuts
                }
            }
        }

        scope.launch {
            systemEventBus.events.collect { event ->
                when (event) {
                    is PackageAddedEvent -> refreshPackage(event.packageName, event.user)
                    is PackageChangedEvent -> refreshPackage(event.packageName, event.user)
                    is PackageRemovedEvent -> removePackages(listOf(event.packageName), event.user)
                    is ShortcutsChangedEvent -> refreshPackage(event.packageName, event.user)
                    is PackagesAvailableEvent -> refreshPackages(event.packageNames, event.user)
                    is PackagesUnavailableEvent -> removePackages(event.packageNames, event.user)
                    is PackagesSuspendedEvent -> refreshPackages(event.packageNames, event.user)
                    is PackagesUnsuspendedEvent -> refreshPackages(event.packageNames, event.user)
                    else -> {}
                }
            }
        }
    }

    private suspend fun refreshPackage(packageName: String, user: UserHandle) {
        mutex.withLock {
            if (user !in activeUsers) return
            val updated = getShortcuts(packageName, user) ?: return
            allShortcuts.value = allShortcuts.value.filterNot {
                it.info.userHandle == user && it.info.`package` == packageName
            } + updated
        }
    }

    private suspend fun refreshPackages(packageNames: List<String>, user: UserHandle) {
        if (packageNames.isEmpty()) return
        if (packageNames.size == 1) {
            refreshPackage(packageNames.single(), user)
            return
        }
        mutex.withLock {
            if (user !in activeUsers) return
            val updated = getShortcuts(null, user) ?: return
            allShortcuts.value = allShortcuts.value.filterNot { it.info.userHandle == user } + updated
        }
    }

    private suspend fun removePackages(packageNames: List<String>, user: UserHandle) {
        mutex.withLock {
            allShortcuts.value = allShortcuts.value.filterNot {
                it.info.userHandle == user && it.info.`package` in packageNames
            }
        }
    }

    private fun getShortcuts(packageName: String?, user: UserHandle): List<NormalizedShortcut>? {
        val query = LauncherApps.ShortcutQuery()
            .setPackage(packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_CACHED or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED_BY_ANY_LAUNCHER
            )
        val shortcuts = try {
            launcherApps.getShortcuts(query, user)
        } catch (e: IllegalStateException) {
            Log.w("AppShortcutRepository", "Unable to query shortcuts for $user", e)
            return null
        } catch (e: SecurityException) {
            Log.w("AppShortcutRepository", "Unable to query shortcuts for $user", e)
            return null
        }
        if (shortcuts == null) {
            Log.w("AppShortcutRepository", "Shortcut query returned null for $user")
            return null
        }
        return shortcuts.map {
            NormalizedShortcut(
                info = it,
                normalizedLabels = listOfNotNull(
                    it.longLabel?.toString()?.let(stringNormalizer::normalize),
                    it.shortLabel?.toString()?.let(stringNormalizer::normalize),
                ),
            )
        }
    }

    override fun findMany(
        componentName: ComponentName?,
        user: UserHandle,
        manifest: Boolean,
        dynamic: Boolean,
        pinned: Boolean,
        cached: Boolean,
        limit: Int
    ): Flow<ImmutableList<AppShortcut>> = allShortcuts.map { shortcuts ->
        shortcuts.asSequence()
            .map { it.info }
            .filter {
                it.userHandle == user &&
                        (componentName == null || it.activity == componentName) &&
                        ((manifest && it.isDeclaredInManifest) ||
                                (dynamic && it.isDynamic) ||
                                (pinned && it.isPinned) ||
                                (cached && isAtLeastApiLevel(30) && it.isCached))
            }
            .take(limit)
            .map { LauncherShortcut(context, it) }
            .toList()
            .toImmutableList()
    }.flowOn(Dispatchers.Default)

    override fun search(query: String, allowNetwork: Boolean): Flow<ImmutableList<AppShortcut>> {
        if (query.length < 3) {
            return flowOf(persistentListOf())
        }

        val normalizedQuery = stringNormalizer.normalize(query)
        return combine(allShortcuts, settings.enabled, settings.blocklist) { shortcuts, enabled, blocklist ->
            if (!enabled) return@combine persistentListOf()
            shortcuts.mapIndexedNotNull { index, normalized ->
                if (index % 8 == 0) currentCoroutineContext().ensureActive()

                val info = normalized.info
                if (info.userHandle != Process.myUserHandle()) return@mapIndexedNotNull null
                if ("${info.`package`}:${info.userHandle.getSerialNumber(context)}" in blocklist) {
                    return@mapIndexedNotNull null
                }
                val score = ResultScore.from(
                    query = normalizedQuery,
                    primaryFields = normalized.normalizedLabels,
                )
                if (score.score < 0.8f) return@mapIndexedNotNull null
                LauncherShortcut(
                    context,
                    normalized.info,
                    score
                )
            }.toImmutableList()
        }.flowOn(Dispatchers.Default)
    }

    override suspend fun getShortcutsConfigActivities(): List<AppShortcutConfigActivity> {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val results = mutableListOf<AppShortcutConfigActivity>()
        val profiles = profileManager.unlockedProfiles.first()
        for (profile in profiles) {
            val activities = launcherApps.getShortcutConfigActivityList(null, profile.userHandle)
            results.addAll(
                activities.map {
                    AppShortcutConfigActivity(it)
                }
            )
        }
        return results.sorted()
    }
}