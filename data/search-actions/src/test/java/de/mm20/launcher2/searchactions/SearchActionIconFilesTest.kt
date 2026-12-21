package de.mm20.launcher2.searchactions

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SearchActionIconFilesTest {

    @get:Rule
    val files = TemporaryFolder()

    private val filesDir: File by lazy { files.newFolder() }

    private fun File.materialize(): File = apply { writeBytes(byteArrayOf(1, 2, 3)) }

    @Test
    fun restartRemovesOnlyAbandonedImports() = runBlocking {
        val icons = SearchActionIconFiles(filesDir) { emptySet() }
        val saved = icons.newIconFile().materialize()
        val draft = icons.newIconFile().materialize()
        val legacy = File(filesDir, "legacy-uuid").materialize()
        val nested = File(draft.parentFile, "nested").apply { mkdirs() }

        val restarted = SearchActionIconFiles(filesDir) { setOf(saved.absolutePath) }
        restarted.cleanOnce()

        assertTrue(saved.exists())
        assertFalse(draft.exists())
        assertTrue(legacy.exists())
        assertTrue(nested.exists())
    }

    @Test
    fun importBeforeFirstReadPreservesLiveDraft() = runBlocking {
        val previous = SearchActionIconFiles(filesDir) { emptySet() }
        val orphan = previous.newIconFile().materialize()
        val restarted = SearchActionIconFiles(filesDir) { emptySet() }
        val draft = restarted.newIconFile().materialize()
        restarted.cleanOnce()

        assertFalse(orphan.exists())
        assertTrue(draft.exists())
    }
}
