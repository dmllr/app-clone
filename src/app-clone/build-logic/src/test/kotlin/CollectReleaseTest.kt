import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CollectReleaseTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var githubApks: File
    private lateinit var playApks: File
    private lateinit var playBundle: File
    private lateinit var output: File

    @Before
    fun createBuildOutputs() {
        githubApks = temporaryFolder.newFolder("github").apply {
            resolve("app-github-release.apk").writeText("abc")
            resolve("output-metadata.json").writeText("{}")
        }
        playApks = temporaryFolder.newFolder("play").apply { resolve("app-play-release.apk").writeText("play apk") }
        playBundle = temporaryFolder.newFile("app-play-release.aab").apply { writeText("play bundle") }
        output = temporaryFolder.newFolder("release")
    }

    @Test
    fun namesTheFilesAfterTheirVersionAndStore() {
        task(signed = true).collect()

        val files = setOf("app-clone-0.1.0.7.apk", "app-clone-0.1.0.7-play.apk", "app-clone-0.1.0.7-play.aab")
        assertEquals(files + files.map { "$it.sha256" }, output.list()!!.toSet())
        assertArrayEquals("abc".toByteArray(), output.resolve("app-clone-0.1.0.7.apk").readBytes())
        assertArrayEquals("play apk".toByteArray(), output.resolve("app-clone-0.1.0.7-play.apk").readBytes())
        assertArrayEquals("play bundle".toByteArray(), output.resolve("app-clone-0.1.0.7-play.aab").readBytes())
    }

    @Test
    fun writesTheChecksumTheWaySha256sumReadsIt() {
        task(signed = true).collect()

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad  app-clone-0.1.0.7.apk\n",
            output.resolve("app-clone-0.1.0.7.apk.sha256").readText(),
        )
    }

    @Test
    fun anEarlierReleaseDoesNotStay() {
        output.resolve("app-clone-0.1.0.6.apk").writeText("old")

        task(signed = true).collect()

        assertFalse(output.resolve("app-clone-0.1.0.6.apk").exists())
    }

    @Test
    fun unsignedFilesAreNotARelease() {
        assertThrows(KeystoreConfigException::class.java) { task(signed = false).collect() }

        assertEquals(emptyList<String>(), output.list()!!.toList())
    }

    private fun task(signed: Boolean): CollectRelease =
        ProjectBuilder.builder().withProjectDir(temporaryFolder.root).build()
            .tasks.register("collectRelease", CollectRelease::class.java).get().also {
                it.githubApk.set(githubApks)
                it.playApk.set(playApks)
                it.playBundle.set(playBundle)
                it.signed.set(signed)
                it.versionName.set("0.1.0.7")
                it.releaseDirectory.set(output)
            }
}
