package com.eillance.appclone.engine.hook

import android.os.LocaleList
import com.eillance.appclone.engine.guest.Guest

/** Keeps the languages a guest sets for itself in its profile: to the system they would be the host's. */
internal object LocaleTranslator : ServiceTranslator {
    override fun invoke(guest: Guest, call: ServiceCall): Any? {
        if (guest.packageName !in call.arguments) return call.proceed()
        return when (call.name) {
            "setApplicationLocales" -> call.nothing().also { guest.languages.choose(checkNotNull(call.first<LocaleList>())) }
            "getApplicationLocales" -> guest.languages.chosen
            // The list of languages that the system's settings offer for the host.
            "setOverrideLocaleConfig", "getOverrideLocaleConfig" -> call.nothing()
            else -> IdentityTranslator.invoke(guest, call)
        }
    }
}
