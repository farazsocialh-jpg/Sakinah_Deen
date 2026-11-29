package com.sakinah.deen.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxWidth
import java.time.LocalDate
import java.time.LocalTime

class HijriCardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val times = loadWidgetTimes(context)
        val today = LocalDate.now(times.zone)
        val now = LocalTime.now(times.zone)
        val appearance = widgetAppearanceFor(context, appWidgetId, currentPrayerWindow(times.times, now))
        val palette = appearance.palette
        val hijri = hijriFor(today)
        val event = nextIslamicEvent(today)
        provideContent {
            val shape = shapeOf(LocalSize.current)
            val open = openAppAction(LocalContext.current, "salah")
            WidgetShell(palette, open) {
                when (shape) {
                    WidgetShape.COMPACT -> {
                        WidgetCaption("HIJRI", palette, fontSize = appearance.font(11))
                        WidgetTitle(hijri.compactLabel, palette, fontSize = appearance.font(16))
                        WidgetCaption(weekdayDate(today), palette, fontSize = appearance.font(12))
                    }
                    WidgetShape.WIDE -> {
                        WidgetRow {
                            Column {
                                WidgetCaption("HIJRI CARD", palette, fontSize = appearance.font(11))
                                WidgetTitle(hijri.label, palette, fontSize = appearance.font(16))
                                WidgetCaption(weekdayDate(today), palette, fontSize = appearance.font(12))
                            }
                            WidgetSpacer()
                            WidgetPill("${event.name} ${relativeDays(event.daysAway)}", palette, solid = event.daysAway == 0, fontSize = appearance.font(11))
                        }
                    }
                    WidgetShape.SQUARE, WidgetShape.EXPANDED -> {
                        Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            WidgetCaption("HIJRI CARD", palette, fontSize = appearance.font(11))
                            WidgetAccentValue(hijri.day.toString(), palette, fontSize = appearance.font(38))
                            WidgetTitle(hijri.monthYearLabel, palette, fontSize = appearance.font(15))
                            WidgetCaption("${hijri.year} AH · ${weekdayDate(today)}", palette, fontSize = appearance.font(12))
                            WidgetVerticalSpacer()
                            WidgetPill("${event.name} ${relativeDays(event.daysAway)}", palette, solid = event.daysAway == 0, fontSize = appearance.font(11))
                        }
                    }
                }
            }
        }
    }
}
class HijriCardWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = HijriCardWidget() }
