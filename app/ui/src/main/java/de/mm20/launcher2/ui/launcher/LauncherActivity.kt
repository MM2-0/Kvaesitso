package de.mm20.launcher2.ui.launcher

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import com.android.launcher3.GestureNavContract
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.preferences.ui.GestureSettings
import de.mm20.launcher2.ui.launcher.scaffold.ScaffoldPage
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject


class LauncherActivity: SharedLauncherActivity(LauncherActivityMode.Launcher) {

    private val gestureSettings: GestureSettings by inject()
    private var earlyTouchOverlay: EarlyTouchOverlay? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            gestureSettings.earlyTouch.collect { enabled ->
                if (isAtLeastApiLevel(29)) {
                    earlyTouchOverlay?.detach()
                    earlyTouchOverlay =
                        if (enabled) EarlyTouchOverlay(this@LauncherActivity) else null
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isAtLeastApiLevel(29) && intent.hasCategory(Intent.CATEGORY_HOME) && !hasWindowFocus()) {
            earlyTouchOverlay?.attach()
        }
        val navContract = intent.let { GestureNavContract.fromIntent(it) }
        if (navContract != null) {
            val page = if (System.currentTimeMillis() - pauseTime > 5000L || pauseOnHome) {
                ScaffoldPage.Home
            } else {
                ScaffoldPage.Secondary
            }
            enterHomeTransitionManager.resolve(navContract, window, page)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && isAtLeastApiLevel(29)) earlyTouchOverlay?.detach()
    }

    override fun onPause() {
        super.onPause()
        if (isAtLeastApiLevel(29)) earlyTouchOverlay?.detach()
        enterHomeTransitionManager.clear()
    }
}
