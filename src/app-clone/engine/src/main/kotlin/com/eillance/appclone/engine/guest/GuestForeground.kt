package com.eillance.appclone.engine.guest

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build
import com.eillance.appclone.engine.stub.StubNames

/**
 * Puts the slot's stub service in the foreground for the guest's services. A service whose type the host does not declare
 * runs on in the background, and its notification becomes an ordinary one.
 */
internal object GuestForeground {
    private class Shown(val stub: Service, val id: Int, val notification: Notification, val type: Int)

    private var shown: Shown? = null

    /** The ids of ordinary notifications, by the class name of the service they belong to. */
    private val ordinary = HashMap<String, Int>()

    /** Whether the system still waits for the stub to enter the foreground. It ends the process of a service that does not. */
    private var isPromised = false

    /** Runs [start], which starts the stub with the promise to enter the foreground. */
    fun <T> promise(start: () -> T): T {
        synchronized(this) { isPromised = true }
        try {
            return start()
        } catch (e: RuntimeException) {
            synchronized(this) { isPromised = false }
            throw e
        }
    }

    @Synchronized
    fun enter(guest: Guest, stub: Service, className: String, id: Int, notification: Notification, flags: Int, requestedType: Int) {
        val declaredByGuest = guest.service(className)?.foregroundServiceType ?: 0
        val type = ForegroundTypes.choose(requestedType, declaredByGuest, hostTypes(guest), Build.VERSION.SDK_INT)
        if (type == null) {
            if (isPromised) keepPromise(stub, id, notification)
            notifications(guest).notify(id, notification)
            ordinary[className] = id
        } else {
            GuestServices.setForeground(stub, id, notification, flags, type)
            shown = Shown(stub, id, notification, type)
        }
        isPromised = false
    }

    @Synchronized
    fun leave(guest: Guest, stub: Service, className: String, id: Int, flags: Int) {
        val ordinaryId = ordinary.remove(className)
        if (ordinaryId == null) {
            GuestServices.setForeground(stub, id, null, flags, 0)
            shown = null
        } else if (flags and Service.STOP_FOREGROUND_REMOVE != 0) {
            notifications(guest).cancel(ordinaryId)
        }
    }

    /** The system removes the notification of a foreground service that ends; it does not know the ordinary ones. */
    @Synchronized
    fun destroyed(guest: Guest, className: String) {
        ordinary.remove(className)?.let(notifications(guest)::cancel)
    }

    /**
     * Enters the foreground as a short service, a type without a permission, and leaves it at once. If the stub is there
     * already for another service of the guest, it stays as it is.
     */
    private fun keepPromise(stub: Service, id: Int, notification: Notification) {
        val current = shown?.takeIf { it.stub === stub }
        if (current != null) {
            GuestServices.setForeground(stub, current.id, current.notification, 0, current.type)
        } else {
            GuestServices.setForeground(stub, id, notification, 0, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
            GuestServices.setForeground(stub, 0, null, Service.STOP_FOREGROUND_REMOVE, 0)
        }
    }

    private fun hostTypes(guest: Guest): Int =
        guest.host.packageManager.getServiceInfo(StubNames.service(guest.host, guest.slot), 0).foregroundServiceType

    private fun notifications(guest: Guest) = guest.application.getSystemService(NotificationManager::class.java)
}
