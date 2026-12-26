package de.mm20.launcher2.search

import android.content.Context
import android.graphics.drawable.ColorDrawable
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import de.mm20.launcher2.icons.LauncherIcon
import de.mm20.launcher2.icons.StaticIconLayer
import de.mm20.launcher2.icons.StaticLauncherIcon

/** Builds a maskable launcher icon from an unmasked foreground and a solid background. */
// INVARIANT: launcher tiles use a white foreground + opaque plate so IconShape can clip them.
// Baked circular `_full` vectors stay Store/catalog assets only.
object VirtualAppIcon {
    fun adaptive(
        context: Context,
        @DrawableRes foreground: Int,
        backgroundColor: Int,
        foregroundScale: Float = 1.14f,
        domain: String? = null,
    ): LauncherIcon? {
        val rawDrawable = ContextCompat.getDrawable(context, foreground) ?: return null
        val palette = if (domain != null) {
            TelosIconThemeEngine.paletteForDomain(domain, backgroundColor)
        } else {
            TelosIconThemeEngine.paletteFromSeed(backgroundColor)
        }
        val colors = TelosIconThemeEngine.resolveColors(
            palette = palette,
            style = TelosIconThemeEngine.getStyle(context),
            isSystemDark = TelosIconThemeEngine.isSystemDarkMode(context),
        )
        val fg = TelosIconThemeEngine.tintForegroundDrawable(rawDrawable, colors)
        val bg = TelosIconThemeEngine.createBackgroundDrawable(colors)
        return StaticLauncherIcon(
            foregroundLayer = StaticIconLayer(fg, foregroundScale),
            backgroundLayer = StaticIconLayer(bg, 1f),
        )
    }

    fun tile(
        context: Context,
        domain: String,
        @DrawableRes fallback: Int,
    ): LauncherIcon? {
        val res = TelosAppIcons.foreground(domain) ?: fallback
        return adaptive(context, res, TelosAppAccents.argb(domain), domain = domain)
    }

    fun tileOnPlate(
        context: Context,
        domain: String,
        @DrawableRes fallback: Int,
        backgroundColor: Int,
    ): LauncherIcon? {
        val res = TelosAppIcons.foreground(domain) ?: fallback
        return adaptive(context, res, backgroundColor, domain = domain)
    }
}
