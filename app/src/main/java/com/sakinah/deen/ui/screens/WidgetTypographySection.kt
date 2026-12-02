package com.sakinah.deen.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sakinah.deen.R
import com.sakinah.deen.data.prefs.AppearancePreferences
import com.sakinah.deen.ui.components.SakinahCard
import com.sakinah.deen.ui.components.SegmentedPillBar
import com.sakinah.deen.ui.theme.UserAppearanceConfig
import com.sakinah.deen.ui.theme.WidgetFontFamily
import com.sakinah.deen.ui.theme.WidgetTextScale
import com.sakinah.deen.widget.core.WidgetRefresh
import com.sakinah.deen.widget.core.WidgetStateRepository
import kotlinx.coroutines.launch

/**
 * Widget-only typography and read-history controls, extracted from the already large
 * SettingsScreen. Preference writes repaint widgets through the central watcher; only the
 * explicit "clear" action needs a refresh request of its own.
 */
@Composable
internal fun WidgetTypographySection(
    config: UserAppearanceConfig,
    prefs: AppearancePreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { WidgetStateRepository(context) }
    var readCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(repository) {
        readCount = runCatching { repository.readVerseCount() }.getOrDefault(0)
    }

    SakinahCard(contentPadding = 14.dp) {
        Column {
            Text(
                text = stringResource(R.string.settings_widget_typography),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.settings_widget_typography_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SegmentedPillBar(
                options = WidgetFontFamily.entries,
                selected = config.widgetFontFamily,
                labelProvider = { it.label },
                onSelect = { family -> prefs.update { it.copy(widgetFontFamily = family) } }
            )
            SegmentedPillBar(
                options = WidgetTextScale.entries,
                selected = config.widgetTextScale,
                labelProvider = { it.label },
                onSelect = { scale -> prefs.update { it.copy(widgetTextScale = scale) } }
            )
            Text(
                text = stringResource(R.string.settings_widget_text_size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()
            Text(
                text = stringResource(R.string.settings_widget_read_count, readCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching { repository.clearReadVerses() }
                        readCount = 0
                        WidgetRefresh.requestAll(context)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.settings_widget_clear_read))
            }
        }
    }
}
