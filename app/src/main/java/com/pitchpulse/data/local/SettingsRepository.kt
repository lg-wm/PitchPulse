package com.pitchpulse.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.pitchpulse.domain.model.AppThemeMode
import com.pitchpulse.domain.model.DataSourceMode
import com.pitchpulse.domain.model.QuotaStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pitchpulse_prefs")

@Immutable
data class AppSettings(
    val dataSourceMode: DataSourceMode = DataSourceMode.DEMO,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val autoPollLiveMatches: Boolean = true,
    val quota: QuotaStatus = QuotaStatus(),
    val hasApiKey: Boolean = false,
    val userName: String = "",
    val onboardingCompleted: Boolean = false,
    val addedLeagueKeys: Set<String> = emptySet(),
    val accentThemeKey: String = "cobalt",
    val wallpaperPath: String? = null,
    val wallpaperScrimAlpha: Float = 0.50f,
    val pinnedLiveMatchId: String? = null,
    val regionCode: String? = null,
    val notifyAllLiveMatches: Boolean = true,
    val mutedClubIds: Set<String> = emptySet(),
    val mutedMatchIds: Set<String> = emptySet(),
    val enabledMatchIds: Set<String> = emptySet(),
) {
    fun isMatchNotificationEnabled(matchId: String, homeTeamId: String, awayTeamId: String): Boolean {
        if (matchId in mutedMatchIds) return false
        if (matchId in enabledMatchIds) return true
        if (!notifyAllLiveMatches) return false
        return !(homeTeamId in mutedClubIds && awayTeamId in mutedClubIds)
    }

    fun isClubNotificationEnabled(clubId: String): Boolean =
        notifyAllLiveMatches && clubId !in mutedClubIds
}

class SettingsRepository(private val context: Context) {

    private val encryptedPrefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "pitchpulse_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrElse {
            context.getSharedPreferences("pitchpulse_fallback_prefs", Context.MODE_PRIVATE)
        }
    }

    private object Keys {
        val DATA_MODE = stringPreferencesKey("data_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_POLL = booleanPreferencesKey("auto_poll")
        val QUOTA_LIMIT = intPreferencesKey("quota_limit")
        val QUOTA_REMAINING = intPreferencesKey("quota_remaining")
        val QUOTA_RESET = longPreferencesKey("quota_reset")
        val QUOTA_TYPE = stringPreferencesKey("quota_type")
        val HAS_KEY = booleanPreferencesKey("has_api_key")
        val USER_NAME = stringPreferencesKey("user_name")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ADDED_LEAGUE_KEYS = stringSetPreferencesKey("added_league_keys")
        val ACCENT_THEME = stringPreferencesKey("accent_theme_key")
        val WALLPAPER_PATH = stringPreferencesKey("wallpaper_path")
        val WALLPAPER_SCRIM = floatPreferencesKey("wallpaper_scrim_alpha")
        val PINNED_LIVE_MATCH_ID = stringPreferencesKey("pinned_live_match_id")
        val REGION_CODE = stringPreferencesKey("region_code")
        val NOTIFY_ALL_LIVE = booleanPreferencesKey("notify_all_live_matches")
        val MUTED_CLUB_IDS = stringSetPreferencesKey("muted_club_ids")
        val MUTED_MATCH_IDS = stringSetPreferencesKey("muted_match_ids")
        val ENABLED_MATCH_IDS = stringSetPreferencesKey("enabled_match_ids")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            dataSourceMode = prefs[Keys.DATA_MODE]
                ?.let { runCatching { DataSourceMode.valueOf(it) }.getOrNull() }
                ?: DataSourceMode.DEMO,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.DARK,
            autoPollLiveMatches = prefs[Keys.AUTO_POLL] ?: true,
            quota = QuotaStatus(
                limit = prefs[Keys.QUOTA_LIMIT],
                remaining = prefs[Keys.QUOTA_REMAINING],
                resetEpochSeconds = prefs[Keys.QUOTA_RESET],
                windowType = prefs[Keys.QUOTA_TYPE],
            ),
            hasApiKey = prefs[Keys.HAS_KEY] ?: getApiKey().isNotBlank(),
            userName = prefs[Keys.USER_NAME].orEmpty(),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            addedLeagueKeys = prefs[Keys.ADDED_LEAGUE_KEYS].orEmpty(),
            accentThemeKey = prefs[Keys.ACCENT_THEME] ?: "cobalt",
            wallpaperPath = prefs[Keys.WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
            wallpaperScrimAlpha = (prefs[Keys.WALLPAPER_SCRIM] ?: 0.50f).coerceIn(0.20f, 0.85f),
            pinnedLiveMatchId = prefs[Keys.PINNED_LIVE_MATCH_ID]?.takeIf { it.isNotBlank() },
            regionCode = prefs[Keys.REGION_CODE]?.takeIf { it.isNotBlank() },
            notifyAllLiveMatches = prefs[Keys.NOTIFY_ALL_LIVE] ?: true,
            mutedClubIds = prefs[Keys.MUTED_CLUB_IDS].orEmpty(),
            mutedMatchIds = prefs[Keys.MUTED_MATCH_IDS].orEmpty(),
            enabledMatchIds = prefs[Keys.ENABLED_MATCH_IDS].orEmpty(),
        )
    }

    fun getApiKey(): String = encryptedPrefs.getString(API_KEY_FIELD, "").orEmpty()

    suspend fun saveApiKey(key: String) {
        val trimmed = key.trim()
        encryptedPrefs.edit().putString(API_KEY_FIELD, trimmed).apply()
        context.dataStore.edit { it[Keys.HAS_KEY] = trimmed.isNotEmpty() }
    }

    suspend fun setDataSourceMode(mode: DataSourceMode) {
        context.dataStore.edit { it[Keys.DATA_MODE] = mode.name }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoPoll(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_POLL] = enabled }
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { it[Keys.USER_NAME] = name.trim() }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun toggleAddedLeague(leagueKey: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.ADDED_LEAGUE_KEYS].orEmpty().toMutableSet()
            if (!current.add(leagueKey)) {
                current.remove(leagueKey)
            }
            prefs[Keys.ADDED_LEAGUE_KEYS] = current
        }
    }

    suspend fun setAddedLeagues(keys: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ADDED_LEAGUE_KEYS] = keys
        }
    }

    suspend fun setAccentTheme(key: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME] = key
        }
    }

    suspend fun setWallpaperPath(path: String?) {
        context.dataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.WALLPAPER_PATH)
            } else {
                prefs[Keys.WALLPAPER_PATH] = path
            }
        }
    }

    suspend fun setWallpaperScrimAlpha(alpha: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WALLPAPER_SCRIM] = alpha.coerceIn(0.20f, 0.85f)
        }
    }

    suspend fun setPinnedLiveMatchId(matchId: String?) {
        context.dataStore.edit { prefs ->
            if (matchId.isNullOrBlank()) {
                prefs.remove(Keys.PINNED_LIVE_MATCH_ID)
            } else {
                prefs[Keys.PINNED_LIVE_MATCH_ID] = matchId
            }
        }
    }

    suspend fun setRegionCode(code: String?) {
        context.dataStore.edit { prefs ->
            val normalized = code?.trim()?.uppercase()?.takeIf { it.length == 2 }
            if (normalized == null) {
                prefs.remove(Keys.REGION_CODE)
            } else {
                prefs[Keys.REGION_CODE] = normalized
            }
        }
    }

    suspend fun setNotifyAllLiveMatches(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFY_ALL_LIVE] = enabled
        }
    }

    suspend fun toggleClubNotification(clubId: String) {
        context.dataStore.edit { prefs ->
            val muted = prefs[Keys.MUTED_CLUB_IDS].orEmpty().toMutableSet()
            if (!muted.add(clubId)) {
                muted.remove(clubId)
            }
            prefs[Keys.MUTED_CLUB_IDS] = muted
        }
    }

    suspend fun setMatchNotificationEnabled(matchId: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val muted = prefs[Keys.MUTED_MATCH_IDS].orEmpty().toMutableSet()
            val explicit = prefs[Keys.ENABLED_MATCH_IDS].orEmpty().toMutableSet()
            if (enabled) {
                muted.remove(matchId)
                explicit.add(matchId)
            } else {
                explicit.remove(matchId)
                muted.add(matchId)
            }
            prefs[Keys.MUTED_MATCH_IDS] = muted
            prefs[Keys.ENABLED_MATCH_IDS] = explicit
        }
    }

    suspend fun saveQuota(quota: QuotaStatus) {
        context.dataStore.edit { prefs ->
            quota.limit?.let { prefs[Keys.QUOTA_LIMIT] = it }
            quota.remaining?.let { prefs[Keys.QUOTA_REMAINING] = it }
            quota.resetEpochSeconds?.let { prefs[Keys.QUOTA_RESET] = it }
            quota.windowType?.let { prefs[Keys.QUOTA_TYPE] = it }
        }
    }

    companion object {
        private const val API_KEY_FIELD = "goal_api_bearer_key"
    }
}
