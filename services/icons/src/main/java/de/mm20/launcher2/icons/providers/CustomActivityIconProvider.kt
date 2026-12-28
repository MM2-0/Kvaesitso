package de.mm20.launcher2.icons.providers

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import androidx.core.content.res.ResourcesCompat
import de.mm20.launcher2.data.customattrs.CustomActivityIcon
import de.mm20.launcher2.icons.LauncherIcon
import de.mm20.launcher2.icons.StaticIconLayer
import de.mm20.launcher2.icons.StaticLauncherIcon
import de.mm20.launcher2.icons.TransparentLayer
import de.mm20.launcher2.icons.compat.AdaptiveIconDrawableCompat
import de.mm20.launcher2.icons.compat.toLauncherIcon
import de.mm20.launcher2.search.SavableSearchable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads the icon of a specific activity, even if that activity is disabled. The icon is always
 * loaded unthemed, because variants of an app icon often share the same monochrome layer.
 */
class CustomActivityIconProvider(
    private val customIcon: CustomActivityIcon,
    private val context: Context,
) : IconProvider {
    override suspend fun getIcon(searchable: SavableSearchable, size: Int): LauncherIcon? =
        withContext(Dispatchers.IO) {
            val packageManager = context.packageManager
            try {
                val iconRes = packageManager.getActivityInfo(
                    ComponentName(customIcon.packageName, customIcon.activityName),
                    PackageManager.MATCH_DISABLED_COMPONENTS,
                ).iconResource
                if (iconRes == 0) return@withContext null

                val resources = packageManager.getResourcesForApplication(customIcon.packageName)
                AdaptiveIconDrawableCompat.from(resources, iconRes)?.toLauncherIcon()
                    ?: ResourcesCompat.getDrawable(resources, iconRes, null)?.let {
                        StaticLauncherIcon(
                            foregroundLayer = StaticIconLayer(icon = it, scale = 1f),
                            backgroundLayer = TransparentLayer,
                        )
                    }
            } catch (e: PackageManager.NameNotFoundException) {
                null
            } catch (e: Resources.NotFoundException) {
                null
            }
        }
}
