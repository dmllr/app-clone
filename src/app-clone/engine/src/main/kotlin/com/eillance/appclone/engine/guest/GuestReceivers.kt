package com.eillance.appclone.engine.guest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.eillance.appclone.apk.ApkFormatException
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Broadcasts inside a guest. What a guest sends to its own package is delivered in this process and never reaches the
 * system, which could only hand it to the original app or to other profiles.
 */
internal object GuestReceivers {
    private const val TAG = "GuestReceivers"

    private class Registration(val receiver: Any, val filter: IntentFilter)

    private class Declared(val className: String, val filters: List<IntentFilter>)

    private val registrations = CopyOnWriteArrayList<Registration>()
    private var declared = emptyList<Declared>()
    private val main = Handler(Looper.getMainLooper())

    /** Manifest receivers listen for as long as the process lives; the system does not start it for them. */
    fun start(guest: Guest) {
        val filters = try {
            GuestManifest.receiverFilters(guest.appInfo.sourceDir, guest.packageName)
        } catch (e: IOException) {
            Log.w(TAG, "No manifest receivers for ${guest.packageName}", e)
            emptyMap()
        } catch (e: ApkFormatException) {
            Log.w(TAG, "No manifest receivers for ${guest.packageName}", e)
            emptyMap()
        }
        val receivers = guest.packageInfo.receivers.orEmpty().filter { it.enabled }
        declared = receivers.map { Declared(it.name, filters[it.name].orEmpty()) }
        for (info in receivers.filter { it.exported }) {
            for (filter in filters[info.name].orEmpty()) listen(guest, info.name, info.permission, filter)
        }
    }

    private fun listen(guest: Guest, className: String, permission: String?, filter: IntentFilter) {
        val forwarder = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = receive(guest, className, intent, goAsync())
        }
        // Through the host: registered by the guest, the filter would show up among its own registrations.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            guest.host.registerReceiver(forwarder, filter, permission, main, Context.RECEIVER_EXPORTED)
        } else {
            guest.host.registerReceiver(forwarder, filter, permission, main)
        }
    }

    /** Records what the guest registers with the system. [receiver] is its `IIntentReceiver`. */
    fun registered(receiver: Any, filter: IntentFilter) {
        registrations += Registration(receiver, IntentFilter(filter))
    }

    fun unregistered(receiver: Any) {
        registrations.removeAll { it.receiver === receiver }
    }

    /** Delivers a broadcast the guest sent to itself. */
    fun deliver(guest: Guest, intent: Intent) {
        val component = intent.component
        if (component != null) {
            main.post { receive(guest, component.className, Intent(intent), pendingResult()) }
            return
        }
        val matching = { filter: IntentFilter -> filter.match(guest.application.contentResolver, intent, true, TAG) >= 0 }
        registrations.filter { matching(it.filter) }.distinctBy { System.identityHashCode(it.receiver) }.forEach { registration ->
            registration.receiver.call(
                "performReceive", Intent(intent), 0, null as String?, null as Bundle?, false, false, GuestRuntime.userId,
            )
        }
        declared.filter { receiver -> receiver.filters.any(matching) }.forEach { receiver ->
            main.post { receive(guest, receiver.className, Intent(intent), pendingResult()) }
        }
    }

    private fun receive(guest: Guest, className: String, intent: Intent, result: BroadcastReceiver.PendingResult?) {
        intent.setExtrasClassLoader(guest.application.classLoader)
        val factory = guest.loadedApk.call("getAppFactory") as android.app.AppComponentFactory
        val receiver = factory.instantiateReceiver(guest.application.classLoader, className, intent)
        receiver.call("setPendingResult", result)
        receiver.onReceive(guest.application.baseContext, intent)
        // Null once the receiver has taken it over with goAsync().
        (receiver.call("getPendingResult") as BroadcastReceiver.PendingResult?)?.finish()
    }

    /** A result that belongs to no broadcast of the system: finishing it does nothing. */
    private fun pendingResult(): BroadcastReceiver.PendingResult {
        val constructor = Reflection.constructors(BroadcastReceiver.PendingResult::class.java).first()
        var ints = 0
        val arguments = constructor.parameterTypes.map<Class<*>, Any?> { type ->
            when (type) {
                Int::class.javaPrimitiveType -> if (ints++ == 1) TYPE_UNREGISTERED else 0
                Boolean::class.javaPrimitiveType -> false
                IBinder::class.java, String::class.java, Bundle::class.java -> null
                else -> error("Unknown parameter ${type.name} of PendingResult")
            }
        }
        return constructor.newInstance(*arguments.toTypedArray()) as BroadcastReceiver.PendingResult
    }

    private const val TYPE_UNREGISTERED = 2
}
