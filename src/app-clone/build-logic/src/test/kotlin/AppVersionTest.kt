import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppVersionTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun readsTheFiveNumbersInAnyOrderAndSpacing() {
        val version = AppVersion.parse("BUILD = 7\n MINOR=1\nRELEASE= 100\nMAJOR=0\r\nREVISION=3\n")

        assertEquals(AppVersion(major = 0, minor = 1, revision = 3, build = 7, release = 100), version)
        assertEquals("0.1.3.7", version.name)
        assertEquals(100, version.versionCode)
    }

    @Test
    fun aMissingNumberIsAnError() {
        val error = assertThrows(AppVersionException::class.java) { AppVersion.parse("MAJOR=0\nMINOR=1\nBUILD=2\nRELEASE=3\n") }

        assertTrue(error.message, "REVISION" in error.message!!)
    }

    @Test
    fun aNumberThatIsNoNumberIsAnError() {
        assertThrows(AppVersionException::class.java) { AppVersion.parse("MAJOR=0\nMINOR=1\nREVISION=x\nBUILD=2\nRELEASE=3\n") }
    }

    @Test
    fun aBuildNumberBelowOneIsAnError() {
        // BUILD counts builds from one, like the versionName's last part.
        assertThrows(AppVersionException::class.java) { AppVersion.parse("MAJOR=0\nMINOR=1\nREVISION=0\nBUILD=0\nRELEASE=3\n") }
    }

    @Test
    fun aReleaseNumberBelowOneIsAnError() {
        // Android's versionCode is RELEASE, and it must be positive.
        val error = assertThrows(AppVersionException::class.java) { AppVersion.parse("MAJOR=0\nMINOR=1\nREVISION=0\nBUILD=2\nRELEASE=0\n") }

        assertTrue(error.message, "RELEASE" in error.message!!)
    }

    @Test
    fun aBuildBumpRaisesOnlyTheBuildNumberAndKeepsTheRestOfTheFile() {
        val file = temporaryFolder.newFile("VERSION")
            .apply { writeText("# the app's version\nMAJOR=0\nMINOR=1\nREVISION=0\nBUILD = 41\nRELEASE=100\n") }

        val bumped = AppVersion.bump(file, VersionBump.BUILD)

        assertEquals(AppVersion(0, 1, 0, build = 42, release = 100), bumped)
        assertEquals("# the app's version\nMAJOR=0\nMINOR=1\nREVISION=0\nBUILD = 42\nRELEASE=100\n", file.readText())
    }

    @Test
    fun aReleaseBumpRaisesTheBuildAndTheReleaseNumbers() {
        val file = temporaryFolder.newFile("VERSION").apply { writeText("MAJOR=0\nMINOR=1\nREVISION=0\nBUILD=41\nRELEASE = 100\n") }

        val bumped = AppVersion.bump(file, VersionBump.BUILD_AND_RELEASE)

        assertEquals(AppVersion(0, 1, 0, build = 42, release = 101), bumped)
        assertEquals("MAJOR=0\nMINOR=1\nREVISION=0\nBUILD=42\nRELEASE = 101\n", file.readText())
    }

    @Test
    fun noBumpLeavesTheFileAsItIs() {
        val text = "MAJOR=0\nMINOR=1\nREVISION=0\nBUILD=41\nRELEASE=100\n"
        val file = temporaryFolder.newFile("VERSION").apply { writeText(text) }

        val version = AppVersion.bump(file, VersionBump.NONE)

        assertEquals(AppVersion(0, 1, 0, build = 41, release = 100), version)
        assertEquals(text, file.readText())
    }

    @Test
    fun aMissingFileIsAnErrorThatNamesIt() {
        val missing = temporaryFolder.root.resolve("VERSION")

        val error = assertThrows(AppVersionException::class.java) { AppVersion.read(missing) }

        assertTrue(error.message, missing.path in error.message!!)
    }

    @Test
    fun aDebugBuildThatPackagesTheAppBumpsTheBuildNumber() {
        listOf(
            "assembleDebug", ":app:assembleDebug", ":app:installDebug", "app:bundleDebug",
            ":app:assembleGithubDebug", "installPlayDebug",
        ).forEach { task ->
            assertEquals(task, VersionBump.BUILD, bump(task))
        }
    }

    @Test
    fun aReleaseBuildBumpsTheReleaseNumberToo() {
        // The aggregates build every variant, the release one included.
        listOf(
            "assembleRelease", ":app:bundleRelease", ":app:installRelease", "build", ":app:assemble", "bundle",
            ":app:assembleGithubRelease", "bundlePlayRelease", "installPlayRelease", ":app:assemblePlay", "bundleGithub",
        ).forEach { task ->
            assertEquals(task, VersionBump.BUILD_AND_RELEASE, bump(task))
        }
        assertEquals(VersionBump.BUILD_AND_RELEASE, bump("assembleDebug", "assembleRelease"))
    }

    @Test
    fun testsChecksAndOtherModulesDoNotBump() {
        listOf(
            "check", "lint", ":app:lintDebug", ":app:testDebugUnitTest", "assembleDebugUnitTest", "assembleDebugAndroidTest",
            ":app:connectedDebugAndroidTest", ":probe:installDebug", ":launcher:assembleRelease", ":apk:test", ":build-logic:test",
            ":app:testPlayDebugUnitTest", "assembleGithubReleaseUnitTest", ":app:connectedGithubDebugAndroidTest",
        ).forEach { task -> assertEquals(task, VersionBump.NONE, bump(task)) }
        assertEquals(VersionBump.NONE, bump())
    }

    @Test
    fun theBumpIsSkippedOnCiAndWhenAskedNot() {
        listOf("assembleDebug", "assembleRelease").forEach { task ->
            assertEquals(task, VersionBump.NONE, VersionBumpPolicy.bump(ci = "true", noBump = "", tasks = listOf(task)))
            assertEquals(task, VersionBump.NONE, VersionBumpPolicy.bump(ci = "", noBump = "true", tasks = listOf(task)))
        }
        assertEquals(VersionBump.BUILD, VersionBumpPolicy.bump(ci = "false", noBump = "false", tasks = listOf("assembleDebug")))
    }

    private fun bump(vararg tasks: String): VersionBump = VersionBumpPolicy.bump(ci = "", noBump = "", tasks = tasks.toList())
}
