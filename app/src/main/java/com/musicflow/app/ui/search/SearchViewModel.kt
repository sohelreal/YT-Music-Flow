package com.musicflow.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.Album
import com.musicflow.app.domain.Artist
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.Playlist
import com.musicflow.app.domain.SearchFilter
import com.musicflow.app.domain.YouTubeErrorType
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubeResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val hasSearched: Boolean = false,
    val isLoadingYouTube: Boolean = false,
    val localTracks: List<AudioTrack> = emptyList(),
    val localArtists: List<Artist> = emptyList(),
    val localAlbums: List<Album> = emptyList(),
    val localPlaylists: List<Playlist> = emptyList(),
    val youtubeItems: List<YouTubeItem> = emptyList(),
    val nextPageToken: String? = null,
    val youtubeError: String? = null,
    val youtubeErrorType: YouTubeErrorType? = null,
    val suggestions: List<String> = DEFAULT_SUGGESTIONS
) {
    companion object {
        val DEFAULT_SUGGESTIONS = listOf(
            "বাংলা আধুনিক গান",
            "Rabindra Sangeet",
            "Bangla Natok",
            "Bollywood Hits",
            "Islamic Nasheed",
            "English Acoustic",
            "Science Documentary",
            "Tech Podcast"
        )
    }
}

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    val searchHistory: StateFlow<List<String>> = container.libraryRepository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChange(newQuery: String) {
        val trimmed = newQuery.trim().lowercase()
        val liveLocalMatches = if (trimmed.length >= 2) {
            runCatching {
                container.musicRepository.searchLocalTracks(trimmed).map { it.title }.distinct().take(5)
            }.getOrDefault(emptyList())
        } else emptyList()
        val combinedSuggestions = (liveLocalMatches + SearchUiState.DEFAULT_SUGGESTIONS.filter {
            trimmed.isEmpty() || it.lowercase().contains(trimmed)
        }).distinct().take(8)

        _uiState.update {
            it.copy(
                query = newQuery,
                suggestions = combinedSuggestions,
                hasSearched = if (newQuery.isBlank()) false else it.hasSearched
            )
        }
    }

    fun selectFilter(filter: SearchFilter) {
        _uiState.update { it.copy(filter = filter) }
        if (_uiState.value.query.isNotBlank()) executeSearch(_uiState.value.query)
    }

    fun executeSearch(rawQuery: String = _uiState.value.query) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return

        searchJob?.cancel()
        _uiState.update {
            it.copy(query = query, hasSearched = true, isLoadingYouTube = true, youtubeError = null, youtubeErrorType = null, nextPageToken = null)
        }

        searchJob = viewModelScope.launch {
            try {
                runCatching { container.libraryRepository.addSearchQuery(query) }

                val tracks = runCatching { container.musicRepository.searchLocalTracks(query) }.getOrDefault(emptyList())
                val artists = runCatching { container.musicRepository.getArtists(tracks) }.getOrDefault(emptyList())
                val albums = runCatching { container.musicRepository.getAlbums(tracks) }.getOrDefault(emptyList())
                val playlists = runCatching {
                    container.libraryRepository.playlists.first().filter { it.name.contains(query, ignoreCase = true) }
                }.getOrDefault(emptyList())

                _uiState.update {
                    it.copy(localTracks = tracks, localArtists = artists, localAlbums = albums, localPlaylists = playlists)
                }

                val (ytQuery, ytTypes) = buildYouTubeQueryAndTypes(query, _uiState.value.filter)
                when (val res = container.youTubeRepository.search(query = ytQuery, types = ytTypes, maxResults = 15)) {
                    is YouTubeResult.Success -> {
                        _uiState.update {
                            it.copy(
                                youtubeItems = res.data.items.distinctBy { item -> "${item.type}_${item.id}" },
                                nextPageToken = res.data.nextPageToken,
                                isLoadingYouTube = false,
                                youtubeError = null,
                                youtubeErrorType = null
                            )
                        }
                    }
                    is YouTubeResult.Error -> {
                        _uiState.update {
                            it.copy(youtubeItems = emptyList(), isLoadingYouTube = false, youtubeError = res.message, youtubeErrorType = res.type)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingYouTube = false,
                        youtubeError = e.localizedMessage ?: "Search could not complete. Please retry.",
                        youtubeErrorType = YouTubeErrorType.UNKNOWN
                    )
                }
            }
        }
    }

    fun deleteHistoryItem(query: String) { viewModelScope.launch { runCatching { container.libraryRepository.deleteSearchQuery(query) } } }
    fun clearHistory() { viewModelScope.launch { runCatching { container.libraryRepository.clearSearchHistory() } } }
    fun playLocalTrack(tracks: List<AudioTrack>, index: Int) = container.playerController.playQueue(tracks, index)
    fun saveWatchLater(item: YouTubeItem) { viewModelScope.launch { runCatching { container.libraryRepository.toggleWatchLater(item, false) } } }

    private fun buildYouTubeQueryAndTypes(query: String, filter: SearchFilter): Pair<String, String> = when (filter) {
        SearchFilter.ALL -> query to "video,channel,playlist"
        SearchFilter.MUSIC -> "$query official song music" to "video"
        SearchFilter.VIDEOS -> query to "video"
        SearchFilter.MOVIES -> "$query full movie" to "video"
        SearchFilter.DRAMA -> "$query drama natok" to "video"
        SearchFilter.CHANNELS -> query to "channel"
        SearchFilter.PLAYLISTS -> query to "playlist"
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SearchViewModel(container) as T
    }
}
