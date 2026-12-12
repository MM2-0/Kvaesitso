package de.mm20.launcher2.ui.component

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val MAX_BUBBLES = 12
private const val BUBBLE_STRIDE = 6

@Composable
fun NavBarEffects(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var intensity by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(context) {
        // Defer BatteryManager Binder IPC & BroadcastReceiver registration past first frame
        withFrameNanos {}

        suspend fun update(intent: Intent?, retryOnZeroCurrent: Boolean = false) {
            if (intent == null) return
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging =
                status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            if (charging) {
                val current = withContext(Dispatchers.IO) {
                    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                    bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                }
                if (current <= 0) {
                    intensity = 5
                    if (retryOnZeroCurrent) {
                        delay(1000)
                        update(intent)
                    }
                    return
                }
                intensity = ((current / 100000f).roundToInt().coerceAtLeast(1)).coerceAtMost(MAX_BUBBLES)
            } else {
                intensity = 0
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                scope.launch {
                    update(intent, false)
                }
            }
        }

        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val intent = context.registerReceiver(receiver, intentFilter)
        scope.launch {
            update(intent, true)
        }

        try {
            awaitCancellation()
        } finally {
            context.unregisterReceiver(receiver)
        }
    }

    if (intensity <= 0) return

    // Single flat pre-allocated array (zero per-frame heap allocations)
    val bubbles = remember(intensity) { FloatArray(intensity * BUBBLE_STRIDE) }
    val frameTick = remember { mutableIntStateOf(0) }
    val dp = LocalDensity.current.density

    LaunchedEffect(intensity, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                withInfiniteAnimationFrameMillis {}
                for (i in 0 until intensity) {
                    val base = i * BUBBLE_STRIDE
                    val lifetime = bubbles[base + 5]
                    if (lifetime <= 0f) {
                        bubbles[base + 0] = (Math.random() * 48 - 24).toFloat() * dp // posX
                        bubbles[base + 1] = 0f                                        // posY
                        bubbles[base + 2] = (Math.random() - 0.5).toFloat() * 1.5f * dp // deltaX
                        bubbles[base + 3] = Math.random().toFloat() * 4.5f * dp        // deltaY
                        bubbles[base + 4] = (Math.random() * 2 + 2).toFloat() * dp     // radius
                        bubbles[base + 5] = (Math.random() * 60 + 30).toInt().toFloat() // lifetime
                    } else {
                        bubbles[base + 0] += bubbles[base + 2]
                        bubbles[base + 1] += bubbles[base + 3]
                        bubbles[base + 5] = lifetime - 1.8f
                    }
                }
                frameTick.intValue++
                // Pace at ~22fps so charging bubbles look smooth while keeping idle CPU minimal
                delay(45L)
            }
        }
    }

    // Constrain Canvas to the small bottom charging zone & isolate in its own RenderNode
    Box(modifier = modifier, contentAlignment = Alignment.BottomCenter) {
        Canvas(
            modifier = Modifier
                .width(120.dp)
                .height(180.dp)
                .graphicsLayer {}
        ) {
            // Read tick ONLY inside draw scope so NavBarEffects NEVER recomposes!
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick.intValue
            val cx = size.width * 0.5f
            val h = size.height
            for (i in 0 until intensity) {
                val base = i * BUBBLE_STRIDE
                val lifetime = bubbles[base + 5]
                if (lifetime > 0f) {
                    drawCircle(
                        color = Color.White,
                        radius = bubbles[base + 4],
                        alpha = (lifetime / 255f).coerceIn(0f, 1f),
                        center = Offset(cx + bubbles[base + 0], h - bubbles[base + 1])
                    )
                }
            }
        }
    }
}
