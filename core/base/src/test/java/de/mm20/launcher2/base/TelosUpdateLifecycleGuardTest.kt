package de.mm20.launcher2.base

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TelosUpdateLifecycleGuardTest {

    @Before
    fun setUp() {
        TelosUpdateLifecycleGuard.clearActiveTasks()
    }

    @Test
    fun canAutoUpdateNow_trueOnlyWhenIdle() {
        val idle = BusyTaskSnapshot(emptySet(), isAudioPlaying = false, hasUpcomingAlarm = false)
        assertTrue(TelosUpdateLifecycleGuard.canAutoUpdateNow(idle))

        val downloading = BusyTaskSnapshot(setOf(TelosActiveTask.DOWNLOAD))
        assertFalse(TelosUpdateLifecycleGuard.canAutoUpdateNow(downloading))
        assertEquals(setOf(TelosActiveTask.DOWNLOAD), downloading.blockingReasons)

        val mediaPlaying = BusyTaskSnapshot(emptySet(), isAudioPlaying = true)
        assertFalse(TelosUpdateLifecycleGuard.canAutoUpdateNow(mediaPlaying))
        assertTrue(TelosActiveTask.MEDIA_PLAYBACK in mediaPlaying.blockingReasons)

        val alarmSet = BusyTaskSnapshot(emptySet(), hasUpcomingAlarm = true)
        assertFalse(TelosUpdateLifecycleGuard.canAutoUpdateNow(alarmSet))
        assertTrue(TelosActiveTask.ALARM in alarmSet.blockingReasons)
    }

    @Test
    fun activeTaskTracking_marksAndClearsTasks() {
        TelosUpdateLifecycleGuard.markTaskActive(TelosActiveTask.SYNC)
        TelosUpdateLifecycleGuard.markTaskActive(TelosActiveTask.SCHEDULED_TASK)
        assertFalse(TelosUpdateLifecycleGuard.canAutoUpdateNow(context = null))

        TelosUpdateLifecycleGuard.markTaskFinished(TelosActiveTask.SYNC)
        assertFalse(TelosUpdateLifecycleGuard.canAutoUpdateNow(context = null))

        TelosUpdateLifecycleGuard.markTaskFinished(TelosActiveTask.SCHEDULED_TASK)
        assertTrue(TelosUpdateLifecycleGuard.canAutoUpdateNow(context = null))
    }

    @Test
    fun isResumePlanFresh_rejectsExpiredOrInvalidTimestamps() {
        val now = 1_000_000_000L
        assertTrue(TelosUpdateLifecycleGuard.isResumePlanFresh(now - 60_000L, now))
        assertFalse(TelosUpdateLifecycleGuard.isResumePlanFresh(now - 20 * 60_000L, now))
        assertFalse(TelosUpdateLifecycleGuard.isResumePlanFresh(0L, now))
    }
}
