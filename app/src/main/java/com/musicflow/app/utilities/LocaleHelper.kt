package com.musicflow.app.utilities

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object LocaleHelper {
    val supportedAppLocales: List<Pair<String, String>> = listOf(
        "system" to "System Default",
        "en" to "English",
        "bn" to "বাংলা (Bengali)",
        "hi" to "हिन्दी (Hindi)"
    )

    fun applyLanguage(languageTag: String) {
        val locales = if (languageTag == "system" || languageTag.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageTag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
