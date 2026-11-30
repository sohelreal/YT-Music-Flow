package com.musicflow.app.youtube

import com.musicflow.app.youtube.dto.YouTubeChannelsResponse
import com.musicflow.app.youtube.dto.YouTubePlaylistItemsResponse
import com.musicflow.app.youtube.dto.YouTubeSearchResponse
import com.musicflow.app.youtube.dto.YouTubeVideosResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface YouTubeApiService {

    @GET("search")
    suspend fun search(
        @Query("part") part: String = "snippet",
        @Query("q") query: String,
        @Query("type") type: String = "video",
        @Query("maxResults") maxResults: Int = 20,
        @Query("pageToken") pageToken: String? = null,
        @Query("relevanceLanguage") relevanceLanguage: String? = null,
        @Query("eventType") eventType: String? = null,
        @Query("channelId") channelId: String? = null,
        @Query("order") order: String? = null,
        @Query("videoEmbeddable") videoEmbeddable: String? = null,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse

    @GET("videos")
    suspend fun getMostPopularVideos(
        @Query("part") part: String = "snippet,status",
        @Query("chart") chart: String = "mostPopular",
        @Query("videoCategoryId") videoCategoryId: String? = "10",
        @Query("regionCode") regionCode: String = "US",
        @Query("maxResults") maxResults: Int = 25,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("videos")
    suspend fun getVideoStatuses(
        @Query("part") part: String = "status",
        @Query("id") videoIds: String,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("playlistItems")
    suspend fun getPlaylistItems(
        @Query("part") part: String = "snippet",
        @Query("playlistId") playlistId: String,
        @Query("maxResults") maxResults: Int = 25,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubePlaylistItemsResponse

    @GET("channels")
    suspend fun getChannelDetails(
        @Query("part") part: String = "snippet,statistics",
        @Query("id") channelId: String,
        @Query("key") apiKey: String
    ): YouTubeChannelsResponse
}
