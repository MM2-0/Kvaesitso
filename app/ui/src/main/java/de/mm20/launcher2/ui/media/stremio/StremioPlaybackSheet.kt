package de.mm20.launcher2.ui.media.stremio
import de.mm20.launcher2.ui.component.dialogs.TelosBottomSheet
import de.mm20.launcher2.i18n.R as I18nR

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.mm20.launcher2.comms.stremio.StremioPlaybackSettings
import de.mm20.launcher2.ui.component.preferences.ListPreference
import de.mm20.launcher2.ui.component.preferences.ListPreferenceItem
import de.mm20.launcher2.ui.component.preferences.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import java.util.Locale
import de.mm20.launcher2.ui.downloads.torrentSettingsItems

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StremioPlaybackSheet(cacheOnly: Boolean = false, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf<StremioPlaybackSettings?>(null) }
    var freeSpace by remember { mutableStateOf<Long?>(null) }
    var removableAvailable by remember { mutableStateOf(false) }
    LaunchedEffect(context, settings?.removableCache) {
        while (true) {
            val selected = settings ?: StremioPlaybackSettings()
            val storage = withContext(Dispatchers.IO) {
                (StremioPlaybackSettings.removableCacheDirectory(context) != null) to selected.cacheDirectory(context)?.usableSpace
            }
            removableAvailable = storage.first
            freeSpace = storage.second
            delay(5_000)
        }
    }
    LaunchedEffect(Unit) {
        settings = withContext(Dispatchers.IO) { StremioPlaybackSettings.load(context) }
        snapshotFlow { settings }.filterNotNull().collect { value ->
            withContext(Dispatchers.IO) { StremioPlaybackSettings.save(context, value) }
        }
    }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val languages = remember(locale) {
        Locale.getISOLanguages().map { it to Locale.forLanguageTag(it).getDisplayLanguage(locale) }.sortedBy { it.second }
    }
    TelosBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Text(stringResource(I18nR.string.au22_stremio_label) + " · " + stringResource(I18nR.string.settings), Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge) }
            settings?.let { s ->
                if (!cacheOnly) item {
                    StremioLanguagePreferences(s, languages) { settings = it }
                    var pipOnLeave by remember {
                        mutableStateOf(
                            de.mm20.launcher2.comms.media.video.VideoPrefs.pipOnLeave(
                                context,
                                de.mm20.launcher2.comms.media.video.VideoPrefs.PIP_STREMIO,
                            )
                        )
                    }
                    var pauseScreenOff by remember {
                        mutableStateOf(
                            de.mm20.launcher2.comms.media.video.VideoPrefs.pauseOnScreenOff(
                                context,
                                de.mm20.launcher2.comms.media.video.VideoPrefs.SCREEN_STREMIO,
                            )
                        )
                    }
                    SwitchPreference(
                        title = stringResource(I18nR.string.media_pause_screen_off_stremio),
                        summary = stringResource(I18nR.string.media_pause_screen_off_summary),
                        value = pauseScreenOff,
                        onValueChanged = {
                            pauseScreenOff = it
                            de.mm20.launcher2.comms.media.video.VideoPrefs.setPauseOnScreenOff(
                                context,
                                de.mm20.launcher2.comms.media.video.VideoPrefs.SCREEN_STREMIO,
                                it,
                            )
                        },
                    )
                    SwitchPreference(
                        title = stringResource(I18nR.string.au_media_pip_on_leave),
                        summary = stringResource(I18nR.string.au_media_pip_on_leave_summary),
                        value = pipOnLeave,
                        onValueChanged = {
                            pipOnLeave = it
                            de.mm20.launcher2.comms.media.video.VideoPrefs.setPipOnLeave(
                                context,
                                de.mm20.launcher2.comms.media.video.VideoPrefs.PIP_STREMIO,
                                it,
                            )
                        },
                    )
                    SwitchPreference(
                        title = stringResource(I18nR.string.stremio_auto_delete_watched_cache),
                        summary = stringResource(I18nR.string.stremio_auto_delete_watched_cache_summary),
                        value = s.autoDeleteWatchedCache,
                        onValueChanged = { settings = s.copy(autoDeleteWatchedCache = it) }
                    )
                    SwitchPreference(title = stringResource(I18nR.string.stremio_auto_next), value = s.autoNextEpisode,
                        onValueChanged = { settings = s.copy(autoNextEpisode = it) })
                    ListPreference(title = stringResource(I18nR.string.screenrec_resolution), value = s.resolution,
                        items = listOf(0, 480, 720, 1080, 1440, 2160).map {
                            ListPreferenceItem(if (it == 0) stringResource(I18nR.string.dl_t_select_none) else "${it}p", it)
                        }, onValueChanged = { settings = s.copy(resolution = it) })
                    ListPreference(title = stringResource(I18nR.string.au20_viewer_info_size), value = s.maxSizeGb,
                        items = listOf(0, 1, 2, 5, 10, 20, 50).map {
                            ListPreferenceItem(if (it == 0) stringResource(I18nR.string.dl_t_select_none) else "≤ $it GB", it)
                        }, onValueChanged = { settings = s.copy(maxSizeGb = it) })
                    SwitchPreference(title = stringResource(I18nR.string.stremio_hide_screeners), value = s.hideScreeners,
                        onValueChanged = { settings = s.copy(hideScreeners = it) })
                    SwitchPreference(title = stringResource(I18nR.string.au22_stremio_notify_episodes), value = s.notifyNewEpisodes,
                        onValueChanged = { settings = s.copy(notifyNewEpisodes = it) })

                    val plusState by StremioPlusPreferences.state.collectAsState()
                    LaunchedEffect(context) { StremioPlusPreferences.load(context) }
                    SwitchPreference(
                        title = stringResource(I18nR.string.stremio_plus_auto_sub_sync),
                        summary = stringResource(I18nR.string.stremio_plus_auto_sub_sync_summary),
                        value = plusState.autoSubtitleSync,
                        onValueChanged = { StremioPlusPreferences.setAutoSubtitleSync(context, it) },
                    )
                    SwitchPreference(
                        title = stringResource(I18nR.string.stremio_plus_skip_intro),
                        summary = stringResource(I18nR.string.stremio_plus_skip_intro_summary),
                        value = plusState.skipIntroEnabled,
                        onValueChanged = { StremioPlusPreferences.setSkipIntro(context, it) },
                    )
                    ListPreference(
                        title = stringResource(I18nR.string.stremio_plus_theme_accent),
                        value = plusState.themeAccent,
                        items = StremioThemeAccent.entries.map { ListPreferenceItem(it.label, it) },
                        onValueChanged = { StremioPlusPreferences.setThemeAccent(context, it) },
                    )
                }
                item {
                    ListPreference(title = stringResource(I18nR.string.stremio_http_cache), value = s.cacheGb,
                        items = StremioPlaybackSettings.cacheChoices.map { ListPreferenceItem("$it GB", it) },
                        onValueChanged = { settings = s.copy(cacheGb = it) })
                    if (removableAvailable || s.removableCache) {
                        ListPreference(title = stringResource(I18nR.string.stremio_http_cache), value = s.removableCache,
                            items = listOf(ListPreferenceItem(stringResource(I18nR.string.au_files_internal_storage), false),
                                ListPreferenceItem(stringResource(I18nR.string.au_files_sd_usb, "SD"), true)),
                            onValueChanged = { settings = s.copy(removableCache = it) })
                    }
                }
                freeSpace?.let { free ->
                    item {
                        Text(stringResource(I18nR.string.system_widget_free, android.text.format.Formatter.formatFileSize(context, free)),
                            Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                item { StremioSharedCacheControls(s) { settings = it } }
            }
            if (!cacheOnly) torrentSettingsItems()
        }
    }
}
