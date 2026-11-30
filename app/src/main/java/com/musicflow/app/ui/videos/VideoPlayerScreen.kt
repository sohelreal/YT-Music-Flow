package com.musicflow.app.ui.videos

import android.app.Activity
import android.app.PictureInPictureParams
import android.util.Rational
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.utilities.ShareHelper
import com.musicflow.app.youtube.OfficialYouTubeEmbeddedPlayer
import kotlinx.coroutines.launch

@Composable
fun VideoPlayerScreen(
    item: YouTubeItem,
    container: AppContainer,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onOpenChannel: (String, String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var isFullscreen by remember { mutableStateOf(false) }

    val isWatchLater by container.libraryRepository.observeIsWatchLater(item.id).collectAsStateWithLifecycle(initialValue = false)
    val isSaved by container.libraryRepository.observeIsSavedVideo(item.id).collectAsStateWithLifecycle(initialValue = false)
    val isFavChannel by container.libraryRepository.observeIsFavoriteChannel(item.channelId).collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(item.id) {
        container.libraryRepository.recordYouTubeWatch(item)
    }

    if (isInPipMode) {
        OfficialYouTubeEmbeddedPlayer(
            videoId = item.id,
            isInPipMode = true,
            onPlaybackStarted = { container.playerController.pause() },
            onFullscreenChanged = { isFullscreen = it },
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isFullscreen) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text(text = item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(
                    onClick = {
                        runCatching {
                            val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                            activity?.enterPictureInPictureMode(params)
                        }
                    }
                ) {
                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture")
                }
            }
        }

        OfficialYouTubeEmbeddedPlayer(
            videoId = item.id,
            isInPipMode = false,
            onPlaybackStarted = { container.playerController.pause() },
            onFullscreenChanged = { isFullscreen = it },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )

        if (!isFullscreen) {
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

                if (item.description.isNotBlank()) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(text = item.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                    }
                }

                Text(
                    text = "Played using the official YouTube embedded player. Standard YouTube controls, captions, quality selection, and ads are managed directly by YouTube.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
