package com.eillance.appclone.engine.guest

import android.Manifest
import android.app.Activity
import android.app.ActivityManager.TaskDescription
import android.app.Application
import android.app.Instrumentation
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle

/** Adjusts the guest's application and activities between their creation and their first line of code. */
internal class GuestInstrumentation(private val guest: Guest) : Instrumentation() {

    override fun newApplication(loader: ClassLoader, className: String, context: Context): Application {
        HostIdentity.apply(context, guest.hostPackage)
        return super.newApplication(loader, className, context)
    }

    override fun callActivityOnCreate(activity: Activity, state: Bundle?) {
        prepare(activity)
        super.callActivityOnCreate(activity, state)
    }

    override fun callActivityOnCreate(activity: Activity, state: Bundle?, persistentState: PersistableBundle?) {
        prepare(activity)
        super.callActivityOnCreate(activity, state, persistentState)
    }

    private fun prepare(activity: Activity) {
        HostIdentity.apply(activity, guest.hostPackage)
        guest.configuration.follow(activity)
        if (activity.isTaskRoot) {
            activity.setTaskDescription(taskDescription())
            requestNotifications(activity)
        }
        // The system reads the orientation from the manifest, where it finds the stub's.
        val orientation = guest.activity(activity.componentName.className)?.screenOrientation
        if (orientation != null && orientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            activity.requestedOrientation = orientation
        }
    }

    /** Below target SDK 33 the system asks on behalf of the app, but it judges by the host's target. */
    private fun requestNotifications(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || guest.appInfo.targetSdkVersion >= Build.VERSION_CODES.TIRAMISU) return
        if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val asked = guest.host.getSharedPreferences("guests", Context.MODE_PRIVATE)
        if (asked.getBoolean(ASKED_NOTIFICATIONS, false)) return
        asked.edit().putBoolean(ASKED_NOTIFICATIONS, true).apply()
        activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
    }

    private fun taskDescription() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            TaskDescription.Builder().setLabel(guest.profile.name).build()
        } else {
            @Suppress("DEPRECATION")
            TaskDescription(guest.profile.name)
        }

    private companion object {
        const val ASKED_NOTIFICATIONS = "askedNotifications"
    }
}
