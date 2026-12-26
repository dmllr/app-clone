package com.eillance.appclone.engine.host

import android.content.Context
import android.content.pm.PackageManager
import com.eillance.appclone.engine.R

/**
 * Whether an app may be loaded into a profile. An app refuses with the property `REQUIRE_SECURE_ENV` in its manifest.
 * Android does not enforce it, but Google Play obliges the apps it distributes to.
 */
internal class ContainerConsent(private val context: Context) {
    fun isRefusedBy(packageName: String): Boolean =
        context.resources.getBoolean(R.bool.honors_require_secure_env) && declaresFlag(packageName)

    /** Any value counts: only 1 is documented, and an app that means to consent has no reason to declare the property. */
    private fun declaresFlag(packageName: String): Boolean = try {
        context.packageManager.getProperty(REQUIRE_SECURE_ENV, packageName)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        const val REQUIRE_SECURE_ENV = "REQUIRE_SECURE_ENV"
    }
}
