package com.eillance.appclone.clone

import android.content.Context
import android.content.pm.PackageManager
import com.eillance.appclone.apk.ApkCloner
import com.eillance.appclone.apk.ApkFormatException
import com.eillance.appclone.apk.CloneSpec
import com.eillance.appclone.icon.BitmapIconBadger
import java.io.File
import java.io.IOException

/** Produces signed clones of APKs in a temporary directory. */
class ApkFactory(private val context: Context) {

    /** The base APK of an installed app, followed by its splits. */
    @Throws(PackageManager.NameNotFoundException::class)
    fun installedApks(packageName: String): List<File> {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        return (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).map(::File)
    }

    /** Runs [use] with the clone's APKs, which exist only until it returns. */
    @Throws(IOException::class, ApkFormatException::class)
    suspend fun <T> make(apks: List<File>, spec: CloneSpec, onProgress: (Float) -> Unit, use: suspend (ApkCloner.Result) -> T): T {
        val directory = File(context.cacheDir, "clone-${spec.targetPackage}")
        directory.deleteRecursively()
        if (!directory.mkdirs()) throw IOException("Cannot create $directory")
        return try {
            use(ApkCloner(CloneSigner.identity(), BitmapIconBadger).clone(apks, spec, directory, onProgress))
        } finally {
            directory.deleteRecursively()
        }
    }
}
