package com.pitchpulse.ui.screens.settings

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitchpulse.data.local.AppSettings
import com.pitchpulse.data.repository.ConnectionTestResult
import com.pitchpulse.data.repository.FootballRepository
import com.pitchpulse.domain.model.AppThemeMode
import com.pitchpulse.domain.model.DataSourceMode
import com.pitchpulse.domain.model.LeagueRegistry
import com.pitchpulse.notifications.LiveMatchNotificationManager
import com.pitchpulse.ui.components.GlassCard
import com.pitchpulse.ui.components.GlassFloatingTopBar
import com.pitchpulse.ui.components.InfoBanner
import com.pitchpulse.ui.components.LocalChromeHazeState
import com.pitchpulse.ui.theme.AccentPreset
import com.pitchpulse.widgets.refreshPitchPulseWidgets
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Immutable
data class SettingsActionState(
    val isTesting: Boolean = false,
    val testResult: ConnectionTestResult? = null,
    val statusMessage: String? = null,
    val liveUpdateStatus: String? = null,
)

class SettingsViewModel(private val repository: FootballRepository) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _actions = MutableStateFlow(SettingsActionState())
    val actions: StateFlow<SettingsActionState> = _actions.asStateFlow()

    fun currentApiKey(): String = repository.settings.getApiKey()

    fun setDataMode(mode: DataSourceMode) {
        viewModelScope.launch { repository.settings.setDataSourceMode(mode) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.settings.setThemeMode(mode) }
    }

    fun setAccentTheme(context: Context, key: String) {
        viewModelScope.launch {
            repository.settings.setAccentTheme(key)
            refreshPitchPulseWidgets(context)
        }
    }

    fun saveWallpaperFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val dest = File(context.filesDir, "custom_wallpaper.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    dest.takeIf { it.exists() && it.length() > 0L }?.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                repository.settings.setWallpaperPath(savedPath)
                _actions.update { it.copy(statusMessage = "Custom wallpaper saved.") }
            } else {
                _actions.update { it.copy(statusMessage = "Couldn't load the selected image.") }
            }
        }
    }

    fun clearWallpaper(context: Context) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { File(context.filesDir, "custom_wallpaper.jpg").delete() }
            }
            repository.settings.setWallpaperPath(null)
            _actions.update { it.copy(statusMessage = "Wallpaper reset to default ambient glow.") }
        }
    }

    fun setWallpaperScrim(alpha: Float) {
        viewModelScope.launch { repository.settings.setWallpaperScrimAlpha(alpha) }
    }

    fun setLiveUpdateStatus(message: String) {
        _actions.update { it.copy(liveUpdateStatus = message) }
    }

    fun setNotifyAllLiveMatches(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setNotifyAllLiveMatches(enabled) }
    }

    fun toggleClubNotification(clubId: String) {
        viewModelScope.launch { repository.settings.toggleClubNotification(clubId) }
    }

    fun setRegionCode(code: String) {
        viewModelScope.launch {
            repository.settings.setRegionCode(code)
            _actions.update {
                it.copy(statusMessage = "Region set to ${com.pitchpulse.data.local.RegionDetector.labelForCode(code)}.")
            }
        }
    }

    fun detectRegion(context: Context) {
        viewModelScope.launch {
            val code = com.pitchpulse.data.local.RegionDetector.detectCountryCode(context)
            repository.settings.setRegionCode(code)
            _actions.update {
                it.copy(statusMessage = "Detected region: ${com.pitchpulse.data.local.RegionDetector.labelForCode(code)}.")
            }
        }
    }

    fun setAutoPoll(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setAutoPoll(enabled) }
    }

    fun saveAndTestKey(key: String) {
        viewModelScope.launch {
            _actions.update { it.copy(isTesting = true, testResult = null, statusMessage = null) }
            val result = repository.testConnection(key)
            if (result.success) {
                repository.settings.setDataSourceMode(DataSourceMode.GOAL_API)
            }
            _actions.update { it.copy(isTesting = false, testResult = result) }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearAllCaches()
            _actions.update { it.copy(statusMessage = "Local fixture, lineup, and standings caches cleared.") }
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onEditPersonalization: () -> Unit,
    onManageLeagues: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val actions by viewModel.actions.collectAsState()
    var keyDraft by remember { mutableStateOf(viewModel.currentApiKey()) }
    var showKey by remember { mutableStateOf(false) }

    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary
    val selectedPreset = remember(settings.accentThemeKey) { AccentPreset.fromKey(settings.accentThemeKey) }
    val canPostPromoted = remember(actions.liveUpdateStatus) {
        LiveMatchNotificationManager.canPostPromotedNotifications(context)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.saveWallpaperFromUri(context, uri)
        }
    }

    var notifDenied by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            notifDenied = false
            val count = LiveMatchNotificationManager.showTestLiveNotifications(context)
            val msg = if (count > 0) "Live notifications posted" else "Notification permission denied / disabled."
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
            viewModel.setLiveUpdateStatus(
                if (count > 0) "Posted $count grouped live match notification${if (count == 1) "" else "s"}."
                else "Unable to post notifications on this device.",
            )
        } else {
            notifDenied = true
            android.widget.Toast.makeText(context, "Notification permission denied / disabled.", android.widget.Toast.LENGTH_SHORT).show()
            viewModel.setLiveUpdateStatus("Notification permission denied. Enable it in system settings to use Live Updates.")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.detectRegion(context)
    }

    val topBarHaze = remember { HazeState() }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val timezoneId = remember { ZoneId.systemDefault().id }

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = Color.White.copy(alpha = 0.08f),
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = accentColor.copy(alpha = 0.22f),
        selectedLabelColor = accentColor,
    )
    val chipBorder = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = false,
        borderColor = Color.White.copy(alpha = 0.16f),
    )
    val chipBorderSelected = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = true,
        selectedBorderColor = accentColor.copy(alpha = 0.75f),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .haze(state = topBarHaze),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusTop + 82.dp,
                bottom = navBottom + 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "personalization", contentType = "settings_card") {
                SettingsCard("Personalization") {
                    Text(
                        text = if (settings.userName.isNotBlank()) "Signed in locally as ${settings.userName}" else "Customize your name, favorite teams, and active tournaments.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onEditPersonalization,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Edit Profile", color = MaterialTheme.colorScheme.onSurface)
                        }
                        Button(
                            onClick = onManageLeagues,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("+ Leagues")
                        }
                    }
                }
            }

            item(key = "appearance", contentType = "settings_card") {
                SettingsCard("Appearance & Wallpaper") {
                    Text("Accent Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AccentPreset.entries.forEach { preset ->
                            val isSelected = selectedPreset == preset
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { viewModel.setAccentTheme(context, preset.key) }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.24f),
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = preset.label,
                                            tint = preset.onPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Custom Background Wallpaper", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (settings.wallpaperPath != null) {
                            "Custom photo active behind the flat translucent cards."
                        } else {
                            "Choose a photo from your gallery to shine through the translucent cards."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choose Photo")
                        }
                        if (settings.wallpaperPath != null) {
                            OutlinedButton(
                                onClick = { viewModel.clearWallpaper(context) },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            ) {
                                Text("Reset Glow")
                            }
                        }
                    }
                    if (settings.wallpaperPath != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Dark overlay scrim", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${(settings.wallpaperScrimAlpha * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                            )
                        }
                        Slider(
                            value = settings.wallpaperScrimAlpha,
                            onValueChange = viewModel::setWallpaperScrim,
                            valueRange = 0.20f..0.85f,
                            colors = SliderDefaults.colors(
                                thumbColor = accentColor,
                                activeTrackColor = accentColor,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("Theme Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            val isSelected = settings.themeMode == mode
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.setThemeMode(mode) },
                                colors = chipColors,
                                border = if (isSelected) chipBorderSelected else chipBorder,
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }
            }

            item(key = "live_updates", contentType = "settings_card") {
                SettingsCard("Notifications & Live Updates") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("All Live Matches", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("Grouped ongoing alerts for all live games", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.notifyAllLiveMatches,
                            onCheckedChange = viewModel::setNotifyAllLiveMatches,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = onAccentColor,
                                checkedTrackColor = accentColor,
                                uncheckedThumbColor = Color(0xFFB8C2CC),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                            ),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (Build.VERSION.SDK_INT >= 36) {
                            if (canPostPromoted) {
                                "Promoted Live Updates enabled — pinned matches appear in your status bar & Now Bar."
                            } else {
                                "Android 16+ detected. Enable promoted notifications to pin live scores to Now Bar."
                            }
                        } else {
                            "Ongoing live match progress notifications (full Now Bar promotion requires Android 16+ / One UI 8+)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !LiveMatchNotificationManager.hasPostNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    notifDenied = false
                                    val count = LiveMatchNotificationManager.showTestLiveNotifications(context)
                                    val msg = if (count > 0) "Live notifications posted" else "Notification permission denied / disabled."
                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                    viewModel.setLiveUpdateStatus(
                                        if (count > 0) "Posted $count grouped live match notification${if (count == 1) "" else "s"}."
                                        else "Unable to post notifications. Check app notification settings.",
                                    )
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Live Notifications")
                        }
                        OutlinedButton(
                            onClick = { LiveMatchNotificationManager.openPromotionSettings(context) },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        ) {
                            Text("Permissions")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Club Notifications", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        com.pitchpulse.data.demo.DemoDataSource.POPULAR_TEAMS.take(12).forEach { club ->
                            val enabled = settings.isClubNotificationEnabled(club.teamId)
                            FilterChip(
                                selected = enabled,
                                onClick = { viewModel.toggleClubNotification(club.teamId) },
                                colors = chipColors,
                                border = if (enabled) chipBorderSelected else chipBorder,
                                label = { Text(club.shortName) },
                            )
                        }
                    }

                    if (notifDenied) {
                        Spacer(Modifier.height(8.dp))
                        InfoBanner(
                            text = "Notifications are currently blocked for PitchPulse.",
                            isWarning = true,
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { LiveMatchNotificationManager.openAppNotificationSettings(context) },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Open Notification Settings")
                        }
                    }

                    actions.liveUpdateStatus?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        InfoBanner(msg)
                    }

                    Spacer(Modifier.height(10.dp))
                    InfoBanner(
                        text = "Samsung One UI tip: For sideloaded APKs, enable \"Live notifications for all apps\" inside Developer options so pinned scores appear in the Now Bar.",
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { LiveMatchNotificationManager.openDeveloperOptions(context) },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open Developer Options")
                    }
                }
            }

            item(key = "region", contentType = "settings_card") {
                val effectiveCode = remember(settings.regionCode) {
                    com.pitchpulse.data.local.RegionDetector.effectiveRegionCode(settings.regionCode)
                }
                SettingsCard("Region & Local Suggestions") {
                    Text(
                        text = "Current region: ${com.pitchpulse.data.local.RegionDetector.labelForCode(effectiveCode)}. Used to surface local leagues and national team matches in For You and Manage Competitions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            if (com.pitchpulse.data.local.RegionDetector.hasCoarseLocationPermission(context)) {
                                viewModel.detectRegion(context)
                            } else {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.60f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Detect Region (Approximate Location)")
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        com.pitchpulse.data.local.RegionDetector.SUPPORTED_REGIONS.forEach { region ->
                            val isSelected = effectiveCode == region.code
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.setRegionCode(region.code) },
                                colors = chipColors,
                                border = if (isSelected) chipBorderSelected else chipBorder,
                                label = { Text("${region.flag} ${region.code}") },
                            )
                        }
                    }
                }
            }

            item(key = "data_source", contentType = "settings_card") {
                SettingsCard("Data Source") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.dataSourceMode == DataSourceMode.DEMO,
                            onClick = { viewModel.setDataMode(DataSourceMode.DEMO) },
                            colors = chipColors,
                            border = if (settings.dataSourceMode == DataSourceMode.DEMO) chipBorderSelected else chipBorder,
                            label = { Text("Demo Mode") },
                        )
                        FilterChip(
                            selected = settings.dataSourceMode == DataSourceMode.GOAL_API,
                            onClick = { viewModel.setDataMode(DataSourceMode.GOAL_API) },
                            colors = chipColors,
                            border = if (settings.dataSourceMode == DataSourceMode.GOAL_API) chipBorderSelected else chipBorder,
                            label = { Text("Live GOAL API") },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (settings.dataSourceMode == DataSourceMode.DEMO) {
                            "Using bundled 7-league sample data. Switch to Live GOAL API after adding your free key below."
                        } else {
                            "Live scores & lineups from api.goal-api.com/v1 with smart Room caching."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "api_key", contentType = "settings_card") {
                SettingsCard("GOAL API Key (Bearer Token)") {
                    Text(
                        text = "Free tier gives 1,000 REST requests/day (no card required) at goal-api.com. Stored encrypted on this device only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("gapi_...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedLabelColor = accentColor,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                            cursorColor = accentColor,
                        ),
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle key visibility",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.saveAndTestKey(keyDraft) },
                        enabled = keyDraft.isNotBlank() && !actions.isTesting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = onAccentColor,
                            disabledContainerColor = Color.White.copy(alpha = 0.14f),
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        if (actions.isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = onAccentColor)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (actions.isTesting) "Testing & Discovering Leagues..." else "Save & Test Connection",
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    actions.testResult?.let { res ->
                        Spacer(Modifier.height(10.dp))
                        InfoBanner(text = res.message, isWarning = !res.success)
                        if (res.resolvedLeagues.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            res.resolvedLeagues.forEach { (k, id) ->
                                val name = LeagueRegistry.byKey(k)?.name ?: k
                                Text("• $name → $id", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item(key = "quota", contentType = "settings_card") {
                SettingsCard("Daily Quota") {
                    val limit = settings.quota.limit ?: 1000
                    val rem = settings.quota.remaining
                    if (rem == null) {
                        Text(
                            text = "Quota updates automatically after your first live GOAL API request.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val fraction = (rem.toFloat() / limit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("$rem / $limit remaining", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                            Text(settings.quota.windowType ?: "DAILY", style = MaterialTheme.typography.labelSmall, color = accentColor)
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = accentColor,
                            trackColor = Color.White.copy(alpha = 0.14f),
                        )
                        settings.quota.resetEpochSeconds?.let { epoch ->
                            val formatted = remember(epoch) {
                                runCatching {
                                    DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale.getDefault())
                                        .withZone(ZoneId.systemDefault())
                                        .format(Instant.ofEpochSecond(epoch))
                                }.getOrNull()
                            }
                            if (formatted != null) {
                                Spacer(Modifier.height(4.dp))
                                Text("Resets: $formatted", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item(key = "prefs", contentType = "settings_card") {
                SettingsCard("Polling & Cache") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-poll live matches", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("Every 60s while Match Centre is open", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.autoPollLiveMatches,
                            onCheckedChange = viewModel::setAutoPoll,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = onAccentColor,
                                checkedTrackColor = accentColor,
                                uncheckedThumbColor = Color(0xFFB8C2CC),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                            ),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = viewModel::clearCache,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Clear Cached Data", color = MaterialTheme.colorScheme.onSurface)
                    }
                    actions.statusMessage?.let {
                        Spacer(Modifier.height(8.dp))
                        InfoBanner(it)
                    }
                }
            }

            item(key = "footer", contentType = "footer") {
                Text(
                    text = "Kickoff timezone: $timezoneId • Tracked leagues: ${LeagueRegistry.DEFAULT_LEAGUES.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        CompositionLocalProvider(LocalChromeHazeState provides topBarHaze) {
            GlassFloatingTopBar(
                modifier = Modifier.align(Alignment.TopCenter),
                title = { Text("Settings", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground) },
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}
