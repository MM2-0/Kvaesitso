package de.mm20.launcher2.applications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import android.util.Log
import androidx.core.content.getSystemService
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.search.SavableSearchable
import de.mm20.launcher2.search.SearchableDeserializer
import de.mm20.launcher2.search.SearchableSerializer
import de.mm20.launcher2.serialization.Json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class SerializedLauncherApp(
    @SerialName("package") val packageName: String,
    val activity: String,
    val targetActivity: String? = null,
    val user: Long? = null,
)

internal class LockedPrivateProfileAppSerializer : SearchableSerializer {
    override fun serialize(searchable: SavableSearchable): String {
        searchable as LockedPrivateProfileApp
        val json = SerializedLauncherApp(
            packageName = searchable.componentName.packageName,
            activity = searchable.componentName.className,
            targetActivity = searchable.targetActivity,
            user = searchable.userSerialNumber,
        )
        return Json.Lenient.encodeToString(json)
    }

    override val typePrefix: String
        get() = "app"
}

class LauncherAppSerializer : SearchableSerializer {
    override fun serialize(searchable: SavableSearchable): String {
        searchable as LauncherApp
        val json = SerializedLauncherApp(
            packageName = searchable.componentName.packageName,
            activity = searchable.componentName.className,
            targetActivity = searchable.targetActivity,
            user = searchable.userSerialNumber,
        )
        return Json.Lenient.encodeToString(json)
    }

    override val typePrefix: String
        get() = "app"
}

class LauncherAppDeserializer(val context: Context) : SearchableDeserializer {
    override suspend fun deserialize(serialized: String): SavableSearchable? {
        try {
            val json = Json.Lenient.decodeFromString<SerializedLauncherApp>(serialized)
            val launcherApps = context.getSystemService<LauncherApps>()!!
            val userManager = context.getSystemService<UserManager>()!!
            val userSerial = json.user
            val user = if (userSerial == null) Process.myUserHandle() else (userManager.getUserForSerialNumber(userSerial) ?: return null)

            val pkg = json.packageName
            val activity = json.activity

            val componentName = ComponentName(pkg, activity)

            if (isAtLeastApiLevel(35) && userSerial != null) {
                val launcherUser = launcherApps.getLauncherUserInfo(user) ?: return null
                if (launcherUser.userType == UserManager.USER_TYPE_PROFILE_PRIVATE && userManager.isQuietModeEnabled(
                        user
                    )
                ) {
                    return LockedPrivateProfileApp(
                        label = context.getString(R.string.app_label_locked_profile),
                        componentName = componentName,
                        targetActivity = json.targetActivity,
                        user = user,
                        userSerialNumber = userSerial
                    )
                }
            }

            val intent = Intent().also {
                it.component = componentName
            }
            var launcherActivityInfo = launcherApps.resolveActivity(intent, user)

            if (isAtLeastApiLevel(31)) {
                if (launcherActivityInfo == null && json.targetActivity != null) {
                    val activities = launcherApps.getActivityList(pkg, user)
                    for (ac in activities) {
                        if (ac.activityInfo.targetActivity == json.targetActivity) {
                            launcherActivityInfo = ac
                            break
                        }
                    }
                }
            }

            launcherActivityInfo ?: return null

            return LauncherApp(context, launcherActivityInfo)
        } catch (e: SecurityException) {
            Log.e("MM20", "Failed to deserialize app: $serialized", e)
            return null
        }
    }

}
