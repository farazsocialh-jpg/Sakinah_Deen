package com.sakinah.deen.widget.verse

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
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sakinah.deen.MainActivity
import com.sakinah.deen.widget.core.WidgetStateRepository
import com.sakinah.deen.widget.core.WidgetSurface
import com.sakinah.deen.widget.core.scaledSp
import com.sakinah.deen.widget.core.widgetPalette

class VerseCardWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(160.dp, 120.dp), DpSize(260.dp, 180.dp), DpSize(380.dp, 240.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cursor = WidgetStateRepository(context).verseCursor()
        val verse = loadVerseContent(context, cursor)
        provideContent { VerseCardUi(verse) }
    }
}

@Composable
private fun VerseCardUi(verse: VerseWidgetContent) {
    val context = LocalContext.current
    val size = LocalSize.current
    val palette = widgetPalette(context)
    val compact = size.height < 170.dp || size.width < 230.dp

    WidgetSurface(palette) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = "VERSE",
                style = TextStyle(
                    fontSize = palette.scaledSp(10),
                    color = ColorProvider(palette.primary),
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (verse.isAvailable) {
                Text(
                    text = verse.reference,
                    style = TextStyle(
                        fontSize = palette.scaledSp(11),
                        color = ColorProvider(palette.muted)
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (!verse.isAvailable) {
            Text(
                text = "Open Quran to download ayahs, then return to your widget.",
                style = TextStyle(
                    fontSize = palette.scaledSp(13),
                    color = ColorProvider(palette.onSurface)
                ),
                maxLines = 3
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = "OPEN QURAN",
                modifier = GlanceModifier.clickable(openQuranAction()).padding(4.dp),
                style = TextStyle(
                    fontSize = palette.scaledSp(11),
                    color = ColorProvider(palette.primary)
                )
            )
            return@WidgetSurface
        }

        // Navigation stays above the ayah so it is never clipped on a 2x2 widget.
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = "◀ PREV",
                modifier = GlanceModifier.clickable(VersePrevAction.action()).padding(4.dp),
                style = TextStyle(
                    fontSize = palette.scaledSp(11),
                    color = ColorProvider(palette.primary),
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "NEXT ▶",
                modifier = GlanceModifier.clickable(VerseNextAction.action()).padding(4.dp),
                style = TextStyle(
                    fontSize = palette.scaledSp(11),
                    color = ColorProvider(palette.primary),
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = verse.arabic,
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(openAyahAction(verse.surahNumber, verse.ayahNumber)),
            style = TextStyle(
                fontSize = palette.scaledSp(if (compact) 17 else 20),
                color = ColorProvider(palette.onSurface),
                textAlign = TextAlign.Right,
                fontWeight = FontWeight.Medium
            ),
            maxLines = if (compact) 3 else 5
        )

        if (!compact && verse.translation.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = verse.translation,
                modifier = GlanceModifier.fillMaxWidth(),
                style = TextStyle(
                    fontSize = palette.scaledSp(12),
                    color = ColorProvider(palette.muted)
                ),
                maxLines = 2
            )
        }

        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = verse.surahName,
            style = TextStyle(
                fontSize = palette.scaledSp(10),
                color = ColorProvider(palette.muted)
            ),
            maxLines = 1
        )
    }
}

private val ROUTE_KEY = ActionParameters.Key<String>("route")
private val SURAH_KEY = ActionParameters.Key<Int>("surah_number")
private val AYAH_KEY = ActionParameters.Key<Int>("ayah_number")

private fun openQuranAction() = actionStartActivity<MainActivity>(
    actionParametersOf(ROUTE_KEY to "quran")
)

private fun openAyahAction(surahNumber: Int, ayahNumber: Int) = actionStartActivity<MainActivity>(
    actionParametersOf(
        ROUTE_KEY to "quran",
        SURAH_KEY to surahNumber,
        AYAH_KEY to ayahNumber
    )
)
