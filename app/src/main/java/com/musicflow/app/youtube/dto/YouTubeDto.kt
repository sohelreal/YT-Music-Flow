package com.musicflow.app.youtube.dto

import com.google.gson.annotations.SerializedName

data class YouTubeSearchResponse(
    @SerializedName("nextPageToken") val nextPageToken: String? = null,
    @SerializedName("items") val items: List<YouTubeSearchItemDto> = emptyList()
)

data class YouTubeSearchItemDto(
    @SerializedName("id") val id: YouTubeResourceIdDto? = null,
    @SerializedName("snippet") val snippet: YouTubeSnippetDto? = null
)

data class YouTubeResourceIdDto(
    @SerializedName("kind") val kind: String? = null,
    @SerializedName("videoId") val videoId: String? = null,
    @SerializedName("channelId") val channelId: String? = null,
    @SerializedName("playlistId") val playlistId: String? = null
)

data class YouTubeVideosResponse(
    @SerializedName("nextPageToken") val nextPageToken: String? = null,
    @SerializedName("items") val items: List<YouTubeVideoItemDto> = emptyList()
)

data class YouTubeVideoStatusDto(
    @SerializedName("embeddable") val embeddable: Boolean? = null,
    @SerializedName("privacyStatus") val privacyStatus: String? = null
)

data class YouTubeVideoItemDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("snippet") val snippet: YouTubeSnippetDto? = null,
    @SerializedName("status") val status: YouTubeVideoStatusDto? = null
)

data class YouTubePlaylistItemsResponse(
    @SerializedName("nextPageToken") val nextPageToken: String? = null,
    @SerializedName("items") val items: List<YouTubePlaylistItemDto> = emptyList()
)

data class YouTubePlaylistItemDto(
    @SerializedName("snippet") val snippet: YouTubePlaylistItemSnippetDto? = null
)

data class YouTubePlaylistItemSnippetDto(
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("channelId") val channelId: String? = null,
    @SerializedName("channelTitle") val channelTitle: String? = null,
    @SerializedName("publishedAt") val publishedAt: String? = null,
    @SerializedName("thumbnails") val thumbnails: YouTubeThumbnailsDto? = null,
    @SerializedName("resourceId") val resourceId: YouTubeResourceIdDto? = null
)

data class YouTubeChannelsResponse(
    @SerializedName("items") val items: List<YouTubeChannelItemDto> = emptyList()
)

data class YouTubeChannelItemDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("snippet") val snippet: YouTubeSnippetDto? = null,
    @SerializedName("statistics") val statistics: YouTubeChannelStatsDto? = null
)

data class YouTubeChannelStatsDto(
    @SerializedName("subscriberCount") val subscriberCount: String? = null,
    @SerializedName("videoCount") val videoCount: String? = null
)

data class YouTubeSnippetDto(
    @SerializedName("publishedAt") val publishedAt: String? = null,
    @SerializedName("channelId") val channelId: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("channelTitle") val channelTitle: String? = null,
    @SerializedName("liveBroadcastContent") val liveBroadcastContent: String? = null,
    @SerializedName("thumbnails") val thumbnails: YouTubeThumbnailsDto? = null
)

data class YouTubeThumbnailsDto(
    @SerializedName("default") val defaultThumb: YouTubeThumbnailDto? = null,
    @SerializedName("medium") val medium: YouTubeThumbnailDto? = null,
    @SerializedName("high") val high: YouTubeThumbnailDto? = null
) {
    fun bestUrl(dataSaver: Boolean): String {
        return if (dataSaver) {
            defaultThumb?.url ?: medium?.url ?: high?.url ?: ""
        } else {
            high?.url ?: medium?.url ?: defaultThumb?.url ?: ""
        }
    }
}

data class YouTubeThumbnailDto(
    @SerializedName("url") val url: String? = null
)

data class YouTubeErrorEnvelope(
    @SerializedName("error") val error: YouTubeErrorBody? = null
)

data class YouTubeErrorBody(
    @SerializedName("code") val code: Int? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("errors") val errors: List<YouTubeErrorDetail>? = null
)

data class YouTubeErrorDetail(
    @SerializedName("reason") val reason: String? = null
)
