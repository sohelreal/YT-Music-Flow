package com.musicflow.app.data

import android.net.Uri
import com.musicflow.app.database.FavoriteChannelEntity
import com.musicflow.app.database.FavoriteTrackEntity
import com.musicflow.app.database.MusicFlowDatabase
import com.musicflow.app.database.PlaybackHistoryEntity
import com.musicflow.app.database.PlaylistEntity
import com.musicflow.app.database.PlaylistTrackEntity
import com.musicflow.app.database.SavedVideoEntity
import com.musicflow.app.database.SearchHistoryEntity
import com.musicflow.app.database.WatchLaterEntity
import com.musicflow.app.database.YouTubeHistoryEntity
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.PlaybackStats
import com.musicflow.app.domain.Playlist
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubeItemType
import com.musicflow.app.settings.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class LibraryRepository(
    db: MusicFlowDatabase,
    private val preferences: PreferencesRepository
) {
    private val favoriteDao = db.favoriteTrackDao()
    private val playlistDao = db.playlistDao()
    private val playbackHistoryDao = db.playbackHistoryDao()
    private val ytLibraryDao = db.youTubeLibraryDao()
    private val searchHistoryDao = db.searchHistoryDao()

    val favoriteIds: Flow<Set<Long>> = favoriteDao.observeFavoriteIds().map { it.toSet() }

    val favoriteTracks: Flow<List<AudioTrack>> = favoriteDao.observeAll().map { list ->
        list.map { it.toAudioTrack() }
    }

    val playlists: Flow<List<Playlist>> = playlistDao.observePlaylistsWithCount().map { rows ->
        rows.map { Playlist(id = it.id, name = it.name, createdAt = it.createdAt, trackCount = it.trackCount) }
    }

    val recentlyPlayedTracks: Flow<List<AudioTrack>> = playbackHistoryDao.observeRecent(40).map { list ->
        list.map { it.toAudioTrack() }
    }

    val youtubeWatchHistory: Flow<List<YouTubeItem>> = ytLibraryDao.observeWatchHistory(40).map { list ->
        list.map { it.toYouTubeItem() }
    }

    val watchLaterVideos: Flow<List<YouTubeItem>> = ytLibraryDao.observeWatchLater().map { list ->
        list.map { it.toYouTubeItem() }
    }

    val savedVideos: Flow<List<YouTubeItem>> = ytLibraryDao.observeSavedVideos().map { list ->
        list.map { it.toYouTubeItem() }
    }

    val favoriteChannels: Flow<List<YouTubeItem>> = ytLibraryDao.observeFavoriteChannels().map { list ->
        list.map {
            YouTubeItem(
                id = it.channelId,
                type = YouTubeItemType.CHANNEL,
                title = it.channelTitle,
                channelId = it.channelId,
                channelTitle = it.channelTitle,
                description = "Saved favorite channel",
                thumbnailUrl = it.thumbnailUrl,
                publishedAt = ""
            )
        }
    }

    val searchHistory: Flow<List<String>> = searchHistoryDao.observeRecent(20).map { list ->
        list.map { it.query }
    }

    val playbackStats: Flow<PlaybackStats> = combine(
        playbackHistoryDao.observeTotalPlays(),
        playbackHistoryDao.observeTotalListeningMs(),
        favoriteDao.observeCount(),
        playlistDao.observePlaylistCount(),
        ytLibraryDao.observeWatchHistoryCount()
    ) { plays, listeningMs, favCount, playlistCount, ytCount ->
        PlaybackStats(
            totalLocalPlays = plays,
            totalListeningMs = listeningMs,
            favoriteCount = favCount,
            playlistCount = playlistCount,
            youtubeWatchedCount = ytCount
        )
    }

    suspend fun toggleFavorite(track: AudioTrack) {
        if (favoriteDao.isFavorite(track.id)) {
            favoriteDao.deleteById(track.id)
        } else {
            favoriteDao.insert(
                FavoriteTrackEntity(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationMs = track.durationMs,
                    contentUri = track.contentUri.toString(),
                    artworkUri = track.artworkUri?.toString()
                )
            )
        }
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        return playlistDao.createPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            playlistDao.renamePlaylist(playlistId, clean)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    fun observePlaylistTracks(playlistId: Long): Flow<List<AudioTrack>> {
        return playlistDao.observeTracksForPlaylist(playlistId).map { list ->
            list.map { it.toAudioTrack() }
        }
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: AudioTrack) {
        playlistDao.addTrackToPlaylist(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                contentUri = track.contentUri.toString(),
                artworkUri = track.artworkUri?.toString()
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun recordLocalTrackPlay(track: AudioTrack) {
        val existing = playbackHistoryDao.getByTrackId(track.id)
        playbackHistoryDao.upsert(
            PlaybackHistoryEntity(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                contentUri = track.contentUri.toString(),
                artworkUri = track.artworkUri?.toString(),
                playCount = (existing?.playCount ?: 0) + 1,
                totalListeningMs = (existing?.totalListeningMs ?: 0L) + track.durationMs.coerceAtLeast(0L),
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordYouTubeWatch(item: YouTubeItem) {
        val prefs = preferences.preferencesFlow.first()
        if (prefs.pauseWatchHistory) return
        ytLibraryDao.upsertWatchHistory(
            YouTubeHistoryEntity(
                videoId = item.id,
                title = item.title,
                channelId = item.channelId,
                channelTitle = item.channelTitle,
                thumbnailUrl = item.thumbnailUrl,
                publishedAt = item.publishedAt,
                watchedAt = System.currentTimeMillis()
            )
        )
    }

    fun observeIsWatchLater(videoId: String): Flow<Boolean> = ytLibraryDao.observeIsWatchLater(videoId)

    suspend fun toggleWatchLater(item: YouTubeItem, currentlyInList: Boolean) {
        if (currentlyInList) {
            ytLibraryDao.removeWatchLater(item.id)
        } else {
            ytLibraryDao.addWatchLater(
                WatchLaterEntity(
                    videoId = item.id,
                    title = item.title,
                    channelId = item.channelId,
                    channelTitle = item.channelTitle,
                    thumbnailUrl = item.thumbnailUrl,
                    publishedAt = item.publishedAt
                )
            )
        }
    }

    fun observeIsSavedVideo(videoId: String): Flow<Boolean> = ytLibraryDao.observeIsSaved(videoId)

    suspend fun toggleSavedVideo(item: YouTubeItem, currentlySaved: Boolean) {
        if (currentlySaved) {
            ytLibraryDao.removeSavedVideo(item.id)
        } else {
            ytLibraryDao.addSavedVideo(
                SavedVideoEntity(
                    videoId = item.id,
                    title = item.title,
                    channelId = item.channelId,
                    channelTitle = item.channelTitle,
                    thumbnailUrl = item.thumbnailUrl,
                    publishedAt = item.publishedAt
                )
            )
        }
    }

    fun observeIsFavoriteChannel(channelId: String): Flow<Boolean> =
        ytLibraryDao.observeIsFavoriteChannel(channelId)

    suspend fun toggleFavoriteChannel(
        channelId: String,
        channelTitle: String,
        thumbnailUrl: String,
        currentlyFavorite: Boolean
    ) {
        if (channelId.isBlank()) return
        if (currentlyFavorite) {
            ytLibraryDao.removeFavoriteChannel(channelId)
        } else {
            ytLibraryDao.addFavoriteChannel(
                FavoriteChannelEntity(
                    channelId = channelId,
                    channelTitle = channelTitle,
                    thumbnailUrl = thumbnailUrl
                )
            )
        }
    }

    suspend fun addSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val prefs = preferences.preferencesFlow.first()
        if (prefs.pauseSearchHistory) return
        searchHistoryDao.upsert(SearchHistoryEntity(query = clean, searchedAt = System.currentTimeMillis()))
    }

    suspend fun deleteSearchQuery(query: String) = searchHistoryDao.delete(query)

    suspend fun clearSearchHistory() = searchHistoryDao.clearAll()

    suspend fun clearYouTubeWatchHistory() = ytLibraryDao.clearWatchHistory()

    suspend fun clearLocalPlaybackHistory() = playbackHistoryDao.clearAll()

    private fun FavoriteTrackEntity.toAudioTrack() = AudioTrack(
        id = trackId, title = title, artist = artist, album = album, albumId = 0L,
        durationMs = durationMs, contentUri = Uri.parse(contentUri),
        artworkUri = artworkUri?.let { Uri.parse(it) },
        folderName = "Favorites", folderPath = "Favorites", dateAddedSec = addedAt / 1000L
    )

    private fun PlaylistTrackEntity.toAudioTrack() = AudioTrack(
        id = trackId, title = title, artist = artist, album = album, albumId = 0L,
        durationMs = durationMs, contentUri = Uri.parse(contentUri),
        artworkUri = artworkUri?.let { Uri.parse(it) },
        folderName = "Playlist", folderPath = "Playlist", dateAddedSec = addedAt / 1000L
    )

    private fun PlaybackHistoryEntity.toAudioTrack() = AudioTrack(
        id = trackId, title = title, artist = artist, album = album, albumId = 0L,
        durationMs = durationMs, contentUri = Uri.parse(contentUri),
        artworkUri = artworkUri?.let { Uri.parse(it) },
        folderName = "History", folderPath = "History", dateAddedSec = lastPlayedAt / 1000L
    )

    private fun YouTubeHistoryEntity.toYouTubeItem() = YouTubeItem(
        id = videoId, type = YouTubeItemType.VIDEO, title = title,
        channelId = channelId, channelTitle = channelTitle, description = "",
        thumbnailUrl = thumbnailUrl, publishedAt = publishedAt
    )

    private fun WatchLaterEntity.toYouTubeItem() = YouTubeItem(
        id = videoId, type = YouTubeItemType.VIDEO, title = title,
        channelId = channelId, channelTitle = channelTitle, description = "",
        thumbnailUrl = thumbnailUrl, publishedAt = publishedAt
    )

    private fun SavedVideoEntity.toYouTubeItem() = YouTubeItem(
        id = videoId, type = YouTubeItemType.VIDEO, title = title,
        channelId = channelId, channelTitle = channelTitle, description = "",
        thumbnailUrl = thumbnailUrl, publishedAt = publishedAt
    )
}
