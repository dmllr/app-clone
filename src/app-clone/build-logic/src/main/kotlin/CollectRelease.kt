import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.io.OutputStream
import java.security.DigestInputStream
import java.security.MessageDigest

/** Puts the signed APK, named after its version, and its checksum where they can be uploaded from. */
@DisableCachingByDefault(because = "Copies a file")
abstract class CollectRelease : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apkDirectory: DirectoryProperty

    @get:Input
    abstract val signed: Property<Boolean>

    @get:Input
    abstract val versionName: Property<String>

    @get:OutputDirectory
    abstract val releaseDirectory: DirectoryProperty

    @TaskAction
    fun collect() {
        if (!signed.get()) {
            throw KeystoreConfigException("A release needs a key: ${ReleaseKeystore.CONFIG} is missing, see README.md")
        }
        val directory = releaseDirectory.get().asFile
        directory.listFiles().orEmpty().forEach { it.deleteRecursively() }
        val apk = apkDirectory.get().asFile.walk().single { it.extension == "apk" }
        val release = apk.copyTo(directory.resolve("app-clone-${versionName.get()}.apk"))
        directory.resolve("${release.name}.sha256").writeText("${sha256(release)}  ${release.name}\n")
        logger.lifecycle("Release: $release")
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(file.inputStream(), digest).use { it.copyTo(OutputStream.nullOutputStream()) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
