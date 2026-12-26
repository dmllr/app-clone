package com.eillance.appclone.install

import android.content.Context
import java.io.File

/** Keeps the package installer out of the build for Google Play, which offers nothing that would need it. */
@Suppress("UNUSED_PARAMETER")
class PackageInstalls(context: Context) {
    suspend fun install(packageName: String, apks: List<File>): InstallResult = unavailable()

    suspend fun uninstall(packageName: String): InstallResult = unavailable()

    private fun unavailable(): Nothing = error("This build cannot install or remove apps")
}
