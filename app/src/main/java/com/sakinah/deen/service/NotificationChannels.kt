package com.sakinah.deen.service

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.sakinah.deen.R
import com.sakinah.deen.data.model.PrayerAlertMode
import com.sakinah.deen.data.model.PrayerType

/**
 * Notification channels for prayer reminders.
 *
 * Android 8+ freezes a channel's sound, importance and vibration the first time it is
 * created: reinstalling code cannot change them. Every behaviour therefore gets its own
 * versioned channel id, and the previous ids are deleted so the user never sees duplicates.
 */
object NotificationChannels {

    const val GROUP_PRAYER = "sakinah_prayer_group"
    const val GROUP_TRAVEL = "sakinah_travel_group"
    const val GROUP_HABIT = "sakinah_habit_group"

    /** IMPORTANCE_HIGH + standard notification chime, no vibration (Short Chime / Standard sound). */
    const val CHANNEL_PRAYER_SOUND = "sakinah_prayer_sound_v3"

    /** IMPORTANCE_HIGH, no sound, vibration on (Vibrate Only, and Full Azaan's card). */
    const val CHANNEL_PRAYER_VIBRATE = "sakinah_prayer_vibrate_v2"

    /** IMPORTANCE_DEFAULT, no sound, no vibration (Silent). */
    const val CHANNEL_PRAYER_SILENT = "sakinah_prayer_silent_v2"

    /** IMPORTANCE_DEFAULT, silent nudge near the end of an uncompleted prayer window. */
    const val CHANNEL_PRAYER_LATE = "sakinah_prayer_late_v1"

    /**
     * Optional dedicated Fajr channel at maximum importance, with sound and vibration.
     *
     * It is a normal app channel: Android's Do Not Disturb still decides delivery unless the
     * user grants notification-policy access to the app, which is why the settings screen
     * explains the limit instead of promising a bypass.
     */
    const val CHANNEL_PRAYER_CRITICAL_FAJR = "sakinah_prayer_fajr_critical_v1"

    const val CHANNEL_TRAVEL_SAFAR = "travel_safar_channel"
    const val CHANNEL_HABIT_REMINDERS = "habit_reminders_channel"

    /** Pre-versioning ids, kept only so they can be removed from the user's settings. */
    private const val LEGACY_CHANNEL_SALAH_ADHAN = "salah_adhan_channel"
    private const val LEGACY_CHANNEL_SALAH_SILENT = "salah_silent_channel"
    private const val LEGACY_CHANNEL_PRAYER_SOUND_V2 = "sakinah_prayer_sound_v2"

    /** Bundled Adhan URI, playable even when the app process was killed. */
    fun adhanSoundUri(context: Context): Uri =
        "android.resource://${context.packageName}/${R.raw.adhan_makkah}".toUri()

    fun fajrAdhanSoundUri(context: Context): Uri =
        "android.resource://${context.packageName}/${R.raw.adhan_fajr}".toUri()

    fun duaSafarSoundUri(context: Context): Uri =
        "android.resource://${context.packageName}/${R.raw.dua_al_safar}".toUri()

    /**
     * Channel for one alert mode. Full Azaan posts on the vibrate channel on purpose: its
     * audio is the selected Muezzin recording played by [AdhanPlaybackService], so a channel
     * sound here would ring a second, different sound over the Azaan.
     */
    fun channelFor(
        mode: PrayerAlertMode,
        prayerType: PrayerType? = null,
        criticalFajrEnabled: Boolean = false
    ): String {
        // Fajr may be routed to the dedicated high-importance channel when the user opted in.
        // Silent/Off stay on the silent channel: an explicit user choice outranks the option.
        val isCriticalFajr = criticalFajrEnabled &&
            prayerType == PrayerType.FAJR &&
            mode != PrayerAlertMode.SILENT &&
            mode != PrayerAlertMode.OFF
        if (isCriticalFajr) return CHANNEL_PRAYER_CRITICAL_FAJR
        return when (mode) {
            PrayerAlertMode.FULL_AZAAN -> CHANNEL_PRAYER_VIBRATE
            PrayerAlertMode.SHORT_TONE -> CHANNEL_PRAYER_SOUND
            PrayerAlertMode.VIBRATE_ONLY -> CHANNEL_PRAYER_VIBRATE
            PrayerAlertMode.SILENT, PrayerAlertMode.OFF -> CHANNEL_PRAYER_SILENT
        }
    }

    /** Every channel a prayer reminder can be posted on. */
    fun prayerChannelIds(): List<String> = listOf(
        CHANNEL_PRAYER_SOUND,
        CHANNEL_PRAYER_VIBRATE,
        CHANNEL_PRAYER_SILENT,
        CHANNEL_PRAYER_CRITICAL_FAJR,
        CHANNEL_PRAYER_LATE
    )

    /** True when the user silenced every prayer channel in Android settings. */
    fun prayerChannelBlocked(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        // Only the three core channels count: the optional Fajr channel may legitimately be
        // absent until the user turns it on.
        return listOf(CHANNEL_PRAYER_SOUND, CHANNEL_PRAYER_VIBRATE, CHANNEL_PRAYER_SILENT)
            .all { id ->
                manager.getNotificationChannel(id)?.importance == NotificationManager.IMPORTANCE_NONE
            }
    }

    /** True when the app holds notification-policy access, i.e. it may set a DND bypass. */
    fun hasDndPolicyAccess(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return runCatching { manager.isNotificationPolicyAccessGranted }.getOrDefault(false)
    }

    /** Separate slot for the silent end-of-window nudge, so it never replaces the main card. */
    const val LATE_PRAYER_NOTIFICATION_ID = 4301

    /** Removes the single prayer reminder card (used by Mark as Prayed / swipe dismissal). */
    fun cancelPrayerNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(AdhanPlaybackService.NOTIFICATION_ID)
        }
    }

    /** Removes the end-of-window nudge card. */
    fun cancelLatePrayerNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(LATE_PRAYER_NOTIFICATION_ID)
        }
    }

    private fun standardNotificationSound(): Uri =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: Settings.System.DEFAULT_NOTIFICATION_URI

    fun createChannels(context: Context) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        notificationManager.createNotificationChannelGroups(
            listOf(
                NotificationChannelGroup(GROUP_PRAYER, context.getString(R.string.channel_group_prayer)),
                NotificationChannelGroup(GROUP_TRAVEL, context.getString(R.string.channel_group_travel)),
                NotificationChannelGroup(GROUP_HABIT, context.getString(R.string.channel_group_habit))
            )
        )

        val notificationAudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val soundChannel = NotificationChannel(
            CHANNEL_PRAYER_SOUND,
            context.getString(R.string.channel_prayer_sound_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_PRAYER
            description = context.getString(R.string.channel_prayer_sound_desc)
            enableVibration(false)
            setSound(standardNotificationSound(), notificationAudioAttributes)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val vibrateChannel = NotificationChannel(
            CHANNEL_PRAYER_VIBRATE,
            context.getString(R.string.channel_prayer_vibrate_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_PRAYER
            description = context.getString(R.string.channel_prayer_vibrate_desc)
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }

        val silentChannel = NotificationChannel(
            CHANNEL_PRAYER_SILENT,
            context.getString(R.string.channel_prayer_silent_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            group = GROUP_PRAYER
            description = context.getString(R.string.channel_prayer_silent_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val lateChannel = NotificationChannel(
            CHANNEL_PRAYER_LATE,
            context.getString(R.string.channel_prayer_late_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            group = GROUP_PRAYER
            description = context.getString(R.string.channel_prayer_late_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val criticalFajrChannel = NotificationChannel(
            CHANNEL_PRAYER_CRITICAL_FAJR,
            context.getString(R.string.channel_prayer_critical_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_PRAYER
            description = context.getString(R.string.channel_prayer_critical_desc)
            setSound(standardNotificationSound(), notificationAudioAttributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 300, 800, 300, 800, 300, 800)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
            // Only meaningful once the user grants notification-policy access; otherwise the
            // platform ignores (or rejects) the request, so it must never crash channel setup.
            if (hasDndPolicyAccess(context)) {
                runCatching { setBypassDnd(true) }
            }
        }

        // Heads-up banners require IMPORTANCE_HIGH on Android 8+.
        val safarChannel = NotificationChannel(
            CHANNEL_TRAVEL_SAFAR,
            context.getString(R.string.channel_safar_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = GROUP_TRAVEL
            description = context.getString(R.string.channel_safar_desc)
            enableVibration(true)
            setShowBadge(true)
        }

        val habitChannel = NotificationChannel(
            CHANNEL_HABIT_REMINDERS,
            context.getString(R.string.channel_habit_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            group = GROUP_HABIT
            description = context.getString(R.string.channel_habit_desc)
            setShowBadge(true)
            enableVibration(false)
        }

        notificationManager.createNotificationChannels(
            listOf(
                soundChannel,
                vibrateChannel,
                silentChannel,
                lateChannel,
                criticalFajrChannel,
                safarChannel,
                habitChannel
            )
        )

        // Old prayer channels carried alarm-type sound/vibration, which Android will not let
        // us change. Deleting them drops the stale entries from the user's channel list.
        runCatching {
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_SALAH_ADHAN)
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_SALAH_SILENT)
            notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_PRAYER_SOUND_V2)
        }
    }
}
