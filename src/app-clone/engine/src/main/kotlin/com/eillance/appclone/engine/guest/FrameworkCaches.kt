package com.eillance.appclone.engine.guest

import android.content.pm.PackageManager
import android.os.storage.StorageManager
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import java.lang.reflect.Modifier

/** Answers of system services that the framework caches per process. Those from before the boot describe the host. */
internal object FrameworkCaches {
    private val caches = listOf(
        StorageManager::class.java to "sVolumeListCache",
        PackageManager::class.java to "sApplicationInfoCache",
        PackageManager::class.java to "sPackageInfoCache",
        Reflection.type("android.app.ApplicationPackageManager") to "sGetPackagesForUidCache",
        Reflection.type("android.app.ApplicationPackageManager") to "mGetPackagesForUidCache",
    )

    fun clear() {
        for ((owner, name) in caches) {
            val field = Reflection.fieldOrNull(owner, name) ?: continue
            if (Modifier.isStatic(field.modifiers)) field.get(null)?.call("clear")
        }
    }
}
