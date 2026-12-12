package com.sakinah.deen.widget.core

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.glance.appwidget.AppWidgetId
import androidx.glance.appwidget.GlanceAppWidget
import com.sakinah.deen.widget.hijri.HijriCardReceiver
import com.sakinah.deen.widget.hijri.HijriCardWidget
import com.sakinah.deen.widget.prayer.DailyPrayerStripReceiver
import com.sakinah.deen.widget.prayer.DailyPrayerStripWidget
import com.sakinah.deen.widget.prayer.PrayerPulseReceiver
import com.sakinah.deen.widget.prayer.PrayerPulseWidget
import com.sakinah.deen.widget.qibla.QiblaCardReceiver
import com.sakinah.deen.widget.qibla.QiblaCardWidget
import com.sakinah.deen.widget.verse.VerseCardReceiver
import com.sakinah.deen.widget.verse.VerseCardWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Central refresh routing: a trigger may only repaint the widgets it owns.
 *
 * We deliberately target the exact AppWidgetIds of each receiver instead of relying on
 * `GlanceAppWidget.updateAll`. Glance derives that class-to-receiver mapping from an internal
 * DataStore which can be stale after an upgrade; in that state `updateAll` can resolve IDs for
 * the wrong widget and overwrite one widget with another widget's content.
 */
internal object WidgetRefresh {

    private const val TAG = "WidgetRefresh"

    suspend fun verse(context: Context) = withContext(Dispatchers.IO) {
        repaint(context, VerseCardWidget(), VerseCardReceiver::class.java)
    }

    suspend fun timeSensitive(context: Context) = withContext(Dispatchers.IO) {
        repaint(context, PrayerPulseWidget(), PrayerPulseReceiver::class.java)
        repaint(context, HijriCardWidget(), HijriCardReceiver::class.java)
        repaint(context, DailyPrayerStripWidget(), DailyPrayerStripReceiver::class.java)
    }

    /** Repaints all widgets in one IO context (no nested context switches). */
    suspend fun all(context: Context) = withContext(Dispatchers.IO) {
        repaint(context, VerseCardWidget(), VerseCardReceiver::class.java)
        repaint(context, PrayerPulseWidget(), PrayerPulseReceiver::class.java)
        repaint(context, HijriCardWidget(), HijriCardReceiver::class.java)
        repaint(context, DailyPrayerStripWidget(), DailyPrayerStripReceiver::class.java)
        repaint(context, QiblaCardWidget(), QiblaCardReceiver::class.java)
    }

    /**
     * Fire-and-forget entry point for preference observers and UI actions that are not
     * already inside a coroutine. Always uses the application context.
     */
    private val requestScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun requestVerse(context: Context) {
        val app = context.applicationContext
        requestScope.launch {
            runCatching { verse(app) }
                .onFailure { Log.w(TAG, "Could not request verse widget refresh", it) }
        }
    }

    fun requestAll(context: Context) {
        val app = context.applicationContext
        requestScope.launch {
            runCatching { all(app) }
                .onFailure { Log.w(TAG, "Could not request widget refresh", it) }
        }
    }

    /** Repaint only the instances that actually belong to [receiver]. */
    private suspend fun repaint(
        context: Context,
        widget: GlanceAppWidget,
        receiver: Class<*>
    ) {
        val app = context.applicationContext
        val ids = runCatching {
            AppWidgetManager.getInstance(app)
                .getAppWidgetIds(ComponentName(app, receiver))
        }.getOrElse {
            Log.w(TAG, "Could not list widget instances for ${receiver.simpleName}", it)
            return
        }

        if (ids.isEmpty()) {
            Log.d(TAG, "No ${receiver.simpleName} instances to refresh")
            return
        }

        ids.forEach { id ->
            runCatching { widget.update(app, AppWidgetId(id)) }
                .onFailure { Log.w(TAG, "Refresh ${receiver.simpleName} #$id failed", it) }
        }
    }
}
