package com.sakinah.deen.widget.core

import android.content.Context
import com.sakinah.deen.data.database.DatabasePassphraseProvider
import com.sakinah.deen.data.database.SakinahEncryptedDatabase
import com.sakinah.deen.data.database.dao.QuranDao
import com.sakinah.deen.data.prefs.AppearancePreferences
import com.sakinah.deen.data.prefs.SakinahPreferences
import com.sakinah.deen.data.repository.PrayerTimeRepository
import org.koin.core.context.GlobalContext

/**
 * One accessor for everything a widget needs. Koin is preferred so widgets reuse the same
 * cached repositories as the app; the direct fallbacks keep a cold widget process alive when
 * Koin has not finished starting yet.
 */
internal object WidgetDependencies {

    fun quranDao(context: Context): QuranDao? =
        runCatching { GlobalContext.getOrNull()?.get<QuranDao>() }.getOrNull()
            ?: runCatching {
                val app = context.applicationContext
                SakinahEncryptedDatabase
                    .getInstance(app, DatabasePassphraseProvider.getPassphrase(app))
                    .quranDao()
            }.getOrNull()

    fun prayerTimes(context: Context): PrayerTimeRepository? =
        runCatching { GlobalContext.getOrNull()?.get<PrayerTimeRepository>() }.getOrNull()

    fun preferences(context: Context): SakinahPreferences? =
        runCatching { GlobalContext.getOrNull()?.get<SakinahPreferences>() }.getOrNull()
            ?: runCatching { SakinahPreferences(context.applicationContext) }.getOrNull()

    fun appearance(context: Context): AppearancePreferences? =
        runCatching { GlobalContext.getOrNull()?.get<AppearancePreferences>() }.getOrNull()
            ?: runCatching { AppearancePreferences(context.applicationContext) }.getOrNull()
}
