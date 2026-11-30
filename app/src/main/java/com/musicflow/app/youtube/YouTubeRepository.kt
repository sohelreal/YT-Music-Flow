package com.musicflow.app.youtube

import android.content.Context
import android.text.Html
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.musicflow.app.database.YouTubeCacheDao
import com.musicflow.app.database.YouTubeCacheEntity
import com.musicflow.app.domain.YouTubeErrorType
import com.musicflow.app.domain.YouTubeItem
import com.musicflow.app.domain.YouTubeItemType
import com.musicflow.app.domain.YouTubePage
import com.musicflow.app.domain.YouTubeResult
import com.musicflow.app.settings.PreferencesRepository
import com.musicflow.app.utilities.NetworkMonitor
import com.musicflow.app.youtube.dto.YouTubeErrorEnvelope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class YouTubeRepository(
    context: Context,
    private val cacheDao: YouTubeCacheDao,
    private val preferences: PreferencesRepository,
    private val networkMonitor: NetworkMonitor
) {
    private val gson = Gson()
    private val memoryCache = ConcurrentHashMap<String, Pair<Long, YouTubePage>>()
    private val inFlight = ConcurrentHashMap<String, Deferred<YouTubeResult<YouTubePage>>>()

    private val apiService: YouTubeApiService by lazy {
        val httpCache = Cache(File(context.cacheDir, "youtube_http_cache"), 10L * 1024L * 1024L)
        val client = OkHttpClient.Builder()
            .cache(httpCache)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl("https://www.googleapis.com/youtube/v3/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(YouTubeApiService::class.java)
    }

    suspend fun hasConfiguredApiKey(): Boolean {
        return preferences.getEffectiveYouTubeApiKey().isNotBlank()
    }

    suspend fun search(
        query: String,
        types: String = "video",
        languageCode: String? = null,
        isLive: Boolean = false,
        channelId: String? = null,
        pageToken: String? = null,
        maxResults: Int = 15,
        forceRefresh: Boolean = false
    ): YouTubeResult<YouTubePage> {
        val cacheKey = "search|q=$query|t=$types|l=$languageCode|live=$isLive|ch=$channelId|p=$pageToken|m=$maxResults"
        return executeCached(cacheKey, forceRefresh) { apiKey, dataSaver ->
            val effectiveMax = if (dataSaver) maxResults.coerceAtMost(10) else maxResults
            val embeddable = if (types == "video") "true" else null
            val response = apiService.search(
                query = query,
                type = types,
                maxResults = effectiveMax,
                pageToken = pageToken,
                relevanceLanguage = languageCode,
                eventType = if (isLive && types == "video") "live" else null,
                channelId = channelId,
                order = if (channelId != null) "date" else null,
                videoEmbeddable = embeddable,
                apiKey = apiKey
            )
            val items = response.items.mapNotNull { dto ->
                val snippet = dto.snippet ?: return@mapNotNull null
                val resId = dto.id ?: return@mapNotNull null
                val (itemId, itemType) = when {
                    !resId.videoId.isNullOrBlank() -> resId.videoId to YouTubeItemType.VIDEO
                    !resId.channelId.isNullOrBlank() -> resId.channelId to YouTubeItemType.CHANNEL
                    !resId.playlistId.isNullOrBlank() -> resId.playlistId to YouTubeItemType.PLAYLIST
                    else -> return@mapNotNull null
                }
                YouTubeItem(
                    id = itemId,
                    type = itemType,
                    title = decodeHtml(snippet.title.orEmpty()),
                    channelId = snippet.channelId.orEmpty(),
                    channelTitle = decodeHtml(snippet.channelTitle.orEmpty()),
                    description = decodeHtml(snippet.description.orEmpty()),
                    thumbnailUrl = snippet.thumbnails?.bestUrl(dataSaver).orEmpty(),
                    publishedAt = snippet.publishedAt.orEmpty().take(10),
                    isLive = snippet.liveBroadcastContent == "live"
                )
            }
            YouTubePage(items = items.distinctBy { "${it.type}_${it.id}" }, nextPageToken = response.nextPageToken, fromCache = false)
        }
    }

    suspend fun getTrendingMusic(
        regionCode: String = "US",
        pageToken: String? = null,
        forceRefresh: Boolean = false
    ): YouTubeResult<YouTubePage> {
        val cacheKey = "trending_music|r=$regionCode|p=$pageToken"
        return executeCached(cacheKey, forceRefresh) { apiKey, dataSaver ->
            val response = apiService.getMostPopularVideos(
                videoCategoryId = "10",
                regionCode = regionCode,
                maxResults = if (dataSaver) 10 else 15,
                pageToken = pageToken,
                apiKey = apiKey
            )
            val items = response.items.mapNotNull { dto ->
                val snippet = dto.snippet ?: return@mapNotNull null
                if (dto.id.isBlank()) return@mapNotNull null
                YouTubeItem(
                    id = dto.id,
                    type = YouTubeItemType.VIDEO,
                    title = decodeHtml(snippet.title.orEmpty()),
                    channelId = snippet.channelId.orEmpty(),
                    channelTitle = decodeHtml(snippet.channelTitle.orEmpty()),
                    description = decodeHtml(snippet.description.orEmpty()),
                    thumbnailUrl = snippet.thumbnails?.bestUrl(dataSaver).orEmpty(),
                    publishedAt = snippet.publishedAt.orEmpty().take(10),
                    isLive = snippet.liveBroadcastContent == "live"
                )
            }
            YouTubePage(items = items.distinctBy { "${it.type}_${it.id}" }, nextPageToken = response.nextPageToken, fromCache = false)
        }
    }

    suspend fun getPlaylistItems(
        playlistId: String,
        pageToken: String? = null,
        forceRefresh: Boolean = false
    ): YouTubeResult<YouTubePage> {
        val cacheKey = "playlist|id=$playlistId|p=$pageToken"
        return executeCached(cacheKey, forceRefresh) { apiKey, dataSaver ->
            val response = apiService.getPlaylistItems(
                playlistId = playlistId,
                maxResults = if (dataSaver) 12 else 20,
                pageToken = pageToken,
                apiKey = apiKey
            )
            val items = response.items.mapNotNull { dto ->
                val snippet = dto.snippet ?: return@mapNotNull null
                val videoId = snippet.resourceId?.videoId ?: return@mapNotNull null
                YouTubeItem(
                    id = videoId,
                    type = YouTubeItemType.VIDEO,
                    title = decodeHtml(snippet.title.orEmpty()),
                    channelId = snippet.channelId.orEmpty(),
                    channelTitle = decodeHtml(snippet.channelTitle.orEmpty()),
                    description = decodeHtml(snippet.description.orEmpty()),
                    thumbnailUrl = snippet.thumbnails?.bestUrl(dataSaver).orEmpty(),
                    publishedAt = snippet.publishedAt.orEmpty().take(10)
                )
            }
            YouTubePage(items = items.distinctBy { "${it.type}_${it.id}" }, nextPageToken = response.nextPageToken, fromCache = false)
        }
    }

    suspend fun getWorldPopularMusic(
        regionCode: String?,
        languageCode: String,
        fallbackQuery: String,
        pageToken: String? = null,
        forceRefresh: Boolean = false
    ): YouTubeResult<YouTubePage> {
        if (!regionCode.isNullOrBlank()) {
            val chartResult = getTrendingMusic(
                regionCode = regionCode,
                pageToken = pageToken,
                forceRefresh = forceRefresh
            )
            if (chartResult is YouTubeResult.Success && chartResult.data.items.isNotEmpty()) {
                return chartResult
            }
            if (chartResult is YouTubeResult.Error &&
                (chartResult.type == YouTubeErrorType.MISSING_API_KEY ||
                    chartResult.type == YouTubeErrorType.INVALID_API_KEY ||
                    chartResult.type == YouTubeErrorType.QUOTA_EXCEEDED ||
                    chartResult.type == YouTubeErrorType.NETWORK_ERROR)
            ) {
                return chartResult
            }
        }
        return search(
            query = fallbackQuery,
            types = "video",
            languageCode = languageCode,
            pageToken = pageToken,
            maxResults = 20,
            forceRefresh = forceRefresh
        )
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        memoryCache.clear()
        cacheDao.clearAll()
    }

    private suspend fun executeCached(
        cacheKey: String,
        forceRefresh: Boolean,
        fetcher: suspend (apiKey: String, dataSaver: Boolean) -> YouTubePage
    ): YouTubeResult<YouTubePage> = withContext(Dispatchers.IO) {
        val apiKey = preferences.getEffectiveYouTubeApiKey()
        if (apiKey.isBlank()) {
            return@withContext YouTubeResult.Error(
                YouTubeErrorType.MISSING_API_KEY,
                "YouTube Data API v3 key is not configured yet. Add your key in Settings or local.properties (see API_SETUP.md). Local music playback works fully offline."
            )
        }

        val prefs = preferences.preferencesFlow.first()
        val ttlMs = if (prefs.dataSaverEnabled) 12L * 3600_000L else 6L * 3600_000L
        val now = System.currentTimeMillis()

        if (!forceRefresh) {
            memoryCache[cacheKey]?.let { (ts, page) ->
                if (now - ts < ttlMs) {
                    return@withContext YouTubeResult.Success(page.copy(fromCache = true))
                }
            }
            cacheDao.get(cacheKey)?.let { entity ->
                if (now - entity.cachedAt < ttlMs) {
                    val items = parseCachedItems(entity.payloadJson)
                    if (items != null) {
                        val cachedPage = YouTubePage(items, entity.nextPageToken, fromCache = true)
                        memoryCache[cacheKey] = entity.cachedAt to cachedPage
                        return@withContext YouTubeResult.Success(cachedPage)
                    }
                }
            }
        }

        if (!networkMonitor.isConnected()) {
            cacheDao.get(cacheKey)?.let { stale ->
                val items = parseCachedItems(stale.payloadJson)
                if (items != null) {
                    return@withContext YouTubeResult.Success(
                        YouTubePage(items, stale.nextPageToken, fromCache = true)
                    )
                }
            }
            return@withContext YouTubeResult.Error(
                YouTubeErrorType.NETWORK_ERROR,
                "No internet connection. Check your network and retry, or play local music offline."
            )
        }

        coroutineScope {
            val deferred = inFlight.computeIfAbsent(cacheKey) {
                async {
                    try {
                        val page = fetcher(apiKey, prefs.dataSaverEnabled)
                        memoryCache[cacheKey] = System.currentTimeMillis() to page
                        cacheDao.put(
                            YouTubeCacheEntity(
                                cacheKey = cacheKey,
                                payloadJson = gson.toJson(page.items),
                                nextPageToken = page.nextPageToken,
                                cachedAt = System.currentTimeMillis()
                            )
                        )
                        YouTubeResult.Success(page)
                    } catch (e: HttpException) {
                        mapHttpError(e)
                    } catch (e: IOException) {
                        YouTubeResult.Error(
                            YouTubeErrorType.NETWORK_ERROR,
                            "Network error while contacting YouTube. Please retry."
                        )
                    } catch (e: Exception) {
                        YouTubeResult.Error(
                            YouTubeErrorType.UNKNOWN,
                            e.localizedMessage ?: "Unexpected error loading YouTube content."
                        )
                    } finally {
                        inFlight.remove(cacheKey)
                    }
                }
            }
            deferred.await()
        }
    }

    private fun parseCachedItems(json: String): List<YouTubeItem>? {
        return runCatching {
            val type = object : TypeToken<List<YouTubeItem>>() {}.type
            gson.fromJson<List<YouTubeItem>>(json, type)
        }.getOrNull()
    }

    private fun mapHttpError(e: HttpException): YouTubeResult.Error {
        val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        val parsed = runCatching { gson.fromJson(rawBody, YouTubeErrorEnvelope::class.java) }.getOrNull()
        val reason = parsed?.error?.errors?.firstOrNull()?.reason.orEmpty()
        return when {
            reason.contains("quota", ignoreCase = true) ||
                reason.contains("dailyLimit", ignoreCase = true) -> {
                YouTubeResult.Error(
                    YouTubeErrorType.QUOTA_EXCEEDED,
                    "YouTube Data API daily quota reached. Cached content remains available; please try again after quota resets."
                )
            }
            e.code() == 400 || (e.code() == 403 && reason.contains("key", ignoreCase = true)) -> {
                YouTubeResult.Error(
                    YouTubeErrorType.INVALID_API_KEY,
                    "The configured YouTube Data API v3 key appears invalid or restricted. Verify it in Settings or Google Cloud Console."
                )
            }
            else -> {
                YouTubeResult.Error(
                    YouTubeErrorType.UNKNOWN,
                    parsed?.error?.message ?: "YouTube API request failed (HTTP ${e.code()})."
                )
            }
        }
    }

    private fun decodeHtml(text: String): String {
        return Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString()
    }
}
