package com.sakinah.deen

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sakinah.deen.data.prefs.AppearancePreferences
import com.sakinah.deen.receiver.CarBluetoothReceiver
import com.sakinah.deen.service.AdhanPlaybackService
import com.sakinah.deen.service.PrayerAlertSilencer
import com.sakinah.deen.ui.navigation.RootNavHost
import com.sakinah.deen.ui.rememberInject
import com.sakinah.deen.ui.theme.SakinahTheme
import com.sakinah.deen.util.enableTapjackingProtection
import com.sakinah.deen.ui.theme.ThemeMode

/** An Intent-level navigation request that can also carry an exact ayah/hadith target. */
data class WidgetNavigation(
    val route: String,
    val surahNumber: Int = 0,
    val ayahNumber: Int = 0,
    val hadithBookKey: String? = null,
    val hadithNumber: Int = 0
)

class MainActivity : ComponentActivity() {

    /** Screen requested by a notification tap (e.g. the car handshake's Travel prompt). */
    private val pendingNavigation = mutableStateOf<String?>(null)
    private val pendingWidgetNavigation = mutableStateOf<WidgetNavigation?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setOnExitAnimationListener { provider ->
            provider.view.animate()
                .alpha(0f)
                .setDuration(120L)
                .withEndAction { provider.remove() }
                .start()
        }
        enableEdgeToEdge()
        // An overlay must not be able to aim a tap at a destructive or financial control.
        enableTapjackingProtection()
        applyIntent(intent)
        setContent {
            val appearancePrefs = rememberInject<AppearancePreferences>()
            val appearanceConfig by appearancePrefs.effectiveConfig.collectAsStateWithLifecycle()
            // A theme change must repaint every placed widget, not just the app.
            LaunchedEffect(
                appearanceConfig.themeMode,
                appearanceConfig.palette,
                appearanceConfig.fontScale,
                appearanceConfig.arabicFontSize,
                appearanceConfig.translationFontSize
            ) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.sakinah.deen.widget.updateAllWidgets(applicationContext)
                }
            }

            val darkTheme = when (appearanceConfig.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(darkTheme) {
                val transparent = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(transparent)
                    } else {
                        SystemBarStyle.light(transparent, transparent)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(transparent)
                    } else {
                        SystemBarStyle.light(transparent, transparent)
                    }
                )
            }

            SakinahTheme(
                darkTheme = darkTheme,
                palette = appearanceConfig.palette,
                fontScaleMultiplier = appearanceConfig.fontScale.multiplier
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RootNavHost(
                        navigateToExtra = pendingNavigation.value,
                        widgetNavigation = pendingWidgetNavigation.value,
                        onNavigateToExtraHandled = { pendingNavigation.value = null },
                        onWidgetNavigationHandled = { pendingWidgetNavigation.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntent(intent)
        // Only an explicit stop-Adhan action/extra may interrupt playback.
        val stopRequested = intent.action == AdhanPlaybackService.ACTION_STOP_ADHAN ||
            intent.getBooleanExtra("stop_adhan", false)
        if (stopRequested) sendStopAdhanIntent()
    }

    /**
     * Only the actions this app actually understands are honoured: an exported activity can
     * receive an Intent from any app, and an unknown target must not steer navigation.
     * Accepts both the legacy `navigate_to` extra and the FCM `route` extra.
     */
    private fun navigationTarget(intent: Intent?): String? {
        val requested = intent?.getStringExtra("route")
            ?: intent?.getStringExtra(CarBluetoothReceiver.EXTRA_NAVIGATE_TO)
            ?: return null
        return requested.takeIf { it in ALLOWED_NOTIFICATION_ROUTES }
    }

    /**
     * A widget deep link is only present when it actually carries an exact target. Plain
     * notification routes ("route"="quran") deliberately stay on the legacy single-route
     * path, so the two navigation effects can never both fire for one tap.
     */
    private fun widgetNavigation(intent: Intent?): WidgetNavigation? {
        val route = intent?.getStringExtra("route")?.takeIf { it in ALLOWED_NOTIFICATION_ROUTES }
            ?: return null
        val surah = runCatching { intent.getIntExtra("surah_number", 0) }.getOrDefault(0)
        val ayah = runCatching { intent.getIntExtra("ayah_number", 0) }.getOrDefault(0)
        val book = intent.getStringExtra("hadith_book_key")
        val hadith = runCatching { intent.getIntExtra("hadith_number", 0) }.getOrDefault(0)
        val hasAyah = surah > 0 && ayah > 0
        val hasHadith = !book.isNullOrBlank() && hadith > 0
        if (!hasAyah && !hasHadith) return null
        return WidgetNavigation(route, surah, ayah, book, hadith)
    }

    /** Exactly one navigation state is populated for any incoming Intent. */
    private fun applyIntent(intent: Intent?) {
        val deepLink = widgetNavigation(intent)
        pendingWidgetNavigation.value = deepLink
        pendingNavigation.value = if (deepLink == null) navigationTarget(intent) else null
    }

    override fun onResume() {
        super.onResume()
        // ACTION_USER_PRESENT can only be observed by a dynamic receiver. If Android killed
        // the process, the first user interaction with the app re-arms it without a service.
        (application as? SakinahApp)?.ensureUserPresentReceiver()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Any hardware volume key mutes a playing Azaan. The key is consumed so pressing
        // volume does not also change the notification stream level while the Adhan rings.
        val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        if (isVolumeKey && AdhanPlaybackService.isAdhanActive) {
            PrayerAlertSilencer.muteAzaan(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun sendStopAdhanIntent() {
        val intent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = AdhanPlaybackService.ACTION_STOP_ADHAN
        }
        try {
            startService(intent)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w(TAG, "Could not start Azaan playback service to stop it", e)
        }
    }

    companion object {
        private const val TAG = "MainActivity"

        /** Route values an FCM notification is allowed to steer the app to. */
        val ALLOWED_NOTIFICATION_ROUTES: Set<String> = setOf(
            "quran",
            "ai_scholar",
            "scholar",
            "hadith",
            "salah",
            "prayer",
            "qibla",
            "guide",
            "tasbih",
            "hijri",
            "travel",
            "tools",
            "wealth",
            com.sakinah.deen.receiver.CarBluetoothReceiver.ACTION_OPEN_TRAVEL
        )
    }
}
