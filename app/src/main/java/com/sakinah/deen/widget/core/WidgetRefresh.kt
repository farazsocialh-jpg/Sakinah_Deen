package com.sakinah.deen.widget.core

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.glance.appwidget.AppWidgetId
import androidx.glance.appwidget.GlanceAppWidget
import com.sakinah.deen.widget.hijri.HijriCardReceiver
import com.sakinah.deen.widget.hijri.HijriCardWidget
import com.sakinah.deen.widget.prayer.PrayerPulseReceiver
import com.sakinah.deen.widget.prayer.PrayerPulseWidget
import com.sakinah.deen.widget.verse.VerseCardReceiver
import com.sakinah.deen.widget.verse.VerseCardWidget
import kotlinx.coroutines.Dispatchers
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
