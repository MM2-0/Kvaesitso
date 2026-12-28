package de.mm20.launcher2.comms.files

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CacheMaintenanceTest {
    @get:Rule val temp = TemporaryFolder()
    private val now = System.currentTimeMillis()
    private fun sample(path: String, days: Int): File = File(temp.root, path).apply {
        parentFile.mkdirs()
        writeText("test")
        check(setLastModified(now - days * 86_400_000L))
    }

    @Test fun protectsRecoveryAndPersonalFiles() {
        val keep = listOf("doc_undo/a.bak", "pdftools/out/r_1.pdf", "floating_launcher_dock/x.apk",
            "mms/in_1.dat", "backup/settings.json", "subtitles/import-movie.srt", "torrent/x.mp4",
            "document-scanner/scan.jpg", "lyrics/notes.txt", "telos-video-export-1.mp4", "store-handoff/x.apk",
            "message_draft_restore/a", "trimmed_clips/a.mp4", "share/notes.txt", "lyrics/extra/notes.txt")
            .map { sample(it, 30) }
        assertEquals(0L, CacheMaintenance.prune(temp.root, 1, now))
        keep.forEach { assertEquals("test", it.readText()) }
    }

    @Test fun oldestFirstWithinEachBudgetAndRecentFilesSurvive() {
        val oldest = sample("file-thumbs/a.jpg", 4)
        val recent = sample("file-thumbs/b.jpg", 0)
        val independent = sample("photos/clean_1.jpg", 3)
        assertEquals(4L, CacheMaintenance.prune(temp.root, 4, now))
        assertFalse(oldest.exists())
        assertTrue(recent.exists() && independent.exists())
        assertEquals(0L, CacheMaintenance.prune(temp.root, 4, now))
    }

    @Test fun externalVolumeOnlyExpiresPrecache() {
        val local = sample("camera-export1.tmp", 9)
        sample("stremio-precache/0123456789abcdef01234567.cache", 9)
        assertEquals(4L, CacheMaintenance.prune(temp.root, 100, now, true))
        assertTrue(local.exists())
        assertEquals(4L, CacheMaintenance.prune(temp.root, 100, now))
    }

    @Test fun viewerCopiesAndPagesShareOneBudget() {
        val copy = sample("doc_view/123_book.cbz", 3)
        val page = sample("doc_view/comic_123_book.cbz/page.JPG", 5)
        val keep = sample("doc_view/comic_123_book.cbz/notes.txt", 30)
        check(page.parentFile.setLastModified(now - 3 * 86_400_000L))
        assertEquals(4L, CacheMaintenance.prune(temp.root, 4, now))
        assertFalse(page.exists())
        assertTrue(copy.exists() && keep.exists())
    }

    @Test fun manualCleanupRejectsUnknownFilesAndNestedLookalikes() {
        assertTrue(CacheMaintenance.manualCandidate(temp.root, sample("file-thumbs/af.jpg", 2)))
        for (path in listOf("lyrics/notes.txt", "backup/file-thumbs/af.jpg", "file-thumbs/family.jpg")) {
            assertFalse(CacheMaintenance.manualCandidate(temp.root, sample(path, 2)))
        }
    }
}
