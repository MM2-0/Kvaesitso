package de.mm20.launcher2.permissions

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.getSystemService
import de.mm20.launcher2.crashreporter.CrashReporter
import de.mm20.launcher2.ktx.checkPermission
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.ktx.tryStartActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.core.net.toUri
import de.mm20.launcher2.ktx.isAtLeastFullApiLevel

interface PermissionsManager {
    fun requestPermission(context: ComponentActivity, permissionGroup: PermissionGroup)

    /**
     * Check if this permission is granted right now without receiving further updates
     * about the granted state.
     * @return true if the given permission group is fully granted
     */
    fun checkPermissionOnce(permissionGroup: PermissionGroup): Boolean

    fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    )

    fun onResume() {

    }

    fun hasPermission(permissionGroup: PermissionGroup): Flow<Boolean>

    /**
     * Special function for the Notification listener to report its status.
     * May not be called by anything else.
     */
    fun reportNotificationListenerState(running: Boolean)

    /**
     * Special function for the accessibility service to report its status.
     * May not be called by anything else.
     */
    fun reportAccessibilityServiceState(running: Boolean)
}

enum class PermissionGroup {
    Calendar,
    Tasks,
    Location,
    Contacts,
    ExternalStorage,
    Notifications,
    AppShortcuts,
    Accessibility,
    ManageProfiles,
    Call,
    LocalNetwork,
    LockApps,
}

internal class PermissionsManagerImpl(
    private val context: Context
) : PermissionsManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val pendingPermissionRequests = mutableSetOf<PermissionGroup>()

    // Lazily initialize permission flows so cold start onResume() executes 0 synchronous Binder IPCs
    private val calendarPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.Calendar))
    }
    private val tasksPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.Tasks))
    }
    private val contactsPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.Contacts))
    }
    private val externalStoragePermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.ExternalStorage))
    }
    private val locationPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.Location))
    }
    private val notificationsPermissionState = MutableStateFlow(false)
    private val accessibilityPermissionState = MutableStateFlow(false)
    private val appShortcutsPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.AppShortcuts))
    }
    private val manageProfilesPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.ManageProfiles))
    }
    private val lockAppsPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.LockApps))
    }
    private val callPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.Call))
    }
    private val localNetworkPermissionStateLazy = lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        MutableStateFlow(checkPermissionOnce(PermissionGroup.LocalNetwork))
    }

    override fun requestPermission(context: ComponentActivity, permissionGroup: PermissionGroup) {
        when (permissionGroup) {
            PermissionGroup.Calendar -> {
                ActivityCompat.requestPermissions(
                    context,
                    calendarPermissions,
                    permissionGroup.ordinal
                )
            }

            PermissionGroup.Tasks -> {
                ActivityCompat.requestPermissions(
                    context,
                    taskPermissions,
                    permissionGroup.ordinal
                )
            }

            PermissionGroup.Location -> {
                ActivityCompat.requestPermissions(
                    context,
                    locationPermissions,
                    permissionGroup.ordinal
                )
            }

            PermissionGroup.Contacts -> {
                ActivityCompat.requestPermissions(
                    context,
                    contactPermissions,
                    permissionGroup.ordinal
                )
            }

            PermissionGroup.ExternalStorage -> {
                if (isAtLeastApiLevel(Build.VERSION_CODES.R)) {
                    val intent =
                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).also {
                            it.data = "package:${context.packageName}".toUri()
                        }
                    context.tryStartActivity(intent)
                    pendingPermissionRequests.add(PermissionGroup.ExternalStorage)
                } else {
                    ActivityCompat.requestPermissions(
                        context,
                        externalStoragePermissions,
                        permissionGroup.ordinal
                    )
                }
            }

            PermissionGroup.Notifications -> {
                try {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                } catch (e: ActivityNotFoundException) {
                    CrashReporter.logException(e)
                }
            }

            PermissionGroup.ManageProfiles,
            PermissionGroup.LockApps,
            PermissionGroup.AppShortcuts -> {
                if (isAtLeastApiLevel(29)) {
                    val roleManager = context.getSystemService<RoleManager>()
                    context.startActivityForResult(
                        roleManager!!.createRequestRoleIntent(RoleManager.ROLE_HOME),
                        permissionGroup.ordinal
                    )
                } else {
                    context.tryStartActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                }
                pendingPermissionRequests.add(PermissionGroup.AppShortcuts)
            }

            PermissionGroup.Accessibility -> {
                try {
                    context.tryStartActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    pendingPermissionRequests.add(PermissionGroup.Accessibility)
                } catch (e: ActivityNotFoundException) {
                    CrashReporter.logException(e)
                }
            }

            PermissionGroup.Call -> {
                ActivityCompat.requestPermissions(
                    context,
                    callPermissions,
                    permissionGroup.ordinal
                )
            }

            PermissionGroup.LocalNetwork -> {
                ActivityCompat.requestPermissions(
                    context,
                    localNetworkPermissions,
                    permissionGroup.ordinal
                )
            }
        }
    }

    override fun checkPermissionOnce(permissionGroup: PermissionGroup): Boolean {
        return when (permissionGroup) {
            PermissionGroup.Calendar -> {
                calendarPermissions.all { context.checkPermission(it) }
            }

            PermissionGroup.Tasks -> {
                taskPermissions.all { context.checkPermission(it) }
            }

            PermissionGroup.Location -> {
                locationPermissions.any { context.checkPermission(it) }
            }

            PermissionGroup.Contacts -> {
                contactPermissions.all { context.checkPermission(it) }
            }

            PermissionGroup.ExternalStorage -> {
                if (isAtLeastApiLevel(Build.VERSION_CODES.R)) {
                    Environment.isExternalStorageManager()
                } else {
                    externalStoragePermissions.all { context.checkPermission(it) }
                }
            }

            PermissionGroup.Notifications -> {
                notificationsPermissionState.value
            }

            PermissionGroup.AppShortcuts -> {
                context.getSystemService<LauncherApps>()?.hasShortcutHostPermission() == true
            }

            PermissionGroup.ManageProfiles -> {
                if (isAtLeastApiLevel(29)) {
                    context.getSystemService<RoleManager>()?.isRoleHeld(RoleManager.ROLE_HOME) == true
                } else false
            }

            PermissionGroup.LockApps -> {
                if (isAtLeastFullApiLevel(Build.VERSION_CODES_FULL.CINNAMON_BUN_2)) {
                    context.checkPermission(Manifest.permission.LOCK_APPS)
                } else false
            }

            PermissionGroup.Accessibility -> {
                accessibilityPermissionState.value
            }

            PermissionGroup.Call -> {
                callPermissions.all { context.checkPermission(it) }
            }
            PermissionGroup.LocalNetwork -> {
                !isAtLeastApiLevel(37) || localNetworkPermissions.all { context.checkPermission(it) }
            }
        }
    }

    override fun hasPermission(permissionGroup: PermissionGroup): Flow<Boolean> {
        return when (permissionGroup) {
            PermissionGroup.Calendar -> calendarPermissionStateLazy.value
            PermissionGroup.Tasks -> tasksPermissionStateLazy.value
            PermissionGroup.Location -> locationPermissionStateLazy.value
            PermissionGroup.Contacts -> contactsPermissionStateLazy.value
            PermissionGroup.ExternalStorage -> externalStoragePermissionStateLazy.value
            PermissionGroup.Notifications -> notificationsPermissionState
            PermissionGroup.AppShortcuts -> appShortcutsPermissionStateLazy.value
            PermissionGroup.Accessibility -> accessibilityPermissionState
            PermissionGroup.ManageProfiles -> manageProfilesPermissionStateLazy.value
            PermissionGroup.Call -> callPermissionStateLazy.value
            PermissionGroup.LockApps -> lockAppsPermissionStateLazy.value
            PermissionGroup.LocalNetwork -> localNetworkPermissionStateLazy.value
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        val permissionGroup = PermissionGroup.entries.getOrNull(requestCode) ?: return
        val granted = grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        when (permissionGroup) {
            PermissionGroup.Calendar -> calendarPermissionStateLazy.value.value = granted
            PermissionGroup.Tasks -> tasksPermissionStateLazy.value.value = granted
            PermissionGroup.Location -> locationPermissionStateLazy.value.value = granted
            PermissionGroup.Contacts -> contactsPermissionStateLazy.value.value = granted
            PermissionGroup.ExternalStorage -> externalStoragePermissionStateLazy.value.value = granted
            PermissionGroup.Notifications -> notificationsPermissionState.value = granted
            PermissionGroup.AppShortcuts -> appShortcutsPermissionStateLazy.value.value = granted
            PermissionGroup.Accessibility -> accessibilityPermissionState.value = granted
            PermissionGroup.ManageProfiles -> manageProfilesPermissionStateLazy.value.value = granted
            PermissionGroup.Call -> callPermissionStateLazy.value.value = granted
            PermissionGroup.LocalNetwork -> localNetworkPermissionStateLazy.value.value = granted
            PermissionGroup.LockApps -> lockAppsPermissionStateLazy.value.value = granted
        }
    }

    override fun onResume() {
        val checkExt = externalStoragePermissionStateLazy.isInitialized()
        val checkShortcuts = appShortcutsPermissionStateLazy.isInitialized()
        val checkProfiles = manageProfilesPermissionStateLazy.isInitialized()
        if (!checkExt && !checkShortcuts && !checkProfiles) return
        scope.launch {
            if (checkExt) {
                externalStoragePermissionStateLazy.value.value = checkPermissionOnce(PermissionGroup.ExternalStorage)
            }
            if (checkShortcuts) {
                appShortcutsPermissionStateLazy.value.value = checkPermissionOnce(PermissionGroup.AppShortcuts)
            }
            if (checkProfiles) {
                manageProfilesPermissionStateLazy.value.value = checkPermissionOnce(PermissionGroup.ManageProfiles)
            }
        }
    }

    override fun reportNotificationListenerState(running: Boolean) {
        notificationsPermissionState.value = running
    }

    override fun reportAccessibilityServiceState(running: Boolean) {
        accessibilityPermissionState.value = running
    }

    companion object {
        private val calendarPermissions = arrayOf(Manifest.permission.READ_CALENDAR)
        private val taskPermissions = arrayOf("org.tasks.permission.READ_TASKS")
        private val locationPermissions = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        private val contactPermissions = arrayOf(Manifest.permission.READ_CONTACTS)
        private val externalStoragePermissions = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        private val callPermissions = arrayOf(Manifest.permission.CALL_PHONE)
        private val localNetworkPermissions = arrayOf(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
}
