package de.mm20.launcher2.ui.launcher.search.apps

import de.mm20.launcher2.applications.AppCategory
import de.mm20.launcher2.preferences.ui.AppCategorySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppCategoryAssignmentsTest {
    private val personal = "app://example.package:Main"
    private val work = "$personal:10"

    @Test
    fun manualAndAutomaticChoicesAreProfileSpecific() {
        val settings = AppCategorySettings().assign(setOf(work), AppCategory.HEALTH_FITNESS)
        assertNull(settings.assignedCategory(personal))
        val moved = settings.assign(setOf(personal), AppCategory.OTHER)
        assertEquals(AppCategory.OTHER, moved.assignedCategory(personal))
        assertEquals(settings, moved.assign(setOf(personal), null))
    }

    @Test
    fun bulkAssignmentUpdatesOnlyTheSelectionAndKeepsDisplaySettings() {
        val previous = AppCategorySettings(columns = 1, overrides = mapOf(work to "NEWS", personal to "OTHER"))
        val result = previous.assign(setOf(personal, "another"), AppCategory.DEVELOPER_TOOLS)
        assertEquals(1, result.columns)
        assertEquals(AppCategory.NEWS, result.assignedCategory(work))
        assertEquals(AppCategory.DEVELOPER_TOOLS, result.assignedCategory(personal))
        assertEquals(AppCategory.DEVELOPER_TOOLS, result.assignedCategory("another"))
        assertEquals(AppCategory.OTHER, previous.assignedCategory(personal))
    }

    @Test
    fun unknownCategoryFromBackupUsesAutomaticGrouping() {
        val settings = AppCategorySettings(overrides = mapOf(personal to "UNKNOWN"))
        assertNull(settings.assignedCategory(personal))
    }

    @Test
    fun oldCustomOrderPreservesOtherAtTheEndAndIncludesAllNewCategories() {
        val result = orderedAppCategories(listOf("NEWS", "GAMES", "OTHER"))
        assertEquals(listOf(AppCategory.NEWS, AppCategory.GAMES), result.take(2))
        assertEquals(AppCategory.OTHER, result.last())
        assertEquals(AppCategory.entries.size, result.size)
        assertEquals(AppCategory.entries.toSet(), result.toSet())
        assertEquals(AppCategory.OTHER, orderedAppCategories(listOf("OTHER", "NEWS")).first())
    }
}
