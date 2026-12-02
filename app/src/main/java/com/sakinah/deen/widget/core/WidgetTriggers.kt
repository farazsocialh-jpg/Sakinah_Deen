package com.sakinah.deen.widget.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Process-scoped time/date receiver for widgets.
 *
 * Verse progression is deliberately NOT driven by unlock events: the user marks a verse as
 * read with the check button, and that button moves the cursor. Translation and typography
 * changes are handled by [WidgetPreferenceWatcher]. Re-armed from Application and
 * MainActivity.onResume because dynamic receivers die with the process.
 */
object WidgetTriggers {

    private const val TAG = "WidgetTriggers"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var registered = false

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val relevant = when (intent.action) {
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_DATE_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> true
                else -> false
            }
            if (!relevant) return
            scope.launch { WidgetRefresh.timeSensitive(context.applicationContext) }
        }
    }

    /** Safe to call repeatedly from Application.onCreate and MainActivity.onResume. */
    @Synchronized
    fun ensureReceivers(context: Context) {
        if (registered) return
        val app = context.applicationContext
        // Watchers first: a receiver failure can be retried without duplicating listeners.
        WidgetPreferenceWatcher.ensure(app)
        try {
            ContextCompat.registerReceiver(
                app,
                timeReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            registered = true
            Log.d(TAG, "Widget time receiver registered")
        } catch (e: Exception) {
            Log.w(TAG, "Could not register widget time receiver", e)
        }
    }
}
