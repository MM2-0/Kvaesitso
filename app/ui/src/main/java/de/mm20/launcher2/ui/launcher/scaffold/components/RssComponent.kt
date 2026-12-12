package de.mm20.launcher2.ui.launcher.scaffold.components

import android.content.Intent
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
import de.mm20.launcher2.ui.launcher.scaffold.LauncherScaffoldState
import de.mm20.launcher2.ui.settings.feed.RssSourcesSheet
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onStart
import org.koin.compose.koinInject

internal class RssComponent : ScaffoldComponent() {
    override val survivesPause = true
    override val isAtTop = mutableStateOf<Boolean?>(true)
    override val isAtBottom = mutableStateOf<Boolean?>(true)

    @Composable
    override fun Component(modifier: Modifier, insets: PaddingValues, state: LauncherScaffoldState) {
        val repository: RssRepository = koinInject()
        val settings: FeedSettings = koinInject()
        val urls by settings.rssFeeds.collectAsStateWithLifecycle(null)
        var feeds by remember { mutableStateOf(emptyList<RssSource>()) }
        var loading by remember { mutableStateOf(false) }
        val refresh = remember { MutableSharedFlow<Boolean>(extraBufferCapacity = 1) }
        var managing by remember(isActive) { mutableStateOf(false) }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val list = rememberLazyListState()
        var filter by remember(urls) { mutableStateOf<String?>(null) }
        val visibleFeeds = remember(feeds, filter) {
            feeds.filter { filter == null || it.url == filter }
        }
        val headlines = remember(visibleFeeds) { visibleFeeds.headlines() }

        // The launcher keeps assigned pages composed off screen.
        LaunchedEffect(isActive, urls, lifecycle) {
            val sources = urls ?: return@LaunchedEffect
            if (!isActive) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                refresh.onStart { emit(false) }.collect { force ->
                    loading = true
                    try {
                        repository.sources(sources, force).collect { feeds = it }
                    } finally {
                        loading = false
                    }
                }
            }
        }

        SideEffect(list.canScrollBackward, list.canScrollForward) {
            isAtTop.value = !list.canScrollBackward
            isAtBottom.value = !list.canScrollForward
        }
        val scroll = remember(state) {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    state.onComponentScroll(-consumed.y)
                    return Offset.Zero
                }
            }
        }
        Box(modifier, contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().nestedScroll(scroll)
                    .padding(horizontal = 12.dp),
                contentPadding = insets,
                state = list,
                userScrollEnabled = !state.isDragged,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NewsTitle(Modifier.weight(1f), feeds, filter) { filter = it }
                        if (!urls.isNullOrEmpty()) {
                            IconButton(onClick = { refresh.tryEmit(true) }, enabled = !loading) {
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
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (visibleFeeds.any { it.failed }) {
                    item {
                        Text(
                            stringResource(R.string.rss_failed),
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (!loading && urls != null && (urls.isNullOrEmpty() || feeds.isNotEmpty()) && headlines.isEmpty()) {
                    item {
                        LauncherCard {
                            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(stringResource(if (urls.isNullOrEmpty()) R.string.rss_empty else R.string.rss_no_articles))
                                Button(onClick = { managing = true }) {
                                    Text(stringResource(R.string.rss_add))
                                }
                            }
                        }
                    }
                }
                items(headlines, key = { it.article.link }) { headline ->
                    StoryCard(headline)
                }
            }
        }
        if (isActive) {
            RssSourcesSheet(managing, feeds, settings, repository, onDismiss = { managing = false })
        }
    }
}

@Composable
private fun NewsTitle(
    modifier: Modifier,
    feeds: List<RssSource>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.clip(MaterialTheme.shapes.medium)
                .clickable(enabled = feeds.size > 1) { expanded = true }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val source = feeds.find { it.url == selected }
            Text(
                source?.feed?.title ?: source?.url ?: stringResource(R.string.rss_news),
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (feeds.size > 1) {
                Icon(
                    painterResource(R.drawable.arrow_drop_down_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rss_all)) },
                onClick = {
                    onSelect(null)
                    expanded = false
                },
            )
            for (feed in feeds) {
                DropdownMenuItem(
                    text = { Text(feed.feed?.title ?: feed.url) },
                    onClick = {
                        onSelect(feed.url)
                        expanded = false
                    },
                )
            }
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
