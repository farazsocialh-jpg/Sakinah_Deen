package com.sakinah.deen.widget.core

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.sakinah.deen.widget.hijri.HijriCardWidget
import com.sakinah.deen.widget.prayer.PrayerPulseWidget
import com.sakinah.deen.widget.verse.VerseCardWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Central refresh routing: a trigger may only repaint the widgets it owns. */
internal object WidgetRefresh {

    private const val TAG = "WidgetRefresh"

    suspend fun verse(context: Context) = withContext(Dispatchers.IO) {
        runCatching { VerseCardWidget().updateAll(context.applicationContext) }
            .onFailure { Log.w(TAG, "Verse Card refresh failed", it) }
    }

    suspend fun timeSensitive(context: Context) = withContext(Dispatchers.IO) {
        runCatching { PrayerPulseWidget().updateAll(context.applicationContext) }
            .onFailure { Log.w(TAG, "Prayer Pulse refresh failed", it) }
        runCatching { HijriCardWidget().updateAll(context.applicationContext) }
            .onFailure { Log.w(TAG, "Hijri Card refresh failed", it) }
    }
}
