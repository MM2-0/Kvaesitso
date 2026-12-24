package de.mm20.launcher2.searchactions

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

// Only imports live here. Legacy and restored icons in filesDir have no ownership marker.
internal class SearchActionIconFiles(
    filesDir: File,
    private val referencedIcons: suspend () -> Set<String>,
) {
    private val directory = File(filesDir, "searchaction-custom-icons")
    private val mutex = Mutex()
    private var cleaned = false

    // The singleton repository shares this guard across reads and imports.
    // Finish cleanup before any new draft is created, even if import is the first operation.
    suspend fun cleanOnce() = mutex.withLock {
        if (cleaned) return@withLock
        withContext(Dispatchers.IO) {
            val files = directory.listFiles() ?: return@withContext
            val saved = referencedIcons()
            for (file in files) {
                if (file.isFile && file.absolutePath !in saved) file.delete()
            }
        }
        cleaned = true
    }

    suspend fun newIconFile(): File {
        cleanOnce()
        directory.mkdirs()
        return File(directory, UUID.randomUUID().toString())
    }
}
