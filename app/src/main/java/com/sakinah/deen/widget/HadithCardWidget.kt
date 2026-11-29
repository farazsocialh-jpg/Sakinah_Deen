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

/** The Hadith counterpart of Verse Card: Arabic matn, selected-language text, deep link. */
class HadithCardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(WidgetSizes.ALL)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val times = loadWidgetTimes(context)
        val window = currentPrayerWindow(times.times, LocalTime.now(times.zone))
        val appearance = widgetAppearanceFor(context, appWidgetId, window)
        val hadith = loadDailyHadith(context, WidgetPrefsStore.hadithIndex(context), appearance.hadithLanguageCode)
        val openHadith = hadith?.let {
            openHadithAction(context, it.bookKey, it.hadithNumber)
        } ?: openAppAction(context, "hadith")

        provideContent {
            val shape = shapeOf(LocalSize.current)
            WidgetShell(appearance.palette, openAppAction(LocalContext.current, "hadith")) {
                WidgetRow {
                    WidgetCaption("HADITH CARD", appearance.palette, fontSize = appearance.font(11))
                    WidgetSpacer()
                    if (hadith != null) {
                        WidgetPill(hadith.reference, appearance.palette, solid = true, fontSize = appearance.font(11))
                    }
                }
                WidgetGap(5)
                if (hadith == null) {
                    WidgetCaption(
                        "Open Hadith to download a collection.",
                        appearance.palette,
                        maxLines = 2,
                        fontSize = appearance.font(12)
                    )
                } else {
                    Column(modifier = GlanceModifier.clickable(openHadith)) {
                        if (hadith.arabicText.isNotBlank()) {
                            Text(
                                text = hadith.arabicText,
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
                        val budget = when (shape) {
                            WidgetShape.COMPACT -> 62
                            WidgetShape.WIDE -> 90
                            WidgetShape.SQUARE -> 170
                            WidgetShape.EXPANDED -> 240
                        }
                        val overflows = hadith.text.length > budget
                        Text(
                            text = if (overflows) ellipsize(hadith.text, budget) else hadith.text,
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
                                text = "Read full hadith in app",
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
                        WidgetCaption(hadith.sourceLabel, appearance.palette, maxLines = 1, fontSize = appearance.font(11))
                        WidgetSpacer()
                        WidgetPill(
                            "Next",
                            appearance.palette,
                            fontSize = appearance.font(11),
                            modifier = GlanceModifier.clickable(actionRunCallback<HadithCardNextAction>())
                        )
                    }
                }
            }
        }
    }
}

class HadithCardNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        runCatching {
            WidgetPrefsStore.advanceHadithIndex(context)
            HadithCardWidget().update(context, glanceId)
            HadithCardWidget().updateAll(context)
        }
    }
}

class HadithCardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HadithCardWidget()
}
