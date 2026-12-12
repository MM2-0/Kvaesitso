package de.mm20.launcher2.ui.launcher.scaffold.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import de.mm20.launcher2.ui.launcher.scaffold.LauncherScaffoldState
import de.mm20.launcher2.ui.launcher.search.SearchColumn
import de.mm20.launcher2.ui.launcher.search.SearchVM

internal class SearchComponent(
    private val reverse: Boolean = false,
    private val openKeyboard: Boolean = true,
) : ScaffoldComponent() {

    override val isAtTop: MutableState<Boolean?> = mutableStateOf(true)

    override val isAtBottom: MutableState<Boolean?> = mutableStateOf(true)

    final override var reverseScrolling: Boolean by mutableStateOf(reverse)
        private set

    // Null outside the app browser, where the usual floating search bar takes over.
    var browserScrollOffset by mutableStateOf<Int?>(null)
        private set

    override val hasIme: Boolean = true

    override var isSticky: Boolean by mutableStateOf(false)

    @Composable
    override fun Component(
        modifier: Modifier,
        insets: PaddingValues,
        state: LauncherScaffoldState
    ) {
        val searchVM = viewModel<SearchVM>()
        val lazyListState = rememberLazyListState()
        val alphabeticalState = rememberLazyListState()
        val browsePager = rememberPagerState(initialPage = 1) { 2 }
        val allAppsEnabled by searchVM.allAppsEnabled.collectAsState(false)
        val browsing = searchVM.isSearchEmpty.value && allAppsEnabled
        val reverseSearch = reverse && !browsing
        val visibleList = if (browsing && browsePager.settledPage == 1) alphabeticalState else lazyListState

        SideEffect {
            reverseScrolling = reverseSearch
            if (!browsing) browserScrollOffset = null
        }

        SideEffect(isActive) {
            if (!isActive) {
                searchVM.reset()
                lazyListState.requestScrollToItem(0, 0)
                alphabeticalState.requestScrollToItem(0, 0)
            }
        }

        SideEffect(searchVM.searchQuery.value, searchVM.filters.value) {
            if (state.currentProgress > 0f && state.currentProgress < 1f) return@SideEffect
            lazyListState.requestScrollToItem(0, 0)
        }

        SideEffect(visibleList, visibleList.canScrollForward, visibleList.canScrollBackward, reverseSearch) {
            isAtBottom.value =
                !visibleList.canScrollForward && !reverseSearch || !visibleList.canScrollBackward && reverseSearch
            isAtTop.value =
                !visibleList.canScrollForward && reverseSearch || !visibleList.canScrollBackward && !reverseSearch
        }

        SideEffect(searchVM.isSearchEmpty.value) {
            isSticky = !searchVM.isSearchEmpty.value
        }


        val scrollConnection = remember(state, reverseSearch) {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (consumed.y != 0f) {
                        searchVM.bestMatch.value = null
                        state.isSearchBarFocused = false
                        state.onComponentScroll(if (reverseSearch) consumed.y else -consumed.y)
                    }
                    return super.onPostScroll(consumed, available, source)
                }
            }
        }

        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {

            SearchColumn(
                modifier = Modifier
                    .nestedScroll(scrollConnection)
                    .widthIn(max = 916.dp)
                    .fillMaxHeight(),
                paddingValues = insets,
                state = lazyListState,
                alphabeticalState = alphabeticalState,
                browsePager = browsePager,
                onBrowserScroll = { browserScrollOffset = it },
                reverse = reverseSearch,
                userScrollEnabled = !state.isDragged,
                active = isActive,
                onHideKeyboard = {
                    state.isSearchBarFocused = false
                }
            )
        }
    }

    override suspend fun onDismiss(state: LauncherScaffoldState) {
        super.onDismiss(state)
    }

    override fun onPreActivate(state: LauncherScaffoldState) {
        super.onPreActivate(state)
        if (openKeyboard) {
            state.isSearchBarFocused = true
        }
    }

    override fun onPreDismiss(state: LauncherScaffoldState) {
        super.onPreDismiss(state)
        state.isSearchBarFocused = false
    }
}