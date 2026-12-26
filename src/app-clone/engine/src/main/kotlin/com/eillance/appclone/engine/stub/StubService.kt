package com.eillance.appclone.engine.stub

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.eillance.appclone.engine.guest.Envelope
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.guest.GuestRuntime
import com.eillance.appclone.engine.guest.GuestServices

/** The service the system knows; it hosts all services of the slot's guest. */
class StubService : Service() {
    private var lastStartId = 0

    override fun onCreate() {
        super.onCreate()
        current = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val (guest, inner) = open(intent) ?: return START_NOT_STICKY.also { stopSelf(startId) }
        return GuestServices.onStartCommand(guest, inner, flags)
    }

    override fun onBind(intent: Intent): IBinder? = open(intent)?.let { (guest, inner) -> GuestServices.onBind(guest, inner) }

    override fun onUnbind(intent: Intent): Boolean {
        Envelope.open(intent)?.let { GuestServices.onUnbind(it.intent, this) }
        return false
    }

    override fun onDestroy() {
        current = null
        super.onDestroy()
    }

    /** Stops unless another start is on its way: the system ends the process if a service stops that has yet to enter the foreground. */
    fun stopIfIdle() = stopSelf(lastStartId)

    private fun open(intent: Intent?): Pair<Guest, Intent>? {
        val envelope = Envelope.open(intent) ?: return null
        if (!GuestRuntime.ensure(envelope.profileId)) return null
        return GuestRuntime.guest?.let { it to envelope.intent }
    }

    companion object {
        /** The instance of this process, if the system has started one. */
        @Volatile
        var current: StubService? = null
            private set
    }
}
