package de.mm20.launcher2.ui.animation

import androidx.compose.ui.MotionDurationScale

/**
 * Motion duration scale that ignores developer settings or accessibility settings.
 */
val FixedDurationScale = object: MotionDurationScale {
    override val scaleFactor: Float
        get() = 1f

}