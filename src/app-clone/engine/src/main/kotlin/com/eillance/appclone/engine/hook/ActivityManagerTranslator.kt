package com.eillance.appclone.engine.hook

import android.app.ActivityManager
import android.app.Notification
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Process
import com.eillance.appclone.engine.guest.Envelope
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.guest.GuestReceivers
import com.eillance.appclone.engine.guest.GuestServices
import com.eillance.appclone.engine.guest.UriBridge
import com.eillance.appclone.engine.host.TrampolineActivity
import com.eillance.appclone.engine.host.TrampolineReceiver
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.reflect.write
import com.eillance.appclone.engine.stub.StubService

/** Services, broadcasts, pending intents and process information. */
internal object ActivityManagerTranslator : ServiceTranslator {
    private const val INTENT_SENDER_BROADCAST = 1
    private const val INTENT_SENDER_ACTIVITY = 2
    private const val INTENT_SENDER_SERVICE = 4
    private const val INTENT_SENDER_FOREGROUND_SERVICE = 5

    override fun invoke(guest: Guest, call: ServiceCall): Any? = when (call.name) {
        "startService" -> startService(guest, call)
        "stopService" -> stopService(guest, call)
        "stopServiceToken" -> stopServiceToken(guest, call)
        "setServiceForeground" -> setServiceForeground(guest, call)
        "getForegroundServiceType" -> call.nothing()
        "peekService" -> if (guest.resolveService(call.intent()) != null) null else IdentityTranslator.invoke(guest, call)
        "bindService", "bindIsolatedService", "bindServiceInstance" -> bindService(guest, call)
        "broadcastIntent", "broadcastIntentWithFeature" -> broadcast(guest, call)
        "registerReceiver", "registerReceiverWithFeature" -> registerReceiver(guest, call)
        "unregisterReceiver" -> {
            GuestReceivers.unregistered(call.arguments.single()!!)
            call.proceed()
        }
        "getIntentSender", "getIntentSenderWithFeature" -> intentSender(guest, call)
        "getContentProvider" -> contentProvider(guest, call)
        // The system knows none of them; they exist in this process only.
        "publishContentProviders" -> null
        "grantUriPermission", "revokeUriPermission", "checkUriPermission" -> {
            val index = call.indexOf(Uri::class.java)
            (call.arguments[index] as Uri?)?.let { call.arguments[index] = UriBridge.outward(guest, it) }
            IdentityTranslator.invoke(guest, call)
        }
        "getRunningAppProcesses" -> processes(guest, call)
        else -> if (call.name.startsWith("checkPermission")) PermissionTranslator.invoke(guest, call) else IdentityTranslator.invoke(guest, call)
    }

    /** Content providers are called directly, with the caller's identity in the arguments of each call. */
    override fun finish(call: ServiceCall, result: Any?): Any? {
        if (call.name != "getContentProvider" || result == null) return result
        result.read("provider")?.let { result.write("provider", ServiceProxy.wrap(it, IdentityTranslator)) }
        return result
    }

    private fun ServiceCall.intent(): Intent = arguments[indexOf(Intent::class.java)] as Intent

    private fun ServiceCall.replaceIntent(intent: Intent) {
        arguments[indexOf(Intent::class.java)] = intent
    }

    private fun startService(guest: Guest, call: ServiceCall): Any? {
        val intent = call.intent()
        val service = guest.resolveService(intent) ?: return if (guest.isSelfTargeted(intent)) null else IdentityTranslator.invoke(guest, call)
        call.replaceIntent(GuestServices.carrier(guest, intent, service.name))
        val started = IdentityTranslator.invoke(guest, call) as ComponentName?
        // Names such as "?" and "!" report why the system refused.
        return if (started?.packageName == guest.hostPackage) ComponentName(guest.packageName, service.name) else started
    }

    private fun stopService(guest: Guest, call: ServiceCall): Any? {
        val service = guest.resolveService(call.intent()) ?: return IdentityTranslator.invoke(guest, call)
        return if (GuestServices.stop(service.name, StubService.current)) 1 else 0
    }

    private fun stopServiceToken(guest: Guest, call: ServiceCall): Any? {
        val component = call.first<ComponentName>()
        if (component?.packageName != guest.packageName) return call.proceed()
        return GuestServices.stopSelf(component.className, call.arguments.last() as Int, StubService.current)
    }

    private fun setServiceForeground(guest: Guest, call: ServiceCall): Any? {
        if (call.first<ComponentName>()?.packageName != guest.packageName) return call.proceed()
        val stub = StubService.current ?: return null
        val (id, flags, requestedType) = call.arguments.filterIsInstance<Int>()
        val type = foregroundType(requestedType, guest.service(checkNotNull(call.first<ComponentName>()).className))
        val notification = call.first<Notification>()
        notification?.let { NotificationTranslator.adopt(guest, it) }
        GuestServices.setForeground(stub, id, notification, flags, type)
        return null
    }

    /**
     * Without a type from the guest the system would take the stub's, which are all there are, and ask for the
     * permissions of each.
     */
    private fun foregroundType(requested: Int, service: ServiceInfo?): Int = when {
        requested != ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST && requested != 0 -> requested
        service != null && service.foregroundServiceType != 0 -> service.foregroundServiceType
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        else -> 0
    }

    private fun bindService(guest: Guest, call: ServiceCall): Any? {
        val intent = call.intent()
        val service = guest.resolveService(intent)
        if (service != null) call.replaceIntent(GuestServices.carrier(guest, intent, service.name))
        else if (guest.isSelfTargeted(intent) || PackageManagerTranslator.isHidden(guest, intent.component?.packageName ?: intent.`package`)) return 0
        return IdentityTranslator.invoke(guest, call)
    }

    private fun broadcast(guest: Guest, call: ServiceCall): Any? {
        val intent = call.intent()
        if (guest.isSelfTargeted(intent)) {
            GuestReceivers.deliver(guest, intent)
            return call.nothing()
        }
        for (argument in call.arguments) {
            if (argument is Array<*> && argument.isArrayOf<String>()) {
                @Suppress("UNCHECKED_CAST")
                (argument as Array<String?>).let { names -> names.indices.forEach { names[it] = permission(guest, names[it]) } }
            }
        }
        return IdentityTranslator.invoke(guest, call)
    }

    private fun registerReceiver(guest: Guest, call: ServiceCall): Any? {
        val filterIndex = call.indexOf(IntentFilter::class.java)
        val receiver = call.arguments[filterIndex - 1]
        val filter = call.arguments[filterIndex] as IntentFilter?
        if (receiver != null && filter != null) GuestReceivers.registered(receiver, filter)
        call.arguments[filterIndex + 1] = permission(guest, call.arguments[filterIndex + 1] as String?)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Mandatory for the host's target SDK; older guests rely on the former default.
            val flags = call.arguments.last() as Int
            val explicit = Context.RECEIVER_EXPORTED or Context.RECEIVER_NOT_EXPORTED
            if (flags and explicit == 0) call.arguments[call.arguments.lastIndex] = flags or Context.RECEIVER_EXPORTED
        }
        return IdentityTranslator.invoke(guest, call)
    }

    private fun permission(guest: Guest, name: String?): String? =
        if (guest.ownsPermission(name)) "${guest.hostPackage}.permission.GUEST" else name

    /**
     * A pending intent outlives this process, so it cannot name a stub of this slot. It goes to the host, which starts
     * the profile in whichever slot it gets.
     */
    private fun intentSender(guest: Guest, call: ServiceCall): Any? {
        val intentsIndex = call.arguments.indexOfFirst { it is Array<*> && it.isArrayOf<Intent>() }
        val intent = (call.arguments.getOrNull(intentsIndex) as Array<*>?)?.lastOrNull() as Intent? ?: return IdentityTranslator.invoke(guest, call)
        val carrier = when (call.arguments[0]) {
            INTENT_SENDER_ACTIVITY -> guest.resolveActivity(intent)?.let { activity ->
                val inner = Intent(intent).setComponent(ComponentName(guest.packageName, activity.name))
                TrampolineActivity.intent(guest.host, Envelope(guest.profile.id, inner, Envelope.Action.ACTIVITY))
            } ?: UriBridge.outward(guest, intent)
            INTENT_SENDER_BROADCAST ->
                if (guest.isSelfTargeted(intent)) TrampolineReceiver.intent(guest.host, Envelope(guest.profile.id, intent, Envelope.Action.BROADCAST)) else null
            INTENT_SENDER_SERVICE, INTENT_SENDER_FOREGROUND_SERVICE -> guest.resolveService(intent)?.let { service ->
                val action = if (call.arguments[0] == INTENT_SENDER_SERVICE) Envelope.Action.SERVICE else Envelope.Action.FOREGROUND_SERVICE
                call.arguments[0] = INTENT_SENDER_BROADCAST
                val inner = Intent(intent).setComponent(ComponentName(guest.packageName, service.name))
                TrampolineReceiver.intent(guest.host, Envelope(guest.profile.id, inner, action))
            }
            else -> null
        }
        if (carrier != null) {
            call.arguments[intentsIndex] = arrayOf(carrier)
            val typesIndex = call.arguments.indexOfFirst { it is Array<*> && it.isArrayOf<String>() }
            if (typesIndex >= 0) call.arguments[typesIndex] = arrayOf(carrier.type)
        }
        return IdentityTranslator.invoke(guest, call)
    }

    /** The guest's own providers live in this process. For any it lacks the system would answer with the original's. */
    private fun contentProvider(guest: Guest, call: ServiceCall): Any? {
        val asksForOwn = call.arguments.any { it is String && it in guest.authorities }
        return if (asksForOwn) null else IdentityTranslator.invoke(guest, call)
    }

    @Suppress("UNCHECKED_CAST")
    private fun processes(guest: Guest, call: ServiceCall): Any? {
        val all = call.proceed() as List<ActivityManager.RunningAppProcessInfo>? ?: return null
        return all.filter { it.pid == Process.myPid() }.onEach {
            it.processName = guest.appInfo.processName
            it.pkgList = arrayOf(guest.packageName)
        }
    }
}
