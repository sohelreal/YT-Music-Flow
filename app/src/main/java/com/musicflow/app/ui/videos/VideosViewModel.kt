package com.musicflow.app.ui.videos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.CategoryItem
import com.musicflow.app.domain.LanguageOption
import com.musicflow.app.domain.YouTubeErrorType
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubePage
import com.musicflow.app.domain.YouTubeResult
import com.musicflow.app.utilities.DiscoveryCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideosUiState(
    val selectedLanguage: LanguageOption = DiscoveryCatalog.supportedLanguages.first(),
    val categories: List<CategoryItem> = DiscoveryCatalog.categoriesForLanguage("bn"),
    val selectedCategory: CategoryItem = DiscoveryCatalog.categoriesForLanguage("bn").first(),
    val items: List<YouTubeItem> = emptyList(),
    val nextPageToken: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val errorType: YouTubeErrorType? = null,
    val activeCollectionTitle: String? = null,
    val activeChannelId: String? = null,
    val activePlaylistId: String? = null
)

class VideosViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(VideosUiState())
    val uiState: StateFlow<VideosUiState> = _uiState.asStateFlow()

    fun ensureLoaded() {
        val st = _uiState.value
        if (st.items.isEmpty() && !st.isLoading && st.activeCollectionTitle == null) {
            loadCategory(st.selectedCategory, forceRefresh = false)
        }
    }

    fun selectLanguage(lang: LanguageOption) {
        val cats = DiscoveryCatalog.categoriesForLanguage(lang.code)
        val firstCat = cats.first()
        _uiState.update {
            it.copy(
                selectedLanguage = lang,
                categories = cats,
                selectedCategory = firstCat,
                activeCollectionTitle = null,
                activeChannelId = null,
                activePlaylistId = null
            )
        }
        loadCategory(firstCat, forceRefresh = false)
    }

    fun selectCategory(category: CategoryItem) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                activeCollectionTitle = null,
                activeChannelId = null,
                activePlaylistId = null
            )
        }
        loadCategory(category, forceRefresh = false)
    }

    fun browseChannel(channelId: String, channelTitle: String) {
        _uiState.update {
            it.copy(
                activeCollectionTitle = "Channel: $channelTitle",
                activeChannelId = channelId,
                activePlaylistId = null,
                isLoading = true,
                errorMessage = null,
                errorType = null,
                items = emptyList(),
                nextPageToken = null
            )
        }
        viewModelScope.launch {
            val result = container.youTubeRepository.search(query = "", types = "video", channelId = channelId, maxResults = 15)
            handleResult(result, append = false)
        }
    }

    fun browsePlaylist(playlistId: String, playlistTitle: String) {
        _uiState.update {
            it.copy(
                activeCollectionTitle = "Playlist: $playlistTitle",
                activeChannelId = null,
                activePlaylistId = playlistId,
                isLoading = true,
                errorMessage = null,
                errorType = null,
                items = emptyList(),
                nextPageToken = null
            )
        }
        viewModelScope.launch {
            val result = container.youTubeRepository.getPlaylistItems(playlistId = playlistId)
            handleResult(result, append = false)
        }
    }

    fun clearActiveCollection() {
        val cat = _uiState.value.selectedCategory
        _uiState.update { it.copy(activeCollectionTitle = null, activeChannelId = null, activePlaylistId = null) }
        loadCategory(cat, forceRefresh = false)
    }

    fun retry() {
        val st = _uiState.value
        when {
            st.activePlaylistId != null -> browsePlaylist(st.activePlaylistId, st.activeCollectionTitle.orEmpty().removePrefix("Playlist: "))
            st.activeChannelId != null -> browseChannel(st.activeChannelId, st.activeCollectionTitle.orEmpty().removePrefix("Channel: "))
            else -> loadCategory(st.selectedCategory, forceRefresh = true)
        }
    }

    fun loadMore() {
        val st = _uiState.value
        val token = st.nextPageToken ?: return
        if (st.isLoading || st.isLoadingMore) return
        _uiState.update { it.copy(isLoadingMore = true) }

        viewModelScope.launch {
            val result = when {
                st.activePlaylistId != null -> container.youTubeRepository.getPlaylistItems(playlistId = st.activePlaylistId, pageToken = token)
                st.activeChannelId != null -> container.youTubeRepository.search(query = "", types = "video", channelId = st.activeChannelId, pageToken = token)
                else -> container.youTubeRepository.search(
                    query = st.selectedCategory.query,
                    types = st.selectedCategory.itemType.apiValue,
                    languageCode = st.selectedCategory.languageCode,
                    isLive = st.selectedCategory.isLive,
                    pageToken = token
                )
            }
            handleResult(result, append = true)
        }
    }

    fun saveToWatchLater(item: YouTubeItem) {
        viewModelScope.launch { container.libraryRepository.toggleWatchLater(item, currentlyInList = false) }
    }

    private fun loadCategory(category: CategoryItem, forceRefresh: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, errorType = null, nextPageToken = null) }
        viewModelScope.launch {
            val result = container.youTubeRepository.search(
                query = category.query,
                types = category.itemType.apiValue,
                languageCode = category.languageCode,
                isLive = category.isLive,
                maxResults = 15,
                forceRefresh = forceRefresh
            )
            handleResult(result, append = false)
        }
    }

    private fun handleResult(result: YouTubeResult<YouTubePage>, append: Boolean) {
        when (result) {
            is YouTubeResult.Success -> {
                _uiState.update { st ->
                    val merged = if (append) (st.items + result.data.items).distinctBy { it.id } else result.data.items
                    st.copy(items = merged, nextPageToken = result.data.nextPageToken, isLoading = false, isLoadingMore = false, errorMessage = null, errorType = null)
                }
            }
            is YouTubeResult.Error -> {
                _uiState.update { it.copy(isLoading = false, isLoadingMore = false, errorMessage = result.message, errorType = result.type) }
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VideosViewModel(container) as T
    }
}
