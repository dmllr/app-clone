package com.eillance.appclone.launch

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.CloneSpec
import com.eillance.appclone.clone.ApkFactory
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.icon.IconRenderer
import com.eillance.appclone.install.InstallResult
import com.eillance.appclone.install.PackageInstalls
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Entries in the app drawer. A drawer lists installed apps only, so each entry is a tiny app made from the launcher
 * template, with the profile's name and icon.
 */
class DrawerApps(private val context: Context, private val factory: ApkFactory, private val installs: PackageInstalls) {

    suspend fun install(profile: Profile): InstallResult {
        val template = File(context.cacheDir, "launcher-template.apk")
        context.assets.open("launcher.apk").use { input -> template.outputStream().use { input.copyTo(it) } }
        val icon = IconRenderer(context.packageManager).render(profile.packageName, Badge(profile.badgeText, profile.badgeColor))
        val spec = CloneSpec(
            sourcePackage = TEMPLATE_PACKAGE,
            targetPackage = packageName(profile),
            tag = profile.id.toString(),
            label = profile.name,
            badge = null,
            metaData = mapOf(
                "appclone.profile" to profile.id.toString(),
                "appclone.token" to profile.token,
                "appclone.host" to context.packageName,
            ),
            metaDataFiles = mapOf("appclone.image" to png(icon)),
        )
        return factory.make(listOf(template), spec, onProgress = {}) { installs.install(spec.targetPackage, it.apks) }
    }

    suspend fun uninstall(profile: Profile): InstallResult = installs.uninstall(packageName(profile))

    fun isInstalled(profile: Profile): Boolean = try {
        context.packageManager.getPackageInfo(packageName(profile), 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun packageName(profile: Profile) = "$TEMPLATE_PACKAGE.p${profile.id}"

    private fun png(bitmap: Bitmap): ByteArray =
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    private companion object {
        const val TEMPLATE_PACKAGE = "com.eillance.appclone.launcher"
    }
}
