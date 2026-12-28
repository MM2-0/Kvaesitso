package de.mm20.launcher2.ui.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Lightweight live horizon level bar driven by the device accelerometer.
 * Turns OnePlus-style gold (#F5B841) when the device is level within ±2 degrees.
 */
@Composable
internal fun CameraLevelIndicator(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var angleDeg by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                angleDeg = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            manager?.unregisterListener(listener)
        }
    }

    val isLevel = abs(angleDeg) <= 2f || abs(abs(angleDeg) - 90f) <= 2f || abs(abs(angleDeg) - 180f) <= 2f
    Box(
        modifier = modifier
            .rotate(-angleDeg)
            .width(84.dp)
            .height(2.dp)
            .background(
                color = if (isLevel) Color(0xFFF5B841) else Color.White.copy(alpha = 0.45f),
                shape = RoundedCornerShape(1.dp),
            )
    )
}
