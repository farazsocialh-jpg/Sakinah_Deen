package com.sakinah.deen.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxWidth
import java.time.LocalTime

class VerseCardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val times = loadWidgetTimes(context)
        val window = currentPrayerWindow(times.times, LocalTime.now(times.zone))
        val palette = widgetPaletteFor(context, appWidgetId, window)
        val ayah = loadDailyAyah(context, WidgetPrefsStore.ayahIndex(context))
        provideContent {
            val shape = shapeOf(LocalSize.current)
            val openQuran = openAppAction(LocalContext.current, "quran")
            WidgetShell(palette, openQuran) {
                WidgetRow {
                    WidgetCaption("VERSE CARD", palette, fontSize = 11)
                    WidgetSpacer()
                    WidgetPill(ayah.reference, palette, solid = true, fontSize = 11)
                }
                WidgetGap(6)
                val maxLines = when (shape) { WidgetShape.COMPACT -> 2; WidgetShape.WIDE -> 2; WidgetShape.SQUARE -> 5; WidgetShape.EXPANDED -> 5 }
                WidgetBody(ayah.translation, palette, fontSize = if (shape == WidgetShape.EXPANDED) 15 else 14, maxLines = maxLines, modifier = GlanceModifier.defaultWeight())
                WidgetGap(6)
                WidgetRow {
                    WidgetCaption(ayah.surahName, palette, fontSize = 12)
                    WidgetSpacer()
                    WidgetPill("Next", palette, modifier = GlanceModifier.clickable(actionRunCallback<VerseCardNextAction>()), fontSize = 11)
                }
            }
        }
    }
}

class VerseCardNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching { WidgetPrefsStore.advanceAyahIndex(context); VerseCardWidget().updateAll(context) }
    }
}
class VerseCardWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = VerseCardWidget() }
