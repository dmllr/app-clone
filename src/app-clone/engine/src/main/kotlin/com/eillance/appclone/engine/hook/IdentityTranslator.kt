package com.eillance.appclone.engine.hook

import android.content.AttributionSource
import android.content.ComponentName
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.reflect.write

/**
 * For every service without a translator of its own: replaces the guest's package name, alone or in the name of a
 * component. The system refuses names that do not belong to the caller's uid, and a refusal can cost more than the call:
 * autofill leaves the main thread waiting for an answer until the system reports the app as not responding.
 */
internal object IdentityTranslator : ServiceTranslator {
    override fun invoke(guest: Guest, call: ServiceCall): Any? {
        apply(guest, call)
        return call.proceed()
    }

    fun apply(guest: Guest, call: ServiceCall) {
        for (index in call.arguments.indices) {
            when (val argument = call.arguments[index]) {
                guest.packageName -> call.arguments[index] = guest.hostPackage
                is ComponentName -> if (argument.packageName == guest.packageName) call.arguments[index] = guest.hostComponent(argument)
                is AttributionSource -> if (argument.packageName == guest.packageName) {
                    argument.read("mAttributionSourceState")?.write("packageName", guest.hostPackage)
                }
            }
        }
    }
}
