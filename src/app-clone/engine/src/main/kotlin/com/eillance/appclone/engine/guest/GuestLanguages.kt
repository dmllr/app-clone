package com.eillance.appclone.engine.guest

import android.annotation.TargetApi
import android.app.Activity
import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import android.view.Display
import com.eillance.appclone.engine.ProfileStore
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.reflect.write
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

/**
 * The languages a guest chose for itself. The system would take them for the host's, and so for those of every profile.
 * They stay in the profile instead, and lead the languages of each configuration that reaches the process.
 */
internal class GuestLanguages(private val host: Context, private val profileId: Int) {
    private val store = ProfileStore(host)

    /** Empty while the guest follows the system. */
    @Volatile
    var chosen: LocaleList = store.languages(profileId)
        private set

    /** Applies an earlier choice, before the guest's first code runs. */
    fun start() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        translateProcessCallbacks()
        if (!chosen.isEmpty) applyToProcess()
    }

    /** Until now the host's translations decided which of the languages is the default. */
    fun adopt(application: Application) {
        if (!chosen.isEmpty) controller().call("updateLocaleListFromAppContext", application)
    }

    fun choose(languages: LocaleList) {
        if (languages == chosen) return
        store.saveLanguages(profileId, languages)
        chosen = languages
        Handler(Looper.getMainLooper()).post(::apply)
    }

    private fun apply() {
        applyToProcess()
        applyToActivities()
    }

    /** Changes a [configuration] from the system. One without languages leaves them to another, and stays as it is. */
    fun translate(configuration: Configuration) {
        if (!configuration.locales.isEmpty && !isTranslated(configuration)) configuration.setLocales(current())
    }

    /**
     * The system's calls leave the latest configuration where the main thread may take it up before the message that
     * brings it, and that message then counts as old. So this runs before every message: it translates what waits
     * there, and corrects what the framework took between two runs.
     */
    fun keep() {
        if (chosen.isEmpty) return
        (controller().read("mPendingConfiguration") as Configuration?)?.let(::translate)
        if (!isTranslated(processConfiguration())) apply()
    }

    private fun isTranslated(configuration: Configuration): Boolean =
        configuration.locales.size() >= chosen.size() && (0 until chosen.size()).all { configuration.locales[it] == chosen[it] }

    /**
     * The guest's languages in order of preference, followed by those it would have without a choice, like the system
     * does for an app. A configuration does not tell the latter, because it may have been translated before.
     */
    @TargetApi(Build.VERSION_CODES.TIRAMISU)
    private fun current(): LocaleList {
        val manager = host.getSystemService(LocaleManager::class.java)
        val all = listOf(chosen, manager.applicationLocales, manager.systemLocales)
        return LocaleList(*all.flatMap { list -> (0 until list.size()).map(list::get) }.distinct().toTypedArray())
    }

    private fun applyToProcess() {
        controller().call("handleConfigurationChanged", update(processConfiguration()), null)
    }

    private fun applyToActivities() {
        val thread = GuestRuntime.activityThread
        val change = Reflection.methods(thread.javaClass, "handleActivityConfigurationChanged").maxBy { it.parameterCount }
        for (record in (thread.read("mActivities") as Map<*, *>).values.filterNotNull()) {
            if (record.read("activity") == null) continue
            // Android 14 added the flag, which forces a report to the activity, and Android 15 the window's state.
            val arguments = change.parameterTypes.map { type ->
                when {
                    type.isInstance(record) -> record
                    type == Configuration::class.java -> update(record.read("overrideConfig") as Configuration? ?: Configuration())
                    type == Int::class.javaPrimitiveType -> Display.INVALID_DISPLAY
                    type == Boolean::class.javaPrimitiveType -> false
                    else -> record.read("mActivityWindowInfo")
                }
            }
            try {
                change.invoke(thread, *arguments.toTypedArray())
            } catch (e: InvocationTargetException) {
                throw e.targetException
            }
        }
    }

    /** A copy with the current languages. Without a sequence number, the framework never takes it for an old one. */
    private fun update(configuration: Configuration) = Configuration(configuration).apply {
        if (!locales.isEmpty) setLocales(current())
        write("seq", 0)
    }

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
