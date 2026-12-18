package de.mm20.launcher2.ui.launcher.search.apps

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class CategoryPreviewTest {
    @Test
    fun alphabeticalPreviewsSkipAllKeyLookups() {
        val apps = List(500) { it }
        assertEquals(listOf(0, 1, 2), apps.categoryPreview(emptyMap()) { error("Unused") })
        assertEquals(listOf(0, 1, 2, 3), apps.take(4).categoryPreview(emptyMap()) { error("Unused") })
    }

    @Test
    fun mostUsedMatchesStableFullSortAndReadsEachKeyOnce() {
        val random = Random(23)
        for (size in (0..50) + 500) {
            val apps = List(size) { it.toString() }
            val counts = apps.filter { random.nextBoolean() }.associateWith { random.nextInt(5) }
            val expected = apps.sortedByDescending { counts[it] ?: 0 }.take(if (size > 4) 3 else 4)
            var reads = 0
            val actual = apps.categoryPreview(counts) { reads++; it }
            assertEquals(expected, actual)
            assertEquals(if (counts.isEmpty()) 0 else size, reads)
        }
    }
}
