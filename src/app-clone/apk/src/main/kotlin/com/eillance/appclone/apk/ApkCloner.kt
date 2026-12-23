package com.eillance.appclone.apk

import com.android.apksig.ApkSigner
import com.android.apksig.KeyConfig
import java.io.File

/** Turns the APKs of an installed app into the signed, installable APKs of its clone. */
class ApkCloner(private val signer: SigningIdentity, private val badgeImages: BadgeImages) {

    /** [unpatchedNames] are constants in the app's code that still hold the original's names. */
    class Result(val apks: List<File>, val unpatchedNames: Set<String>)

    /** [apks] starts with the base APK. [onProgress] receives values from 0 to 1. */
    fun clone(apks: List<File>, spec: CloneSpec, outputDir: File, onProgress: (Float) -> Unit = {}): Result {
        val archives = apks.map(::ApkArchive)
        try {
            val parts = archives.map { ApkPart(it) }
            val names = OwnedNames.of(parts.map { it.manifest.root }, stringsOf(parts))
            if (names.packageName != spec.sourcePackage) {
                throw ApkFormatException("Expected ${spec.sourcePackage}, found ${names.packageName}")
            }
            val patcher = ClonePatcher(spec, names, parts, stringsOf(parts), badgeImages)
            patcher.addBadge()
            val totalSize = apks.sumOf { it.length() }.coerceAtLeast(1)
            var done = 0L
            val unpatched = LinkedHashSet<String>()
            val signed = parts.mapIndexed { index, part ->
                unpatched += patcher.patch(part)
                val size = apks[index].length()
                onProgress((done + size * 0.4f) / totalSize)
                val target = File(outputDir, "$index.apk")
                sign(archives[index], target)
                done += size
                onProgress(done.toFloat() / totalSize)
                target
            }
            return Result(signed, unpatched)
        } finally {
            archives.forEach(ApkArchive::close)
        }
    }

    private fun stringsOf(parts: List<ApkPart>): (Int) -> String? = { id -> parts.firstNotNullOfOrNull { it.table?.string(id) } }

    private fun sign(archive: ApkArchive, target: File) {
        val unsigned = File(target.path + ".unsigned")
        try {
            archive.writeTo(unsigned)
            val config = ApkSigner.SignerConfig.Builder("clone", KeyConfig.Jca(signer.key), listOf(signer.certificate)).build()
            ApkSigner.Builder(listOf(config))
                .setInputApk(unsigned)
                .setOutputApk(target)
                .setMinSdkVersion(MIN_SDK)
                .setV1SigningEnabled(false)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setAlignFileSize(true)
                .build()
                .sign()
        } finally {
            unsigned.delete()
        }
    }

    private companion object {
        /** The oldest system the clones get installed on. */
        const val MIN_SDK = 31
    }
}
