package com.sakinah.deen.widget.core

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.sakinah.deen.data.prefs.PreferenceKeys

/**
 * Repaints placed widgets when translation or appearance preferences change elsewhere.
 *
 * Listeners are process-local and strongly held for the life of the process. Writes that make
 * up one selection are coalesced so several preference edits cause a single repaint.
 */
internal object WidgetPreferenceWatcher {

    private const val TAG = "WidgetPreferenceWatcher"
    private val handler = Handler(Looper.getMainLooper())

    private data class Watcher(
        val prefs: SharedPreferences,
        val listener: SharedPreferences.OnSharedPreferenceChangeListener
    )

    @Volatile
    private var watchers: List<Watcher> = emptyList()
    private var pendingRefresh: Runnable? = null

    private fun scheduleRepaint(app: Context) {
        pendingRefresh?.let { handler.removeCallbacks(it) }
        val refresh = Runnable {
            pendingRefresh = null
            WidgetRefresh.requestAll(app)
        }
        pendingRefresh = refresh
        handler.postDelayed(refresh, 200L)
    }

    /** Safe to call repeatedly; registration happens once per process. */
    @Synchronized
    fun ensure(context: Context) {
        if (watchers.isNotEmpty()) return
        val app = context.applicationContext
        val readerPrefs = app.getSharedPreferences(PreferenceKeys.READER_PREFS, Context.MODE_PRIVATE)
        val appPrefs = app.getSharedPreferences(PreferenceKeys.APP_PREFS, Context.MODE_PRIVATE)
        val appearancePrefs = app.getSharedPreferences(
            PreferenceKeys.APPEARANCE_PREFS,
            Context.MODE_PRIVATE
        )

        val translationListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null && key in PreferenceKeys.TRANSLATION_KEYS) {
                Log.d(TAG, "Translation preference changed: $key")
                scheduleRepaint(app)
            }
        }
        val appearanceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null && key in PreferenceKeys.WIDGET_APPEARANCE_KEYS) {
                Log.d(TAG, "Widget appearance preference changed: $key")
                scheduleRepaint(app)
            }
        }

        readerPrefs.registerOnSharedPreferenceChangeListener(translationListener)
        appPrefs.registerOnSharedPreferenceChangeListener(translationListener)
        appearancePrefs.registerOnSharedPreferenceChangeListener(appearanceListener)
        watchers = listOf(
            Watcher(readerPrefs, translationListener),
            Watcher(appPrefs, translationListener),
            Watcher(appearancePrefs, appearanceListener)
        )
    }
}
