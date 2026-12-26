package de.mm20.launcher2.icons

import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import de.mm20.launcher2.search.TelosIconPalette
import de.mm20.launcher2.search.TelosIconThemeEngine

data class BuiltInAppIconSpec(
    val packageName: String,
    val category: String,
    val palette: TelosIconPalette,
)

/**
 * Built-in Telos 2026 Icon Pack & Universal Smart Auto-Theming registry.
 * Maps popular global and Greek Android apps to curated 2026 Light Gradient / Dark Obsidian
 * palettes, and wraps any unthemed Android app's monochrome/adaptive foreground into matching
 * Telos tiles when Universal Auto-Theming is enabled.
 */
object TelosBuiltInIconPack {

    private val APP_SPECS: Map<String, BuiltInAppIconSpec> = listOf(
        // Messaging & Social
        BuiltInAppIconSpec("com.whatsapp", "Social", TelosIconPalette(0xFF25D366.toInt(), 0xFF128C7E.toInt(), 0xFF4ADE80.toInt())),
        BuiltInAppIconSpec("com.viber.voip", "Social", TelosIconPalette(0xFF7360F2.toInt(), 0xFF4C1D95.toInt(), 0xFFA78BFA.toInt())),
        BuiltInAppIconSpec("com.facebook.orca", "Social", TelosIconPalette(0xFF0084FF.toInt(), 0xFF0052CC.toInt(), 0xFF60A5FA.toInt())),
        BuiltInAppIconSpec("org.telegram.messenger", "Social", TelosIconPalette(0xFF26A5E4.toInt(), 0xFF0284C7.toInt(), 0xFF38BDF8.toInt())),
        BuiltInAppIconSpec("org.thoughtcrime.securesms", "Social", TelosIconPalette(0xFF3A76F0.toInt(), 0xFF1D4ED8.toInt(), 0xFF60A5FA.toInt())),
        BuiltInAppIconSpec("com.instagram.android", "Social", TelosIconPalette(0xFFE1306C.toInt(), 0xFF833AB4.toInt(), 0xFFF472B6.toInt())),
        BuiltInAppIconSpec("com.zhiliaoapp.musically", "Social", TelosIconPalette(0xFFFF0050.toInt(), 0xFF111827.toInt(), 0xFFFB7185.toInt())),
        BuiltInAppIconSpec("com.twitter.android", "Social", TelosIconPalette(0xFF1E293B.toInt(), 0xFF0F172A.toInt(), 0xFFE2E8F0.toInt())),
        BuiltInAppIconSpec("com.reddit.frontpage", "Social", TelosIconPalette(0xFFFF4500.toInt(), 0xFFC2410C.toInt(), 0xFFFB923C.toInt())),
        BuiltInAppIconSpec("com.discord", "Social", TelosIconPalette(0xFF5865F2.toInt(), 0xFF3730A3.toInt(), 0xFF818CF8.toInt())),

        // Google & Browsers
        BuiltInAppIconSpec("com.android.chrome", "Browser", TelosIconPalette(0xFF4285F4.toInt(), 0xFF1D4ED8.toInt(), 0xFF60A5FA.toInt())),
        BuiltInAppIconSpec("org.mozilla.firefox", "Browser", TelosIconPalette(0xFFFF7139.toInt(), 0xFF9A3412.toInt(), 0xFFFB923C.toInt())),
        BuiltInAppIconSpec("com.brave.browser", "Browser", TelosIconPalette(0xFFFB542B.toInt(), 0xFFC2410C.toInt(), 0xFFFD8A5E.toInt())),
        BuiltInAppIconSpec("com.google.android.gm", "Mail", TelosIconPalette(0xFFEA4335.toInt(), 0xFFB91C1C.toInt(), 0xFFF87171.toInt())),
        BuiltInAppIconSpec("com.google.android.apps.maps", "Maps", TelosIconPalette(0xFF34A853.toInt(), 0xFF15803D.toInt(), 0xFF4ADE80.toInt())),
        BuiltInAppIconSpec("com.google.android.apps.docs", "Cloud", TelosIconPalette(0xFF3B82F6.toInt(), 0xFF1D4ED8.toInt(), 0xFF60A5FA.toInt())),
        BuiltInAppIconSpec("com.google.android.apps.photos", "Media", TelosIconPalette(0xFFF59E0B.toInt(), 0xFFD97706.toInt(), 0xFFFBBF24.toInt())),

        // Media & Streaming
        BuiltInAppIconSpec("com.spotify.music", "Media", TelosIconPalette(0xFF1DB954.toInt(), 0xFF15803D.toInt(), 0xFF4ADE80.toInt())),
        BuiltInAppIconSpec("com.netflix.mediaclient", "Media", TelosIconPalette(0xFFE50914.toInt(), 0xFF991B1B.toInt(), 0xFFF87171.toInt())),
        BuiltInAppIconSpec("com.disney.disneyplus", "Media", TelosIconPalette(0xFF113CCF.toInt(), 0xFF1E1B4B.toInt(), 0xFF60A5FA.toInt())),
        BuiltInAppIconSpec("com.stremio.one", "Media", TelosIconPalette(0xFF7C3AED.toInt(), 0xFF4C1D95.toInt(), 0xFFA78BFA.toInt())),

        // Greek & European Everyday / Banking / Telecom
        BuiltInAppIconSpec("com.revolut.revolut", "Finance", TelosIconPalette(0xFF0075EB.toInt(), 0xFF1E3A8A.toInt(), 0xFF60A5FA.toInt())),
        BuiltInAppIconSpec("gr.eurobank.mobile", "Finance", TelosIconPalette(0xFFDC2626.toInt(), 0xFF7F1D1D.toInt(), 0xFFF87171.toInt())),
        BuiltInAppIconSpec("gr.alpha.mobile", "Finance", TelosIconPalette(0xFF1D4ED8.toInt(), 0xFF1E3A8A.toInt(), 0xFF93C5FD.toInt())),
        BuiltInAppIconSpec("gr.winbank.mobile", "Finance", TelosIconPalette(0xFFEAB308.toInt(), 0xFF854D0E.toInt(), 0xFFFDE047.toInt())),
        BuiltInAppIconSpec("gr.nbg.mobilebanking", "Finance", TelosIconPalette(0xFF0891B2.toInt(), 0xFF164E63.toInt(), 0xFF22D3EE.toInt())),
        BuiltInAppIconSpec("gr.gov.wallet", "Utility", TelosIconPalette(0xFF0284C7.toInt(), 0xFF0C4A6E.toInt(), 0xFF38BDF8.toInt())),
        BuiltInAppIconSpec("com.e_food.android", "Food", TelosIconPalette(0xFFEF4444.toInt(), 0xFFB91C1C.toInt(), 0xFFF87171.toInt())),
        BuiltInAppIconSpec("com.wolt.android", "Food", TelosIconPalette(0xFF009DE0.toInt(), 0xFF0369A1.toInt(), 0xFF38BDF8.toInt())),
        BuiltInAppIconSpec("gr.skroutz.app", "Shopping", TelosIconPalette(0xFFF97316.toInt(), 0xFFC2410C.toInt(), 0xFFFB923C.toInt())),
        BuiltInAppIconSpec("gr.cosmote.mycosmote", "Telecom", TelosIconPalette(0xFF84CC16.toInt(), 0xFF3F6212.toInt(), 0xFFA3E635.toInt())),
        BuiltInAppIconSpec("gr.nova.myaccount", "Telecom", TelosIconPalette(0xFF0EA5E9.toInt(), 0xFF1D4ED8.toInt(), 0xFF38BDF8.toInt())),
        BuiltInAppIconSpec("com.vodafone.mcare", "Telecom", TelosIconPalette(0xFFE60000.toInt(), 0xFF991B1B.toInt(), 0xFFF87171.toInt())),

        // Power Tools & VPN
        BuiltInAppIconSpec("moe.shizuku.privileged.api", "System", TelosIconPalette(0xFF6366F1.toInt(), 0xFF312E81.toInt(), 0xFFA5B4FC.toInt())),
        BuiltInAppIconSpec("com.surfshark.vpnclient.android", "VPN", TelosIconPalette(0xFF14B8A6.toInt(), 0xFF115E59.toInt(), 0xFF2DD4BF.toInt())),
        BuiltInAppIconSpec("ch.protonvpn.android", "VPN", TelosIconPalette(0xFF6D4AFF.toInt(), 0xFF4C1D95.toInt(), 0xFFA78BFA.toInt())),
    ).associateBy { it.packageName }

    fun specForPackage(packageName: String): BuiltInAppIconSpec? = APP_SPECS[packageName]

    fun supportedPackageCount(): Int = APP_SPECS.size

    /**
     * Fast O(N) dominant brand color extraction over a small downsampled pixel buffer (e.g. 24x24).
     * Ignores transparent, near-white, near-black, and low-saturation pixels so the resulting
     * Rondo/Numix plate matches the app's true brand hue. Pure Kotlin for JVM unit testability.
     */
    fun extractDominantBrandColor(
        pixels: IntArray,
        fallbackArgb: Int = 0xFF38BDF8.toInt(),
    ): Int {
        if (pixels.isEmpty()) return fallbackArgb
        // Quantize hue into 24 buckets (15 degrees each) and accumulate saturation-weighted RGB.
        val bucketWeight = FloatArray(24)
        val bucketR = FloatArray(24)
        val bucketG = FloatArray(24)
        val bucketB = FloatArray(24)

        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 160) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF

            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            val delta = maxC - minC
            if (maxC < 36 || minC > 225) continue // skip near-black / near-white
            val sat = if (maxC == 0) 0f else delta.toFloat() / maxC.toFloat()
            if (sat < 0.22f) continue // skip neutral grays

            val hue = when {
                delta == 0 -> 0f
                maxC == r -> 60f * (((g - b).toFloat() / delta) % 6f)
                maxC == g -> 60f * (((b - r).toFloat() / delta) + 2f)
                else -> 60f * (((r - g).toFloat() / delta) + 4f)
            }.let { if (it < 0f) it + 360f else it }

            val bucket = ((hue / 15f).toInt()).coerceIn(0, 23)
            val weight = sat * sat * (a / 255f)
            bucketWeight[bucket] += weight
            bucketR[bucket] += r * weight
            bucketG[bucket] += g * weight
            bucketB[bucket] += b * weight
        }

        var bestBucket = -1
        var bestWeight = 0f
        for (i in 0 until 24) {
            if (bucketWeight[i] > bestWeight) {
                bestWeight = bucketWeight[i]
                bestBucket = i
            }
        }
        if (bestBucket < 0 || bestWeight <= 0f) return fallbackArgb

        val r = kotlin.math.round(bucketR[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val g = kotlin.math.round(bucketG[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val b = kotlin.math.round(bucketB[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Renders a tiny 24x24 sample of [drawable] (~0.3ms) and extracts its dominant brand color.
     */
    fun extractBrandColorFromDrawable(
        drawable: Drawable,
        fallbackArgb: Int = 0xFF38BDF8.toInt(),
    ): Int {
        return runCatching {
            val sampleSize = 24
            val bmp = android.graphics.Bitmap.createBitmap(
                sampleSize,
                sampleSize,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            val canvas = android.graphics.Canvas(bmp)
            val prevBounds = android.graphics.Rect(drawable.bounds)
            drawable.setBounds(0, 0, sampleSize, sampleSize)
            drawable.draw(canvas)
            drawable.bounds = prevBounds
            val pixels = IntArray(sampleSize * sampleSize)
            bmp.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
            bmp.recycle()
            extractDominantBrandColor(pixels, fallbackArgb)
        }.getOrDefault(fallbackArgb)
    }

    /**
     * Synthesizes a Rondo/Numix 2026 [StaticLauncherIcon] on the fly for ANY Android app:
     * - Tier 1: Uses curated palette if [packageName] is in [APP_SPECS]
     * - Tier 2: Uses API 33+ monochrome layer (tinted, 1.14x) or AdaptiveIconDrawable foreground (1.14x)
     * - Tier 3: Wraps legacy non-adaptive drawable (0.86x) onto a brand-color Rondo/Numix gradient plate
     */
    fun synthesizeAppIcon(
        context: Context,
        packageName: String,
        sourceIcon: Drawable,
        fallbackSeedArgb: Int = 0xFF38BDF8.toInt(),
    ): StaticLauncherIcon? {
        if (!TelosIconThemeEngine.isUniversalAutoThemeEnabled(context)) return null

        val palette = specForPackage(packageName)?.palette
            ?: TelosIconThemeEngine.paletteFromSeed(
                extractBrandColorFromDrawable(sourceIcon, fallbackSeedArgb)
            )
        val colors = TelosIconThemeEngine.resolveColors(
            palette = palette,
            style = TelosIconThemeEngine.getStyle(context),
            isSystemDark = TelosIconThemeEngine.isSystemDarkMode(context),
        )
        val background = StaticIconLayer(TelosIconThemeEngine.createBackgroundDrawable(colors), 1.0f)

        // Tier 2a: Adaptive monochrome layer (API 33+)
        val monochrome = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && sourceIcon is AdaptiveIconDrawable) {
            sourceIcon.monochrome
        } else {
            null
        }
        if (monochrome != null) {
            return StaticLauncherIcon(
                foregroundLayer = StaticIconLayer(TelosIconThemeEngine.tintForegroundDrawable(monochrome, colors), 1.14f),
                backgroundLayer = background,
            )
        }

        // Tier 2b: Adaptive foreground layer (API 26+)
        if (sourceIcon is AdaptiveIconDrawable) {
            val fg = sourceIcon.foreground
            if (fg != null) {
                return StaticLauncherIcon(
                    foregroundLayer = StaticIconLayer(fg, 1.14f),
                    backgroundLayer = background,
                )
            }
        }

        // Tier 3: Legacy / non-adaptive icon framed cleanly on the Rondo/Numix plate
        return StaticLauncherIcon(
            foregroundLayer = StaticIconLayer(sourceIcon, 0.86f),
            backgroundLayer = background,
        )
    }

    /** Backwards-compatible alias for [synthesizeAppIcon]. */
    fun themeAppDrawable(
        context: Context,
        packageName: String,
        sourceIcon: Drawable,
        fallbackSeedArgb: Int = 0xFF38BDF8.toInt(),
    ): StaticLauncherIcon? = synthesizeAppIcon(context, packageName, sourceIcon, fallbackSeedArgb)
}
