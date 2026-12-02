package com.sakinah.deen.widget.prayer

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.sakinah.deen.MainActivity
import com.sakinah.deen.widget.core.WidgetSurface
import com.sakinah.deen.widget.core.textStyle
import com.sakinah.deen.widget.core.widgetPalette

class PrayerPulseWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(160.dp, 110.dp), DpSize(260.dp, 160.dp), DpSize(380.dp, 210.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val content = loadPrayerContent(context)
        provideContent { PrayerPulseUi(content) }
    }
}

@Composable
private fun PrayerPulseUi(content: PrayerWidgetContent) {
    val context = LocalContext.current
    val palette = widgetPalette(context)

    WidgetSurface(palette) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = "PRAYER PULSE",
                style = palette.textStyle(10, color = palette.primary, weight = FontWeight.Bold)
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = content.location,
                style = palette.textStyle(10, color = palette.muted),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))
        Text(
            text = content.headline,
            style = palette.textStyle(19, weight = FontWeight.Bold),
            maxLines = 2
        )
        if (content.detail.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = content.detail,
                style = palette.textStyle(15)
            )
        }
        if (content.countdown.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = content.countdown,
                style = palette.textStyle(13, color = palette.primary)
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = if (content.hasTimes) "OPEN SALAH" else "SET LOCATION",
            modifier = GlanceModifier.clickable(openSalahAction()),
            style = palette.textStyle(11, color = palette.primary)
        )
    }
}

private val ROUTE_KEY = ActionParameters.Key<String>("route")

private fun openSalahAction() = actionStartActivity<MainActivity>(
    actionParametersOf(ROUTE_KEY to "salah")
)
