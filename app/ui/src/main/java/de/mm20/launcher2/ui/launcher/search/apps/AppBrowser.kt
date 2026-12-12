package de.mm20.launcher2.ui.launcher.search.apps

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import de.mm20.launcher2.ui.layout.BottomReversed
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class BrowserSlot { Header, Pages }

@Composable
internal fun AppBrowser(
    pager: PagerState,
    categoriesState: LazyListState,
    alphabeticalState: LazyListState,
    padding: PaddingValues,
    userScrollEnabled: Boolean,
    reverse: Boolean,
    onHeaderScroll: (Int) -> Unit,
    header: @Composable () -> Unit,
    categories: LazyListScope.() -> Unit,
    alphabetical: LazyListScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val activePage = pager.settledPage
    val activeList = if (activePage == 0) categoriesState else alphabeticalState

    // Reset only when a switch commits. A cancelled drag keeps its position.
    // Re-anchor both lists to the header before the incoming spacer expands.
    SideEffect(activePage) {
        categoriesState.requestScrollToItem(0)
        alphabeticalState.requestScrollToItem(0)
    }

    // Measure one shared header. Each list reserves its height as its first item, so
    // vertical gestures anywhere use the same scroll state while only apps slide sideways.
    SubcomposeLayout(
        Modifier.fillMaxSize().clipToBounds().padding(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
        )
    ) { constraints ->
        val headerPlaceable = subcompose(BrowserSlot.Header) {
            Column(
                Modifier.fillMaxWidth()
                    .scrollable(
                        state = activeList,
                        orientation = Orientation.Vertical,
                        reverseDirection = !reverse,
                        enabled = userScrollEnabled,
                    )
                    .padding(
                        if (reverse) PaddingValues(bottom = padding.calculateBottomPadding())
                        else PaddingValues(top = padding.calculateTopPadding())
                    ),
                verticalArrangement = if (reverse) Arrangement.BottomReversed else Arrangement.Top,
            ) {
                header()
            }
        }.single().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))

        val height = headerPlaceable.height
        fun hiddenHeight(): Int = if (activeList.firstVisibleItemIndex == 0) {
            activeList.firstVisibleItemScrollOffset.coerceAtMost(height)
        } else {
            height
        }

        val pages = subcompose(BrowserSlot.Pages) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = userScrollEnabled,
            ) { page ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = if (page == 0) categoriesState else alphabeticalState,
                    reverseLayout = reverse,
                    contentPadding = if (reverse) PaddingValues(top = padding.calculateTopPadding())
                        else PaddingValues(bottom = padding.calculateBottomPadding()),
                    userScrollEnabled = userScrollEnabled,
                ) {
                    item(key = "browser-header") {
                        // Start the incoming list directly under the visible part of the header.
                        // Keep the header as the first visible key even when fully scrolled away.
                        val reserved = if (page == activePage) height else (height - hiddenHeight()).coerceAtLeast(1)
                        Spacer(Modifier.height(reserved.toDp()))
                    }
                    if (page == 0) categories() else alphabetical()
                }
            }
        }.single().measure(constraints)

        layout(pages.width, pages.height) {
            // Uncover the top of the page progressively. Reversing a swipe also reverses
            // this motion without changing the scroll position of either list.
            val hidden = hiddenHeight()
            val progress = abs(pager.currentPage - activePage + pager.currentPageOffsetFraction)
            val reveal = (hidden * progress.coerceIn(0f, 1f)).roundToInt()
            val remaining = hidden - reveal
            pages.place(0, if (reverse) -reveal else reveal)
            if (remaining < height) {
                headerPlaceable.place(0, if (reverse) pages.height - height + remaining else -remaining)
            }
            onHeaderScroll(remaining)
        }
    }
}
