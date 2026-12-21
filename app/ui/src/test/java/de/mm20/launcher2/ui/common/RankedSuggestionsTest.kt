package de.mm20.launcher2.ui.common

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RankedSuggestionsTest {
    @Test
    fun fillsGapsWithoutChangingOrder() = runBlocking {
        val items = listOf("private", "personal", "private", "work", "other")
        val counts = mutableListOf<Int>()
        val result = rankedSuggestions(2, { count ->
            counts.add(count)
            flowOf(items.take(count))
        }) { it == "private" }.single()
        assertEquals(listOf("personal", "work"), result)
        assertEquals(listOf(2, 4), counts)
    }

    @Test
    fun stopsWhenAllCandidatesAreExcluded() = runBlocking {
        val result = rankedSuggestions(2, { flowOf(listOf(1, 2).take(it)) }) { true }.single()
        assertEquals(emptyList<Int>(), result)
    }

    @Test
    fun keepsObservingWhenTheRankingChanges() = runBlocking {
        val result = rankedSuggestions(2, { count ->
            if (count == 2) flowOf(listOf(1, 2), listOf(0, 1))
            else flowOf(listOf(0, 1, 2), listOf(3, 2, 1))
        }) { it == 0 }.toList()
        assertEquals(listOf(listOf(1, 2), listOf(1, 2), listOf(3, 2)), result)
    }

    @Test
    fun noSlotsSkipsTheQuery() = runBlocking {
        val result = rankedSuggestions<Int>(0, { error("Unexpected query") }) { false }.single()
        assertEquals(emptyList<Int>(), result)
    }
}
