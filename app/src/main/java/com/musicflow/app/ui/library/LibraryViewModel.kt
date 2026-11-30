package com.musicflow.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.PlaybackStats
import com.musicflow.app.domain.Playlist
import com.musicflow.app.domain.YouTubeItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(private val container: AppContainer) : ViewModel() {

    val playlists: StateFlow<List<Playlist>> = container.libraryRepository.playlists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favorites: StateFlow<List<AudioTrack>> = container.libraryRepository.favoriteTracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentlyPlayed: StateFlow<List<AudioTrack>> = container.libraryRepository.recentlyPlayedTracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val watchLater: StateFlow<List<YouTubeItem>> = container.libraryRepository.watchLaterVideos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val savedVideos: StateFlow<List<YouTubeItem>> = container.libraryRepository.savedVideos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val watchHistory: StateFlow<List<YouTubeItem>> = container.libraryRepository.youtubeWatchHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favoriteChannels: StateFlow<List<YouTubeItem>> = container.libraryRepository.favoriteChannels.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val playbackStats: StateFlow<PlaybackStats> = container.libraryRepository.playbackStats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlaybackStats())

    fun observePlaylistTracks(playlistId: Long): Flow<List<AudioTrack>> = container.libraryRepository.observePlaylistTracks(playlistId)
    fun createPlaylist(name: String) { viewModelScope.launch { container.libraryRepository.createPlaylist(name) } }
    fun renamePlaylist(playlistId: Long, newName: String) { viewModelScope.launch { container.libraryRepository.renamePlaylist(playlistId, newName) } }
    fun deletePlaylist(playlistId: Long) { viewModelScope.launch { container.libraryRepository.deletePlaylist(playlistId) } }
    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) { viewModelScope.launch { container.libraryRepository.removeTrackFromPlaylist(playlistId, trackId) } }
    fun playTracks(tracks: List<AudioTrack>, startIndex: Int) = container.playerController.playQueue(tracks, startIndex)
    fun removeFromWatchLater(item: YouTubeItem) { viewModelScope.launch { container.libraryRepository.toggleWatchLater(item, true) } }
    fun removeSavedVideo(item: YouTubeItem) { viewModelScope.launch { container.libraryRepository.toggleSavedVideo(item, true) } }
    fun removeFavoriteChannel(item: YouTubeItem) { viewModelScope.launch { container.libraryRepository.toggleFavoriteChannel(item.channelId, item.channelTitle, item.thumbnailUrl, true) } }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LibraryViewModel(container) as T
    }
}
