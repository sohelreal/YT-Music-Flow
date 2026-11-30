package com.musicflow.app.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        PlaybackHistoryEntity::class,
        YouTubeHistoryEntity::class,
        WatchLaterEntity::class,
        SavedVideoEntity::class,
        FavoriteChannelEntity::class,
        SearchHistoryEntity::class,
        YouTubeCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MusicFlowDatabase : RoomDatabase() {
    abstract fun favoriteTrackDao(): FavoriteTrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun youTubeLibraryDao(): YouTubeLibraryDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun youTubeCacheDao(): YouTubeCacheDao

    companion object {
        @Volatile
        private var INSTANCE: MusicFlowDatabase? = null

        fun getInstance(context: Context): MusicFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MusicFlowDatabase::class.java,
                    "musicflow.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
