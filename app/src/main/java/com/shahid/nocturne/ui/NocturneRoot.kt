package com.shahid.nocturne.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.MotionTokens
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.ambientGlowBackdrop
import com.shahid.nocturne.theme.aquamorphicGlass
import com.shahid.nocturne.ui.components.AddToPlaylistSheet
import com.shahid.nocturne.ui.components.FloatingPillDock
import com.shahid.nocturne.ui.components.GlassMiniPlayer
import com.shahid.nocturne.ui.components.NocturneTab
import com.shahid.nocturne.ui.home.HomeScreen
import com.shahid.nocturne.ui.library.LibraryScreen
import com.shahid.nocturne.ui.player.NowPlayingScreen
import com.shahid.nocturne.ui.search.SearchScreen
import com.shahid.nocturne.ui.settings.SettingsSheet
import kotlinx.coroutines.delay

@Composable
fun NocturneRoot(
    mainViewModel: MainViewModel,
) {
    val visuals = LocalNocturneVisuals.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NocturneTab.HOME.route
    val selectedTab = NocturneTab.entries.firstOrNull { it.route == currentRoute } ?: NocturneTab.HOME

    val playback by mainViewModel.playbackState.collectAsStateWithLifecycle()
    val isPlayerExpanded by mainViewModel.isPlayerExpanded.collectAsStateWithLifecycle()
    val lyrics by mainViewModel.lyrics.collectAsStateWithLifecycle()
    val isLoadingLyrics by mainViewModel.isLoadingLyrics.collectAsStateWithLifecycle()
    val likedIds by mainViewModel.likedIds.collectAsStateWithLifecycle()
    val downloadedIds by mainViewModel.downloadedIds.collectAsStateWithLifecycle()
    val playlists by mainViewModel.userPlaylists.collectAsStateWithLifecycle()
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val showSettings by mainViewModel.showSettings.collectAsStateWithLifecycle()
    val playlistPickerTrack by mainViewModel.playlistPickerTrack.collectAsStateWithLifecycle()

    var toastText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        mainViewModel.toastMessage.collect { msg ->
            toastText = msg
            delay(2_600L)
            if (toastText == msg) toastText = null
        }
    }

    LaunchedEffect(playback.errorMessage) {
        playback.errorMessage?.let { err ->
            mainViewModel.emitToast(err)
        }
    }

    BackHandler(enabled = isPlayerExpanded) {
        mainViewModel.collapsePlayer()
    }

    // Subtle background scale when Now Playing sheet expands (ColorOS 17 depth morph)
    val backgroundScale by animateFloatAsState(
        targetValue = if (isPlayerExpanded) 0.94f else 1f,
        animationSpec = MotionTokens.PlayerMorphSpring,
        label = "rootDepthScale",
    )

    val listBottomPadding = if (playback.currentTrack != null) 186.dp else 108.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .ambientGlowBackdrop(
                color = visuals.ambientColor,
                powerSaveMode = visuals.powerSaveMode,
                intensity = 0.42f,
                centerYFraction = 0.08f,
            ),
    ) {
        // Main 3-Tab Shell
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .graphicsLayer {
                    scaleX = backgroundScale
                    scaleY = backgroundScale
                },
        ) {
            NavHost(
                navController = navController,
                startDestination = NocturneTab.HOME.route,
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(NocturneTab.HOME.route) {
                    HomeScreen(mainViewModel = mainViewModel, bottomPadding = listBottomPadding)
                }
                composable(NocturneTab.SEARCH.route) {
                    SearchScreen(mainViewModel = mainViewModel, bottomPadding = listBottomPadding)
                }
                composable(NocturneTab.LIBRARY.route) {
                    LibraryScreen(mainViewModel = mainViewModel, bottomPadding = listBottomPadding)
                }
            }
        }

        // Detached Floating Glass Mini-Player + Pill Bottom Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedVisibility(
                visible = playback.currentTrack != null && !isPlayerExpanded,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                GlassMiniPlayer(
                    playback = playback,
                    onExpand = mainViewModel::expandPlayer,
                    onTogglePlayPause = mainViewModel::togglePlayPause,
                    onSkipNext = mainViewModel::skipNext,
                    onSkipPrevious = mainViewModel::skipPrevious,
                )
            }

            FloatingPillDock(
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }

        // Hero Full-Screen Now Playing overlay
        AnimatedVisibility(
            visible = isPlayerExpanded && playback.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            val current = playback.currentTrack
            if (current != null) {
                NowPlayingScreen(
                    playback = playback,
                    lyrics = lyrics,
                    isLoadingLyrics = isLoadingLyrics,
                    isLiked = current.id in likedIds,
                    isDownloaded = current.id in downloadedIds,
                    onCollapse = mainViewModel::collapsePlayer,
                    onTogglePlayPause = mainViewModel::togglePlayPause,
                    onSkipNext = mainViewModel::skipNext,
                    onSkipPrevious = mainViewModel::skipPrevious,
                    onSeek = mainViewModel::seekTo,
                    onToggleShuffle = mainViewModel::toggleShuffle,
                    onCycleRepeat = mainViewModel::cycleRepeatMode,
                    onToggleLike = mainViewModel::toggleLike,
                    onDownload = mainViewModel::enqueueDownload,
                    onVibeMatch = mainViewModel::startVibeMatch,
                    onSelectPreset = mainViewModel::setAudioPreset,
                    onSelectSleepTimer = mainViewModel::setSleepTimer,
                    onJumpToQueue = mainViewModel::jumpToQueueIndex,
                    onRemoveFromQueue = mainViewModel::removeFromQueue,
                    onClearQueue = mainViewModel::clearQueue,
                )
            }
        }

        // Ultra-clean floating glass status pill toast
        AnimatedVisibility(
            visible = toastText != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .aquamorphicGlass(
                        shape = NocturneShapes.Pill,
                        surfaceAlpha = 0.14f,
                        tint = visuals.accentColor,
                        powerSaveMode = visuals.powerSaveMode,
                    )
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = toastText.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = NocturneColors.TextPrimary,
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            onSponsorBlockChange = mainViewModel::setSponsorBlockEnabled,
            onCrossfadeChange = mainViewModel::setCrossfadeSeconds,
            onAudioOffloadChange = mainViewModel::setAudioOffloadEnabled,
            onAutoPauseBtChange = mainViewModel::setAutoPauseOnBt,
            onStreamQualityChange = mainViewModel::setStreamQuality,
            onDismiss = mainViewModel::closeSettings,
        )
    }

    playlistPickerTrack?.let { target ->
        AddToPlaylistSheet(
            track = target,
            playlists = playlists,
            onDismiss = mainViewModel::closePlaylistPicker,
            onSelectPlaylist = { pl -> mainViewModel.addTrackToPlaylist(pl, target) },
            onCreateNewPlaylist = { name -> mainViewModel.createPlaylist(name, target) },
        )
    }
}
