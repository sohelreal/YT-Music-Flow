package com.musicflow.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.musicflow.app.BuildConfig
import com.musicflow.app.domain.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "musicflow_prefs")

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val appLanguage: String = "system",
    val dataSaverEnabled: Boolean = false,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val pauseSearchHistory: Boolean = false,
    val pauseWatchHistory: Boolean = false,
    val lastTrackId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val customYouTubeApiKey: String = ""
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PAUSE_SEARCH_HISTORY = booleanPreferencesKey("pause_search_history")
        val PAUSE_WATCH_HISTORY = booleanPreferencesKey("pause_watch_history")
        val LAST_TRACK_ID = longPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val CUSTOM_YOUTUBE_API_KEY = stringPreferencesKey("custom_youtube_api_key")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "system",
            dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 0,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            pauseSearchHistory = prefs[Keys.PAUSE_SEARCH_HISTORY] ?: false,
            pauseWatchHistory = prefs[Keys.PAUSE_WATCH_HISTORY] ?: false,
            lastTrackId = prefs[Keys.LAST_TRACK_ID] ?: -1L,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            customYouTubeApiKey = prefs[Keys.CUSTOM_YOUTUBE_API_KEY] ?: ""
        )
    }

    suspend fun getEffectiveYouTubeApiKey(): String {
        val customKey = preferencesFlow.first().customYouTubeApiKey.trim()
        if (customKey.isNotEmpty()) return customKey
        return BuildConfig.YOUTUBE_API_KEY.trim()
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAppLanguage(languageTag: String) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = languageTag }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DATA_SAVER] = enabled }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 8) }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setPauseSearchHistory(paused: Boolean) {
        context.dataStore.edit { it[Keys.PAUSE_SEARCH_HISTORY] = paused }
    }

    suspend fun setPauseWatchHistory(paused: Boolean) {
        context.dataStore.edit { it[Keys.PAUSE_WATCH_HISTORY] = paused }
    }

    suspend fun saveLastPlayback(trackId: Long, positionMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_TRACK_ID] = trackId
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun setCustomYouTubeApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.CUSTOM_YOUTUBE_API_KEY] = apiKey.trim() }
    }
}
