package com.sakinah.deen.widget

import com.sakinah.deen.widget.core.UnlockDebounce
import com.sakinah.deen.widget.core.WidgetCursorMath
import com.sakinah.deen.widget.hijri.hijriMonthName
import com.sakinah.deen.widget.prayer.formatCountdown
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLogicTest {

    @Test
    fun cursor_wraps_in_both_directions() {
        assertEquals(0, WidgetCursorMath.offset(0, 6236))
        assertEquals(6235, WidgetCursorMath.offset(-1, 6236))
        assertEquals(0, WidgetCursorMath.offset(6236, 6236))
        assertEquals(5, WidgetCursorMath.offset(6241, 6236))
        assertEquals(6230, WidgetCursorMath.offset(-6, 6236))
    }

    @Test
    fun unlock_debounce_ignores_duplicate_broadcasts() {
        assertTrue(UnlockDebounce.shouldAccept(0L, 1_000L))
        assertFalse(UnlockDebounce.shouldAccept(1_000L, 1_200L))
        assertTrue(UnlockDebounce.shouldAccept(1_000L, 1_750L))
    }

    @Test
    fun countdown_formats_hours_and_minutes() {
        assertEquals("in 45m", formatCountdown(Duration.ofMinutes(45)))
        assertEquals("in 2h 5m", formatCountdown(Duration.ofMinutes(125)))
        assertEquals("in 0m", formatCountdown(Duration.ofSeconds(-30)))
    }

    @Test
    fun hijri_months_are_one_based_and_safe() {
        assertEquals("Muharram", hijriMonthName(1))
        assertEquals("Ramadan", hijriMonthName(9))
        assertEquals("Dhu al-Hijjah", hijriMonthName(12))
        assertEquals("Muharram", hijriMonthName(99))
    }
}
