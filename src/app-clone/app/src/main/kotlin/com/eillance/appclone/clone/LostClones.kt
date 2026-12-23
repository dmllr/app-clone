package com.eillance.appclone.clone

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import com.eillance.appclone.apk.PackageNaming

/** Finds installed clones that have no record, and restores the record from what the clones themselves tell. */
class LostClones(context: Context) {
    private val packages = context.packageManager
    private val ownPackage = context.packageName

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
            name = info.packageName,
            badgeText = number.toString(),
            badgeColor = BadgeColors.forNumber(number),
            createdAt = info.firstInstallTime,
        ).asInstalled(packages.getApplicationInfo(info.packageName, PackageManager.GET_META_DATA), packages)
    }

    private fun isInstalledByThisApp(packageName: String): Boolean = try {
        packages.getInstallSourceInfo(packageName).installingPackageName == ownPackage
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
