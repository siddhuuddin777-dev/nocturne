package com.shahid.nocturne.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahid.nocturne.BuildConfig
import com.shahid.nocturne.data.local.NocturneSettings
import com.shahid.nocturne.data.model.StreamQuality
import com.shahid.nocturne.theme.LocalNocturneVisuals
import com.shahid.nocturne.theme.NocturneColors
import com.shahid.nocturne.theme.NocturneShapes
import com.shahid.nocturne.theme.aquamorphicGlass
import com.shahid.nocturne.theme.tabularNums
import kotlin.math.roundToInt

@Composable
fun SettingsSheet(
    settings: NocturneSettings,
    onSponsorBlockChange: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onAudioOffloadChange: (Boolean) -> Unit,
    onAutoPauseBtChange: (Boolean) -> Unit,
    onStreamQualityChange: (StreamQuality) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)

            ToggleRow(
                title = "SponsorBlock Auto-Skip",
                subtitle = "Skip non-music intros, outros, and talking segments",
                checked = settings.sponsorBlockEnabled,
                onCheckedChange = onSponsorBlockChange,
            )

            ToggleRow(
                title = "Audio Offload",
                subtitle = "Snapdragon low-power playback when using Pure preset",
                checked = settings.audioOffloadEnabled,
                onCheckedChange = onAudioOffloadChange,
            )

            ToggleRow(
                title = "Auto-Pause on BT Disconnect",
                subtitle = "Stops immediately if GOBOULT Z60 earbuds disconnect",
                checked = settings.autoPauseOnBluetoothDisconnect,
                onCheckedChange = onAutoPauseBtChange,
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Crossfade", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (settings.crossfadeSeconds == 0) "Off (Gapless)" else "${settings.crossfadeSeconds}s",
                        style = MaterialTheme.typography.bodyMedium.tabularNums(),
                        color = visuals.accentColor,
                    )
                }
                Slider(
                    value = settings.crossfadeSeconds.toFloat(),
                    onValueChange = { onCrossfadeChange(it.roundToInt()) },
                    valueRange = 0f..8f,
                    steps = 7,
                    colors = SliderDefaults.colors(
                        thumbColor = visuals.accentColor,
                        activeTrackColor = visuals.accentColor,
                    ),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stream Quality", style = MaterialTheme.typography.titleMedium)
                StreamQuality.entries.forEach { q ->
                    val selected = q == settings.streamQuality
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aquamorphicGlass(
                                shape = NocturneShapes.SmallCard,
                                surfaceAlpha = if (selected) 0.12f else 0.05f,
                                tint = if (selected) visuals.accentColor else null,
                                powerSaveMode = visuals.powerSaveMode,
                            )
                            .clickable { onStreamQualityChange(q) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = q.label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (selected) visuals.accentColor else NocturneColors.TextPrimary,
                            ),
                        )
                    }
                }
            }

            HorizontalDivider(color = NocturneColors.SpecularMid)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Nocturne v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = if (visuals.powerSaveMode) "AMOLED Flat (Battery Saver)" else "120Hz Glass Active",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (visuals.powerSaveMode) NocturneColors.SuccessMint else NocturneColors.TextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val visuals = LocalNocturneVisuals.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NocturneColors.AmoledBlack,
                checkedTrackColor = visuals.accentColor,
            ),
        )
    }
}
