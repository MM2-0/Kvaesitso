package de.mm20.launcher2.ui.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.location.Location
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.exifinterface.media.ExifInterface
import de.mm20.launcher2.ui.media.photos.PhotoExif
import de.mm20.launcher2.ui.media.photos.photoFilterMatrix
import java.io.File
import kotlin.math.roundToInt

internal data class CameraPhotoOptions(
    val aspect: Float? = null,
    val watermark: String? = null,
    val filter: Int = 0,
    val highResolution: Boolean = false,
    val effect: CameraPhotoEffect = CameraPhotoEffect.None,
    val focusY: Float = .5f,
    val lut: CameraColorLut? = null,
    val brackets: List<File> = emptyList(),
)

internal fun encodeCameraPhoto(
    source: File,
    target: File,
    format: String,
    keepExif: Boolean,
    location: Location?,
    options: CameraPhotoOptions,
) {
    val exif = ExifInterface(source)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(source.path, bounds)
    val decode = BitmapFactory.Options().apply {
        inMutable = options.brackets.isNotEmpty()
        inSampleSize = CameraImageSizing.sampleSize(bounds.outWidth, bounds.outHeight,
            if (inMutable) 3_000_000 else if (options.highResolution) 16_000_000 else 5_000_000)
    }
    val bitmap = checkNotNull(BitmapFactory.decodeFile(source.path, decode)) { "Image decode failed" }

    try {
        if (options.brackets.isNotEmpty()) fuseCameraBracket(bitmap, options.brackets, decode.inSampleSize)
        val matrix = Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        val orientedBounds = RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        matrix.mapRect(orientedBounds)
        val crop = cameraCenterCrop(orientedBounds.width().roundToInt(), orientedBounds.height().roundToInt(), options.aspect)
        matrix.postTranslate(-orientedBounds.left - crop.left, -orientedBounds.top - crop.top)
        val result = Bitmap.createBitmap(crop.width, crop.height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(result)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            if (options.filter != 0) paint.colorFilter = ColorMatrixColorFilter(photoFilterMatrix(options.filter))
            canvas.drawBitmap(bitmap, matrix, paint)
            options.lut?.let { lut ->
                val row = IntArray(result.width)
                for (y in 0 until result.height) {
                    result.getPixels(row, 0, row.size, 0, y, row.size, 1)
                    for (x in row.indices) row[x] = lut.transform(row[x])
                    result.setPixels(row, 0, row.size, 0, y, row.size, 1)
                }
            }
            applyCameraPhotoEffect(result, options.effect, options.focusY)
            options.watermark?.let { drawCameraWatermark(canvas, cameraWatermarkText(it)) }
            val type = when (format) {
                "PNG" -> Bitmap.CompressFormat.PNG
                "WebP" -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            target.outputStream().use { check(result.compress(type, 95, it)) { "Image encode failed" } }
            if (format == "JPEG" && keepExif) {
                ExifInterface(target).apply {
                    PhotoExif.tags.forEach { (_, tag) -> exif.getAttribute(tag)?.let { setAttribute(tag, it) } }
                    setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                    location?.let(::setGpsInfo)
                    saveAttributes()
                }
            }
        } finally { result.recycle() }
    } finally { bitmap.recycle() }
}

private fun drawCameraWatermark(canvas: Canvas, text: String) {
    val shortSide = minOf(canvas.width, canvas.height)
    if (shortSide < 24) return
    val margin = shortSide * 0.034f
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = shortSide * 0.034f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(textSize * 0.22f, 0f, textSize * 0.09f, Color.BLACK)
    }
    val width = (canvas.width - 4 * margin).toInt().coerceAtLeast(1)
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
        .setTextDirection(android.text.TextDirectionHeuristics.LTR)
        .setIncludePad(false)
        .setMaxLines(2)
        .setEllipsize(android.text.TextUtils.TruncateAt.END)
        .build()
    canvas.save()
    canvas.translate(canvas.width - margin - width, canvas.height - margin - layout.height)
    layout.draw(canvas)
    canvas.restore()
}
