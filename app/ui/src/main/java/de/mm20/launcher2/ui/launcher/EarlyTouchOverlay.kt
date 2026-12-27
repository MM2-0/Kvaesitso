package de.mm20.launcher2.ui.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.PixelFormat
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import de.mm20.launcher2.ktx.isAtLeastApiLevel

/**
 * Invisible window that forwards touches to [activity] while the system's return-to-home animation
 * is still blocking input to it.
 */
@SuppressLint("ViewConstructor")
@RequiresApi(29)
internal class EarlyTouchOverlay(private val activity: Activity) : View(activity) {

    private var isTouched = false
    private var pendingDetach = false
    private val detachRunnable = Runnable { detach() }

    private val activityLocation = IntArray(2)

    fun attach() {
        if (parent != null || hasOtherWindows()) return

        try {
            activity.windowManager.addView(this, createLayoutParams())
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "Could not attach overlay", e)
            return
        }
        postDelayed(detachRunnable, TIMEOUT_MS)
    }

    /** Removes the overlay, or defers that until the current gesture ends. */
    fun detach() {
        pendingDetach = isTouched
        if (isTouched || parent == null) return
        removeCallbacks(detachRunnable)
        activity.windowManager.removeView(this)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            isTouched = !hasOtherWindows()
            if (!isTouched) detach()
        }
        if (!isTouched) return true

        activity.window.decorView.getLocationOnScreen(activityLocation)
        event.setLocation(event.rawX - activityLocation[0], event.rawY - activityLocation[1])
        activity.dispatchTouchEvent(event)

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            isTouched = false
            if (pendingDetach) detach()
        }
        return true
    }

    // Dialogs and popups would be covered by the overlay and not receive any touches
    private fun hasOtherWindows(): Boolean {
        val decorView = activity.window.decorView
        val tokens = listOfNotNull(decorView.windowToken, activity.window.attributes.token)
        return WindowInspector.getGlobalWindowViews().any {
            it !== decorView && it.isShown && (it.layoutParams as? LayoutParams)?.token in tokens
        }
    }

    private fun createLayoutParams() = LayoutParams(
        LayoutParams.MATCH_PARENT,
        LayoutParams.MATCH_PARENT,
        LayoutParams.TYPE_APPLICATION_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        title = TAG
        layoutInDisplayCutoutMode = activity.window.attributes.layoutInDisplayCutoutMode
        if (isAtLeastApiLevel(30)) fitInsetsTypes = 0
    }

    companion object {
        private const val TAG = "EarlyTouchOverlay"
        private const val TIMEOUT_MS = 1500L
    }
}
