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

class QiblaCardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val times = loadWidgetTimes(context)
        val appearance = widgetAppearanceFor(context, appWidgetId, currentPrayerWindow(times.times, LocalTime.now(times.zone)))
        val palette = appearance.palette
        val prefs = appPreferences(context)
        val coords = prefs?.locationCoordinates
        val summary = coords?.let { qiblaSummary(it.first, it.second, prefs.locationLabel.ifBlank { "Saved location" }) }
        provideContent {
            val shape = shapeOf(LocalSize.current)
            val open = openAppAction(LocalContext.current, "travel")
            WidgetShell(palette, open) {
                when (shape) {
                    WidgetShape.COMPACT -> {
                        WidgetCaption("QIBLA", palette, fontSize = appearance.font(11))
                        WidgetTitle(summary?.let { "${it.bearing}° ${it.cardinal}" } ?: "Set location", palette, fontSize = appearance.font(18))
                    }
                    WidgetShape.WIDE -> {
                        WidgetRow {
                            Column {
                                WidgetCaption("QIBLA CARD", palette, fontSize = appearance.font(11))
                                WidgetTitle(summary?.let { "${it.bearing}° ${it.cardinal}" } ?: "Set location", palette, fontSize = appearance.font(20))
                                WidgetCaption(summary?.city ?: "Tap to open compass", palette, fontSize = appearance.font(12))
                            }
                            WidgetSpacer()
                            WidgetPill("Open", palette, solid = true)
                        }
                    }
                    WidgetShape.SQUARE, WidgetShape.EXPANDED -> {
                        Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            WidgetCaption("QIBLA CARD", palette, fontSize = appearance.font(11))
                            WidgetVerticalSpacer()
                            WidgetAccentValue(summary?.let { "${it.bearing}°" } ?: "--", palette, fontSize = appearance.font(36))
                            WidgetTitle(summary?.cardinal ?: "Direction", palette, fontSize = appearance.font(16))
                            WidgetCaption(summary?.city ?: "Set your location", palette, fontSize = appearance.font(12))
                            WidgetVerticalSpacer()
                            WidgetPill("Open Compass", palette, solid = true)
                        }
                    }
                }
            }
        }
    }
}
class QiblaCardWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = QiblaCardWidget() }
