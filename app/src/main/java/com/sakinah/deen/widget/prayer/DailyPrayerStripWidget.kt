package com.sakinah.deen.widget.prayer

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.sakinah.deen.MainActivity
import com.sakinah.deen.data.model.PrayerType
import com.sakinah.deen.data.prayer.englishName
import com.sakinah.deen.service.AzaanScheduling
import com.sakinah.deen.widget.core.WidgetDependencies
import com.sakinah.deen.widget.core.WidgetSurface
import com.sakinah.deen.widget.core.textStyle
import com.sakinah.deen.widget.core.widgetPalette
import com.sakinah.deen.widget.hijri.HijriWidgetContent
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.withTimeoutOrNull

class DailyPrayerStripReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyPrayerStripWidget()
}

class DailyPrayerStripWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(260.dp, 70.dp), DpSize(260.dp, 130.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadStripState(context)
        provideContent { DailyPrayerStripUi(state) }
    }
}

private data class StripPrayerItem(val name: String, val time: String, val isNext: Boolean)
private data class PrayerStripState(
    val location: String,
    val hijri: String,
    val nextHeadline: String,
    val countdown: String,
    val items: List<StripPrayerItem>
)

private val stripOrder = listOf(PrayerType.FAJR, PrayerType.DHUHR, PrayerType.ASR, PrayerType.MAGHRIB, PrayerType.ISHA)
private val stripTimeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

private suspend fun loadStripState(context: Context): PrayerStripState {
    val hijri = HijriWidgetContent.current().hijriLine
    val prefs = WidgetDependencies.preferences(context)
    val coords = prefs?.locationCoordinates
    val repo = WidgetDependencies.prayerTimes(context)
    if (prefs == null || coords == null || repo == null) {
        return PrayerStripState("Set location", hijri, "Open Salah", "", emptyList())
    }
    val zone = AzaanScheduling.activeZoneId(prefs)
    val today = LocalDate.now(zone)
    val times = withTimeoutOrNull(4_000) {
        repo.resolveDay(
            date = today,
            coordinates = coords,
            madhhab = prefs.madhhab,
            zoneId = zone,
            adjustments = prefs.prayerAdjustments,
            countryCode = prefs.locationCountryCode,
            highLatitudeRule = prefs.highLatitudeRule
        )
    }?.times.orEmpty()

    if (times.isEmpty()) {
        return PrayerStripState(prefs.locationLabel.ifBlank { "Location" }, hijri, "Unavailable", "", emptyList())
    }
    val now = LocalTime.now(zone)
    val next = stripOrder.firstOrNull { times[it]?.isAfter(now) == true } ?: PrayerType.FAJR
    val target = if (times[next]?.isAfter(now) == true) {
        today.atTime(times.getValue(next))
    } else {
        today.plusDays(1).atTime(times.getValue(PrayerType.FAJR))
    }
    val countdown = formatCountdown(Duration.between(LocalDateTime.now(zone), target))
    val items = stripOrder.map { type ->
        StripPrayerItem(
            name = type.englishName.take(4),
            time = times[type]?.format(stripTimeFmt) ?: "--:--",
            isNext = type == next
        )
    }
    return PrayerStripState(
        location = prefs.locationLabel.ifBlank { "Your location" },
        hijri = hijri,
        nextHeadline = "${next.englishName} ${times[next]?.format(stripTimeFmt).orEmpty()}",
        countdown = countdown,
        items = items
    )
}

@Composable
private fun DailyPrayerStripUi(state: PrayerStripState) {
    val context = LocalContext.current
    val palette = widgetPalette(context)
    val isPill = LocalSize.current.height < 105.dp

    WidgetSurface(palette) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity<MainActivity>(actionParametersOf(ActionParameters.Key<String>("route") to "salah")))
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (isPill) state.nextHeadline else state.hijri, style = palette.textStyle(12, weight = FontWeight.Bold))
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(if (isPill) state.countdown else state.location, style = palette.textStyle(11, color = palette.primary))
            }
            if (!isPill && state.items.isNotEmpty()) {
                Spacer(modifier = GlanceModifier.height(10.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    state.items.forEachIndexed { idx, item ->
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(if (item.isNext) palette.primary else palette.surface)
                                .cornerRadius(10.dp)
                                .padding(vertical = 6.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(item.name, style = palette.textStyle(10, color = if (item.isNext) palette.onPrimary else palette.muted))
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(item.time, style = palette.textStyle(12, color = if (item.isNext) palette.onPrimary else palette.onSurface, weight = FontWeight.Bold))
                        }
                        if (idx < state.items.lastIndex) Spacer(modifier = GlanceModifier.width(4.dp))
                    }
                }
            }
        }
    }
}