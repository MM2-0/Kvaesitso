package de.mm20.launcher2.ui.launcher.widgets.clock.clocks

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.mm20.launcher2.preferences.ClockWidgetStyle
import de.mm20.launcher2.ui.ktx.toPixels
import de.mm20.launcher2.ui.locals.LocalDarkTheme
import java.util.TimeZone

private fun formatDigital1Time(time: Long, twentyFourHours: Boolean, vertical: Boolean): String {
    val localMs = time + TimeZone.getDefault().getOffset(time)
    val totalMinutes = Math.floorDiv(localMs, 60_000L)
    val minuteOfDay = Math.floorMod(totalMinutes, 1440L).toInt()
    val hour24 = minuteOfDay / 60
    val minute = minuteOfDay % 60
    val hour = if (twentyFourHours) {
        hour24
    } else {
        val h12 = hour24 % 12
        if (h12 == 0) 12 else h12
    }
    val sep = if (vertical) '\n' else ' '
    val chars = CharArray(5)
    chars[0] = ('0'.code + hour / 10).toChar()
    chars[1] = ('0'.code + hour % 10).toChar()
    chars[2] = sep
    chars[3] = ('0'.code + minute / 10).toChar()
    chars[4] = ('0'.code + minute % 10).toChar()
    return String(chars)
}

private fun formatSeconds(time: Long): String {
    val sec = Math.floorMod(time / 1000L, 60L).toInt()
    val chars = CharArray(2)
    chars[0] = ('0'.code + sec / 10).toChar()
    chars[1] = ('0'.code + sec % 10).toChar()
    return String(chars)
}

@Composable
fun DigitalClock1(
    time: Long,
    style: ClockWidgetStyle.Digital1 = ClockWidgetStyle.Digital1(),
    compact: Boolean,
    twentyFourHours: Boolean,
    showSeconds: Boolean,
    monospaced: Boolean,
    useThemeColor: Boolean,
    darkColors: Boolean,
) {
    val verticalLayout = !compact

    val color = if (useThemeColor) {
        if (!darkColors) {
            if (LocalDarkTheme.current) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.primaryContainer
        } else {
            if (LocalDarkTheme.current) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.primary
        }
    }
    else {
        LocalContentColor.current
    }

    val formattedString = formatDigital1Time(time, twentyFourHours, verticalLayout)

    val textStyle = MaterialTheme.typography.displayLarge.copy(
        fontSize = if (verticalLayout) 100.sp else 48.sp,
        fontWeight = FontWeight.Black,
        fontFeatureSettings = if (monospaced) "tnum" else null,
        textAlign = TextAlign.Center,
        lineHeight = 0.8.em,
        drawStyle = if (style.outlined) Stroke(width = 2.dp.toPixels()) else Fill,
        color = color
    )

    val modifier = Modifier.offset(0.dp, if (verticalLayout) 16.dp else 0.dp)

    Column(
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            modifier = modifier,
            text = formattedString,
            style = textStyle,
        )

        if (verticalLayout && showSeconds) {
            Text(
                modifier = Modifier.offset(0.dp, (-20).dp).align(Alignment.CenterHorizontally),
                text = formatSeconds(time),
                style = textStyle.copy(
                    fontSize = textStyle.fontSize * 0.6,
                    color = color,
                    drawStyle = if (style.outlined) Stroke(width = 2.dp.toPixels()) else Fill,
                )
            )
        }
    }
}