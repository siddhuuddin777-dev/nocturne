package com.shahid.nocturne

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahid.nocturne.theme.NocturneTheme
import com.shahid.nocturne.ui.MainViewModel
import com.shahid.nocturne.ui.NocturneRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* graceful */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handleIncomingIntent(intent)

        setContent {
            val powerManager = remember { getSystemService(PowerManager::class.java) }
            var powerSaveMode by remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }

            DisposableEffect(powerManager) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        powerSaveMode = powerManager?.isPowerSaveMode == true
                    }
                }
                registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
                onDispose { runCatching { unregisterReceiver(receiver) } }
            }

            val ambient by mainViewModel.ambientColor.collectAsStateWithLifecycle()
            val accent by mainViewModel.accentColor.collectAsStateWithLifecycle()

            NocturneTheme(
                ambientColor = ambient,
                accentColor = accent,
                powerSaveMode = powerSaveMode,
            ) {
                NocturneRoot(mainViewModel = mainViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val candidateUrl = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        } ?: return

        val urlMatch = Regex("https?://\\S+").find(candidateUrl)?.value ?: candidateUrl
        if (urlMatch.contains("youtube", ignoreCase = true) ||
            urlMatch.contains("youtu.be", ignoreCase = true) ||
            urlMatch.contains("spotify.com", ignoreCase = true)
        ) {
            mainViewModel.importAndPlayLink(urlMatch)
        }
    }
}
