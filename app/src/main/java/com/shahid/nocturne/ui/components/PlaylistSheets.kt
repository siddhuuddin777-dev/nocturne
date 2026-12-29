package com.shahid.nocturne.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shahid.nocturne.data.model.PlaylistItem
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.aquamorphicGlass

@Composable
fun CreatePlaylistSheet(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    val visuals = LocalNocturneVisuals.current
    var name by remember { mutableStateOf("") }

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("New Playlist", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Late Night Drives", color = NocturneColors.TextTertiary) },
                shape = NocturneShapes.SmallCard,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = visuals.accentColor,
                    unfocusedBorderColor = NocturneColors.SpecularMid,
                    focusedTextColor = NocturneColors.TextPrimary,
                    unfocusedTextColor = NocturneColors.TextPrimary,
                    cursorColor = visuals.accentColor,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreate(trimmed)
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank(),
                shape = NocturneShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = visuals.accentColor,
                    contentColor = NocturneColors.AmoledBlack,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Create", style = MaterialTheme.typography.titleMedium.copy(color = NocturneColors.AmoledBlack))
            }
        }
    }
}

@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<PlaylistItem>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (PlaylistItem) -> Unit,
    onCreateNewPlaylist: (String) -> Unit,
) {
    val visuals = LocalNocturneVisuals.current
    var creating by remember { mutableStateOf(false) }

    if (creating) {
        CreatePlaylistSheet(
            onDismiss = { creating = false },
            onCreate = { newName ->
                onCreateNewPlaylist(newName)
                creating = false
                onDismiss()
            },
        )
        return
    }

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add to Playlist", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${track.title} · ${track.artist}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .aquamorphicGlass(
                        shape = NocturneShapes.SmallCard,
                        surfaceAlpha = 0.08f,
                        tint = visuals.accentColor,
                        powerSaveMode = visuals.powerSaveMode,
                    )
                    .clickable { creating = true }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = visuals.accentColor)
                Spacer(modifier = Modifier.width(12.dp))
                Text("Create new playlist", style = MaterialTheme.typography.titleSmall.copy(color = visuals.accentColor))
            }

            if (playlists.isNotEmpty()) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(playlists, key = { it.browseId }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(NocturneShapes.SmallCard)
                                .clickable {
                                    onSelectPlaylist(playlist)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                tint = NocturneColors.TextSecondary,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(playlist.title, style = MaterialTheme.typography.titleMedium)
                                Text(playlist.subtitle, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else {
                Text(
                    "No playlists yet — tap above to create one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NocturneColors.TextTertiary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}
