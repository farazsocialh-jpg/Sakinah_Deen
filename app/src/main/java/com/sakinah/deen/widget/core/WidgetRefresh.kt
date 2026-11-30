package com.sakinah.deen.widget.core

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.sakinah.deen.widget.hijri.HijriCardWidget
import com.sakinah.deen.widget.prayer.PrayerPulseWidget
import com.sakinah.deen.widget.verse.VerseCardWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Central refresh routing: a trigger may only repaint the widgets it owns. */
internal object WidgetRefresh {
    suspend fun verse(context: Context) = withContext(Dispatchers.IO) {
        runCatching { VerseCardWidget().updateAll(context.applicationContext) }
    }

    suspend fun timeSensitive(context: Context) = withContext(Dispatchers.IO) {
        runCatching { PrayerPulseWidget().updateAll(context.applicationContext) }
        runCatching { HijriCardWidget().updateAll(context.applicationContext) }
    }
}
