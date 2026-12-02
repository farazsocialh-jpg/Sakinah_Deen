package com.sakinah.deen.widget

import com.sakinah.deen.widget.core.WidgetCursorMath
import androidx.glance.text.FontFamily
import com.sakinah.deen.ui.theme.WidgetFontFamily
import com.sakinah.deen.widget.core.glanceFontFamily
import com.sakinah.deen.widget.hijri.hijriMonthName
import com.sakinah.deen.widget.prayer.formatCountdown
import com.sakinah.deen.widget.verse.preferredTranslationId
import java.time.Duration
import org.junit.Assert.assertEquals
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
    fun widget_translation_follows_the_reader_selection() {
        assertEquals(97, preferredTranslationId(97, 20))
        assertEquals(20, preferredTranslationId(0, 20))
        assertEquals(20, preferredTranslationId(null, 20))
    }

    @Test
    fun widget_font_family_maps_to_a_glance_system_family() {
        assertEquals(FontFamily.SansSerif, glanceFontFamily(WidgetFontFamily.SYSTEM))
        assertEquals(FontFamily.Serif, glanceFontFamily(WidgetFontFamily.SERIF))
        assertEquals(FontFamily.Monospace, glanceFontFamily(WidgetFontFamily.MONOSPACE))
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
