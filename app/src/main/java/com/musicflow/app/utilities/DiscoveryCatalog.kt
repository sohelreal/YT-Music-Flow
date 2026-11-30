package com.musicflow.app.utilities

import com.musicflow.app.domain.CategoryItem
import com.musicflow.app.domain.HomeSectionConfig
import com.musicflow.app.domain.LanguageOption
import com.musicflow.app.domain.YouTubeItemType

data class WorldMusicRegion(
    val id: String,
    val label: String,
    val regionCode: String?,
    val languageCode: String,
    val fallbackQuery: String
)

object DiscoveryCatalog {

    val worldMusicRegions: List<WorldMusicRegion> = listOf(
        WorldMusicRegion("global", "Global Top Hits", "US", "en", "latest popular official music video 2026"),
        WorldMusicRegion("bd", "Bangladesh / বাংলা", "BD", "bn", "latest popular bangla song official music video"),
        WorldMusicRegion("in", "India / Bollywood", "IN", "hi", "latest hindi bollywood hit song official video"),
        WorldMusicRegion("uk", "UK & Europe", "GB", "en", "uk top hits official music video"),
        WorldMusicRegion("kr", "K-Pop / Korea", "KR", "ko", "latest popular kpop official music video"),
        WorldMusicRegion("latin", "Latin & Spanish", "ES", "es", "latest popular spanish latin music video"),
        WorldMusicRegion("ar", "Arabic Hits", "SA", "ar", "latest popular arabic music video"),
        WorldMusicRegion("jp", "J-Pop / Japan", "JP", "ja", "latest popular japanese music video"),
        WorldMusicRegion("punjabi", "Punjabi Hits", null, "pa", "latest popular punjabi song official music video"),
        WorldMusicRegion("islamic", "Islamic Nasheed", null, "bn", "popular islamic nasheed gojol official"),
        WorldMusicRegion("chill", "Acoustic & Chill", null, "en", "relaxing acoustic pop chill music official")
    )

    val supportedLanguages: List<LanguageOption> = listOf(
        LanguageOption("bn", "Bengali", "বাংলা", "BD", "popular bengali songs", "bengali natok cinema"),
        LanguageOption("en", "English", "English", "US", "popular english music", "english movies documentaries"),
        LanguageOption("hi", "Hindi", "हिन्दी", "IN", "popular hindi bollywood songs", "hindi movies entertainment"),
        LanguageOption("ar", "Arabic", "العربية", "SA", "popular arabic music nasheed", "arabic documentaries lectures"),
        LanguageOption("ur", "Urdu", "اردو", "PK", "popular urdu songs ghazal", "urdu drama documentary"),
        LanguageOption("pa", "Punjabi", "ਪੰਜਾਬੀ", "IN", "popular punjabi songs hits", "punjabi music movies"),
        LanguageOption("ta", "Tamil", "தமிழ்", "IN", "popular tamil songs hits", "tamil movies songs"),
        LanguageOption("te", "Telugu", "తెలుగు", "IN", "popular telugu songs hits", "telugu movies entertainment"),
        LanguageOption("tr", "Turkish", "Türkçe", "TR", "popular turkish music", "turkish series documentary"),
        LanguageOption("es", "Spanish", "Español", "ES", "popular spanish latin music", "spanish movies documentaries"),
        LanguageOption("ko", "Korean", "한국어", "KR", "popular kpop korean music", "korean drama ost"),
        LanguageOption("ja", "Japanese", "日本語", "JP", "popular jpop japanese music", "japanese documentary music")
    )

    val homeSections: List<HomeSectionConfig> = listOf(
        HomeSectionConfig("trending_music", "Trending Music", "trending official music video", "en", useTrendingMusicChart = true),
        HomeSectionConfig("bengali_music", "Popular Bengali Music", "popular bangla official music video", "bn"),
        HomeSectionConfig("hindi_music", "Popular Hindi Music", "popular hindi bollywood music video", "hi"),
        HomeSectionConfig("english_music", "Popular English Music", "popular english official music video", "en"),
        HomeSectionConfig("recommended_playlists", "Recommended Playlists", "top music hits playlist", "en", itemType = YouTubeItemType.PLAYLIST),
        HomeSectionConfig("popular_movies", "Popular Movies", "full official movie hd", "en"),
        HomeSectionConfig("bengali_natok", "Bengali Dramas & Natoks", "bangla natok full drama", "bn"),
        HomeSectionConfig("hindi_entertainment", "Hindi Entertainment", "hindi drama web series comedy show", "hi"),
        HomeSectionConfig("english_entertainment", "English Entertainment", "english entertainment show trailers", "en"),
        HomeSectionConfig("documentaries", "Documentaries", "full documentary science history nature", "en"),
        HomeSectionConfig("islamic_content", "Islamic Content", "islamic lecture nasheed recitation", "bn"),
        HomeSectionConfig("educational", "Educational Videos", "educational lecture technology science tutorial", "en"),
        HomeSectionConfig("podcasts", "Podcasts", "full podcast interview technology career", "en"),
        HomeSectionConfig("live_discovery", "Live Now", "live music news radio stream", "en", isLive = true)
    )

    val bengaliCategories: List<CategoryItem> = listOf(
        CategoryItem("bn_adhunik", "বাংলা আধুনিক গান", "বাংলা আধুনিক গান bangla adhunik gaan", "bn"),
        CategoryItem("bn_rabindra", "রবীন্দ্রসংগীত", "রবীন্দ্রসংগীত rabindra sangeet", "bn"),
        CategoryItem("bn_nazrul", "নজরুলগীতি", "নজরুলগীতি nazrul geeti", "bn"),
        CategoryItem("bn_baul", "বাউল গান", "বাউল গান bangla baul gaan", "bn"),
        CategoryItem("bn_folk", "লোকগীতি", "বাংলা লোকগীতি bangla folk song", "bn"),
        CategoryItem("bn_band", "ব্যান্ড সংগীত", "bangla band song rock music", "bn"),
        CategoryItem("bn_cinema_songs", "বাংলা সিনেমার গান", "বাংলা সিনেমার গান bangla movie songs", "bn"),
        CategoryItem("bn_natok", "বাংলা নাটক", "বাংলা নাটক full bangla natok", "bn"),
        CategoryItem("bn_cinema", "বাংলা সিনেমা", "বাংলা সিনেমা full bangla movie", "bn"),
        CategoryItem("bn_islamic_song", "ইসলামিক সংগীত", "ইসলামিক সংগীত bangla islamic gojol nasheed", "bn"),
        CategoryItem("bn_islamic_talk", "ইসলামিক আলোচনা", "ইসলামিক আলোচনা bangla islamic lecture waz", "bn")
    )

    val hindiCategories: List<CategoryItem> = listOf(
        CategoryItem("hi_bollywood", "Bollywood Hits", "bollywood hit songs official video", "hi"),
        CategoryItem("hi_old", "Old Hindi Songs", "old classic hindi evergreen songs", "hi"),
        CategoryItem("hi_romantic", "Romantic Songs", "hindi romantic songs official", "hi"),
        CategoryItem("hi_sad", "Sad Songs", "hindi soulful sad songs", "hi"),
        CategoryItem("hi_movies", "Hindi Movies", "hindi full movie official", "hi"),
        CategoryItem("hi_drama", "Hindi Drama", "hindi drama full episode", "hi"),
        CategoryItem("hi_webseries", "Web Series", "hindi web series official episodes", "hi"),
        CategoryItem("hi_punjabi", "Punjabi Music", "punjabi hit songs official music video", "hi"),
        CategoryItem("hi_ghazal", "Ghazal", "hindi urdu classic ghazal songs", "hi"),
        CategoryItem("hi_bhajan", "Bhajan", "hindi devotional bhajan songs", "hi"),
        CategoryItem("hi_sufi", "Sufi Music", "hindi sufi music qawwali songs", "hi")
    )

    val englishCategories: List<CategoryItem> = listOf(
        CategoryItem("en_pop", "Pop", "popular english pop songs official", "en"),
        CategoryItem("en_rock", "Rock", "classic modern rock songs official", "en"),
        CategoryItem("en_hiphop", "Hip-Hop", "hip hop rap music official video", "en"),
        CategoryItem("en_rnb", "R&B", "r&b soul music official video", "en"),
        CategoryItem("en_jazz", "Jazz", "smooth instrumental jazz music", "en"),
        CategoryItem("en_classical", "Classical", "classical symphony orchestra music", "en"),
        CategoryItem("en_country", "Country", "country music official songs", "en"),
        CategoryItem("en_edm", "EDM", "electronic dance edm music mix", "en"),
        CategoryItem("en_instrumental", "Instrumental", "relaxing instrumental acoustic piano music", "en"),
        CategoryItem("en_movies", "English Movies", "english full movie official hd", "en"),
        CategoryItem("en_docs", "Documentaries", "full length english documentary", "en"),
        CategoryItem("en_podcasts", "Podcasts", "english full podcast episodes", "en")
    )

    fun categoriesForLanguage(languageCode: String): List<CategoryItem> {
        return when (languageCode) {
            "bn" -> bengaliCategories
            "hi" -> hindiCategories
            "en" -> englishCategories
            else -> {
                val lang = supportedLanguages.firstOrNull { it.code == languageCode }
                    ?: return englishCategories
                listOf(
                    CategoryItem("${lang.code}_music", "${lang.name} Music", lang.defaultMusicQuery, lang.code),
                    CategoryItem("${lang.code}_videos", "${lang.name} Entertainment", lang.defaultVideoQuery, lang.code),
                    CategoryItem("${lang.code}_movies", "${lang.name} Movies", "${lang.name} full movies official", lang.code),
                    CategoryItem("${lang.code}_docs", "${lang.name} Documentaries", "${lang.name} documentary", lang.code),
                    CategoryItem("${lang.code}_live", "${lang.name} Live", "${lang.name} live stream", lang.code, isLive = true)
                )
            }
        }
    }
}
