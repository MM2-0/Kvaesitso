package de.mm20.launcher2.ui.launcher.widgets.clock.parts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.ui.locals.LocalPreferDarkContentOverWallpaper

/**
 * A row of horizontally scrollable dock pages with a page indicator below.
 *
 * @param infiniteScroll whether the first page follows after the last page, and vice versa
 */
@Composable
internal fun DockPager(
    pageCount: Int,
    modifier: Modifier = Modifier,
    infiniteScroll: Boolean = false,
    pageContent: @Composable (page: Int) -> Unit,
) {
    // For infinite scrolling, the actual pages are repeated in a very large number of virtual pages.
    // These need to be realigned whenever the number of actual pages changes.
    val pagerState = key(infiniteScroll, if (infiniteScroll) pageCount else 0) {
        val virtualPageCount = if (infiniteScroll) Int.MAX_VALUE else pageCount
        rememberPagerState(
            initialPage = if (infiniteScroll) virtualPageCount / 2 / pageCount * pageCount else 0,
        ) { virtualPageCount }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(ConsumeHorizontalOverscroll),
            state = pagerState,
            // The last page can have fewer rows than the others. Keeping its neighbor composed
            // ensures that the dock doesn't change its height.
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top,
        ) { page ->
            pageContent(page % pageCount)
        }
        PageIndicator(
            modifier = Modifier.padding(top = 4.dp),
            pageCount = pageCount,
            currentPage = pagerState.currentPage % pageCount,
        )
    }
}

@Composable
private fun PageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    val color = if (LocalPreferDarkContentOverWallpaper.current) Color.Black else Color.White
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(pageCount) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(
                        color.copy(alpha = if (it == currentPage) 0.9f else 0.4f),
                        CircleShape,
                    )
            )
        }
    }
}

/**
 * Prevents that swiping beyond the first or last page triggers the launcher's swipe gestures.
 */
private object ConsumeHorizontalOverscroll : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = available.copy(y = 0f)

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = available.copy(y = 0f)
}
