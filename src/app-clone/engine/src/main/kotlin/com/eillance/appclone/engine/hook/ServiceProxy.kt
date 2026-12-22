package com.eillance.appclone.engine.hook

import android.os.IBinder
import android.os.IInterface
import com.eillance.appclone.engine.guest.GuestRuntime
import com.eillance.appclone.engine.reflect.Reflection
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

/** Puts a [ServiceTranslator] between the framework's client code and a system service. */
internal object ServiceProxy {

    /** Wraps an AIDL interface. Until a guest has booted, calls pass unchanged. */
    fun wrap(service: Any, translator: ServiceTranslator): Any {
        val interfaces = generateSequence<Class<*>>(service.javaClass) { it.superclass }.flatMap { it.interfaces.asSequence() }.distinct()
        return Proxy.newProxyInstance(service.javaClass.classLoader ?: javaClass.classLoader, interfaces.toList().toTypedArray()) { _, method, arguments ->
            val call = ServiceCall(service, method, arguments ?: emptyArray())
            val guest = GuestRuntime.guest
            when {
                method.declaringClass == Any::class.java || method.name == "asBinder" -> call.proceed()
                else -> translator.finish(call, if (guest == null) call.proceed() else translator.invoke(guest, call))
            }
        }
    }

    /**
     * Wraps the binder of a service. The generated `asInterface` asks a binder for a local implementation first, and
     * gets the wrapped interface.
     */
    fun wrap(binder: IBinder, translator: ServiceTranslator): IBinder {
        val local by lazy(LazyThreadSafetyMode.PUBLICATION) { interfaceOf(binder)?.let { wrap(it, translator) as IInterface } }
        return Proxy.newProxyInstance(javaClass.classLoader, arrayOf(IBinder::class.java)) { _, method, arguments ->
            if (method.name == "queryLocalInterface") {
                local
            } else {
                try {
                    method.invoke(binder, *(arguments ?: emptyArray()))
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
            }
        } as IBinder
    }

    /** Null for services that are not implemented with AIDL for Java, which then stay unwrapped. */
    private fun interfaceOf(binder: IBinder): Any? {
        val descriptor = binder.interfaceDescriptor?.takeIf { it.isNotEmpty() } ?: return null
        val stub = try {
            Class.forName("$descriptor\$Stub")
        } catch (_: ClassNotFoundException) {
            return null
        }
        return Reflection.invoke(stub, null, "asInterface", binder)
    }
}
