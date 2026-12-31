package com.liquidcinema.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.liquidcinema.domain.model.AppSettings
import com.liquidcinema.domain.model.AppThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "liquid_cinema_settings"
)

@Singleton
class SettingsDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FORCE_OPAQUE_FALLBACK = booleanPreferencesKey("force_opaque_fallback")
        val AUTO_REFRESH_HOURS = intPreferencesKey("auto_refresh_hours")
        val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
        val AUTO_FAILOVER = booleanPreferencesKey("auto_failover")
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val DISMISSED_CLIPBOARD_HASH = stringPreferencesKey("dismissed_clipboard_hash")
        val IGNORED_UPDATE_TAG = stringPreferencesKey("ignored_update_tag")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { name -> runCatching { AppThemeMode.valueOf(name) }.getOrNull() }
                ?: AppThemeMode.DEEP_SEA,
            forceOpaqueFallback = prefs[Keys.FORCE_OPAQUE_FALLBACK] ?: false,
            autoRefreshHours = prefs[Keys.AUTO_REFRESH_HOURS] ?: 12,
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f,
            autoFailoverEnabled = prefs[Keys.AUTO_FAILOVER] ?: true,
            tmdbApiKey = prefs[Keys.TMDB_API_KEY].orEmpty(),
            dismissedClipboardHash = prefs[Keys.DISMISSED_CLIPBOARD_HASH].orEmpty(),
            ignoredUpdateTag = prefs[Keys.IGNORED_UPDATE_TAG].orEmpty()
        )
    }

    suspend fun getCurrent(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setForceOpaqueFallback(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.FORCE_OPAQUE_FALLBACK] = enabled }
    }

    suspend fun setAutoRefreshHours(hours: Int) {
        context.settingsDataStore.edit { it[Keys.AUTO_REFRESH_HOURS] = hours.coerceIn(1, 168) }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setAutoFailoverEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_FAILOVER] = enabled }
    }

    suspend fun setTmdbApiKey(apiKey: String) {
        context.settingsDataStore.edit { it[Keys.TMDB_API_KEY] = apiKey.trim() }
    }

    suspend fun setDismissedClipboardHash(hash: String) {
        context.settingsDataStore.edit { it[Keys.DISMISSED_CLIPBOARD_HASH] = hash }
    }

    suspend fun setIgnoredUpdateTag(tag: String) {
        context.settingsDataStore.edit { it[Keys.IGNORED_UPDATE_TAG] = tag.trim() }
    }
}
