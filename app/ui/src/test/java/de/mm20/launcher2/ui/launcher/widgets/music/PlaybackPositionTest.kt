package de.mm20.launcher2.ui.launcher.widgets.music

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackPositionTest {

    @Test
    fun positionWithinDurationIsUnchanged() {
        assertEquals(120_000L, boundedPlaybackPosition(120_000L, 258_000L))
    }

    @Test
    fun positionAtDurationIsUnchanged() {
        assertEquals(258_000L, boundedPlaybackPosition(258_000L, 258_000L))
    }

    @Test
    fun positionExceedingDurationIsBounded() {
        assertEquals(258_000L, boundedPlaybackPosition(691_000L, 258_000L))
    }

    @Test
    fun negativePositionIsBoundedToZero() {
        assertEquals(0L, boundedPlaybackPosition(-1L, 258_000L))
    }

    @Test
    fun durationShrinkReevaluatesBound() {
        val position = 300_000L
        assertEquals(250_000L, boundedPlaybackPosition(position, 250_000L))
        assertEquals(position, boundedPlaybackPosition(position, 360_000L))
    }

    @Test
    fun durationIncreaseUnboundsPreviouslyClampedPosition() {
        // The raw position is re-bounded against the current duration on every
        // recomposition, so a longer duration releases the previous clamp.
        assertEquals(691_000L, boundedPlaybackPosition(691_000L, 720_000L))
    }

    @Test
    fun nullPositionStaysNull() {
        assertEquals(null, boundedPlaybackPosition(null, 258_000L))
        assertEquals(null, boundedPlaybackPosition(null, null))
    }

    @Test
    fun unknownDurationPreservesPosition() {
        assertEquals(691_000L, boundedPlaybackPosition(691_000L, null))
        assertEquals(691_000L, boundedPlaybackPosition(691_000L, 0L))
        assertEquals(691_000L, boundedPlaybackPosition(691_000L, -1L))
    }

    @Test
    fun seekTargetIsBoundedSeparately() {
        // A seek begun against a longer duration must not be sent once the
        // duration has shrunk while dragging.
        val staleSeek = 300_000L
        assertEquals(250_000L, boundedPlaybackPosition(staleSeek, 250_000L))
        assertEquals(staleSeek, boundedPlaybackPosition(staleSeek, null))
        assertEquals(100_000L, boundedPlaybackPosition(100_000L, 250_000L))
    }
}
