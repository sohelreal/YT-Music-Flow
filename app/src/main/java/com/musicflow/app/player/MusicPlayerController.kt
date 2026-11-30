package com.musicflow.app.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.musicflow.app.domain.AudioTrack
import com.musicflow.app.domain.PlaybackState
import com.musicflow.app.domain.RepeatMode
import com.musicflow.app.player.MusicPlaybackService.Companion.toMediaItem
import com.musicflow.app.settings.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MusicPlayerController(
    private val context: Context,
    private val preferences: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var sleepTimerJob: Job? = null
    private var hasRestoredLastTrack = false
    private var pendingQueue: Pair<List<AudioTrack>, Int>? = null

    val equalizerManager = EqualizerManager()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    init {
        connect()
        observeAudioSession()
        startProgressLoop()
    }

    private fun connect() {
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    scope.launch {
                        val savedSpeed = preferences.preferencesFlow.first().playbackSpeed
                        controller.playbackParameters = PlaybackParameters(savedSpeed)
                        pendingQueue?.let { (tracks, idx) ->
                            pendingQueue = null
                            playQueue(tracks, idx)
                        }
                        syncStateFromController()
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun observeAudioSession() {
        scope.launch {
            AudioSessionBus.audioSessionId.collect { sessionId ->
                if (sessionId > 0) {
                    equalizerManager.attachToSession(sessionId)
                    _playbackState.update { it.copy(audioSessionId = sessionId) }
                }
            }
        }
    }

    private fun startProgressLoop() {
        scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    _playbackState.update {
                        it.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L)
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncStateFromController()
        }
    }

    fun playQueue(tracks: List<AudioTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val controller = mediaController
        if (controller == null) {
            pendingQueue = tracks to safeIndex
            connect()
            return
        }
        val items = tracks.map { it.toMediaItem() }
        controller.setMediaItems(items, safeIndex, 0L)
        controller.prepare()
        controller.play()
        syncStateFromController()
    }

    fun stop() {
        val controller = mediaController ?: return
        controller.stop()
        controller.clearMediaItems()
        cancelSleepTimer()
        _playbackState.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L
            )
        }
    }

    fun restoreLastTrackIfIdle(tracks: List<AudioTrack>) {
        if (hasRestoredLastTrack || tracks.isEmpty()) return
        val controller = mediaController ?: return
        if (controller.mediaItemCount > 0) {
            hasRestoredLastTrack = true
            return
        }
        hasRestoredLastTrack = true
        scope.launch {
            val prefs = preferences.preferencesFlow.first()
            val idx = tracks.indexOfFirst { it.id == prefs.lastTrackId }
            if (idx >= 0) {
                val items = tracks.map { it.toMediaItem() }
                controller.setMediaItems(items, idx, prefs.lastPositionMs)
                controller.prepare()
                syncStateFromController()
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.mediaItemCount > 0) {
            controller.play()
        }
    }

    fun pause() {
        mediaController?.pause()
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs.coerceAtLeast(0L))
        _playbackState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        syncStateFromController()
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncStateFromController()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.playbackParameters = PlaybackParameters(clamped)
        scope.launch { preferences.setPlaybackSpeed(clamped) }
        _playbackState.update { it.copy(playbackSpeed = clamped) }
    }

    fun addToQueue(track: AudioTrack) {
        val controller = mediaController ?: return
        controller.addMediaItem(track.toMediaItem())
        if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
        }
        syncStateFromController()
    }

    fun playNext(track: AudioTrack) {
        val controller = mediaController ?: return
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
        controller.addMediaItem(insertIndex, track.toMediaItem())
        syncStateFromController()
    }

    fun skipToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekTo(index, 0L)
            controller.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
            syncStateFromController()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        if (fromIndex in 0 until controller.mediaItemCount &&
            toIndex in 0 until controller.mediaItemCount &&
            fromIndex != toIndex
        ) {
            controller.moveMediaItem(fromIndex, toIndex)
            syncStateFromController()
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _playbackState.update { it.copy(sleepTimerRemainingMs = 0L) }
            return
        }
        val endTimeMs = System.currentTimeMillis() + minutes * 60_000L
        sleepTimerJob = scope.launch {
            while (isActive) {
                val remaining = (endTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _playbackState.update { it.copy(sleepTimerRemainingMs = remaining) }
                if (remaining == 0L) {
                    mediaController?.pause()
                    break
                }
                delay(1000L)
            }
        }
    }

    fun cancelSleepTimer() = setSleepTimer(0)

    private fun syncStateFromController() {
        val controller = mediaController ?: return
        val queue = (0 until controller.mediaItemCount).map { idx ->
            controller.getMediaItemAt(idx).toAudioTrack()
        }
        val currentIdx = controller.currentMediaItemIndex
        val currentTrack = queue.getOrNull(currentIdx)
        val repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        _playbackState.update { prev ->
            prev.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.coerceAtLeast(currentTrack?.durationMs ?: 0L),
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeatMode,
                playbackSpeed = controller.playbackParameters.speed
            )
        }
    }

    private fun MediaItem.toAudioTrack(): AudioTrack {
        val extras = mediaMetadata.extras
        val uriString = extras?.getString("contentUri")
            ?: localConfiguration?.uri?.toString()
            ?: ""
        val artString = extras?.getString("artworkUri") ?: mediaMetadata.artworkUri?.toString()
        return AudioTrack(
            id = mediaId.toLongOrNull() ?: mediaId.hashCode().toLong(),
            title = mediaMetadata.title?.toString() ?: "Unknown Title",
            artist = mediaMetadata.artist?.toString() ?: "Unknown Artist",
            album = mediaMetadata.albumTitle?.toString() ?: "Unknown Album",
            albumId = 0L,
            durationMs = extras?.getLong("durationMs") ?: 0L,
            contentUri = Uri.parse(uriString),
            artworkUri = artString?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
            folderName = extras?.getString("folderName") ?: "Device",
            folderPath = extras?.getString("folderName") ?: "Device",
            dateAddedSec = 0L
        )
    }

    fun release() {
        sleepTimerJob?.cancel()
        equalizerManager.release()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
    }
}
