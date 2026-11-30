package com.musicflow.app.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.Playlist
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.TrackArtwork
import com.musicflow.app.ui.components.YouTubeListRow
import com.musicflow.app.utilities.TimeFormatter

private enum class LibraryTab(val label: String) {
    PLAYLISTS("Playlists"),
    FAVORITES("Favorites"),
    RECENT("Recent"),
    WATCH_LATER("Watch Later"),
    SAVED("Saved Videos"),
    HISTORY("Watched"),
    CHANNELS("Channels")
}

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenFullPlayer: () -> Unit,
    onOpenYouTubeItem: (YouTubeItem, List<YouTubeItem>, Int) -> Unit
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val watchLater by viewModel.watchLater.collectAsStateWithLifecycle()
    val savedVideos by viewModel.savedVideos.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val favoriteChannels by viewModel.favoriteChannels.collectAsStateWithLifecycle()
    val stats by viewModel.playbackStats.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(LibraryTab.PLAYLISTS) }
    var activePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Playlist") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, placeholder = { Text("Playlist name") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) { viewModel.createPlaylist(name); showCreateDialog = false }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    playlistToRename?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { playlistToRename = null },
            title = { Text("Rename Playlist") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) { viewModel.renamePlaylist(target.id, newName); playlistToRename = null }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { playlistToRename = null }) { Text("Cancel") } }
        )
    }

    activePlaylist?.let { pl ->
        val plTracks by viewModel.observePlaylistTracks(pl.id).collectAsStateWithLifecycle(initialValue = emptyList())
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { activePlaylist = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text(text = pl.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (plTracks.isEmpty()) {
                EmptyStateView(Icons.AutoMirrored.Rounded.QueueMusic, "Playlist is Empty", "Open the Music tab and tap the 3-dot menu on any song to add it here.")
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                    itemsIndexed(plTracks, key = { _, t -> t.id }) { idx, track ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.playTracks(plTracks, idx); onOpenFullPlayer() }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(artworkUri = track.artworkUri?.toString(), size = 46.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.removeTrackFromPlaylist(pl.id, track.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove song")
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "Library", style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = { showCreateDialog = true }) { Icon(Icons.Rounded.Add, contentDescription = "Create playlist") }
        }

        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceAround) {
                StatCell("${stats.totalLocalPlays}", "Plays")
                StatCell(TimeFormatter.formatListeningSummary(stats.totalListeningMs), "Listened")
                StatCell("${stats.playlistCount}", "Playlists")
                StatCell("${stats.youtubeWatchedCount}", "Watched")
            }
        }

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LibraryTab.entries) { tab ->
                FilterChip(selected = selectedTab == tab, onClick = { selectedTab = tab }, label = { Text(tab.label) })
            }
        }

        when (selectedTab) {
            LibraryTab.PLAYLISTS -> {
                if (playlists.isEmpty()) {
                    EmptyStateView(Icons.AutoMirrored.Rounded.QueueMusic, "No Playlists Yet", "Create offline local playlists without needing an account.", "Create Playlist", { showCreateDialog = true })
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            Row(modifier = Modifier.fillMaxWidth().clickable { activePlaylist = pl }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text("${pl.trackCount} songs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { playlistToRename = pl }) { Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist") }
                                IconButton(onClick = { viewModel.deletePlaylist(pl.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist") }
                            }
                        }
                    }
                }
            }
            LibraryTab.FAVORITES -> {
                if (favorites.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Favorite, "No Favorite Songs", "Mark local songs as favorites to quickly play them offline.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(favorites, key = { _, t -> t.id }) { idx, track ->
                            Row(modifier = Modifier.fillMaxWidth().clickable { viewModel.playTracks(favorites, idx); onOpenFullPlayer() }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                TrackArtwork(artworkUri = track.artworkUri?.toString(), size = 46.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            LibraryTab.RECENT -> {
                if (recentlyPlayed.isEmpty()) {
                    EmptyStateView(Icons.Rounded.History, "No Recent Local Plays", "Tracks you play will be recorded locally here.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(recentlyPlayed, key = { _, t -> t.id }) { idx, track ->
                            Row(modifier = Modifier.fillMaxWidth().clickable { viewModel.playTracks(recentlyPlayed, idx); onOpenFullPlayer() }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                TrackArtwork(artworkUri = track.artworkUri?.toString(), size = 46.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            LibraryTab.WATCH_LATER -> {
                if (watchLater.isEmpty()) {
                    EmptyStateView(Icons.Rounded.WatchLater, "Watch Later is Empty", "Bookmark YouTube video references to watch later.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(watchLater, key = { idx, it -> "wl_${idx}_${it.id}" }) { idx, item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                YouTubeListRow(item = item, onClick = { onOpenYouTubeItem(item, watchLater, idx) }, modifier = Modifier.weight(1f))
                                IconButton(onClick = { viewModel.removeFromWatchLater(item) }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove") }
                            }
                        }
                    }
                }
            }
            LibraryTab.SAVED -> {
                if (savedVideos.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Bookmark, "No Saved Videos", "Save YouTube video references while watching to keep them organized here.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(savedVideos, key = { idx, it -> "sv_${idx}_${it.id}" }) { idx, item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                YouTubeListRow(item = item, onClick = { onOpenYouTubeItem(item, savedVideos, idx) }, modifier = Modifier.weight(1f))
                                IconButton(onClick = { viewModel.removeSavedVideo(item) }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove") }
                            }
                        }
                    }
                }
            }
            LibraryTab.HISTORY -> {
                if (watchHistory.isEmpty()) {
                    EmptyStateView(Icons.Rounded.History, "No Viewing History", "YouTube videos you watch are saved locally by video ID & metadata only.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(watchHistory, key = { idx, it -> "wh_${idx}_${it.id}" }) { idx, item ->
                            YouTubeListRow(item = item, onClick = { onOpenYouTubeItem(item, watchHistory, idx) })
                        }
                    }
                }
            }
            LibraryTab.CHANNELS -> {
                if (favoriteChannels.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Subscriptions, "No Favorite Channels", "Follow channels from the video player to access them quickly.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(favoriteChannels, key = { idx, it -> "fc_${idx}_${it.id}" }) { idx, channel ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                YouTubeListRow(item = channel, onClick = { onOpenYouTubeItem(channel, favoriteChannels, idx) }, modifier = Modifier.weight(1f))
                                IconButton(onClick = { viewModel.removeFavoriteChannel(channel) }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove channel") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
