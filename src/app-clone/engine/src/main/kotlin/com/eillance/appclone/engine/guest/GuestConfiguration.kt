package com.eillance.appclone.engine.guest

import android.app.Activity
import android.app.Application
import android.content.res.Configuration
import android.os.Build
import android.view.Display
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.reflect.write
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

/**
 * Translates every configuration that reaches the process: the system makes them for the host, but languages and the size
 * of the screen depend on the guest.
 */
internal class GuestConfiguration(private val languages: GuestLanguages, private val screen: GuestScreen) {

    /** Runs before the guest's first code. */
    fun start() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        languages.onChoice = { apply(languages::renew) }
        translateProcessCallbacks()
        if (isNeeded) applyToProcess(::translate)
    }

    /** Until now the host's translations decided which of the languages is the default. */
    fun adopt(application: Application) {
        if (!languages.chosen.isEmpty) controller().call("updateLocaleListFromAppContext", application)
    }

    fun translate(configuration: Configuration) {
        languages.translate(configuration)
        screen.translate(configuration)
    }

    /**
     * The system's calls leave the latest configuration where the main thread may take it up before the message that
     * brings it, and that message then counts as old. So this runs before every message: it translates what waits
     * there, and corrects what the framework took between two runs.
     */
    fun keep() {
        if (!isNeeded) return
        (controller().read("mPendingConfiguration") as Configuration?)?.let(::translate)
        val current = processConfiguration()
        if (!languages.isTranslated(current) || !screen.isTranslated(current)) apply(::translate)
    }

    private val isNeeded get() = !languages.chosen.isEmpty || screen.isActive

    private fun apply(change: (Configuration) -> Unit) {
        applyToProcess(change)
        applyToActivities(change)
    }

    private fun applyToProcess(change: (Configuration) -> Unit) {
        controller().call("handleConfigurationChanged", copy(processConfiguration(), change), null)
    }

    private fun applyToActivities(change: (Configuration) -> Unit) {
        val thread = GuestRuntime.activityThread
        val report = Reflection.methods(thread.javaClass, "handleActivityConfigurationChanged").maxBy { it.parameterCount }
        for (record in (thread.read("mActivities") as Map<*, *>).values.filterNotNull()) {
            if (record.read("activity") == null) continue
            // Android 14 added the flag, which forces a report to the activity, and Android 15 the window's state.
            val arguments = report.parameterTypes.map { type ->
                when {
                    type.isInstance(record) -> record
                    type == Configuration::class.java -> copy(record.read("overrideConfig") as Configuration? ?: Configuration(), change)
                    type == Int::class.javaPrimitiveType -> Display.INVALID_DISPLAY
                    type == Boolean::class.javaPrimitiveType -> false
                    else -> record.read("mActivityWindowInfo")
                }
            }
            try {
                report.invoke(thread, *arguments.toTypedArray())
            } catch (e: InvocationTargetException) {
                throw e.targetException
            }
        }
    }

    /** Without a sequence number, the framework never takes the copy for an old one. */
    private fun copy(configuration: Configuration, change: (Configuration) -> Unit) =
        Configuration(configuration).also(change).apply { write("seq", 0) }

    /**
     * Windows hand configurations of their own to the process and to their activity, which can overtake those from the
     * activity manager.
     */
    private fun translateProcessCallbacks() {
        val type = Reflection.type("android.view.ViewRootImpl\$ConfigChangedCallback")

        @Suppress("UNCHECKED_CAST")
        val callbacks = Reflection.field(Reflection.type("android.view.ViewRootImpl"), "sConfigCallbacks").get(null) as MutableList<Any>
        synchronized(callbacks) { callbacks.replaceAll { translating(type, it) } }
    }

    /** The same for [activity], before it shows its window. */
    fun follow(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val callback = activity.window.read("mActivityConfigCallback") ?: return
        activity.window.write("mActivityConfigCallback", translating(Reflection.type("android.view.ViewRootImpl\$ActivityConfigCallback"), callback))
    }

    /** Passes on translated copies: the window keeps the original, which it compares with the next one. */
    private fun translating(type: Class<*>, callback: Any): Any =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, arguments ->
            val translated = arguments.orEmpty().map { if (it is Configuration) Configuration(it).also(::translate) else it }
            try {
                method.invoke(callback, *translated.toTypedArray())
            } catch (e: InvocationTargetException) {
                throw e.targetException
            }
        }

    private fun controller(): Any = checkNotNull(GuestRuntime.activityThread.read("mConfigurationController"))

    private fun processConfiguration(): Configuration {
        val resources = checkNotNull(Reflection.invoke(Reflection.type("android.app.ResourcesManager"), null, "getInstance"))
        return resources.call("getConfiguration") as Configuration
    }
}
