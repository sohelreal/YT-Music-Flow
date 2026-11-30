package com.musicflow.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.HomeSectionConfig
import com.musicflow.app.domain.YouTubeErrorType
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubeResult
import com.musicflow.app.utilities.DiscoveryCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeSectionState(
    val config: HomeSectionConfig,
    val items: List<YouTubeItem> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: String? = null,
    val errorType: YouTubeErrorType? = null
)

data class HomeUiState(
    val apiKeyConfigured: Boolean = false,
    val sections: List<HomeSectionState> = DiscoveryCatalog.homeSections.map { HomeSectionState(it) },
    val activeCategoryFilter: String? = null
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    val recentlyPlayed: StateFlow<List<AudioTrack>> = container.libraryRepository.recentlyPlayedTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyWatched: StateFlow<List<YouTubeItem>> = container.libraryRepository.youtubeWatchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refreshApiKeyAndLoadInitial()
    }

    fun refreshApiKeyAndLoadInitial(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val hasKey = container.youTubeRepository.hasConfiguredApiKey()
            _uiState.update { it.copy(apiKeyConfigured = hasKey) }
            if (hasKey) {
                loadSection("trending_music", forceRefresh)
                loadSection("bengali_music", forceRefresh)
                loadSection("english_music", forceRefresh)
            }
        }
    }

    fun selectCategoryFilter(sectionId: String?) {
        _uiState.update { it.copy(activeCategoryFilter = sectionId) }
        if (sectionId != null) {
            loadSection(sectionId, forceRefresh = false)
        }
    }

    fun loadSection(sectionId: String, forceRefresh: Boolean = false) {
        val current = _uiState.value.sections.firstOrNull { it.config.id == sectionId } ?: return
        if (current.isLoading) return
        if (current.hasLoaded && !forceRefresh && current.items.isNotEmpty()) return

        updateSection(sectionId) { it.copy(isLoading = true, errorMessage = null, errorType = null) }

        viewModelScope.launch {
            val cfg = current.config
            val result = if (cfg.useTrendingMusicChart) {
                container.youTubeRepository.getTrendingMusic(forceRefresh = forceRefresh)
            } else {
                container.youTubeRepository.search(
                    query = cfg.query,
                    types = cfg.itemType.apiValue,
                    languageCode = cfg.languageCode,
                    isLive = cfg.isLive,
                    maxResults = 12,
                    forceRefresh = forceRefresh
                )
            }
            when (result) {
                is YouTubeResult.Success -> {
                    updateSection(sectionId) {
                        it.copy(items = result.data.items, isLoading = false, hasLoaded = true, errorMessage = null, errorType = null)
                    }
                }
                is YouTubeResult.Error -> {
                    updateSection(sectionId) {
                        it.copy(isLoading = false, hasLoaded = true, errorMessage = result.message, errorType = result.type)
                    }
                }
            }
        }
    }

    fun playLocalTrack(tracks: List<AudioTrack>, index: Int) {
        container.playerController.playQueue(tracks, index)
    }

    private fun updateSection(sectionId: String, transform: (HomeSectionState) -> HomeSectionState) {
        _uiState.update { state ->
            state.copy(sections = state.sections.map { sec -> if (sec.config.id == sectionId) transform(sec) else sec })
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(container) as T
    }
}
