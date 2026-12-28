package de.mm20.launcher2.ui.camera

import java.io.InputStream
import kotlin.math.roundToInt

/** Display-referred RGB .cube table, red coordinate varying fastest. */
internal class CameraColorLut private constructor(val size: Int, private val values: FloatArray) {
    fun gridColor(r: Int, g: Int, b: Int): Int {
        val start = 3 * (r + size * (g + size * b))
        var pixel = 0xff000000.toInt()
        for (channel in 0..2) pixel = pixel or ((values[start + channel].coerceIn(0f, 1f) * 255).roundToInt() shl (16 - 8 * channel))
        return pixel
    }
    private val low = IntArray(256) { (it * (size - 1) / 255).coerceAtMost(size - 2) }
    private val fraction = FloatArray(256) { it * (size - 1) / 255f - low[it] }

    internal fun transform(pixel: Int): Int {
        val r = pixel ushr 16 and 255
        val g = pixel ushr 8 and 255
        val b = pixel and 255
        val base = 3 * (low[r] + size * (low[g] + size * low[b]))
        val green = 3 * size
        val blue = green * size
        fun redMix(i: Int) = values[i] + fraction[r] * (values[i + 3] - values[i])
        fun plane(i: Int): Float {
            val a = redMix(i)
            return a + fraction[g] * (redMix(i + green) - a)
        }
        var result = pixel and 0xff000000.toInt()
        for (channel in 0..2) {
            val a = plane(base + channel)
            val v = a + fraction[b] * (plane(base + blue + channel) - a)
            result = result or ((v.coerceIn(0f, 1f) * 255).roundToInt() shl (16 - 8 * channel))
        }
        return result
    }

    companion object {
        private val whitespace = Regex("\\s+")
        fun read(stream: InputStream): CameraColorLut {
            val buffer = ByteArray(2 * 1024 * 1024 + 1)
            var length = 0
            while (length < buffer.size) {
                val count = stream.read(buffer, length, buffer.size - length)
                if (count < 0) break
                require(count > 0)
                length += count
            }
            require(length < buffer.size)
            var size = 0
            var data = FloatArray(0)
            var index = 0
            for (line in buffer.decodeToString(0, length).lineSequence()) {
                val content = line.substringBefore('#').trim()
                if (content.isEmpty()) continue
                val fields = content.split(whitespace)
                when (fields.first()) {
                    "TITLE" -> Unit
                    "LUT_3D_SIZE" -> {
                        require(size == 0 && fields.size == 2)
                        size = fields[1].toInt()
                        require(size in 2..33)
                        data = FloatArray(3 * size * size * size)
                    }
                    "DOMAIN_MIN", "DOMAIN_MAX" -> {
                        val expected = if (fields.first() == "DOMAIN_MIN") 0f else 1f
                        require(fields.size == 4 && fields.drop(1).all { it.toFloat() == expected })
                    }
                    else -> {
                        require(fields.size == 3 && index + 3 <= data.size)
                        for (field in fields) data[index++] = field.toFloat().also { require(it.isFinite() && it in -16f..16f) }
                    }
                }
            }
            require(size >= 2 && index == data.size)
            return CameraColorLut(size, data)
        }
    }
}
