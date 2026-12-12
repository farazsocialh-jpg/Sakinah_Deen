package com.sakinah.deen.widget.verse

import android.content.Context
import com.sakinah.deen.network.IslamicDataRepository
import com.sakinah.deen.widget.core.WidgetCursorMath
import com.sakinah.deen.widget.core.WidgetDependencies
import com.sakinah.deen.widget.core.WidgetStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal data class VerseWidgetContent(
    val reference: String,
    val surahName: String,
    val arabic: String,
    val translation: String,
    val surahNumber: Int,
    val ayahNumber: Int,
    val verseKey: String = "",
    val isRead: Boolean = false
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
 * Content for the current cursor, re-emitted whenever the widget state changes. Collecting this
 * inside the composition is what repaints the ayah after a Next/Prev/check tap, because Glance
 * does not restart `provideGlance` while a widget session is alive.
 */
internal fun verseContentUpdates(context: Context): Flow<VerseWidgetContent> {
    val repository = WidgetStateRepository(context)
    return repository.verseStateUpdates
        .map { state ->
            runCatching { loadVerseContent(context, state.cursor, state.readVerseKeys) }
                .getOrElse { VerseWidgetContent.unavailable() }
        }
        .distinctUntilChanged()
}

/**
 * The reader's own preference is the source of truth: it is what the Quran screen renders.
 * SakinahPreferences remains a fallback for older installs that only wrote that store.
 */
internal fun preferredTranslationId(readerId: Int?, fallbackId: Int): Int =
    readerId?.takeIf { it > 0 } ?: fallbackId

/**
 * Resolves a cursor into the next ayah from the canonical Room ordering — never from a
 * hand-picked list. Wrapping is mathematical, so the cursor can grow for the life of the
 * install without ever running off the end of the Quran.
 */
internal suspend fun loadVerseContent(
    context: Context,
    cursor: Long,
    readKeys: Set<String>? = null
): VerseWidgetContent {
    val dao = WidgetDependencies.quranDao(context) ?: return VerseWidgetContent.unavailable()
    val total = runCatching { dao.countAllAyahs() }.getOrDefault(0)
    if (total <= 0) return VerseWidgetContent.unavailable()

    val offset = WidgetCursorMath.offset(cursor, total)
    val ayah = runCatching { dao.ayahAtOffset(offset) }.getOrNull()
        ?: return VerseWidgetContent.unavailable()

    val translationId = preferredTranslationId(
        readerId = WidgetDependencies.readerTranslationId(context),
        fallbackId = runCatching {
            WidgetDependencies.preferences(context)?.quranTranslationId
        }.getOrNull() ?: IslamicDataRepository.DEFAULT_TRANSLATION_ID
    )
    val translated = runCatching {
        dao.translationText(ayah.surahNumber, ayah.ayahNumber, translationId)
    }.getOrNull()

    val verseKey = ayah.verseKey.takeIf { it.isNotBlank() }
        ?: "${ayah.surahNumber}:${ayah.ayahNumber}"
    val isRead = if (readKeys != null) {
        verseKey in readKeys
    } else {
        runCatching { WidgetStateRepository(context).isVerseRead(verseKey) }.getOrDefault(false)
    }

    return VerseWidgetContent(
        reference = verseKey,
        surahName = ayah.surahNameEnglish?.takeIf { it.isNotBlank() }
            ?: "Surah ${ayah.surahNumber}",
        arabic = ayah.textUthmani,
        translation = translated?.takeIf { it.isNotBlank() }
            ?: ayah.translation?.takeIf { it.isNotBlank() }
            ?: "",
        surahNumber = ayah.surahNumber,
        ayahNumber = ayah.ayahNumber,
        verseKey = verseKey,
        isRead = isRead
    )
}
