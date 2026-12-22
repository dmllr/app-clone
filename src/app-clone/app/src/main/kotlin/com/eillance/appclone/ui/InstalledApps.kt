package com.eillance.appclone.ui

import android.content.Intent
import android.content.pm.PackageManager

/** Apps that can be cloned: everything with an icon in the app drawer, except this app and what it installed. */
class InstalledApps(private val packages: PackageManager, private val ownPackage: String) {
    fun all(excluded: Set<String>): List<InstalledApp> {
        val launchers = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packages.queryIntentActivities(launchers, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in excluded && it.packageName != ownPackage && !it.packageName.startsWith("$ownPackage.launcher.") }
            .map { InstalledApp(it.packageName, it.loadLabel(packages).toString()) }
            .sortedBy { it.label.lowercase() }
    }
}
