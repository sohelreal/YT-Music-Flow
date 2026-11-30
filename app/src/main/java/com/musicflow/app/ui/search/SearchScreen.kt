package com.musicflow.app.ui.search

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.SearchFilter
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.ErrorRetryView
import com.musicflow.app.ui.components.SectionHeader
import com.musicflow.app.ui.components.TrackArtwork
import com.musicflow.app.ui.components.YouTubeListRow

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onOpenYouTubeItem: (YouTubeItem) -> Unit,
    onOpenSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text("Songs, artists, videos, channels...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.executeSearch() }),
                trailingIcon = {
                    Row {
                        if (uiState.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onQueryChange("") }) { Icon(Icons.Rounded.Clear, contentDescription = "Clear") }
                        }
                        IconButton(onClick = { viewModel.executeSearch() }) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SearchFilter.entries) { filter ->
                FilterChip(selected = uiState.filter == filter, onClick = { viewModel.selectFilter(filter) }, label = { Text(filter.label) })
            }
        }

        if (!uiState.hasSearched) {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                if (history.isNotEmpty()) {
                    item { SectionHeader(title = "Recent Searches", actionLabel = "Clear All", onActionClick = viewModel::clearHistory) }
                    items(history, key = { it }) { item ->
                        Row(modifier = Modifier.fillMaxWidth().clickable { viewModel.executeSearch(item) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(item, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { viewModel.deleteHistoryItem(item) }) { Icon(Icons.Rounded.Close, contentDescription = "Remove search") }
                        }
                    }
                }
                item { SectionHeader(title = "Suggestions") }
                items(uiState.suggestions, key = { it }) { suggestion ->
                    Row(modifier = Modifier.fillMaxWidth().clickable { viewModel.executeSearch(suggestion) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(suggestion, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        } else {
            val showLocal = uiState.filter == SearchFilter.ALL || uiState.filter == SearchFilter.MUSIC || uiState.filter == SearchFilter.PLAYLISTS

            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                if (showLocal && uiState.localTracks.isNotEmpty()) {
                    item { SectionHeader(title = "Local Songs (${uiState.localTracks.size})") }
                    itemsIndexed(uiState.localTracks.take(10), key = { _, t -> "local_${t.id}" }) { idx, track ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.playLocalTrack(uiState.localTracks, idx); onOpenFullPlayer() }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(artworkUri = track.artworkUri?.toString(), size = 44.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${track.artist} • ${track.album}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                if (showLocal && uiState.localArtists.isNotEmpty()) {
                    item { SectionHeader(title = "Local Artists") }
                    items(uiState.localArtists.take(5), key = { "artist_${it.name}" }) { artist ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("${artist.name} (${artist.trackCount} songs)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (showLocal && uiState.localAlbums.isNotEmpty()) {
                    item { SectionHeader(title = "Local Albums") }
                    items(uiState.localAlbums.take(5), key = { "album_${it.id}_${it.name}" }) { album ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("${album.name} • ${album.artist}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (showLocal && uiState.localPlaylists.isNotEmpty()) {
                    item { SectionHeader(title = "Local Playlists") }
                    items(uiState.localPlaylists, key = { "pl_${it.id}" }) { pl ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("${pl.name} (${pl.trackCount} songs)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                item { SectionHeader(title = "YouTube Results") }

                when {
                    uiState.isLoadingYouTube -> {
                        item { Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    }
                    uiState.youtubeError != null -> {
                        item {
                            ErrorRetryView(
                                message = uiState.youtubeError.orEmpty(),
                                errorType = uiState.youtubeErrorType,
                                onRetry = { viewModel.executeSearch() },
                                onOpenSettings = onOpenSettings
                            )
                        }
                    }
                    uiState.youtubeItems.isEmpty() -> {
                        item { EmptyStateView(Icons.Rounded.Search, "No YouTube Matches", "Try a different keyword or filter.", "Retry", { viewModel.executeSearch() }) }
                    }
                    else -> {
                        items(uiState.youtubeItems, key = { "yt_${it.type}_${it.id}" }) { item ->
                            YouTubeListRow(item = item, onClick = { onOpenYouTubeItem(item) }, onWatchLaterClick = { viewModel.saveWatchLater(item) })
                        }
                    }
                }
            }
        }
    }
}
