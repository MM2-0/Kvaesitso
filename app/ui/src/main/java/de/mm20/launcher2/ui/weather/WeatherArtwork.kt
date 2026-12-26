package de.mm20.launcher2.ui.weather

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.mm20.launcher2.ui.component.weather.WeatherIcon
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val LocalFlatWeatherIcons = compositionLocalOf { false }

/** Animated scalable weather artwork; sun rays rotate, clouds drift, rain/snow fall, and lightning flashes. */
@Composable
internal fun WeatherArtwork(
    icon: WeatherIcon,
    night: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val flat = LocalFlatWeatherIcons.current
    val infinite = rememberInfiniteTransition(label = "weatherArtwork")
    val slowPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing), RepeatMode.Restart),
        label = "weatherSlowPhase",
    )
    val dropPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "weatherDropPhase",
    )
    val flashPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "weatherFlashPhase",
    )

    Canvas(if (description == null) modifier else modifier.semantics { contentDescription = description }) {
        val factor = size.minDimension / 100f
        scale(factor, pivot = Offset.Zero) {
            val sun = icon in setOf(WeatherIcon.Clear, WeatherIcon.PartlyCloudy, WeatherIcon.Haze, WeatherIcon.ExtremeHeat)
            val cloud = icon in setOf(WeatherIcon.PartlyCloudy, WeatherIcon.Overcast, WeatherIcon.LightRain, WeatherIcon.Rain, WeatherIcon.HeavyRain, WeatherIcon.Snow, WeatherIcon.Sleet, WeatherIcon.Hail, WeatherIcon.Thunder, WeatherIcon.Thunderstorm, WeatherIcon.Fog)
            val storm = icon in setOf(WeatherIcon.Thunder, WeatherIcon.Thunderstorm, WeatherIcon.HeavyRain)
            val origin = if (cloud) Offset(68f, 30f) else Offset(50f, 45f)
            val cloudDriftX = sin(slowPhase.toDouble()).toFloat() * 3.2f
            val moonDriftY = sin(slowPhase.toDouble()).toFloat() * 2.2f

            if (sun) {
                if (night) {
                    val mo = Offset(origin.x, origin.y + moonDriftY)
                    val moon = Path().apply {
                        moveTo(mo.x + 7, mo.y - 18); cubicTo(mo.x - 13, mo.y - 17, mo.x - 21, mo.y + 2, mo.x - 9, mo.y + 15)
                        cubicTo(mo.x, mo.y + 24, mo.x + 16, mo.y + 19, mo.x + 20, mo.y + 9)
                        cubicTo(mo.x + 3, mo.y + 12, mo.x - 1, mo.y - 4, mo.x + 7, mo.y - 18); close()
                    }
                    drawPath(moon, Color(0xFFB7C8FF))
                } else {
                    val rayPulse = 1f + sin(slowPhase.toDouble() * 2.0).toFloat() * 0.08f
                    for (i in 0 until 8) {
                        val angle = i * PI / 4 + slowPhase * 0.25
                        val from = Offset(origin.x + cos(angle).toFloat() * 22f, origin.y + sin(angle).toFloat() * 22f)
                        val to = Offset(origin.x + cos(angle).toFloat() * (29f * rayPulse), origin.y + sin(angle).toFloat() * (29f * rayPulse))
                        drawLine(Color(0xFFFFB33F), from, to, strokeWidth = 4f, cap = StrokeCap.Round)
                    }
                    if (flat) drawCircle(Color(0xFFFFB33F), 18f, origin)
                    else drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE893), Color(0xFFFFA62B)), origin, 22f), 18f, origin)
                }
            }
            if (cloud) {
                val top = if (storm) Color(0xFF8797B5) else Color(0xFFF2F7FF)
                val bottom = if (storm) Color(0xFF475A7E) else Color(0xFF9FB7D4)
                val brush = if (flat) SolidColor(if (storm) Color(0xFF778AA7) else Color(0xFFA4B8D3))
                else Brush.verticalGradient(listOf(top, bottom), 20f, 72f)
                drawCircle(brush, 19f, Offset(40f + cloudDriftX, 44f))
                drawCircle(brush, 24f, Offset(58f + cloudDriftX, 40f))
                drawCircle(brush, 17f, Offset(76f + cloudDriftX, 49f))
                drawRoundRect(brush, Offset(21f + cloudDriftX, 45f), Size(70f, 24f), CornerRadius(12f))
            }
            if (icon in setOf(WeatherIcon.LightRain, WeatherIcon.Rain, WeatherIcon.HeavyRain, WeatherIcon.Sleet, WeatherIcon.Thunderstorm)) {
                val drops = if (icon == WeatherIcon.LightRain) 2 else 3
                repeat(drops) { i ->
                    val p = (dropPhase + i * 0.33f) % 1f
                    val x = 35f + i * 16f - p * 4f
                    val y = 70f + p * 16f
                    val alpha = (1f - kotlin.math.abs(p - 0.5f) * 1.8f).coerceIn(0.25f, 1f)
                    drawLine(Color(0xFF3188DF).copy(alpha = alpha), Offset(x, y), Offset(x - 3.5f, y + 10f), strokeWidth = 4.5f, cap = StrokeCap.Round)
                }
            }
            if (icon == WeatherIcon.Snow || icon == WeatherIcon.Sleet || icon == WeatherIcon.ExtremeCold) {
                val baseY = if (icon == WeatherIcon.ExtremeCold) 46f else 72f
                listOf(38f, 60f, 78f).forEachIndexed { idx, xBase ->
                    val p = (dropPhase + idx * 0.31f) % 1f
                    val x = xBase + sin((slowPhase + idx).toDouble()).toFloat() * 3f
                    val y = baseY + p * 14f
                    val alpha = (1f - p * 0.65f).coerceIn(0.3f, 1f)
                    for (i in 0..2) {
                        val angle = i * PI / 3 + slowPhase * 0.3
                        val dx = cos(angle).toFloat() * 6; val dy = sin(angle).toFloat() * 6
                        drawLine(Color(0xFF52A8E9).copy(alpha = alpha), Offset(x - dx, y - dy), Offset(x + dx, y + dy), 2.5f, cap = StrokeCap.Round)
                    }
                }
            }
            if (icon == WeatherIcon.Hail) {
                listOf(34f, 52f, 70f).forEachIndexed { idx, x ->
                    val p = (dropPhase + idx * 0.28f) % 1f
                    drawCircle(Color(0xFF74B9ED), 3f, Offset(x, 73f + p * 14f))
                }
            }
            if (icon == WeatherIcon.Thunder || icon == WeatherIcon.Thunderstorm) {
                val flashAlpha = if (flashPhase in 0.72f..0.82f || flashPhase in 0.86f..0.92f) 1f else 0.55f
                val bolt = Path().apply { moveTo(58f, 62f); lineTo(47f, 81f); lineTo(57f, 81f); lineTo(52f, 96f); lineTo(72f, 73f); lineTo(62f, 73f); close() }
                drawPath(bolt, Color(0xFFFFC443).copy(alpha = flashAlpha))
            }
            if (icon == WeatherIcon.Wind || icon == WeatherIcon.Fog || icon == WeatherIcon.Haze) {
                val y = if (icon == WeatherIcon.Wind) 34f else 79f
                repeat(3) { i ->
                    val drift = sin((slowPhase + i * 0.9f).toDouble()).toFloat() * 4.5f
                    drawLine(Color(0xFF6E9AB8), Offset(24f + i * 5f + drift, y + i * 9f), Offset(78f - i * 5f + drift, y + i * 9f), 3f, cap = StrokeCap.Round)
                }
            }
        }
    }
}
