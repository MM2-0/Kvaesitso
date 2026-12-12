package de.mm20.launcher2.icons.transformations

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.Rect
import android.util.Log
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withScale
import de.mm20.launcher2.icons.ClockLayer
import de.mm20.launcher2.icons.ColorLayer
import de.mm20.launcher2.icons.LauncherIconLayer
import de.mm20.launcher2.icons.MonochromeIconLayer
import de.mm20.launcher2.icons.MonochromeToneMapping
import de.mm20.launcher2.icons.StaticIconLayer
import de.mm20.launcher2.icons.StaticLauncherIcon
import de.mm20.launcher2.icons.TextLayer
import de.mm20.launcher2.icons.TintedClockLayer
import de.mm20.launcher2.icons.TintedIconLayer
import de.mm20.launcher2.nativebridge.NativeAccel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class ForceThemedIconTransformation : LauncherIconTransformation {
    companion object {
        private const val ANALYSIS_SIZE = 96
    }

    private val analysisLock = Mutex()
    private val analysisBitmap by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        createBitmap(ANALYSIS_SIZE, ANALYSIS_SIZE)
    }
    private val analysisCanvas by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        Canvas(analysisBitmap)
    }

    override suspend fun transform(icon: StaticLauncherIcon): StaticLauncherIcon {
        val bg = icon.backgroundLayer
        val fg = icon.foregroundLayer

        if (bg is ColorLayer && bg.color == 0) {
            return icon
        }

        if (fg is StaticIconLayer && bg is StaticIconLayer) {
            val toneMapping = withContext(Dispatchers.Default) {
                analyzeToneMapping(fg, bg)
            }
            return StaticLauncherIcon(
                foregroundLayer = MonochromeIconLayer(
                    icon = fg.icon,
                    scale = fg.scale,
                    toneMapping = toneMapping,
                ),
                backgroundLayer = MonochromeIconLayer(
                    icon = bg.icon,
                    scale = bg.scale,
                    toneMapping = toneMapping,
                ),
            )
        }

        return StaticLauncherIcon(
            foregroundLayer = asThemed(icon.foregroundLayer),
            backgroundLayer = ColorLayer(0),
        )
    }

    private fun asThemed(layer: LauncherIconLayer): LauncherIconLayer {
        return when (layer) {
            is ClockLayer -> TintedClockLayer(
                scale = layer.scale,
                defaultHour = layer.defaultHour,
                defaultMinute = layer.defaultMinute,
                defaultSecond = layer.defaultSecond,
                sublayers = layer.sublayers,
            )

            is ColorLayer -> layer.copy(color = 0)
            is StaticIconLayer -> TintedIconLayer(
                icon = layer.icon,
                scale = layer.scale / 1.2f,
                color = 0,
            )
            is TextLayer -> layer.copy(color = 0)
            else -> layer
        }
    }

    private suspend fun analyzeToneMapping(
        foreground: StaticIconLayer,
        background: StaticIconLayer,
    ): MonochromeToneMapping = analysisLock.withLock {
        val bitmap = analysisBitmap
        val canvas = analysisCanvas
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        drawForAnalysis(canvas, background)
        drawForAnalysis(canvas, foreground)

        val packed = NativeAccel.analyzeToneMapping(bitmap)
        if (packed >= 0L) {
            val dark = ((packed ushr 16) and 0xFFFFL).toInt()
            val bright = (packed and 0xFFFFL).toInt()
            return@withLock MonochromeToneMapping(dark, bright)
        }

        val pixels = IntArray(ANALYSIS_SIZE * ANALYSIS_SIZE)
        bitmap.getPixels(pixels, 0, ANALYSIS_SIZE, 0, 0, ANALYSIS_SIZE, ANALYSIS_SIZE)
        var darkest = 255
        var brightest = 0
        var sum = 0
        for (pixel in pixels) {
            if (Color.alpha(pixel) == 0) continue
            val luminance = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3
            darkest = minOf(darkest, luminance)
            brightest = maxOf(brightest, luminance)

            sum += luminance
        }

        val avg = sum / pixels.size

        if (avg > darkest + (brightest - darkest) / 2) {
            MonochromeToneMapping(darkest, brightest)
        } else {
            MonochromeToneMapping(brightest, darkest)
        }
    }

    private fun drawForAnalysis(canvas: Canvas, layer: StaticIconLayer) {
        val oldBounds = Rect(layer.icon.bounds)
        try {
            canvas.withScale(
                layer.scale,
                layer.scale,
                canvas.width / 2f,
                canvas.height / 2f,
            ) {
                layer.icon.bounds = Rect(0, 0, canvas.width, canvas.height)
                layer.icon.draw(this)
            }
        } finally {
            layer.icon.bounds = oldBounds
        }
    }
}
