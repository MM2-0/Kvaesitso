package de.mm20.launcher2.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withScale
import de.mm20.launcher2.ktx.drawWithColorFilter
import de.mm20.launcher2.nativebridge.NativeAccel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import palettes.TonalPalette
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import kotlin.math.roundToInt

sealed interface LauncherIcon

data class LauncherIconRenderSettings(
    val size: Int,
    val fgThemeColor: Int,
    val bgThemeColor: Int,
    val fgTone: Int,
    val bgTone: Int,
)

data class StaticLauncherIcon(
    val foregroundLayer: LauncherIconLayer,
    val backgroundLayer: LauncherIconLayer,
) : LauncherIcon {
    private var cachedBitmap: WeakReference<Bitmap>? = null
    private var cachedRenderSettings: LauncherIconRenderSettings? = null
    private var renderSemaphore = Semaphore(1)

    fun getCachedBitmap(settings: LauncherIconRenderSettings): Bitmap? {
        return if (cachedRenderSettings == settings) cachedBitmap?.get() else null
    }

    /**
     * Render this icon to a bitmap.
     */
    suspend fun render(settings: LauncherIconRenderSettings): Bitmap {
        val cachedBmp = cachedBitmap?.get()
        if (cachedRenderSettings == settings && cachedBmp != null) return cachedBmp
        val bmp = withContext(Dispatchers.Default) {
            renderSemaphore.withPermit {
                val bmp =
                    if (cachedBmp == null || cachedBmp.width != settings.size || cachedBmp.height != settings.size) {
                        Bitmap.createBitmap(settings.size, settings.size, Bitmap.Config.ARGB_8888)!!
                    } else cachedBmp
                val canvas = Canvas(bmp)
                canvas.drawRect(
                    Rect(0, 0, canvas.width, canvas.height), Paint().apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    })
                renderLayer(
                    canvas,
                    backgroundLayer,
                    settings.bgThemeColor,
                    settings.bgTone,
                    settings.fgThemeColor,
                    settings.bgThemeColor,
                )
                renderLayer(
                    canvas,
                    foregroundLayer,
                    settings.fgThemeColor,
                    settings.fgTone,
                    settings.fgThemeColor,
                    settings.bgThemeColor,
                )
                cachedBitmap = WeakReference(bmp)
                cachedRenderSettings = settings
                bmp
            }
        }
        return bmp
    }

    private fun renderLayer(
        canvas: Canvas,
        layer: LauncherIconLayer,
        themeColor: Int,
        tone: Int,
        monochromeDarkColor: Int,
        monochromeBrightColor: Int,
    ) {
        when(layer) {
            is ColorLayer -> {
                val paint = Paint()
                paint.color = if (layer.color == 0) themeColor else getTone(layer.color, tone)
                canvas.drawRect(Rect(0, 0, canvas.width, canvas.height), paint)
            }
            is StaticIconLayer -> {
                canvas.withScale(
                    layer.scale,
                    layer.scale,
                    canvas.width / 2f,
                    canvas.height / 2f,
                ) {
                    layer.icon.bounds = Rect(0, 0, canvas.width, canvas.height)
                    layer.icon.draw(canvas)
                }
            }
            is MonochromeIconLayer -> drawMonochromeLayer(
                canvas,
                layer,
                monochromeDarkColor,
                monochromeBrightColor,
            )
            is TintedIconLayer -> {
                val color = if (layer.color == 0) themeColor else getTone(layer.color, tone)
                canvas.withScale(
                    layer.scale,
                    layer.scale,
                    canvas.width / 2f,
                    canvas.height / 2f,
                ) {
                    layer.icon.bounds = Rect(0, 0, canvas.width, canvas.height)
                    layer.icon.drawWithColorFilter(canvas,
                        PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
                    )
                }
            }
            else -> {}
        }
    }

    /**
     * Based on the AOSP MonochromeIconFactory class,
     *
     * Copyright (C) 2024 The Android Open Source Project
     *
     * Licensed under the Apache License, Version 2.0 (the "License");
     * you may not use this file except in compliance with the License.
     * You may obtain a copy of the License at
     *
     *      http://www.apache.org/licenses/LICENSE-2.0
     *
     * Unless required by applicable law or agreed to in writing, software
     * distributed under the License is distributed on an "AS IS" BASIS,
     * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
     * See the License for the specific language governing permissions and
     * limitations under the License.
     *
     * Original source code: https://cs.android.com/android/platform/superproject/+/android-latest-release:frameworks/libs/systemui/iconloaderlib/src/com/android/launcher3/icons/MonochromeIconFactory.java;l=1?q=monochromeicon
     */
    private fun drawMonochromeLayer(
        canvas: Canvas,
        layer: MonochromeIconLayer,
        darkColor: Int,
        brightColor: Int,
    ) {
        val width = canvas.width
        val height = canvas.height
        val drawable = layer.icon
        val oldBounds = Rect(drawable.bounds)

        // Fast Zig native single-bitmap in-place path (eliminates 2 bitmaps, 1 draw, ColorMatrix, and 3 JVM arrays)
        if (NativeAccel.isAvailable) {
            val workBitmap = createBitmap(width, height)
            try {
                try {
                    drawable.setBounds(0, 0, width, height)
                    drawable.draw(Canvas(workBitmap))
                } finally {
                    drawable.bounds = oldBounds
                }
                val mapping = layer.toneMapping
                if (NativeAccel.applyMonochromeToneMap(
                        workBitmap,
                        mapping.darkLuminance,
                        mapping.brightLuminance,
                        darkColor,
                        brightColor,
                    )
                ) {
                    val destination = Rect(0, 0, width, height)
                    canvas.withScale(
                        layer.scale,
                        layer.scale,
                        width / 2f,
                        height / 2f,
                    ) {
                        drawBitmap(
                            workBitmap,
                            destination,
                            destination,
                            FILTER_BITMAP_PAINT,
                        )
                    }
                    return
                }
            } finally {
                workBitmap.recycle()
            }
        }

        val flatBitmap = createBitmap(width, height)
        val alphaBitmap = createBitmap(width, height, Bitmap.Config.ALPHA_8)
        val coverageBitmap = createBitmap(width, height)
        try {
            try {
                drawable.setBounds(0, 0, width, height)
                Canvas(flatBitmap).apply {
                    drawColor(Color.BLACK)
                    drawable.draw(this)
                }
                drawable.draw(Canvas(coverageBitmap))
            } finally {
                drawable.bounds = oldBounds
            }

            val matrix = ColorMatrix().apply {
                val values = array
                values[15] = .3333f
                values[16] = .3333f
                values[17] = .3333f
                values[18] = 0f
                values[19] = 0f
            }
            Canvas(alphaBitmap).drawBitmap(
                flatBitmap,
                0f,
                0f,
                Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(matrix)
                },
            )

            val rowBytes = alphaBitmap.rowBytes
            val maskPixels = ByteArray(rowBytes * height)
            val buffer = ByteBuffer.wrap(maskPixels)
            alphaBitmap.copyPixelsToBuffer(buffer)

            val coveragePixels = IntArray(width * height)
            coverageBitmap.getPixels(coveragePixels, 0, width, 0, 0, width, height)
            val mapping = layer.toneMapping
            val sourceRange = mapping.brightLuminance - mapping.darkLuminance
            val colorMap = IntArray(256) {
                interpolateColor(darkColor, brightColor, it / 255f)
            }
            val outputPixels = IntArray(width * height)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val coverage = Color.alpha(coveragePixels[y * width + x])
                    val mask = maskPixels[y * rowBytes + x].toInt() and 0xff
                    val mappedLuminance = if (sourceRange == 0) {
                        128
                    } else {
                        val position = (
                            (mask - mapping.darkLuminance).toFloat() / sourceRange
                            ).coerceIn(0f, 1f)
                        val contrastPosition = position * position * (3f - 2f * position)
                        (contrastPosition * 255f).roundToInt()
                    }
                    val color = colorMap[mappedLuminance]
                    val alpha = coverage * Color.alpha(color) / 255
                    outputPixels[y * width + x] = (color and 0x00ffffff) or (alpha shl 24)
                }
            }
            flatBitmap.setPixels(outputPixels, 0, width, 0, 0, width, height)

            val destination = Rect(0, 0, width, height)
            canvas.withScale(
                layer.scale,
                layer.scale,
                width / 2f,
                height / 2f,
            ) {
                drawBitmap(
                    flatBitmap,
                    destination,
                    destination,
                    Paint(Paint.FILTER_BITMAP_FLAG),
                )
            }
        } finally {
            flatBitmap.recycle()
            alphaBitmap.recycle()
            coverageBitmap.recycle()
        }
    }

    private fun interpolateColor(start: Int, end: Int, fraction: Float): Int {
        val amount = fraction.coerceIn(0f, 1f)
        fun interpolate(startChannel: Int, endChannel: Int): Int =
            (startChannel + (endChannel - startChannel) * amount)
                .roundToInt()
                .coerceIn(0, 255)

        return Color.argb(
            interpolate(Color.alpha(start), Color.alpha(end)),
            interpolate(Color.red(start), Color.red(end)),
            interpolate(Color.green(start), Color.green(end)),
            interpolate(Color.blue(start), Color.blue(end)),
        )
    }

    private fun getTone(argb: Int, tone: Int): Int {
        val key = (argb.toLong() shl 8) or (tone.toLong() and 0xFFL)
        return toneCache.getOrPut(key) {
            TonalPalette.fromInt(argb).tone(tone)
        }
    }

    companion object {
        private val FILTER_BITMAP_PAINT = Paint(Paint.FILTER_BITMAP_FLAG)
        private val toneCache = java.util.concurrent.ConcurrentHashMap<Long, Int>(64)
    }
}

interface DynamicLauncherIcon : LauncherIcon {
    suspend fun getIcon(time: Long): StaticLauncherIcon
}