package de.mm20.launcher2.ui.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.io.File
import java.util.Locale

data class QuickSyncPreset(
    val id: String,
    val label: String,
    val path: File,
    val isSdCard: Boolean,
)

/**
 * Helpers for reliable SD card & Phone <-> Laptop folder syncing in Telos Sync:
 * - Verifies Android 11+ All Files Access (required for native Syncthing binary to write to SD cards).
 * - Guards against unmounted/ejected SD cards so Syncthing never treats an unmounted volume as deletions.
 * - Generates 1-tap quick-sync presets (SD Card, Camera, Downloads, Documents).
 */
object SdCardSyncHelper {

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun openAllFilesAccessSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
    }

    /** Returns true only when [dir] is mounted, exists, and is readable so sync is safe. */
    fun isVolumeSafeForSync(dir: File): Boolean =
        runCatching { dir.exists() && dir.isDirectory && dir.canRead() }.getOrDefault(false)

    fun formatFreeSpaceGb(freeBytes: Long): String {
        if (freeBytes <= 0L) return "0 GB"
        val gb = freeBytes / (1024.0 * 1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f GB", gb)
    }

    internal fun quickLaptopPresets(volumes: List<SyncVolume>): List<QuickSyncPreset> {
        val presets = mutableListOf<QuickSyncPreset>()
        val sd = volumes.firstOrNull { it.removable }
        if (sd != null) {
            presets += QuickSyncPreset(
                id = "sd-root",
                label = "${sd.label} (SD)",
                path = sd.path,
                isSdCard = true,
            )
        }
        val internal = volumes.firstOrNull { !it.removable }
        if (internal != null) {
            presets += QuickSyncPreset("camera", "Camera (DCIM)", File(internal.path, "DCIM/Camera"), false)
            presets += QuickSyncPreset("downloads", "Downloads", File(internal.path, "Download"), false)
            presets += QuickSyncPreset("documents", "Documents", File(internal.path, "Documents"), false)
        }
        return presets
    }
}
