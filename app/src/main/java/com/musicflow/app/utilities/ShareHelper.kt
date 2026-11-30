package com.musicflow.app.utilities

import android.content.Context
import android.content.Intent
import android.net.Uri

object ShareHelper {
    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share via").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareYouTubeVideo(context: Context, videoId: String, title: String) {
        val url = "https://www.youtube.com/watch?v=$videoId"
        shareText(context, title, "$title\n$url")
    }

    fun openYouTubeExternally(context: Context, videoId: String) {
        val url = "https://www.youtube.com/watch?v=$videoId"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openYouTubeChannelExternally(context: Context, channelId: String) {
        val url = "https://www.youtube.com/channel/$channelId"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
