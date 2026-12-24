import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CollectReleaseTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var apks: File
    private lateinit var output: File

    @Before
    fun createDirectories() {
        apks = temporaryFolder.newFolder("apks")
        output = temporaryFolder.newFolder("release")
    }

    @Test
    fun namesTheApkAfterItsVersionAndWritesItsChecksum() {
        apks.resolve("app-release.apk").writeText("abc")
        apks.resolve("output-metadata.json").writeText("{}")

        task(signed = true).collect()

        assertEquals(setOf("app-clone-0.1.0.7.apk", "app-clone-0.1.0.7.apk.sha256"), output.list()!!.toSet())
        assertArrayEquals("abc".toByteArray(), output.resolve("app-clone-0.1.0.7.apk").readBytes())
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad  app-clone-0.1.0.7.apk\n",
            output.resolve("app-clone-0.1.0.7.apk.sha256").readText(),
        )
    }

    @Test
    fun anEarlierReleaseDoesNotStay() {
        apks.resolve("app-release.apk").writeText("abc")
        output.resolve("app-clone-0.1.0.6.apk").writeText("old")

        task(signed = true).collect()

        assertEquals(false, output.resolve("app-clone-0.1.0.6.apk").exists())
    }

    @Test
    fun anUnsignedApkIsNotARelease() {
        apks.resolve("app-release-unsigned.apk").writeText("abc")

        assertThrows(KeystoreConfigException::class.java) { task(signed = false).collect() }

        assertEquals(emptyList<String>(), output.list()!!.toList())
    }

    private fun task(signed: Boolean): CollectRelease =
        ProjectBuilder.builder().withProjectDir(temporaryFolder.root).build()
            .tasks.register("collectRelease", CollectRelease::class.java).get().also {
                it.apkDirectory.set(apks)
                it.signed.set(signed)
                it.versionName.set("0.1.0.7")
                it.releaseDirectory.set(output)
            }
}
