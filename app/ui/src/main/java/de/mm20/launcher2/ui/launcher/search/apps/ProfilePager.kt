package de.mm20.launcher2.ui.launcher.search.apps

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private val TabsHeight = 48.dp

/**
 * A [LazyColumn] for each profile. The favorites and the profile tabs stay in place when swiping
 * between them, and swipes that start on the favorites are left to the parent.
 */
@Composable
internal fun ProfilePager(
    pagerState: PagerState,
    state: LazyListState,
    onStateChange: (LazyListState) -> Unit,
    swipeEnabled: Boolean,
    userScrollEnabled: Boolean,
    contentPadding: PaddingValues,
    reverseLayout: Boolean,
    content: LazyListScope.(page: Int) -> Unit,
) {
    var touchesFavorites by remember { mutableStateOf(false) }
    var pinTabs by remember { mutableStateOf(true) }

    val dispatcher = remember { NestedScrollDispatcher() }
    val favoritesConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!touchesFavorites || available.x == 0f) return Offset.Zero
                dispatcher.dispatchPostScroll(Offset.Zero, available, source)
                return available
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!touchesFavorites || available.x == 0f) return Velocity.Zero
                dispatcher.dispatchPostFling(Velocity.Zero, available)
                return available
            }
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .nestedScroll(favoritesConnection, dispatcher)
            .pointerInput(state, reverseLayout) {
                awaitEachGesture {
                    val down =
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (pagerState.isScrollInProgress) return@awaitEachGesture
                    val y = if (reverseLayout) size.height - down.position.y else down.position.y
                    val tabsStart = state.tabsStart
                    touchesFavorites =
                        if (tabsStart != null) y < tabsStart else state.firstVisibleItemIndex == 0
                    pinTabs = tabsStart != null
                }
            },
        userScrollEnabled = swipeEnabled,
        flingBehavior = PagerDefaults.flingBehavior(pagerState, snapPositionalThreshold = 0.15f),
        overscrollEffect = null,
    ) { page ->
        val pageState = remember {
            if (state.tabsStart != null || state.firstVisibleItemIndex == 0) {
                LazyListState(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
            } else {
                // The profile tabs always follow the favorites item
                LazyListState(1)
            }
        }
        LaunchedEffect(pagerState.currentPage) {
            if (page == pagerState.currentPage) onStateChange(pageState)
        }

        val layer = rememberGraphicsLayer()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    val offset = pagerState.getOffsetDistanceInPages(page)
                    if (offset == 0f) {
                        drawContent()
                        return@drawWithContent
                    }
                    val tabsStart = pageState.tabsStart?.takeIf { pinTabs }
                    val tabsEnd = if (tabsStart != null) tabsStart + TabsHeight.toPx() else 0f
                    val split = if (reverseLayout) size.height - tabsEnd else tabsEnd
                    val tabsClip = if (reverseLayout) ClipOp.Difference else ClipOp.Intersect
                    val appsClip = if (reverseLayout) ClipOp.Intersect else ClipOp.Difference

                    if (page == pagerState.currentPage) {
                        val direction = if (layoutDirection == LayoutDirection.Rtl) 1 else -1
                        translate(left = offset * size.width * direction) {
                            clipRect(bottom = split, clipOp = tabsClip) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                    layer.record { this@drawWithContent.drawContent() }
                    layer.alpha = 1f - abs(offset).coerceAtMost(1f)
                    clipRect(bottom = split, clipOp = appsClip) {
                        drawLayer(layer)
                    }
                },
            state = pageState,
            userScrollEnabled = userScrollEnabled,
            contentPadding = contentPadding,
            reverseLayout = reverseLayout,
        ) {
            content(page)
        }
    }
}

/**
 * The distance of the profile tabs from the start of the list, null if they are not visible
 */
private val LazyListState.tabsStart: Float?
    get() = layoutInfo.visibleItemsInfo.find { it.key == "apps-before" }
        ?.let { (it.offset - layoutInfo.viewportStartOffset).toFloat() }
