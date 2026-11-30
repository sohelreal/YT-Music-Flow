package com.musicflow.app

import com.musicflow.app.domain.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class DomainModelsTest {
    @Test
    fun appThemeMode_fromKey_resolvesCorrectly() {
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("dark"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromKey("light"))
        assertEquals(AppThemeMode.AMOLED, AppThemeMode.fromKey("amoled"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("unknown_value"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey(null))
    }
}
