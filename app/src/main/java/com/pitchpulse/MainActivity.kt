package com.pitchpulse

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pitchpulse.data.local.AppSettings
import com.pitchpulse.domain.model.AppThemeMode
import com.pitchpulse.notifications.LiveMatchNotificationManager
import com.pitchpulse.ui.navigation.PitchPulseNavHost
import com.pitchpulse.ui.theme.AccentPreset
import com.pitchpulse.ui.theme.PitchPulseTheme

class MainActivity : ComponentActivity() {
    private var pendingMatchId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        pendingMatchId = intent?.getStringExtra(LiveMatchNotificationManager.EXTRA_OPEN_MATCH_ID)
        val container = (application as PitchPulseApp).container

        setContent {
            val settings by container.settings.settingsFlow.collectAsState(initial = AppSettings())
            val accentPreset = AccentPreset.fromKey(settings.accentThemeKey)
            val useDark = when (settings.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            LaunchedEffect(useDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (useDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
            }
            PitchPulseTheme(
                themeMode = settings.themeMode,
                accentPreset = accentPreset,
            ) {
                PitchPulseNavHost(
                    repository = container.repository,
                    deepLinkMatchId = pendingMatchId,
                    onConsumeDeepLink = { pendingMatchId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(LiveMatchNotificationManager.EXTRA_OPEN_MATCH_ID)?.let { matchId ->
            pendingMatchId = matchId
        }
    }
}
