package de.mm20.launcher2.events

import android.content.pm.LauncherUserInfo
import android.content.pm.ShortcutInfo
import android.os.UserHandle

sealed interface Event

/**
 * An event with no payload.
 * Can be used to emit an event at the start of the event subscription.
 *
 * Example:
 * ```kt
 * systemEventBus.events.onStart { emit(EmptyEvent) }.collect { ... }
 * ```
 */
object EmptyEvent: Event, LauncherAppsEvent

sealed interface LauncherAppsEvent: Event

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageAdded] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageAdded]
 */
data class PackageAddedEvent(
    val packageName: String,
    val user: UserHandle,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageChanged]
 */
data class PackageChangedEvent(
    val packageName: String,
    val user: UserHandle,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageRemoved] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageRemoved]
 */
data class PackageRemovedEvent(
    val packageName: String,
    val user: UserHandle,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesAvailable] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesAvailable]
 */
data class PackagesAvailableEvent(
    val packageNames: List<String>,
    val user: UserHandle,
    val replacing: Boolean,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesUnavailable] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesUnavailable]
 */
data class PackagesUnavailableEvent(
    val packageNames: List<String>,
    val user: UserHandle,
    val replacing: Boolean,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageLoadingProgressChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageLoadingProgressChanged]
 */
data class PackageLoadingProgressChangedEvent(
    val packageName: String,
    val user: UserHandle,
    val progress: Float,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesSuspended] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesSuspended]
 */
data class PackagesSuspendedEvent(
    val packageNames: List<String>,
    val user: UserHandle,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesUnsuspended] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesUnsuspended]
 */
data class PackagesUnsuspendedEvent(
    val packageNames: List<String>,
    val user: UserHandle,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onShortcutsChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onShortcutsChanged]
 */
data class ShortcutsChangedEvent(
    val packageName: String,
    val shortcuts: List<ShortcutInfo>,
    val user: UserHandle,
): LauncherAppsEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onUserConfigChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onUserConfigChanged]
 */
data class UserConfigChangedEvent(
    val launcherUserInfo: LauncherUserInfo,
): LauncherAppsEvent