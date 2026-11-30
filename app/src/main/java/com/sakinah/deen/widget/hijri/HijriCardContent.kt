package com.sakinah.deen.widget.hijri

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoField
import java.util.Locale

internal data class HijriWidgetContent(
    val hijriLine: String,
    val gregorianLine: String
) {
    companion object {
        fun current(): HijriWidgetContent {
            val today = LocalDate.now()
            val hijri = HijrahDate.from(today)
            val day = hijri.get(ChronoField.DAY_OF_MONTH)
            val month = hijri.get(ChronoField.MONTH_OF_YEAR)
            val year = hijri.get(ChronoField.YEAR)
            return HijriWidgetContent(
                hijriLine = "$day ${hijriMonthName(month)} $year AH",
                gregorianLine = today.format(GREGORIAN_FORMATTER)
            )
        }
    }
}

private val GREGORIAN_FORMATTER =
    DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)

private val HIJRI_MONTHS = listOf(
    "Muharram",
    "Safar",
    "Rabi al-Awwal",
    "Rabi al-Thani",
    "Jumada al-Awwal",
    "Jumada al-Thani",
    "Rajab",
    "Sha'ban",
    "Ramadan",
    "Shawwal",
    "Dhu al-Qi'dah",
    "Dhu al-Hijjah"
)

internal fun hijriMonthName(month: Int): String =
    HIJRI_MONTHS.getOrNull(month - 1) ?: "Muharram"
