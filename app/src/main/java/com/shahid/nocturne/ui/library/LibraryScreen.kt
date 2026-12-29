package com.shahid.nocturne.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahid.nocturne.data.model.DownloadStatus
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.aquamorphicGlass
import com.shahid.nocturne.theme.tabularNums
import com.shahid.nocturne.ui.MainViewModel
import com.shahid.nocturne.ui.components.CreatePlaylistSheet
import com.shahid.nocturne.ui.components.TrackRow
import com.shahid.nocturne.ui.components.formatBytes

@Composable
fun LibraryScreen(
    mainViewModel: MainViewModel,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val visuals = LocalNocturneVisuals.current
    val context = LocalContext.current

    val activeSection by viewModel.activeSection.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val activePlaylist by viewModel.activePlaylist.collectAsStateWithLifecycle()
    val activePlaylistTracks by viewModel.activePlaylistTracks.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()

    val playback by mainViewModel.playbackState.collectAsStateWithLifecycle()
    val likedIds by mainViewModel.likedIds.collectAsStateWithLifecycle()
    val downloadedIds by mainViewModel.downloadedIds.collectAsStateWithLifecycle()

    var showCreatePlaylist by remember { mutableStateOf(false) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasStoragePerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasStoragePerm = granted
        if (granted) viewModel.scanLocalFiles()
    }

    LaunchedEffect(hasStoragePerm) {
        if (hasStoragePerm && localTracks.isEmpty()) {
            viewModel.scanLocalFiles()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (activeSection == LibrarySection.OVERVIEW) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Library", style = MaterialTheme.typography.displayLarge)
                    Row(
                        modifier = Modifier
                            .aquamorphicGlass(
                                shape = NocturneShapes.Pill,
                                surfaceAlpha = 0.08f,
                                tint = visuals.accentColor,
                                powerSaveMode = visuals.powerSaveMode,
                            )
                            .clickable { showCreatePlaylist = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = visuals.accentColor, modifier = Modifier.size(18.dp))
                        Text("New", style = MaterialTheme.typography.labelLarge.copy(color = visuals.accentColor))
                    }
                }
            }

            // Clean 2×2 core collection cards
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LibraryTile(
                            title = "Liked Songs",
                            subtitle = "${likedTracks.size} tracks",
                            icon = Icons.Rounded.Favorite,
                            tint = visuals.accentColor,
                            onClick = { viewModel.openSection(LibrarySection.LIKED) },
                            modifier = Modifier.weight(1f),
                        )
                        LibraryTile(
                            title = "Downloads",
                            subtitle = "${downloads.count { it.status == DownloadStatus.COMPLETED }} offline",
                            icon = Icons.Rounded.DownloadDone,
                            tint = NocturneColors.SuccessMint,
                            onClick = { viewModel.openSection(LibrarySection.DOWNLOADS) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LibraryTile(
                            title = "Local Files",
                            subtitle = if (hasStoragePerm) "${localTracks.size} files" else "Tap to scan",
                            icon = Icons.Rounded.FolderOpen,
                            tint = NocturneColors.TextPrimary,
                            onClick = {
                                if (!hasStoragePerm) {
                                    permLauncher.launch(audioPermission)
                                }
                                viewModel.openSection(LibrarySection.LOCAL)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        LibraryTile(
                            title = "Playlists",
                            subtitle = "${playlists.size} custom",
                            icon = Icons.Rounded.LibraryMusic,
                            tint = visuals.accentColor,
                            onClick = { showCreatePlaylist = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Custom Playlists list
            item {
                Text(
                    text = "Custom Playlists",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            if (playlists.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .aquamorphicGlass(
                                shape = NocturneShapes.Card,
                                surfaceAlpha = 0.05f,
                                powerSaveMode = visuals.powerSaveMode,
                            )
                            .clickable { showCreatePlaylist = true }
                            .padding(22.dp),
                    ) {
                        Text(
                            text = "No playlists yet — tap + New to build your first mix.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = NocturneColors.TextSecondary,
                        )
                    }
                }
            } else {
                items(playlists, key = { it.browseId }) { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .aquamorphicGlass(
                                shape = NocturneShapes.SmallCard,
                                surfaceAlpha = 0.06f,
                                powerSaveMode = visuals.powerSaveMode,
                            )
                            .clickable { viewModel.openPlaylist(pl) }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = visuals.accentColor)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.title, style = MaterialTheme.typography.titleMedium)
                            Text(pl.subtitle, style = MaterialTheme.typography.bodyMedium.tabularNums())
                        }
                    }
                }
            }
        } else {
            val sectionTitle = when (activeSection) {
                LibrarySection.LIKED -> "Liked Songs"
                LibrarySection.DOWNLOADS -> "Downloads"
                LibrarySection.LOCAL -> "Local Files"
                LibrarySection.PLAYLIST -> activePlaylist?.title ?: "Playlist"
                LibrarySection.OVERVIEW -> "Library"
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = viewModel::backToOverview) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = NocturneColors.TextPrimary,
                        )
                    }
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (activeSection == LibrarySection.LOCAL) {
                        IconButton(
                            onClick = {
                                if (!hasStoragePerm) permLauncher.launch(audioPermission)
                                else viewModel.scanLocalFiles()
                            },
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = NocturneColors.TextPrimary)
                        }
                    }
                    if (activeSection == LibrarySection.PLAYLIST && activePlaylist != null) {
                        IconButton(onClick = { viewModel.deletePlaylist(activePlaylist!!.browseId) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = NocturneColors.DangerCoral)
                        }
                    }
                }
            }

            when (activeSection) {
                LibrarySection.LIKED -> {
                    if (likedTracks.isNotEmpty()) {
                        item {
                            PlayAllButton(
                                label = "Play Liked (${likedTracks.size})",
                                onClick = { mainViewModel.playQueue(likedTracks, 0) },
                            )
                        }
                        items(likedTracks, key = { "liked_${it.id}" }) { track ->
                            TrackRow(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isLiked = true,
                                isDownloaded = track.id in downloadedIds,
                                onClick = { mainViewModel.playTrack(track, likedTracks) },
                                onToggleLike = { mainViewModel.toggleLike(track) },
                                onDownload = { mainViewModel.enqueueDownload(track) },
                                onPlayNext = { mainViewModel.playNext(track) },
                                onAddToQueue = { mainViewModel.addToQueue(track) },
                                onAddToPlaylist = { mainViewModel.openPlaylistPicker(track) },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    } else {
                        item { EmptyHint("Tap the heart on any song to save it here.") }
                    }
                }

                LibrarySection.DOWNLOADS -> {
                    item {
                        Text(
                            text = "Saved permanently in Music/Nocturne/",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NocturneColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                    if (downloads.isNotEmpty()) {
                        val completedTracks = downloads
                            .filter { it.status == DownloadStatus.COMPLETED }
                            .map { it.track }
                        if (completedTracks.isNotEmpty()) {
                            item {
                                PlayAllButton(
                                    label = "Play Offline (${completedTracks.size})",
                                    onClick = { mainViewModel.playQueue(completedTracks, 0) },
                                )
                            }
                        }
                        items(downloads, key = { "dl_${it.track.id}" }) { item ->
                            Column {
                                val meta = when (item.status) {
                                    DownloadStatus.COMPLETED -> formatBytes(item.fileSizeBytes).ifBlank { "Offline" }
                                    DownloadStatus.DOWNLOADING -> "${item.progress}%"
                                    DownloadStatus.QUEUED -> "Queued"
                                    DownloadStatus.FAILED -> "Retry"
                                }
                                TrackRow(
                                    track = item.track,
                                    isCurrent = playback.currentTrack?.id == item.track.id,
                                    isLiked = item.track.id in likedIds,
                                    isDownloaded = item.status == DownloadStatus.COMPLETED,
                                    trailingMeta = meta,
                                    onClick = {
                                        if (item.status == DownloadStatus.COMPLETED) {
                                            mainViewModel.playTrack(item.track, completedTracks)
                                        } else if (item.status == DownloadStatus.FAILED) {
                                            mainViewModel.enqueueDownload(item.track)
                                        }
                                    },
                                    onToggleLike = { mainViewModel.toggleLike(item.track) },
                                    onDownload = { mainViewModel.enqueueDownload(item.track) },
                                    onPlayNext = { mainViewModel.playNext(item.track) },
                                    onAddToQueue = { mainViewModel.addToQueue(item.track) },
                                    onAddToPlaylist = { mainViewModel.openPlaylistPicker(item.track) },
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                if (item.status == DownloadStatus.DOWNLOADING) {
                                    LinearProgressIndicator(
                                        progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                                        color = visuals.accentColor,
                                        trackColor = NocturneColors.GlassSurfaceMid,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        item { EmptyHint("Download any track to listen offline via Music/Nocturne/.") }
                    }
                }

                LibrarySection.LOCAL -> {
                    when {
                        !hasStoragePerm -> {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        "Allow audio access to play your MP3, FLAC, M4A, and Opus files.",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = NocturneColors.TextSecondary,
                                    )
                                    Button(
                                        onClick = { permLauncher.launch(audioPermission) },
                                        shape = NocturneShapes.Pill,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = visuals.accentColor,
                                            contentColor = NocturneColors.AmoledBlack,
                                        ),
                                    ) {
                                        Text("Grant Access", color = NocturneColors.AmoledBlack)
                                    }
                                }
                            }
                        }

                        isScanning -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = visuals.accentColor, strokeWidth = 2.dp)
                                }
                            }
                        }

                        localTracks.isNotEmpty() -> {
                            item {
                                PlayAllButton(
                                    label = "Play Local (${localTracks.size})",
                                    onClick = { mainViewModel.playQueue(localTracks, 0) },
                                )
                            }
                            items(localTracks, key = { "loc_${it.id}" }) { track ->
                                TrackRow(
                                    track = track,
                                    isCurrent = playback.currentTrack?.id == track.id,
                                    isLiked = track.id in likedIds,
                                    isDownloaded = true,
                                    onClick = { mainViewModel.playTrack(track, localTracks) },
                                    onToggleLike = { mainViewModel.toggleLike(track) },
                                    onDownload = {},
                                    onPlayNext = { mainViewModel.playNext(track) },
                                    onAddToQueue = { mainViewModel.addToQueue(track) },
                                    onAddToPlaylist = { mainViewModel.openPlaylistPicker(track) },
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                        }

                        else -> {
                            item { EmptyHint("No local audio files found on device.") }
                        }
                    }
                }

                LibrarySection.PLAYLIST -> {
                    if (activePlaylistTracks.isNotEmpty()) {
                        item {
                            PlayAllButton(
                                label = "Play Playlist (${activePlaylistTracks.size})",
                                onClick = { mainViewModel.playQueue(activePlaylistTracks, 0) },
                            )
                        }
                        items(activePlaylistTracks, key = { "pltrack_${it.id}" }) { track ->
                            TrackRow(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isLiked = track.id in likedIds,
                                isDownloaded = track.id in downloadedIds,
                                onClick = { mainViewModel.playTrack(track, activePlaylistTracks) },
                                onToggleLike = { mainViewModel.toggleLike(track) },
                                onDownload = { mainViewModel.enqueueDownload(track) },
                                onPlayNext = { mainViewModel.playNext(track) },
                                onAddToQueue = { mainViewModel.addToQueue(track) },
                                onAddToPlaylist = { mainViewModel.openPlaylistPicker(track) },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    } else {
                        item { EmptyHint("Empty playlist — add tracks from Home or Search.") }
                    }
                }

                LibrarySection.OVERVIEW -> Unit
            }
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistSheet(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { name -> mainViewModel.createPlaylist(name) },
        )
    }
}

@Composable
private fun LibraryTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visuals = LocalNocturneVisuals.current
    Column(
        modifier = modifier
            .height(114.dp)
            .aquamorphicGlass(
                shape = NocturneShapes.Card,
                surfaceAlpha = 0.07f,
                tint = tint.takeIf { it != NocturneColors.TextPrimary },
                powerSaveMode = visuals.powerSaveMode,
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium.tabularNums())
        }
    }
}

@Composable
private fun PlayAllButton(label: String, onClick: () -> Unit) {
    val visuals = LocalNocturneVisuals.current
    Button(
        onClick = onClick,
        shape = NocturneShapes.Pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = visuals.accentColor,
            contentColor = NocturneColors.AmoledBlack,
        ),
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .height(44.dp),
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = NocturneColors.AmoledBlack)
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge.copy(color = NocturneColors.AmoledBlack, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = NocturneColors.TextTertiary)
    }
}
