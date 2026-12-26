package de.mm20.launcher2.ui.media.akou

import de.mm20.launcher2.ui.component.dialogs.TelosDropdownMenu
import de.mm20.launcher2.ui.component.dialogs.TelosBottomSheet
import de.mm20.launcher2.ui.component.TelosCyberHeading

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import de.mm20.launcher2.base.R as BaseR
import de.mm20.launcher2.comms.akou.AkouHistory
import de.mm20.launcher2.comms.akou.AkouRecognition
import de.mm20.launcher2.comms.akou.RecognizedSong
import de.mm20.launcher2.comms.media.ItunesArtwork
import de.mm20.launcher2.comms.youtube.YouTubeRepository
import de.mm20.launcher2.i18n.R as I18nR
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.TelosCyber
import de.mm20.launcher2.ui.component.telosTechSurface
import de.mm20.launcher2.ui.locals.LocalBackStack
import org.koin.compose.koinInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable data object AkouRoute : NavKey

/** Explicit foreground listening; only a fingerprint is sent for matching. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AkouScreen() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val performanceSettings: de.mm20.launcher2.preferences.ui.PerformanceSettings = koinInject()
    val reduceAnimations by remember(performanceSettings) { performanceSettings.reduceAnimations }.collectAsState(false)
    val youtubeRepository: YouTubeRepository = koinInject()
    val youtubePlayer: de.mm20.launcher2.ui.media.youtube.YouTubeViewModel = viewModel()
    val playerNow by youtubePlayer.nowPlaying.collectAsStateWithLifecycle()
    val playerMessage by youtubePlayer.message.collectAsStateWithLifecycle()
    val resolving by youtubePlayer.resolving.collectAsStateWithLifecycle()
    var showPlayer by remember { mutableStateOf(false) }
    var showHistory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val entryState: AkouEntryViewModel = viewModel()
    var selectedSong by entryState::selectedSong
    var selectedUrl by entryState::selectedUrl
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<Int?>(null) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searchGeneration by remember { mutableIntStateOf(0) }
    BackHandler(enabled = showHistory) { showHistory = false }
    val history = remember { AkouHistory(context.applicationContext) }
    var entries by remember { mutableStateOf<List<RecognizedSong>>(emptyList()) }
    LaunchedEffect(history) {
        entries = withContext(Dispatchers.IO) {
            val current = history.read()
            val filled = current.map { song ->
                if (song.coverUrl.isNotBlank() && song.year.length == 4) song
                else {
                    val hit = runCatching { ItunesArtwork.song(song.artist, song.title) }.getOrNull()
                    song.copy(
                        coverUrl = song.coverUrl.ifBlank { hit?.artworkUrl.orEmpty() },
                        year = song.year.ifBlank { hit?.year.orEmpty() },
                    )
                }
            }
            if (filled != current) history.replaceAll(filled) else current
        }
    }
    val prefs = remember {
        context.applicationContext.getSharedPreferences(
            "akou_ui",
            android.content.Context.MODE_PRIVATE,
        )
    }
    var autoListen by remember { mutableStateOf(false) }
    var preferencesLoaded by remember { mutableStateOf(false) }
    var foreground by remember { mutableStateOf(false) }
    var officialMusicAvailable by remember { mutableStateOf(false) }
    var showDisclosure by remember { mutableStateOf(true) }
    var showAbout by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }
    var menuSong by remember { mutableStateOf<RecognizedSong?>(null) }
    LaunchedEffect(prefs) {
        val saved =
            withContext(Dispatchers.IO) {
                prefs.getBoolean("show_disclosure", true) to prefs.getBoolean("auto_listen", false)
            }
        showDisclosure = saved.first
        autoListen = saved.second
        preferencesLoaded = true
    }
    var phase by remember { mutableIntStateOf(0) }
    var status by remember { mutableIntStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    fun playSong(song: RecognizedSong) {
        val generation = ++searchGeneration
        searchJob?.cancel()
        showHistory = false
        selectedSong = song
        selectedUrl = null
        searchError = null
        searching = true
        searchJob = scope.launch {
            try {
                val hits = youtubeRepository.search("${song.artist} ${song.title}".trim(), true)
                if (generation != searchGeneration) return@launch
                val match = hits.firstOrNull()
                if (match == null) searchError = I18nR.string.od_no_results
                else {
                    selectedUrl = match.url
                    youtubePlayer.play(context, match, true, hits)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (generation == searchGeneration) searchError = I18nR.string.telos_youtube_search_failed }
            finally { if (generation == searchGeneration) searching = false }
        }
    }
    fun start() {
        if (phase != 0) return
        job = scope.launch {
            status = 0
            phase = 1
            var recording: ShortArray? = null
            try {
                recording = AkouRecognition.record()
                phase = 2
                val result = AkouRecognition.recognize(recording)
                if (result == null) status = I18nR.string.akou_no_match
                else {
                    entries = withContext(Dispatchers.IO) {
                        val hit = if (result.coverUrl.isBlank() || result.year.length != 4) {
                            try {
                                ItunesArtwork.song(result.artist, result.title)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        } else null
                        ensureActive()
                        history.add(
                            result.copy(
                                coverUrl = result.coverUrl.ifBlank { hit?.artworkUrl.orEmpty() },
                                year = result.year.ifBlank { hit?.year.orEmpty() },
                            ),
                        )
                    }
                    status = I18nR.string.akou_matched
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                status = I18nR.string.akou_microphone_denied
            } catch (_: Exception) {
                status = I18nR.string.akou_failed
            } finally {
                recording?.fill(0)
                phase = 0
            }
        }
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) start() else status = I18nR.string.akou_microphone_denied
        }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        foreground = true
        scope.launch {
            officialMusicAvailable =
                withContext(Dispatchers.IO) {
                    runCatching {
                            context.packageManager
                                .getApplicationInfo("com.google.android.apps.youtube.music", 0)
                                .enabled
                        }
                        .getOrDefault(false)
                }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        foreground = false
        job?.cancel()
        if (context.akouActivity()?.isChangingConfigurations != true)
            entryState.autoAttempted = false
    }
    AkouAutoListenEffect(
        enabled = autoListen,
        ready = preferencesLoaded,
        foreground = foreground,
        attempted = entryState.autoAttempted,
        canRecord = {
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        },
        onAttempt = { entryState.autoAttempted = true },
        onListen = {
            if (job?.isActive != true) {
                job?.join()
                if (foreground) start()
            }
        },
        onPermissionDenied = { status = I18nR.string.akou_microphone_denied },
    )
    DisposableEffect(Unit) { onDispose { job?.cancel(); searchJob?.cancel() } }
    val songRow: @Composable (RecognizedSong) -> Unit = { song ->
                Box {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .telosTechSurface(borderColor = TelosCyber.NeonCyan.copy(alpha = 0.3f), shape = RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {
                                    playSong(song)
                                },
                                onLongClick = { menuSong = song },
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                if (song.coverUrl.isNotBlank()) {
                                    coil.compose.AsyncImage(
                                        model = song.coverUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(BaseR.drawable.headphones_24px),
                                        contentDescription = null,
                                        tint = TelosCyber.NeonCyan,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(song.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(
                                    song.album.takeIf { it.isNotBlank() },
                                    song.year.takeIf { it.length == 4 },
                                ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    TelosDropdownMenu(expanded = menuSong == song, onDismissRequest = { menuSong = null }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(I18nR.string.akou_youtube_music)) },
                            onClick = {
                                menuSong = null
                                openOfficialYouTubeMusic(context, song, officialMusicAvailable)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(I18nR.string.hc_copy)) },
                            onClick = {
                                menuSong = null
                                val text = "${song.artist} - ${song.title}".trim(' ', '-')
                                context.getSystemService(android.content.ClipboardManager::class.java)
                                    ?.setPrimaryClip(android.content.ClipData.newPlainText("Telos Akou", text))
                                android.widget.Toast.makeText(context, I18nR.string.hc_copy, android.widget.Toast.LENGTH_SHORT).show()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(I18nR.string.menu_share)) },
                            onClick = {
                                menuSong = null
                                shareAkouSong(context, song, resolvedUrl = null)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(I18nR.string.akou_delete_entry)) },
                            onClick = {
                                menuSong = null
                                scope.launch {
                                    entries = withContext(Dispatchers.IO) { history.remove(song) }
                                }
                            },
                        )
                    }
                }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { de.mm20.launcher2.ui.component.TelosCyberAppBarTitle(stringResource(I18nR.string.telos_akou_app_label)) },
                navigationIcon = {
                    if (backStack.size > 1) {
                        IconButton(onClick = { backStack.removeLastOrNull() }) {
                            Icon(
                                painterResource(BaseR.drawable.arrow_back_24px),
                                stringResource(I18nR.string.hc_back),
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { overflow = true }) {
                            Icon(
                                painterResource(BaseR.drawable.more_vert_24px),
                                stringResource(I18nR.string.hc_more),
                            )
                        }
                        TelosDropdownMenu(expanded = overflow, onDismissRequest = { overflow = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(I18nR.string.hc_settings)) },
                                onClick = { overflow = false; showAbout = true },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(I18nR.string.akou_clear_history)) },
                                enabled = entries.isNotEmpty(),
                                onClick = {
                                    overflow = false
                                    scope.launch {
                                        withContext(Dispatchers.IO) { history.clear() }
                                        entries = emptyList()
                                    }
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                if (showDisclosure) {
                    Text(
                        stringResource(I18nR.string.akou_provider_disclosure),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(
                        onClick = {
                            showDisclosure = false
                            prefs.edit().putBoolean("show_disclosure", false).apply()
                        }
                    ) {
                        Text(stringResource(I18nR.string.app_polish_dont_show))
                    }
                }
                ShazamListeningOrb(
                    listening = phase != 0,
                    phase = phase,
                    reduceAnimations = reduceAnimations,
                    onClick = {
                        if (phase != 0) job?.cancel()
                        else if (
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                        )
                            start()
                        else permission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                )
                if (status != 0) {
                    Text(
                        stringResource(status),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = TelosCyber.NeonCyan,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
            selectedSong?.let { song ->
                item {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (searching || resolving) Text(stringResource(I18nR.string.telos_youtube_searching))
                        searchError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                        playerMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (selectedUrl != null && playerNow?.mediaId == selectedUrl) {
                            de.mm20.launcher2.ui.media.youtube.YouTubeMiniPlayer(youtubePlayer, true) { showPlayer = true }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { openOfficialYouTubeMusic(context, song, officialMusicAvailable, selectedUrl) }, modifier = Modifier.weight(1f)) {
                                Text(stringResource(I18nR.string.akou_youtube_music))
                            }
                            OutlinedButton(onClick = { shareAkouSong(context, song, selectedUrl) }, modifier = Modifier.weight(1f)) {
                                Text(stringResource(I18nR.string.menu_share))
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    stringResource(I18nR.string.akou_history),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(entries.take(2), key = { "${it.recognizedAt}:${it.title}:${it.artist}" }) { song -> songRow(song) }
            item {
                OutlinedButton(onClick = { showHistory = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(I18nR.string.akou_history))
                }
            }
        }
    }
    if (showPlayer) de.mm20.launcher2.ui.media.youtube.YouTubeMusicPlayerSheet(youtubePlayer) { showPlayer = false }
    if (showHistory) {
        TelosBottomSheet(onDismissRequest = { showHistory = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.9f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text(stringResource(I18nR.string.akou_history), style = MaterialTheme.typography.headlineSmall) }
                items(entries, key = { "${it.recognizedAt}:${it.title}:${it.artist}" }) { song -> songRow(song) }
            }
        }
    }
    if (showAbout)
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { TelosCyberHeading {  Text(stringResource(I18nR.string.telos_akou_app_label))  } },
            containerColor = de.mm20.launcher2.ui.component.virtualAppPopup(),
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(I18nR.string.akou_provider_disclosure))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Switch(
                            checked = autoListen,
                    enabled = preferencesLoaded,
                            onCheckedChange = {
                                autoListen = it
                                prefs.edit().putBoolean("auto_listen", it).apply()
                            },
                        )
                        Text(
                            stringResource(I18nR.string.akou_auto_listen),
                            Modifier.weight(1f).padding(start = 12.dp),
                        )
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(
                            checked = showDisclosure,
                            onCheckedChange = {
                                showDisclosure = it
                                prefs.edit().putBoolean("show_disclosure", it).apply()
                            },
                        )
                        Text(stringResource(I18nR.string.app_polish_show_info), Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
}

private fun android.content.Context.akouActivity(): android.app.Activity? =
    when (this) {
        is android.app.Activity -> this
        is android.content.ContextWrapper -> baseContext.akouActivity()
        else -> null
    }

@Composable
private fun ShazamListeningOrb(
    listening: Boolean,
    phase: Int,
    reduceAnimations: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val compactLandscape = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480
    val stageHeight = if (compactLandscape) 156.dp else 252.dp
    val orbSize = if (compactLandscape) 104.dp else 148.dp

    val infiniteTransition = rememberInfiniteTransition(label = "shazamAkou")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )
    val eqPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eqPhase",
    )

    val shazamBlue = Color(0xFF0088FF)
    val shazamDeep = Color(0xFF0048BA)
    val shazamGlow = Color(0xFF33C3FF)
    val activeScale = when {
        reduceAnimations -> 1f
        listening -> breathe
        else -> 0.985f + (breathe - 0.96f) * 0.35f
    }

    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = if (compactLandscape) 2.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(stageHeight),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                val baseRadius = (orbSize.toPx() / 2f) * activeScale
                val maxRippleRadius = minOf(size.width, size.height) * 0.49f

                // Soft ambient Shazam blue halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (listening) shazamGlow else shazamBlue).copy(alpha = if (listening) 0.34f else 0.22f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = baseRadius * 1.9f,
                    ),
                    radius = baseRadius * 1.9f,
                    center = center,
                )

                if (!listening && !reduceAnimations) {
                    // 2 gentle ambient idle sonar rings so Akou feels alive immediately on open
                    for (i in 0..1) {
                        val p = (wavePhase * 0.5f + i * 0.5f) % 1f
                        val r = baseRadius + (maxRippleRadius - baseRadius) * 0.65f * p
                        val alpha = (1f - p) * (1f - p) * 0.28f
                        drawCircle(
                            color = shazamBlue.copy(alpha = alpha),
                            radius = r,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = (2.2f - p * 1.2f).dp.toPx()),
                        )
                    }
                }

                if (listening && !reduceAnimations) {
                    // 4 staggered expanding sonar ripple rings (Shazam signature)
                    for (i in 0..3) {
                        val p = (wavePhase + i * 0.25f) % 1f
                        val r = baseRadius + (maxRippleRadius - baseRadius) * p
                        val alpha = (1f - p) * (1f - p) * 0.55f
                        drawCircle(
                            color = shazamGlow.copy(alpha = alpha),
                            radius = r,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = (3.5f - p * 2f).dp.toPx()),
                        )
                    }

                    // 360-degree animated acoustic equalizer bars orbiting the orb
                    val barCount = 32
                    for (i in 0 until barCount) {
                        val angle = (i.toFloat() / barCount) * (Math.PI * 2.0)
                        val wave = kotlin.math.sin(eqPhase + i * 0.65f).toFloat() * 0.5f + 0.5f
                        val wave2 = kotlin.math.cos(eqPhase * 1.5f - i * 0.4f).toFloat() * 0.5f + 0.5f
                        val barLen = (6.dp.toPx() + 14.dp.toPx() * wave * wave2)
                        val rStart = baseRadius + 5.dp.toPx()
                        val rEnd = rStart + barLen
                        val cosA = kotlin.math.cos(angle).toFloat()
                        val sinA = kotlin.math.sin(angle).toFloat()
                        drawLine(
                            color = shazamGlow.copy(alpha = 0.45f + 0.45f * wave),
                            start = androidx.compose.ui.geometry.Offset(center.x + cosA * rStart, center.y + sinA * rStart),
                            end = androidx.compose.ui.geometry.Offset(center.x + cosA * rEnd, center.y + sinA * rEnd),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                    }
                }
            }

            // Central Shazam-inspired glowing orb button
            Box(
                modifier = Modifier
                    .size(orbSize * activeScale)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = if (listening) {
                                listOf(shazamGlow, shazamBlue, shazamDeep)
                            } else {
                                listOf(shazamBlue, shazamDeep)
                            },
                        )
                    )
                    .border(
                        width = 2.5.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.65f), shazamGlow.copy(alpha = 0.25f)),
                        ),
                        shape = CircleShape,
                    )
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                // Crisp interlocking acoustic S-wave emblem (Shazam-inspired original vector)
                androidx.compose.foundation.Canvas(modifier = Modifier.size(orbSize * 0.54f)) {
                    val stroke = (orbSize.toPx() * 0.085f).coerceIn(5.dp.toPx(), 12.dp.toPx())
                    val style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = stroke,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                    val w = size.width
                    val h = size.height
                    // Upper-left interlocking acoustic loop
                    drawArc(
                        color = Color.White,
                        startAngle = 155f,
                        sweepAngle = 215f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(w * 0.08f, h * 0.06f),
                        size = androidx.compose.ui.geometry.Size(w * 0.62f, h * 0.62f),
                        style = style,
                    )
                    // Lower-right interlocking acoustic loop
                    drawArc(
                        color = Color.White.copy(alpha = 0.92f),
                        startAngle = -25f,
                        sweepAngle = 215f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(w * 0.30f, h * 0.32f),
                        size = androidx.compose.ui.geometry.Size(w * 0.62f, h * 0.62f),
                        style = style,
                    )
                }
            }
        }
        Text(
            text = stringResource(
                when (phase) {
                    1 -> I18nR.string.akou_listening_now
                    2 -> I18nR.string.akou_identifying
                    else -> I18nR.string.akou_tap_listen
                }
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (listening) shazamGlow else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (phase == 1 && !compactLandscape) {
            Text(
                text = stringResource(I18nR.string.akou_recording),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 16.dp, end = 16.dp),
            )
        }
    }
}
