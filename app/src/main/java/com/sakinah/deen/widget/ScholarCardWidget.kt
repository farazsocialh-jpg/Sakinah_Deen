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
import java.time.LocalTime

class ScholarCardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val times = loadWidgetTimes(context)
        val appearance = widgetAppearanceFor(context, appWidgetId, currentPrayerWindow(times.times, LocalTime.now(times.zone)))
        val palette = appearance.palette
        provideContent {
            val shape = shapeOf(LocalSize.current)
            val open = openAppAction(LocalContext.current, "ai_scholar")
            WidgetShell(palette, open) {
                when (shape) {
                    WidgetShape.COMPACT -> {
                        WidgetRow {
                            WidgetAccentValue("✦", palette, fontSize = appearance.font(18))
                            WidgetInlineGap(8)
                            WidgetTitle("Ask Scholar", palette, fontSize = appearance.font(16))
                        }
                    }
                    WidgetShape.WIDE -> {
                        WidgetCaption("SCHOLAR CARD", palette, fontSize = appearance.font(11))
                        WidgetGap(4)
                        WidgetOutlinedPill("✦  Ask ImanCore Scholar...", palette, modifier = GlanceModifier.fillMaxWidth())
                    }
                    WidgetShape.SQUARE, WidgetShape.EXPANDED -> {
                        Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            WidgetCaption("SCHOLAR CARD", palette, fontSize = appearance.font(11))
                            WidgetVerticalSpacer()
                            WidgetAccentValue("✦", palette, fontSize = appearance.font(30))
                            WidgetGap(6)
                            WidgetTitle("Ask ImanCore Scholar", palette, fontSize = appearance.font(16))
                            WidgetGap(4)
                            WidgetCaption("Qur'an, Hadith & fiqh grounded answers", palette, fontSize = appearance.font(12))
                            WidgetVerticalSpacer()
                            WidgetOutlinedPill("Ask a question...", palette, modifier = GlanceModifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}
class ScholarCardWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ScholarCardWidget() }
