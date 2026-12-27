package de.mm20.launcher2.ui.launcher.scaffold.components

import android.annotation.SuppressLint
import android.content.Intent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import de.mm20.launcher2.feed.Headline
import de.mm20.launcher2.feed.RssRepository
import de.mm20.launcher2.feed.RssSource
import de.mm20.launcher2.feed.headlines
import de.mm20.launcher2.ktx.tryStartActivity
import de.mm20.launcher2.preferences.feed.FeedSettings
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.LauncherCard
import de.mm20.launcher2.ui.ktx.toIntOffset
import de.mm20.launcher2.ui.launcher.scaffold.Gesture
import de.mm20.launcher2.ui.launcher.scaffold.LauncherScaffoldState
import de.mm20.launcher2.ui.settings.feed.RssSourcesSheet
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

internal class RssComponent : ScaffoldComponent() {
    override val survivesPause = true
    override val showSearchBar = false
    override val isAtTop = mutableStateOf<Boolean?>(true)
    override val isAtBottom = mutableStateOf<Boolean?>(true)

    // Leave the search bar on the home page as the news page slides into view.
    @SuppressLint("ModifierFactoryExtensionFunction")
    override fun searchBarModifier(
        state: LauncherScaffoldState,
        defaultModifier: Modifier,
    ) = defaultModifier.absoluteOffset { state.currentOffset.toIntOffset() }

    @Composable
    override fun Component(modifier: Modifier, insets: PaddingValues, state: LauncherScaffoldState) {
        val repository: RssRepository = koinInject()
        val settings: FeedSettings = koinInject()
        val urls by settings.rssFeeds.collectAsStateWithLifecycle(null)
        var feeds by remember { mutableStateOf(emptyList<RssSource>()) }
        var loading by remember { mutableStateOf(false) }
        var refreshingPage by remember { mutableStateOf<Int?>(null) }
        val refresh = remember { MutableSharedFlow<String?>(extraBufferCapacity = 1) }
        val active = state.currentComponent === this && state.isSettledOnSecondaryPage
        var managing by remember(active) { mutableStateOf(false) }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val pager = rememberPagerState { feeds.size + 1 }
        val selected = feeds.getOrNull(pager.currentPage - 1)?.url
        val canRefresh = active && feeds.isNotEmpty() && !loading && refreshingPage == null
        val onRefresh: () -> Unit = { if (canRefresh) refresh.tryEmit(selected) }

        // The launcher keeps assigned pages composed off screen.
        LaunchedEffect(active, urls, lifecycle) {
            val sources = urls ?: return@LaunchedEffect
            if (!active) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                loading = true
                try {
                    repository.sources(sources, force = false).collect { feeds = it }
                } finally {
                    loading = false
                }
                refresh.collect { url ->
                    refreshingPage = pager.currentPage
                    try {
                        feeds = repository.refresh(feeds, url)
                    } finally {
                        refreshingPage = null
                    }
                }
            }
        }

        // Put All feeds next to Home. Continuing the opening swipe moves through sources.
        val opensRight = state.currentGesture == Gesture.SwipeRight
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Box(modifier, contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(insets)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (feeds.isEmpty()) {
                        Text(
                            stringResource(R.string.rss_news),
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    } else {
                        FeedTabs(Modifier.weight(1f), feeds, pager, opensRight)
                        IconButton(onClick = onRefresh, enabled = canRefresh) {
                            Icon(
                                painterResource(R.drawable.autorenew_24px),
                                stringResource(R.string.rss_refresh),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    IconButton(onClick = { managing = true }) {
                        Icon(
                            painterResource(R.drawable.settings_24px),
                            stringResource(R.string.rss_manage),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (loading && !urls.isNullOrEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = opensRight != rtl,
                    userScrollEnabled = active && !state.isDragged,
                    key = { page -> feeds.getOrNull(page - 1)?.url ?: "all" },
                ) { page ->
                    val source = feeds.getOrNull(page - 1)
                    val visible = if (source == null) feeds else listOf(source)
                    val list = rememberLazyListState()
                    if (page == pager.settledPage) {
                        SideEffect(list.canScrollBackward, list.canScrollForward) {
                            isAtTop.value = !list.canScrollBackward
                            isAtBottom.value = !list.canScrollForward
                        }
                    }
                    val headlines = remember(visible) { visible.headlines() }
                    PullToRefreshBox(
                        isRefreshing = refreshingPage == page,
                        onRefresh = onRefresh,
                        enabled = canRefresh && page == pager.settledPage,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            state = list,
                            userScrollEnabled = !state.isDragged,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (visible.any { it.failed }) {
                                item {
                                    Text(
                                        stringResource(R.string.rss_failed),
                                        modifier = Modifier.padding(12.dp),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            if (!loading && headlines.isEmpty() && (urls?.isEmpty() == true || feeds.isNotEmpty())) {
                                item { EmptyFeed(feeds.isEmpty()) { managing = true } }
                            }
                            items(headlines, key = { it.article.link }) { StoryCard(it) }
                        }
                    }
                }
            }
        }
        if (active) {
            RssSourcesSheet(managing, feeds, settings, repository, onDismiss = { managing = false })
        }
    }
}

@Composable
private fun FeedTabs(
    modifier: Modifier,
    feeds: List<RssSource>,
    pager: PagerState,
    opensRight: Boolean,
) {
    val scope = rememberCoroutineScope()
    val direction = LocalLayoutDirection.current
    val selected = pager.currentPage.coerceIn(0, feeds.size)
    CompositionLocalProvider(
        LocalLayoutDirection provides if (opensRight) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selected,
            modifier = modifier,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            edgePadding = 0.dp,
            divider = {},
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                repeat(feeds.size + 1) { index ->
                    val source = feeds.getOrNull(index - 1)
                    Tab(
                        selected = selected == index,
                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                        text = {
                            Text(
                                source?.feed?.title ?: source?.url?.toUri()?.host ?: stringResource(R.string.rss_all),
                                modifier = Modifier.widthIn(max = 192.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyFeed(noSubscriptions: Boolean, onAdd: () -> Unit) {
    LauncherCard {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(if (noSubscriptions) R.string.rss_empty else R.string.rss_no_articles))
            Button(onClick = onAdd) { Text(stringResource(R.string.rss_add)) }
        }
    }
}

@Composable
private fun StoryCard(headline: Headline) {
    val article = headline.article
    val context = LocalContext.current
    LauncherCard {
        Row(
            Modifier.fillMaxWidth().clickable {
                if (!context.tryStartActivity(Intent(Intent.ACTION_VIEW, article.link.toUri()))) {
                    Toast.makeText(context, R.string.rss_no_browser, Toast.LENGTH_SHORT).show()
                }
            }.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val time = article.published?.let { DateUtils.getRelativeTimeSpanString(it) }
                Text(
                    if (time == null) headline.source else "${headline.source} · $time",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(article.title, style = MaterialTheme.typography.titleMedium)
                article.summary?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            article.image?.let {
                AsyncImage(
                    model = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(88.dp).clip(MaterialTheme.shapes.small),
                )
            }
        }
    }
}
