package de.mm20.launcher2.icons.providers

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.content.res.ResourcesCompat
import de.mm20.launcher2.data.customattrs.CustomActivityIcon
import de.mm20.launcher2.icons.LauncherIcon
import de.mm20.launcher2.icons.StaticIconLayer
import de.mm20.launcher2.icons.StaticLauncherIcon
import de.mm20.launcher2.icons.TransparentLayer
import de.mm20.launcher2.icons.compat.AdaptiveIconDrawableCompat
import de.mm20.launcher2.icons.compat.toLauncherIcon
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.search.SavableSearchable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads the icon that is declared by a specific activity, even if that activity is disabled.
 */
class CustomActivityIconProvider(
    private val customIcon: CustomActivityIcon,
    private val context: Context,
    private val themed: Boolean,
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
                val drawable = ResourcesCompat.getDrawable(resources, iconRes, null)
                    ?: return@withContext null

                if (drawable is AdaptiveIconDrawable && drawable.foreground != null && drawable.background != null) {
                    // Before API 33, monochrome layers can only be read by parsing the XML
                    val compat = if (isAtLeastApiLevel(33)) null else {
                        AdaptiveIconDrawableCompat.from(resources, iconRes)
                    }
                    (compat ?: AdaptiveIconDrawableCompat.from(drawable))
                        .toLauncherIcon(themed = themed)
                } else {
                    StaticLauncherIcon(
                        foregroundLayer = StaticIconLayer(icon = drawable, scale = 1f),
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
