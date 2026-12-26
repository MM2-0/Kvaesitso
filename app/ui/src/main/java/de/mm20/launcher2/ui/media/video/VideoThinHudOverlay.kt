package de.mm20.launcher2.ui.media.video

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import de.mm20.launcher2.ui.component.TelosCyber
import de.mm20.launcher2.base.R as BaseR
import de.mm20.launcher2.i18n.R as I18nR

@Composable
internal fun UnlockPillOverlay(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable { onUnlock() },
        shape = RoundedCornerShape(24.dp),
        color = Color.Black.copy(alpha = 0.8f),
        border = androidx.compose.foundation.BorderStroke(1.dp, TelosCyber.NeonCyan)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(BaseR.drawable.lock_open_20px),
                contentDescription = stringResource(I18nR.string.video_tap_to_unlock),
                tint = TelosCyber.NeonCyan
            )
            Text(
                text = stringResource(I18nR.string.video_tap_to_unlock),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun VideoCodecStatsOverlay(
    player: androidx.media3.exoplayer.ExoPlayer,
    modifier: Modifier = Modifier,
) {
    val format = player.videoFormat
    val audioFormat = player.audioFormat
    val width = format?.width ?: player.videoSize.width
    val height = format?.height ?: player.videoSize.height
    val frameRate = format?.frameRate ?: 0f
    val videoCodec = format?.sampleMimeType?.let { if (it.contains("/")) it.substring(it.indexOf('/') + 1).uppercase(java.util.Locale.US) else it.uppercase(java.util.Locale.US) } ?: "HW/SW"
    val audioCodec = audioFormat?.sampleMimeType?.let { if (it.contains("/")) it.substring(it.indexOf('/') + 1).uppercase(java.util.Locale.US) else it.uppercase(java.util.Locale.US) } ?: "AUDIO"

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.Black.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, TelosCyber.NeonCyan)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "📹 ${width}x${height} @ ${java.lang.String.format(java.util.Locale.US, "%.1f", frameRate)} fps",
                style = MaterialTheme.typography.bodySmall,
                color = TelosCyber.NeonCyan
            )
            Text(
                stringResource(I18nR.string.video_stats_video, videoCodec),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White
            )
            Text(
                stringResource(I18nR.string.video_stats_audio, audioCodec, audioFormat?.channelCount ?: 2),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White
            )
        }
    }
}

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun VideoThinHudOverlay(
    title: String,
    player: Player,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    speed: Float,
    showCodecStats: Boolean,
    creditsSkip: de.mm20.launcher2.comms.media.video.CreditsSkip?,
    onClose: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onToggleCodecStats: () -> Unit,
    onToggleMenu: () -> Unit,
    onToggleSpeed: () -> Unit,
    onCycleAspect: () -> Unit,
    onPictureInPicture: () -> Unit,
    onLockScreen: () -> Unit,
    onScrub: (Long) -> Unit,
    onScrubFinished: () -> Unit,
    onSkipCredits: () -> Unit,
    onSeekTo: (Long) -> Unit,
    formatTime: (Long) -> String,
    modifier: Modifier = Modifier,
    releaseYear: String? = null,
    streamStatusText: String? = null,
    onSwitchSource: (() -> Unit)? = null,
    onNextEpisode: (() -> Unit)? = null,
) {
    val accent = de.mm20.launcher2.ui.media.stremio.StremioPlusPreferences.state.value.themeAccent.color
    Box(modifier.fillMaxSize()) {
        // Ultra-thin Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.68f), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(painterResource(BaseR.drawable.arrow_back_24px), contentDescription = stringResource(I18nR.string.hc_back), tint = Color.White)
            }
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val year = releaseYear?.takeIf { it.isNotBlank() && !title.contains(it) }
                    if (year != null) {
                        Text(
                            text = "($year)",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
                if (!streamStatusText.isNullOrBlank()) {
                    Text(
                        text = streamStatusText,
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(onClick = onToggleCodecStats) {
                Icon(
                    painterResource(BaseR.drawable.info_24px),
                    contentDescription = "Video Stats",
                    tint = if (showCodecStats) accent else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onToggleMenu) {
                Icon(
                    painterResource(BaseR.drawable.more_vert_24px),
                    contentDescription = stringResource(I18nR.string.hc_playback_options),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        VideoTransportControls(
            modifier = Modifier.align(Alignment.Center),
            previous = if (player.hasPreviousMediaItem()) {
                {
                    IconButton(onClick = { player.seekToPreviousMediaItem() }) {
                        Icon(painterResource(BaseR.drawable.skip_previous_24px), contentDescription = stringResource(I18nR.string.hc_previous), tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(28.dp))
                    }
                }
            } else null,
            rewind = {
                IconButton(onClick = { onSeekTo((currentPositionMs - 5000L).coerceAtLeast(0L)) }) {
                    Icon(painterResource(BaseR.drawable.settings_backup_restore_24px), contentDescription = stringResource(I18nR.string.video_rewind_five), tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(28.dp))
                }
            },
            playPause = {
                IconButton(
                    onClick = { if (isPlaying) player.pause() else player.play() },
                    modifier = Modifier
                        .size(58.dp)
                        .background(Color.Black.copy(alpha = 0.38f), CircleShape)
                        .border(0.75.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                ) {
                    Icon(
                        painterResource(if (isPlaying) BaseR.drawable.pause_24px else BaseR.drawable.play_arrow_24px),
                        contentDescription = stringResource(if (isPlaying) I18nR.string.au_music_pause else I18nR.string.hc_play),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            },
            forward = {
                IconButton(onClick = { onSeekTo((currentPositionMs + 15000L).coerceAtMost(durationMs)) }) {
                    Icon(painterResource(BaseR.drawable.settings_backup_restore_24px), contentDescription = stringResource(I18nR.string.video_forward_fifteen), tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(28.dp).graphicsLayer(scaleX = -1f))
                }
            },
            next = if (player.hasNextMediaItem()) {
                {
                    IconButton(onClick = { player.seekToNextMediaItem() }) {
                        Icon(painterResource(BaseR.drawable.skip_next_24px), contentDescription = stringResource(I18nR.string.hc_next), tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(28.dp))
                    }
                }
            } else null,
        )

        // Ultra-thin Bottom Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = formatTime(currentPositionMs),
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.labelSmall,
                )

                val fraction = if (durationMs > 0) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                val bufferedFraction = (player.bufferedPercentage / 100f).coerceIn(0f, 1f)
                val enabled = player.isCurrentMediaItemSeekable && durationMs > 0
                val colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                )
                Slider(
                    state = remember { SliderState() }.apply { value = fraction },
                    enabled = enabled,
                    onValueChange = { onScrub((durationMs * it).toLong()) },
                    onValueChangeFinished = onScrubFinished,
                    modifier = Modifier.weight(1f),
                    colors = colors,
                    thumb = {
                        Box(
                            Modifier
                                .size(9.dp)
                                .background(if (enabled) Color.White else Color.Gray, CircleShape)
                                .border(0.75.dp, accent, CircleShape),
                        )
                    },
                    track = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(Color.White.copy(alpha = 0.22f), CircleShape),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(bufferedFraction)
                                    .fillMaxHeight()
                                    .background(Color.White.copy(alpha = 0.45f), CircleShape),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .background(if (enabled) accent else Color.Gray, CircleShape),
                            )
                        }
                    },
                )

                Text(
                    text = formatTime(durationMs),
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            if (creditsSkip != null) {
                VideoSkipButton(creditsSkip, onSkipCredits, Modifier.align(Alignment.End).padding(top = 4.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp)
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.14f)),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onLockScreen,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                ) {
                    Icon(
                        painterResource(BaseR.drawable.lock_24px),
                        contentDescription = "Lock Controls",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(9.dp).size(19.dp),
                    )
                }

                Surface(
                    onClick = onCycleAspect,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                ) {
                    Icon(
                        painterResource(BaseR.drawable.aspect_ratio_24px),
                        contentDescription = "Aspect Ratio",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(9.dp).size(19.dp),
                    )
                }

                Surface(
                    onClick = onToggleSubtitles,
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                ) {
                    Icon(
                        painterResource(BaseR.drawable.closed_caption_24px),
                        contentDescription = stringResource(I18nR.string.hc_subtitles_2),
                        tint = Color.White,
                        modifier = Modifier.padding(9.dp).size(20.dp),
                    )
                }

                Surface(
                    onClick = onToggleSpeed,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.10f),
                    border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.White.copy(alpha = 0.28f)),
                ) {
                    Text(
                        text = playbackSpeedLabel(speed),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }

                if (onSwitchSource != null) {
                    Surface(
                        onClick = onSwitchSource,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                    ) {
                        Icon(
                            painterResource(BaseR.drawable.video_library_24px),
                            contentDescription = stringResource(I18nR.string.au22_stremio_streams),
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(9.dp).size(19.dp),
                        )
                    }
                }

                if (onNextEpisode != null) {
                    Surface(
                        onClick = onNextEpisode,
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                    ) {
                        Icon(
                            painterResource(BaseR.drawable.skip_next_24px),
                            contentDescription = stringResource(I18nR.string.hc_next),
                            tint = Color.White,
                            modifier = Modifier.padding(9.dp).size(19.dp),
                        )
                    }
                }

                Surface(
                    onClick = onPictureInPicture,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = 0.18f)),
                ) {
                    Icon(
                        painterResource(BaseR.drawable.picture_in_picture_alt_24px),
                        contentDescription = "Picture in Picture",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(9.dp).size(19.dp),
                    )
                }
            }
        }
    }
}


@Composable
internal fun VideoSkipButton(
    skip: de.mm20.launcher2.comms.media.video.CreditsSkip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        border = androidx.compose.foundation.BorderStroke(1.dp, TelosCyber.NeonCyan),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Black.copy(alpha = .8f),
            contentColor = Color.White,
        ),
    ) {
        Text(stringResource(if (skip.markedCredits) I18nR.string.video_skip_credits else I18nR.string.video_skip_to_end))
    }
}
