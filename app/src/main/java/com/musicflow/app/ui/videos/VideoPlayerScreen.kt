package com.musicflow.app.ui.videos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.ui.components.YouTubeListRow
import kotlinx.coroutines.launch

@Composable
fun VideoPlayerDetailsPanel(
    queue: List<YouTubeItem>,
    currentIndex: Int,
    isPlaying: Boolean,
    container: AppContainer,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    val item = queue.getOrNull(safeIndex) ?: return
    val scope = rememberCoroutineScope()

    val hasPrevious = safeIndex > 0
    val hasNext = safeIndex < queue.lastIndex

    val isWatchLater by container.libraryRepository.observeIsWatchLater(item.id).collectAsStateWithLifecycle(initialValue = false)
    val isSaved by container.libraryRepository.observeIsSavedVideo(item.id).collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(item.id) {
        container.libraryRepository.recordYouTubeWatch(item)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = onPrevious, enabled = hasPrevious) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", modifier = Modifier.size(34.dp))
                }

                FilledIconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(onClick = onStop) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(32.dp))
                }

                IconButton(onClick = onNext, enabled = hasNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", modifier = Modifier.size(34.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header_meta") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = item.title, style = MaterialTheme.typography.titleLarge)

                    Text(
                        text = buildString {
                            append(item.channelTitle.ifBlank { "YouTube" })
                            if (item.publishedAt.isNotBlank()) {
                                append(" • ")
                                append(item.publishedAt)
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isWatchLater,
                            onClick = { scope.launch { container.libraryRepository.toggleWatchLater(item, isWatchLater) } },
                            label = { Text("Watch Later") },
                            leadingIcon = { Icon(Icons.Rounded.WatchLater, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                        FilterChip(
                            selected = isSaved,
                            onClick = { scope.launch { container.libraryRepository.toggleSavedVideo(item, isSaved) } },
                            label = { Text(if (isSaved) "Saved" else "Save") },
                            leadingIcon = {
                                Icon(
                                    if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }

            if (queue.size > 1) {
                item(key = "hdr_up_next") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Up Next (${queue.size} tracks)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                itemsIndexed(queue, key = { idx, qItem -> "q_${idx}_${qItem.id}" }) { idx, qItem ->
                    val isCurrent = idx == safeIndex
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectIndex(idx) },
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ) {
                        YouTubeListRow(
                            item = qItem,
                            onClick = { onSelectIndex(idx) }
                        )
                    }
                }
            }
        }
    }
}
