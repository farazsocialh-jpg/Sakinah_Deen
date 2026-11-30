package com.sakinah.deen.widget.hijri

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
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sakinah.deen.MainActivity
import com.sakinah.deen.widget.core.WidgetSurface
import com.sakinah.deen.widget.core.scaledSp
import com.sakinah.deen.widget.core.widgetPalette

class HijriCardWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(160.dp, 100.dp), DpSize(260.dp, 150.dp), DpSize(380.dp, 190.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val content = HijriWidgetContent.current()
        provideContent { HijriCardUi(content) }
    }
}

@Composable
private fun HijriCardUi(content: HijriWidgetContent) {
    val context = LocalContext.current
    val palette = widgetPalette(context)

    WidgetSurface(palette) {
        Text(
            text = "TODAY",
            style = TextStyle(
                fontSize = palette.scaledSp(10),
                color = ColorProvider(palette.primary),
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(10.dp))
        Text(
            text = content.hijriLine,
            style = TextStyle(
                fontSize = palette.scaledSp(19),
                color = ColorProvider(palette.onSurface),
                fontWeight = FontWeight.Bold
            ),
            maxLines = 2
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = content.gregorianLine,
            style = TextStyle(fontSize = palette.scaledSp(12), color = ColorProvider(palette.muted)),
            maxLines = 2
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = "OPEN TOOLS",
            modifier = GlanceModifier.clickable(openToolsAction()),
            style = TextStyle(fontSize = palette.scaledSp(11), color = ColorProvider(palette.primary))
        )
    }
}

private val ROUTE_KEY = ActionParameters.Key<String>("route")

private fun openToolsAction() = actionStartActivity<MainActivity>(
    actionParametersOf(ROUTE_KEY to "tools")
)
