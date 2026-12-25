package com.eillance.appclone.probe

import android.app.Activity
import android.os.Build
import android.view.WindowInsets
import kotlin.math.abs

/**
 * Compares the sizes in the resources of an activity and of its process with its window. Before target 35 a configuration
 * leaves out the system bars, and the display metrics the navigation bar; since then both have the size of the window.
 */
object ScreenSize {
    fun verdict(activity: Activity): String {
        val metrics = activity.windowManager.currentWindowMetrics
        val isWhole = Build.VERSION.SDK_INT >= 35 && activity.applicationInfo.targetSdkVersion >= 35
        fun size(types: Int): Pair<Int, Int> {
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(types or WindowInsets.Type.displayCutout())
            val (width, height) = metrics.bounds.run { width() to height() }
            return if (isWhole) width to height else width - insets.left - insets.right to height - insets.top - insets.bottom
        }
        val (configured, displayed) = size(WindowInsets.Type.systemBars()) to size(WindowInsets.Type.navigationBars())
        val wrong = listOf("activity" to activity, "process" to activity.applicationContext).mapNotNull { (name, context) ->
            val display = context.resources.displayMetrics
            // Releases differ in how they round to whole dp.
            fun isRounded(dp: Int, pixels: Int) = abs(dp - pixels / display.density) < 1
            val isRight = context.resources.configuration.run {
                isRounded(screenWidthDp, configured.first) && isRounded(screenHeightDp, configured.second) &&
                    display.widthPixels == displayed.first && display.heightPixels == displayed.second
            }
            if (isRight) null else context.resources.configuration.run { "$name has ${screenWidthDp}x$screenHeightDp dp, ${display.widthPixels}x${display.heightPixels}" }
        }
        val expected = "$configured in dp, $displayed"
        return if (wrong.isEmpty()) "OK $expected" else "$wrong instead of $expected"
    }
}
