package com.sakinah.deen.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sakinah.deen.widget.core.WidgetRefresh
import java.util.concurrent.TimeUnit

/** Repaints only widgets whose content depends on the clock. It never advances state. */
class WidgetTimeRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WidgetRefresh.timeSensitive(applicationContext)
        return Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "imancore_widget_time_refresh"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetTimeRefreshWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
