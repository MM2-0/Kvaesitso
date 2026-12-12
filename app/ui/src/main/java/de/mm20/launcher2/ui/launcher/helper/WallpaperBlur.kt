package de.mm20.launcher2.ui.launcher.helper

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun WallpaperBlur(blurRadius: () -> Int) {
    if (!isAtLeastApiLevel(31)) return
    val context = LocalContext.current
    val activity = context as? Activity ?: return

    LaunchedEffect(activity) {
        var blurFlagActive = false
        var lastApplied = -1
        snapshotFlow {
            // Quantize to 8px steps to minimize SurfaceFlinger blur buffer rebuilds during 120fps swipes
            val raw = blurRadius()
            if (raw <= 0) 0 else ((raw + 4) and 7.inv()).coerceAtLeast(8)
        }
            .distinctUntilChanged()
            .collect { radius ->
                // Skip initial zero-blur Frame-1 WindowManager IPC
                if (lastApplied == -1 && radius == 0) {
                    lastApplied = 0
                    return@collect
                }
                if (radius == lastApplied) return@collect
                lastApplied = radius
                val window = activity.window
                if (radius > 0) {
                    if (!blurFlagActive) {
                        val attrs = window.attributes
                        attrs.flags = attrs.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                        window.attributes = attrs
                        blurFlagActive = true
                    }
                    window.setBackgroundBlurRadius(radius)
                } else {
                    window.setBackgroundBlurRadius(0)
                    if (blurFlagActive) {
                        val attrs = window.attributes
                        attrs.flags = attrs.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                        window.attributes = attrs
                        blurFlagActive = false
                    }
                }
            }
    }

    DisposableEffect(activity) {
        onDispose {
            activity.window.setBackgroundBlurRadius(0)
        }
    }
}
