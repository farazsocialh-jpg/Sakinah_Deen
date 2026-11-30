package com.sakinah.deen.widget.core

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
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
 * back-filled. A foreground service would be required for that and is not used here.
 *
 * SCREEN_ON is also observed as a fallback for devices that do not send USER_PRESENT when
 * there is no secure lock screen. A short delayed keyguard check prevents a mere screen-on
 * from advancing the verse.
 */
object WidgetTriggers {

    private const val TAG = "WidgetTriggers"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())
    private val lastUnlockAt = AtomicLong(0L)

    @Volatile
    private var registered = false

    private var pendingUnlockCheck: Runnable? = null

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val app = context.applicationContext
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> {
                    pendingUnlockCheck?.let { handler.removeCallbacks(it) }
                    pendingUnlockCheck = null
                    Log.d(TAG, "USER_PRESENT received")
                    handleUnlock(app)
                }

                Intent.ACTION_SCREEN_ON -> {
                    pendingUnlockCheck?.let { handler.removeCallbacks(it) }
                    val check = Runnable {
                        pendingUnlockCheck = null
                        val keyguard = app.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                        if (keyguard?.isKeyguardLocked == false) {
                            Log.d(TAG, "SCREEN_ON with keyguard already open")
                            handleUnlock(app)
                        } else {
                            Log.d(TAG, "SCREEN_ON while locked; waiting for USER_PRESENT")
                        }
                    }
                    pendingUnlockCheck = check
                    handler.postDelayed(check, 900L)
                }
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

    private fun handleUnlock(appContext: Context) {
        val now = SystemClock.elapsedRealtime()
        val previous = lastUnlockAt.get()
        if (!UnlockDebounce.shouldAccept(previous, now)) {
            Log.d(TAG, "Duplicate unlock ignored")
            return
        }
        if (!lastUnlockAt.compareAndSet(previous, now)) return

        Log.d(TAG, "Advancing verse cursor")
        scope.launch {
            runCatching { WidgetStateRepository(appContext).moveVerseCursor(1) }
                .onFailure { Log.w(TAG, "Could not advance verse cursor", it) }
            WidgetRefresh.verse(appContext)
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
                IntentFilter().apply {
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_SCREEN_ON)
                },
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
            Log.d(TAG, "Widget receivers registered")
        } catch (e: Exception) {
            Log.w(TAG, "Could not register widget receivers", e)
        }
    }
}
