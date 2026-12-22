package com.eillance.appclone.engine.stub

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Resources
import android.util.TypedValue

/**
 * Assigns a stub to every activity of an app. The system tells activities apart by component, for example to route
 * `onNewIntent` and `CLEAR_TOP`, so each gets a stub of its own until a kind runs out. The host and the guest compute
 * the same plan from the same installed package.
 */
class StubPlan(activities: List<ActivityInfo>, resources: Resources) {
    private val stubs: Map<String, Pair<StubKind, Int>> = activities
        .filter { it.targetActivity == null }
        .sortedBy { it.name }
        .groupBy { kindOf(it, resources) }
        .flatMap { (kind, members) -> members.mapIndexed { index, info -> info.name to (kind to index % kind.count) } }
        .toMap()

    fun stubFor(activity: ActivityInfo): Pair<StubKind, Int> = stubs[activity.targetActivity ?: activity.name] ?: (StubKind.Standard to 0)

    private fun kindOf(info: ActivityInfo, resources: Resources): StubKind = when (info.launchMode) {
        ActivityInfo.LAUNCH_SINGLE_TOP -> StubKind.SingleTop
        ActivityInfo.LAUNCH_SINGLE_TASK, ActivityInfo.LAUNCH_SINGLE_INSTANCE_PER_TASK -> StubKind.SingleTask
        ActivityInfo.LAUNCH_SINGLE_INSTANCE -> StubKind.SingleInstance
        else -> if (isTranslucent(info, resources)) StubKind.Translucent else StubKind.Standard
    }

    private fun isTranslucent(info: ActivityInfo, resources: Resources): Boolean {
        val theme = resources.newTheme().apply { applyStyle(info.themeResource, true) }
        val value = TypedValue()
        return intArrayOf(android.R.attr.windowIsTranslucent, android.R.attr.windowIsFloating).any { attribute ->
            theme.resolveAttribute(attribute, value, true) && value.data != 0
        }
    }

    companion object {
        @Throws(PackageManager.NameNotFoundException::class)
        fun of(context: Context, packageName: String): StubPlan {
            val packages = context.packageManager
            val flags = PackageManager.GET_ACTIVITIES or PackageManager.MATCH_DISABLED_COMPONENTS
            val info = packages.getPackageInfo(packageName, flags)
            return StubPlan(info.activities.orEmpty().toList(), packages.getResourcesForApplication(packageName))
        }
    }
}
