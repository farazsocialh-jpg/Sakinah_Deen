package com.sakinah.deen.widget.prayer

import android.content.Context
import com.sakinah.deen.data.model.PrayerType
import com.sakinah.deen.data.prayer.englishName
import com.sakinah.deen.service.AzaanScheduling
import com.sakinah.deen.widget.core.WidgetDependencies
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.withTimeoutOrNull

internal data class PrayerWidgetContent(
    val headline: String,
    val detail: String,
    val countdown: String,
    val location: String,
    val hasTimes: Boolean
) {
    companion object {
        fun needsSetup() = PrayerWidgetContent(
            headline = "Prayer times",
            detail = "Save a location to see today's timetable.",
            countdown = "",
            location = "Open Salah",
            hasTimes = false
        )

        fun unavailable() = PrayerWidgetContent(
            headline = "Prayer times",
            detail = "Timetable unavailable right now.",
            countdown = "",
            location = "Open Salah",
            hasTimes = false
        )
    }
}

internal fun formatCountdown(duration: Duration): String {
    val minutes = duration.toMinutes().coerceAtLeast(0)
    val hours = minutes / 60
    val mins = minutes % 60
    return if (hours > 0) "in ${hours}h ${mins}m" else "in ${mins}m"
}

private val prayerOrder = listOf(
    PrayerType.FAJR,
    PrayerType.DHUHR,
    PrayerType.ASR,
    PrayerType.MAGHRIB,
    PrayerType.ISHA
)

private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/** Time-only read: no widget state is written here. */
internal suspend fun loadPrayerContent(context: Context): PrayerWidgetContent {
    val prefs = WidgetDependencies.preferences(context) ?: return PrayerWidgetContent.needsSetup()
    val coordinates = prefs.locationCoordinates ?: return PrayerWidgetContent.needsSetup()
    val zone: ZoneId = AzaanScheduling.activeZoneId(prefs)
    val today = LocalDate.now(zone)

    val repository = WidgetDependencies.prayerTimes(context)
    val resolved = if (repository == null) {
        null
    } else {
        withTimeoutOrNull(4_000) {
            repository.resolveDay(
                date = today,
                coordinates = coordinates,
                madhhab = prefs.madhhab,
                zoneId = zone,
                adjustments = prefs.prayerAdjustments,
                countryCode = prefs.locationCountryCode,
                highLatitudeRule = prefs.highLatitudeRule
            )
        }
    }
    val times = resolved?.times
    if (times.isNullOrEmpty()) return PrayerWidgetContent.unavailable()

    val nowTime = LocalTime.now(zone)
    val next = prayerOrder.firstOrNull { times[it]?.isAfter(nowTime) == true }
    val target = if (next != null) {
        today.atTime(times.getValue(next))
    } else {
        val fajr = times[PrayerType.FAJR] ?: LocalTime.MIDNIGHT
        today.plusDays(1).atTime(fajr)
    }
    val duration = Duration.between(LocalDateTime.now(zone), target)
    val safeDuration = if (duration.isNegative) Duration.ZERO else duration

    val name = next?.englishName ?: PrayerType.FAJR.englishName
    val time = (next?.let { times[it] } ?: times[PrayerType.FAJR])?.format(timeFormatter) ?: ""
    return PrayerWidgetContent(
        headline = if (next == null) "Fajr tomorrow" else "Next: $name",
        detail = time,
        countdown = formatCountdown(safeDuration),
        location = prefs.locationLabel.takeIf { it.isNotBlank() } ?: "Your location",
        hasTimes = true
    )
}
