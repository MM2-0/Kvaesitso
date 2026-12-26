package de.mm20.launcher2.ui.media.hub
import de.mm20.launcher2.ui.component.LocalVirtualTabBackDispatcher
import de.mm20.launcher2.ui.component.rememberVirtualTabHistory
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.NavigationRailItemDefaults
import de.mm20.launcher2.ui.component.virtualAppPopup
import de.mm20.launcher2.i18n.R as I18nR
import de.mm20.launcher2.base.R as BaseR

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import de.mm20.launcher2.preferences.ui.PerformanceSettings
import de.mm20.launcher2.ui.media.music.rememberArtworkTint
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import de.mm20.launcher2.ui.component.frostedGlass
import de.mm20.launcher2.ui.component.AdaptiveNavigationBar
import de.mm20.launcher2.ui.component.AdaptiveNavigationItem
import de.mm20.launcher2.ui.component.TelosCyber
import de.mm20.launcher2.ui.component.telosTechSurface
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.preferences.comms.CommsSettings
import de.mm20.launcher2.preferences.ui.UiSettings
import de.mm20.launcher2.ui.theme.transparency.transparency
import de.mm20.launcher2.ui.comms.RadioViewModel
import de.mm20.launcher2.ui.comms.radio.RadioDashboardScreen
import de.mm20.launcher2.ui.locals.LocalBackStack
import de.mm20.launcher2.ui.media.LocalInMediaHub
import de.mm20.launcher2.ui.media.music.MusicScreen
import de.mm20.launcher2.ui.media.music.MusicViewModel
import de.mm20.launcher2.ui.media.tv.TvScreen
import de.mm20.launcher2.ui.media.tv.TvViewModel
import de.mm20.launcher2.ui.media.video.VideoScreen
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

/** Telos Media. [space] is music, radio, tv or video; empty = the space that was open last. */
@Serializable
data class MediaHubRoute(
    val space: String = "",
    val link: String? = null,
    val requestId: Long = 0L,
    val stremioDetailType: String? = null,
    val stremioDetailId: String? = null,
) : NavKey

internal enum class MediaSpace(
    val id: String,
    val appKey: String,
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
) {
    Music("music", "telos_music_app://music", BaseR.drawable.headphones_24px, I18nR.string.au9_mediahub_space_music),
    Radio("radio", "telos_radio_app://radio", BaseR.drawable.ic_glyph_radio, I18nR.string.au9_mediahub_space_radio),
    Video("video", "telos_video_app://video", BaseR.drawable.video_library_24px, I18nR.string.au9_mediahub_space_video),
    Tv("tv", "telos_tv_app://tv", BaseR.drawable.ic_glyph_tv, I18nR.string.au12_tvui_space_tv),
    YouTube("youtube", "telos_youtube_app://youtube", BaseR.drawable.ic_glyph_youtube, I18nR.string.telos_youtube_label),
    YouTubeMusic("youtube_music", "telos_youtube_music_app://youtube_music", BaseR.drawable.ic_glyph_youtube_music, I18nR.string.telos_youtube_music_label),
    Stremio("stremio", "telos_stremio_app://stremio", BaseR.drawable.ic_glyph_stremio, I18nR.string.au22_stremio_label),
}

internal val MediaSpace.group: String get() = when (this) {
    MediaSpace.Music, MediaSpace.YouTubeMusic, MediaSpace.Radio -> "listen"
    MediaSpace.Video, MediaSpace.YouTube, MediaSpace.Stremio, MediaSpace.Tv -> "watch"
}
internal val MediaSpace.groupLabel: Int get() = when (group) {
    "listen" -> I18nR.string.telos_media_listen
    "watch" -> I18nR.string.telos_media_watch
    else -> I18nR.string.telos_media_live
}

internal val MediaSpace.accentColor: Color get() = when (this) {
    MediaSpace.Music -> TelosCyber.NeonCyan
    MediaSpace.Radio -> TelosCyber.NeonGreen
    MediaSpace.YouTubeMusic -> Color(0xFFFF1744)
    MediaSpace.Video -> TelosCyber.NeonMagenta
    MediaSpace.Tv -> TelosCyber.NeonOrange
    MediaSpace.YouTube -> Color(0xFFFF0000)
    MediaSpace.Stremio -> Color(0xFFD500F9)
}

/**
 * The unified media library. A single source toolbar hosts each screen's contextual actions;
 * source selection and ordering live in its menu, leaving the viewport for media.
 * Only the open source is composed, while view models and saveable navigation state survive switches.
 */
@Composable
fun MediaHubScreen(
    initialSpace: String = "",
    initialLink: String? = null,
    linkRequestId: Long = 0L,
    stremioDetailType: String? = null,
    stremioDetailId: String? = null,
) {
    val context = LocalContext.current
    val settings: CommsSettings = koinInject()
    val backStack = LocalBackStack.current

    // All four spaces are always offered: Telos Media is one app, and hiding the older Music or Radio entries
    // in the Store only removes their icons (they are hidden by default), never the space itself
    // order: the user's (long press and drag in the pill), spaces missing from it keep the default order
    val orderFlow = remember(settings) { settings.mediaHubOrder }
    val savedOrder by orderFlow.collectAsState(emptyList())
    val available: List<MediaSpace> = remember(savedOrder) {
        val byId = MediaSpace.entries.associateBy { it.id }
        val chosen = savedOrder.mapNotNull { byId[it] }.distinct()
        val rest = MediaSpace.entries.filter { it !in chosen }
        buildList<MediaSpace> {
            addAll(chosen)
            addAll(rest)
        }
    }

    val tabDispatcher = LocalVirtualTabBackDispatcher.current
    var space by rememberSaveable { mutableStateOf(initialSpace) }
    val tabHistory = rememberVirtualTabHistory(space) { space = it }
    // Deep links / search must apply a new space even when rememberSaveable already has a prior value.
    LaunchedEffect(initialSpace) {
        if (initialSpace.isNotBlank() && MediaSpace.entries.any { it.id == initialSpace }) {
            if (space != initialSpace) space = initialSpace
            return@LaunchedEffect
        }
        if (MediaSpace.entries.none { it.id == space }) {
            val saved = settings.mediaHubSpace.first()
            space = MediaSpace.entries.firstOrNull { it.id == saved }?.id ?: MediaSpace.Music.id
        }
    }
    val current = available.firstOrNull { it.id == space }
        ?: if (MediaSpace.entries.none { it.id == space }) null else available.getOrNull(0)
    LaunchedEffect(current) { current?.let { settings.setMediaHubSpace(it.id) } }

    var listenSelection by rememberSaveable { mutableStateOf(MediaSpace.Music.id) }
    var watchSelection by rememberSaveable { mutableStateOf(MediaSpace.Video.id) }
    LaunchedEffect(current) { current?.let {
        if (it.group == "listen") listenSelection = it.id else watchSelection = it.id
    } }
    val groupSelections = remember(listenSelection, watchSelection) {
        mapOf("listen" to (MediaSpace.entries.firstOrNull { it.id == listenSelection } ?: MediaSpace.Music),
            "watch" to (MediaSpace.entries.firstOrNull { it.id == watchSelection } ?: MediaSpace.Video))
    }
    val groupSpaces = available.distinctBy { it.group }.map { groupSelections[it.group] ?: it }
    val railSpaces = remember(available) {
        available.filter { it.group == "listen" } + available.filter { it.group == "watch" }
    }
    val youtubeVm: de.mm20.launcher2.ui.media.youtube.YouTubeViewModel = viewModel()
    val musicVm: MusicViewModel = viewModel()
    val radioVm: RadioViewModel = viewModel()
    val tvVm: TvViewModel = viewModel()
    // the mini player follows the players also while their space is not open; pre-fetch feeds quietly in background
    LaunchedEffect(Unit) {
        runCatching { musicVm.connect(context) }
        runCatching { radioVm.initialize(context) }
        val youtubeNotice = de.mm20.launcher2.ui.media.youtube.YouTubeNoticePreferences(context)
        if (youtubeNotice.seen(true)) runCatching { youtubeVm.loadHome(context, music = true, refresh = false) }
        if (youtubeNotice.seen(false)) runCatching { youtubeVm.loadHome(context, music = false, refresh = false) }
    }

    var showCrossSearch by rememberSaveable { mutableStateOf(false) }
    var libraryRequest by rememberSaveable { mutableLongStateOf(0L) }
    var libraryTarget by rememberSaveable { mutableStateOf("") }
    fun libraryRequestFor(source: MediaSpace): Long = if (libraryTarget == source.id) libraryRequest else 0L
    var pendingPreview by remember { mutableStateOf<de.mm20.launcher2.comms.stremio.MetaPreview?>(null) }
    var pendingContinue by remember { mutableStateOf<de.mm20.launcher2.comms.stremio.WatchProgress?>(null) }
    var openMusicPlayer by remember { mutableStateOf(false) }
    var musicNowPlayingOpen by remember { mutableStateOf(false) }
    if (showCrossSearch) {
        MediaCrossSearch(
            musicVm = musicVm,
            youtubeVm = youtubeVm,
            radioVm = radioVm,
            tvVm = tvVm,
            onClose = { showCrossSearch = false },
            onSelectSpace = { tabHistory.select(it.id) },
            onOpenStremio = { preview ->
                pendingPreview = preview
                tabHistory.select(MediaSpace.Stremio.id)
            },
        )
    }
    val stateHolder = rememberSaveableStateHolder()
    val performanceSettings: PerformanceSettings = koinInject()
    // the getter builds a new flow on every call: remember it, or the collection restarts on each recomposition
    val reduceFlow = remember(performanceSettings) { performanceSettings.reduceAnimations }
    val reduceAnimations by reduceFlow.collectAsState(false)

    val musicNow by musicVm.nowPlaying.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme
    val artTint by rememberArtworkTint(musicNow?.artUri?.toString(), scheme.primary, reduceAnimations)
    val accentTarget = when (current) {
        MediaSpace.Music -> artTint
        MediaSpace.Radio -> scheme.tertiary
        MediaSpace.Tv -> scheme.secondary
        else -> scheme.primary
    }
    val accent by animateColorAsState(
        accentTarget,
        animationSpec = if (reduceAnimations) snap() else tween(500),
        label = "mediaHubAccent",
    )
    val uiSettings: UiSettings = koinInject()
    val blurRadius by uiSettings.drawerBackgroundBlur.collectAsState(32)
    val t = MaterialTheme.transparency
    val hazeState = de.mm20.launcher2.ui.component.rememberVirtualAppBlur()
    var userShowBar by rememberSaveable { mutableStateOf(true) }

    Surface(
        color = Color.Transparent,
        contentColor = scheme.onSurface,
        modifier = Modifier.fillMaxSize(),
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = LocalDensity.current.fontScale
        val wide = useMediaRail(maxWidth.value, maxHeight.value, scale)
        val compactSources = !wide && useCompactMediaSources(maxWidth.value, scale)
        val compactAudio = compactSources && current?.group == "listen"
        Row(Modifier.fillMaxSize()) {
        if (wide && current != null) HubNavigationRail(
            current, railSpaces,
            onSearch = { showCrossSearch = true },
            onLibrary = { libraryTarget = current.id; libraryRequest++ },
        ) { dest ->
            tabHistory.select(dest.id)
        }
        Column(
            Modifier
                .weight(1f).fillMaxHeight()
                .then(if (wide) Modifier.navigationBarsPadding() else Modifier)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = 0.10f * t.surface),
                            Color.Transparent,
                        )
                    )
                )
                .statusBarsPadding()
        ) {
            Box(Modifier.weight(1f).fillMaxWidth().pointerInput(wide, compactAudio) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var moved = false
                    var multiplePointers = false
                    var pressed = true
                    while (pressed) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        multiplePointers = multiplePointers || event.changes.any { it.id != down.id && it.pressed }
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                        pressed = change.pressed
                        if (!wide && !compactAudio && !moved && !multiplePointers && !pressed &&
                            change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                        ) userShowBar = false
                    }
                }
            }) {
                AnimatedContent(
                    targetState = current,
                    transitionSpec = {
                        val t = if (reduceAnimations) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val dir = if ((targetState?.ordinal ?: 0) >= (initialState?.ordinal ?: 0)) 1 else -1
                            (fadeIn(tween(220)) + slideInHorizontally(spring(0.8f, 400f)) { dir * it / 12 }) togetherWith
                                (fadeOut(tween(120)) + slideOutHorizontally(spring(0.8f, 400f)) { -dir * it / 12 })
                        }
                        t.using(SizeTransform(clip = false))
                    },
                    label = "mediaHubSpace",
                    modifier = Modifier.fillMaxSize(),
                ) { target ->
                    if (target != null) {
                        stateHolder.SaveableStateProvider(target.id) {
                            CompositionLocalProvider(
                                LocalInMediaHub provides true,
                                de.mm20.launcher2.ui.media.LocalMediaHubToolbar provides { actions ->
                                    HubToolbar(
                                        current = target,
                                        available = available,
                                        onSelect = { tabHistory.select(it.id) },
                                        onSearchAll = { showCrossSearch = true },
                                        onBack = { if (tabDispatcher?.back(backStack.lastOrNull()) != true) backStack.removeLastOrNull() },
                                        actions = actions,
                                        compactSources = compactSources,
                                    )
                                },
                            ) {
                                when (target) {
                                    MediaSpace.Music -> TelosMediaErrorBoundary("Music") {
                                        MusicScreen(
                                            openNowPlaying = openMusicPlayer,
                                            onOpenNowPlayingConsumed = { openMusicPlayer = false },
                                            onNowPlayingOpenChange = { musicNowPlayingOpen = it },
                                            openLibraryRequest = libraryRequestFor(MediaSpace.Music),
                                        )
                                    }
                                    MediaSpace.Radio -> TelosMediaErrorBoundary("Radio") {
                                        RadioDashboardScreen(openLibraryRequest = libraryRequestFor(MediaSpace.Radio))
                                    }
                                    MediaSpace.Tv -> TelosMediaErrorBoundary("TV") { TvScreen() }
                                    MediaSpace.Video -> TelosMediaErrorBoundary("Video") {
                                        VideoScreen(onContinueStremio = { progress ->
                                            pendingContinue = progress
                                            tabHistory.select(MediaSpace.Stremio.id)
                                        })
                                    }
                                    MediaSpace.YouTube -> TelosMediaErrorBoundary("YouTube") { de.mm20.launcher2.ui.media.youtube.YouTubeScreen(false, youtubeVm, initialLink.takeIf { initialSpace == "youtube" }, linkRequestId) }
                                    MediaSpace.YouTubeMusic -> TelosMediaErrorBoundary("YouTube Music") {
                                        de.mm20.launcher2.ui.media.youtube.YouTubeScreen(true, youtubeVm,
                                            initialLink.takeIf { initialSpace == "youtube_music" }, linkRequestId,
                                            openLibraryRequest = libraryRequestFor(MediaSpace.YouTubeMusic))
                                    }
                                    MediaSpace.Stremio -> TelosMediaErrorBoundary("Stremio") {
                                        de.mm20.launcher2.ui.media.stremio.StremioScreen(
                                            initialAddon = initialLink.takeIf { initialSpace == "stremio" },
                                            addonRequestId = linkRequestId,
                                            initialDetailType = stremioDetailType.takeIf { initialSpace == "stremio" },
                                            initialDetailId = stremioDetailId.takeIf { initialSpace == "stremio" },
                                            initialProgress = pendingContinue,
                                            onProgressConsumed = { pendingContinue = null },
                                            initialPreview = pendingPreview,
                                            onPreviewConsumed = { pendingPreview = null },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (current == MediaSpace.YouTubeMusic) de.mm20.launcher2.ui.media.youtube.YouTubeMiniPlayer(youtubeVm, true) { music ->
                tabHistory.select(if (music) MediaSpace.YouTubeMusic.id else MediaSpace.YouTube.id)
            }
            val isAudioTab = current == MediaSpace.Music || current == MediaSpace.Radio
            if (isAudioTab && !(current == MediaSpace.Music && musicNowPlayingOpen)) {
                HubMiniPlayer(
                    space = current,
                    musicVm = musicVm,
                    radioVm = radioVm,
                    tvVm = tvVm,
                    reduceAnimations = reduceAnimations,
                    haze = hazeState,
                    blurRadius = blurRadius,
                    onOpen = { target ->
                        if (target == MediaSpace.Music) openMusicPlayer = true
                        if (target == MediaSpace.Tv) tvVm.openPlayer()
                        tabHistory.select(target.id)
                    },
                )
                if (!wide && compactAudio) {
                    val isImeVisible = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp
                    if (!isImeVisible) HubCompactBottomBar(
                        haze = hazeState,
                        blurRadius = blurRadius,
                        onLibrary = { libraryTarget = current.id; libraryRequest++ },
                        onSearch = { showCrossSearch = true },
                    )
                }
            }
        }
    }
        }
        }
}

/** Back, compact source picker, then the open screen's actions. */
@Composable
private fun HubToolbar(
    current: MediaSpace,
    available: List<MediaSpace>,
    onSelect: (MediaSpace) -> Unit,
    onSearchAll: () -> Unit,
    onBack: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
    compactSources: Boolean,
) {
    var menu by remember { mutableStateOf(false) }
    MediaToolbarHeader(
        title = stringResource(current.label),
        status = stringResource(current.groupLabel),
        sourceIcon = current.icon,
        onBack = onBack,
        onOpenSources = { menu = true },
        actions = actions,
        compactSources = compactSources,
        sourceHasMenu = when (current) {
            MediaSpace.Radio, MediaSpace.Tv, MediaSpace.Video, MediaSpace.Stremio -> true
            else -> false
        },
        extraSettings = { close ->
            if (current == MediaSpace.Music) {
                val backStack = LocalBackStack.current
                val settings: CommsSettings = koinInject()
                val spectrumFlow = remember(settings) { settings.mediaMusicSpectrum }
                val spectrumOn by spectrumFlow.collectAsStateWithLifecycle(initialValue = true)
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(I18nR.string.hc_scrobbling)) },
                    onClick = { close(); backStack.add(de.mm20.launcher2.ui.settings.comms.ScrobbleSettingsRoute) },
                )
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(if (spectrumOn) I18nR.string.telos_music_spectrum_on else I18nR.string.telos_music_spectrum_off)) },
                    trailingIcon = { androidx.compose.material3.Checkbox(checked = spectrumOn, onCheckedChange = null) },
                    onClick = {
                        settings.setMediaMusicSpectrum(!spectrumOn)
                        de.mm20.launcher2.comms.media.PlaybackSpectrum.setCaptureEnabled(!spectrumOn)
                        close()
                    },
                )
            }
            if (current == MediaSpace.YouTube) {
                val context = LocalContext.current
                var pip by remember(context) { mutableStateOf(de.mm20.launcher2.comms.media.video.VideoPrefs.pipOnLeave(
                    context, de.mm20.launcher2.comms.media.video.VideoPrefs.PIP_YOUTUBE,
                )) }
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(I18nR.string.au_media_pip_on_leave)) },
                    trailingIcon = { androidx.compose.material3.Checkbox(checked = pip, onCheckedChange = null) },
                    onClick = {
                        pip = !pip
                        de.mm20.launcher2.comms.media.video.VideoPrefs.setPipOnLeave(
                            context, de.mm20.launcher2.comms.media.video.VideoPrefs.PIP_YOUTUBE, pip,
                        )
                        close()
                    },
                )
            }
        },
        sourceMenu = {
            androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (!compactSources || current.group != "listen") androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(I18nR.string.hc_search) + " · " + stringResource(I18nR.string.fit_sources_tab)) },
                    leadingIcon = { Icon(painterResource(BaseR.drawable.search_24px), null) },
                    onClick = { menu = false; onSearchAll() },
                )
                available.forEach { source ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(stringResource(source.label)) },
                        leadingIcon = { Icon(painterResource(source.icon), null) },
                        onClick = { onSelect(source); menu = false }
                    )
                }
            }
        },
    )
}

@Composable
private fun HubCompactBottomBar(
    haze: de.mm20.launcher2.ui.component.VirtualAppBlur,
    blurRadius: Int,
    onLibrary: () -> Unit,
    onSearch: () -> Unit,
) {
    val glass = MaterialTheme.colorScheme.surface.copy(alpha = MaterialTheme.transparency.elevatedSurface)
    CompactMediaNavigation(onLibrary, onSearch, Modifier.hubGlass(haze, blurRadius, glass))
}

@Composable
internal fun CompactMediaNavigation(onLibrary: () -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    AdaptiveNavigationBar(modifier = modifier, containerColor = Color.Transparent) {
        AdaptiveNavigationItem(
            selected = true,
            onClick = onLibrary,
            icon = { Icon(painterResource(BaseR.drawable.music_note_24px), null) },
            label = { Text(stringResource(I18nR.string.au_video_tab_library)) },
        )
        AdaptiveNavigationItem(
            selected = false,
            onClick = onSearch,
            icon = { Icon(painterResource(BaseR.drawable.search_24px), null) },
            label = { Text(stringResource(I18nR.string.hc_search)) },
        )
    }
}

@Composable
private fun HubNavigationRail(
    current: MediaSpace,
    spaces: List<MediaSpace>,
    onSearch: () -> Unit,
    onLibrary: () -> Unit,
    onSelect: (MediaSpace) -> Unit,
) {
    androidx.compose.material3.NavigationRail(
        modifier = Modifier.statusBarsPadding().navigationBarsPadding().width(100.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            androidx.compose.material3.NavigationRailItem(
                selected = false,
                onClick = onSearch,
                icon = { Icon(painterResource(BaseR.drawable.search_24px), null) },
                label = { Text(stringResource(I18nR.string.hc_search)) },
            )
            if (current.group == "listen") {
                androidx.compose.material3.NavigationRailItem(
                    selected = false,
                    onClick = onLibrary,
                    icon = { Icon(painterResource(BaseR.drawable.music_note_24px), null) },
                    label = { Text(stringResource(I18nR.string.au_video_tab_library)) },
                )
            }
            spaces.forEach { source ->
                val isSelected = current == source
                androidx.compose.material3.NavigationRailItem(
                    selected = isSelected,
                    onClick = { onSelect(source) },
                    icon = {
                        de.mm20.launcher2.ui.component.TelosCyberIcon(
                            painter = painterResource(source.icon),
                            contentDescription = stringResource(source.label),
                            isSelected = isSelected,
                            accentColor = source.accentColor,
                            iconSize = 24.dp,
                            showIndicator = false,
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(source.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                        selectedIconColor = source.accentColor,
                        selectedTextColor = source.accentColor,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                )
            }
        }
    }
}

@Composable
private fun HubBottomBar(
    current: MediaSpace,
    groupSpaces: List<MediaSpace>,
    haze: de.mm20.launcher2.ui.component.VirtualAppBlur,
    blurRadius: Int,
    onSelect: (MediaSpace) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAudioMode = current.group == "listen"
    val t = MaterialTheme.transparency
    val glass = MaterialTheme.colorScheme.surface.copy(alpha = t.elevatedSurface)
    val haptic = LocalHapticFeedback.current

    AdaptiveNavigationBar(
        modifier = modifier.hubGlass(haze, blurRadius, glass),
        containerColor = Color.Transparent,
    ) {
        if (isAudioMode) {
            AdaptiveNavigationItem(
                selected = current == MediaSpace.Music,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.Music)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.headphones_24px),
                        contentDescription = null,
                        isSelected = current == MediaSpace.Music,
                        accentColor = de.mm20.launcher2.ui.component.TelosCyber.NeonCyan,
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text(stringResource(I18nR.string.au9_mediahub_space_music))
                },
            )
            AdaptiveNavigationItem(
                selected = current == MediaSpace.Radio,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.Radio)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.ic_glyph_radio),
                        contentDescription = null,
                        isSelected = current == MediaSpace.Radio,
                        accentColor = de.mm20.launcher2.ui.component.TelosCyber.NeonGreen,
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text(stringResource(I18nR.string.au9_mediahub_space_radio))
                },
            )
            AdaptiveNavigationItem(
                selected = current == MediaSpace.YouTubeMusic,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.YouTubeMusic)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.ic_glyph_youtube_music),
                        contentDescription = null,
                        isSelected = current == MediaSpace.YouTubeMusic,
                        accentColor = Color(0xFFFF1744),
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text("YT Music")
                },
            )
            AdaptiveNavigationItem(
                selected = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.Video)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.video_library_24px),
                        contentDescription = null,
                        isSelected = false,
                        accentColor = de.mm20.launcher2.ui.component.TelosCyber.NeonMagenta,
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text(stringResource(I18nR.string.telos_media_watch))
                },
            )
        } else {
            AdaptiveNavigationItem(
                selected = false,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.Music)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.headphones_24px),
                        contentDescription = null,
                        isSelected = false,
                        accentColor = de.mm20.launcher2.ui.component.TelosCyber.NeonCyan,
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text(stringResource(I18nR.string.telos_media_listen))
                },
            )
            AdaptiveNavigationItem(
                selected = current == MediaSpace.Video,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.Video)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.video_library_24px),
                        contentDescription = null,
                        isSelected = current == MediaSpace.Video,
                        accentColor = de.mm20.launcher2.ui.component.TelosCyber.NeonMagenta,
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text(stringResource(I18nR.string.au9_mediahub_space_video))
                },
            )
            AdaptiveNavigationItem(
                selected = current == MediaSpace.YouTube,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.YouTube)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.ic_glyph_youtube),
                        contentDescription = null,
                        isSelected = current == MediaSpace.YouTube,
                        accentColor = Color(0xFFFF1744),
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text("YouTube")
                },
            )
            AdaptiveNavigationItem(
                selected = current == MediaSpace.Tv,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.Tv)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.tv_24px),
                        contentDescription = null,
                        isSelected = current == MediaSpace.Tv,
                        accentColor = de.mm20.launcher2.ui.component.TelosCyber.NeonOrange,
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text(stringResource(I18nR.string.au12_tvui_space_tv))
                },
            )
            AdaptiveNavigationItem(
                selected = current == MediaSpace.Stremio,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(MediaSpace.Stremio)
                },
                icon = {
                    de.mm20.launcher2.ui.component.TelosCyberIcon(
                        painter = painterResource(BaseR.drawable.theaters_24px),
                        contentDescription = null,
                        isSelected = current == MediaSpace.Stremio,
                        accentColor = Color(0xFFD500F9),
                        iconSize = 22.dp,
                        showIndicator = false,
                    )
                },
                label = {
                    Text("Stremio")
                },
            )
        }
    }
}
