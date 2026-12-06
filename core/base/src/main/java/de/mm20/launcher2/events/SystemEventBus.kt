package de.mm20.launcher2.events

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.content.pm.ShortcutInfo
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import androidx.core.content.getSystemService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn

class SystemEventBus internal constructor(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val launcherAppsEvents = callbackFlow {
        val launcherApps = context.getSystemService<LauncherApps>()!!

        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(
                packageName: String,
                user: UserHandle,
            ) {
                trySend(PackageAddedEvent(packageName, user))
            }

            override fun onPackageChanged(
                packageName: String,
                user: UserHandle,
            ) {
                trySend(PackageChangedEvent(packageName, user))
            }

            override fun onPackageRemoved(
                packageName: String,
                user: UserHandle,
            ) {
                trySend(PackageRemovedEvent(packageName, user))
            }

            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean
            ) {
                trySend(PackagesAvailableEvent(packageNames.toList(), user, replacing))
            }

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean
            ) {
                trySend(PackagesUnavailableEvent(packageNames.toList(), user, replacing))
            }

            override fun onPackageLoadingProgressChanged(
                packageName: String,
                user: UserHandle,
                progress: Float
            ) {
                trySend(PackageLoadingProgressChangedEvent(packageName, user, progress))
            }

            override fun onPackagesSuspended(
                packageNames: Array<out String>,
                user: UserHandle,
            ) {
                trySend(PackagesSuspendedEvent(packageNames.toList(), user))
            }

            override fun onPackagesUnsuspended(
                packageNames: Array<out String>,
                user: UserHandle,
            ) {
                trySend(PackagesUnsuspendedEvent(packageNames.toList(), user))
            }

            override fun onShortcutsChanged(
                packageName: String,
                shortcuts: List<ShortcutInfo>,
                user: UserHandle,
            ) {
                trySend(ShortcutsChangedEvent(packageName, shortcuts, user))
            }

            override fun onUserConfigChanged(launcherUserInfo: LauncherUserInfo) {
                trySend(UserConfigChangedEvent(launcherUserInfo))
            }
        }

        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))

        awaitClose {
            launcherApps.unregisterCallback(callback)
        }
    }.shareIn(scope, SharingStarted.WhileSubscribed(5000))

    val events: Flow<Event>
        field = merge(launcherAppsEvents)
}