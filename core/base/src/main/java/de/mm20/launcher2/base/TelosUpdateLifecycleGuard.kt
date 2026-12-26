package de.mm20.launcher2.base

import android.app.AlarmManager
import android.content.Context
import android.media.AudioManager
import java.util.concurrent.ConcurrentHashMap

enum class TelosActiveTask {
    DOWNLOAD,
    SYNC,
    MEDIA_PLAYBACK,
    SCHEDULED_TASK,
    ALARM,
}

data class BusyTaskSnapshot(
    val activeTasks: Set<TelosActiveTask>,
    val isAudioPlaying: Boolean = false,
    val hasUpcomingAlarm: Boolean = false,
) {
    val isBusy: Boolean
        get() = activeTasks.isNotEmpty() || isAudioPlaying || hasUpcomingAlarm

    val blockingReasons: Set<TelosActiveTask>
        get() = buildSet {
            addAll(activeTasks)
            if (isAudioPlaying) add(TelosActiveTask.MEDIA_PLAYBACK)
            if (hasUpcomingAlarm) add(TelosActiveTask.ALARM)
        }
}

data class PostUpdateResumePlan(
    val resumeDownloads: Boolean,
    val resumeSync: Boolean,
    val resumeVpn: Boolean,
    val capturedAtMs: Long,
) {
    val hasAnythingToResume: Boolean
        get() = resumeDownloads || resumeSync || resumeVpn
}

/**
 * Coordinates safe automatic self-updates for Telos Launcher:
 * 1. Blocks background self-updates while critical tasks (downloads, sync, media playback,
 *    scheduled tasks, or active alarms) are running.
 * 2. Persists a lightweight snapshot of running services right before an update so
 *    [de.mm20.launcher2.PackageReplacedReceiver] can automatically resume them after
 *    `ACTION_MY_PACKAGE_REPLACED`.
 */
object TelosUpdateLifecycleGuard {
    private const val PREFS = "telos_update_lifecycle_guard"
    private const val KEY_RESUME_DOWNLOADS = "resume_downloads"
    private const val KEY_RESUME_SYNC = "resume_sync"
    private const val KEY_RESUME_VPN = "resume_vpn"
    private const val KEY_CAPTURED_AT = "captured_at_ms"
    private const val KEY_DEFERRED_UPDATE = "deferred_self_update"
    private const val MAX_RESUME_AGE_MS = 15L * 60L * 1000L // 15 minutes

    private val activeTasks: MutableSet<TelosActiveTask> = ConcurrentHashMap.newKeySet()

    fun markTaskActive(task: TelosActiveTask) {
        activeTasks.add(task)
    }

    fun markTaskFinished(task: TelosActiveTask) {
        activeTasks.remove(task)
    }

    fun clearActiveTasks() {
        activeTasks.clear()
    }

    fun currentSnapshot(context: Context?): BusyTaskSnapshot {
        val audioPlaying = context?.let { ctx ->
            runCatching {
                (ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.isMusicActive == true
            }.getOrDefault(false)
        } ?: false

        val upcomingAlarm = context?.let { ctx ->
            runCatching {
                (ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.nextAlarmClock != null
            }.getOrDefault(false)
        } ?: false

        return BusyTaskSnapshot(
            activeTasks = activeTasks.toSet(),
            isAudioPlaying = audioPlaying,
            hasUpcomingAlarm = upcomingAlarm,
        )
    }

    fun canAutoUpdateNow(snapshot: BusyTaskSnapshot): Boolean = !snapshot.isBusy

    fun canAutoUpdateNow(context: Context?): Boolean = canAutoUpdateNow(currentSnapshot(context))

    fun setDeferredSelfUpdate(context: Context, deferred: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DEFERRED_UPDATE, deferred).apply()
    }

    fun hasDeferredSelfUpdate(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DEFERRED_UPDATE, false)

    fun captureRunningServicesForUpdate(
        context: Context,
        downloadsRunning: Boolean = TelosActiveTask.DOWNLOAD in activeTasks,
        syncRunning: Boolean = TelosActiveTask.SYNC in activeTasks,
        vpnRunning: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_RESUME_DOWNLOADS, downloadsRunning)
            .putBoolean(KEY_RESUME_SYNC, syncRunning)
            .putBoolean(KEY_RESUME_VPN, vpnRunning)
            .putLong(KEY_CAPTURED_AT, nowMs)
            .putBoolean(KEY_DEFERRED_UPDATE, false)
            .apply()
    }

    fun isResumePlanFresh(capturedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (capturedAtMs <= 0L) return false
        val age = nowMs - capturedAtMs
        return age in 0L..MAX_RESUME_AGE_MS
    }

    fun consumePostUpdateResumePlan(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): PostUpdateResumePlan? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val capturedAt = prefs.getLong(KEY_CAPTURED_AT, 0L)
        val plan = PostUpdateResumePlan(
            resumeDownloads = prefs.getBoolean(KEY_RESUME_DOWNLOADS, false),
            resumeSync = prefs.getBoolean(KEY_RESUME_SYNC, false),
            resumeVpn = prefs.getBoolean(KEY_RESUME_VPN, false),
            capturedAtMs = capturedAt,
        )
        prefs.edit()
            .remove(KEY_RESUME_DOWNLOADS)
            .remove(KEY_RESUME_SYNC)
            .remove(KEY_RESUME_VPN)
            .remove(KEY_CAPTURED_AT)
            .apply()

        if (!plan.hasAnythingToResume || !isResumePlanFresh(capturedAt, nowMs)) return null
        return plan
    }
}
