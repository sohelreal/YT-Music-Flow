package com.musicflow.app

import com.musicflow.app.utilities.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatterTest {
    @Test
    fun formatDuration_handlesMinutesAndSeconds() {
        assertEquals("0:00", TimeFormatter.formatDuration(0L))
        assertEquals("0:05", TimeFormatter.formatDuration(5_000L))
        assertEquals("3:45", TimeFormatter.formatDuration(225_000L))
    }

    @Test
    fun formatDuration_handlesHoursAndNegativeInput() {
        assertEquals("1:01:05", TimeFormatter.formatDuration(3_665_000L))
        assertEquals("0:00", TimeFormatter.formatDuration(-500L))
    }

    @Test
    fun formatListeningSummary_formatsCorrectly() {
        assertEquals("< 1m", TimeFormatter.formatListeningSummary(15_000L))
        assertEquals("42m", TimeFormatter.formatListeningSummary(42 * 60_000L))
        assertEquals("2h 15m", TimeFormatter.formatListeningSummary(135 * 60_000L))
    }
}
