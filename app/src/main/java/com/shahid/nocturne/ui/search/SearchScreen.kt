package com.shahid.nocturne.ui.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.shahid.nocturne.data.model.SearchFilter
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.aquamorphicGlass
import com.shahid.nocturne.ui.MainViewModel
import com.shahid.nocturne.ui.components.TrackRow

@Composable
fun SearchScreen(
    mainViewModel: MainViewModel,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val visuals = LocalNocturneVisuals.current
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val collectionTitle by viewModel.collectionTitle.collectAsStateWithLifecycle()
    val collectionTracks by viewModel.collectionTracks.collectAsStateWithLifecycle()
    val isLoadingCollection by viewModel.isLoadingCollection.collectAsStateWithLifecycle()

    val playback by mainViewModel.playbackState.collectAsStateWithLifecycle()
    val likedIds by mainViewModel.likedIds.collectAsStateWithLifecycle()
    val downloadedIds by mainViewModel.downloadedIds.collectAsStateWithLifecycle()

    var linkInput by remember { mutableStateOf("") }

    val quickSuggestions = remember {
        listOf("Arijit Singh", "Coke Studio", "Anuv Jain", "Atif Aslam", "Slowed Reverb", "Weeknd")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 18.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Search",
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        // Instant Search Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(52.dp)
                    .aquamorphicGlass(
                        shape = NocturneShapes.Pill,
                        surfaceAlpha = 0.085f,
                        powerSaveMode = visuals.powerSaveMode,
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = NocturneColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Songs, artists, Bollywood, indie...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = NocturneColors.TextTertiary,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = viewModel::onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = NocturneColors.TextPrimary),
                        cursorBrush = SolidColor(visuals.accentColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = viewModel::clearQuery, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.Clear,
                            contentDescription = "Clear",
                            tint = NocturneColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Quick "Play / Import Link" bar for YouTube Music or Spotify URLs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .aquamorphicGlass(
                        shape = NocturneShapes.Card,
                        surfaceAlpha = 0.06f,
                        tint = visuals.accentColor,
                        powerSaveMode = visuals.powerSaveMode,
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = visuals.accentColor,
                    modifier = Modifier.size(20.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (linkInput.isEmpty()) {
                        Text(
                            text = "Play / Import YouTube or Spotify link",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NocturneColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = linkInput,
                        onValueChange = { linkInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = NocturneColors.TextPrimary),
                        cursorBrush = SolidColor(visuals.accentColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                if (linkInput.isNotBlank()) {
                                    mainViewModel.importAndPlayLink(linkInput.trim())
                                    linkInput = ""
                                }
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (linkInput.isNotBlank()) {
                    Button(
                        onClick = {
                            mainViewModel.importAndPlayLink(linkInput.trim())
                            linkInput = ""
                        },
                        shape = NocturneShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = visuals.accentColor,
                            contentColor = NocturneColors.AmoledBlack,
                        ),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Text("Play", style = MaterialTheme.typography.labelLarge.copy(color = NocturneColors.AmoledBlack))
                    }
                }
            }
        }

        // Filter chips: All · Songs · Artists · Albums · Playlists
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SearchFilter.entries, key = { it.name }) { chip ->
                    val selected = chip == filter
                    Box(
                        modifier = Modifier
                            .aquamorphicGlass(
                                shape = NocturneShapes.Pill,
                                surfaceAlpha = if (selected) 0.16f else 0.055f,
                                tint = if (selected) visuals.accentColor else null,
                                powerSaveMode = visuals.powerSaveMode,
                            )
                            .clickable { viewModel.selectFilter(chip) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (selected) visuals.accentColor else NocturneColors.TextPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        )
                    }
                }
            }
        }

        if (isSearching) {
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
        } else if (query.isBlank()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Explore",
                        style = MaterialTheme.typography.titleLarge,
                        color = NocturneColors.TextSecondary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickSuggestions) { term ->
                            Box(
                                modifier = Modifier
                                    .aquamorphicGlass(
                                        shape = NocturneShapes.Pill,
                                        surfaceAlpha = 0.06f,
                                        powerSaveMode = visuals.powerSaveMode,
                                    )
                                    .clickable { viewModel.onQueryChange(term) }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                Text(term, style = MaterialTheme.typography.bodyMedium.copy(color = NocturneColors.TextPrimary))
                            }
                        }
                    }
                }
            }
        } else {
            // Songs
            if (results.songs.isNotEmpty()) {
                item {
                    Text(
                        text = "Songs",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                items(results.songs, key = { "song_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playback.currentTrack?.id == track.id,
                        isLiked = track.id in likedIds,
                        isDownloaded = track.id in downloadedIds,
                        onClick = { mainViewModel.playTrack(track, results.songs) },
                        onToggleLike = { mainViewModel.toggleLike(track) },
                        onDownload = { mainViewModel.enqueueDownload(track) },
                        onPlayNext = { mainViewModel.playNext(track) },
                        onAddToQueue = { mainViewModel.addToQueue(track) },
                        onAddToPlaylist = { mainViewModel.openPlaylistPicker(track) },
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }

            // Artists
            if (results.artists.isNotEmpty()) {
                item {
                    Text(
                        text = "Artists",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                items(results.artists, key = { "artist_${it.browseId}" }) { artist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.onQueryChange(artist.name) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(NocturneColors.GlassSurfaceMid),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!artist.artworkUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = artist.artworkUrl,
                                    contentDescription = artist.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            } else {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = NocturneColors.TextTertiary)
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(artist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                artist.subtitle.ifBlank { "Artist" },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Albums
            if (results.albums.isNotEmpty()) {
                item {
                    Text(
                        text = "Albums",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                items(results.albums, key = { "album_${it.browseId}" }) { album ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.openCollection(album.browseId, album.title, album.artist) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NocturneColors.GlassSurfaceMid),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!album.artworkUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = album.artworkUrl,
                                    contentDescription = album.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            } else {
                                Icon(Icons.Rounded.Album, contentDescription = null, tint = NocturneColors.TextTertiary)
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(album.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(album.artist, album.year).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Playlists
            if (results.playlists.isNotEmpty()) {
                item {
                    Text(
                        text = "Playlists",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                items(results.playlists, key = { "pl_${it.browseId}" }) { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.openCollection(pl.browseId, pl.title) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NocturneColors.GlassSurfaceMid),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!pl.artworkUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = pl.artworkUrl,
                                    contentDescription = pl.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                            } else {
                                Icon(Icons.Rounded.PlaylistPlay, contentDescription = null, tint = NocturneColors.TextTertiary)
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pl.subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        }
                    }
                }
            }

            if (results.songs.isEmpty() && results.artists.isEmpty() &&
                results.albums.isEmpty() && results.playlists.isEmpty()
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("No matches found", color = NocturneColors.TextTertiary)
                    }
                }
            }
        }
    }

    // Album / Playlist tracks sheet
    val openTitle = collectionTitle
    if (openTitle != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::closeCollection,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = NocturneShapes.Sheet,
            containerColor = NocturneColors.GlassSheetBackdrop,
            contentColor = NocturneColors.TextPrimary,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = openTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (collectionTracks.isNotEmpty()) {
                        Button(
                            onClick = {
                                mainViewModel.playQueue(collectionTracks, 0)
                                viewModel.closeCollection()
                            },
                            shape = NocturneShapes.Pill,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = visuals.accentColor,
                                contentColor = NocturneColors.AmoledBlack,
                            ),
                        ) {
                            Text("Play All", style = MaterialTheme.typography.labelLarge.copy(color = NocturneColors.AmoledBlack))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isLoadingCollection) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = visuals.accentColor, strokeWidth = 2.dp)
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 8.dp)) {
                        items(collectionTracks, key = { "col_${it.id}" }) { track ->
                            TrackRow(
                                track = track,
                                isCurrent = playback.currentTrack?.id == track.id,
                                isLiked = track.id in likedIds,
                                isDownloaded = track.id in downloadedIds,
                                onClick = {
                                    mainViewModel.playTrack(track, collectionTracks)
                                    viewModel.closeCollection()
                                },
                                onToggleLike = { mainViewModel.toggleLike(track) },
                                onDownload = { mainViewModel.enqueueDownload(track) },
                                onPlayNext = { mainViewModel.playNext(track) },
                                onAddToQueue = { mainViewModel.addToQueue(track) },
                                onAddToPlaylist = { mainViewModel.openPlaylistPicker(track) },
                            )
                        }
                    }
                }
            }
        }
    }
}
