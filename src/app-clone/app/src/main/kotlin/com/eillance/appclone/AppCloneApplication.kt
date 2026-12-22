package com.eillance.appclone

import android.app.Application
import android.content.Context
import com.eillance.appclone.engine.guest.GuestRuntime
import com.eillance.appclone.engine.stub.StubNames

/** Runs in the main process and in every slot, where it makes way for a guest before anything else happens. */
class AppCloneApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        StubNames.slotOfProcess(getProcessName())?.let { GuestRuntime.attach(this, it) }
    }
}
