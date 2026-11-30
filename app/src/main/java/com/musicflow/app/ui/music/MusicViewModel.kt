package com.musicflow.app.ui.music

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.Album
import com.musicflow.app.domain.Artist
import com.musicflow.app.domain.AudioFolder
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.Playlist
import com.musicflow.app.domain.SortOrder
import com.musicflow.app.domain.YouTubeErrorType
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubeResult
import com.musicflow.app.utilities.DiscoveryCatalog
import com.musicflow.app.utilities.WorldMusicRegion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MusicSourceMode(val label: String) {
    WORLD_HITS("World Latest Hits"),
    LOCAL_DEVICE("On This Phone")
}

enum class MusicTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    RECENTLY_ADDED("Recent"),
    FAVORITES("Favorites")
}

data class WorldMusicState(
    val selectedRegion: WorldMusicRegion = DiscoveryCatalog.worldMusicRegions.first(),
    val tracks: List<YouTubeItem> = emptyList(),
    val nextPageToken: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val errorType: YouTubeErrorType? = null
)

data class MusicUiState(
    val tracks: List<AudioTrack> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<AudioFolder> = emptyList(),
    val recentlyAdded: List<AudioTrack> = emptyList(),
    val favorites: List<AudioTrack> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val isScanning: Boolean = false,
    val sortOrder: SortOrder = SortOrder.DATE_ADDED,
    val searchQuery: String = "",
    val selectedTab: MusicTab = MusicTab.SONGS
)

class MusicViewModel(private val container: AppContainer) : ViewModel() {

    private val _sourceMode = MutableStateFlow(MusicSourceMode.WORLD_HITS)
    val sourceMode: StateFlow<MusicSourceMode> = _sourceMode.asStateFlow()

    private val _worldMusicState = MutableStateFlow(WorldMusicState())
    val worldMusicState: StateFlow<WorldMusicState> = _worldMusicState.asStateFlow()

    private val sortOrder = MutableStateFlow(SortOrder.DATE_ADDED)
    private val searchQuery = MutableStateFlow("")
    private val selectedTab = MutableStateFlow(MusicTab.SONGS)

    val uiState: StateFlow<MusicUiState> = combine(
        container.musicRepository.tracks,
        container.musicRepository.isScanning,
        container.libraryRepository.favoriteTracks,
        container.libraryRepository.favoriteIds,
        container.libraryRepository.playlists,
        sortOrder,
        searchQuery,
        selectedTab
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allTracks = values[0] as List<AudioTrack>
        val scanning = values[1] as Boolean
        @Suppress("UNCHECKED_CAST")
        val favTracks = values[2] as List<AudioTrack>
        @Suppress("UNCHECKED_CAST")
        val favIds = values[3] as Set<Long>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[4] as List<Playlist>
        val sort = values[5] as SortOrder
        val query = values[6] as String
        val tab = values[7] as MusicTab

        val filtered = if (query.isBlank()) {
            allTracks
        } else {
            val q = query.trim().lowercase()
            allTracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }

        val sorted = container.musicRepository.sortTracks(filtered, sort)
        MusicUiState(
            tracks = sorted,
            albums = container.musicRepository.getAlbums(filtered),
            artists = container.musicRepository.getArtists(filtered),
            folders = container.musicRepository.getFolders(filtered),
            recentlyAdded = filtered.sortedByDescending { it.dateAddedSec },
            favorites = favTracks,
            favoriteIds = favIds,
            playlists = playlists,
            isScanning = scanning,
            sortOrder = sort,
            searchQuery = query,
            selectedTab = tab
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MusicUiState())

    fun ensureWorldMusicLoaded() {
        val st = _worldMusicState.value
        if (st.tracks.isEmpty() && !st.isLoading) {
            loadWorldMusic(st.selectedRegion, forceRefresh = false)
        }
    }

    fun setSourceMode(mode: MusicSourceMode) {
        _sourceMode.value = mode
        if (mode == MusicSourceMode.WORLD_HITS && _worldMusicState.value.tracks.isEmpty() && !_worldMusicState.value.isLoading) {
            loadWorldMusic(_worldMusicState.value.selectedRegion, forceRefresh = false)
        }
    }

    fun selectWorldRegion(region: WorldMusicRegion) {
        _worldMusicState.update { it.copy(selectedRegion = region) }
        loadWorldMusic(region, forceRefresh = false)
    }

    fun refreshWorldMusic() {
        loadWorldMusic(_worldMusicState.value.selectedRegion, forceRefresh = true)
    }

    fun loadMoreWorldMusic() {
        val current = _worldMusicState.value
        val token = current.nextPageToken ?: return
        if (current.isLoading || current.isLoadingMore) return
        _worldMusicState.update { it.copy(isLoadingMore = true) }

        viewModelScope.launch {
            val region = current.selectedRegion
            when (val res = container.youTubeRepository.getWorldPopularMusic(
                regionCode = region.regionCode,
                languageCode = region.languageCode,
                fallbackQuery = region.fallbackQuery,
                pageToken = token
            )) {
                is YouTubeResult.Success -> {
                    _worldMusicState.update { st ->
                        st.copy(
                            tracks = (st.tracks + res.data.items).distinctBy { it.id },
                            nextPageToken = res.data.nextPageToken,
                            isLoadingMore = false,
                            errorMessage = null,
                            errorType = null
                        )
                    }
                }
                is YouTubeResult.Error -> {
                    _worldMusicState.update {
                        it.copy(isLoadingMore = false, errorMessage = res.message, errorType = res.type)
                    }
                }
            }
        }
    }

    fun saveOnlineTrackWatchLater(item: YouTubeItem) {
        viewModelScope.launch { container.libraryRepository.toggleWatchLater(item, currentlyInList = false) }
    }

    private fun loadWorldMusic(region: WorldMusicRegion, forceRefresh: Boolean) {
        _worldMusicState.update {
            it.copy(isLoading = true, errorMessage = null, errorType = null, nextPageToken = null)
        }
        viewModelScope.launch {
            when (val res = container.youTubeRepository.getWorldPopularMusic(
                regionCode = region.regionCode,
                languageCode = region.languageCode,
                fallbackQuery = region.fallbackQuery,
                forceRefresh = forceRefresh
            )) {
                is YouTubeResult.Success -> {
                    _worldMusicState.update {
                        it.copy(
                            tracks = res.data.items.distinctBy { item -> item.id },
                            nextPageToken = res.data.nextPageToken,
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = null,
                            errorType = null
                        )
                    }
                }
                is YouTubeResult.Error -> {
                    _worldMusicState.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = res.message,
                            errorType = res.type
                        )
                    }
                }
            }
        }
    }

    fun scanDeviceMusic() {
        viewModelScope.launch {
            container.musicRepository.refreshLocalMusic()
            container.playerController.restoreLastTrackIfIdle(container.musicRepository.tracks.value)
        }
    }

    fun importAudioFile(uri: Uri) {
        viewModelScope.launch {
            val track = container.musicRepository.importAudioUri(uri)
            if (track != null) {
                container.playerController.playQueue(listOf(track), 0)
            }
        }
    }

    fun setSelectedTab(tab: MusicTab) { selectedTab.value = tab }
    fun setSortOrder(order: SortOrder) { sortOrder.value = order }
    fun setSearchQuery(query: String) { searchQuery.value = query }
    fun playTracks(tracks: List<AudioTrack>, startIndex: Int) = container.playerController.playQueue(tracks, startIndex)
    fun playNext(track: AudioTrack) = container.playerController.playNext(track)
    fun addToQueue(track: AudioTrack) = container.playerController.addToQueue(track)

    fun toggleFavorite(track: AudioTrack) {
        viewModelScope.launch { container.libraryRepository.toggleFavorite(track) }
    }

    fun addToPlaylist(playlistId: Long, track: AudioTrack) {
        viewModelScope.launch { container.libraryRepository.addTrackToPlaylist(playlistId, track) }
    }

    fun createPlaylistAndAdd(name: String, track: AudioTrack) {
        viewModelScope.launch {
            val id = container.libraryRepository.createPlaylist(name)
            if (id > 0L) container.libraryRepository.addTrackToPlaylist(id, track)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MusicViewModel(container) as T
    }
}
