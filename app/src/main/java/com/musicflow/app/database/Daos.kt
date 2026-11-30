package com.musicflow.app.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class PlaylistWithCountRow(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackCount: Int
)

@Dao
interface FavoriteTrackDao {
    @Query("SELECT * FROM favorite_tracks ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteTrackEntity>>

    @Query("SELECT trackId FROM favorite_tracks")
    fun observeFavoriteIds(): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM favorite_tracks")
    fun observeCount(): Flow<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE trackId = :trackId)")
    suspend fun isFavorite(trackId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteTrackEntity)

    @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
    suspend fun deleteById(trackId: Long)
}

@Dao
interface PlaylistDao {
    @Query(
        "SELECT p.id, p.name, p.createdAt, COUNT(pt.trackId) AS trackCount " +
        "FROM playlists p LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId " +
        "GROUP BY p.id ORDER BY p.createdAt DESC"
    )
    fun observePlaylistsWithCount(): Flow<List<PlaylistWithCountRow>>

    @Query("SELECT COUNT(*) FROM playlists")
    fun observePlaylistCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC, addedAt ASC")
    fun observeTracksForPlaylist(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTrackToPlaylist(track: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)
}

@Dao
interface PlaybackHistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history WHERE trackId = :trackId")
    suspend fun getByTrackId(trackId: Long): PlaybackHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlaybackHistoryEntity)

    @Query("SELECT COALESCE(SUM(playCount), 0) FROM playback_history")
    fun observeTotalPlays(): Flow<Int>

    @Query("SELECT COALESCE(SUM(totalListeningMs), 0) FROM playback_history")
    fun observeTotalListeningMs(): Flow<Long>

    @Query("DELETE FROM playback_history")
    suspend fun clearAll()
}

@Dao
interface YouTubeLibraryDao {
    @Query("SELECT * FROM youtube_watch_history ORDER BY watchedAt DESC LIMIT :limit")
    fun observeWatchHistory(limit: Int = 50): Flow<List<YouTubeHistoryEntity>>

    @Query("SELECT COUNT(*) FROM youtube_watch_history")
    fun observeWatchHistoryCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchHistory(entity: YouTubeHistoryEntity)

    @Query("DELETE FROM youtube_watch_history")
    suspend fun clearWatchHistory()

    @Query("SELECT * FROM youtube_watch_later ORDER BY addedAt DESC")
    fun observeWatchLater(): Flow<List<WatchLaterEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM youtube_watch_later WHERE videoId = :videoId)")
    fun observeIsWatchLater(videoId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addWatchLater(entity: WatchLaterEntity)

    @Query("DELETE FROM youtube_watch_later WHERE videoId = :videoId")
    suspend fun removeWatchLater(videoId: String)

    @Query("SELECT * FROM youtube_saved_videos ORDER BY savedAt DESC")
    fun observeSavedVideos(): Flow<List<SavedVideoEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM youtube_saved_videos WHERE videoId = :videoId)")
    fun observeIsSaved(videoId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSavedVideo(entity: SavedVideoEntity)

    @Query("DELETE FROM youtube_saved_videos WHERE videoId = :videoId")
    suspend fun removeSavedVideo(videoId: String)

    @Query("SELECT * FROM youtube_favorite_channels ORDER BY addedAt DESC")
    fun observeFavoriteChannels(): Flow<List<FavoriteChannelEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM youtube_favorite_channels WHERE channelId = :channelId)")
    fun observeIsFavoriteChannel(channelId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteChannel(entity: FavoriteChannelEntity)

    @Query("DELETE FROM youtube_favorite_channels WHERE channelId = :channelId")
    suspend fun removeFavoriteChannel(channelId: String)
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface YouTubeCacheDao {
    @Query("SELECT * FROM youtube_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun get(key: String): YouTubeCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: YouTubeCacheEntity)

    @Query("DELETE FROM youtube_cache WHERE cachedAt < :cutoffMs")
    suspend fun evictOlderThan(cutoffMs: Long)

    @Query("DELETE FROM youtube_cache")
    suspend fun clearAll()
}
