package com.eillance.appclone.engine.guest

import com.eillance.appclone.engine.reflect.Reflection
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

/**
 * The framework switches behaviours on by target SDK, and decided for this process when it was started, by the host's.
 * This decides those that take effect inside the process by the guest's target, as if it were installed. Rules that the
 * system server applies follow the host; [GuestScreen] corrects one of them.
 */
internal object CompatChanges {
    /** Change id to the first target SDK it applies to. A release asks only for the changes it knows. */
    private val changes = mapOf(
        // PendingIntent: FLAG_MUTABLE or FLAG_IMMUTABLE must be given.
        160794467L to 31,
        // PhoneWindow: ENFORCE_EDGE_TO_EDGE and DISABLE_OPT_OUT_EDGE_TO_EDGE.
        309578419L to 35,
        377864165L to 36,
        // TextView and Paint: USE_BOUNDS_FOR_WIDTH, LINE_HEIGHT_FOR_LOCALE, DEPRECATE_UI_FONT and DEPRECATE_UI_FONT_ENFORCE.
        63938206L to 35,
        303326708L to 35,
        279646685L to 35,
        349519475L to 36,
        // Java library: ENABLE_STRICT_FORMATTER_VALIDATION, DO_NOT_CLONE_IN_ARRAYS_AS_LIST and STREAM_INT_DIFFERS_FROM_NEXT_INT.
        270674727L to 35,
        202956589L to 35,
        308103782L to 35,
    )

    fun follow(targetSdk: Int) {
        val compatibility = Reflection.type("android.compat.Compatibility")
        val delegateType = Reflection.type("android.compat.Compatibility\$BehaviorChangeDelegate")
        val original = Reflection.field(compatibility, "sCallbacks").get(null)
        val delegate = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(delegateType)) { _, method, arguments ->
            val firstTarget = if (method.name == "isChangeEnabled") changes[arguments?.firstOrNull()] else null
            if (firstTarget != null) {
                targetSdk >= firstTarget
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
