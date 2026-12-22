package com.eillance.appclone.engine.hook

import com.eillance.appclone.engine.guest.Guest

/** Translates the calls to one system service between the guest's view and what the system knows. */
internal fun interface ServiceTranslator {
    fun invoke(guest: Guest, call: ServiceCall): Any?

    /** Runs after every call, also after those from before the guest has booted. */
    fun finish(call: ServiceCall, result: Any?): Any? = result
}
