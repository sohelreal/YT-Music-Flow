package com.musicflow.app.ui.videos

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubeItemType
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.ErrorRetryView
import com.musicflow.app.ui.components.YouTubeListRow
import com.musicflow.app.utilities.DiscoveryCatalog

@Composable
fun VideosScreen(
    viewModel: VideosViewModel,
    onOpenVideo: (YouTubeItem, List<YouTubeItem>, Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (uiState.activeCollectionTitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = viewModel::clearActiveCollection) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(text = uiState.activeCollectionTitle.orEmpty(), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Text(text = "Videos & Discovery", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            }

            Row {
                IconButton(onClick = onOpenSearch) { Icon(Icons.Rounded.Search, contentDescription = "Search videos") }
                IconButton(onClick = viewModel::retry) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") }
            }
        }

        if (uiState.activeCollectionTitle == null) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DiscoveryCatalog.supportedLanguages, key = { it.code }) { lang ->
                    FilterChip(
                        selected = uiState.selectedLanguage.code == lang.code,
                        onClick = { viewModel.selectLanguage(lang) },
                        label = { Text(if (lang.nativeName == lang.name) lang.name else "${lang.name} (${lang.nativeName})") }
                    )
                }
            }

            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = uiState.selectedCategory.id == cat.id,
                        onClick = { viewModel.selectCategory(cat) },
                        label = { Text(cat.title) }
                    )
                }
            }
        }

        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            uiState.errorMessage != null && uiState.items.isEmpty() -> {
                ErrorRetryView(
                    message = uiState.errorMessage.orEmpty(),
                    errorType = uiState.errorType,
                    onRetry = viewModel::retry,
                    onOpenSettings = onOpenSettings
                )
            }
            uiState.items.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "No Videos Found",
                    subtitle = "Try selecting a different language or category.",
                    actionLabel = "Retry",
                    onAction = viewModel::retry
                )
            }
            else -> {
                val videoQueue = uiState.items.filter { it.type == YouTubeItemType.VIDEO }
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
                    itemsIndexed(uiState.items, key = { idx, it -> "vid_${idx}_${it.type}_${it.id}" }) { _, item ->
                        YouTubeListRow(
                            item = item,
                            onClick = {
                                when (item.type) {
                                    YouTubeItemType.VIDEO -> {
                                        val vIdx = videoQueue.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                        onOpenVideo(item, videoQueue, vIdx)
                                    }
                                    YouTubeItemType.CHANNEL -> viewModel.browseChannel(item.id, item.title)
                                    YouTubeItemType.PLAYLIST -> viewModel.browsePlaylist(item.id, item.title)
                                }
                            },
                            onWatchLaterClick = { viewModel.saveToWatchLater(item) }
                        )
                    }

                    if (uiState.nextPageToken != null) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                if (uiState.isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                } else {
                                    OutlinedButton(onClick = viewModel::loadMore) { Text("Load More Results") }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}
