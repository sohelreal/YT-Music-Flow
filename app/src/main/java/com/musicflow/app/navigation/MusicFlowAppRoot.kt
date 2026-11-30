package com.musicflow.app.navigation

import android.app.Activity
import android.app.PictureInPictureParams
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.musicflow.app.AppContainer
import com.musicflow.app.R
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubeItemType
import com.musicflow.app.player.YouTubeBackgroundService
import com.musicflow.app.player.YouTubePlaybackBus
import com.musicflow.app.ui.components.MiniPlayerBar
import com.musicflow.app.ui.components.YouTubeMiniPlayerBar
import com.musicflow.app.ui.home.HomeScreen
import com.musicflow.app.ui.home.HomeViewModel
import com.musicflow.app.ui.library.LibraryScreen
import com.musicflow.app.ui.library.LibraryViewModel
import com.musicflow.app.ui.music.FullPlayerScreen
import com.musicflow.app.ui.music.MusicScreen
import com.musicflow.app.ui.music.MusicViewModel
import com.musicflow.app.ui.search.SearchScreen
import com.musicflow.app.ui.search.SearchViewModel
import com.musicflow.app.ui.settings.SettingsScreen
import com.musicflow.app.ui.settings.SettingsViewModel
import com.musicflow.app.ui.videos.VideoPlayerDetailsPanel
import com.musicflow.app.ui.videos.VideosScreen
import com.musicflow.app.ui.videos.VideosViewModel
import com.musicflow.app.youtube.OfficialYouTubeEmbeddedPlayer
import com.musicflow.app.youtube.YouTubePlayerHandle
import kotlinx.coroutines.launch

enum class BottomNavDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home),
    MUSIC("music", R.string.nav_music, Icons.Rounded.MusicNote),
    VIDEOS("videos", R.string.nav_videos, Icons.Rounded.PlayCircle),
    LIBRARY("library", R.string.nav_library, Icons.Rounded.LibraryMusic),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

object ExtraRoutes {
    const val SEARCH = "search"
    const val FULL_PLAYER = "full_player"
}

@Composable
fun MusicFlowAppRoot(
    container: AppContainer,
    isInPipMode: Boolean
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
    val musicViewModel: MusicViewModel = viewModel(factory = MusicViewModel.Factory(container))
    val videosViewModel: VideosViewModel = viewModel(factory = VideosViewModel.Factory(container))
    val libraryViewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory(container))
    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory(container))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))

    val playbackState by container.playerController.playbackState.collectAsStateWithLifecycle()
    val favoriteIds by container.libraryRepository.favoriteIds.collectAsStateWithLifecycle(initialValue = emptySet())
    val playlists by container.libraryRepository.playlists.collectAsStateWithLifecycle(initialValue = emptyList())

    // Persistent YouTube player state (survives navigation so going back NEVER stops playback)
    val ytPlayerHandle = remember { YouTubePlayerHandle() }
    var activeYouTubeQueue by remember { mutableStateOf<List<YouTubeItem>>(emptyList()) }
    var activeYouTubeIndex by remember { mutableIntStateOf(0) }
    var isYouTubeExpanded by remember { mutableStateOf(false) }
    var ytPlayerState by remember { mutableIntStateOf(1) }
    var isVideoFullscreen by remember { mutableStateOf(false) }

    val activeYouTubeItem = activeYouTubeQueue.getOrNull(activeYouTubeIndex)
    val isYouTubePlaying = ytPlayerState == 1 || ytPlayerState == 3
    val hasNextYouTube = activeYouTubeIndex < activeYouTubeQueue.lastIndex
    val hasPrevYouTube = activeYouTubeIndex > 0

    fun stopYouTubePlayback() {
        ytPlayerHandle.stop()
        activeYouTubeQueue = emptyList()
        activeYouTubeIndex = 0
        isYouTubeExpanded = false
        ytPlayerState = 5
        YouTubeBackgroundService.stop(context)
    }

    fun toggleYouTubePlayPause() {
        if (isYouTubePlaying) {
            ytPlayerHandle.pause()
            ytPlayerState = 2
        } else {
            ytPlayerHandle.play()
            ytPlayerState = 1
        }
    }

    fun skipNextYouTube() {
        if (activeYouTubeIndex < activeYouTubeQueue.lastIndex) {
            activeYouTubeIndex += 1
            ytPlayerState = 1
        }
    }

    fun skipPrevYouTube() {
        if (activeYouTubeIndex > 0) {
            activeYouTubeIndex -= 1
            ytPlayerState = 1
        }
    }

    // Stop YouTube background playback automatically if user starts local offline music
    LaunchedEffect(playbackState.isPlaying) {
        if (playbackState.isPlaying && activeYouTubeItem != null) {
            stopYouTubePlayback()
        }
    }

    // Sync YouTube foreground service & lock-screen notification controls
    LaunchedEffect(activeYouTubeItem?.id, isYouTubePlaying) {
        val current = activeYouTubeItem
        if (current != null) {
            YouTubeBackgroundService.startOrUpdate(
                context = context,
                title = current.title,
                channel = current.channelTitle.ifBlank { "MusicFlow" },
                isPlaying = isYouTubePlaying
            )
        } else {
            YouTubeBackgroundService.stop(context)
        }
    }

    // Bind notification action buttons directly to the active persistent player
    DisposableEffect(activeYouTubeQueue, activeYouTubeIndex, isYouTubePlaying) {
        YouTubePlaybackBus.onTogglePlayPause = { toggleYouTubePlayPause() }
        YouTubePlaybackBus.onNext = { skipNextYouTube() }
        YouTubePlaybackBus.onPrevious = { skipPrevYouTube() }
        YouTubePlaybackBus.onStop = { stopYouTubePlayback() }
        YouTubePlaybackBus.onPauseOnly = {
            ytPlayerHandle.pause()
            ytPlayerState = 2
        }
        onDispose { }
    }

    // Pressing hardware/gesture Back collapses the video into mini-player while audio keeps playing!
    BackHandler(enabled = isYouTubeExpanded && !isVideoFullscreen) {
        isYouTubeExpanded = false
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomChrome = !isInPipMode && !isYouTubeExpanded && currentRoute != ExtraRoutes.FULL_PLAYER

    fun navigateToBottomTab(route: String) {
        isYouTubeExpanded = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSearchScreen() {
        isYouTubeExpanded = false
        navController.navigate(ExtraRoutes.SEARCH) {
            launchSingleTop = true
        }
    }

    fun openYouTubeQueue(queue: List<YouTubeItem>, startIndex: Int) {
        val videosOnly = queue.filter { it.type == YouTubeItemType.VIDEO }
        if (videosOnly.isEmpty()) return
        container.playerController.pause()
        val safeIdx = startIndex.coerceIn(0, videosOnly.lastIndex)
        activeYouTubeQueue = videosOnly
        activeYouTubeIndex = safeIdx
        ytPlayerState = 1
        isYouTubeExpanded = true
    }

    fun openYouTubeItem(item: YouTubeItem, queue: List<YouTubeItem>, startIndex: Int) {
        when (item.type) {
            YouTubeItemType.VIDEO -> {
                val videosOnly = queue.filter { it.type == YouTubeItemType.VIDEO }.ifEmpty { listOf(item) }
                val resolvedIdx = videosOnly.indexOfFirst { it.id == item.id }.takeIf { it >= 0 }
                    ?: startIndex.coerceIn(0, videosOnly.lastIndex)
                openYouTubeQueue(videosOnly, resolvedIdx)
            }
            YouTubeItemType.CHANNEL -> {
                videosViewModel.browseChannel(item.id, item.title)
                navigateToBottomTab(BottomNavDestination.VIDEOS.route)
            }
            YouTubeItemType.PLAYLIST -> {
                videosViewModel.browsePlaylist(item.id, item.title)
                navigateToBottomTab(BottomNavDestination.VIDEOS.route)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Main App Navigation Scaffold
        Scaffold(
            bottomBar = {
                if (showBottomChrome) {
                    Column {
                        if (activeYouTubeItem != null) {
                            YouTubeMiniPlayerBar(
                                item = activeYouTubeItem,
                                isPlaying = isYouTubePlaying,
                                hasNext = hasNextYouTube,
                                onBarClick = { isYouTubeExpanded = true },
                                onTogglePlayPause = { toggleYouTubePlayPause() },
                                onStop = { stopYouTubePlayback() },
                                onNext = { skipNextYouTube() }
                            )
                        } else if (playbackState.currentTrack != null) {
                            MiniPlayerBar(
                                playbackState = playbackState,
                                onBarClick = { navController.navigate(ExtraRoutes.FULL_PLAYER) { launchSingleTop = true } },
                                onTogglePlayPause = { container.playerController.togglePlayPause() },
                                onStop = { container.playerController.stop() },
                                onNext = { container.playerController.skipNext() }
                            )
                        }
                        NavigationBar {
                            BottomNavDestination.entries.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateToBottomTab(dest.route) },
                                    icon = { Icon(imageVector = dest.icon, contentDescription = stringResource(dest.labelRes)) },
                                    label = { Text(stringResource(dest.labelRes)) }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                NavHost(navController = navController, startDestination = BottomNavDestination.HOME.route) {
                    composable(BottomNavDestination.HOME.route) {
                        HomeScreen(
                            viewModel = homeViewModel,
                            onOpenSearch = ::openSearchScreen,
                            onOpenMusicTab = { navigateToBottomTab(BottomNavDestination.MUSIC.route) },
                            onOpenSettings = { navigateToBottomTab(BottomNavDestination.SETTINGS.route) },
                            onOpenYouTubeItem = ::openYouTubeItem
                        )
                    }
                    composable(BottomNavDestination.MUSIC.route) {
                        MusicScreen(
                            viewModel = musicViewModel,
                            playbackState = playbackState,
                            onOpenFullPlayer = { navController.navigate(ExtraRoutes.FULL_PLAYER) { launchSingleTop = true } },
                            onOpenYouTubeQueue = ::openYouTubeQueue,
                            onOpenSearch = ::openSearchScreen,
                            onOpenSettings = { navigateToBottomTab(BottomNavDestination.SETTINGS.route) }
                        )
                    }
                    composable(BottomNavDestination.VIDEOS.route) {
                        VideosScreen(
                            viewModel = videosViewModel,
                            onOpenVideo = ::openYouTubeItem,
                            onOpenSearch = ::openSearchScreen,
                            onOpenSettings = { navigateToBottomTab(BottomNavDestination.SETTINGS.route) }
                        )
                    }
                    composable(BottomNavDestination.LIBRARY.route) {
                        LibraryScreen(
                            viewModel = libraryViewModel,
                            onOpenFullPlayer = { navController.navigate(ExtraRoutes.FULL_PLAYER) { launchSingleTop = true } },
                            onOpenYouTubeItem = ::openYouTubeItem
                        )
                    }
                    composable(BottomNavDestination.SETTINGS.route) {
                        SettingsScreen(viewModel = settingsViewModel, playerController = container.playerController)
                    }
                    composable(ExtraRoutes.SEARCH) {
                        SearchScreen(
                            viewModel = searchViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenFullPlayer = { navController.navigate(ExtraRoutes.FULL_PLAYER) { launchSingleTop = true } },
                            onOpenYouTubeItem = ::openYouTubeItem,
                            onOpenSettings = { navigateToBottomTab(BottomNavDestination.SETTINGS.route) }
                        )
                    }
                    composable(ExtraRoutes.FULL_PLAYER) {
                        val currentId = playbackState.currentTrack?.id
                        FullPlayerScreen(
                            playbackState = playbackState,
                            controller = container.playerController,
                            isFavorite = currentId != null && currentId in favoriteIds,
                            playlists = playlists,
                            onBack = { navController.popBackStack() },
                            onToggleFavorite = { track -> scope.launch { container.libraryRepository.toggleFavorite(track) } },
                            onAddToPlaylist = { pid, track -> scope.launch { container.libraryRepository.addTrackToPlaylist(pid, track) } },
                            onCreatePlaylistAndAdd = { name, track ->
                                scope.launch {
                                    val id = container.libraryRepository.createPlaylist(name)
                                    if (id > 0L) container.libraryRepository.addTrackToPlaylist(id, track)
                                }
                            }
                        )
                    }
                }
            }
        }

        // 2. Persistent YouTube Player Layer (NEVER unmounted when going back — only closes on Stop)
        if (activeYouTubeItem != null) {
            val showFullPlayer = isYouTubeExpanded || isInPipMode
            Column(
                modifier = if (showFullPlayer) {
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .then(
                            if (!isInPipMode && !isVideoFullscreen) {
                                Modifier.statusBarsPadding().navigationBarsPadding()
                            } else {
                                Modifier
                            }
                        )
                } else {
                    // Keep WebView mounted & active at 1dp while user browses other screens
                    Modifier
                        .size(1.dp)
                        .alpha(0.01f)
                        .align(Alignment.BottomStart)
                }
            ) {
                if (showFullPlayer && !isInPipMode && !isVideoFullscreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { isYouTubeExpanded = false }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize and keep playing")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeYouTubeItem.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeYouTubeQueue.size > 1) {
                                Text(
                                    text = "Track ${activeYouTubeIndex + 1} of ${activeYouTubeQueue.size}",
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
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in Picture")
                        }
                    }
                }

                OfficialYouTubeEmbeddedPlayer(
                    videoId = activeYouTubeItem.id,
                    hasNext = hasNextYouTube,
                    playerHandle = ytPlayerHandle,
                    onPlaybackStarted = { container.playerController.pause() },
                    onPlayerStateChanged = { ytPlayerState = it },
                    onVideoEnded = { skipNextYouTube() },
                    onSkipToNext = { skipNextYouTube() },
                    onFullscreenChanged = { isVideoFullscreen = it },
                    modifier = if (isInPipMode) {
                        Modifier.fillMaxSize()
                    } else if (showFullPlayer) {
                        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    } else {
                        Modifier.size(1.dp)
                    }
                )

                if (showFullPlayer && !isInPipMode && !isVideoFullscreen) {
                    VideoPlayerDetailsPanel(
                        queue = activeYouTubeQueue,
                        currentIndex = activeYouTubeIndex,
                        isPlaying = isYouTubePlaying,
                        container = container,
                        onTogglePlayPause = { toggleYouTubePlayPause() },
                        onStop = { stopYouTubePlayback() },
                        onPrevious = { skipPrevYouTube() },
                        onNext = { skipNextYouTube() },
                        onSelectIndex = { newIdx ->
                            activeYouTubeIndex = newIdx.coerceIn(0, activeYouTubeQueue.lastIndex)
                            ytPlayerState = 1
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
