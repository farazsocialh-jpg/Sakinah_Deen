package com.sakinah.deen.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.sakinah.deen.data.model.PrayerType
import java.time.LocalTime

class PrayerPulseWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val state = loadSalahBoard(context)
        val window = currentPrayerWindow(state.times.times, state.now)
        val palette = widgetPaletteFor(context, appWidgetId, window)
        provideContent {
            val shape = shapeOf(LocalSize.current)
            val openSalah = openAppAction(LocalContext.current, "salah")
            WidgetShell(palette, openSalah) {
                when (shape) {
                    WidgetShape.COMPACT -> {
                        WidgetCaption("NEXT PRAYER", palette, fontSize = 11)
                        WidgetGap(2)
                        WidgetRow {
                            WidgetTitle(nextPrayerName(state), palette, fontSize = 18)
                            WidgetSpacer()
                            WidgetAccentValue(nextPrayerTime(state), palette, fontSize = 16)
                        }
                        WidgetGap(6)
                        WidgetProgress(state.windowProgress, palette)
                    }
                    WidgetShape.WIDE -> {
                        WidgetRow {
                            Column {
                                WidgetCaption("PRAYER PULSE", palette, fontSize = 11)
                                WidgetTitle("${nextPrayerName(state)} · ${nextPrayerTime(state)}", palette, fontSize = 16)
                                WidgetCaption(countdownFor(state), palette, maxLines = 1, fontSize = 12)
                            }
                            WidgetSpacer()
                            WidgetPill("${state.completedCount}/5", palette, solid = true)
                        }
                        WidgetGap(8)
                        WidgetProgress(state.windowProgress, palette)
                    }
                    WidgetShape.SQUARE, WidgetShape.EXPANDED -> {
                        WidgetRow {
                            Column {
                                WidgetCaption("PRAYER PULSE", palette, fontSize = 11)
                                WidgetTitle(nextPrayerName(state), palette, fontSize = 20)
                                WidgetCaption(countdownFor(state), palette, maxLines = 1, fontSize = 12)
                            }
                            WidgetSpacer()
                            WidgetPill("${state.completedCount}/5", palette, solid = state.completedCount == 5)
                        }
                        WidgetGap(8)
                        WidgetProgress(state.windowProgress, palette)
                        WidgetGap(8)
                        val show = if (shape == WidgetShape.EXPANDED) state.chips else state.chips.take(4)
                        show.forEach { chip ->
                            PrayerRow(chip, palette)
                            WidgetGap(4)
                        }
                        if (shape == WidgetShape.SQUARE && state.chips.size > 4) {
                            WidgetCaption("+ ${state.chips.size - 4} more in expanded view", palette, fontSize = 11)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayerRow(chip: PrayerChipUi, palette: WidgetPalette) {
    val bg = when {
        chip.isCompleted -> palette.pillBackground
        chip.isNext -> palette.pillBackground
        else -> TRANSPARENT_FILL
    }
    Row(
        modifier = GlanceModifier.fillMaxWidth().background(bg).cornerRadius(12.dp).padding(horizontal = 8.dp, vertical = 5.dp)
            .clickable(actionRunCallback<TogglePrayerPulseAction>(actionParametersOf(PrayerPulseActionKey.PRAYER to chip.key))),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (chip.isCompleted) "●" else "○",
            style = TextStyle(color = if (chip.isCompleted || chip.isNext) palette.accent else palette.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        )
        WidgetInlineGap(6)
        Text(chip.label, style = TextStyle(color = palette.primaryText, fontSize = 13.sp, fontWeight = if (chip.isNext) FontWeight.Bold else FontWeight.Medium))
        WidgetSpacer()
        Text(chip.time, style = TextStyle(color = if (chip.isNext) palette.accent else palette.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium))
    }
}

private fun nextPrayerName(state: SalahBoardState): String {
    val next = state.next ?: PrayerType.FAJR
    if (state.times.date.dayOfWeek == java.time.DayOfWeek.FRIDAY && next == PrayerType.DHUHR) return "Jumu'ah"
    return prayerLabel(next)
}
private fun nextPrayerTime(state: SalahBoardState): String = state.times.label(state.next ?: PrayerType.FAJR)
private fun countdownFor(state: SalahBoardState): String {
    val target = state.next ?: PrayerType.FAJR
    val time = state.times.times[target] ?: return "No timetable"
    val mins = minutesUntil(state.now, time)
    val name = if (state.isRamadan && target == PrayerType.MAGHRIB) "Iftar" else prayerLabel(target)
    return "$name in ${durationLabel(mins)}"
}
private val TRANSPARENT_FILL = androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color(0x00000000))

object PrayerPulseActionKey { val PRAYER = ActionParameters.Key<String>("prayer") }

class TogglePrayerPulseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            val type = parameters[PrayerPulseActionKey.PRAYER] ?: return
            val times = loadWidgetTimes(context)
            togglePrayerRecord(context, times.date.toEpochDay(), type)
            PrayerPulseWidget().updateAll(context)
        }
    }
}

class PrayerPulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrayerPulseWidget()
}
