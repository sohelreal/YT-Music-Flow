package com.musicflow.app.data

import android.net.Uri
import com.musicflow.app.domain.Album
import com.musicflow.app.domain.Artist
import com.musicflow.app.domain.AudioFolder
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MusicRepository(private val scanner: LocalAudioScanner) {

    private val _tracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val importedTracks = mutableListOf<AudioTrack>()

    suspend fun refreshLocalMusic() {
        _isScanning.value = true
        try {
            val scanned = scanner.scanMediaStoreAudio()
            val merged = (importedTracks + scanned).distinctBy { it.contentUri.toString() }
            _tracks.value = merged
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun importAudioUri(uri: Uri): AudioTrack? {
        val track = scanner.inspectSafAudioUri(uri) ?: return null
        if (importedTracks.none { it.contentUri == uri }) {
            importedTracks.add(0, track)
        }
        _tracks.update { current ->
            (listOf(track) + current).distinctBy { it.contentUri.toString() }
        }
        return track
    }

    fun sortTracks(list: List<AudioTrack>, order: SortOrder): List<AudioTrack> {
        return when (order) {
            SortOrder.TITLE -> list.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> list.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            SortOrder.ALBUM -> list.sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))
            SortOrder.DATE_ADDED -> list.sortedByDescending { it.dateAddedSec }
        }
    }

    fun getAlbums(tracks: List<AudioTrack>): List<Album> {
        return tracks.groupBy { it.albumId to it.album }
            .map { (key, group) ->
                Album(
                    id = key.first,
                    name = key.second,
                    artist = group.firstOrNull()?.artist ?: "Unknown Artist",
                    artworkUri = group.firstOrNull { it.artworkUri != null }?.artworkUri,
                    trackCount = group.size
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun getArtists(tracks: List<AudioTrack>): List<Artist> {
        return tracks.groupBy { it.artist }
            .map { (artistName, group) ->
                Artist(
                    name = artistName,
                    trackCount = group.size,
                    albumCount = group.map { it.album }.distinct().size
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun getFolders(tracks: List<AudioTrack>): List<AudioFolder> {
        return tracks.groupBy { it.folderPath }
            .map { (path, group) ->
                AudioFolder(
                    name = group.firstOrNull()?.folderName ?: path,
                    path = path,
                    trackCount = group.size
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun searchLocalTracks(query: String): List<AudioTrack> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return emptyList()
        return _tracks.value.filter { track ->
            track.title.lowercase().contains(trimmed) ||
                track.artist.lowercase().contains(trimmed) ||
                track.album.lowercase().contains(trimmed) ||
                track.folderName.lowercase().contains(trimmed)
        }
    }
}
