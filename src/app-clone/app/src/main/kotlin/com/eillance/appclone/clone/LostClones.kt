package com.eillance.appclone.clone

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.AdaptiveIconDrawable
import com.eillance.appclone.apk.BadgeGeometry
import com.eillance.appclone.apk.PackageNaming
import com.eillance.appclone.icon.IconRenderer

/** Finds installed clones that have no record, and restores the record from what the clones themselves tell. */
class LostClones(context: Context) {
    private val packages = context.packageManager
    private val ownPackage = context.packageName
    private val icons = IconRenderer(packages)

    fun find(known: Set<String>): List<SeparateClone> = packages.getInstalledPackages(0)
        .filter { it.packageName !in known && isInstalledByThisApp(it.packageName) }
        .mapNotNull(::restore)

    private fun restore(info: PackageInfo): SeparateClone? {
        // Launcher apps come from this app as well, but their names are not those of clones.
        val (source, number) = PackageNaming.parse(info.packageName) ?: return null
        val certificate = CloneSigner.identity().certificate.encoded
        if (!packages.hasSigningCertificate(info.packageName, certificate, PackageManager.CERT_INPUT_RAW_X509)) return null
        return SeparateClone(
            packageName = info.packageName,
            sourcePackage = source,
            name = info.applicationInfo?.loadLabel(packages)?.toString() ?: info.packageName,
            badgeText = number.toString(),
            badgeColor = badgeColor(info.packageName) ?: BadgeColors.forNumber(number),
            createdAt = info.firstInstallTime,
        )
    }

    private fun isInstalledByThisApp(packageName: String): Boolean = try {
        packages.getInstallSourceInfo(packageName).installingPackageName == ownPackage
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Reads the color where the badge has no digit. Only adaptive icons have it at a fixed place. */
    private fun badgeColor(packageName: String): Int? {
        if (packages.getApplicationIcon(packageName) !is AdaptiveIconDrawable) return null
        val badge = BadgeGeometry.ADAPTIVE
        val scale = IconRenderer.SIZE.toFloat() / BadgeGeometry.CANVAS
        val x = (badge.centerX - badge.radius * 0.85f) * scale
        return icons.render(packageName, badge = null).getPixel(x.toInt(), (badge.centerY * scale).toInt())
    }
}
