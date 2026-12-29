package com.shahid.nocturne.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.PlaybackUiState
import com.shahid.nocturne.data.model.SleepTimerOption
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.aquamorphicGlass
import com.shahid.nocturne.theme.tabularNums
import com.shahid.nocturne.ui.components.formatDurationMs

@Composable
fun AudioPresetSheet(
    activePreset: AudioPreset,
    offloadActive: Boolean,
    connectedOutputName: String?,
    onSelectPreset: (AudioPreset) -> Unit,
    onDismiss: () -> Unit,
) {
    val visuals = LocalNocturneVisuals.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = NocturneShapes.Sheet,
        containerColor = NocturneColors.GlassSheetBackdrop,
        contentColor = NocturneColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("GOBOULT Z60 Sound", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = connectedOutputName?.let { "Output: $it" } ?: "Auto-pause on Bluetooth disconnect enabled",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = visuals.accentColor,
                )
            }

            // Hardware Audio Offload live pill
            Row(
                modifier = Modifier
                    .aquamorphicGlass(
                        shape = NocturneShapes.Pill,
                        surfaceAlpha = 0.06f,
                        tint = if (offloadActive) NocturneColors.SuccessMint else visuals.accentColor,
                        powerSaveMode = visuals.powerSaveMode,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(NocturneShapes.Pill)
                        .background(if (offloadActive) NocturneColors.SuccessMint else visuals.accentColor),
                )
                Text(
                    text = if (offloadActive) "Audio Offload Active · Lowest Power" else "DSP Active · Offload Bypassed",
                    style = MaterialTheme.typography.labelMedium,
                    color = NocturneColors.TextPrimary,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            AudioPreset.entries.forEach { preset ->
                val selected = preset == activePreset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aquamorphicGlass(
                            shape = NocturneShapes.Card,
                            surfaceAlpha = if (selected) 0.12f else 0.06f,
                            tint = if (selected) visuals.accentColor else null,
                            powerSaveMode = visuals.powerSaveMode,
                        )
                        .clickable { onSelectPreset(preset) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = if (selected) visuals.accentColor else NocturneColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Text(
                            text = preset.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = visuals.accentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SleepTimerSheet(
    activeOption: SleepTimerOption,
    remainingMs: Long,
    onSelectOption: (SleepTimerOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val visuals = LocalNocturneVisuals.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = NocturneShapes.Sheet,
        containerColor = NocturneColors.GlassSheetBackdrop,
        contentColor = NocturneColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Sleep Timer", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = if (activeOption != SleepTimerOption.OFF && remainingMs > 0L) {
                            "Fades out smoothly · ${formatDurationMs(remainingMs)} left"
                        } else {
                            "Smooth 30-second volume fade-out"
                        },
                        style = MaterialTheme.typography.bodyMedium.tabularNums(),
                    )
                }
                Icon(Icons.Rounded.Nightlight, contentDescription = null, tint = visuals.accentColor)
            }

            Spacer(modifier = Modifier.height(4.dp))

            SleepTimerOption.entries.forEach { option ->
                val selected = option == activeOption
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aquamorphicGlass(
                            shape = NocturneShapes.SmallCard,
                            surfaceAlpha = if (selected) 0.12f else 0.055f,
                            tint = if (selected) visuals.accentColor else null,
                            powerSaveMode = visuals.powerSaveMode,
                        )
                        .clickable {
                            onSelectOption(option)
                            onDismiss()
                        }
                        .padding(horizontal = 18.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (selected) visuals.accentColor else NocturneColors.TextPrimary,
                        ),
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active",
                            tint = visuals.accentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QueueSheet(
    playback: PlaybackUiState,
    onJumpTo: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val visuals = LocalNocturneVisuals.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = NocturneShapes.Sheet,
        containerColor = NocturneColors.GlassSheetBackdrop,
        contentColor = NocturneColors.TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Up Next", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${playback.queue.size} tracks in queue",
                        style = MaterialTheme.typography.bodyMedium.tabularNums(),
                    )
                }
                if (playback.queue.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = NocturneColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear", color = NocturneColors.TextSecondary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (playback.queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Queue is empty", color = NocturneColors.TextTertiary)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(
                        items = playback.queue,
                        key = { idx, t -> "${idx}_${t.id}" },
                    ) { index, track ->
                        val isCurrent = index == playback.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isCurrent) visuals.accentColor.copy(alpha = 0.14f) else Color.Transparent,
                                )
                                .clickable { onJumpTo(index) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(NocturneColors.GlassSurfaceMid),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!track.artworkUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = track.artworkUrl,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                } else {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NocturneColors.TextTertiary)
                                }
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .background(Color.Black.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = visuals.accentColor)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = if (isCurrent) visuals.accentColor else NocturneColors.TextPrimary,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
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
                            IconButton(onClick = { onRemove(index) }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove",
                                    tint = NocturneColors.TextTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
