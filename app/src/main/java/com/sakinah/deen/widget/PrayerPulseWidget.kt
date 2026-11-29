package com.sakinah.deen.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sakinah.deen.data.model.PrayerType
import java.time.DayOfWeek
import java.time.LocalTime

private val TRANSPARENT = ColorProvider(Color(0x00000000))

class PrayerPulseWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val times = loadWidgetTimes(context)
        val now = LocalTime.now(times.zone)
        val epochDay = times.date.toEpochDay()
        val completed = loadCompletedPrayers(context, epochDay)
        val next = times.nextToday(now) ?: PrayerType.FAJR
        val active = currentPrayer(times, now) ?: next
        val window = currentPrayerWindow(times.times, now)
        val appearance = widgetAppearanceFor(context, appWidgetId, window)
        val progress = prayerProgress(times.times, now)

        provideContent {
            val shape = shapeOf(LocalSize.current)
            // Tapping the card opens Salah; the dedicated mark-prayed chips below use their
            // own ActionCallback, so the two gestures never compete.
            WidgetShell(appearance.palette, openAppAction(LocalContext.current, "salah")) {
                when (shape) {
                    WidgetShape.COMPACT -> CompactPrayer(appearance, times, next, active, completed, progress)
                    WidgetShape.WIDE -> WidePrayer(appearance, times, now, next, active, completed, progress)
                    WidgetShape.SQUARE, WidgetShape.EXPANDED ->
                        FullPrayer(appearance, times, now, next, active, completed, progress, shape == WidgetShape.EXPANDED)
                }
            }
        }
    }
}

@Composable
private fun CompactPrayer(
    appearance: WidgetAppearance,
    times: WidgetTimes,
    next: PrayerType,
    active: PrayerType,
    completed: Set<String>,
    progress: Float
) {
    val palette = appearance.palette
    WidgetCaption("NEXT PRAYER", palette, fontSize = appearance.font(11))
    WidgetGap(2)
    WidgetRow {
        Column {
            WidgetTitle(displayPrayerName(times, next), palette, fontSize = appearance.font(18))
            WidgetAccentValue(times.label(next), palette, fontSize = appearance.font(14))
        }
        WidgetSpacer()
        MarkPrayedChip(appearance, active, completed.contains(active.name), compact = true)
    }
    WidgetGap(6)
    WidgetProgress(progress, palette)
}

@Composable
private fun WidePrayer(
    appearance: WidgetAppearance,
    times: WidgetTimes,
    now: LocalTime,
    next: PrayerType,
    active: PrayerType,
    completed: Set<String>,
    progress: Float
) {
    val palette = appearance.palette
    WidgetRow {
        Column {
            WidgetCaption("PRAYER PULSE", palette, fontSize = appearance.font(11))
            WidgetTitle("${displayPrayerName(times, next)} · ${times.label(next)}", palette, fontSize = appearance.font(16))
            WidgetCaption(countdownText(times, now, next), palette, maxLines = 1, fontSize = appearance.font(12))
        }
        WidgetSpacer()
        MarkPrayedChip(appearance, active, completed.contains(active.name))
        WidgetInlineGap(4)
        WidgetPill("${completed.size}/5", palette, solid = completed.size == 5, fontSize = appearance.font(11))
    }
    WidgetGap(8)
    WidgetProgress(progress, palette)
}

@Composable
private fun FullPrayer(
    appearance: WidgetAppearance,
    times: WidgetTimes,
    now: LocalTime,
    next: PrayerType,
    active: PrayerType,
    completed: Set<String>,
    progress: Float,
    expanded: Boolean
) {
    val palette = appearance.palette
    WidgetRow {
        Column {
            WidgetCaption("PRAYER PULSE", palette, fontSize = appearance.font(11))
            WidgetTitle(displayPrayerName(times, active), palette, fontSize = appearance.font(20))
            WidgetCaption(countdownText(times, now, next), palette, maxLines = 1, fontSize = appearance.font(12))
        }
        WidgetSpacer()
        MarkPrayedChip(appearance, active, completed.contains(active.name))
    }
    WidgetGap(8)
    WidgetProgress(progress, palette)
    WidgetGap(8)
    val items = if (expanded) OBLIGATORY_PRAYERS else OBLIGATORY_PRAYERS.take(4)
    items.forEach { (type, label) ->
        val done = completed.contains(type.name)
        val isNext = type == next
        val name = if (times.date.dayOfWeek == DayOfWeek.FRIDAY && type == PrayerType.DHUHR) "Jumuah" else label
        Row(
            modifier = GlanceModifier.fillMaxWidth()
                .background(if (done || isNext) palette.pillBackground else TRANSPARENT)
                .cornerRadius(12.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (done) "✓" else "○",
                style = TextStyle(
                    color = if (done || isNext) palette.accent else palette.secondaryText,
                    fontSize = appearance.font(12).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            WidgetInlineGap(6)
            Text(
                name,
                style = TextStyle(
                    color = palette.primaryText,
                    fontSize = appearance.font(13).sp,
                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium
                )
            )
            WidgetSpacer()
            Text(
                times.label(type),
                style = TextStyle(color = if (isNext) palette.accent else palette.secondaryText, fontSize = appearance.font(12).sp)
            )
            WidgetInlineGap(6)
            MarkPrayedChip(appearance, type, done, compact = true)
        }
        WidgetGap(4)
    }
    if (!expanded && OBLIGATORY_PRAYERS.size > 4) {
        WidgetCaption("+1 more in expanded view", palette, fontSize = appearance.font(11))
    }
}

/** A dedicated chip whose tap toggles completion, independent of the card's Salah tap. */
@Composable
private fun MarkPrayedChip(
    appearance: WidgetAppearance,
    type: PrayerType,
    done: Boolean,
    compact: Boolean = false
) {
    WidgetPill(
        text = if (done) "✓ Prayed" else "Mark prayed",
        palette = appearance.palette,
        solid = done,
        fontSize = appearance.font(if (compact) 10 else 11),
        modifier = GlanceModifier.clickable(
            actionRunCallback<TogglePrayerPulseAction>(
                actionParametersOf(PrayerPulseKey.TYPE to type.name)
            )
        )
    )
}

internal fun displayPrayerName(times: WidgetTimes, type: PrayerType): String {
    if (times.date.dayOfWeek == DayOfWeek.FRIDAY && type == PrayerType.DHUHR) return "Jumu'ah"
    return prayerLabel(type)
}

private fun countdownText(times: WidgetTimes, now: LocalTime, next: PrayerType): String {
    val target = times.times[next] ?: return "No timetable"
    val mins = minutesUntil(now, target)
    return "${prayerLabel(next)} in ${durationLabel(mins)}"
}

object PrayerPulseKey { val TYPE = ActionParameters.Key<String>("prayer_type") }

class TogglePrayerPulseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            val type = parameters[PrayerPulseKey.TYPE] ?: return
            togglePrayerForWidget(context, type)
            // Repaint this instance first, then all others.
            PrayerPulseWidget().update(context, glanceId)
            PrayerPulseWidget().updateAll(context)
        }
    }
}

class PrayerPulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrayerPulseWidget()
}
