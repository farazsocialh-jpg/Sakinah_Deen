package com.sakinah.deen.widget

import android.content.Context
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
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Column
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import java.time.LocalTime

class VerseCardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val times = loadWidgetTimes(context)
        val window = currentPrayerWindow(times.times, LocalTime.now(times.zone))
        val appearance = widgetAppearanceFor(context, appWidgetId, window)
        val ayah = loadDailyAyah(
            context,
            WidgetPrefsStore.ayahIndex(context),
            appearance.quranTranslationId,
            appearance.quranTranslationLanguage
        )
        val openAyah = openQuranAyahAction(context, ayah.surahNumber, ayah.ayahNumber)

        provideContent {
            val shape = shapeOf(LocalSize.current)
            WidgetShell(appearance.palette, openAppAction(LocalContext.current, "quran")) {
                WidgetRow {
                    WidgetCaption("VERSE CARD", appearance.palette, fontSize = appearance.font(11))
                    WidgetSpacer()
                    if (!appearance.quranTranslationLanguage.equals("English", ignoreCase = true)) {
                        WidgetPill(
                            appearance.quranTranslationLanguage,
                            appearance.palette,
                            fontSize = appearance.font(10)
                        )
                        WidgetInlineGap(4)
                    }
                    WidgetPill(ayah.reference, appearance.palette, solid = true, fontSize = appearance.font(11))
                }
                WidgetGap(5)

                // Body taps open the exact ayah. The Next pill below uses its own action, so
                // it is never swallowed by this clickable area.
                Column(modifier = GlanceModifier.clickable(openAyah)) {
                    if (ayah.arabic.isNotBlank()) {
                        Text(
                            text = ayah.arabic,
                            maxLines = when (shape) {
                                WidgetShape.COMPACT -> 1
                                WidgetShape.WIDE -> 2
                                else -> 3
                            },
                            style = TextStyle(
                                color = appearance.palette.primaryText,
                                fontSize = appearance.arabicFont(when (shape) {
                                    WidgetShape.COMPACT -> 14
                                    WidgetShape.WIDE -> 16
                                    else -> 18
                                }).sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Right
                            )
                        )
                        WidgetGap(4)
                    }
                    val translation = ayah.translation
                    val budget = when (shape) {
                        WidgetShape.COMPACT -> 62
                        WidgetShape.WIDE -> 90
                        WidgetShape.SQUARE -> 170
                        WidgetShape.EXPANDED -> 240
                    }
                    val overflows = translation.length > budget
                    val shown = if (overflows) ellipsize(translation, budget) else translation
                    Text(
                        text = shown,
                        maxLines = when (shape) {
                            WidgetShape.COMPACT -> 2
                            WidgetShape.WIDE -> 2
                            else -> 6
                        },
                        style = TextStyle(
                            color = appearance.palette.secondaryText,
                            fontSize = appearance.font(if (shape == WidgetShape.EXPANDED) 14 else 13).sp
                        )
                    )
                    if (overflows) {
                        WidgetGap(3)
                        Text(
                            text = "Read full ayah in app",
                            style = TextStyle(
                                color = appearance.palette.accent,
                                fontSize = appearance.font(11).sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                WidgetGap(6)
                WidgetRow {
                    WidgetCaption(ayah.surahName, appearance.palette, fontSize = appearance.font(11))
                    WidgetSpacer()
                    WidgetPill(
                        "Next",
                        appearance.palette,
                        fontSize = appearance.font(11),
                        modifier = GlanceModifier.clickable(actionRunCallback<VerseCardNextAction>())
                    )
                }
            }
        }
    }
}

/** Cuts on a word boundary so a truncated ayah never ends mid-word. */
internal fun ellipsize(text: String, maxChars: Int): String {
    if (text.length <= maxChars) return text
    val cut = text.take(maxChars).substringBeforeLast(' ')
    return (if (cut.isBlank()) text.take(maxChars) else cut).trimEnd() + "…"
}

class VerseCardNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            WidgetPrefsStore.advanceAyahIndex(context)
            VerseCardWidget().update(context, glanceId)
            VerseCardWidget().updateAll(context)
        }
    }
}

class VerseCardWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = VerseCardWidget() }
