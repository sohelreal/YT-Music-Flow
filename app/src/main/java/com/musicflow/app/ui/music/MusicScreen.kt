package com.musicflow.app.ui.music

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.PlaybackState
import com.musicflow.app.domain.SortOrder
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.ui.components.AddToPlaylistDialog
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.ErrorRetryView
import com.musicflow.app.ui.components.TrackArtwork
import com.musicflow.app.ui.components.TrackRow
import com.musicflow.app.ui.components.YouTubeListRow
import com.musicflow.app.utilities.AudioPermissionHelper
import com.musicflow.app.utilities.DiscoveryCatalog
import com.musicflow.app.utilities.ShareHelper

@Composable
fun MusicScreen(
    viewModel: MusicViewModel,
    playbackState: PlaybackState,
    onOpenFullPlayer: () -> Unit,
    onOpenYouTubeQueue: (List<YouTubeItem>, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val sourceMode by viewModel.sourceMode.collectAsStateWithLifecycle()
    val worldState by viewModel.worldMusicState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var hasPermission by remember { mutableStateOf(AudioPermissionHelper.hasAudioPermission(context)) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var trackForPlaylist by remember { mutableStateOf<AudioTrack?>(null) }
    var drillDownTitle by remember { mutableStateOf<String?>(null) }
    var drillDownTracks by remember { mutableStateOf<List<AudioTrack>>(emptyList()) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) viewModel.scanDeviceMusic()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val safAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.importAudioFile(uri)
            onOpenFullPlayer()
        }
    }

    LaunchedEffect(sourceMode) {
        if (sourceMode == MusicSourceMode.WORLD_HITS) {
            viewModel.ensureWorldMusicLoaded()
        }
    }

    LaunchedEffect(hasPermission, sourceMode) {
        if (sourceMode != MusicSourceMode.LOCAL_DEVICE) return@LaunchedEffect
        if (hasPermission) viewModel.scanDeviceMusic()
        if (AudioPermissionHelper.requiresNotificationPermission() &&
            !AudioPermissionHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    trackForPlaylist?.let { selectedTrack ->
        AddToPlaylistDialog(
            playlists = uiState.playlists,
            onDismiss = { trackForPlaylist = null },
            onSelectPlaylist = { pid -> viewModel.addToPlaylist(pid, selectedTrack) },
            onCreateAndAdd = { name -> viewModel.createPlaylistAndAdd(name, selectedTrack) }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (sourceMode == MusicSourceMode.LOCAL_DEVICE && drillDownTitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = { drillDownTitle = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(text = drillDownTitle.orEmpty(), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(text = "Music", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            }

            Row {
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search music")
                }
                if (sourceMode == MusicSourceMode.LOCAL_DEVICE) {
                    IconButton(onClick = { safAudioPicker.launch(arrayOf("audio/*")) }) {
                        Icon(Icons.Rounded.Folder, contentDescription = "Open audio file")
                    }
                    Box {
                        IconButton(onClick = { sortMenuExpanded = true }) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort tracks")
                        }
                        DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(if (uiState.sortOrder == order) "${order.label} ✓" else order.label) },
                                    onClick = { sortMenuExpanded = false; viewModel.setSortOrder(order) }
                                )
                            }
                        }
                    }
                    IconButton(onClick = { viewModel.scanDeviceMusic() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan local audio")
                    }
                } else {
                    IconButton(onClick = viewModel::refreshWorldMusic) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh world music")
                    }
                }
            }
        }

        // Top Mode Switcher: World Latest Hits vs On This Phone (Offline)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MusicSourceMode.entries.forEach { mode ->
                FilterChip(
                    selected = sourceMode == mode,
                    onClick = {
                        drillDownTitle = null
                        viewModel.setSourceMode(mode)
                    },
                    label = { Text(mode.label) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (mode == MusicSourceMode.WORLD_HITS) Icons.Rounded.Public else Icons.Rounded.Audiotrack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }

        if (sourceMode == MusicSourceMode.WORLD_HITS) {
            // World Music Region / Genre Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(DiscoveryCatalog.worldMusicRegions, key = { "region_${it.id}" }) { region ->
                    FilterChip(
                        selected = worldState.selectedRegion.id == region.id,
                        onClick = { viewModel.selectWorldRegion(region) },
                        label = { Text(region.label) }
                    )
                }
            }

            when {
                worldState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                worldState.errorMessage != null && worldState.tracks.isEmpty() -> {
                    ErrorRetryView(
                        message = worldState.errorMessage.orEmpty(),
                        errorType = worldState.errorType,
                        onRetry = viewModel::refreshWorldMusic,
                        onOpenSettings = onOpenSettings
                    )
                }
                worldState.tracks.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Rounded.Public,
                        title = "No Music Found",
                        subtitle = "Try another region or tap retry to load the latest popular songs.",
                        actionLabel = "Retry",
                        onAction = viewModel::refreshWorldMusic
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 110.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onOpenYouTubeQueue(worldState.tracks, 0) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play All (${worldState.tracks.size})")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val shuffled = worldState.tracks.shuffled()
                                        onOpenYouTubeQueue(shuffled, 0)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                            }
                        }

                        itemsIndexed(
                            items = worldState.tracks,
                            key = { idx, item -> "world_${idx}_${item.id}" }
                        ) { idx, item ->
                            YouTubeListRow(
                                item = item,
                                onClick = { onOpenYouTubeQueue(worldState.tracks, idx) },
                                onWatchLaterClick = { viewModel.saveOnlineTrackWatchLater(item) }
                            )
                        }

                        if (worldState.nextPageToken != null) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (worldState.isLoadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                    } else {
                                        OutlinedButton(onClick = viewModel::loadMoreWorldMusic) {
                                            Text("Load More Songs")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        // ---------------- LOCAL DEVICE OFFLINE MUSIC ----------------
        if (!hasPermission && uiState.tracks.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Audiotrack,
                title = "Offline Background Music",
                subtitle = "Grant audio permission to play MP3, M4A, AAC, FLAC, and WAV files from your phone in the background with screen off, or pick an audio file directly.",
                actionLabel = "Grant Audio Access",
                onAction = { audioPermissionLauncher.launch(AudioPermissionHelper.requiredAudioPermission()) }
            )
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                OutlinedButton(onClick = { safAudioPicker.launch(arrayOf("audio/*")) }) {
                    Text("Pick Audio File Without Permission")
                }
            }
            return
        }

        if (drillDownTitle != null) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                itemsIndexed(drillDownTracks, key = { idx, t -> "drill_${idx}_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isPlaying = playbackState.currentTrack?.id == track.id,
                        isFavorite = track.id in uiState.favoriteIds,
                        onClick = { viewModel.playTracks(drillDownTracks, idx); onOpenFullPlayer() },
                        onToggleFavorite = { viewModel.toggleFavorite(track) },
                        onPlayNext = { viewModel.playNext(track) },
                        onAddToQueue = { viewModel.addToQueue(track) },
                        onAddToPlaylist = { trackForPlaylist = track },
                        onShare = { ShareHelper.shareText(context, track.title, "${track.title} - ${track.artist}") }
                    )
                }
            }
            return
        }

        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::setSearchQuery,
            placeholder = { Text("Filter local songs, artists, albums...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear filter")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MusicTab.entries) { tab ->
                FilterChip(selected = uiState.selectedTab == tab, onClick = { viewModel.setSelectedTab(tab) }, label = { Text(tab.label) })
            }
        }

        if (uiState.isScanning) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        when (uiState.selectedTab) {
            MusicTab.SONGS -> {
                if (uiState.tracks.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Rounded.Audiotrack,
                        title = "No Local Audio Files Found",
                        subtitle = "Store MP3, M4A, AAC, FLAC, or WAV files on your phone for screen-off background playback, or switch to 'World Latest Hits' above.",
                        actionLabel = "Pick Audio File",
                        onAction = { safAudioPicker.launch(arrayOf("audio/*")) }
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Button(
                                    onClick = { viewModel.playTracks(uiState.tracks.shuffled(), 0); onOpenFullPlayer() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle All (${uiState.tracks.size})")
                                }
                            }
                        }
                        itemsIndexed(uiState.tracks, key = { idx, t -> "song_${idx}_${t.id}" }) { idx, track ->
                            TrackRow(
                                track = track,
                                isPlaying = playbackState.currentTrack?.id == track.id,
                                isFavorite = track.id in uiState.favoriteIds,
                                onClick = { viewModel.playTracks(uiState.tracks, idx); onOpenFullPlayer() },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onPlayNext = { viewModel.playNext(track) },
                                onAddToQueue = { viewModel.addToQueue(track) },
                                onAddToPlaylist = { trackForPlaylist = track },
                                onShare = { ShareHelper.shareText(context, track.title, "${track.title} - ${track.artist}") }
                            )
                        }
                    }
                }
            }
            MusicTab.ALBUMS -> {
                if (uiState.albums.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Album, "No Albums", "Local albums will appear here after scanning.")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(uiState.albums, key = { idx, it -> "alb_${idx}_${it.id}_${it.name}" }) { _, album ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    drillDownTitle = album.name
                                    drillDownTracks = uiState.tracks.filter { it.album == album.name }
                                }.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackArtwork(artworkUri = album.artworkUri?.toString(), size = 50.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(album.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${album.artist} • ${album.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            MusicTab.ARTISTS -> {
                if (uiState.artists.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Person, "No Artists", "Local artists will appear here after scanning.")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(uiState.artists, key = { idx, it -> "art_${idx}_${it.name}" }) { _, artist ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    drillDownTitle = artist.name
                                    drillDownTracks = uiState.tracks.filter { it.artist == artist.name }
                                }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(artist.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text("${artist.trackCount} songs • ${artist.albumCount} albums", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            MusicTab.FOLDERS -> {
                if (uiState.folders.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Folder, "No Audio Folders", "Audio folders on your phone will appear here.")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(uiState.folders, key = { idx, it -> "fld_${idx}_${it.path}" }) { _, folder ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    drillDownTitle = folder.name
                                    drillDownTracks = uiState.tracks.filter { it.folderPath == folder.path }
                                }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text("${folder.path} • ${folder.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            MusicTab.RECENTLY_ADDED -> {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                    itemsIndexed(uiState.recentlyAdded, key = { idx, t -> "rec_${idx}_${t.id}" }) { idx, track ->
                        TrackRow(
                            track = track,
                            isPlaying = playbackState.currentTrack?.id == track.id,
                            isFavorite = track.id in uiState.favoriteIds,
                            onClick = { viewModel.playTracks(uiState.recentlyAdded, idx); onOpenFullPlayer() },
                            onToggleFavorite = { viewModel.toggleFavorite(track) },
                            onPlayNext = { viewModel.playNext(track) },
                            onAddToQueue = { viewModel.addToQueue(track) },
                            onAddToPlaylist = { trackForPlaylist = track },
                            onShare = { ShareHelper.shareText(context, track.title, "${track.title} - ${track.artist}") }
                        )
                    }
                }
            }
            MusicTab.FAVORITES -> {
                if (uiState.favorites.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Audiotrack, "No Favorites Yet", "Tap the heart icon on any song to save it here.")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                        itemsIndexed(uiState.favorites, key = { idx, t -> "fav_${idx}_${t.id}" }) { idx, track ->
                            TrackRow(
                                track = track,
                                isPlaying = playbackState.currentTrack?.id == track.id,
                                isFavorite = true,
                                onClick = { viewModel.playTracks(uiState.favorites, idx); onOpenFullPlayer() },
                                onToggleFavorite = { viewModel.toggleFavorite(track) },
                                onPlayNext = { viewModel.playNext(track) },
                                onAddToQueue = { viewModel.addToQueue(track) },
                                onAddToPlaylist = { trackForPlaylist = track },
                                onShare = { ShareHelper.shareText(context, track.title, "${track.title} - ${track.artist}") }
                            )
                        }
                    }
                }
            }
        }
    }
}
