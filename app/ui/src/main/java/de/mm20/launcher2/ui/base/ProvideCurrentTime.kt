package de.mm20.launcher2.ui.base

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import java.util.TimeZone

private fun localDayKey(epochMillis: Long): Long {
    val offset = TimeZone.getDefault().getOffset(epochMillis)
    return (epochMillis + offset) / 86_400_000L
}

/**
 * Provide the current time (in millis, updated once per minute) to [LocalTime]
 * and the current local day key (updated once per day) to [LocalDate].
 * Avoids 1Hz main-thread wakeups and recompositions across the launcher tree.
 */
@Composable
fun ProvideCurrentTime(content: @Composable () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    var time by remember {
        mutableLongStateOf((System.currentTimeMillis() / 60_000L) * 60_000L)
    }
    var dateDay by remember {
        mutableLongStateOf(localDayKey(System.currentTimeMillis()))
    }

    LaunchedEffect(context) {
        // Defer BroadcastReceiver registration until after first frame
        withFrameNanos {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val now = System.currentTimeMillis()
                time = (now / 60_000L) * 60_000L
                val day = localDayKey(now)
                if (day != dateDay) dateDay = day
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        try {
            awaitCancellation()
        } finally {
            context.unregisterReceiver(receiver)
        }
    }

    LaunchedEffect(lifecycleOwner) {
        withFrameNanos {}
        val handler = Handler(Looper.getMainLooper())
        val runnable = object : Runnable {
            override fun run() {
                val now = System.currentTimeMillis()
                val minuteStart = (now / 60_000L) * 60_000L
                if (time != minuteStart) time = minuteStart
                val day = localDayKey(now)
                if (day != dateDay) dateDay = day

                val delayMs = (60_000L - (now % 60_000L)).coerceAtLeast(1000L)
                handler.postDelayed(this, delayMs)
            }
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val now = System.currentTimeMillis()
            val minuteStart = (now / 60_000L) * 60_000L
            if (time != minuteStart) time = minuteStart
            val initialDelay = (60_000L - (now % 60_000L)).coerceAtLeast(1000L)
            handler.postDelayed(runnable, initialDelay)
            try {
                awaitCancellation()
            } catch (_: CancellationException) {
                handler.removeCallbacks(runnable)
            } finally {
                handler.removeCallbacks(runnable)
            }
        }
    }

    CompositionLocalProvider(
        LocalTime provides time,
        LocalDate provides dateDay,
        content = content
    )
}

/**
 * Opt-in 1-second time ticker used ONLY by clocks/icons that actually display seconds.
 * When [enabled] is false, returns [LocalTime.current] with zero extra timer wakeups.
 */
@Composable
fun rememberSecondTime(enabled: Boolean): Long {
    if (!enabled) return LocalTime.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var secondTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(lifecycleOwner) {
        val handler = Handler(Looper.getMainLooper())
        val runnable = object : Runnable {
            override fun run() {
                val now = System.currentTimeMillis()
                secondTime = (now / 1000L) * 1000L
                val remainder = now % 1000L
                var next = 1000L - remainder
                if (next <= 150L) next += 1000L
                handler.postDelayed(this, next)
            }
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            handler.post(runnable)
            try {
                awaitCancellation()
            } finally {
                handler.removeCallbacks(runnable)
            }
        }
    }
    return secondTime
}

val LocalTime = compositionLocalOf { System.currentTimeMillis() }
val LocalDate = compositionLocalOf { localDayKey(System.currentTimeMillis()) }
