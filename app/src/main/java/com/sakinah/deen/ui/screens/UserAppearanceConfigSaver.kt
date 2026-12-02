package com.sakinah.deen.ui.screens

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import com.sakinah.deen.ui.theme.FontScalePreset
import com.sakinah.deen.ui.theme.PrayerGuideGender
import com.sakinah.deen.ui.theme.SakinahPalette
import com.sakinah.deen.ui.theme.ThemeMode
import com.sakinah.deen.ui.theme.UserAppearanceConfig
import com.sakinah.deen.ui.theme.UserObjective
import com.sakinah.deen.ui.theme.WidgetFontFamily
import com.sakinah.deen.ui.theme.WidgetTextScale

/**
 * Positional saver for onboarding's in-progress appearance preview.
 *
 * Indices are named so a future field cannot silently land on a legacy slot. Index 15 used to
 * hold an onboarding flag in older builds; it is preserved rather than reused because a
 * restored process may still hand us that older list.
 */
internal object UserAppearanceConfigSaver : Saver<UserAppearanceConfig, List<String>> {

    private const val NAME = 0
    private const val EXPERIENCE = 1
    private const val OBJECTIVE = 2
    private const val THEME = 3
    private const val PALETTE = 4
    private const val FONT_SCALE = 5
    private const val FOCUS_MODE = 6
    private const val AUTO_HIDE_BARS = 7
    private const val GUIDE_GENDER = 8
    private const val SALAH_LAYOUT = 9
    private const val QURAN_LAYOUT = 10
    private const val HADITH_LAYOUT = 11
    private const val ONBOARDING = 12
    private const val ARABIC_FONT = 13
    private const val TRANSLATION_FONT = 14
    private const val LEGACY_ONBOARDING = 15
    private const val WIDGET_FONT_FAMILY = 16
    private const val WIDGET_TEXT_SCALE = 17

    private const val ARABIC_FONT_MIN = 18
    private const val ARABIC_FONT_MAX = 36
    private const val TRANSLATION_FONT_MIN = 12
    private const val TRANSLATION_FONT_MAX = 24

    fun encode(config: UserAppearanceConfig): List<String> = listOf(
        config.userName,
        config.experienceLevel,
        config.objective.name,
        config.themeMode.name,
        config.palette.name,
        config.fontScale.name,
        config.focusModeHideDistractions.toString(),
        config.autoHideBarsOnScroll.toString(),
        config.prayerGuideGender.name,
        config.salahHomeLayout.name,
        config.quranReadingLayout.name,
        config.hadithReadingLayout.name,
        config.onboardingCompleted.toString(),
        config.arabicFontSize.toString(),
        config.translationFontSize.toString(),
        // Legacy slot kept for old saved state; see the class comment.
        config.onboardingCompleted.toString(),
        config.widgetFontFamily.name,
        config.widgetTextScale.name
    )

    fun decode(values: List<String>): UserAppearanceConfig = UserAppearanceConfig(
        userName = values[NAME],
        experienceLevel = values[EXPERIENCE],
        objective = runCatching { UserObjective.valueOf(values[OBJECTIVE]) }
            .getOrDefault(UserObjective.ALL_IN_ONE),
        themeMode = runCatching { ThemeMode.valueOf(values[THEME]) }
            .getOrDefault(ThemeMode.SYSTEM),
        palette = runCatching { SakinahPalette.valueOf(values[PALETTE]) }
            .getOrDefault(SakinahPalette.EMERALD_SANCTUARY),
        fontScale = runCatching { FontScalePreset.valueOf(values[FONT_SCALE]) }
            .getOrDefault(FontScalePreset.STANDARD),
        focusModeHideDistractions = values[FOCUS_MODE].toBoolean(),
        autoHideBarsOnScroll = values[AUTO_HIDE_BARS].toBoolean(),
        prayerGuideGender = runCatching { PrayerGuideGender.valueOf(values[GUIDE_GENDER]) }
            .getOrDefault(PrayerGuideGender.MALE),
        salahHomeLayout = values.getOrNull(SALAH_LAYOUT)
            ?.let { runCatching { com.sakinah.deen.data.prefs.SalahHomeLayout.valueOf(it) }.getOrNull() }
            ?: com.sakinah.deen.data.prefs.SalahHomeLayout.CLASSIC_COMPACT,
        quranReadingLayout = com.sakinah.deen.data.prefs.QuranReadingLayout
            .fromStoredName(values.getOrNull(QURAN_LAYOUT))
            ?: com.sakinah.deen.data.prefs.QuranReadingLayout.THUMB_BOTTOM_DOCK,
        hadithReadingLayout = values.getOrNull(HADITH_LAYOUT)
            ?.let { runCatching { com.sakinah.deen.data.prefs.HadithReadingLayout.valueOf(it) }.getOrNull() }
            ?: com.sakinah.deen.data.prefs.HadithReadingLayout.COMPACT_DROPDOWN,
        onboardingCompleted = values.getOrNull(LEGACY_ONBOARDING)?.toBoolean()
            ?: values[ONBOARDING].toBoolean(),
        arabicFontSize = values.getOrNull(ARABIC_FONT)?.toIntOrNull()
            ?.coerceIn(ARABIC_FONT_MIN, ARABIC_FONT_MAX) ?: 24,
        translationFontSize = values.getOrNull(TRANSLATION_FONT)?.toIntOrNull()
            ?.coerceIn(TRANSLATION_FONT_MIN, TRANSLATION_FONT_MAX) ?: 16,
        widgetFontFamily = values.getOrNull(WIDGET_FONT_FAMILY)
            ?.let { runCatching { WidgetFontFamily.valueOf(it) }.getOrNull() }
            ?: WidgetFontFamily.SYSTEM,
        widgetTextScale = values.getOrNull(WIDGET_TEXT_SCALE)
            ?.let { runCatching { WidgetTextScale.valueOf(it) }.getOrNull() }
            ?: WidgetTextScale.STANDARD
    )

    override fun SaverScope.save(value: UserAppearanceConfig): List<String> = encode(value)

    override fun restore(value: List<String>): UserAppearanceConfig = decode(value)
}
