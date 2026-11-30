package com.musicflow.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.musicflow.app.AppContainer
import com.musicflow.app.BuildConfig
import com.musicflow.app.domain.AppThemeMode
import com.musicflow.app.settings.UserPreferences
import com.musicflow.app.utilities.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = container.preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val hasBuildConfigKey: Boolean = BuildConfig.YOUTUBE_API_KEY.isNotBlank()

    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { container.preferencesRepository.setThemeMode(mode) } }
    fun setAppLanguage(tag: String) {
        viewModelScope.launch {
            container.preferencesRepository.setAppLanguage(tag)
            LocaleHelper.applyLanguage(tag)
        }
    }
    fun setDataSaver(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setDataSaver(enabled) } }
    fun setGaplessPlayback(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setGaplessPlayback(enabled) } }
    fun setCrossfadeSeconds(seconds: Int) { viewModelScope.launch { container.preferencesRepository.setCrossfadeSeconds(seconds) } }
    fun setPauseSearchHistory(paused: Boolean) { viewModelScope.launch { container.preferencesRepository.setPauseSearchHistory(paused) } }
    fun setPauseWatchHistory(paused: Boolean) { viewModelScope.launch { container.preferencesRepository.setPauseWatchHistory(paused) } }

    fun saveCustomYouTubeApiKey(key: String) {
        viewModelScope.launch {
            container.preferencesRepository.setCustomYouTubeApiKey(key)
            _statusMessage.value = if (key.isBlank()) "Custom YouTube API key cleared." else "YouTube API key saved locally on this device."
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearAllCaches() {
        viewModelScope.launch {
            container.youTubeRepository.clearCache()
            withContext(Dispatchers.IO) {
                runCatching {
                    val loader = Coil.imageLoader(container.appContext)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
            }
            _statusMessage.value = "Network and image caches cleared."
        }
    }

    fun clearSearchHistory() { viewModelScope.launch { container.libraryRepository.clearSearchHistory(); _statusMessage.value = "Search history cleared." } }
    fun clearViewingHistory() { viewModelScope.launch { container.libraryRepository.clearYouTubeWatchHistory(); _statusMessage.value = "Local viewing history cleared." } }
    fun clearLocalPlaybackHistory() { viewModelScope.launch { container.libraryRepository.clearLocalPlaybackHistory(); _statusMessage.value = "Local playback history cleared." } }
    fun dismissStatusMessage() { _statusMessage.value = null }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
