package com.musicflow.app.ui.videos

import android.app.Activity
import android.app.PictureInPictureParams
import android.util.Rational
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.ui.components.YouTubeListRow
import com.musicflow.app.utilities.ShareHelper
import com.musicflow.app.youtube.OfficialYouTubeEmbeddedPlayer
import com.musicflow.app.youtube.YouTubePlayerHandle
import kotlinx.coroutines.launch

@Composable
fun VideoPlayerScreen(
    queue: List<YouTubeItem>,
    currentIndex: Int,
    container: AppContainer,
    isInPipMode: Boolean,
    onSelectIndex: (Int) -> Unit,
    onPipEligibilityChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenChannel: (String, String) -> Unit
) {
    val safeIndex = currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    val item = queue.getOrNull(safeIndex) ?: return

    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    val playerHandle = remember { YouTubePlayerHandle() }
    var isFullscreen by remember { mutableStateOf(false) }
    var ytPlayerState by remember(item.id) { mutableIntStateOf(1) } // 1 = playing, 2 = paused, 0 = ended, 5 = cued/stopped
    val isPlaying = ytPlayerState == 1 || ytPlayerState == 3

    val hasPrevious = safeIndex > 0
    val hasNext = safeIndex < queue.lastIndex

    val isWatchLater by container.libraryRepository.observeIsWatchLater(item.id).collectAsStateWithLifecycle(initialValue = false)
    val isSaved by container.libraryRepository.observeIsSavedVideo(item.id).collectAsStateWithLifecycle(initialValue = false)
    val isFavChannel by container.libraryRepository.observeIsFavoriteChannel(item.channelId).collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(item.id) {
        container.libraryRepository.recordYouTubeWatch(item)
    }

    LaunchedEffect(isPlaying) {
        onPipEligibilityChanged(isPlaying)
    }

    DisposableEffect(Unit) {
        onDispose {
            onPipEligibilityChanged(false)
        }
    }

    if (isInPipMode) {
        OfficialYouTubeEmbeddedPlayer(
            videoId = item.id,
            isInPipMode = true,
            playerHandle = playerHandle,
            onPlaybackStarted = { container.playerController.pause() },
            onPlayerStateChanged = { ytPlayerState = it },
            onVideoEnded = { if (hasNext) onSelectIndex(safeIndex + 1) },
            onFullscreenChanged = { isFullscreen = it },
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isFullscreen) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (queue.size > 1) {
                        Text(
                            text = "Track ${safeIndex + 1} of ${queue.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        runCatching {
                            val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                            activity?.enterPictureInPictureMode(params)
                        }
                    }
                ) {
                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture floating window")
                }
            }
        }

        OfficialYouTubeEmbeddedPlayer(
            videoId = item.id,
            isInPipMode = false,
            playerHandle = playerHandle,
            onPlaybackStarted = { container.playerController.pause() },
            onPlayerStateChanged = { ytPlayerState = it },
            onVideoEnded = { if (hasNext) onSelectIndex(safeIndex + 1) },
            onFullscreenChanged = { isFullscreen = it },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )

        if (!isFullscreen) {
            // Dedicated Transport Controls: Previous | Play/Pause | Stop | Next Track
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
                    IconButton(
                        onClick = { if (hasPrevious) onSelectIndex(safeIndex - 1) },
                        enabled = hasPrevious
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous track",
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    FilledIconButton(
                        onClick = {
                            if (isPlaying) {
                                playerHandle.pause()
                                ytPlayerState = 2
                            } else {
                                playerHandle.play()
                                ytPlayerState = 1
                            }
                        },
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

                    IconButton(
                        onClick = {
                            playerHandle.stop()
                            ytPlayerState = 5
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Stop",
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    IconButton(
                        onClick = { if (hasNext) onSelectIndex(safeIndex + 1) },
                        enabled = hasNext
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(text = item.title, style = MaterialTheme.typography.titleLarge)

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = item.channelTitle.ifBlank { "YouTube Channel" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (item.publishedAt.isNotBlank()) {
                            Text(text = "Published ${item.publishedAt}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (item.channelId.isNotBlank()) {
                        OutlinedButton(onClick = { onOpenChannel(item.channelId, item.channelTitle) }) { Text("Channel") }
                    }
                }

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
                        leadingIcon = { Icon(if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.channelId.isNotBlank()) {
                        FilterChip(
                            selected = isFavChannel,
                            onClick = {
                                scope.launch {
                                    container.libraryRepository.toggleFavoriteChannel(item.channelId, item.channelTitle, item.thumbnailUrl, isFavChannel)
                                }
                            },
                            label = { Text(if (isFavChannel) "Fav Channel" else "Follow Channel") },
                            leadingIcon = { Icon(if (isFavChannel) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }
                    OutlinedButton(onClick = { ShareHelper.shareYouTubeVideo(context, item.id, item.title) }) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }

                OutlinedButton(onClick = { ShareHelper.openYouTubeExternally(context, item.id) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open in Official YouTube App / Browser")
                }

                // Up Next Queue list so user can see and jump to any track
                if (queue.size > 1) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Up Next Queue (${queue.size} tracks)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        queue.forEachIndexed { idx, qItem ->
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

                if (item.description.isNotBlank()) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(text = item.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                    }
                }

                Text(
                    text = "Tip: Press Home while playing to continue in a floating Picture-in-Picture window. For screen-off background playback, play local audio files under Music -> On This Phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
