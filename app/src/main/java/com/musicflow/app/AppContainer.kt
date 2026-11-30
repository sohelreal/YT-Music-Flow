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
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val database: MusicFlowDatabase by lazy { MusicFlowDatabase.getInstance(appContext) }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(appContext) }
    val localAudioScanner: LocalAudioScanner by lazy { LocalAudioScanner(appContext) }
    val musicRepository: MusicRepository by lazy { MusicRepository(localAudioScanner) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(database, preferencesRepository) }
    val youTubeRepository: YouTubeRepository by lazy {
        YouTubeRepository(
            context = appContext,
            cacheDao = database.youTubeCacheDao(),
            preferences = preferencesRepository,
            networkMonitor = networkMonitor
        )
    }
    val playerController: MusicPlayerController by lazy {
        MusicPlayerController(
            context = appContext,
            preferences = preferencesRepository
        )
    }
}
