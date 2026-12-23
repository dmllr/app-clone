package com.eillance.appclone.clone

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Bundle
import com.eillance.appclone.apk.Badge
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
        val metaData = packages.getApplicationInfo(info.packageName, PackageManager.GET_META_DATA).metaData ?: Bundle.EMPTY
        return SeparateClone(
            packageName = info.packageName,
            sourcePackage = source,
            name = info.applicationInfo?.loadLabel(packages)?.toString() ?: info.packageName,
            badgeText = metaData.getString(Badge.TEXT_META_DATA) ?: number.toString(),
            badgeColor = metaData.getInt(Badge.COLOR_META_DATA, BadgeColors.forNumber(number)),
            createdAt = info.firstInstallTime,
        )
    }

    private fun isInstalledByThisApp(packageName: String): Boolean = try {
        packages.getInstallSourceInfo(packageName).installingPackageName == ownPackage
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
