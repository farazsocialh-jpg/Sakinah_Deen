package com.sakinah.deen.widget.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Dynamic receivers for events Android does not allow to be manifest-registered.
 *
 * `ACTION_USER_PRESENT` lives only as long as this process. We re-arm it from Application
 * and MainActivity.onResume; unlocks while the process is dead are deliberately not
 * back-filled. A foreground service would be required for that and is not worth the cost.
 */
object WidgetTriggers {

    private const val TAG = "WidgetTriggers"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastUnlockAt = AtomicLong(0L)

    @Volatile
    private var registered = false

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_USER_PRESENT) return
            val now = SystemClock.elapsedRealtime()
            val previous = lastUnlockAt.get()
            if (!UnlockDebounce.shouldAccept(previous, now)) return
            if (!lastUnlockAt.compareAndSet(previous, now)) return

            scope.launch {
                runCatching { WidgetStateRepository(context.applicationContext).moveVerseCursor(1) }
                WidgetRefresh.verse(context.applicationContext)
            }
        }
    }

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
        try {
            ContextCompat.registerReceiver(
                app,
                unlockReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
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
        } catch (e: Exception) {
            Log.w(TAG, "Could not register widget receivers", e)
        }
    }
}
