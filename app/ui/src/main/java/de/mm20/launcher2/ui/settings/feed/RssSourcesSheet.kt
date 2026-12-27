package de.mm20.launcher2.ui.settings.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.feed.RssRepository
import de.mm20.launcher2.feed.RssSource
import de.mm20.launcher2.feed.normalizeFeedUrl
import de.mm20.launcher2.preferences.feed.FeedSettings
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.DismissableBottomSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun RssSourcesSheet(
    expanded: Boolean,
    sources: List<RssSource>,
    settings: FeedSettings,
    repository: RssRepository,
    onDismiss: () -> Unit,
) {
    DismissableBottomSheet(expanded, onDismiss) {
        var address by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<Int?>(null) }
        var saving by remember { mutableStateOf(false) }
        var removing by remember { mutableStateOf<RssSource?>(null) }
        val scope = rememberCoroutineScope()
        LazyColumn(
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.rss_manage),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(painterResource(R.drawable.close_24px), stringResource(R.string.close))
                    }
                }
                Text(stringResource(R.string.rss_help), style = MaterialTheme.typography.bodyMedium)
            }
            item {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = address,
                    onValueChange = {
                        address = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.rss_address)) },
                    placeholder = { Text("https://example.org/feed.xml") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    enabled = !saving,
                    isError = error != null,
                )
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            item {
                Button(
                    enabled = address.isNotBlank() && !saving,
                    onClick = {
                        val url = normalizeFeedUrl(address)
                        when {
                            url == null -> error = R.string.rss_invalid
                            sources.any { it.url == url } -> error = R.string.rss_duplicate
                            else -> scope.launch {
                                saving = true
                                error = null
                                try {
                                    repository.load(url)
                                    settings.addRssFeed(url)
                                    address = ""
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    error = R.string.rss_load_error
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.rss_add))
                }
            }
            items(sources, key = { it.url }) { source ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        source.feed?.let { Text(it.title, style = MaterialTheme.typography.titleMedium) }
                        Text(
                            source.url,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (source.failed) {
                            Text(stringResource(R.string.rss_unavailable), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    IconButton(onClick = { removing = source }) {
                        Icon(
                            painterResource(R.drawable.delete_24px),
                            stringResource(R.string.rss_remove, source.feed?.title ?: source.url),
                        )
                    }
                }
            }
        }
        removing?.let { source ->
            AlertDialog(
                onDismissRequest = { removing = null },
                title = { Text(stringResource(R.string.rss_remove_title)) },
                text = { Text(source.feed?.title ?: source.url) },
                confirmButton = {
                    TextButton(onClick = {
                        settings.removeRssFeed(source.url)
                        scope.launch { repository.remove(source.url) }
                        removing = null
                        error = null
                    }) { Text(stringResource(R.string.rss_remove_action)) }
                },
                dismissButton = {
                    TextButton(onClick = { removing = null }) { Text(stringResource(android.R.string.cancel)) }
                },
            )
        }
    }
}
