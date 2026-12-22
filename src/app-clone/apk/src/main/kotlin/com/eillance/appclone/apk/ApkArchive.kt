package com.eillance.appclone.apk

import com.android.zipflinger.BytesSource
import com.android.zipflinger.ZipArchive
import com.android.zipflinger.ZipSource
import java.io.Closeable
import java.io.File
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** Reads entries of an APK and writes a copy with some of them replaced; the rest is copied without recompression. */
internal class ApkArchive(private val file: File) : Closeable {
    private val zip = ZipFile(file)
    private val replacements = LinkedHashMap<String, ByteArray>()
    private val stored: Set<String> =
        zip.entries().asSequence().filter { it.method == ZipEntry.STORED }.mapTo(HashSet()) { it.name }

    val dexNames: List<String> = zip.entries().asSequence().map { it.name }.filter(DEX_NAME::matches).toList()

    fun read(name: String): ByteArray? {
        replacements[name]?.let { return it }
        return zip.getEntry(name)?.let { entry -> zip.getInputStream(entry).use { it.readBytes() } }
    }

    fun require(name: String): ByteArray = read(name) ?: throw ApkFormatException("${file.name} has no $name")

    fun replace(name: String, bytes: ByteArray) {
        replacements[name] = bytes
    }

    fun writeTo(target: File) {
        ZipArchive(target.toPath()).use { out ->
            val untouched = ZipSource(file.toPath())
            for (name in untouched.entries().keys) if (name !in replacements) untouched.select(name, name)
            out.add(untouched)
            for ((name, bytes) in replacements) {
                // Since Android 11 the system maps the resource table straight from the APK.
                val level = if (name == RESOURCE_TABLE || name in stored) Deflater.NO_COMPRESSION else Deflater.BEST_SPEED
                out.add(BytesSource(bytes, name, level).apply { if (level == Deflater.NO_COMPRESSION) align(4) })
            }
        }
    }

    override fun close() = zip.close()

    companion object {
        const val MANIFEST = "AndroidManifest.xml"
        const val RESOURCE_TABLE = "resources.arsc"
        private val DEX_NAME = Regex("""classes\d*\.dex""")
    }
}
