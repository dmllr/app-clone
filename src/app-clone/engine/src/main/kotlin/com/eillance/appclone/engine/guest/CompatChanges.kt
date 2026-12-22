package com.eillance.appclone.engine.guest

import com.eillance.appclone.engine.reflect.Reflection
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

/**
 * The framework switches behaviours on by target SDK, and decided for this process when it was started, by the host's.
 * This switches off those that a guest with an older target does not expect.
 */
internal object CompatChanges {
    /** Change id to the first target SDK it applies to. */
    private val changes = mapOf(
        // PendingIntent: FLAG_MUTABLE or FLAG_IMMUTABLE must be given.
        160794467L to 31,
    )

    fun relax(targetSdk: Int) {
        val disabled = changes.filterValues { it > targetSdk }.keys
        if (disabled.isEmpty()) return
        val compatibility = Reflection.type("android.compat.Compatibility")
        val delegateType = Reflection.type("android.compat.Compatibility\$BehaviorChangeDelegate")
        val original = Reflection.field(compatibility, "sCallbacks").get(null)
        val delegate = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(delegateType)) { _, method, arguments ->
            if (method.name == "isChangeEnabled" && arguments?.firstOrNull() in disabled) {
                false
            } else {
                try {
                    method.invoke(original, *(arguments ?: emptyArray()))
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
            }
        }
        Reflection.invoke(compatibility, null, "setBehaviorChangeDelegate", delegate)
    }
}
