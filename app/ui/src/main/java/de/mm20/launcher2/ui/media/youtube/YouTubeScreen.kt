package de.mm20.launcher2.ui.media.youtube

import de.mm20.launcher2.ui.component.dialogs.TelosDropdownMenu
import de.mm20.launcher2.ui.component.virtualAppPopup
import androidx.activity.compose.BackHandler
import kotlin.ranges.*
import kotlin.collections.*
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults

import de.mm20.launcher2.ui.component.TelosCyber
import de.mm20.launcher2.ui.component.TelosCyberHeading
import de.mm20.launcher2.i18n.R as I18nR
import de.mm20.launcher2.base.R as BaseR

import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.mm20.launcher2.comms.youtube.YouTubePlaylistSummary
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import de.mm20.launcher2.ui.R

@Composable
fun YouTubeScreen(music: Boolean, vm: YouTubeViewModel, initialLink: String? = null, linkRequestId: Long = 0L, openLibraryRequest: Long = 0L) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val notice = remember(appContext) { YouTubeNoticePreferences(appContext) }
    var noticeSeen by remember(notice, music) { mutableStateOf(notice.seen(music)) }
    if (!noticeSeen) {
        val acknowledge = remember(notice, music) {
            {
                notice.acknowledge(music)
                noticeSeen = true
            }
        }
        YouTubeUseNoticeDialog(onAcknowledge = acknowledge, onDismiss = acknowledge)
        return
    }
    LaunchedEffect(music) { vm.reconnect(context) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    var query by rememberSaveable(music) { mutableStateOf("") }
    var searchExpanded by rememberSaveable(music) { mutableStateOf(false) }
    var registeringLinks by remember { mutableStateOf(false) }
    var linkStatus by remember { mutableStateOf<Int?>(null) }
    var accountPanel by rememberSaveable { mutableStateOf(false) }
    var browserUnavailable by rememberSaveable { mutableStateOf(false) }
    val allEntries by vm.results.collectAsStateWithLifecycle()
    val favorites by vm.library.favorites.collectAsStateWithLifecycle()
    val playlists by vm.library.playlists.collectAsStateWithLifecycle()
    val userPlaylists by vm.userPlaylists.collectAsStateWithLifecycle(emptyList<de.mm20.launcher2.comms.youtube.YouTubePlaylistSummary>())
    val sessionExpired by vm.sessionExpired.collectAsStateWithLifecycle()
    val loadingAccount by vm.isLoadingPlaylists.collectAsStateWithLifecycle()

    var shelf by rememberSaveable(music) { mutableStateOf("search") }
    var consumedLibraryRequest by rememberSaveable(music) { mutableLongStateOf(0L) }
    LaunchedEffect(openLibraryRequest, music) {
        if (openLibraryRequest != 0L && openLibraryRequest != consumedLibraryRequest) {
            consumedLibraryRequest = openLibraryRequest
            shelf = "favorites"
            query = ""
            searchExpanded = false
        }
    }
    var consumedLinkRequest by rememberSaveable(music) { mutableStateOf<Long?>(null) }
    LaunchedEffect(music, initialLink, linkRequestId) {
        vm.loadUserPlaylists(context)
        val newRequest = consumedLinkRequest != linkRequestId
        if (initialLink != null && (newRequest || (vm.results.value[music].isNullOrEmpty() && !vm.searching.value))) {
            consumedLinkRequest = linkRequestId
            query = (de.mm20.launcher2.comms.youtube.flow.parseYouTubeLink(initialLink) as?
                de.mm20.launcher2.comms.youtube.flow.YouTubeLink.Search)?.query ?: initialLink
            searchExpanded = true
            shelf = "search"
            vm.openLink(context, initialLink, music, autoplay = newRequest)
        } else if (initialLink == null) {
            vm.loadHome(context, music)
        }
    }

    var playlistTarget by remember { mutableStateOf<de.mm20.launcher2.comms.youtube.YouTubeEntry?>(null) }
    var playlistName by rememberSaveable { mutableStateOf("") }
    val entries = when {
        shelf == "search" || shelf.startsWith("online:") -> allEntries[music].orEmpty()
        shelf == "favorites" -> favorites
        else -> playlists[shelf.removePrefix("playlist:")].orEmpty()
    }
    val searching by vm.searching.collectAsStateWithLifecycle()
    val resolving by vm.resolving.collectAsStateWithLifecycle()
    val buffering by vm.buffering.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val failedSearch by vm.failedSearch.collectAsStateWithLifecycle()
    val searchError = stringResource(I18nR.string.telos_youtube_search_failed)
    val visibleMessage = message?.takeUnless {
        it == searchError && failedSearch != null && failedSearch?.matches(query, music) == false
    }
    val controller by vm.controller.collectAsStateWithLifecycle()
    val now by vm.nowPlaying.collectAsStateWithLifecycle()

    val isSearchResultsMode: Boolean = query.isNotBlank()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    BackHandler(enabled = isSearchResultsMode) {
        query = ""
        searchExpanded = false
        shelf = "search"
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    LaunchedEffect(gridState.isScrollInProgress) {
        if (gridState.isScrollInProgress) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    de.mm20.launcher2.ui.media.MediaFrame(
        stringResource(if (music) I18nR.string.telos_youtube_music_label else I18nR.string.telos_youtube_label),
        actions = {
            de.mm20.launcher2.ui.media.MediaSearchAction(searchExpanded, query.isNotBlank()) {
                searchExpanded = !searchExpanded
                if (searchExpanded) scope.launch { gridState.animateScrollToItem(0) }
            }
            val accountLoggedIn = remember(accountPanel) {
                de.mm20.launcher2.comms.youtube.YouTubeAccountManager.isValid(context)
            }
            if (!music && !de.mm20.launcher2.ui.media.LocalInMediaHub.current) {
                var pipOnLeave by remember {
                    mutableStateOf(
                        de.mm20.launcher2.comms.media.video.VideoPrefs.pipOnLeave(
                            context,
                            de.mm20.launcher2.comms.media.video.VideoPrefs.PIP_YOUTUBE,
                        )
                    )
                }
                IconButton(
                    modifier = Modifier.size(36.dp),
                    onClick = {
                        pipOnLeave = !pipOnLeave
                        de.mm20.launcher2.comms.media.video.VideoPrefs.setPipOnLeave(
                            context,
                            de.mm20.launcher2.comms.media.video.VideoPrefs.PIP_YOUTUBE,
                            pipOnLeave,
                        )
                    },
                ) {
                    Icon(
                        painterResource(BaseR.drawable.settings_24px),
                        contentDescription = stringResource(I18nR.string.au_media_pip_on_leave),
                        tint = if (pipOnLeave) TelosCyber.NeonCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            IconButton(onClick = { accountPanel = true }, modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (accountLoggedIn) TelosCyber.NeonGreen.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                width = 1.dp,
                                color = if (accountLoggedIn) TelosCyber.NeonGreen else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(BaseR.drawable.person_24px),
                            contentDescription = stringResource(I18nR.string.hc_account),
                            tint = if (accountLoggedIn) TelosCyber.NeonGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (accountLoggedIn) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TelosCyber.NeonGreen)
                        )
                    }
                }
            }
        },
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive((if (music) 360.dp else 320.dp) * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val ctrl = controller
            if (!music && now?.mediaMetadata?.extras?.getBoolean("audioOnly") == false && ctrl != null) {
                item(key = "youtube-player", span = { GridItemSpan(maxLineSpan) }) {
                    val inPip by de.mm20.launcher2.ui.media.MediaPip.inPip.collectAsStateWithLifecycle()
                    var isFullscreen by remember { mutableStateOf(false) }

                    @Composable
                    fun YouTubePlayerSurface(fullscreenMode: Boolean, onToggleFullscreen: () -> Unit, surfaceModifier: Modifier) {
                        var controlsVisible by remember { mutableStateOf(true) }
                        var isPlaying by remember { mutableStateOf(ctrl.isPlaying) }
                        var currentPositionMs by remember { mutableLongStateOf(ctrl.currentPosition.coerceAtLeast(0)) }
                        var durationMs by remember { mutableLongStateOf(ctrl.duration.coerceAtLeast(0)) }

                        LaunchedEffect(ctrl, controlsVisible) {
                            while (true) {
                                isPlaying = ctrl.isPlaying
                                if (controlsVisible || isPlaying) {
                                    currentPositionMs = ctrl.currentPosition.coerceAtLeast(0)
                                    durationMs = ctrl.duration.coerceAtLeast(0)
                                }
                                kotlinx.coroutines.delay(500)
                            }
                        }
                        LaunchedEffect(controlsVisible, isPlaying) {
                            if (controlsVisible && isPlaying) {
                                kotlinx.coroutines.delay(3_500)
                                controlsVisible = false
                            }
                        }

                        fun formatTime(ms: Long): String {
                            val totalSecs = ms / 1000
                            val h = totalSecs / 3600
                            val m = (totalSecs % 3600) / 60
                            val s = totalSecs % 60
                            return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
                        }

                        Box(surfaceModifier.background(Color.Black)) {
                            AndroidView(
                                factory = {
                                    PlayerView(it).apply {
                                        useController = false
                                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                                        setKeepContentOnPlayerReset(true)
                                        player = ctrl
                                    }
                                },
                                update = { view ->
                                    if (view.player !== ctrl) view.player = ctrl
                                    if (view.useController) view.useController = false
                                },
                                onRelease = { it.player = null },
                                modifier = Modifier.fillMaxSize(),
                            )

                            Box(Modifier.fillMaxSize().clickable { controlsVisible = !controlsVisible })

                            if (controlsVisible && !inPip) {
                                // Centered transport controls
                                Row(
                                    modifier = Modifier.align(Alignment.Center),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                ) {
                                    Surface(
                                        onClick = { ctrl.seekTo((ctrl.currentPosition - 10_000).coerceAtLeast(0)) },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.45f),
                                    ) {
                                        Icon(
                                            painterResource(de.mm20.launcher2.base.R.drawable.settings_backup_restore_24px),
                                            contentDescription = "Rewind 10s",
                                            tint = Color.White,
                                            modifier = Modifier.padding(10.dp).size(22.dp),
                                        )
                                    }
                                    Surface(
                                        onClick = { if (ctrl.isPlaying) ctrl.pause() else ctrl.play() },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.55f),
                                        border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.White.copy(alpha = 0.5f)),
                                    ) {
                                        Icon(
                                            painterResource(if (isPlaying) de.mm20.launcher2.base.R.drawable.pause_24px else de.mm20.launcher2.base.R.drawable.play_arrow_24px),
                                            contentDescription = "Play/Pause",
                                            tint = Color.White,
                                            modifier = Modifier.padding(14.dp).size(28.dp),
                                        )
                                    }
                                    Surface(
                                        onClick = { ctrl.seekTo((ctrl.currentPosition + 10_000).coerceAtMost(ctrl.duration.coerceAtLeast(0))) },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.45f),
                                    ) {
                                        Icon(
                                            painterResource(de.mm20.launcher2.base.R.drawable.settings_backup_restore_24px),
                                            contentDescription = "Forward 10s",
                                            tint = Color.White,
                                            modifier = Modifier.padding(10.dp).size(22.dp).graphicsLayer(scaleX = -1f),
                                        )
                                    }
                                }

                                // Sleek bottom scrub bar + fullscreen toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                                        .then(if (fullscreenMode) Modifier.navigationBarsPadding() else Modifier)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(text = formatTime(currentPositionMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                    Slider(
                                        value = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                        onValueChange = { fraction -> ctrl.seekTo((durationMs * fraction).toLong()) },
                                        modifier = Modifier.weight(1f),
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = de.mm20.launcher2.ui.component.TelosCyber.NeonCyan,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                        ),
                                    )
                                    Text(text = formatTime(if (durationMs > 0) durationMs else currentPositionMs), color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                                    Surface(
                                        onClick = onToggleFullscreen,
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ) {
                                        Icon(
                                            painterResource(de.mm20.launcher2.base.R.drawable.aspect_ratio_24px),
                                            contentDescription = "Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.padding(7.dp).size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isFullscreen) {
                        YouTubePlayerSurface(
                            fullscreenMode = false,
                            onToggleFullscreen = { isFullscreen = true },
                            surfaceModifier = Modifier
                                .fillMaxWidth()
                                .then(if (inPip) Modifier.fillMaxHeight() else Modifier.aspectRatio(16f / 9f))
                                .clip(RoundedCornerShape(if (inPip) 0.dp else 18.dp)),
                        )
                    } else {
                        androidx.compose.ui.window.Dialog(
                            onDismissRequest = { isFullscreen = false },
                            properties = androidx.compose.ui.window.DialogProperties(
                                usePlatformDefaultWidth = false,
                                decorFitsSystemWindows = false,
                            ),
                        ) {
                            YouTubePlayerSurface(
                                fullscreenMode = true,
                                onToggleFullscreen = { isFullscreen = false },
                                surfaceModifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            if (sessionExpired) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(I18nR.string.hf_remote_sign_in_again),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = stringResource(I18nR.string.media_native_account_help),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                )
                            }
                            TextButton(onClick = { accountPanel = true }) {
                                Text(stringResource(I18nR.string.hf_remote_sign_in), color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    de.mm20.launcher2.ui.media.MediaSearchBar(
                        query, { query = it }, stringResource(I18nR.string.telos_youtube_search),
                        expanded = searchExpanded || isSearchResultsMode,
                        onClose = {
                            query = ""
                            searchExpanded = false
                            shelf = "search"
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                        searchEnabled = !searching,
                        onSearch = {
                            if (query.isNotBlank() && !searching) {
                                shelf = "search"
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                vm.search(context, query, music)
                            }
                        },
                    )

                    // Hide home clutter when in Search Results Mode
                    if (!isSearchResultsMode) {
                        // YouTube Online Library Glass Cards
                        if (userPlaylists.isNotEmpty()) {
                            val ytMusicThumbs = remember(favorites, allEntries) {
                                (favorites.mapNotNull { it.thumbnail } + allEntries[true].orEmpty().mapNotNull { it.thumbnail })
                                    .filter { it.isNotBlank() }.distinct().take(4)
                            }
                            val ytVideoThumbs = remember(favorites, allEntries) {
                                (favorites.mapNotNull { it.thumbnail } + allEntries[false].orEmpty().mapNotNull { it.thumbnail })
                                    .filter { it.isNotBlank() }.distinct().take(4)
                            }
                            YouTubePlaylistChipsRow(
                                userPlaylists = userPlaylists,
                                selectedUrl = if (shelf.startsWith("online:")) shelf.removePrefix("online:") else null,
                                musicThumbnails = ytMusicThumbs,
                                videoThumbnails = ytVideoThumbs,
                                onSelectPlaylist = { pl ->
                                    shelf = "online:${pl.url}"
                                    vm.selectPlaylist(context, pl.url, music)
                                }
                            )
                        }

                        run {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "chip-home") {
                                    FilterChip(
                                        selected = shelf == "search" && query.isBlank(),
                                        onClick = { shelf = "search"; query = ""; vm.loadHome(context, music, refresh = true) },
                                        label = { Text(stringResource(I18nR.string.au10_music_tab_home)) },
                                        leadingIcon = { Icon(painterResource(BaseR.drawable.apps_24px), null, Modifier.size(16.dp)) },
                                    )
                                }
                                item(key = "chip-favorites") {
                                    FilterChip(
                                        selected = shelf == "favorites",
                                        onClick = { shelf = "favorites" },
                                        label = { Text(stringResource(I18nR.string.hc_favorites)) },
                                        leadingIcon = { Icon(painterResource(BaseR.drawable.star_24px), null, Modifier.size(16.dp)) },
                                    )
                                }
                                items(playlists.keys.toList(), key = { it }) { name ->
                                    InputChip(
                                        modifier = Modifier.heightIn(min = 36.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        selected = shelf == "playlist:$name",
                                        onClick = { shelf = "playlist:$name" },
                                        label = { Text(name) },
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                vm.library.delete(name)
                                                if (shelf == "playlist:$name") shelf = "search"
                                            }) {
                                                Icon(
                                                    painterResource(BaseR.drawable.close_24px),
                                                    stringResource(I18nR.string.hc_delete),
                                                    Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                            if (shelf != "search" && entries.isNotEmpty()) {
                                Button(
                                    onClick = { vm.play(context, entries.first(), music, entries); if (!music) scope.launch { gridState.animateScrollToItem(0) } },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(painterResource(BaseR.drawable.play_arrow_24px), contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(I18nR.string.hc_play))
                                }
                            }
                        }
                    }

                    if (shelf == "favorites" || shelf.startsWith("playlist:")) {
                        Text(
                            stringResource(I18nR.string.telos_youtube_library_local),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (searching || resolving || buffering || loadingAccount) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(
                            stringResource(if (resolving || buffering) I18nR.string.telos_youtube_preparing
                                else if (loadingAccount && !searching) I18nR.string.telos_youtube_tab_playlists else I18nR.string.telos_youtube_searching),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    visibleMessage?.let { error ->
                        val request = failedSearch
                        val canRetry = request != null && request.matches(query, music) &&
                            error == stringResource(I18nR.string.telos_youtube_search_failed)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(error, style = MaterialTheme.typography.bodyMedium)
                                if (canRetry && request != null) {
                                    OutlinedButton(onClick = { vm.retrySearch(context, request) }, enabled = !searching) {
                                        Text(stringResource(I18nR.string.hc_retry))
                                    }
                                }
                            }
                        }
                    }

                    val powerState by YouTubePowerPreferences.state.collectAsStateWithLifecycle()
                    LaunchedEffect(context) { YouTubePowerPreferences.load(context) }
                    if (!music) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item("hide-shorts") {
                                FilterChip(
                                    selected = powerState.hideShorts,
                                    onClick = { YouTubePowerPreferences.setHideShorts(context, !powerState.hideShorts) },
                                    label = { Text(stringResource(I18nR.string.yt_power_hide_shorts)) },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                )
                            }
                            item("audio-only") {
                                FilterChip(
                                    selected = powerState.audioOnlyMode,
                                    onClick = { YouTubePowerPreferences.setAudioOnlyMode(context, !powerState.audioOnlyMode) },
                                    label = { Text(stringResource(I18nR.string.yt_power_audio_only)) },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                )
                            }
                            item("sponsorblock") {
                                FilterChip(
                                    selected = powerState.sponsorBlock,
                                    onClick = { YouTubePowerPreferences.setSponsorBlock(context, !powerState.sponsorBlock) },
                                    label = { Text(stringResource(I18nR.string.yt_power_sponsorblock)) },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                )
                            }
                            item("clean-titles") {
                                FilterChip(
                                    selected = powerState.cleanTitles,
                                    onClick = { YouTubePowerPreferences.setCleanTitles(context, !powerState.cleanTitles) },
                                    label = { Text(stringResource(I18nR.string.yt_power_clean_titles)) },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                )
                            }
                        }
                    }

                    if (entries.isEmpty() && !searching && visibleMessage == null) {
                        Text(
                            stringResource(I18nR.string.telos_youtube_intro),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Flow-style Media Cards
            val powerStateFeed = YouTubePowerPreferences.state.value
            val filteredEntries = entries.distinctBy { it.url }
                .filter { e ->
                    music || !powerStateFeed.hideShorts || !YouTubePowerPreferences.isShortVideo(e.url, e.title, e.durationSeconds)
                }
                .map { e ->
                    if (!music && powerStateFeed.cleanTitles) e.copy(title = YouTubePowerPreferences.normalizeTitle(e.title)) else e
                }
            gridItems(filteredEntries, key = { it.url }) { entry ->
                FlowMediaCard(
                    entry = entry,
                    music = music,
                    isFavorite = favorites.any { it.url == entry.url },
                    onPlay = {
                        val playAudioOnly = music || powerStateFeed.audioOnlyMode
                        vm.play(context, entry, playAudioOnly, filteredEntries)
                        if (!playAudioOnly) scope.launch { gridState.animateScrollToItem(0) }
                    },
                    onFavorite = { vm.library.favorite(entry) },
                    onAddPlaylist = { playlistTarget = entry; playlistName = "" },
                    onRadio = { shelf = "search"; vm.artistRadio(context, entry) },
                    onMoodRadio = { mood -> shelf = "search"; vm.moodRadio(context, entry, mood) },
                    canRemoveFromPlaylist = shelf.startsWith("playlist:"),
                    onDeleteFromPlaylist = {
                        if (shelf.startsWith("playlist:")) {
                            vm.library.remove(shelf.removePrefix("playlist:"), entry)
                        }
                    }
                )
            }
        }
    }

    playlistTarget?.let { entry ->
        AlertDialog(
            containerColor = virtualAppPopup(),
            onDismissRequest = { playlistTarget = null },
            title = { TelosCyberHeading {  Text(stringResource(I18nR.string.telos_youtube_add_playlist))  } },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        playlistName,
                        { playlistName = it },
                        label = { Text(stringResource(I18nR.string.telos_youtube_playlist_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(playlists.keys.toList()) { name ->
                            TextButton(
                                onClick = {
                                    vm.library.add(name, entry)
                                    playlistTarget = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = playlistName.isNotBlank(),
                    onClick = {
                        vm.library.add(playlistName, entry)
                        playlistTarget = null
                    }
                ) {
                    Text(stringResource(I18nR.string.hc_add))
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistTarget = null }) {
                    Text(stringResource(I18nR.string.hc_cancel))
                }
            }
        )
    }

    var loginPanel by rememberSaveable { mutableStateOf(false) }

    if (loginPanel) {
        YouTubeLoginDialog(
            onDismiss = { loginPanel = false },
            onSuccess = {
                loginPanel = false
                vm.reconnect(context)
                vm.loadHome(context, music, refresh = true)
            }
        )
    }

    if (accountPanel) {
        var importUrl by remember { mutableStateOf("") }
        var importing by remember { mutableStateOf(false) }

        AlertDialog(
            containerColor = virtualAppPopup(),
            onDismissRequest = { accountPanel = false },
            title = { TelosCyberHeading {  Text(stringResource(I18nR.string.hc_account))  } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(I18nR.string.media_native_account_help), style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        enabled = !registeringLinks,
                        onClick = {
                            registeringLinks = true
                            scope.launch {
                                try {
                                    linkStatus = if (registerYouTubeLinks(context)) I18nR.string.hc_done
                                        else I18nR.string.youtube_links_registration_failed
                                } finally { registeringLinks = false }
                            }
                        }, modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(I18nR.string.youtube_register_links_shizuku)) }
                    linkStatus?.let { Text(stringResource(it)) }


                    Button(
                        onClick = { loginPanel = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(I18nR.string.hf_remote_sign_in))
                    }

                    if (browserUnavailable) {
                        Text(stringResource(I18nR.string.telos_youtube_browser_unavailable), color = MaterialTheme.colorScheme.error)
                    }
                    listOf(false, true).forEach { browserMusic ->
                        OutlinedButton(
                            onClick = {
                                browserUnavailable = !YouTubeBrowserAccount.open(context, browserMusic)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(if (browserMusic) I18nR.string.telos_youtube_browser_music else I18nR.string.telos_youtube_browser_video))
                        }
                    }

                    TextButton(onClick = {
                        val cookies = android.webkit.CookieManager.getInstance()
                        listOf("https://youtube.com", "https://www.youtube.com", "https://music.youtube.com").forEach { origin ->
                            cookies.getCookie(origin).orEmpty().split(';').map { it.substringBefore('=').trim() }.filter { it.isNotBlank() }.forEach { name ->
                                cookies.setCookie(origin, "$name=; Max-Age=0; Path=/; Secure")
                                cookies.setCookie(origin, "$name=; Max-Age=0; Path=/; Secure; Domain=.youtube.com")
                            }
                        }
                        scope.launch {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                de.mm20.launcher2.comms.youtube.YouTubeAccountManager.clear(context.applicationContext)
                                cookies.flush()
                            }
                            vm.userPlaylists.value = emptyList()
                            vm.selectedPlaylistTracks.value = null
                            vm.sessionExpired.value = false
                            vm.results.value = emptyMap()
                            vm.loadHome(context, music, refresh = true)
                        }
                    }) { Text(stringResource(I18nR.string.hc_sign_out)) }
                    HorizontalDivider()
                    Text("${stringResource(I18nR.string.action_import)} · ${stringResource(I18nR.string.telos_youtube_tab_playlists)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = importUrl,
                        onValueChange = { importUrl = it },
                        label = { Text(stringResource(I18nR.string.dl_detail_url)) },
                        placeholder = { Text("https://www.youtube.com/playlist?list=...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = importUrl.contains("list=") && !importing,
                        onClick = {
                            importing = true
                            vm.importPlaylistUrl(importUrl) { ok ->
                                importing = false
                                if (ok) {
                                    android.widget.Toast.makeText(context, context.getString(I18nR.string.hc_done), android.widget.Toast.LENGTH_SHORT).show()
                                    accountPanel = false
                                } else {
                                    android.widget.Toast.makeText(context, context.getString(I18nR.string.hc_failed_try_again), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (importing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(stringResource(I18nR.string.action_import))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { accountPanel = false }) {
                    Text(stringResource(I18nR.string.telos_youtube_browser_close))
                }
            }
        )
    }
}

@Composable
internal fun FlowMediaCard(
    entry: de.mm20.launcher2.comms.youtube.YouTubeEntry,
    music: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onAddPlaylist: () -> Unit,
    onRadio: () -> Unit,
    onMoodRadio: (String) -> Unit,
    onDeleteFromPlaylist: () -> Unit,
    canRemoveFromPlaylist: Boolean = true,
) {
    var menuOpen by remember(entry.url) { mutableStateOf(false) }

    val formattedThumbnail = remember(entry.thumbnail) {
        val thumb = entry.thumbnail.orEmpty()
        when {
            thumb.startsWith("//") -> "https:$thumb"
            thumb.startsWith("http://") || thumb.startsWith("https://") -> thumb
            thumb.length > 5 -> "https://i.ytimg.com/vi/$thumb/hqdefault.jpg"
            else -> "https://www.gstatic.com/youtube/media/ytm/images/pico_liked_music.png"
        }
    }

    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(if (music) 12.dp else 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            if (!music) {
                AsyncImage(model = formattedThumbnail, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)))
            }
            Row(Modifier.fillMaxWidth().padding(if (music) 10.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (music) AsyncImage(model = formattedThumbnail, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1f).padding(horizontal = if (music) 12.dp else 0.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(entry.artist, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        painterResource(BaseR.drawable.more_vert_24px),
                        contentDescription = stringResource(I18nR.string.au10_music_more)
                    )
                }
                TelosDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (isFavorite) I18nR.string.hf_files_remove_favorite else I18nR.string.hc_add_to_favorites)) },
                        onClick = { onFavorite(); menuOpen = false }
                    )
                    if (music) {
                        DropdownMenuItem(
                            text = { Text(stringResource(I18nR.string.telos_youtube_add_playlist)) },
                            onClick = { onAddPlaylist(); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(I18nR.string.telos_youtube_artist_radio)) },
                            onClick = { onRadio(); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Chill Mood Radio") },
                            onClick = { onMoodRadio("Chill"); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Workout Mood Radio") },
                            onClick = { onMoodRadio("Workout"); menuOpen = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Party Mood Radio") },
                            onClick = { onMoodRadio("Party"); menuOpen = false }
                        )
                    }
                    if (canRemoveFromPlaylist) DropdownMenuItem(
                        text = { Text(stringResource(I18nR.string.hc_delete)) },
                        onClick = { onDeleteFromPlaylist(); menuOpen = false }
                    )
                }
            }
        }
    }
    }
}

@Composable
fun YouTubePlaylistChipsRow(
    userPlaylists: List<YouTubePlaylistSummary>,
    selectedUrl: String?,
    onSelectPlaylist: (YouTubePlaylistSummary) -> Unit,
    modifier: Modifier = Modifier,
    musicThumbnails: List<String> = emptyList(),
    videoThumbnails: List<String> = emptyList(),
) {
    if (userPlaylists.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(I18nR.string.telos_youtube_tab_playlists), style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
            items(userPlaylists, key = { it.id }) { pl ->
                val isSelected = selectedUrl == pl.url
                val title = when (pl.id) {
                    "LM", "LL" -> stringResource(I18nR.string.hc_favorites)
                    else -> pl.title
                }
                val subtitle = when (pl.id) {
                    "LM" -> stringResource(I18nR.string.telos_youtube_music_label)
                    "LL" -> stringResource(I18nR.string.telos_youtube_label)
                    else -> pl.subtitle
                }
                val formattedPlThumb = remember(pl.thumbnail, pl.id) {
                    val thumb = pl.thumbnail.orEmpty()
                    when {
                        thumb.startsWith("//") -> "https:$thumb"
                        thumb.startsWith("http://") || thumb.startsWith("https://") -> thumb
                        else -> null
                    }
                }
                val fallbackCollage = when (pl.id) {
                    "LM" -> musicThumbnails
                    "LL" -> videoThumbnails
                    else -> emptyList()
                }
                Surface(
                    onClick = { onSelectPlaylist(pl) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = androidx.compose.foundation.BorderStroke(
                        if (isSelected) 2.dp else 1.2.dp,
                        if (isSelected) TelosCyber.NeonCyan else TelosCyber.NeonGreen.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.width(125.dp).semantics { selected = isSelected }
                ) {
                    Column(Modifier.padding(6.dp)) {
                        Box(
                            Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                formattedPlThumb != null -> {
                                    AsyncImage(formattedPlThumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                fallbackCollage.size >= 4 -> {
                                    Column(Modifier.fillMaxSize()) {
                                        Row(Modifier.weight(1f).fillMaxWidth()) {
                                            AsyncImage(fallbackCollage[0], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                            AsyncImage(fallbackCollage[1], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                        }
                                        Row(Modifier.weight(1f).fillMaxWidth()) {
                                            AsyncImage(fallbackCollage[2], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                            AsyncImage(fallbackCollage[3], null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                        }
                                    }
                                }
                                fallbackCollage.isNotEmpty() -> {
                                    AsyncImage(fallbackCollage.first(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                                else -> {
                                    Icon(
                                        painterResource(if (pl.id == "LL") BaseR.drawable.video_library_24px else BaseR.drawable.music_note_24px),
                                        null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }
                        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun YouTubeMiniPlayer(vm: YouTubeViewModel, music: Boolean, onOpen: (Boolean) -> Unit) {
    val now by vm.nowPlaying.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val controller by vm.controller.collectAsStateWithLifecycle()
    val savedMusic by vm.library.lastMusic.collectAsStateWithLifecycle()
    val savedVideo by vm.library.lastVideo.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    if (showPlayer) YouTubeMusicPlayerSheet(vm) { showPlayer = false }
    val matches = now != null && (now?.mediaMetadata?.extras?.getBoolean("audioOnly") == true) == music
    val saved = if (music) savedMusic else savedVideo
    val item = if (matches) now!! else saved?.let {
        androidx.media3.common.MediaItem.Builder().setMediaId(it.url).setMediaMetadata(
            androidx.media3.common.MediaMetadata.Builder().setTitle(it.title).setArtist(it.artist)
                .setArtworkUri(it.thumbnail?.let(android.net.Uri::parse)).setExtras(android.os.Bundle().apply { putBoolean("audioOnly", music) }).build()).build()
    } ?: return

    Surface(
        onClick = { if (matches && music) showPlayer = true else onOpen(item.mediaMetadata.extras?.getBoolean("audioOnly") == true) },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, TelosCyber.NeonGreen),
        tonalElevation = 2.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = item.mediaMetadata.artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    item.mediaMetadata.title?.toString().orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    item.mediaMetadata.artist?.toString().orEmpty(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (matches) {
                var repeatMode by remember(controller, matches) { mutableIntStateOf(controller?.repeatMode ?: androidx.media3.common.Player.REPEAT_MODE_OFF) }
                IconButton(
                    onClick = {
                        val next = when (repeatMode) {
                            androidx.media3.common.Player.REPEAT_MODE_OFF -> androidx.media3.common.Player.REPEAT_MODE_ALL
                            androidx.media3.common.Player.REPEAT_MODE_ALL -> androidx.media3.common.Player.REPEAT_MODE_ONE
                            else -> androidx.media3.common.Player.REPEAT_MODE_OFF
                        }
                        repeatMode = next
                        controller?.repeatMode = next
                    }
                ) {
                    Icon(
                        painterResource(if (repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) BaseR.drawable.repeat_one_24px else BaseR.drawable.repeat_24px),
                        contentDescription = "Repeat",
                        tint = if (repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF) TelosCyber.NeonGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(onClick = { if (matches) vm.toggle() else saved?.let { vm.play(context, it, music) } }) {
                Icon(
                    painterResource(if (playing && matches) BaseR.drawable.pause_24px else BaseR.drawable.play_arrow_24px),
                    stringResource(if (playing && matches) I18nR.string.au_music_pause else I18nR.string.hc_play)
                )
            }
            if (matches) {
                IconButton(onClick = vm::stop) {
                    Icon(painterResource(BaseR.drawable.close_24px), stringResource(I18nR.string.hc_stop))
                }
            }
        }
    }
}
