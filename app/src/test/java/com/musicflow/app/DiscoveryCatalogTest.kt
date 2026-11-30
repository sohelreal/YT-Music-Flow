package com.musicflow.app

import com.musicflow.app.utilities.DiscoveryCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryCatalogTest {
    @Test
    fun supportedLanguages_containsAllTwelveLanguages() {
        val codes = DiscoveryCatalog.supportedLanguages.map { it.code }.toSet()
        val expected = setOf("bn", "en", "hi", "ar", "ur", "pa", "ta", "te", "tr", "es", "ko", "ja")
        assertEquals(expected, codes)
    }

    @Test
    fun homeSections_containsAllPrimaryDiscoveryCategories() {
        assertTrue(DiscoveryCatalog.homeSections.size >= 14)
        assertTrue(DiscoveryCatalog.homeSections.any { it.id == "trending_music" })
        assertTrue(DiscoveryCatalog.homeSections.any { it.id == "bengali_natok" })
        assertTrue(DiscoveryCatalog.homeSections.any { it.id == "islamic_content" })
        assertTrue(DiscoveryCatalog.homeSections.any { it.id == "live_discovery" && it.isLive })
    }

    @Test
    fun categoriesForLanguage_returnsCuratedCategoriesForBengaliHindiEnglish() {
        assertTrue(DiscoveryCatalog.categoriesForLanguage("bn").size >= 11)
        assertTrue(DiscoveryCatalog.categoriesForLanguage("hi").size >= 11)
        assertTrue(DiscoveryCatalog.categoriesForLanguage("en").size >= 12)
        assertTrue(DiscoveryCatalog.categoriesForLanguage("ko").isNotEmpty())
    }
}
