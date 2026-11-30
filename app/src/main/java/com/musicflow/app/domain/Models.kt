package com.musicflow.app.domain

import android.net.Uri

enum class AppThemeMode(val key: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    AMOLED("amoled", "AMOLED Black");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class SortOrder(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DATE_ADDED("Recently Added")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    MUSIC("Music"),
    VIDEOS("Videos"),
    MOVIES("Movies"),
    DRAMA("Drama"),
    CHANNELS("Channels"),
    PLAYLISTS("Playlists")
}

enum class YouTubeItemType(val apiValue: String) {
    VIDEO("video"),
    CHANNEL("channel"),
    PLAYLIST("playlist")
}

data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val artworkUri: Uri?,
    val folderName: String,
    val folderPath: String,
    val dateAddedSec: Long,
    val mimeType: String = "audio/*"
)

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val artworkUri: Uri?,
    val trackCount: Int
)

data class Artist(
    val name: String,
    val trackCount: Int,
    val albumCount: Int
)

data class AudioFolder(
    val name: String,
    val path: String,
    val trackCount: Int
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackCount: Int = 0
)

data class YouTubeItem(
    val id: String,
    val type: YouTubeItemType,
    val title: String,
    val channelId: String,
    val channelTitle: String,
    val description: String,
    val thumbnailUrl: String,
    val publishedAt: String,
    val isLive: Boolean = false
)

data class YouTubePage(
    val items: List<YouTubeItem>,
    val nextPageToken: String? = null,
    val fromCache: Boolean = false
)

enum class YouTubeErrorType {
    MISSING_API_KEY,
    QUOTA_EXCEEDED,
    INVALID_API_KEY,
    NETWORK_ERROR,
    UNKNOWN
}

sealed class YouTubeResult<out T> {
    data class Success<T>(val data: T) : YouTubeResult<T>()
    data class Error(val type: YouTubeErrorType, val message: String) : YouTubeResult<Nothing>()
}

data class LanguageOption(
    val code: String,
    val name: String,
    val nativeName: String,
    val regionCode: String,
    val defaultMusicQuery: String,
    val defaultVideoQuery: String
)

data class CategoryItem(
    val id: String,
    val title: String,
    val query: String,
    val languageCode: String,
    val isLive: Boolean = false,
    val itemType: YouTubeItemType = YouTubeItemType.VIDEO
)

data class HomeSectionConfig(
    val id: String,
    val title: String,
    val query: String,
    val languageCode: String = "en",
    val isLive: Boolean = false,
    val useTrendingMusicChart: Boolean = false,
    val itemType: YouTubeItemType = YouTubeItemType.VIDEO
)

data class PlaybackState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long = 0L,
    val audioSessionId: Int = 0
)

data class PlaybackStats(
    val totalLocalPlays: Int = 0,
    val totalListeningMs: Long = 0L,
    val favoriteCount: Int = 0,
    val playlistCount: Int = 0,
    val youtubeWatchedCount: Int = 0
)

data class EqualizerBandInfo(
    val index: Short,
    val centerFreqHz: Int,
    val levelMillibels: Short
)

data class EqualizerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val minLevelMillibels: Short = -1500,
    val maxLevelMillibels: Short = 1500,
    val bands: List<EqualizerBandInfo> = emptyList(),
    val presetNames: List<String> = emptyList(),
    val currentPreset: Int = -1
)
