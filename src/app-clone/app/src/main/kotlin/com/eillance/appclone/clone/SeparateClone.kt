package com.eillance.appclone.clone

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import com.eillance.appclone.apk.Badge

/** A clone that is installed as an app of its own. */
data class SeparateClone(
    val packageName: String,
    val sourcePackage: String,
    val name: String,
    val badgeText: String,
    val badgeColor: Int,
    val createdAt: Long,
) {
    /** With the name and badge that the installed [app] carries, read with its meta-data. Clones without such meta-data keep their badge. */
    fun asInstalled(app: ApplicationInfo, packages: PackageManager): SeparateClone {
        val metaData = app.metaData ?: Bundle.EMPTY
        return copy(
            name = app.loadLabel(packages).toString(),
            badgeText = metaData.getString(Badge.TEXT_META_DATA) ?: badgeText,
            badgeColor = metaData.getInt(Badge.COLOR_META_DATA, badgeColor),
        )
    }
}
