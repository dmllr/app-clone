package com.eillance.appclone.engine.hook

import android.content.Intent
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.guest.UriBridge

/** Sends activity starts inside the guest to stubs, and lets all others out. */
internal object ActivityTaskTranslator : ServiceTranslator {
    override fun invoke(guest: Guest, call: ServiceCall): Any? {
        if (call.name.startsWith("startActivit")) {
            for (index in call.arguments.indices) {
                when (val argument = call.arguments[index]) {
                    is Intent -> call.arguments[index] = translate(guest, argument)
                    is Array<*> -> if (argument.isArrayOf<Intent>()) {
                        call.arguments[index] = Array(argument.size) { translate(guest, argument[it] as Intent) }
                    }
                }
            }
        }
        return IdentityTranslator.invoke(guest, call)
    }

    private fun translate(guest: Guest, intent: Intent): Intent {
        val activity = guest.resolveActivity(intent)
        return if (activity != null) guest.activityIntent(intent, activity) else UriBridge.outward(guest, intent)
    }
}
