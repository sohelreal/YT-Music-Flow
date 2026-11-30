package com.musicflow.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.R
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.ui.components.ErrorRetryView
import com.musicflow.app.ui.components.SectionHeader
import com.musicflow.app.ui.components.TrackArtwork
import com.musicflow.app.ui.components.YouTubeHorizontalCard

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSearch: () -> Unit,
    onOpenMusicTab: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenYouTubeItem: (YouTubeItem, List<YouTubeItem>, Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val recentlyWatched by viewModel.recentlyWatched.collectAsStateWithLifecycle()

    val displayedSections = if (uiState.activeCategoryFilter == null) {
        uiState.sections
    } else {
        uiState.sections.filter { it.config.id == uiState.activeCategoryFilter }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = { viewModel.refreshApiKeyAndLoadInitial(forceRefresh = true) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh dashboard")
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(onClick = onOpenSearch),
                color = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 2.dp
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Rounded.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = uiState.activeCategoryFilter == null, onClick = { viewModel.selectCategoryFilter(null) }, label = { Text("All") })
                }
                items(uiState.sections, key = { it.config.id }) { sec ->
                    FilterChip(
                        selected = uiState.activeCategoryFilter == sec.config.id,
                        onClick = { viewModel.selectCategoryFilter(sec.config.id) },
                        label = { Text(sec.config.title) }
                    )
                }
            }
        }

        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played", actionLabel = "All Music", onActionClick = onOpenMusicTab)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(recentlyPlayed.take(12), key = { _, t -> t.id }) { idx, track ->
                        RecentTrackCard(track = track, onClick = { viewModel.playLocalTrack(recentlyPlayed, idx) })
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (recentlyWatched.isNotEmpty()) {
            item {
                SectionHeader(title = "Continue Watching")
                val recentList = recentlyWatched.take(10)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(recentList, key = { idx, video -> "rw_${idx}_${video.id}" }) { idx, video ->
                        YouTubeHorizontalCard(item = video, onClick = { onOpenYouTubeItem(video, recentList, idx) })
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (!uiState.apiKeyConfigured) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(text = "YouTube Discovery Needs an API Key", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Local offline music playback works immediately. To browse official YouTube music, dramas, movies, podcasts, and live streams, configure your free YouTube Data API v3 key in Settings or local.properties.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onOpenSettings) { Text("Configure API Key") }
                            OutlinedButton(onClick = onOpenMusicTab) {
                                Icon(Icons.Rounded.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play Local Music")
                            }
                        }
                    }
                }
            }
        } else {
            items(displayedSections, key = { it.config.id }) { section ->
                SectionHeader(
                    title = section.config.title,
                    actionLabel = if (!section.hasLoaded && !section.isLoading) "Load" else "Refresh",
                    onActionClick = { viewModel.loadSection(section.config.id, forceRefresh = section.hasLoaded) }
                )

                when {
                    section.isLoading -> {
                        Box(modifier = Modifier.fillMaxWidth().height(130.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                    section.errorMessage != null -> {
                        ErrorRetryView(
                            message = section.errorMessage,
                            errorType = section.errorType,
                            onRetry = { viewModel.loadSection(section.config.id, forceRefresh = true) },
                            onOpenSettings = onOpenSettings
                        )
                    }
                    !section.hasLoaded -> {
                        OutlinedButton(
                            onClick = { viewModel.loadSection(section.config.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        ) { Text("Load ${section.config.title}") }
                    }
                    section.items.isEmpty() -> {
                        Text(
                            text = "No results returned for ${section.config.title}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    else -> {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(section.items, key = { idx, ytItem -> "${section.config.id}_${idx}_${ytItem.id}" }) { idx, ytItem ->
                                YouTubeHorizontalCard(item = ytItem, onClick = { onOpenYouTubeItem(ytItem, section.items, idx) })
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun RecentTrackCard(track: AudioTrack, onClick: () -> Unit) {
    Column(modifier = Modifier.width(126.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
        TrackArtwork(artworkUri = track.artworkUri?.toString(), size = 126.dp, cornerRadius = 12.dp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(text = track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
