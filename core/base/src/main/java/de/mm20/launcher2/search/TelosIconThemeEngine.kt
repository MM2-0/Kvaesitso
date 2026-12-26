package de.mm20.launcher2.search

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TelosIconStyle(val key: String) {
    AUTO_DUAL("auto_dual"),
    VIBRANT_LIGHT("vibrant_light"),
    OBSIDIAN_DARK("obsidian_dark"),
    MONET_TINTED("monet_tinted"),
}

data class TelosIconPalette(
    val lightStartArgb: Int,
    val lightEndArgb: Int,
    val darkAccentArgb: Int,
)

data class TelosIconRenderColors(
    val backgroundStartArgb: Int,
    val backgroundEndArgb: Int,
    val foregroundTintArgb: Int,
    val borderStrokeArgb: Int,
    val isDarkPlate: Boolean,
)

/**
 * 2026 Neo-Adaptive Icon Theme Engine for Telos Virtual Apps and the Built-in Telos Icon Pack.
 * - Light Theme ("Vibrant Soft Gradient"): smooth 2-stop diagonal gradient + crisp white glyph
 * - Dark Theme ("Obsidian Neon-Tinted"): deep obsidian gradient tinted with 14% app hue + luminous neon/pastel glyph
 * - Monet Tinted: harmonizes tiles with the user's Material You wallpaper accent
 */
object TelosIconThemeEngine {
    private const val PREFS = "telos_icon_theme_2026"
    private const val KEY_STYLE = "icon_style"
    private const val KEY_UNIVERSAL_AUTO_THEME = "universal_auto_theme"

    private val _style = MutableStateFlow(TelosIconStyle.VIBRANT_LIGHT)
    val style: StateFlow<TelosIconStyle> = _style.asStateFlow()

    private val _universalAutoTheme = MutableStateFlow(true)
    val universalAutoTheme: StateFlow<Boolean> = _universalAutoTheme.asStateFlow()

    fun getStyle(context: Context): TelosIconStyle {
        val key = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_STYLE, TelosIconStyle.VIBRANT_LIGHT.key)
        val resolved = TelosIconStyle.entries.firstOrNull { it.key == key } ?: TelosIconStyle.VIBRANT_LIGHT
        _style.value = resolved
        return resolved
    }

    fun setStyle(context: Context, style: TelosIconStyle) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_STYLE, style.key).apply()
        _style.value = style
    }

    fun isUniversalAutoThemeEnabled(context: Context): Boolean {
        val enabled = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_UNIVERSAL_AUTO_THEME, true)
        _universalAutoTheme.value = enabled
        return enabled
    }

    fun setUniversalAutoThemeEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_UNIVERSAL_AUTO_THEME, enabled).apply()
        _universalAutoTheme.value = enabled
    }

    fun isSystemDarkMode(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    /** Curated Rondo / Numix 2026 Material Design palettes for all 39 Telos virtual apps. */
    fun paletteForDomain(domain: String, fallbackSeedArgb: Int = 0xFF00ACC1.toInt()): TelosIconPalette = when (domain) {
        // Communication (Material Green / Blue / Indigo / Cyan)
        "telos_phone_app" -> TelosIconPalette(0xFF43A047.toInt(), 0xFF2E7D32.toInt(), 0xFF81C784.toInt())
        "telos_messages_app" -> TelosIconPalette(0xFF1E88E5.toInt(), 0xFF1565C0.toInt(), 0xFF64B5F6.toInt())
        "telos_contacts_app" -> TelosIconPalette(0xFF5C6BC0.toInt(), 0xFF3949AB.toInt(), 0xFF9FA8DA.toInt())
        "telos_ermis_app" -> TelosIconPalette(0xFF00ACC1.toInt(), 0xFF00838F.toInt(), 0xFF80DEEA.toInt())

        // Media & Entertainment (Material Pink / Red / Deep Purple / Orange)
        "telos_media_app" -> TelosIconPalette(0xFF8E24AA.toInt(), 0xFF6A1B9A.toInt(), 0xFFCE93D8.toInt())
        "telos_music_app" -> TelosIconPalette(0xFFE91E63.toInt(), 0xFFAD1457.toInt(), 0xFFF48FB1.toInt())
        "telos_youtube_app" -> TelosIconPalette(0xFFE53935.toInt(), 0xFFC62828.toInt(), 0xFFEF9A9A.toInt())
        "telos_youtube_music_app" -> TelosIconPalette(0xFFD81B60.toInt(), 0xFF880E4F.toInt(), 0xFFF06292.toInt())
        "telos_video_app" -> TelosIconPalette(0xFF7E57C2.toInt(), 0xFF512DA8.toInt(), 0xFFB39DDB.toInt())
        "telos_tv_app" -> TelosIconPalette(0xFF1E88E5.toInt(), 0xFF1565C0.toInt(), 0xFF90CAF9.toInt())
        "telos_stremio_app" -> TelosIconPalette(0xFF673AB7.toInt(), 0xFF4527A0.toInt(), 0xFFB39DDB.toInt())
        "telos_radio_app" -> TelosIconPalette(0xFFFB8C00.toInt(), 0xFFE65100.toInt(), 0xFFFFCC80.toInt())
        "telos_akou_app" -> TelosIconPalette(0xFF039BE5.toInt(), 0xFF0277BD.toInt(), 0xFF81D4FA.toInt())
        "telos_games_app" -> TelosIconPalette(0xFF00897B.toInt(), 0xFF00695C.toInt(), 0xFF80CBC4.toInt())

        // Camera & Imaging (Material Coral / Amber / Purple)
        "telos_camera_app" -> TelosIconPalette(0xFFEC407A.toInt(), 0xFFC2185B.toInt(), 0xFFF48FB1.toInt())
        "telos_photos_app" -> TelosIconPalette(0xFFFFB300.toInt(), 0xFFFF8F00.toInt(), 0xFFFFE082.toInt())
        "telos_viewer_app" -> TelosIconPalette(0xFF26A69A.toInt(), 0xFF00796B.toInt(), 0xFF80CBC4.toInt())
        "telos_screenshot_app" -> TelosIconPalette(0xFFAB47BC.toInt(), 0xFF7B1FA2.toInt(), 0xFFCE93D8.toInt())
        "telos_screen_recorder_app" -> TelosIconPalette(0xFFE53935.toInt(), 0xFFB71C1C.toInt(), 0xFFEF9A9A.toInt())
        "telos_voice_recorder_app" -> TelosIconPalette(0xFFF4511E.toInt(), 0xFFBF360C.toInt(), 0xFFFFAB91.toInt())

        // Utilities & Productivity (Material Light Blue / Teal / Indigo / Amber)
        "telos_weather_app" -> TelosIconPalette(0xFF29B6F6.toInt(), 0xFF0288D1.toInt(), 0xFF81D4FA.toInt())
        "telos_files_app" -> TelosIconPalette(0xFF26A69A.toInt(), 0xFF00796B.toInt(), 0xFF80CBC4.toInt())
        "telos_downloads_app" -> TelosIconPalette(0xFF00ACC1.toInt(), 0xFF00838F.toInt(), 0xFF80DEEA.toInt())
        "telos_calculator_app" -> TelosIconPalette(0xFF5C6BC0.toInt(), 0xFF3949AB.toInt(), 0xFF9FA8DA.toInt())
        "telos_notes_app" -> TelosIconPalette(0xFFFFB300.toInt(), 0xFFFB8C00.toInt(), 0xFFFFE082.toInt())
        "telos_calendar_app" -> TelosIconPalette(0xFF1E88E5.toInt(), 0xFF1565C0.toInt(), 0xFF90CAF9.toInt())
        "telos_clock_app" -> TelosIconPalette(0xFF3F51B5.toInt(), 0xFF283593.toInt(), 0xFF9FA8DA.toInt())
        "telos_flashlight_app" -> TelosIconPalette(0xFFFDD835.toInt(), 0xFFF9A825.toInt(), 0xFFFFF59D.toInt())
        "telos_magnifier_app" -> TelosIconPalette(0xFF039BE5.toInt(), 0xFF0277BD.toInt(), 0xFF81D4FA.toInt())
        "telos_keyboard_app" -> TelosIconPalette(0xFF5C6BC0.toInt(), 0xFF303F9F.toInt(), 0xFF9FA8DA.toInt())
        "telos_fit_app" -> TelosIconPalette(0xFF43A047.toInt(), 0xFF2E7D32.toInt(), 0xFFA5D6A7.toInt())

        // System & Security (Material Blue Grey / Teal / Indigo / Pink)
        "telos_system_app" -> TelosIconPalette(0xFF546E7A.toInt(), 0xFF37474F.toInt(), 0xFFB0BEC5.toInt())
        "telos_apps_app" -> TelosIconPalette(0xFF5C6BC0.toInt(), 0xFF3949AB.toInt(), 0xFF9FA8DA.toInt())
        "telos_store_app" -> TelosIconPalette(0xFFD81B60.toInt(), 0xFFAD1457.toInt(), 0xFFF48FB1.toInt())
        "telos_network_app" -> TelosIconPalette(0xFF00ACC1.toInt(), 0xFF00838F.toInt(), 0xFF80DEEA.toInt())
        "telos_keepass_app" -> TelosIconPalette(0xFF00897B.toInt(), 0xFF004D40.toInt(), 0xFF4DB6AC.toInt())
        "telos_sync_app" -> TelosIconPalette(0xFF3949AB.toInt(), 0xFF283593.toInt(), 0xFF9FA8DA.toInt())
        "telos_backup_app" -> TelosIconPalette(0xFF1E88E5.toInt(), 0xFF1565C0.toInt(), 0xFF90CAF9.toInt())
        "telos_trash_app" -> TelosIconPalette(0xFF78909C.toInt(), 0xFF455A64.toInt(), 0xFFB0BEC5.toInt())

        else -> paletteFromSeed(fallbackSeedArgb)
    }

    /** Pure-Kotlin ARGB linear interpolation (safe in JVM unit tests and Android runtime). */
    internal fun blendArgb(color1: Int, color2: Int, ratio: Float): Int {
        val r = ratio.coerceIn(0f, 1f)
        val inv = 1f - r
        val a = (((color1 ushr 24) and 0xFF) * inv + ((color2 ushr 24) and 0xFF) * r).toInt()
        val red = (((color1 ushr 16) and 0xFF) * inv + ((color2 ushr 16) and 0xFF) * r).toInt()
        val green = (((color1 ushr 8) and 0xFF) * inv + ((color2 ushr 8) and 0xFF) * r).toInt()
        val blue = ((color1 and 0xFF) * inv + (color2 and 0xFF) * r).toInt()
        return (a shl 24) or (red shl 16) or (green shl 8) or blue
    }

    internal fun withAlpha(color: Int, alpha: Int): Int =
        ((alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF))

    /** Derives a smooth Rondo/Numix Material Light + Tonal Dark palette from any arbitrary seed ARGB color. */
    fun paletteFromSeed(seedArgb: Int): TelosIconPalette {
        val opaque = seedArgb or (0xFF shl 24)
        val end = blendArgb(opaque, 0xFF111827.toInt(), 0.22f)
        val darkAccent = blendArgb(opaque, 0xFFFFFFFF.toInt(), 0.36f)
        return TelosIconPalette(
            lightStartArgb = opaque,
            lightEndArgb = end,
            darkAccentArgb = darkAccent,
        )
    }

    fun resolveColors(
        palette: TelosIconPalette,
        style: TelosIconStyle,
        isSystemDark: Boolean,
        monetSeedArgb: Int = 0xFF29B6F6.toInt(),
    ): TelosIconRenderColors {
        val useDark = when (style) {
            TelosIconStyle.AUTO_DUAL -> isSystemDark
            TelosIconStyle.OBSIDIAN_DARK -> true
            TelosIconStyle.VIBRANT_LIGHT -> false
            TelosIconStyle.MONET_TINTED -> isSystemDark
        }
        val activePalette = if (style == TelosIconStyle.MONET_TINTED) paletteFromSeed(monetSeedArgb) else palette

        return if (useDark) {
            val tonalSlateStart = 0xFF222631.toInt()
            val tonalSlateEnd = 0xFF171A22.toInt()
            val bgStart = blendArgb(tonalSlateStart, activePalette.darkAccentArgb, 0.15f)
            val bgEnd = blendArgb(tonalSlateEnd, activePalette.lightEndArgb, 0.10f)
            val border = withAlpha(activePalette.darkAccentArgb, 51)
            TelosIconRenderColors(
                backgroundStartArgb = bgStart,
                backgroundEndArgb = bgEnd,
                foregroundTintArgb = activePalette.darkAccentArgb,
                borderStrokeArgb = border,
                isDarkPlate = true,
            )
        } else {
            TelosIconRenderColors(
                backgroundStartArgb = activePalette.lightStartArgb,
                backgroundEndArgb = activePalette.lightEndArgb,
                foregroundTintArgb = 0xFFFFFFFF.toInt(),
                borderStrokeArgb = 0x33FFFFFF,
                isDarkPlate = false,
            )
        }
    }

    fun createBackgroundDrawable(colors: TelosIconRenderColors): Drawable =
        GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(colors.backgroundStartArgb, colors.backgroundEndArgb),
        ).apply {
            shape = GradientDrawable.RECTANGLE
        }

    fun tintForegroundDrawable(drawable: Drawable, colors: TelosIconRenderColors): Drawable {
        val wrapped = DrawableCompat.wrap(drawable.mutate())
        DrawableCompat.setTint(wrapped, colors.foregroundTintArgb)
        return wrapped
    }
}
