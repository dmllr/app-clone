package com.eillance.appclone.engine.guest

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read

/**
 * Stubs declare that they handle every configuration change, because the system only sees the stub's declaration. This
 * recreates the guest's activities for the changes they did not declare themselves.
 */
internal class ConfigurationRelay private constructor(private var current: Configuration) :
    ComponentCallbacks, Application.ActivityLifecycleCallbacks {

    private val activities = LinkedHashSet<Activity>()

    override fun onConfigurationChanged(newConfig: Configuration) {
        val changes = current.updateFrom(newConfig)
        for (activity in activities.toList()) {
            val info = activity.read("mActivityInfo") as ActivityInfo
            val handled = info.call("getRealConfigChanged") as Int
            if (changes and RELEVANT and handled.inv() != 0 && !activity.isFinishing) activity.recreate()
        }
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) {
        activities += activity
    }

    override fun onActivityDestroyed(activity: Activity) {
        activities -= activity
    }

    @Deprecated("Deprecated in Java")
    override fun onLowMemory() = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit

    companion object {
        private const val RELEVANT = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or
            ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or ActivityInfo.CONFIG_UI_MODE or ActivityInfo.CONFIG_LOCALE or
            ActivityInfo.CONFIG_LAYOUT_DIRECTION or ActivityInfo.CONFIG_DENSITY or ActivityInfo.CONFIG_FONT_SCALE

        fun follow(application: Application) {
            val relay = ConfigurationRelay(Configuration(application.resources.configuration))
            application.registerActivityLifecycleCallbacks(relay)
            application.registerComponentCallbacks(relay)
        }
    }
}
