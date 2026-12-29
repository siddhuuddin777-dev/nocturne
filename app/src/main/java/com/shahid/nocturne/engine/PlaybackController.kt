package com.shahid.nocturne.engine

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.PlaybackUiState
import com.shahid.nocturne.data.model.RepeatModeState
import com.shahid.nocturne.data.model.SleepTimerOption
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.repository.MusicRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MusicRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val pendingActions = mutableListOf<(MediaController) -> Unit>()

    init {
        connect()
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, NocturnePlaybackService::class.java))
        val future = MediaController.Builder(context, token)
            .setListener(object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
                    applySessionExtras(extras)
                }
            })
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    syncFromController(mc)
                    applySessionExtras(mc.sessionExtras)
                    if (mc.mediaItemCount == 0) {
                        restoreLastSession(mc)
                    }
                    pendingActions.forEach { it(mc) }
                    pendingActions.clear()
                    startProgressPolling()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun restoreLastSession(mc: MediaController) {
        scope.launch {
            val saved = repository.loadResumeState() ?: return@launch
            if (mc.mediaItemCount > 0) return@launch
            mc.setMediaItems(saved.queue.map { it.toMediaItem() }, saved.currentIndex, saved.positionMs)
            mc.prepare()
            syncFromController(mc)
        }
    }

    private fun withController(action: (MediaController) -> Unit) {
        val mc = controller
        if (mc != null) {
            action(mc)
        } else {
            pendingActions.add(action)
            connect()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            controller?.let { syncFromController(it) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    errorMessage = "Playback error — trying next or retry",
                    isBuffering = false,
                )
            }
        }
    }

    private fun syncFromController(mc: MediaController) {
        val queue = (0 until mc.mediaItemCount).map { mc.getMediaItemAt(it).toTrack() }
        val index = mc.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val current = queue.getOrNull(index)
        val repeat = when (mc.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
            else -> RepeatModeState.OFF
        }
        val duration = mc.duration.takeIf { it > 0L } ?: current?.durationMs ?: 0L
        _state.update {
            it.copy(
                currentTrack = current,
                queue = queue,
                currentIndex = index,
                isPlaying = mc.isPlaying,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = mc.shuffleModeEnabled,
                repeatMode = repeat,
                errorMessage = if (mc.playerError == null) null else it.errorMessage,
            )
        }
    }

    private fun applySessionExtras(extras: Bundle) {
        val presetName = extras.getString(NocturneSessionCommands.EXTRA_PRESET)
        val preset = presetName?.let { runCatching { AudioPreset.valueOf(it) }.getOrNull() }
        val offload = extras.getBoolean(NocturneSessionCommands.EXTRA_OFFLOAD_ACTIVE, true)
        val timerName = extras.getString(NocturneSessionCommands.EXTRA_TIMER)
        val timer = timerName?.let { runCatching { SleepTimerOption.valueOf(it) }.getOrNull() }
        val remaining = extras.getLong(NocturneSessionCommands.EXTRA_TIMER_REMAINING_MS, 0L)
        val skipNotice = extras.getString(NocturneSessionCommands.EXTRA_SKIP_NOTICE)
        val btName = extras.getString(NocturneSessionCommands.EXTRA_BT_NAME)
        _state.update {
            it.copy(
                audioPreset = preset ?: it.audioPreset,
                offloadActive = offload,
                sleepTimerOption = timer ?: it.sleepTimerOption,
                sleepTimerRemainingMs = remaining,
                sponsorBlockSkipNotice = skipNotice,
                connectedOutputName = btName,
            )
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isPlaying) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                delay(200L)
            }
        }
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        val finalQueue = queue.ifEmpty { listOf(track) }
        val startIndex = finalQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playQueue(finalQueue, startIndex)
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        withController { mc ->
            mc.setMediaItems(tracks.map { it.toMediaItem() }, safeIdx, 0L)
            mc.prepare()
            mc.play()
        }
    }

    fun togglePlayPause() {
        withController { mc ->
            if (mc.isPlaying) {
                mc.pause()
            } else {
                if (mc.playbackState == Player.STATE_IDLE && mc.mediaItemCount > 0) {
                    mc.prepare()
                }
                mc.play()
            }
        }
    }

    fun skipNext() {
        withController { mc ->
            if (mc.hasNextMediaItem()) {
                mc.seekToNextMediaItem()
                mc.play()
            } else if (mc.mediaItemCount > 1) {
                mc.seekTo(0, 0L)
                mc.play()
            }
        }
    }

    fun skipPrevious() {
        withController { mc ->
            if (mc.currentPosition > 3_500L) {
                mc.seekTo(0L)
            } else if (mc.hasPreviousMediaItem()) {
                mc.seekToPreviousMediaItem()
                mc.play()
            } else {
                mc.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        withController { mc ->
            mc.seekTo(positionMs.coerceAtLeast(0L))
            _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
        }
    }

    fun toggleShuffle() {
        withController { mc ->
            mc.shuffleModeEnabled = !mc.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        withController { mc ->
            mc.repeatMode = when (mc.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun addToQueue(track: Track) {
        withController { mc ->
            mc.addMediaItem(track.toMediaItem())
            if (mc.mediaItemCount == 1) {
                mc.prepare()
                mc.play()
            }
        }
    }

    fun playNext(track: Track) {
        withController { mc ->
            val insertIdx = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
            mc.addMediaItem(insertIdx, track.toMediaItem())
            if (mc.mediaItemCount == 1) {
                mc.prepare()
                mc.play()
            }
        }
    }

    fun removeFromQueue(index: Int) {
        withController { mc ->
            if (index in 0 until mc.mediaItemCount) {
                mc.removeMediaItem(index)
            }
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        withController { mc ->
            if (from in 0 until mc.mediaItemCount && to in 0 until mc.mediaItemCount) {
                mc.moveMediaItem(from, to)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        withController { mc ->
            if (index in 0 until mc.mediaItemCount) {
                mc.seekTo(index, 0L)
                mc.play()
            }
        }
    }

    fun clearQueue() {
        withController { mc ->
            mc.clearMediaItems()
        }
    }

    fun setAudioPreset(preset: AudioPreset) {
        withController { mc ->
            val args = Bundle().apply {
                putString(NocturneSessionCommands.EXTRA_PRESET, preset.name)
            }
            mc.sendCustomCommand(
                SessionCommand(NocturneSessionCommands.ACTION_SET_AUDIO_PRESET, Bundle.EMPTY),
                args,
            )
        }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        withController { mc ->
            val args = Bundle().apply {
                putString(NocturneSessionCommands.EXTRA_TIMER, option.name)
            }
            mc.sendCustomCommand(
                SessionCommand(NocturneSessionCommands.ACTION_SET_SLEEP_TIMER, Bundle.EMPTY),
                args,
            )
        }
    }

    fun clearSkipNotice() {
        withController { mc ->
            mc.sendCustomCommand(
                SessionCommand(NocturneSessionCommands.ACTION_CLEAR_SKIP_NOTICE, Bundle.EMPTY),
                Bundle.EMPTY,
            )
        }
    }

    suspend fun startVibeMatch(): Result<Int> {
        val seed = _state.value.currentTrack ?: return Result.failure(IllegalStateException("Play a track first."))
        val matches = repository.getVibeMatchQueue(seed)
        if (matches.isEmpty()) {
            return Result.failure(IllegalStateException("Couldn't find matching tracks right now."))
        }
        val existingIds = _state.value.queue.map { it.id }.toSet()
        val uniqueNew = matches.filterNot { it.id in existingIds }
        val toAdd = uniqueNew.ifEmpty { matches }.take(20)
        withController { mc ->
            mc.addMediaItems(toAdd.map { it.toMediaItem() })
        }
        return Result.success(toAdd.size)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }
}
