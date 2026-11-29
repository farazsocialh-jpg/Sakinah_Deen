package com.sakinah.deen

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.sakinah.deen.data.database.OfflineContentSeeder
import com.sakinah.deen.data.database.SakinahEncryptedDatabase
import com.sakinah.deen.data.prefs.SakinahPreferences
import com.sakinah.deen.data.repository.PrayerTimeRepository
import com.sakinah.deen.di.appModules
import com.sakinah.deen.domain.astronomy.PrayerCalculationEngine
import com.google.firebase.messaging.FirebaseMessaging
import com.sakinah.deen.service.NotificationChannels
import com.sakinah.deen.service.PrayerAlarmScheduler
import com.sakinah.deen.work.DailyHabitResetWorker
import com.sakinah.deen.widget.WidgetPrefsStore
import com.sakinah.deen.work.KoinWorkerFactory
import com.sakinah.deen.work.SalahGuideReminderWorker
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.context.startKoin

class SakinahApp : Application(), Configuration.Provider, KoinComponent {

    private val preferences: SakinahPreferences by inject()
    private val workerFactory: KoinWorkerFactory by inject()
    private val astronomyEngine: PrayerCalculationEngine by inject()
    private val contentSeeder: OfflineContentSeeder by inject()
    private val prayerTimeRepository: PrayerTimeRepository by inject()

    /** Outlives the Activity: background refresh of the cached prayer timetable. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * One unlock = exactly one ayah step. ACTION_USER_PRESENT is an implicit broadcast, so
     * Android forbids manifest registration; this receiver is registered dynamically in
     * [onCreate] and re-registered from MainActivity.onResume. It is re-armed as soon as
     * the user returns to the app after the process was killed. No timer advances the verse.
     */
    private val userPresentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_USER_PRESENT) return
            applicationScope.launch(Dispatchers.IO) {
                runCatching {
                    WidgetPrefsStore.advanceAyahIndex(context.applicationContext)
                    // Only the Verse Card is repainted; Hadith and the other widgets keep
                    // their own state and are never cycled by an unlock.
                    com.sakinah.deen.widget.VerseCardWidget().updateAll(context.applicationContext)
                }
            }
        }
    }

    /** Time/date/timezone changes repaint only the widgets whose content depends on them. */
    private val timeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            applicationScope.launch(Dispatchers.IO) {
                val app = context.applicationContext
                runCatching { com.sakinah.deen.widget.PrayerPulseWidget().updateAll(app) }
                runCatching { com.sakinah.deen.widget.HijriCardWidget().updateAll(app) }
            }
        }
    }

    private var userPresentReceiverRegistered = false

    /** Safe to call from onCreate and again from MainActivity.onResume. */
    fun ensureUserPresentReceiver() {
        if (userPresentReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                userPresentReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            userPresentReceiverRegistered = true
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        if (com.sakinah.deen.BuildConfig.DEBUG) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
            android.os.StrictMode.setVmPolicy(
                android.os.StrictMode.VmPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build()
            )
        }

        // SQLCipher native libraries must be loaded before Room opens any encrypted database.
        System.loadLibrary("sqlcipher")

        startKoin {
            androidLogger()
            androidContext(this@SakinahApp)
            modules(appModules)
        }

        // Seed the bundled Quran/hadith/adhkar content before the first screen query so a
        // fresh install works in airplane mode. Data reads wait on this (bounded).
        applicationScope.launch(Dispatchers.IO) { contentSeeder.start() }

        // Open the encrypted database off the main thread so cold start never blocks the UI.
        // getInstance caches the instance; subsequent callers reuse it.
        applicationScope.launch(Dispatchers.IO) {
            val passphrase = com.sakinah.deen.data.database.DatabasePassphraseProvider.getPassphrase(this@SakinahApp)
            runCatching { SakinahEncryptedDatabase.getInstance(this@SakinahApp, passphrase) }
        }

        // ACTION_USER_PRESENT cannot be declared in the manifest on modern Android; see
        // ensureUserPresentReceiver(). No ACTION_TIME_TICK / ACTION_SCREEN_ON here: a once-a-
        // minute full widget repaint was both wasteful and made content look like it swapped.
        ensureUserPresentReceiver()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                timeChangeReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }

        NotificationChannels.createChannels(this)

        // Subscribe this device to the daily reminders topic so server-side pushes reach it.
        applicationScope.launch(Dispatchers.IO) {
            runCatching { FirebaseMessaging.getInstance().subscribeToTopic("daily_reminders") }
        }

        // Startup disk reads stay off the main thread: StrictMode is enabled in DEBUG and
        // SharedPreferences/AlarmManager/WorkManager all touch the filesystem.
        applicationScope.launch(Dispatchers.IO) {
            scheduleDailyHabitReset()
            scheduleSalahGuideReminder()
            com.sakinah.deen.work.WidgetRefreshWorker.schedule(this@SakinahApp)

            // Restore exact alarms on cold start only for a location the user actually saved.
            // Never arm reminders for a bootstrap/default city before onboarding.
            val coordinates = preferences.locationCoordinates
            if (coordinates != null && preferences.alarmsEnabled) {
                val scheduler =
                    PrayerAlarmScheduler(this@SakinahApp, astronomyEngine, preferences, prayerTimeRepository)
                runCatching {
                    scheduler.scheduleAllDailyAlarms(
                        coordinates = coordinates,
                        method = preferences.calculationMethodOverride,
                        madhhab = preferences.madhhab
                    )
                }
                runCatching { scheduler.scheduleAllDailyAlarmsRefreshed(coordinates = coordinates) }
            }
        }
    }

    /**
     * Optional daily nudge for the Visual Salah Guide. It is always scheduled and the worker
     * exits immediately unless the user turned practice reminders on, so enabling the toggle
     * needs no new scheduling work.
     */
    private fun scheduleSalahGuideReminder() {
        runCatching {
            val now = ZonedDateTime.now()
            var next = now.toLocalDate().atTime(9, 0).atZone(now.zone)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val initialDelayMillis = Duration.between(now, next)
                .toMillis()
                .coerceAtLeast(60_000L)
            val request = PeriodicWorkRequestBuilder<SalahGuideReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                SalahGuideReminderWorker.UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }.onFailure { err ->
            Log.w(TAG, "Failed to schedule SalahGuideReminderWorker", err)
        }
    }

    /**
     * Seeds today's Salah slots and rolls yesterday's missed prayers into the Qadha ledger once
     * a day. KEEP preserves WorkManager's periodic schedule across app restarts.
     */
    private fun scheduleDailyHabitReset() {
        runCatching {
            val now = ZonedDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            val initialDelayMillis = Duration.between(now, nextMidnight)
                .toMillis()
                .coerceAtLeast(60_000L)
            val request = PeriodicWorkRequestBuilder<DailyHabitResetWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                DailyHabitResetWorker.UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }.onFailure { err ->
            Log.w(TAG, "Failed to schedule DailyHabitResetWorker", err)
        }
    }

    private companion object {
        private const val TAG = "SakinahApp"
    }
}
