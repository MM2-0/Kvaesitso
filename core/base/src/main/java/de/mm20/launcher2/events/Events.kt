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
object EmptyEvent: Event

/**
 * Common interface for Events that change the availability of an installed package.
 * Can be used to narrow down the event stream to events that affect a specific package
 *
 * Example:
 * ```kt
 * systemEventBus.events
 *    .filterIsInstance<PackageInvalidationEvent>()
 *    .filter { it.packageName == pkg }
 *    .collect { ... }
 * ```
 */
sealed interface PackageInvalidationEvent: Event {
    val packageName: String
    val user: UserHandle
}

/**
 * Common interface for Events that change the availability of multiple installed packages.
 * Can be used to narrow down the event stream to events that affect specific packages.
 *
 * Example:
 * ```kt
 * systemEventBus.events
 *    .filterIsInstance<PackagesInvalidationEvent>()
 *    .filter { it.packageNames.contains(pkg) }
 *    .collect { ... }
 * ```
 */
sealed interface PackagesInvalidationEvent: Event {
    val packageNames: List<String>
    val user: UserHandle
}

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageAdded] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageAdded]
 */
data class PackageAddedEvent(
    override val packageName: String,
    override val user: UserHandle,
): Event, PackageInvalidationEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageChanged]
 */
data class PackageChangedEvent(
    override val packageName: String,
    override val user: UserHandle,
): Event, PackageInvalidationEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageRemoved] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageRemoved]
 */
data class PackageRemovedEvent(
    override val packageName: String,
    override val user: UserHandle,
): Event, PackageInvalidationEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesAvailable] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesAvailable]
 */
data class PackagesAvailableEvent(
    override val packageNames: List<String>,
    override val user: UserHandle,
    val replacing: Boolean,
): Event, PackagesInvalidationEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesUnavailable] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesUnavailable]
 */
data class PackagesUnavailableEvent(
    override val packageNames: List<String>,
    override val user: UserHandle,
    val replacing: Boolean,
): Event, PackagesInvalidationEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackageLoadingProgressChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackageLoadingProgressChanged]
 */
data class PackageLoadingProgressChangedEvent(
    val packageName: String,
    val user: UserHandle,
    val progress: Float,
): Event

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesSuspended] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesSuspended]
 */
data class PackagesSuspendedEvent(
    override val packageNames: List<String>,
    override val user: UserHandle,
): Event, PackagesInvalidationEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onPackagesUnsuspended] is called.
 * @see [android.content.pm.LauncherApps.Callback.onPackagesUnsuspended]
 */
data class PackagesUnsuspendedEvent(
    override val packageNames: List<String>,
    override val user: UserHandle,
): Event, PackagesInvalidationEvent

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onShortcutsChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onShortcutsChanged]
 */
data class ShortcutsChangedEvent(
    val packageName: String,
    val shortcuts: List<ShortcutInfo>,
    val user: UserHandle,
): Event

/**
 * An event that is emitted when [android.content.pm.LauncherApps.Callback.onUserConfigChanged] is called.
 * @see [android.content.pm.LauncherApps.Callback.onUserConfigChanged]
 */
data class UserConfigChangedEvent(
    val launcherUserInfo: LauncherUserInfo,
): Event