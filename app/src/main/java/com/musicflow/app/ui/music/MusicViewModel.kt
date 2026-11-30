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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MusicTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    RECENTLY_ADDED("Recent"),
    FAVORITES("Favorites")
}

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
