package com.sakinah.deen.data.prefs

/**
 * Single home for preference file names and keys that more than one layer needs.
 *
 * Preference classes alias these constants so the stored strings are defined once, and the
 * widget layer can observe the same keys without those classes exposing their internals.
 */
internal object PreferenceKeys {

    const val APPEARANCE_PREFS = "sakinah_appearance_preferences"
    const val READER_PREFS = "sakinah_quran_reader"
    const val APP_PREFS = "sakinah_preferences"

    const val READER_TRANSLATION_ID = "quran_translation_id"
    const val READER_TRANSLATION_LANGUAGE = "quran_translation_language"
    const val READER_TRANSLATION_ISO = "quran_translation_iso"
    const val READER_TRANSLATION_EDITION_KEY = "quran_translation_edition_key"
    const val READER_TRANSLATION_SOURCE = "quran_translation_source"

    /** All writes that make up one reader translation selection. */
    val TRANSLATION_KEYS = setOf(
        READER_TRANSLATION_ID,
        READER_TRANSLATION_LANGUAGE,
        READER_TRANSLATION_ISO,
        READER_TRANSLATION_EDITION_KEY,
        READER_TRANSLATION_SOURCE
    )

    const val APP_TRANSLATION_ID = "quran_translation_id"
    const val APP_TRANSLATION_LANGUAGE = "quran_translation_language"
    const val APP_TRANSLATION_EDITION_KEY = "quran_translation_edition_key"
    const val APP_TRANSLATION_SOURCE = "quran_translation_source"

    /** User confirmation that the OEM battery screen is set to "Unrestricted". */
    const val BATTERY_UNRESTRICTED_ACK = "battery_unrestricted_acknowledged"

    const val WIDGET_FONT_FAMILY = "widget_font_family"
    const val WIDGET_TEXT_SCALE = "widget_text_scale"
    const val FONT_SCALE = "font_scale_preset"
    const val THEME_MODE = "theme_mode"
    const val PALETTE = "sakinah_palette"

    /** Appearance writes that must immediately repaint placed widgets. */
    val WIDGET_APPEARANCE_KEYS = setOf(
        WIDGET_FONT_FAMILY,
        WIDGET_TEXT_SCALE,
        FONT_SCALE,
        THEME_MODE,
        PALETTE
    )
}
