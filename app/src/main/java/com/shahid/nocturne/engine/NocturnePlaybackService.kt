package com.shahid.nocturne.engine

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.shahid.nocturne.MainActivity
import com.shahid.nocturne.data.local.NocturneSettings
import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.SleepTimerOption
import com.shahid.nocturne.data.model.SponsorSegment
import com.shahid.nocturne.data.model.StreamInfo
import com.shahid.nocturne.data.model.Track
import com.shahid.nocturne.data.model.TrackSource
import com.shahid.nocturne.data.remote.SponsorBlockLogic
import com.shahid.nocturne.data.repository.MusicRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

object NocturneSessionCommands {
    const val ACTION_SET_AUDIO_PRESET = "com.shahid.nocturne.SET_AUDIO_PRESET"
    const val ACTION_SET_SLEEP_TIMER = "com.shahid.nocturne.SET_SLEEP_TIMER"
    const val ACTION_CLEAR_SKIP_NOTICE = "com.shahid.nocturne.CLEAR_SKIP_NOTICE"
    const val EXTRA_PRESET = "preset"
    const val EXTRA_TIMER = "timer"
    const val EXTRA_OFFLOAD_ACTIVE = "offload_active"
    const val EXTRA_TIMER_REMAINING_MS = "timer_remaining_ms"
    const val EXTRA_SKIP_NOTICE = "skip_notice"
    const val EXTRA_BT_NAME = "bt_name"
    const val ACTION_RUNTIME_STATE = "com.shahid.nocturne.RUNTIME_STATE"
}

@AndroidEntryPoint
class NocturnePlaybackService : MediaSessionService() {

    @Inject lateinit var repository: MusicRepository
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var audioEffectProcessor: AudioEffectProcessor

    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private lateinit var audioManager: AudioManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var currentSettings = NocturneSettings()
    private var activeSleepTimer: SleepTimerOption = SleepTimerOption.OFF
    private var sleepTimerDeadlineMs: Long = 0L
    private var activeSponsorSegments: List<SponsorSegment> = emptyList()
    private val skippedSegmentUuids = mutableSetOf<String>()
    private var activeVideoIdForSponsor: String? = null
    private var lastSkipNotice: String? = null
    private var skipNoticeClearAtMs: Long = 0L
    private var connectedBtName: String? = null
    private var offloadCurrentlyActive: Boolean = true
    private var crossfadeAppliedForTrackId: String? = null

    private data class CachedStream(val info: StreamInfo, val cachedAtMs: Long)
    private val streamCache = ConcurrentHashMap<String, CachedStream>()
    private val trackLookup = ConcurrentHashMap<String, Track>()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY &&
                currentSettings.autoPauseOnBluetoothDisconnect
            ) {
                if (::player.isInitialized && player.isPlaying) {
                    player.pause()
                }
                refreshConnectedBluetoothDevice()
                broadcastRuntimeExtras()
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshConnectedBluetoothDevice()
            broadcastRuntimeExtras()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            val hadBtRemoved = removedDevices?.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
            } == true
            refreshConnectedBluetoothDevice()
            if (hadBtRemoved && currentSettings.autoPauseOnBluetoothDisconnect && ::player.isInitialized && player.isPlaying) {
                player.pause()
            }
            broadcastRuntimeExtras()
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        refreshConnectedBluetoothDevice()
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))

        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
        val defaultFactory = DefaultDataSource.Factory(this, httpFactory)
        val resolvingFactory = ResolvingDataSource.Factory(defaultFactory) { dataSpec ->
            resolveMediaDataSpec(dataSpec)
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 90_000, 1_500, 3_000)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setLoadControl(loadControl)
            .build()

        player.addListener(playerListener)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(sessionCallback)
            .build()

        observeSettings()
        startMonitorLoop()
    }

    private fun resolveMediaDataSpec(dataSpec: DataSpec): DataSpec {
        val uri = dataSpec.uri
        if (uri.scheme != "nocturne") return dataSpec
        val trackId = uri.lastPathSegment ?: return dataSpec

        val cached = streamCache[trackId]
        val now = System.currentTimeMillis()
        val info = if (cached != null && now - cached.cachedAtMs < 10 * 60 * 1000L) {
            cached.info
        } else {
            val resolved = runBlocking {
                val track = trackLookup[trackId] ?: Track(
                    id = trackId,
                    title = "",
                    artist = "",
                    videoId = trackId,
                    source = TrackSource.YOUTUBE_MUSIC,
                )
                repository.resolveStreamInfo(track)
            }
            if (resolved != null) {
                streamCache[trackId] = CachedStream(resolved, now)
            }
            resolved
        } ?: throw java.io.IOException("Could not resolve audio stream for track $trackId")

        val headers = buildMap {
            putAll(dataSpec.httpRequestHeaders)
            info.userAgent?.let { put("User-Agent", it) }
        }
        return dataSpec.buildUpon()
            .setUri(Uri.parse(info.url))
            .setHttpRequestHeaders(headers)
            .build()
    }

    private fun observeSettings() {
        serviceScope.launch {
            repository.settingsFlow.collect { settings ->
                currentSettings = settings
                applyOffloadAndEffects()
                if (!settings.sponsorBlockEnabled) {
                    activeSponsorSegments = emptyList()
                } else {
                    loadSponsorSegmentsForCurrent()
                }
                broadcastRuntimeExtras()
            }
        }
    }

    private fun applyOffloadAndEffects() {
        if (!::player.isInitialized) return
        val shouldOffload = AudioOffloadPolicy.shouldEnableOffload(
            userOffloadPreference = currentSettings.audioOffloadEnabled,
            preset = currentSettings.audioPreset,
            crossfadeSeconds = currentSettings.crossfadeSeconds,
        )
        offloadCurrentlyActive = shouldOffload

        val offloadPrefs = if (shouldOffload) {
            AudioOffloadPreferences.Builder()
                .setAudioOffloadMode(AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED)
                .setIsGaplessSupportRequired(false)
                .setIsSpeedChangeSupportRequired(false)
                .build()
        } else {
            AudioOffloadPreferences.Builder()
                .setAudioOffloadMode(AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED)
                .build()
        }
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setAudioOffloadPreferences(offloadPrefs)
            .build()

        audioEffectProcessor.attach(player.audioSessionId, currentSettings.audioPreset)
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioEffectProcessor.attach(audioSessionId, currentSettings.audioPreset)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            crossfadeAppliedForTrackId = null
            skippedSegmentUuids.clear()
            // Restore full volume on natural transition unless sleep timer is fading out
            if (activeSleepTimer != SleepTimerOption.END_OF_TRACK && sleepTimerDeadlineMs == 0L) {
                player.volume = 1f
            } else if (activeSleepTimer == SleepTimerOption.END_OF_TRACK &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                player.pause()
                clearSleepTimer()
                player.volume = 1f
            }

            if (mediaItem != null) {
                val track = mediaItem.toTrack()
                trackLookup[track.id] = track
                serviceScope.launch {
                    repository.recordPlay(track)
                    persistResumeState()
                }
                loadSponsorSegmentsForCurrent()
            }
            broadcastRuntimeExtras()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                serviceScope.launch { persistResumeState() }
            }
            broadcastRuntimeExtras()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && activeSleepTimer == SleepTimerOption.END_OF_TRACK) {
                clearSleepTimer()
                player.volume = 1f
            }
            if (playbackState == Player.STATE_READY) {
                applyOffloadAndEffects()
            }
            broadcastRuntimeExtras()
        }
    }

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(NocturneSessionCommands.ACTION_SET_AUDIO_PRESET, Bundle.EMPTY))
                .add(SessionCommand(NocturneSessionCommands.ACTION_SET_SLEEP_TIMER, Bundle.EMPTY))
                .add(SessionCommand(NocturneSessionCommands.ACTION_CLEAR_SKIP_NOTICE, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                NocturneSessionCommands.ACTION_SET_AUDIO_PRESET -> {
                    val presetName = args.getString(NocturneSessionCommands.EXTRA_PRESET)
                    val preset = presetName?.let { runCatching { AudioPreset.valueOf(it) }.getOrNull() }
                        ?: AudioPreset.PURE
                    serviceScope.launch { repository.setAudioPreset(preset) }
                }

                NocturneSessionCommands.ACTION_SET_SLEEP_TIMER -> {
                    val timerName = args.getString(NocturneSessionCommands.EXTRA_TIMER)
                    val timer = timerName?.let { runCatching { SleepTimerOption.valueOf(it) }.getOrNull() }
                        ?: SleepTimerOption.OFF
                    setSleepTimer(timer)
                }

                NocturneSessionCommands.ACTION_CLEAR_SKIP_NOTICE -> {
                    lastSkipNotice = null
                    broadcastRuntimeExtras()
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private fun setSleepTimer(option: SleepTimerOption) {
        activeSleepTimer = option
        sleepTimerDeadlineMs = when {
            option == SleepTimerOption.OFF -> {
                player.volume = 1f
                0L
            }
            option == SleepTimerOption.END_OF_TRACK -> 0L
            option.durationMinutes != null && option.durationMinutes > 0 -> {
                System.currentTimeMillis() + option.durationMinutes * 60_000L
            }
            else -> 0L
        }
        broadcastRuntimeExtras()
    }

    private fun clearSleepTimer() {
        activeSleepTimer = SleepTimerOption.OFF
        sleepTimerDeadlineMs = 0L
    }

    private fun loadSponsorSegmentsForCurrent() {
        if (!currentSettings.sponsorBlockEnabled) {
            activeSponsorSegments = emptyList()
            return
        }
        val item = player.currentMediaItem ?: return
        val videoId = item.mediaMetadata.extras?.getString("videoId")
            ?: item.mediaId.takeIf { !it.startsWith("local_") }
        if (videoId.isNullOrBlank()) {
            activeSponsorSegments = emptyList()
            activeVideoIdForSponsor = null
            return
        }
        if (activeVideoIdForSponsor == videoId) return
        activeVideoIdForSponsor = videoId
        activeSponsorSegments = emptyList()
        serviceScope.launch {
            val segments = repository.getSponsorSegments(videoId)
            if (activeVideoIdForSponsor == videoId) {
                activeSponsorSegments = segments
            }
        }
    }

    private fun startMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                delay(400L)
                if (!::player.isInitialized) continue

                val now = System.currentTimeMillis()
                if (lastSkipNotice != null && now > skipNoticeClearAtMs) {
                    lastSkipNotice = null
                    broadcastRuntimeExtras()
                }

                // 1. Sleep timer countdown + smooth 30s volume fade-out
                if (activeSleepTimer != SleepTimerOption.OFF && activeSleepTimer != SleepTimerOption.END_OF_TRACK && sleepTimerDeadlineMs > 0L) {
                    val remaining = sleepTimerDeadlineMs - now
                    if (remaining <= 0L) {
                        player.pause()
                        clearSleepTimer()
                        player.volume = 1f
                    } else {
                        player.volume = SleepTimerMath.fadeOutVolume(remaining)
                    }
                    broadcastRuntimeExtras()
                } else if (activeSleepTimer == SleepTimerOption.END_OF_TRACK && player.isPlaying) {
                    val remaining = (player.duration - player.currentPosition).coerceAtLeast(0L)
                    if (player.duration > 0L && remaining <= SleepTimerMath.FADE_WINDOW_MS) {
                        player.volume = SleepTimerMath.fadeOutVolume(remaining)
                    }
                }

                // 2. Smooth crossfade volume ramp when configured
                val cfSec = currentSettings.crossfadeSeconds
                if (cfSec > 0 && player.isPlaying && player.hasNextMediaItem() && activeSleepTimer == SleepTimerOption.OFF) {
                    val dur = player.duration
                    val pos = player.currentPosition
                    val cfMs = cfSec * 1000L
                    if (dur > cfMs * 2 && dur - pos <= cfMs) {
                        val ratio = ((dur - pos).toFloat() / cfMs.toFloat()).coerceIn(0.05f, 1f)
                        player.volume = ratio
                        val curId = player.currentMediaItem?.mediaId
                        if (dur - pos <= 350L && crossfadeAppliedForTrackId != curId) {
                            crossfadeAppliedForTrackId = curId
                            player.seekToNextMediaItem()
                        }
                    } else if (pos < cfMs && player.volume < 1f) {
                        player.volume = (pos.toFloat() / cfMs.toFloat()).coerceIn(0.2f, 1f)
                    }
                }

                // 3. SponsorBlock auto-skip
                if (currentSettings.sponsorBlockEnabled && player.isPlaying && activeSponsorSegments.isNotEmpty()) {
                    val target = SponsorBlockLogic.findSkipTarget(
                        segments = activeSponsorSegments,
                        positionMs = player.currentPosition,
                        durationMs = player.duration.coerceAtLeast(0L),
                        alreadySkippedUuids = skippedSegmentUuids,
                    )
                    if (target != null) {
                        skippedSegmentUuids.add(target.uuid)
                        val seekDest = target.endMs.coerceAtMost((player.duration - 250L).coerceAtLeast(0L))
                        player.seekTo(seekDest)
                        lastSkipNotice = "Skipped ${SponsorBlockLogic.readableCategory(target.category)}"
                        skipNoticeClearAtMs = now + 3_000L
                        broadcastRuntimeExtras()
                    }
                }
            }
        }
    }

    private fun refreshConnectedBluetoothDevice() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val bt = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        connectedBtName = bt?.productName?.toString()?.takeIf { it.isNotBlank() }
    }

    private fun broadcastRuntimeExtras() {
        val session = mediaSession ?: return
        val remaining = when {
            activeSleepTimer == SleepTimerOption.END_OF_TRACK && player.duration > 0L ->
                (player.duration - player.currentPosition).coerceAtLeast(0L)
            sleepTimerDeadlineMs > 0L ->
                (sleepTimerDeadlineMs - System.currentTimeMillis()).coerceAtLeast(0L)
            else -> 0L
        }
        val extras = Bundle().apply {
            putString(NocturneSessionCommands.EXTRA_PRESET, currentSettings.audioPreset.name)
            putBoolean(NocturneSessionCommands.EXTRA_OFFLOAD_ACTIVE, offloadCurrentlyActive)
            putString(NocturneSessionCommands.EXTRA_TIMER, activeSleepTimer.name)
            putLong(NocturneSessionCommands.EXTRA_TIMER_REMAINING_MS, remaining)
            putString(NocturneSessionCommands.EXTRA_SKIP_NOTICE, lastSkipNotice)
            putString(NocturneSessionCommands.EXTRA_BT_NAME, connectedBtName)
        }
        session.setSessionExtras(extras)
    }

    private suspend fun persistResumeState() {
        if (!::player.isInitialized || player.mediaItemCount == 0) return
        val queue = (0 until player.mediaItemCount).mapNotNull { idx ->
            player.getMediaItemAt(idx).toTrack()
        }
        val currentIdx = player.currentMediaItemIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
        val currentTrack = queue.getOrNull(currentIdx) ?: return
        repository.saveResumeState(currentTrack, queue, currentIdx, player.currentPosition)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        runCatching { unregisterReceiver(noisyReceiver) }
        runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
        audioEffectProcessor.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}

fun Track.toMediaItem(): MediaItem {
    val uri = if (isLocalOrDownloaded && !streamUri.isNullOrBlank()) {
        Uri.parse(streamUri)
    } else {
        Uri.parse("nocturne://track/$id")
    }
    val extras = Bundle().apply {
        putString("videoId", videoId)
        putString("source", source.name)
        putLong("durationMs", durationMs)
        putString("mimeType", mimeType)
        putString("streamUri", streamUri)
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUrl?.let { Uri.parse(it) })
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setMediaMetadata(metadata)
        .build()
}

fun MediaItem.toTrack(): Track {
    val meta = mediaMetadata
    val extras = meta.extras
    val srcName = extras?.getString("source") ?: TrackSource.YOUTUBE_MUSIC.name
    val source = runCatching { TrackSource.valueOf(srcName) }.getOrDefault(TrackSource.YOUTUBE_MUSIC)
    return Track(
        id = mediaId,
        title = meta.title?.toString().orEmpty(),
        artist = meta.artist?.toString().orEmpty(),
        album = meta.albumTitle?.toString().orEmpty(),
        durationMs = extras?.getLong("durationMs") ?: 0L,
        artworkUrl = meta.artworkUri?.toString(),
        streamUri = extras?.getString("streamUri"),
        source = source,
        videoId = extras?.getString("videoId"),
        mimeType = extras?.getString("mimeType"),
    )
}
