package com.sakinah.deen.ui

import com.sakinah.deen.data.prefs.QuranReadingLayout
import com.sakinah.deen.ui.screens.UserAppearanceConfigSaver
import com.sakinah.deen.ui.theme.FontScalePreset
import com.sakinah.deen.ui.theme.SakinahPalette
import com.sakinah.deen.ui.theme.ThemeMode
import com.sakinah.deen.ui.theme.UserAppearanceConfig
import com.sakinah.deen.ui.theme.WidgetFontFamily
import com.sakinah.deen.ui.theme.WidgetTextScale
import org.junit.Assert.assertEquals
import org.junit.Test

class UserAppearanceConfigSaverTest {

    @Test
    fun encodeDecodeRoundTripsWidgetTypography() {
        val config = UserAppearanceConfig(
            userName = "Amina",
            themeMode = ThemeMode.DARK,
            palette = SakinahPalette.MADINAH_SAND,
            fontScale = FontScalePreset.LARGE,
            quranReadingLayout = QuranReadingLayout.SPLIT_COLUMN,
            onboardingCompleted = true,
            widgetFontFamily = WidgetFontFamily.SERIF,
            widgetTextScale = WidgetTextScale.EXTRA_LARGE
        )
        val encoded = UserAppearanceConfigSaver.encode(config)
        assertEquals(18, encoded.size)
        assertEquals(config, UserAppearanceConfigSaver.decode(encoded))
    }

    @Test
    fun legacySavedListStillRestoresWithoutWidgetFields() {
        val legacy = listOf(
            "Bilal", "Student", "ALL_IN_ONE", "LIGHT", "EMERALD_SANCTUARY", "STANDARD",
            "false", "true", "MALE", "CLASSIC_COMPACT", "THUMB_BOTTOM_DOCK",
            "COMPACT_DROPDOWN", "true", "24", "16", "true"
        )
        val restored = UserAppearanceConfigSaver.decode(legacy)
        assertEquals(true, restored.onboardingCompleted)
        assertEquals(WidgetFontFamily.SYSTEM, restored.widgetFontFamily)
        assertEquals(WidgetTextScale.STANDARD, restored.widgetTextScale)
    }
}
