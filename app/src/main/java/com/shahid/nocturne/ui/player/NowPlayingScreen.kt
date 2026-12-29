package com.shahid.nocturne.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.LyricsData
import com.shahid.nocturne.data.model.PlaybackUiState
import com.shahid.nocturne.data.model.RepeatModeState
import com.shahid.nocturne.data.model.SleepTimerOption
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.MotionTokens
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.ambientGlowBackdrop
import com.shahid.nocturne.theme.aquamorphicGlass
import com.shahid.nocturne.theme.tabularNums
import com.shahid.nocturne.ui.components.formatDurationMs

@Composable
fun NowPlayingScreen(
    playback: PlaybackUiState,
    lyrics: LyricsData?,
    isLoadingLyrics: Boolean,
    isLiked: Boolean,
    isDownloaded: Boolean,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onVibeMatch: () -> Unit,
    onSelectPreset: (AudioPreset) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onJumpToQueue: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val visuals = LocalNocturneVisuals.current

    var showLyrics by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showPresetSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var dismissDragOffset by remember { mutableFloatStateOf(0f) }

    val artworkScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1f else 0.91f,
        animationSpec = MotionTokens.PlayerMorphSpring,
        label = "heroArtScale",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .ambientGlowBackdrop(
                color = visuals.ambientColor,
                powerSaveMode = visuals.powerSaveMode,
                intensity = 0.72f,
                centerYFraction = 0.28f,
            )
            .graphicsLayer {
                translationY = dismissDragOffset.coerceAtLeast(0f) * 0.45f
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        // Top header bar (drag down to dismiss)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dismissDragOffset > 140f) onCollapse()
                            dismissDragOffset = 0f
                        },
                        onDragCancel = { dismissDragOffset = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0f || dismissDragOffset > 0f) {
                                dismissDragOffset = (dismissDragOffset + dragAmount).coerceAtLeast(0f)
                            }
                        },
                    )
                }
                .padding(top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onCollapse) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Collapse",
                    tint = NocturneColors.TextPrimary,
                    modifier = Modifier.size(30.dp),
                )
            }

            // Output / status pill
            val badgeText = when {
                playback.sponsorBlockSkipNotice != null -> playback.sponsorBlockSkipNotice
                !playback.connectedOutputName.isNullOrBlank() -> playback.connectedOutputName
                else -> "NOCTURNE"
            }
            Row(
                modifier = Modifier
                    .aquamorphicGlass(
                        shape = NocturneShapes.Pill,
                        surfaceAlpha = 0.065f,
                        tint = if (playback.sponsorBlockSkipNotice != null) NocturneColors.SuccessMint else visuals.ambientColor,
                        powerSaveMode = visuals.powerSaveMode,
                    )
                    .clickable { showPresetSheet = true }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!playback.connectedOutputName.isNullOrBlank() && playback.sponsorBlockSkipNotice == null) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        tint = visuals.accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (playback.sponsorBlockSkipNotice != null) NocturneColors.SuccessMint else NocturneColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = { if (!track.isLocalOrDownloaded && !isDownloaded) onDownload(track) },
            ) {
                Icon(
                    imageVector = if (isDownloaded || track.isLocalOrDownloaded) {
                        Icons.Rounded.DownloadDone
                    } else {
                        Icons.Rounded.DownloadForOffline
                    },
                    contentDescription = "Download offline",
                    tint = if (isDownloaded || track.isLocalOrDownloaded) {
                        NocturneColors.SuccessMint
                    } else {
                        NocturneColors.TextSecondary
                    },
                    modifier = Modifier.size(23.dp),
                )
            }
        }

        // Hero Artwork <-> Full-bleed Synced Lyrics toggle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    (fadeIn(MotionTokens.artLyricsFadeSpec<Float>(300)) + scaleIn(initialScale = 0.94f)) togetherWith
                        (fadeOut(MotionTokens.artLyricsFadeSpec<Float>(220)) + scaleOut(targetScale = 0.96f))
                },
                label = "artworkLyricsMorph",
            ) { showingLyrics ->
                if (showingLyrics) {
                    LyricsView(
                        lyrics = lyrics,
                        isLoading = isLoadingLyrics,
                        positionMs = playback.positionMs,
                        onSeek = onSeek,
                        onToggleBack = { showLyrics = false },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = artworkScale
                                scaleY = artworkScale
                            }
                            .then(
                                if (visuals.powerSaveMode) {
                                    Modifier
                                } else {
                                    Modifier.shadow(
                                        elevation = 30.dp,
                                        shape = NocturneShapes.Artwork,
                                        ambientColor = visuals.ambientColor,
                                        spotColor = visuals.ambientColor,
                                    )
                                },
                            )
                            .clip(NocturneShapes.Artwork)
                            .background(NocturneColors.GlassSurfaceMid)
                            .clickable { showLyrics = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!track.artworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = track.artworkUrl,
                                contentDescription = "Tap for lyrics",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = visuals.accentColor,
                                modifier = Modifier.size(72.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Track Title + Artist + Like Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist.ifBlank { "Unknown Artist" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Normal,
                        color = NocturneColors.TextSecondary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = { onToggleLike(track) },
                modifier = Modifier
                    .size(44.dp)
                    .aquamorphicGlass(
                        shape = CircleShape,
                        surfaceAlpha = if (isLiked) 0.14f else 0.06f,
                        tint = if (isLiked) visuals.accentColor else null,
                        powerSaveMode = visuals.powerSaveMode,
                    ),
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) visuals.accentColor else NocturneColors.TextPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Custom Slim Luminous Scrubber
        SlimLuminousScrubber(
            positionMs = playback.positionMs,
            durationMs = playback.durationMs,
            accentColor = visuals.accentColor,
            onSeek = onSeek,
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Airy Playback Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (playback.shuffleEnabled) visuals.accentColor else NocturneColors.TextSecondary,
                    modifier = Modifier.size(23.dp),
                )
            }

            IconButton(
                onClick = onSkipPrevious,
                modifier = Modifier.size(54.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = NocturneColors.TextPrimary,
                    modifier = Modifier.size(36.dp),
                )
            }

            // Bold glowing Play / Pause pill
            Box(
                modifier = Modifier
                    .size(width = 86.dp, height = 66.dp)
                    .then(
                        if (visuals.powerSaveMode) {
                            Modifier
                        } else {
                            Modifier.shadow(
                                elevation = 18.dp,
                                shape = NocturneShapes.Pill,
                                ambientColor = visuals.accentColor,
                                spotColor = visuals.accentColor,
                            )
                        },
                    )
                    .clip(NocturneShapes.Pill)
                    .background(visuals.accentColor)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                if (playback.isBuffering) {
                    CircularProgressIndicator(
                        color = NocturneColors.AmoledBlack,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                        tint = NocturneColors.AmoledBlack,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            IconButton(
                onClick = onSkipNext,
                modifier = Modifier.size(54.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = NocturneColors.TextPrimary,
                    modifier = Modifier.size(36.dp),
                )
            }

            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (playback.repeatMode == RepeatModeState.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = "Repeat",
                    tint = if (playback.repeatMode != RepeatModeState.OFF) {
                        visuals.accentColor
                    } else {
                        NocturneColors.TextSecondary
                    },
                    modifier = Modifier.size(23.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // One-row bottom utility bar: Lyrics, Vibe Match, Queue, Audio Preset, Sleep Timer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .aquamorphicGlass(
                    shape = NocturneShapes.Pill,
                    surfaceAlpha = 0.065f,
                    tint = visuals.ambientColor,
                    powerSaveMode = visuals.powerSaveMode,
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UtilityAction(
                icon = Icons.Rounded.Lyrics,
                label = "Lyrics",
                active = showLyrics,
                onClick = { showLyrics = !showLyrics },
            )
            UtilityAction(
                icon = Icons.Rounded.AutoAwesome,
                label = "Vibe",
                active = false,
                onClick = onVibeMatch,
            )
            UtilityAction(
                icon = Icons.Rounded.QueueMusic,
                label = "Queue",
                active = showQueueSheet,
                onClick = { showQueueSheet = true },
            )
            UtilityAction(
                icon = Icons.Rounded.Equalizer,
                label = "Audio",
                active = playback.audioPreset != AudioPreset.PURE,
                onClick = { showPresetSheet = true },
            )
            UtilityAction(
                icon = Icons.Rounded.Nightlight,
                label = if (playback.sleepTimerOption != SleepTimerOption.OFF && playback.sleepTimerRemainingMs > 0L) {
                    formatDurationMs(playback.sleepTimerRemainingMs)
                } else {
                    "Sleep"
                },
                active = playback.sleepTimerOption != SleepTimerOption.OFF,
                onClick = { showSleepSheet = true },
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
    }

    if (showPresetSheet) {
        AudioPresetSheet(
            activePreset = playback.audioPreset,
            offloadActive = playback.offloadActive,
            connectedOutputName = playback.connectedOutputName,
            onSelectPreset = onSelectPreset,
            onDismiss = { showPresetSheet = false },
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            activeOption = playback.sleepTimerOption,
            remainingMs = playback.sleepTimerRemainingMs,
            onSelectOption = onSelectSleepTimer,
            onDismiss = { showSleepSheet = false },
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            playback = playback,
            onJumpTo = onJumpToQueue,
            onRemove = onRemoveFromQueue,
            onClear = onClearQueue,
            onDismiss = { showQueueSheet = false },
        )
    }
}

@Composable
private fun UtilityAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val visuals = LocalNocturneVisuals.current
    val tint = if (active) visuals.accentColor else NocturneColors.TextSecondary

    Column(
        modifier = Modifier
            .clip(NocturneShapes.Pill)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.tabularNums().copy(color = tint),
            maxLines = 1,
        )
    }
}

@Composable
private fun SlimLuminousScrubber(
    positionMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeek: (Long) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var widthPx by remember { mutableFloatStateOf(1f) }

    val realFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayFraction = if (dragging) dragFraction else realFraction
    val displayPosMs = if (dragging) (dragFraction * durationMs).toLong() else positionMs

    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 9.dp else 4.dp,
        animationSpec = MotionTokens.ScrubberDpSpring,
        label = "scrubberHeight",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L) {
                            val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                            onSeek((frac * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            if (durationMs > 0L) {
                                onSeek((dragFraction * durationMs).toLong())
                            }
                            dragging = false
                        },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(NocturneShapes.Pill)
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayFraction)
                        .height(trackHeight)
                        .clip(NocturneShapes.Pill)
                        .background(accentColor),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDurationMs(displayPosMs),
                style = MaterialTheme.typography.labelMedium.tabularNums(),
                color = if (dragging) NocturneColors.TextPrimary else NocturneColors.TextSecondary,
            )
            Text(
                text = formatDurationMs(durationMs),
                style = MaterialTheme.typography.labelMedium.tabularNums(),
                color = NocturneColors.TextSecondary,
            )
        }
    }
}
