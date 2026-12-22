package com.eillance.appclone.engine.hook

import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/** A call from the guest to a system service. */
internal class ServiceCall(private val service: Any, val method: Method, val arguments: Array<Any?>) {
    val name: String get() = method.name

    /** The position of the first argument of [type], or -1. Signatures vary between releases, types rarely do. */
    fun indexOf(type: Class<*>): Int = method.parameterTypes.indexOfFirst { it == type }

    inline fun <reified T> first(): T? = arguments.firstOrNull { it is T } as T?

    fun proceed(): Any? = try {
        method.invoke(service, *arguments)
    } catch (e: InvocationTargetException) {
        throw e.targetException
    }

    /** The result of a call that is not made: zero, false or null. */
    fun nothing(): Any? = when (method.returnType) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        else -> null
    }
}
