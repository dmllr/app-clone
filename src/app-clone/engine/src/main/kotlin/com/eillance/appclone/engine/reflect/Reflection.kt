package com.eillance.appclone.engine.reflect

import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/** Access to framework internals by name. Fails with the member's name when a release has moved it. */
internal object Reflection {
    private val fields = ConcurrentHashMap<Pair<Class<*>, String>, Field>()
    private val methods = ConcurrentHashMap<Pair<Class<*>, String>, List<Method>>()

    fun type(name: String): Class<*> = Class.forName(name)

    fun fieldOrNull(owner: Class<*>, name: String): Field? =
        fields[owner to name] ?: generateSequence<Class<*>>(owner) { it.superclass }
            .firstNotNullOfOrNull { type -> type.declaredFields.firstOrNull { it.name == name } }
            ?.also {
                it.isAccessible = true
                fields[owner to name] = it
            }

    fun field(owner: Class<*>, name: String): Field =
        fieldOrNull(owner, name) ?: throw NoSuchFieldException("${owner.name}.$name")

    fun methods(owner: Class<*>, name: String): List<Method> = methods.getOrPut(owner to name) {
        generateSequence<Class<*>>(owner) { it.superclass }
            .flatMap { type -> type.declaredMethods.filter { it.name == name } }
            .onEach { it.isAccessible = true }
            .toList()
    }

    /** Finds a method whose parameter types accept [arguments]. */
    fun invoke(owner: Class<*>, target: Any?, name: String, vararg arguments: Any?): Any? {
        val method = methods(owner, name).firstOrNull { accepts(it.parameterTypes, arguments) }
            ?: throw NoSuchMethodException("${owner.name}.$name(${arguments.joinToString { it?.javaClass?.name ?: "null" }})")
        return try {
            method.invoke(target, *arguments)
        } catch (e: InvocationTargetException) {
            throw e.targetException
        }
    }

    fun constructors(type: Class<*>): List<Constructor<*>> =
        type.declaredConstructors.onEach { it.isAccessible = true }.sortedBy { it.parameterCount }

    private fun accepts(types: Array<Class<*>>, arguments: Array<out Any?>): Boolean =
        types.size == arguments.size && types.indices.all { index ->
            val argument = arguments[index]
            if (argument == null) !types[index].isPrimitive else types[index].kotlin.javaObjectType.isInstance(argument)
        }
}

internal fun Any.read(name: String): Any? = Reflection.field(javaClass, name).get(this)

internal fun Any.write(name: String, value: Any?) = Reflection.field(javaClass, name).set(this, value)

/** Writes a field only some releases have. */
internal fun Any.writeIfPresent(name: String, value: Any?) {
    Reflection.fieldOrNull(javaClass, name)?.set(this, value)
}

internal fun Any.call(name: String, vararg arguments: Any?): Any? = Reflection.invoke(javaClass, this, name, *arguments)
