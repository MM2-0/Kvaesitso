package de.mm20.launcher2.nativebridge

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

/**
 * Bridge to Zig-compiled native SIMD routines (`libkvaesitso_native.so`).
 * Loads lazily on first use so cold start pays zero dlopen cost until needed,
 * and falls back cleanly to pure Kotlin on host JVM unit tests.
 */
object NativeAccel {
    val isAvailable: Boolean by lazy {
        try {
            System.loadLibrary("kvaesitso_native")
            true
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    private external fun nativeFzfMaxScore(query: String): Int

    @JvmStatic
    private external fun nativeFzfNormalizedScore(query: String, target: String, maxScore: Int): Float

    @JvmStatic
    private external fun nativeScoreField(query: String, term: String, maxScore: Int): Float

    @JvmStatic
    private external fun nativeBatchScoreFields(
        query: String,
        terms: Array<String>,
        maxScore: Int,
        outScores: FloatArray,
    )

    @JvmStatic
    private external fun nativeAnalyzeToneMapping(bitmap: Bitmap): Long

    @JvmStatic
    private external fun nativeApplyMonochromeToneMap(
        bitmap: Bitmap,
        darkLuminance: Int,
        brightLuminance: Int,
        darkColor: Int,
        brightColor: Int,
    ): Boolean

    @JvmStatic
    private external fun nativeExtractDominantColor(bitmap: Bitmap): Int

    fun fzfMaxScore(query: String): Int? {
        if (!isAvailable) return null
        return nativeFzfMaxScore(query)
    }

    fun fzfNormalizedScore(query: String, target: String, maxScore: Int): Float? {
        if (!isAvailable) return null
        return nativeFzfNormalizedScore(query, target, maxScore)
    }

    fun scoreField(query: String, term: String, maxScore: Int): Float? {
        if (!isAvailable) return null
        return nativeScoreField(query, term, maxScore)
    }

    fun batchScoreFields(
        query: String,
        terms: Array<String>,
        maxScore: Int,
        outScores: FloatArray,
    ): Boolean {
        if (!isAvailable) return false
        nativeBatchScoreFields(query, terms, maxScore, outScores)
        return true
    }

    /**
     * Returns packed `(darkLuminance << 16) | brightLuminance`, or `-1L` if unavailable/unsupported.
     */
    fun analyzeToneMapping(bitmap: Bitmap): Long {
        if (!isAvailable) return -1L
        return nativeAnalyzeToneMapping(bitmap)
    }

    fun applyMonochromeToneMap(
        bitmap: Bitmap,
        darkLuminance: Int,
        brightLuminance: Int,
        darkColor: Int,
        brightColor: Int,
    ): Boolean {
        if (!isAvailable) return false
        return nativeApplyMonochromeToneMap(bitmap, darkLuminance, brightLuminance, darkColor, brightColor)
    }

    fun extractDominantColor(bitmap: Bitmap): Int {
        if (isAvailable) {
            val nativeColor = nativeExtractDominantColor(bitmap)
            if (nativeColor != 0) return nativeColor
        }
        return extractDominantColorFallback(bitmap)
    }

    /**
     * Pure-Kotlin Jaro-Winkler similarity (fallback for host JVM tests; matches com.aallam.similarity).
     */
    internal fun jaroWinklerFallback(s1: String, s2: String): Float {
        if (s1 == s2) return 1f
        if (s1.isEmpty() || s2.isEmpty()) return 0f

        val shorter = if (s1.length <= s2.length) s1 else s2
        val longer = if (s1.length <= s2.length) s2 else s1
        val sLen = shorter.length
        val lLen = longer.length
        val range = max(lLen / 2 - 1, 0)

        val matchIndexes = IntArray(sLen) { -1 }
        val matchFlags = BooleanArray(lLen)
        var matches = 0
        for (mi in 0 until sLen) {
            val c1 = shorter[mi]
            val xiStart = max(mi - range, 0)
            val xiEnd = min(mi + range + 1, lLen)
            for (xi in xiStart until xiEnd) {
                if (!matchFlags[xi] && c1 == longer[xi]) {
                    matchIndexes[mi] = xi
                    matchFlags[xi] = true
                    matches++
                    break
                }
            }
        }
        if (matches == 0) return 0f

        val ms1 = CharArray(matches)
        val ms2 = CharArray(matches)
        var si = 0
        for (i in 0 until sLen) {
            if (matchIndexes[i] != -1) {
                ms1[si++] = shorter[i]
            }
        }
        si = 0
        for (i in 0 until lLen) {
            if (matchFlags[i]) {
                ms2[si++] = longer[i]
            }
        }
        var transpositions = 0
        for (i in 0 until matches) {
            if (ms1[i] != ms2[i]) transpositions++
        }
        var prefix = 0
        val maxPrefix = min(4, sLen)
        for (i in 0 until maxPrefix) {
            if (s1[i] == s2[i]) prefix++ else break
        }

        val m = matches.toDouble()
        val jaro = (m / sLen + m / lLen + (m - (transpositions / 2)) / m) / 3.0
        if (jaro < 0.7) return jaro.toFloat()
        val p = min(0.1, 1.0 / lLen)
        return (jaro + p * prefix * (1.0 - jaro)).toFloat()
    }

    private fun extractDominantColorFallback(bitmap: Bitmap): Int {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return 0
        val stepX = max(1, w / 32)
        val stepY = max(1, h / 32)
        val hist = IntArray(4096)
        var bestBin = 0
        var bestCount = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                if ((px ushr 24) >= 128) {
                    val r = (px ushr 16) and 0xFF
                    val g = (px ushr 8) and 0xFF
                    val b = px and 0xFF
                    val bin = ((r ushr 4) shl 8) or ((g ushr 4) shl 4) or (b ushr 4)
                    val cnt = hist[bin] + 1
                    hist[bin] = cnt
                    if (cnt > bestCount) {
                        bestCount = cnt
                        bestBin = bin
                    }
                }
                x += stepX
            }
            y += stepY
        }
        if (bestCount == 0) return 0
        val r = ((bestBin ushr 8) and 0xF) * 17
        val g = ((bestBin ushr 4) and 0xF) * 17
        val b = (bestBin and 0xF) * 17
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
