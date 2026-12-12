package de.mm20.launcher2.ui.theme.colorscheme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import de.mm20.launcher2.preferences.LauncherDataStore
import de.mm20.launcher2.preferences.ui.UiSettings
import de.mm20.launcher2.themes.colors.CorePalette
import de.mm20.launcher2.themes.colors.DefaultDarkColorScheme
import de.mm20.launcher2.themes.colors.DefaultLightColorScheme
import de.mm20.launcher2.themes.colors.ColorScheme as ThemeColorScheme
import de.mm20.launcher2.themes.colors.Colors as ThemeColors
import de.mm20.launcher2.themes.colors.get
import de.mm20.launcher2.themes.colors.merge
import de.mm20.launcher2.ui.locals.LocalWallpaperColors
import dynamiccolor.ColorSpec
import hct.Hct
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import scheme.SchemeTonalSpot
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

object ColorSchemeDiskCache {
    private const val MAGIC = 0x4B564331 // "KVC1"
    private const val COLOR_COUNT = 36
    private const val FILE_NAME = "kv_colorscheme_v1.bin"
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedKey: Long = 0L

    @Volatile
    private var cachedColors: IntArray? = null

    fun preload(context: Context) {
        ioScope.launch {
            try {
                val f = File(context.cacheDir, FILE_NAME)
                if (!f.isFile || f.length() != (4 + 8 + COLOR_COUNT * 4).toLong()) return@launch
                DataInputStream(f.inputStream().buffered()).use { dis ->
                    if (dis.readInt() != MAGIC) return@launch
                    val key = dis.readLong()
                    val arr = IntArray(COLOR_COUNT) { dis.readInt() }
                    cachedKey = key
                    cachedColors = arr
                }
            } catch (_: Throwable) {
            }
        }
    }

    internal fun computeKey(dark: Boolean, scheme: ThemeColorScheme, palette: CorePalette): Long {
        var h = 0x9E3779B97F4A7C15UL.toLong()
        h = (h * 31L) xor (if (dark) 1L else 0L)
        h = (h * 31L) xor scheme.hashCode().toLong()
        h = (h * 31L) xor (palette.primary ?: 0).toLong()
        h = (h * 31L) xor (palette.secondary ?: 0).toLong()
        h = (h * 31L) xor (palette.tertiary ?: 0).toLong()
        h = (h * 31L) xor (palette.neutral ?: 0).toLong()
        h = (h * 31L) xor (palette.neutralVariant ?: 0).toLong()
        h = (h * 31L) xor (palette.error ?: 0).toLong()
        return h
    }

    internal fun get(key: Long): IntArray? {
        val arr = cachedColors
        return if (arr != null && cachedKey == key) arr else null
    }

    internal fun put(context: Context, key: Long, arr: IntArray) {
        cachedKey = key
        cachedColors = arr
        val appCtx = context.applicationContext
        ioScope.launch {
            try {
                val tmp = File(appCtx.cacheDir, "$FILE_NAME.tmp")
                val dst = File(appCtx.cacheDir, FILE_NAME)
                DataOutputStream(tmp.outputStream().buffered()).use { dos ->
                    dos.writeInt(MAGIC)
                    dos.writeLong(key)
                    for (c in arr) dos.writeInt(c)
                }
                tmp.renameTo(dst)
            } catch (_: Throwable) {
            }
        }
    }
}

@Composable
fun lightColorSchemeOf(colors: ThemeColors): ColorScheme {
    return colorSchemeOf(false, colors.lightColorScheme.merge(DefaultLightColorScheme), colors.corePalette)
}

@Composable
fun darkColorSchemeOf(colors: ThemeColors): ColorScheme {
    return colorSchemeOf(true, colors.darkColorScheme.merge(DefaultDarkColorScheme), colors.corePalette)
}

@Composable
fun colorSchemeOf(dark: Boolean, colorScheme: ThemeColorScheme, corePalette: CorePalette): ColorScheme {
    val context = LocalContext.current
    val defaultPalette = systemCorePalette(dark)
    return remember(dark, colorScheme, corePalette, defaultPalette) {
        val mergedCorePalette = corePalette.merge(defaultPalette)
        val cacheKey = ColorSchemeDiskCache.computeKey(dark, colorScheme, mergedCorePalette)
        val c = ColorSchemeDiskCache.get(cacheKey) ?: IntArray(36).also { out ->
            out[0] = colorScheme.primary.get(mergedCorePalette)
            out[1] = colorScheme.onPrimary.get(mergedCorePalette)
            out[2] = colorScheme.primaryContainer.get(mergedCorePalette)
            out[3] = colorScheme.onPrimaryContainer.get(mergedCorePalette)
            out[4] = colorScheme.secondary.get(mergedCorePalette)
            out[5] = colorScheme.onSecondary.get(mergedCorePalette)
            out[6] = colorScheme.secondaryContainer.get(mergedCorePalette)
            out[7] = colorScheme.onSecondaryContainer.get(mergedCorePalette)
            out[8] = colorScheme.tertiary.get(mergedCorePalette)
            out[9] = colorScheme.onTertiary.get(mergedCorePalette)
            out[10] = colorScheme.tertiaryContainer.get(mergedCorePalette)
            out[11] = colorScheme.onTertiaryContainer.get(mergedCorePalette)
            out[12] = colorScheme.error.get(mergedCorePalette)
            out[13] = colorScheme.onError.get(mergedCorePalette)
            out[14] = colorScheme.errorContainer.get(mergedCorePalette)
            out[15] = colorScheme.onErrorContainer.get(mergedCorePalette)
            out[16] = colorScheme.surface.get(mergedCorePalette)
            out[17] = colorScheme.onSurface.get(mergedCorePalette)
            out[18] = colorScheme.onSurfaceVariant.get(mergedCorePalette)
            out[19] = colorScheme.outline.get(mergedCorePalette)
            out[20] = colorScheme.outlineVariant.get(mergedCorePalette)
            out[21] = colorScheme.surfaceContainerLowest.get(mergedCorePalette)
            out[22] = colorScheme.surfaceContainerLow.get(mergedCorePalette)
            out[23] = colorScheme.surfaceContainer.get(mergedCorePalette)
            out[24] = colorScheme.surfaceContainerHigh.get(mergedCorePalette)
            out[25] = colorScheme.surfaceContainerHighest.get(mergedCorePalette)
            out[26] = colorScheme.surfaceDim.get(mergedCorePalette)
            out[27] = colorScheme.surfaceBright.get(mergedCorePalette)
            out[28] = colorScheme.inverseOnSurface.get(mergedCorePalette)
            out[29] = colorScheme.inverseSurface.get(mergedCorePalette)
            out[30] = colorScheme.inversePrimary.get(mergedCorePalette)
            out[31] = colorScheme.surfaceTint.get(mergedCorePalette)
            out[32] = colorScheme.background.get(mergedCorePalette)
            out[33] = colorScheme.onBackground.get(mergedCorePalette)
            out[34] = colorScheme.scrim.get(mergedCorePalette)
            out[35] = colorScheme.surfaceVariant.get(mergedCorePalette)
            ColorSchemeDiskCache.put(context, cacheKey, out)
        }
        ColorScheme(
            primary = Color(c[0]),
            onPrimary = Color(c[1]),
            primaryContainer = Color(c[2]),
            onPrimaryContainer = Color(c[3]),
            secondary = Color(c[4]),
            onSecondary = Color(c[5]),
            secondaryContainer = Color(c[6]),
            onSecondaryContainer = Color(c[7]),
            tertiary = Color(c[8]),
            onTertiary = Color(c[9]),
            tertiaryContainer = Color(c[10]),
            onTertiaryContainer = Color(c[11]),
            error = Color(c[12]),
            onError = Color(c[13]),
            errorContainer = Color(c[14]),
            onErrorContainer = Color(c[15]),
            surface = Color(c[16]),
            onSurface = Color(c[17]),
            onSurfaceVariant = Color(c[18]),
            outline = Color(c[19]),
            outlineVariant = Color(c[20]),
            surfaceContainerLowest = Color(c[21]),
            surfaceContainerLow = Color(c[22]),
            surfaceContainer = Color(c[23]),
            surfaceContainerHigh = Color(c[24]),
            surfaceContainerHighest = Color(c[25]),
            surfaceDim = Color(c[26]),
            surfaceBright = Color(c[27]),
            inverseOnSurface = Color(c[28]),
            inverseSurface = Color(c[29]),
            inversePrimary = Color(c[30]),
            surfaceTint = Color(c[31]),
            background = Color(c[32]),
            onBackground = Color(c[33]),
            scrim = Color(c[34]),
            surfaceVariant = Color(c[35]),
        )
    }
}

@Composable
fun systemCorePalette(dark: Boolean): CorePalette {
    val uiSettings: UiSettings = koinInject()
    val dataStore: LauncherDataStore = koinInject()
    val compatModeColors by remember {
        uiSettings.compatModeColors
    }.collectAsState(dataStore.currentValue?.uiCompatModeColors ?: false)

    if (Build.VERSION.SDK_INT >= 31 && !compatModeColors) {
        val context = LocalContext.current
        return remember(context) {
            CorePalette(
                primary = ContextCompat.getColor(context, android.R.color.system_accent1_500),
                secondary = ContextCompat.getColor(context, android.R.color.system_accent2_500),
                tertiary = ContextCompat.getColor(context, android.R.color.system_accent3_500),
                neutral = ContextCompat.getColor(context, android.R.color.system_neutral1_500),
                neutralVariant = ContextCompat.getColor(context, android.R.color.system_neutral2_500),
                error = 0xFFB3261E.toInt(),
            )
        }
    }
    val wallpaperColors = LocalWallpaperColors.current
    return remember(wallpaperColors) {
        val corePalette = SchemeTonalSpot(
            Hct.fromInt(
                wallpaperColors.primary.toArgb()),
            dark,
            0.0,
            ColorSpec.SpecVersion.SPEC_2026,
        )
        CorePalette(
            primary = corePalette.primaryPaletteKeyColor,
            secondary = corePalette.secondaryPaletteKeyColor,
            tertiary = corePalette.tertiaryPaletteKeyColor,
            neutral = corePalette.neutralPaletteKeyColor,
            neutralVariant = corePalette.neutralVariantPaletteKeyColor,
            error = corePalette.errorPalette.keyColor.toInt(),
        )
    }
}
