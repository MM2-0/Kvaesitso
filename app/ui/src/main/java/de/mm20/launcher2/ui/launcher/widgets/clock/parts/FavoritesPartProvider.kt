package de.mm20.launcher2.ui.launcher.widgets.clock.parts

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import de.mm20.launcher2.preferences.ui.UiSettings
import de.mm20.launcher2.search.SavableSearchable
import de.mm20.launcher2.searchable.PinnedLevel
import de.mm20.launcher2.services.favorites.FavoritesService
import de.mm20.launcher2.ui.launcher.search.common.grid.SearchResultGrid
import de.mm20.launcher2.widgets.CalendarWidget
import de.mm20.launcher2.widgets.WidgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class FavoritesPartProvider : PartProvider, KoinComponent {

    private val favoritesService: FavoritesService by inject()
    private val widgetRepository: WidgetRepository by inject()
    private val uiSettings: UiSettings by inject()

    override fun getRanking(context: Context): Flow<Int> = flow {
        emit(Int.MAX_VALUE)
    }

    @Composable
    override fun Component(compactLayout: Boolean) {
        val columns by remember {
            uiSettings.gridSettings.map {
                it.columnCount
            }
        }.collectAsState(0)
        val dockRows by uiSettings.dockRows.collectAsState(1)
        val scrollable by remember { uiSettings.dockScrollable }.collectAsState(false)
        val infiniteScroll by remember { uiSettings.dockInfiniteScroll }.collectAsState(false)
        val excludeCalendar by remember { widgetRepository.exists(CalendarWidget.Type) }.collectAsState(
            true
        )

        val pageSize = columns * dockRows

        val favorites by remember(pageSize, scrollable, excludeCalendar) {
            getDockItems(
                excludeTypes = if (excludeCalendar) listOf("calendar", "tag") else listOf("tag"),
                pageSize = pageSize,
                scrollable = scrollable,
            )
        }.collectAsState(emptyList())


        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            if (pageSize > 0 && favorites.size > pageSize) {
                val pages = remember(favorites, pageSize) { favorites.chunked(pageSize) }
                DockPager(
                    pageCount = pages.size,
                    infiniteScroll = infiniteScroll,
                ) { page ->
                    SearchResultGrid(
                        items = pages.getOrElse(page) { emptyList() },
                        showLabels = false,
                        columns = columns,
                        transitionKey = null,
                    )
                }
            } else {
                SearchResultGrid(
                    items = favorites,
                    showLabels = false,
                    columns = columns.coerceAtMost(favorites.size),
                    transitionKey = null,
                )
            }
        }
    }

    /**
     * A single page is filled up with frequently used items. Additional pages are only added for
     * items that the user has pinned.
     */
    private fun getDockItems(
        excludeTypes: List<String>,
        pageSize: Int,
        scrollable: Boolean,
    ): Flow<List<SavableSearchable>> {
        val firstPage = favoritesService.getFavorites(
            excludeTypes = excludeTypes,
            minPinnedLevel = PinnedLevel.FrequentlyUsed,
            limit = pageSize,
        )
        if (!scrollable) return firstPage

        val pinned = favoritesService.getFavorites(
            excludeTypes = excludeTypes,
            minPinnedLevel = PinnedLevel.AutomaticallySorted,
        )
        return combine(firstPage, pinned) { first, all ->
            if (all.size > pageSize) all else first
        }
    }
}
