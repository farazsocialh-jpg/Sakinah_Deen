package com.sakinah.deen.widget.core

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import com.sakinah.deen.ui.theme.ThemeMode
import com.sakinah.deen.ui.theme.UserAppearanceConfig

internal data class WidgetPaletteState(
    val background: Color,
    val surface: Color,
    val primary: Color,
    val accent: Color,
    val onSurface: Color,
    val muted: Color,
    val fontScale: Float
)

internal fun widgetPalette(context: Context): WidgetPaletteState {
    val config = WidgetDependencies.appearance(context)?.config?.value ?: UserAppearanceConfig()
    val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val dark = when (config.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val palette = config.palette
    return WidgetPaletteState(
        background = if (dark) palette.darkPreviewBg else Color(0xFFF7F8F5),
        surface = if (dark) Color(0xFF101A16) else Color(0xFFFFFFFF),
        primary = if (dark) palette.darkPreviewPrimary else palette.lightPreviewPrimary,
        accent = if (dark) palette.darkPreviewPrimary else palette.lightPreviewAccent,
        onSurface = if (dark) Color(0xFFF3F6F4) else Color(0xFF14201B),
        muted = if (dark) Color(0xFFA9B7B0) else Color(0xFF5C6B63),
        fontScale = config.fontScale.multiplier
    )
}

internal fun WidgetPaletteState.scaledSp(base: Int) = (base * fontScale).sp

@Composable
internal fun WidgetSurface(
    palette: WidgetPaletteState,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(24.dp)
            .padding(12.dp),
        content = content
    )
}
