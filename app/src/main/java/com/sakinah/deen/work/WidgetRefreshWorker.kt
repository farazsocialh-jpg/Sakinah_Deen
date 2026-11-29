package com.sakinah.deen.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.glance.appwidget.updateAll
import com.sakinah.deen.widget.HijriCardWidget
import com.sakinah.deen.widget.PrayerPulseWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Keeps Glance countdowns and the date card accurate even when the app process is not
 * running. WorkManager's 15-minute floor matches the granularity the countdown needs.
 * Deliberately does NOT touch Verse Card or Hadith Card: their indexes must only move on a
 * screen unlock or an explicit "Next" tap, never on a timer.
 */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching { PrayerPulseWidget().updateAll(applicationContext) }
        runCatching { HijriCardWidget().updateAll(applicationContext) }
        Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "sakinah_widget_refresh"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
