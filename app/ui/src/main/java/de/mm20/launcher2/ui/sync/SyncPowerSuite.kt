package de.mm20.launcher2.ui.sync

enum class AutosyncMode(val label: String) {
    TWO_WAY("Two-Way"),
    UPLOAD_ONLY("Upload Only"),
    UPLOAD_THEN_DELETE("Upload then Delete"),
    DOWNLOAD_ONLY("Download Only"),
    DOWNLOAD_THEN_DELETE("Download then Delete"),
    UPLOAD_MIRROR("Upload Mirror"),
    DOWNLOAD_MIRROR("Download Mirror"),
}

enum class SyncConflictPolicy(val label: String) {
    KEEP_NEWEST("Keep Newest"),
    KEEP_LOCAL("Keep Local"),
    KEEP_REMOTE("Keep Remote"),
    RENAME_BOTH("Keep Both (Conflict Copy)"),
}

/**
 * Shared transfer condition policy designed to be reused by both Telos Sync and Telos Downloader
 * to avoid duplicate network/battery/storage gating logic.
 */
data class SharedTransferConditions(
    val wifiOnly: Boolean = true,
    val allowedSsids: Set<String> = emptySet(),
    val chargingOnly: Boolean = false,
    val minBatteryPercent: Int = 20,
    val blockOnRoaming: Boolean = true,
    val instantSyncOnChange: Boolean = true,
)

data class SyncFileFilter(
    val includeExtensions: Set<String> = emptySet(),
    val excludeExtensions: Set<String> = setOf("tmp", "part", "crdownload"),
    val includeHiddenFiles: Boolean = false,
    val maxFileSizeBytes: Long = 0L, // 0 = unlimited
)

/**
 * Unified Autosync + QuestSync + Resilio Sync Interop helpers for Telos Sync
 * (and shared transfer conditions for Telos Downloader).
 */
object SyncPowerSuite {

    fun canRunTransfer(
        conditions: SharedTransferConditions,
        onWifi: Boolean,
        currentSsid: String?,
        isCharging: Boolean,
        batteryPercent: Int,
        isRoaming: Boolean,
    ): Boolean {
        if (conditions.blockOnRoaming && isRoaming) return false
        if (conditions.wifiOnly && !onWifi) return false
        if (onWifi && conditions.allowedSsids.isNotEmpty()) {
            val clean = currentSsid?.removeSurrounding("\"").orEmpty()
            if (clean !in conditions.allowedSsids) return false
        }
        if (conditions.chargingOnly && !isCharging) return false
        if (!isCharging && batteryPercent in 0 until conditions.minBatteryPercent) return false
        return true
    }

    fun matchesFilter(fileName: String, fileSizeBytes: Long, filter: SyncFileFilter): Boolean {
        if (!filter.includeHiddenFiles && fileName.startsWith(".")) return false
        if (filter.maxFileSizeBytes > 0L && fileSizeBytes > filter.maxFileSizeBytes) return false
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isNotEmpty() && ext in filter.excludeExtensions) return false
        if (filter.includeExtensions.isNotEmpty() && ext !in filter.includeExtensions) return false
        return true
    }

    /**
     * Converts a Resilio Sync `.sync/IgnoreList` file into Syncthing `.stignore` patterns,
     * automatically excluding Resilio's internal `.sync/` metadata/archive directory so both
     * tools can safely coexist on the same folder.
     */
    fun convertResilioIgnoreListToStignore(resilioIgnoreContent: String): String {
        val lines = mutableListOf(
            "// Imported from Resilio Sync .sync/IgnoreList",
            ".sync",
            "*.!sync",
            "*.bts",
        )
        resilioIgnoreContent.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .forEach { rule ->
                val normalized = rule.replace('\\', '/')
                if (normalized !in lines) lines += normalized
            }
        return lines.joinToString("\n") + "\n"
    }
}
