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
import com.musicflow.app.domain.YouTubeItemType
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
    onOpenYouTubeItem: (YouTubeItem, List<YouTubeItem>, Int) -> Unit,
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
            items(SearchFilter.entries, key = { "filter_${it.name}" }) { filter ->
                FilterChip(selected = uiState.filter == filter, onClick = { viewModel.selectFilter(filter) }, label = { Text(filter.label) })
            }
        }

        if (!uiState.hasSearched) {
            val historySet = history.map { it.lowercase() }.toSet()
            val filteredSuggestions = uiState.suggestions.filter { it.lowercase() !in historySet }

            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                if (history.isNotEmpty()) {
                    item(key = "hdr_history") {
                        SectionHeader(title = "Recent Searches", actionLabel = "Clear All", onActionClick = viewModel::clearHistory)
                    }
                    itemsIndexed(history, key = { idx, item -> "hist_${idx}_${item}" }) { _, item ->
                        Row(modifier = Modifier.fillMaxWidth().clickable { viewModel.executeSearch(item) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(item, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { viewModel.deleteHistoryItem(item) }) { Icon(Icons.Rounded.Close, contentDescription = "Remove search") }
                        }
                    }
                }
                if (filteredSuggestions.isNotEmpty()) {
                    item(key = "hdr_suggestions") { SectionHeader(title = "Suggestions") }
                    itemsIndexed(filteredSuggestions, key = { idx, suggestion -> "sugg_${idx}_${suggestion}" }) { _, suggestion ->
                        Row(modifier = Modifier.fillMaxWidth().clickable { viewModel.executeSearch(suggestion) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(suggestion, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        } else {
            val showLocal = uiState.filter == SearchFilter.ALL || uiState.filter == SearchFilter.MUSIC || uiState.filter == SearchFilter.PLAYLISTS
            val videoOnlyResults = uiState.youtubeItems.filter { it.type == YouTubeItemType.VIDEO }

            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                if (showLocal && uiState.localTracks.isNotEmpty()) {
                    item(key = "hdr_local_songs") { SectionHeader(title = "Local Songs (${uiState.localTracks.size})") }
                    itemsIndexed(uiState.localTracks.take(10), key = { idx, t -> "local_${idx}_${t.id}" }) { idx, track ->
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
                    item(key = "hdr_local_artists") { SectionHeader(title = "Local Artists") }
                    itemsIndexed(uiState.localArtists.take(5), key = { idx, it -> "artist_${idx}_${it.name}" }) { _, artist ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("${artist.name} (${artist.trackCount} songs)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (showLocal && uiState.localAlbums.isNotEmpty()) {
                    item(key = "hdr_local_albums") { SectionHeader(title = "Local Albums") }
                    itemsIndexed(uiState.localAlbums.take(5), key = { idx, it -> "album_${idx}_${it.id}_${it.name}" }) { _, album ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("${album.name} • ${album.artist}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                if (showLocal && uiState.localPlaylists.isNotEmpty()) {
                    item(key = "hdr_local_playlists") { SectionHeader(title = "Local Playlists") }
                    itemsIndexed(uiState.localPlaylists, key = { idx, it -> "pl_${idx}_${it.id}" }) { _, pl ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("${pl.name} (${pl.trackCount} songs)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                item(key = "hdr_youtube") { SectionHeader(title = "YouTube Results") }

                when {
                    uiState.isLoadingYouTube -> {
                        item(key = "yt_loading") { Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    }
                    uiState.youtubeError != null -> {
                        item(key = "yt_error") {
                            ErrorRetryView(
                                message = uiState.youtubeError.orEmpty(),
                                errorType = uiState.youtubeErrorType,
                                onRetry = { viewModel.executeSearch() },
                                onOpenSettings = onOpenSettings
                            )
                        }
                    }
                    uiState.youtubeItems.isEmpty() -> {
                        item(key = "yt_empty") { EmptyStateView(Icons.Rounded.Search, "No YouTube Matches", "Try a different keyword or filter.", "Retry", { viewModel.executeSearch() }) }
                    }
                    else -> {
                        itemsIndexed(uiState.youtubeItems, key = { idx, it -> "yt_${idx}_${it.type}_${it.id}" }) { _, item ->
                            YouTubeListRow(
                                item = item,
                                onClick = {
                                    val videoIdx = videoOnlyResults.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                    onOpenYouTubeItem(item, videoOnlyResults, videoIdx)
                                },
                                onWatchLaterClick = { viewModel.saveWatchLater(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}
