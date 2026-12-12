package com.sakinah.deen.widget.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// Keep the original file name: renaming it would strand existing verse cursors and read marks.
private val Context.widgetStateStore by preferencesDataStore(name = "imancore_widget_state")

private val VERSE_CURSOR = longPreferencesKey("verse_cursor")
private val READ_VERSES = stringSetPreferencesKey("read_verse_keys")

data class VerseCursorState(
    val cursor: Long = 0L,
    val readVerseKeys: Set<String> = emptySet()
)

/**
 * The single durable source of truth for mutable widget state.
 *
 * Rendering never writes here. Only explicit user actions move the verse cursor;
 * time-based widgets derive everything from repositories.
 */
class WidgetStateRepository(context: Context) {

    private val appContext = context.applicationContext

    suspend fun verseCursor(): Long = verseCursorUpdates.first()

    /** Observes only the cursor position (kept for callers that do not need read marks). */
    val verseCursorUpdates: Flow<Long> =
        appContext.widgetStateStore.data.map { it[VERSE_CURSOR] ?: 0L }

    /** Observes both cursor position and read marks so toggling read always recomposes. */
    val verseStateUpdates: Flow<VerseCursorState> =
        appContext.widgetStateStore.data.map { prefs ->
            VerseCursorState(
                cursor = prefs[VERSE_CURSOR] ?: 0L,
                readVerseKeys = prefs[READ_VERSES] ?: emptySet()
            )
        }

    /** Moves the cursor by [delta]; negative values walk backwards through the Quran. */
    suspend fun moveVerseCursor(delta: Int): Long {
        var next = 0L
        appContext.widgetStateStore.edit { prefs ->
            val current = prefs[VERSE_CURSOR] ?: 0L
            next = current + delta
            prefs[VERSE_CURSOR] = next
        }
        return next
    }

    suspend fun isVerseRead(verseKey: String): Boolean =
        appContext.widgetStateStore.data.map { verseKey in (it[READ_VERSES] ?: emptySet()) }.first()

    /** Records a verse as read so the check state survives widget and process restarts. */
    suspend fun markVerseRead(verseKey: String) {
        if (verseKey.isBlank()) return
        appContext.widgetStateStore.edit { prefs ->
            prefs[READ_VERSES] = (prefs[READ_VERSES] ?: emptySet()) + verseKey
        }
    }

    suspend fun toggleVerseRead(verseKey: String): Boolean {
        if (verseKey.isBlank()) return false
        var nowRead = false
        appContext.widgetStateStore.edit { prefs ->
            val current = prefs[READ_VERSES] ?: emptySet()
            if (verseKey in current) {
                prefs[READ_VERSES] = current - verseKey
                nowRead = false
            } else {
                prefs[READ_VERSES] = current + verseKey
                nowRead = true
            }
        }
        return nowRead
    }

    suspend fun readVerseCount(): Int =
        appContext.widgetStateStore.data.map { (it[READ_VERSES] ?: emptySet()).size }.first()

    suspend fun clearReadVerses() {
        appContext.widgetStateStore.edit { prefs -> prefs.remove(READ_VERSES) }
    }
}

/** Pure cursor maths so wrapping is unit-testable without Android or a database. */
internal object WidgetCursorMath {
    fun offset(cursor: Long, totalAyahs: Int): Int {
        require(totalAyahs > 0) { "Quran ayah count must be positive" }
        return Math.floorMod(cursor, totalAyahs.toLong()).toInt()
    }
}