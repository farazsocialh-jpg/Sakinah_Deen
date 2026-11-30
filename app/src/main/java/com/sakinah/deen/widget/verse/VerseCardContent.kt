package com.sakinah.deen.widget.verse

import android.content.Context
import com.sakinah.deen.network.IslamicDataRepository
import com.sakinah.deen.widget.core.WidgetCursorMath
import com.sakinah.deen.widget.core.WidgetDependencies

internal data class VerseWidgetContent(
    val reference: String,
    val surahName: String,
    val arabic: String,
    val translation: String,
    val surahNumber: Int,
    val ayahNumber: Int
) {
    val isAvailable: Boolean get() = arabic.isNotBlank()

    companion object {
        fun unavailable() = VerseWidgetContent(
            reference = "",
            surahName = "",
            arabic = "",
            translation = "",
            surahNumber = 0,
            ayahNumber = 0
        )
    }
}

/**
 * Resolves a cursor into the next ayah from the canonical Room ordering — never from a
 * hand-picked list. Wrapping is mathematical, so the cursor can grow for the life of the
 * install without ever running off the end of the Quran.
 */
internal suspend fun loadVerseContent(context: Context, cursor: Long): VerseWidgetContent {
    val dao = WidgetDependencies.quranDao(context) ?: return VerseWidgetContent.unavailable()
    val total = runCatching { dao.countAllAyahs() }.getOrDefault(0)
    if (total <= 0) return VerseWidgetContent.unavailable()

    val offset = WidgetCursorMath.offset(cursor, total)
    val ayah = runCatching { dao.ayahAtOffset(offset) }.getOrNull()
        ?: return VerseWidgetContent.unavailable()

    val translationId = WidgetDependencies.preferences(context)?.quranTranslationId
        ?: IslamicDataRepository.DEFAULT_TRANSLATION_ID
    val translated = runCatching {
        dao.translationText(ayah.surahNumber, ayah.ayahNumber, translationId)
    }.getOrNull()

    return VerseWidgetContent(
        reference = ayah.verseKey.takeIf { it.isNotBlank() }
            ?: "${ayah.surahNumber}:${ayah.ayahNumber}",
        surahName = ayah.surahNameEnglish?.takeIf { it.isNotBlank() }
            ?: "Surah ${ayah.surahNumber}",
        arabic = ayah.textUthmani,
        translation = translated?.takeIf { it.isNotBlank() }
            ?: ayah.translation?.takeIf { it.isNotBlank() }
            ?: "",
        surahNumber = ayah.surahNumber,
        ayahNumber = ayah.ayahNumber
    )
}
