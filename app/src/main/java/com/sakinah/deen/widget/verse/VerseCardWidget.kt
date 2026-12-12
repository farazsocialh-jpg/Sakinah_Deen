package com.sakinah.deen.widget.verse

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import com.sakinah.deen.MainActivity
import com.sakinah.deen.R
import com.sakinah.deen.widget.core.WidgetSurface
import com.sakinah.deen.widget.core.textStyle
import com.sakinah.deen.widget.core.widgetPalette
import kotlinx.coroutines.flow.first

class VerseCardWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(160.dp, 120.dp), DpSize(260.dp, 180.dp), DpSize(380.dp, 240.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Glance does not restart provideGlance while a widget session is alive (~45s, extended by
        // every tap), so a one-shot load would never change. Seed the first frame, then observe the
        // widget state from inside the composition so taps recompose the ayah.
        val updates = verseContentUpdates(context)
        val initial = updates.first()
        provideContent {
            val verse by updates.collectAsState(initial = initial)
            VerseCardUi(verse)
        }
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
                style = palette.textStyle(10, color = palette.primary, weight = FontWeight.Bold)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (verse.isAvailable) {
                Text(
                    text = verse.reference,
                    style = palette.textStyle(11, color = palette.muted)
                )
                if (verse.isRead) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_check),
                        contentDescription = context.getString(R.string.widget_verse_already_read_cd),
                        modifier = GlanceModifier.size(if (compact) 8.dp else 10.dp),
                        colorFilter = ColorFilter.tint(ColorProvider(palette.primary))
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (!verse.isAvailable) {
            Text(
                text = "Open Quran to download ayahs, then return to your widget.",
                style = palette.textStyle(13),
                maxLines = 3
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = "OPEN QURAN",
                modifier = GlanceModifier.clickable(openQuranAction()).padding(4.dp),
                style = palette.textStyle(11, color = palette.primary)
            )
            return@WidgetSurface
        }

        val readBg = if (verse.isRead) palette.primary else palette.surface
        val readTint = if (verse.isRead) palette.onPrimary else palette.primary

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "◀ PREV",
                modifier = GlanceModifier
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clickable(VersePrevAction.action()),
                style = palette.textStyle(11, color = palette.primary, weight = FontWeight.Bold)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .size(32.dp)
                    .background(readBg)
                    .cornerRadius(16.dp)
                    .clickable(VerseMarkReadAction.action()),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_check),
                    contentDescription = context.getString(R.string.widget_verse_mark_read_cd),
                    modifier = GlanceModifier.size(16.dp),
                    colorFilter = ColorFilter.tint(ColorProvider(readTint))
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "NEXT ▶",
                modifier = GlanceModifier
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clickable(VerseNextAction.action()),
                style = palette.textStyle(11, color = palette.primary, weight = FontWeight.Bold)
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = verse.arabic,
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(openAyahAction(verse.surahNumber, verse.ayahNumber)),
            style = palette.textStyle(
                if (compact) 17 else 20,
                weight = FontWeight.Medium,
                align = androidx.glance.text.TextAlign.Right,
                // Bundled Arabic faces cannot be embedded in RemoteViews; keep the system
                // face so Uthmani diacritics are shaped correctly.
                fontFamily = null
            ),
            maxLines = if (compact) 3 else 5
        )

        if (!compact && verse.translation.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = verse.translation,
                modifier = GlanceModifier.fillMaxWidth(),
                style = palette.textStyle(12, color = palette.muted),
                maxLines = 2
            )
        }

        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = verse.surahName,
            style = palette.textStyle(10, color = palette.muted),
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
