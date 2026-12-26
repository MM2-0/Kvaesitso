package de.mm20.launcher2.ui.media.video
import de.mm20.launcher2.ui.component.dialogs.TelosBottomSheet
import de.mm20.launcher2.i18n.R as I18nR

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import java.util.Locale

private data class SubtitleChoice(val key: String, val group: Tracks.Group, val index: Int,
    val language: String, val label: String, val selected: Boolean)

/** Cycle through supported subtitle tracks and the off state without changing audio selection. */
internal fun nextSubtitleIndex(current: Int, trackCount: Int, direction: Int): Int {
    if (trackCount <= 0) return -1
    val count = trackCount + 1
    return ((current + 1 + direction) % count + count) % count - 1
}

internal fun cycleSubtitle(player: Player, direction: Int) {
    val choices = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        .flatMap { group -> (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it } }
    if (choices.isEmpty()) return
    val disabled = C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes
    val current = if (disabled) -1 else choices.indexOfFirst { (group, index) -> group.isTrackSelected(index) }
    val next = nextSubtitleIndex(current, choices.size, direction)
    val builder = player.trackSelectionParameters.buildUpon()
    if (next < 0) builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
    else {
        val (group, index) = choices[next]
        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
    }
    player.trackSelectionParameters = builder.build()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubtitleSelectionSheet(
    player: Player,
    onDismiss: () -> Unit,
    onFile: () -> Unit,
    onOnline: () -> Unit,
    subtitleSizeScale: Float = 1.0f,
    onSubtitleSizeChange: (Float) -> Unit = {},
    subtitleDelayMs: Long = 0L,
    onSubtitleDelayChange: (Long) -> Unit = {},
) {
    var revision by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) { revision++ }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val choices = remember(player, revision, locale, query) {
        player.currentTracks.groups.flatMapIndexed { groupIndex, group ->
            if (group.type != C.TRACK_TYPE_TEXT) emptyList() else (0 until group.length).map { index ->
                val format = group.getTrackFormat(index)
                val language = format.language?.let { Locale.forLanguageTag(it).getDisplayLanguage(locale) }.orEmpty()
                SubtitleChoice("$groupIndex:$index", group, index, language,
                    format.label.orEmpty().ifBlank { format.language.orEmpty().ifBlank { "#${index + 1}" } }, group.isTrackSelected(index))
            }
        }.filter { query.isBlank() || (it.language + " " + it.label).contains(query, ignoreCase = true) }
            .sortedWith(compareBy({ it.language }, { it.label }))
    }
    val disabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
    TelosBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f).navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text(stringResource(I18nR.string.hc_subtitles), style = MaterialTheme.typography.titleLarge)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("S" to 0.85f, "M" to 1.0f, "L" to 1.25f).forEach { (label, scale) ->
                    FilterChip(
                        selected = kotlin.math.abs(subtitleSizeScale - scale) < 0.05f,
                        onClick = { onSubtitleSizeChange(scale) },
                        label = { Text(label) },
                    )
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = { onSubtitleDelayChange(subtitleDelayMs - 500L) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text("-0.5s") }
                TextButton(
                    onClick = { onSubtitleDelayChange(0L) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    val sec = subtitleDelayMs / 1000.0
                    Text(String.format(Locale.US, "%+.1fs", sec))
                }
                OutlinedButton(
                    onClick = { onSubtitleDelayChange(subtitleDelayMs + 500L) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text("+0.5s") }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                item {
                    OutlinedTextField(query, { query = it }, label = { Text(stringResource(I18nR.string.hc_search)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                }
                item {
                    Row(Modifier.fillMaxWidth().clickable {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                        onDismiss()
                    }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = disabled, onClick = null)
                        Text(stringResource(I18nR.string.dl_t_select_none))
                    }
                }
                items(choices, key = { it.key }) { choice ->
                    Row(Modifier.fillMaxWidth().clickable {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(choice.group.mediaTrackGroup, choice.index)).build()
                        onDismiss()
                    }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = choice.selected && !disabled, onClick = null)
                        Column(Modifier.weight(1f)) {
                            if (choice.language.isNotBlank()) Text(choice.language, style = MaterialTheme.typography.titleSmall)
                            Text(choice.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            TextButton(onClick = onOnline, modifier = Modifier.fillMaxWidth()) { Text(stringResource(I18nR.string.hc_search_online)) }
            TextButton(onClick = onFile, modifier = Modifier.fillMaxWidth()) { Text(stringResource(I18nR.string.hc_from_a_file)) }
            Spacer(Modifier.height(16.dp))
        }
    }
}
