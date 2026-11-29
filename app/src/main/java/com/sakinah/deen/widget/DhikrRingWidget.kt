package com.sakinah.deen.widget

import android.content.Context
import androidx.compose.runtime.Composable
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
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxWidth
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.compose.ui.unit.sp

class DhikrRingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val count = WidgetPrefsStore.tasbihCount(context)
        val appearance = widgetAppearanceFor(context, appWidgetId, PrayerWindow.ISHA)
        val palette = appearance.palette
        val target = WidgetPrefsStore.TASBIH_MAX
        provideContent {
            val shape = shapeOf(LocalSize.current)
            val open = openAppAction(LocalContext.current, "guide")
            WidgetShell(palette, open) {
                when (shape) {
                    WidgetShape.COMPACT -> {
                        WidgetRow {
                            Column {
                                WidgetCaption("DHIKR", palette, fontSize = appearance.font(11))
                                WidgetTitle("$count / $target", palette, fontSize = appearance.font(18))
                            }
                            WidgetSpacer()
                            WidgetPill("+1", palette, solid = true, modifier = GlanceModifier.clickable(actionRunCallback<DhikrRingIncrementAction>()))
                        }
                    }
                    WidgetShape.WIDE -> {
                        WidgetRow {
                            Column {
                                WidgetCaption("DHIKR RING", palette, fontSize = appearance.font(11))
                                WidgetTitle("SubhanAllah · $count/$target", palette, fontSize = appearance.font(16))
                            }
                            WidgetSpacer()
                            WidgetPill("↺", palette, modifier = GlanceModifier.clickable(actionRunCallback<DhikrRingResetAction>()))
                            WidgetInlineGap(6)
                            WidgetPill("+1", palette, solid = true, modifier = GlanceModifier.clickable(actionRunCallback<DhikrRingIncrementAction>()))
                        }
                        WidgetGap(8)
                        WidgetProgress(count.toFloat() / target, palette)
                    }
                    WidgetShape.SQUARE, WidgetShape.EXPANDED -> {
                        Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            WidgetCaption("DHIKR RING", palette, fontSize = appearance.font(11))
                            WidgetTitle("SubhanAllah", palette, fontSize = appearance.font(14))
                            WidgetVerticalSpacer()
                            Text("$count", style = TextStyle(color = palette.accent, fontSize = appearance.font((if (shape == WidgetShape.EXPANDED) 40 else 34)).sp, fontWeight = FontWeight.Bold))
                            WidgetCaption("of $target", palette, fontSize = appearance.font(12))
                            WidgetGap(8)
                            WidgetProgress(count.toFloat() / target, palette)
                            WidgetVerticalSpacer()
                            WidgetRow {
                                WidgetPill("Reset", palette, modifier = GlanceModifier.clickable(actionRunCallback<DhikrRingResetAction>()))
                                WidgetSpacer()
                                WidgetPill("+1 Count", palette, solid = true, modifier = GlanceModifier.clickable(actionRunCallback<DhikrRingIncrementAction>()))
                            }
                        }
                    }
                }
            }
        }
    }
}

class DhikrRingIncrementAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching { WidgetPrefsStore.incrementTasbih(context); DhikrRingWidget().update(context, glanceId) }
    }
}
class DhikrRingResetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching { WidgetPrefsStore.resetTasbih(context); DhikrRingWidget().update(context, glanceId) }
    }
}
class DhikrRingWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = DhikrRingWidget() }
