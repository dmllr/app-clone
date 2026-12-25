package com.eillance.appclone.engine.guest

import android.annotation.TargetApi
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import com.eillance.appclone.engine.ProfileStore

/**
 * The languages a guest chose for itself. The system would take them for the host's, and so for those of every profile.
 * They stay in the profile instead, and lead the languages of each configuration that reaches the process.
 */
internal class GuestLanguages(private val host: Context, private val profileId: Int) {
    private val store = ProfileStore(host)

    /** Empty while the guest follows the system. */
    @Volatile
    var chosen: LocaleList = store.languages(profileId)
        private set

    /** Runs on the main thread after the guest chose other languages. */
    var onChoice: () -> Unit = {}

    fun choose(languages: LocaleList) {
        if (languages == chosen) return
        store.saveLanguages(profileId, languages)
        chosen = languages
        Handler(Looper.getMainLooper()).post { onChoice() }
    }

    /** Changes a [configuration] from the system. One without languages leaves them to another, and stays as it is. */
    fun translate(configuration: Configuration) {
        if (!isTranslated(configuration)) renew(configuration)
    }

    /** Like [translate], but also takes back an earlier choice. */
    fun renew(configuration: Configuration) {
        if (!configuration.locales.isEmpty) configuration.setLocales(current())
    }

    fun isTranslated(configuration: Configuration): Boolean =
        configuration.locales.size() >= chosen.size() && (0 until chosen.size()).all { configuration.locales[it] == chosen[it] }

    /**
     * The guest's languages in order of preference, followed by those it would have without a choice, like the system
     * does for an app. A configuration does not tell the latter, because it may have been translated before.
     */
    @TargetApi(Build.VERSION_CODES.TIRAMISU)
    private fun current(): LocaleList {
        val manager = host.getSystemService(LocaleManager::class.java)
        val all = listOf(chosen, manager.applicationLocales, manager.systemLocales)
        return LocaleList(*all.flatMap { list -> (0 until list.size()).map(list::get) }.distinct().toTypedArray())
    }
}
