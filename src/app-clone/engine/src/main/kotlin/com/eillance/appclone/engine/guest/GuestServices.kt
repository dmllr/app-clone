package com.eillance.appclone.engine.guest

import android.app.AppComponentFactory
import android.app.Notification
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.util.Log
import com.eillance.appclone.engine.hook.ServiceHooks
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.stub.StubNames
import com.eillance.appclone.engine.stub.StubService

/**
 * Runs a guest's services inside the slot's one stub service. The system starts and binds the stub; which guest service
 * is meant travels in the intent. Services live as long as the process does and are not restarted without it.
 */
internal object GuestServices {
    private const val TAG = "GuestServices"

    private class Running(val service: Service, val token: IBinder) {
        var started = false
        var lastStartId = 0
        val bindings = HashMap<Intent.FilterComparison, IBinder?>()
    }

    private val running = LinkedHashMap<String, Running>()

    fun carrier(guest: Guest, intent: Intent, className: String): Intent {
        val inner = Intent(intent).setComponent(ComponentName(guest.packageName, className))
        return Envelope(guest.profile.id, inner, Envelope.Action.SERVICE).seal(Intent().setComponent(StubNames.service(guest.host, guest.slot)))
    }

    fun onStartCommand(guest: Guest, intent: Intent, flags: Int): Int {
        val service = obtain(guest, intent) ?: return Service.START_NOT_STICKY
        service.started = true
        service.lastStartId++
        service.service.onStartCommand(intent, flags, service.lastStartId)
        return Service.START_NOT_STICKY
    }

    fun onBind(guest: Guest, intent: Intent): IBinder? {
        val service = obtain(guest, intent) ?: return null
        return service.bindings.getOrPut(Intent.FilterComparison(intent)) { service.service.onBind(intent) }
    }

    fun onUnbind(intent: Intent, stub: StubService) {
        val className = intent.component?.className ?: return
        val service = running[className] ?: return
        if (service.bindings.containsKey(Intent.FilterComparison(intent))) {
            service.bindings.remove(Intent.FilterComparison(intent))
            service.service.onUnbind(intent)
        }
        destroyIfUnused(className, service, stub)
    }

    /** The guest called `stopService`. */
    fun stop(className: String, stub: StubService?): Boolean {
        val service = running[className]?.takeIf { it.started } ?: return false
        service.started = false
        GuestRuntime.onMainThread { destroyIfUnused(className, service, stub) }
        return true
    }

    /** The guest service [className] called `stopSelf`; a [startId] that is not the latest does not stop it. */
    fun stopSelf(className: String, startId: Int, stub: StubService?): Boolean {
        val service = running[className] ?: return false
        if (startId >= 0 && startId != service.lastStartId) return false
        service.started = false
        // Posted, because the service may still be inside its own onStartCommand.
        android.os.Handler(android.os.Looper.getMainLooper()).post { destroyIfUnused(className, service, stub) }
        return true
    }

    fun setForeground(stub: Service, id: Int, notification: Notification?, flags: Int, type: Int) {
        val component = ComponentName(stub, stub.read("mClassName") as String)
        ServiceHooks.activityManager.call("setServiceForeground", component, stub.read("mToken"), id, notification, flags, type)
    }

    private fun destroyIfUnused(className: String, service: Running, stub: StubService?) {
        if (service.started || service.bindings.isNotEmpty() || running[className] !== service) return
        running.remove(className)
        service.service.onDestroy()
        GuestRuntime.guest?.let { GuestForeground.destroyed(it, className) }
        if (running.values.none { it.started }) stub?.stopIfIdle()
    }

    private fun obtain(guest: Guest, intent: Intent): Running? {
        val className = intent.component?.className ?: return null
        intent.setExtrasClassLoader(guest.application.classLoader)
        return running[className] ?: create(guest, className, intent)?.also { running[className] = it }
    }

    private fun create(guest: Guest, className: String, intent: Intent): Running? {
        if (guest.service(className) == null) {
            Log.w(TAG, "$className is no service of ${guest.packageName}")
            return null
        }
        val token = Binder()
        return Running(instantiate(guest, className, intent, token), token)
    }

    /** Creates a guest service the way `ActivityThread.handleCreateService` does. */
    fun instantiate(guest: Guest, className: String, intent: Intent?, token: IBinder): Service {
        val factory = guest.loadedApk.call("getAppFactory") as AppComponentFactory
        val service = factory.instantiateService(guest.application.classLoader, className, intent)
        val contextType = Reflection.type("android.app.ContextImpl")
        val context = Reflection.invoke(contextType, null, "createAppContext", GuestRuntime.activityThread, guest.loadedApk)
            as android.content.Context
        HostIdentity.apply(context, guest.hostPackage)
        context.call("setOuterContext", service)
        service.call("attach", context, GuestRuntime.activityThread, className, token, guest.application, ServiceHooks.activityManagerProxy)
        service.onCreate()
        return service
    }
}
