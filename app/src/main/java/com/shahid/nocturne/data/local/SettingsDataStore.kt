package com.shahid.nocturne.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shahid.nocturne.data.model.AudioPreset
import com.shahid.nocturne.data.model.StreamQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nocturne_settings")

data class NocturneSettings(
    val sponsorBlockEnabled: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val audioPreset: AudioPreset = AudioPreset.PURE,
    val audioOffloadEnabled: Boolean = true,
    val streamQuality: StreamQuality = StreamQuality.AUTO,
    val autoPauseOnBluetoothDisconnect: Boolean = true,
)

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val SPONSOR_BLOCK = booleanPreferencesKey("sponsor_block_enabled")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_seconds")
        val AUDIO_PRESET = stringPreferencesKey("audio_preset")
        val AUDIO_OFFLOAD = booleanPreferencesKey("audio_offload_enabled")
        val STREAM_QUALITY = stringPreferencesKey("stream_quality")
        val AUTO_PAUSE_BT = booleanPreferencesKey("auto_pause_bt_disconnect")
    }

    val settingsFlow: Flow<NocturneSettings> = context.settingsDataStore.data.map { prefs ->
        NocturneSettings(
            sponsorBlockEnabled = prefs[Keys.SPONSOR_BLOCK] ?: true,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SEC] ?: 0).coerceIn(0, 8),
            audioPreset = prefs[Keys.AUDIO_PRESET]?.let { name ->
                runCatching { AudioPreset.valueOf(name) }.getOrNull()
            } ?: AudioPreset.PURE,
            audioOffloadEnabled = prefs[Keys.AUDIO_OFFLOAD] ?: true,
            streamQuality = prefs[Keys.STREAM_QUALITY]?.let { name ->
                runCatching { StreamQuality.valueOf(name) }.getOrNull()
            } ?: StreamQuality.AUTO,
            autoPauseOnBluetoothDisconnect = prefs[Keys.AUTO_PAUSE_BT] ?: true,
        )
    }

    suspend fun setSponsorBlockEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SPONSOR_BLOCK] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.CROSSFADE_SEC] = seconds.coerceIn(0, 8) }
    }

    suspend fun setAudioPreset(preset: AudioPreset) {
        context.settingsDataStore.edit { it[Keys.AUDIO_PRESET] = preset.name }
    }

    suspend fun setAudioOffloadEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUDIO_OFFLOAD] = enabled }
    }

    suspend fun setStreamQuality(quality: StreamQuality) {
        context.settingsDataStore.edit { it[Keys.STREAM_QUALITY] = quality.name }
    }

    suspend fun setAutoPauseOnBluetoothDisconnect(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_PAUSE_BT] = enabled }
    }
}
