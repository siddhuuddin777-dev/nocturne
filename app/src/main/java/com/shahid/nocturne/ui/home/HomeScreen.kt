package com.shahid.nocturne.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.shahid.nocturne.data.model.MoodCategory
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.aquamorphicGlass
import com.shahid.nocturne.ui.MainViewModel
import com.shahid.nocturne.ui.components.TrackRow
import com.shahid.nocturne.ui.components.timeAwareGreeting

@Composable
fun HomeScreen(
    mainViewModel: MainViewModel,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val visuals = LocalNocturneVisuals.current
    val selectedMood by viewModel.selectedMood.collectAsStateWithLifecycle()
    val quickPicks by viewModel.quickPicks.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()

    val playback by mainViewModel.playbackState.collectAsStateWithLifecycle()
    val likedIds by mainViewModel.likedIds.collectAsStateWithLifecycle()
    val downloadedIds by mainViewModel.downloadedIds.collectAsStateWithLifecycle()

    val greeting = remember { timeAwareGreeting() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Header: Time-aware greeting + Settings icon
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.displayLarge,
                    )
                    Text(
                        text = "Nocturne · Pure AMOLED Audio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NocturneColors.TextSecondary,
                    )
                }

                IconButton(
                    onClick = { mainViewModel.openSettings() },
                    modifier = Modifier
                        .size(44.dp)
                        .aquamorphicGlass(
                            shape = CircleShape,
                            surfaceAlpha = 0.07f,
                            powerSaveMode = visuals.powerSaveMode,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = NocturneColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Mood Pills: Late Night · Romantic · Chill · Focus
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(MoodCategory.entries, key = { it.name }) { mood ->
                    val selected = mood == selectedMood
                    Box(
                        modifier = Modifier
                            .aquamorphicGlass(
                                shape = NocturneShapes.Pill,
                                surfaceAlpha = if (selected) 0.16f else 0.06f,
                                tint = if (selected) visuals.accentColor else null,
                                powerSaveMode = visuals.powerSaveMode,
                            )
                            .clickable { viewModel.selectMood(mood) }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) visuals.accentColor else NocturneColors.TextPrimary,
                            ),
                        )
                    }
                }
            }
        }

        // Quick Picks Horizontal Carousel (1-tap play)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Quick Picks", style = MaterialTheme.typography.headlineMedium)
                    IconButton(
                        onClick = { viewModel.refresh() },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh picks",
                            tint = NocturneColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                when {
                    isLoading && quickPicks.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = visuals.accentColor, strokeWidth = 2.dp)
                        }
                    }

                    quickPicks.isEmpty() && error != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .aquamorphicGlass(
                                    shape = NocturneShapes.Card,
                                    surfaceAlpha = 0.06f,
                                    powerSaveMode = visuals.powerSaveMode,
                                )
                                .clickable { viewModel.refresh() }
                                .padding(20.dp),
                        ) {
                            Text(
                                text = error ?: "Tap to retry",
                                style = MaterialTheme.typography.bodyLarge,
                                color = NocturneColors.TextSecondary,
                            )
                        }
                    }

                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(quickPicks, key = { it.id }) { track ->
                                QuickPickCard(
                                    track = track,
                                    isCurrent = playback.currentTrack?.id == track.id,
                                    onClick = { mainViewModel.playTrack(track, quickPicks) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                Text(
                    text = "Recently Played",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            items(recentlyPlayed.take(12), key = { "recent_${it.id}" }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = playback.currentTrack?.id == track.id,
                    isLiked = track.id in likedIds,
                    isDownloaded = track.id in downloadedIds,
                    onClick = { mainViewModel.playTrack(track, recentlyPlayed) },
                    onToggleLike = { mainViewModel.toggleLike(track) },
                    onDownload = { mainViewModel.enqueueDownload(track) },
                    onPlayNext = { mainViewModel.playNext(track) },
                    onAddToQueue = { mainViewModel.addToQueue(track) },
                    onAddToPlaylist = { mainViewModel.openPlaylistPicker(track) },
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickPickCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val visuals = LocalNocturneVisuals.current

    Column(
        modifier = Modifier
            .width(156.dp)
            .aquamorphicGlass(
                shape = NocturneShapes.Card,
                surfaceAlpha = if (isCurrent) 0.12f else 0.065f,
                tint = if (isCurrent) visuals.accentColor else null,
                powerSaveMode = visuals.powerSaveMode,
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(NocturneColors.GlassSurfaceMid),
            contentAlignment = Alignment.Center,
        ) {
            if (!track.artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = track.artworkUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = NocturneColors.TextTertiary,
                    modifier = Modifier.size(34.dp),
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(visuals.accentColor, visuals.accentColor.copy(alpha = 0.8f)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = NocturneColors.AmoledBlack,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) visuals.accentColor else NocturneColors.TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
