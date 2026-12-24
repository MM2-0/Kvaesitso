package de.mm20.launcher2.ui.settings.searchactions

import androidx.lifecycle.viewModelScope
import de.mm20.launcher2.searchactions.actions.SearchActionIcon
import de.mm20.launcher2.searchactions.builders.CustomWebsearchActionBuilder
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EditSearchActionSheetVMTest {
    @get:Rule
    val files = TemporaryFolder()

    private val editor = EditSearchActionSheetVM()
    private val action = CustomWebsearchActionBuilder("Example", "https://example.org")

    private fun dismissAndAwaitCleanup() = runBlocking {
        editor.onDismiss()
        editor.viewModelScope.coroutineContext.job.children.forEach { it.join() }
    }

    @Test
    fun savedIconSurvivesDismissal() {
        val icon = files.newFile()
        editor.init(null)
        editor.searchAction.value = action
        editor.setCustomIcon(icon.path)
        editor.onSave()
        dismissAndAwaitCleanup()
        assertTrue(icon.exists())
    }

    @Test
    fun cancellingDeletesOnlyTemporaryIcons() {
        val original = files.newFile()
        val first = files.newFile()
        val second = files.newFile()
        editor.init(action.copy(customIcon = original.path))
        editor.setCustomIcon(first.path)
        editor.setCustomIcon(second.path)
        dismissAndAwaitCleanup()
        assertTrue(original.exists())
        assertFalse(first.exists())
        assertFalse(second.exists())
    }

    @Test
    fun replacingAnIconLeavesPersistedFilesToTheRepository() {
        val original = files.newFile()
        val replacement = files.newFile()
        editor.init(action.copy(customIcon = original.path))
        editor.setCustomIcon(replacement.path)
        editor.onSave()
        dismissAndAwaitCleanup()
        assertTrue(original.exists())
        assertTrue(replacement.exists())
    }

    @Test
    fun switchingToBuiltInDiscardsTemporaryIcon() {
        val icon = files.newFile()
        editor.init(action)
        editor.setCustomIcon(icon.path)
        editor.setIcon(SearchActionIcon.Search)
        editor.onSave()
        dismissAndAwaitCleanup()
        assertFalse(icon.exists())
    }
}
