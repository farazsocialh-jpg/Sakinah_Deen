package com.sakinah.deen.widget.qibla

import android.content.Context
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
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.sakinah.deen.MainActivity
import com.sakinah.deen.domain.qibla.QiblaMath
import com.sakinah.deen.widget.core.WidgetDependencies
import com.sakinah.deen.widget.core.WidgetSurface
import com.sakinah.deen.widget.core.textStyle
import com.sakinah.deen.widget.core.widgetPalette
import kotlin.math.roundToInt

class QiblaCardReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QiblaCardWidget()
}

class QiblaCardWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(DpSize(140.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = WidgetDependencies.preferences(context)
        val coords = prefs?.locationCoordinates
        val bearingText = if (coords != null) {
            val deg = QiblaMath.qiblaBearingDegrees(coords.first, coords.second)
            "${deg.roundToInt()}° ${QiblaMath.cardinalDirection(deg)}"
        } else {
            "Set Location"
        }
        val city = prefs?.locationLabel?.takeIf { it.isNotBlank() } ?: "Tap for Qibla"

        provideContent {
            val ctx = LocalContext.current
            val palette = widgetPalette(ctx)
            WidgetSurface(palette) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity<MainActivity>(actionParametersOf(ActionParameters.Key<String>("route") to "qibla"))),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("QIBLA", style = palette.textStyle(10, color = palette.primary, weight = FontWeight.Bold))
                    Spacer(modifier = GlanceModifier.height(8.dp))
                    Text(bearingText, style = palette.textStyle(20, weight = FontWeight.Bold))
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(city, style = palette.textStyle(11, color = palette.muted), maxLines = 1)
                }
            }
        }
    }
}