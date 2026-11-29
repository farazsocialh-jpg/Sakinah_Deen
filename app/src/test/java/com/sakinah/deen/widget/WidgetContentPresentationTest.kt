package com.sakinah.deen.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetContentPresentationTest {

    @Test
    fun ellipsizeCutsOnAWordBoundaryAndNeverExceedsTheBudget() {
        val text = "Remember Allah and He will remember you in this life and the hereafter"
        val short = ellipsize(text, 24)
        assertTrue(short.endsWith("…"))
        assertTrue(short.length <= 25)
        assertEquals("Remember Allah and He…", short)
    }

    @Test
    fun ellipsizeLeavesShortTextUntouched() {
        assertEquals("SubhanAllah", ellipsize("SubhanAllah", 40))
    }

    @Test
    fun unseededQuranAlwaysStartsAtSurahOneAyahOne() {
        val first = unseededAyah()
        assertEquals(1, first.surahNumber)
        assertEquals(1, first.ayahNumber)
        assertEquals("1:1", first.reference)
        assertEquals("Al-Fatihah", first.surahName)
        assertTrue(first.arabic.isNotBlank())
    }

    @Test
    fun fontScaleRespectsTheSavedPreference() {
        val appearance = WidgetAppearance(
            palette = resolveWidgetPalette(WidgetStyle.FROSTED_GLASS, false, PrayerWindow.DHUHR),
            fontScale = 1.24f,
            themeMode = com.sakinah.deen.ui.theme.ThemeMode.SYSTEM,
            isDark = false,
            quranTranslationId = 20,
            quranTranslationLanguage = "English",
            quranTranslationEditionKey = "",
            hadithLanguageCode = "eng",
            arabicFontSize = 24,
            translationFontSize = 16
        )
        assertEquals(17, appearance.font(14))
        assertEquals(30, appearance.arabicFont(24))
    }
}
