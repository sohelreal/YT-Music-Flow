package com.musicflow.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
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
import com.musicflow.app.ui.components.MiniPlayerBar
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
import com.musicflow.app.ui.videos.VideoPlayerScreen
import com.musicflow.app.ui.videos.VideosScreen
import com.musicflow.app.ui.videos.VideosViewModel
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
    const val VIDEO_PLAYER = "video_player"
}

@Composable
fun MusicFlowAppRoot(
    container: AppContainer,
    isInPipMode: Boolean,
    onPipEligibilityChanged: (Boolean) -> Unit
) {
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

    var activeYouTubeQueue by remember { mutableStateOf<List<YouTubeItem>>(emptyList()) }
    var activeYouTubeIndex by remember { mutableIntStateOf(0) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomChrome = !isInPipMode && currentRoute != ExtraRoutes.FULL_PLAYER && currentRoute != ExtraRoutes.VIDEO_PLAYER

    fun navigateToBottomTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSearchScreen() {
        navController.navigate(ExtraRoutes.SEARCH) {
            launchSingleTop = true
        }
    }

    fun openYouTubeQueue(queue: List<YouTubeItem>, startIndex: Int) {
        val videosOnly = queue.filter { it.type == YouTubeItemType.VIDEO }
        if (videosOnly.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, videosOnly.lastIndex)
        activeYouTubeQueue = videosOnly
        activeYouTubeIndex = safeIdx
        navController.navigate(ExtraRoutes.VIDEO_PLAYER) {
            launchSingleTop = true
        }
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

    Scaffold(
        bottomBar = {
            if (showBottomChrome) {
                Column {
                    if (playbackState.currentTrack != null) {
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
                composable(ExtraRoutes.VIDEO_PLAYER) {
                    if (activeYouTubeQueue.isNotEmpty()) {
                        VideoPlayerScreen(
                            queue = activeYouTubeQueue,
                            currentIndex = activeYouTubeIndex,
                            container = container,
                            isInPipMode = isInPipMode,
                            onSelectIndex = { newIdx ->
                                activeYouTubeIndex = newIdx.coerceIn(0, activeYouTubeQueue.lastIndex)
                            },
                            onPipEligibilityChanged = onPipEligibilityChanged,
                            onBack = { navController.popBackStack() },
                            onOpenChannel = { channelId, channelTitle ->
                                videosViewModel.browseChannel(channelId, channelTitle)
                                navigateToBottomTab(BottomNavDestination.VIDEOS.route)
                            }
                        )
                    }
                }
            }
        }
    }
}
