package com.musicflow.app

import android.content.Context
import com.musicflow.app.data.LibraryRepository
import com.musicflow.app.data.LocalAudioScanner
import com.musicflow.app.data.MusicRepository
import com.musicflow.app.database.MusicFlowDatabase
import com.musicflow.app.player.MusicPlayerController
import com.musicflow.app.settings.PreferencesRepository
import com.musicflow.app.utilities.NetworkMonitor
import com.musicflow.app.youtube.YouTubeRepository

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: MusicFlowDatabase = MusicFlowDatabase.getInstance(appContext)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(appContext)
    val networkMonitor: NetworkMonitor = NetworkMonitor(appContext)
    val localAudioScanner: LocalAudioScanner = LocalAudioScanner(appContext)
    val musicRepository: MusicRepository = MusicRepository(localAudioScanner)
    val libraryRepository: LibraryRepository = LibraryRepository(database, preferencesRepository)
    val youTubeRepository: YouTubeRepository = YouTubeRepository(
        context = appContext,
        cacheDao = database.youTubeCacheDao(),
        preferences = preferencesRepository,
        networkMonitor = networkMonitor
    )
    val playerController: MusicPlayerController = MusicPlayerController(
        context = appContext,
        preferences = preferencesRepository
    )
}
