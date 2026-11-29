package com.sakinah.deen.widget

import android.content.Context
import android.content.res.Configuration
import com.sakinah.deen.data.prefs.AppearancePreferences
import com.sakinah.deen.data.prefs.SakinahPreferences
import com.sakinah.deen.data.prefs.QuranReaderPreferences
import com.sakinah.deen.ui.theme.ThemeMode
import com.sakinah.deen.ui.theme.UserAppearanceConfig
import kotlin.math.roundToInt

/**
 * Everything a widget needs to honour the app's appearance, reading language and font
 * preferences. Resolved once per Glance update from the same sources the app UI reads, so
 * widgets can never drift from the theme the user picked.
 */
data class WidgetAppearance(
    val palette: WidgetPalette,
    val fontScale: Float,
    val themeMode: ThemeMode,
    val isDark: Boolean,
    val quranTranslationId: Int,
    val quranTranslationLanguage: String,
    val quranTranslationEditionKey: String,
    val hadithLanguageCode: String,
    val arabicFontSize: Int,
    val translationFontSize: Int
) {
    /** Scales a base widget font size by the user's saved font preference. */
    fun font(base: Int): Int = (base * fontScale).roundToInt().coerceIn(8, 34)

    /** Scales an Arabic base size; Arabic script stays a little larger than translation text. */
    fun arabicFont(base: Int): Int = (base * fontScale).roundToInt().coerceIn(12, 40)
}

/** Resolves the full appearance for one widget instance. */
suspend fun widgetAppearanceFor(
    context: Context,
    appWidgetId: Int,
    window: PrayerWindow
): WidgetAppearance {
    val appContext = context.applicationContext
    val style = WidgetPrefsStore.getStyle(appContext, appWidgetId)
    val widgetMode = WidgetPrefsStore.getThemeMode(appContext, appWidgetId)
    val systemDark = (appContext.resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    val appearance = runCatching { AppearancePreferences(appContext).config.value }
        .getOrDefault(UserAppearanceConfig())
    val prefs = runCatching { SakinahPreferences(appContext) }.getOrNull()
    val readerPrefs = runCatching { QuranReaderPreferences(appContext) }.getOrNull()
    val selected = readerPrefs?.selectedTranslation?.value

    val isDark = resolveDarkMode(widgetMode, appearance.themeMode, systemDark)
    return WidgetAppearance(
        palette = resolveWidgetPalette(style, isDark, window, appearance.palette),
        fontScale = appearance.fontScale.multiplier,
        themeMode = appearance.themeMode,
        isDark = isDark,
        quranTranslationId = prefs?.quranTranslationId
            ?: selected?.translationId
            ?: com.sakinah.deen.network.IslamicDataRepository.DEFAULT_TRANSLATION_ID,
        quranTranslationLanguage = prefs?.quranTranslationLanguage?.takeIf { it.isNotBlank() }
            ?: selected?.languageName?.takeIf { it.isNotBlank() }
            ?: "English",
        quranTranslationEditionKey = prefs?.quranTranslationEditionKey.orEmpty(),
        hadithLanguageCode = prefs?.hadithLanguageCode?.takeIf { it.isNotBlank() } ?: "eng",
        arabicFontSize = appearance.arabicFontSize,
        translationFontSize = appearance.translationFontSize
    )
}
