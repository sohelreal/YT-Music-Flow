package com.musicflow.app.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.musicflow.app.MainActivity
import com.musicflow.app.MusicFlowApplication
import com.musicflow.app.R
import com.musicflow.app.domain.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class MusicPlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var crossfadeSeconds: Int = 0

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        AudioSessionBus.updateSessionId(player.audioSessionId)

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_music)
            }
        setMediaNotificationProvider(notificationProvider)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setSessionActivity(sessionActivityIntent)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioSessionBus.updateSessionId(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncWidget()
                if (!isPlaying) {
                    persistCurrentPlaybackPosition()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                player.volume = 1.0f
                syncWidget()
                mediaItem?.let { item ->
                    recordPlayAndPersist(item)
                }
            }
        })

        observeCrossfadePreference()
        startCrossfadeMonitor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            MusicWidgetProvider.ACTION_PLAY_PAUSE -> {
                if (player.isPlaying) {
                    player.pause()
                } else if (player.mediaItemCount > 0) {
                    player.play()
                }
            }
            MusicWidgetProvider.ACTION_NEXT -> {
                if (player.hasNextMediaItem()) player.seekToNextMediaItem()
            }
            MusicWidgetProvider.ACTION_PREV -> {
                if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaLibrarySession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        persistCurrentPlaybackPosition()
        serviceScope.cancel()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        MusicWidgetProvider.updateWidget(this, null, null, false)
        super.onDestroy()
    }

    private fun observeCrossfadePreference() {
        val app = application as? MusicFlowApplication ?: return
        serviceScope.launch {
            app.container.preferencesRepository.preferencesFlow.collect { prefs ->
                crossfadeSeconds = if (prefs.gaplessPlayback) prefs.crossfadeSeconds else 0
            }
        }
    }

    private fun startCrossfadeMonitor() {
        serviceScope.launch {
            while (isActive) {
                val cfMs = crossfadeSeconds * 1000L
                if (cfMs > 0L && player.isPlaying && player.hasNextMediaItem()) {
                    val duration = player.duration
                    val position = player.currentPosition
                    if (duration > cfMs * 2 && position >= 0) {
                        val remaining = duration - position
                        if (remaining in 1..cfMs) {
                            val fadeOut = (remaining.toFloat() / cfMs.toFloat()).coerceIn(0.15f, 1.0f)
                            player.volume = fadeOut
                        } else if (position < cfMs) {
                            val fadeIn = (position.toFloat() / cfMs.toFloat()).coerceIn(0.25f, 1.0f)
                            player.volume = fadeIn
                        } else if (player.volume != 1.0f) {
                            player.volume = 1.0f
                        }
                    }
                } else if (player.volume != 1.0f) {
                    player.volume = 1.0f
                }
                delay(200L)
            }
        }
    }

    private fun syncWidget() {
        val md = player.currentMediaItem?.mediaMetadata
        val title = md?.title?.toString()
        val artist = md?.artist?.toString()
        MusicWidgetProvider.updateWidget(this, title, artist, player.isPlaying)
    }

    private fun persistCurrentPlaybackPosition() {
        val app = application as? MusicFlowApplication ?: return
        val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        serviceScope.launch {
            app.container.preferencesRepository.saveLastPlayback(trackId, pos)
        }
    }

    private fun recordPlayAndPersist(mediaItem: MediaItem) {
        val app = application as? MusicFlowApplication ?: return
        val trackId = mediaItem.mediaId.toLongOrNull() ?: return
        serviceScope.launch {
            val match = app.container.musicRepository.tracks.value.firstOrNull { it.id == trackId }
            if (match != null) {
                app.container.libraryRepository.recordLocalTrackPlay(match)
            }
            app.container.preferencesRepository.saveLastPlayback(trackId, 0L)
        }
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("MusicFlow")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val app = application as? MusicFlowApplication
            val items = when (parentId) {
                ROOT_ID -> listOf(
                    browsableFolder(NODE_ALL_SONGS, "All Songs")
                )
                NODE_ALL_SONGS -> {
                    app?.container?.musicRepository?.tracks?.value
                        ?.map { it.toMediaItem() }
                        .orEmpty()
                }
                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val app = application as? MusicFlowApplication
            val found = app?.container?.musicRepository?.tracks?.value
                ?.firstOrNull { it.id.toString() == mediaId }
                ?.toMediaItem()
            return if (found != null) {
                Futures.immediateFuture(LibraryResult.ofItem(found, null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val app = application as? MusicFlowApplication
            val localById = app?.container?.musicRepository?.tracks?.value
                ?.associateBy { it.id.toString() }
                .orEmpty()
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    localById[item.mediaId]?.toMediaItem() ?: item
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    private fun browsableFolder(id: String, title: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    .build()
            )
            .build()
    }

    companion object {
        private const val ROOT_ID = "musicflow_root"
        private const val NODE_ALL_SONGS = "musicflow_all_songs"

        fun AudioTrack.toMediaItem(): MediaItem {
            val extras = Bundle().apply {
                putLong("durationMs", durationMs)
                putString("folderName", folderName)
                putString("contentUri", contentUri.toString())
                artworkUri?.let { putString("artworkUri", it.toString()) }
            }
            return MediaItem.Builder()
                .setMediaId(id.toString())
                .setUri(contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setArtist(artist)
                        .setAlbumTitle(album)
                        .setArtworkUri(artworkUri)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .setExtras(extras)
                        .build()
                )
                .build()
        }
    }
}
