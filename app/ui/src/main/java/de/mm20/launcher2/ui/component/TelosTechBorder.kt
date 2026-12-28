package de.mm20.launcher2.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.mm20.launcher2.ui.layout.UiSpacing

import kotlin.math.floor

enum class TelosTechBorderEffect {
    Sweep,
    Pulse,
    Chase,
    Solid,
    Off,
    ;

    fun withReducedMotion(reduce: Boolean): TelosTechBorderEffect =
        if (reduce && this in setOf(Sweep, Pulse, Chase)) Solid else this

    companion object {
        fun fromPref(value: String?): TelosTechBorderEffect =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: Sweep
    }
}

val LocalTelosTechBorderEffect = compositionLocalOf { TelosTechBorderEffect.Sweep }

private val NeonStops = listOf(
    Color(0xFF00F0FF),
    Color(0xFFFF007F),
    Color(0xFF00E676),
    Color(0xFFFF9100),
)

/** Rotate color stops, never the shape: every frame keeps the full outline in bounds. */
internal fun orbitingBorderColors(palette: List<Color>, phase: Float): List<Color> {
    require(palette.size >= 2)
    return List(33) { index ->
        val position = (((index / 32f - phase) % 1f) + 1f) % 1f * palette.size
        val start = floor(position).toInt() % palette.size
        lerp(palette[start], palette[(start + 1) % palette.size], position - floor(position))
    }
}

/**
 * Cyber-Tech card: neon border over an opaque/glass fill. Border motion follows
 * [LocalTelosTechBorderEffect] (default orbiting sweep around the perimeter).
 */
fun Modifier.telosTechCard(
    borderColor: Color = Color(0xFF00F0FF),
    shape: Shape = RoundedCornerShape(18.dp),
    borderWidth: Dp = 1.2.dp,
    alpha: Float = 0.85f,
    backgroundColor: Color = Color.Unspecified,
    iridescent: Boolean = true,
): Modifier = composed {
    val effect = if (iridescent) LocalTelosTechBorderEffect.current else TelosTechBorderEffect.Solid
    val brush = when (effect) {
        TelosTechBorderEffect.Off -> SolidColor(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        TelosTechBorderEffect.Solid -> SolidColor(borderColor.copy(alpha = alpha))
        TelosTechBorderEffect.Pulse -> {
            val transition = rememberInfiniteTransition(label = "techBorderPulse")
            val pulse by transition.animateFloat(
                initialValue = 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
                label = "borderPulse",
            )
            SolidColor(borderColor.copy(alpha = alpha * pulse))
        }
        TelosTechBorderEffect.Chase,
        TelosTechBorderEffect.Sweep -> {
            val transition = rememberInfiniteTransition(label = "techBorderOrbit")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(4800, easing = LinearEasing), RepeatMode.Restart),
                label = "borderPhase",
            )
            val scheme = MaterialTheme.colorScheme
            val dim = borderColor.copy(alpha = alpha * 0.22f)
            val colors = if (effect == TelosTechBorderEffect.Chase) {
                listOf(dim, borderColor.copy(alpha = alpha), scheme.tertiary.copy(alpha = alpha), dim,
                    borderColor.copy(alpha = alpha))
            } else {
                // Harmonized expressive gradient anchored in the active Material 3 scheme + requested accent
                listOf(
                    borderColor.copy(alpha = alpha),
                    scheme.primary.copy(alpha = alpha * 0.85f),
                    scheme.tertiary.copy(alpha = alpha * 0.85f),
                    scheme.secondary.copy(alpha = alpha * 0.7f),
                )
            }
            Brush.sweepGradient(orbitingBorderColors(colors, phase))
        }
    }

    val fill = if (backgroundColor == Color.Unspecified) MaterialTheme.colorScheme.surfaceContainerLow else backgroundColor
    val isDarkSurface = fill.luminance() < 0.35f
    val specularOverlay = if (isDarkSurface) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.08f),
            0.35f to Color.Transparent,
        )
    } else {
        SolidColor(Color.Transparent)
    }
    this
        .clip(shape)
        .background(fill)
        .background(specularOverlay)
        .border(borderWidth, brush, shape)
}

/** Keep text readable against the actual opaque pill fill, including custom themes. */
internal fun readableTechTextColor(
    background: Color,
    preferred: Color,
    themeForeground: Color = Color.Unspecified,
): Color {
    fun contrast(a: Color, b: Color): Float {
        val high = maxOf(a.luminance(), b.luminance())
        val low = minOf(a.luminance(), b.luminance())
        return (high + 0.05f) / (low + 0.05f)
    }
    if (contrast(preferred, background) >= 4.5f) return preferred
    if (themeForeground != Color.Unspecified && contrast(themeForeground, background) >= 4.5f) {
        return themeForeground
    }
    return if (contrast(Color.Black, background) >= contrast(Color.White, background)) Color.Black else Color.White
}

/**
 * Morphe-style Capsule/Pill Chip component for tabs, modes, and action buttons.
 */
@Composable
fun TelosTechPill(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    accentColor: Color = Color(0xFF00E676),
    compact: Boolean = false,
    solidSelected: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val container = TelosSurfaceTokens.techPill()
    val bg = when {
        isSelected && solidSelected -> accentColor
        isSelected -> accentColor.copy(alpha = 0.22f).compositeOver(container)
        else -> container
    }
    val borderCol = if (isSelected) readableTechTextColor(bg, accentColor, colors.primary)
        else colors.outlineVariant.copy(alpha = 0.35f)
    val preferredText = when {
        isSelected && solidSelected -> colors.onPrimary
        isSelected -> accentColor
        else -> colors.onSurfaceVariant
    }
    val textCol = readableTechTextColor(bg, preferredText, colors.onSurface)
    val cornerRadius by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (isSelected) 12.dp else 24.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "pillCornerMorph",
    )
    val pillShape = RoundedCornerShape(cornerRadius)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current

    Surface(
        modifier = modifier
            .heightIn(min = UiSpacing.TouchTarget)
            .clip(pillShape)
            .border(if (isSelected) 1.6.dp else 1.dp, borderCol, pillShape)
            .semantics { selected = isSelected }
            .clickable(role = Role.Button) {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            },
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 4.dp else 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = textCol
                )
            }
            Text(
                text = text,
                modifier = if (compact) Modifier.weight(1f, fill = false) else Modifier,
                textAlign = if (compact) androidx.compose.ui.text.style.TextAlign.Center else null,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = textCol,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Morphe-style Telemetry Card with title, metric value, and mini sparkline bars.
 */
@Composable
fun TelosTelemetryCard(
    title: String,
    value: String,
    bars: List<Float>, // Values 0.0f to 1.0f
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFF00E676)
) {
    Column(
        modifier = modifier
            .telosTechCard(
                borderColor = accentColor,
                shape = RoundedCornerShape(16.dp),
                backgroundColor = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(Modifier.height(8.dp))

        // Mini Sparkline Bar Chart
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.take(16).forEach { barValue ->
                val clamped = barValue.coerceIn(0.1f, 1.0f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(clamped)
                        .clip(RoundedCornerShape(1.dp))
                        .background(accentColor.copy(alpha = 0.35f + clamped * 0.65f))
                )
            }
        }
    }
}
