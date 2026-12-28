package de.mm20.launcher2.comms.files

import java.io.File
import java.nio.file.Files

/** INVARIANT: recognize only disposable outputs, never traverse recovery or user directories. */
internal object CacheMaintenance {
    private const val DAY = 86_400_000L
    private val formats = mapOf(
        "" to Regex("""(?:user_playlists_cache-[\w-]+\.json|viewer-thumb-\d+\.zip|scrubbed_\d+\.jpg|telos-bracket\d+\.jpg|camera-export\d+\.tmp)"""),
        "lyrics" to Regex("""[a-f0-9]{32}\.(json|tmp)"""),
        "file-thumbs" to Regex("""[a-f0-9]{1,8}\.jpg"""),
        "telos_icons_144" to Regex("""[\w.-]+_\d+_\d+\.cache"""),
        "remote_previews" to Regex("""[a-f0-9]{64}\.[\w]+"""),
        "photos" to Regex("""clean_\d+\.(jpg|png)"""),
        "exif-stripped" to Regex(""".+_clean\.(jpg|jpeg|png|webp)"""),
        "share_guard" to Regex("""scrubbed_[a-f0-9-]{36}\.jpg"""),
        "stremio-precache" to Regex("""[a-f0-9]{24}\.cache"""),
        "subtitles" to Regex("""shift-?\d+-.+\.(srt|vtt|ass|ssa)"""),
    )

    private data class Snapshot(val file: File, val time: Long, val bytes: Long)

    private fun safe(root: File, file: File): Boolean =
        file.isFile && !Files.isSymbolicLink(file.toPath()) &&
            file.canonicalFile == file.absoluteFile && file.toPath().startsWith(root.toPath())

    fun prune(directory: File, limit: Long, now: Long, external: Boolean = false): Long {
        require(limit > 0)
        val root = directory.canonicalFile
        var freed = 0L
        for ((folder, pattern) in formats) {
            if (external && folder != "stremio-precache") continue
            val dir = if (folder.isEmpty()) root else File(root, folder)
            if (!dir.isDirectory || Files.isSymbolicLink(dir.toPath()) || dir.canonicalFile != dir) continue
            val entries = dir.listFiles().orEmpty().filter { pattern.matches(it.name) && safe(root, it) }
                .map { Snapshot(it, it.lastModified(), it.length()) }.sortedBy { it.time }
            var bytes = entries.sumOf { it.bytes }
            for ((file, time, size) in entries) {
                val age = now - time
                if (time <= 0 || age <= DAY || (age <= 7 * DAY && bytes <= limit)) continue
                if (safe(root, file) && file.lastModified() == time && file.length() == size && file.delete()) {
                    bytes -= size
                    freed += size
                }
            }
        }
        return freed
    }
}
