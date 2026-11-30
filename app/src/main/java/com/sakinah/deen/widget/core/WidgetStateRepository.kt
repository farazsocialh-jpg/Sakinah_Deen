package com.sakinah.deen.widget.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetStateStore by preferencesDataStore(name = "imancore_widget_state")

private val VERSE_CURSOR = longPreferencesKey("verse_cursor")

/**
 * The single durable source of truth for mutable widget state.
 *
 * Rendering never writes here. Only explicit user actions (Next/Prev) and the unlock
 * trigger move the verse cursor; time-based widgets derive everything from repositories.
 */
class WidgetStateRepository(context: Context) {

    private val appContext = context.applicationContext

    suspend fun verseCursor(): Long =
        appContext.widgetStateStore.data.map { it[VERSE_CURSOR] ?: 0L }.first()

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
}

/** Pure cursor maths so wrapping is unit-testable without Android or a database. */
internal object WidgetCursorMath {
    fun offset(cursor: Long, totalAyahs: Int): Int {
        require(totalAyahs > 0) { "Quran ayah count must be positive" }
        return Math.floorMod(cursor, totalAyahs.toLong()).toInt()
    }
}

/** Suppresses duplicate unlock broadcasts from OEMs or receiver re-arming. */
internal object UnlockDebounce {
    fun shouldAccept(lastAtMs: Long, nowAtMs: Long, minGapMs: Long = 700L): Boolean =
        lastAtMs == 0L || nowAtMs - lastAtMs >= minGapMs
}
