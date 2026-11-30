package com.musicflow.app.youtube

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.musicflow.app.utilities.ShareHelper

class YouTubePlayerHandle {
    @Volatile
    private var webView: WebView? = null

    internal fun attach(view: WebView?) {
        webView = view
    }

    fun play() {
        webView?.post {
            webView?.evaluateJavascript(
                "if (window.player && window.player.playVideo) { window.player.playVideo(); }",
                null
            )
        }
    }

    fun pause() {
        webView?.post {
            webView?.evaluateJavascript(
                "if (window.player && window.player.pauseVideo) { window.player.pauseVideo(); }",
                null
            )
        }
    }

    fun stop() {
        webView?.post {
            webView?.evaluateJavascript(
                "if (window.player && window.player.stopVideo) { window.player.stopVideo(); }",
                null
            )
        }
    }
}

class YouTubePlayerBridge(
    private val onReadyCallback: () -> Unit,
    private val onStateCallback: (Int) -> Unit,
    private val onErrorCallback: (Int) -> Unit
) {
    @JavascriptInterface
    fun onPlayerReady() = onReadyCallback()

    @JavascriptInterface
    fun onStateChange(state: Int) = onStateCallback(state)

    @JavascriptInterface
    fun onPlayerError(errorCode: Int) = onErrorCallback(errorCode)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficialYouTubeEmbeddedPlayer(
    videoId: String,
    isInPipMode: Boolean,
    playerHandle: YouTubePlayerHandle,
    onPlaybackStarted: () -> Unit,
    onPlayerStateChanged: (Int) -> Unit,
    onVideoEnded: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var isLoading by remember(videoId) { mutableStateOf(true) }
    var playerErrorCode by remember(videoId) { mutableStateOf<Int?>(null) }
    var reloadTrigger by remember(videoId) { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val safeVideoId = remember(videoId) {
        videoId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    }

    DisposableEffect(lifecycleOwner, isInPipMode) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    val enteringOrInPip = isInPipMode || (activity?.isInPictureInPictureMode == true)
                    if (!enteringOrInPip) {
                        playerHandle.pause()
                        webViewRef?.onPause()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            playerHandle.attach(null)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            webViewRef?.apply {
                loadUrl("about:blank")
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (playerErrorCode == null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val customViewContainer = activity?.window?.decorView as? ViewGroup
                    var activeCustomView: View? = null
                    var activeCallback: WebChromeClient.CustomViewCallback? = null

                    WebView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            loadsImagesAutomatically = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            useWideViewPort = true
                            loadWithOverviewMode = true
                        }

                        addJavascriptInterface(
                            YouTubePlayerBridge(
                                onReadyCallback = {
                                    post { isLoading = false }
                                },
                                onStateCallback = { state ->
                                    post {
                                        onPlayerStateChanged(state)
                                        when (state) {
                                            1 -> {
                                                isLoading = false
                                                onPlaybackStarted()
                                            }
                                            0 -> {
                                                onVideoEnded()
                                            }
                                        }
                                    }
                                },
                                onErrorCallback = { code ->
                                    post {
                                        isLoading = false
                                        playerErrorCode = code
                                    }
                                }
                            ),
                            "AndroidBridge"
                        )

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                val isEmbedFrame = url.contains("youtube.com/embed") ||
                                    url.contains("youtube-nocookie.com/embed") ||
                                    url.contains("youtube.com/iframe_api")
                                return if (isEmbedFrame) {
                                    false
                                } else {
                                    ShareHelper.openYouTubeExternally(ctx, safeVideoId)
                                    true
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view == null || customViewContainer == null) {
                                    callback?.onCustomViewHidden()
                                    return
                                }
                                activeCustomView?.let { customViewContainer.removeView(it) }
                                activeCustomView = view
                                activeCallback = callback
                                customViewContainer.addView(
                                    view,
                                    ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                onFullscreenChanged(true)
                            }

                            override fun onHideCustomView() {
                                activeCustomView?.let { customViewContainer?.removeView(it) }
                                activeCustomView = null
                                activeCallback?.onCustomViewHidden()
                                activeCallback = null
                                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                onFullscreenChanged(false)
                            }
                        }

                        webViewRef = this
                        playerHandle.attach(this)
                        tag = "$safeVideoId-$reloadTrigger"
                        loadDataWithBaseURL(
                            "https://musicflow.app",
                            buildOfficialIframeHtml(safeVideoId),
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                },
                update = { wv ->
                    playerHandle.attach(wv)
                    val tagKey = "$safeVideoId-$reloadTrigger"
                    if (wv.tag != tagKey) {
                        wv.tag = tagKey
                        isLoading = true
                        wv.loadDataWithBaseURL(
                            "https://musicflow.app",
                            buildOfficialIframeHtml(safeVideoId),
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                }
            )
        }

        if (isLoading && playerErrorCode == null) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }

        playerErrorCode?.let { code ->
            val reasonText = when (code) {
                101, 150, 152 -> "The video owner has disabled embedded playback for this video."
                100 -> "This video is unavailable or private on YouTube."
                2 -> "Invalid video identifier."
                else -> "Embedded YouTube playback could not start (error $code)."
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF121218))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = reasonText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {
                        playerErrorCode = null
                        reloadTrigger++
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry")
                    }
                    Button(onClick = { ShareHelper.openYouTubeExternally(context, safeVideoId) }) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open in YouTube")
                    }
                }
            }
        }
    }
}

private fun buildOfficialIframeHtml(videoId: String): String {
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <style>
                html, body {
                    margin: 0;
                    padding: 0;
                    width: 100%;
                    height: 100%;
                    background-color: #000000;
                    overflow: hidden;
                }
                #player {
                    width: 100%;
                    height: 100%;
                }
            </style>
        </head>
        <body>
            <div id="player"></div>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
                var player;
                function onYouTubeIframeAPIReady() {
                    player = new YT.Player('player', {
                        width: '100%',
                        height: '100%',
                        videoId: '$videoId',
                        playerVars: {
                            autoplay: 1,
                            controls: 1,
                            fs: 1,
                            rel: 0,
                            playsinline: 1,
                            enablejsapi: 1,
                            origin: 'https://musicflow.app'
                        },
                        events: {
                            'onReady': function(event) {
                                if (window.AndroidBridge) { window.AndroidBridge.onPlayerReady(); }
                            },
                            'onStateChange': function(event) {
                                if (window.AndroidBridge) { window.AndroidBridge.onStateChange(event.data); }
                            },
                            'onError': function(event) {
                                if (window.AndroidBridge) { window.AndroidBridge.onPlayerError(event.data); }
                            }
                        }
                    });
                }
            </script>
        </body>
        </html>
    """.trimIndent()
}
