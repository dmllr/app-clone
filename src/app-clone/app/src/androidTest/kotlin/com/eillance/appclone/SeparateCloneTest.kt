package com.eillance.appclone

import android.Manifest
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.clone.Clone
import com.eillance.appclone.clone.CloneRepository
import com.eillance.appclone.clone.SeparateCloneStore
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.icon.IconRenderer
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Installs clones for real, with the shell's permission to install in place of the user's confirmation. */
@RunWith(AndroidJUnit4::class)
class SeparateCloneTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val repository = CloneRepository(context)

    @Before
    fun adoptShellPermissions() = instrumentation.uiAutomation
        .adoptShellPermissionIdentity(Manifest.permission.INSTALL_PACKAGES, Manifest.permission.DELETE_PACKAGES)

    @After
    fun dropShellPermissions() = instrumentation.uiAutomation.dropShellPermissionIdentity()

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.reader().readText() }

    private fun create(source: String, badge: String, name: String = "Clone $badge"): Pair<Clone.Separate, Set<String>> = runBlocking {
        val started = System.currentTimeMillis()
        val (clone, unpatched) = repository.createSeparate(source, name, Badge(badge, 0xFF43A047.toInt())) { _, _ -> }
        Log.i(TAG, "$source: ${System.currentTimeMillis() - started} ms, still named after the original: $unpatched")
        clone as Clone.Separate to unpatched
    }

    /** Reads through the shell, because apps cannot see each other's files. */
    private fun run(clone: Clone.Separate): Map<String, String> {
        val file = "/sdcard/Android/data/${clone.clone.packageName}/files/results.txt"
        shell("rm -f $file")
        runBlocking { repository.open(clone) }
        val results = generateSequence { Thread.sleep(300).let { shell("cat $file") } }.take(130).firstOrNull(String::isNotBlank)
        return checkNotNull(results) { "The probe did not finish in ${clone.name}" }.lines()
            .filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
    }

    @Test
    fun everyCheckPassesInASeparateClone() {
        val (clone, unpatched) = create(PROBE, "7")
        val name = clone.clone.packageName
        try {
            assertEquals(emptySet<String>(), unpatched)
            val first = run(clone)
            assertEquals(emptyMap<String, String>(), first.filterValues { !it.startsWith("OK") })
            assertTrue(first.getValue("launches").startsWith("OK 1 "))

            runBlocking { repository.update(clone.clone) { _, _ -> } }
            assertTrue("The update lost the data", run(clone).getValue("launches").startsWith("OK 2 "))
        } finally {
            runBlocking { repository.delete(clone) }
        }
        assertTrue(runBlocking { repository.all() }.none { it.key == clone.key })
    }

    /** The list refreshes whenever the app comes back to the front, for example from the installer's dialog. */
    @Test
    fun theListKeepsACloneThatIsStillBeingInstalled() = runBlocking {
        val refreshing = launch(Dispatchers.IO) { while (isActive) repository.all() }
        val clone = create(PROBE, "12").first
        refreshing.cancelAndJoin()
        try {
            assertTrue(repository.all().any { it.key == clone.key })
        } finally {
            repository.delete(clone)
        }
    }

    @Test
    fun aCloneWithoutARecordReturnsToTheList() = runBlocking {
        val clone = create(PROBE, "🏠").first
        try {
            SeparateCloneStore(context).remove(clone.clone.packageName)
            val found = repository.all().single { it.key == clone.key } as Clone.Separate
            assertEquals(clone.clone.copy(createdAt = 0), found.clone.copy(createdAt = 0))
        } finally {
            repository.delete(clone)
        }
    }

    @Test
    fun clonesMayShareABadge() {
        val clones = ArrayList<Clone.Separate>()
        try {
            repeat(2) { clones += create(PROBE, "W").first }
            assertEquals(2, clones.map { it.clone.packageName }.distinct().size)
            assertEquals(listOf("W", "W"), clones.map { it.badge.text })
        } finally {
            runBlocking { clones.forEach { repository.delete(it) } }
        }
    }

    @Test
    fun aSeparateCloneGetsAnotherLookAndKeepsItsData() {
        val clone = create(PROBE, "5").first
        try {
            assertTrue(run(clone).getValue("launches").startsWith("OK 1 "))
            // Changes are made in this app, not on top of the clone, which may have turned the screen.
            shell("input keyevent KEYCODE_HOME")
            runBlocking { repository.changeLook(clone.clone, "Home", Badge("🏠", Color.RED)) { _, _ -> } }

            val changed = listed(clone) as Clone.Separate
            assertEquals(Badge("🏠", Color.RED), changed.badge)
            assertEquals("Home", changed.name)
            assertEquals(changed.name, context.packageManager.run { getApplicationInfo(clone.clone.packageName, 0).loadLabel(this) })
            assertShowsBadge(changed)
            assertTrue("The change lost the data", run(changed).getValue("launches").startsWith("OK 2 "))
        } finally {
            runBlocking { repository.delete(clone) }
        }
    }

    /** The record is written before the installer asks the user, who may refuse. */
    @Test
    fun aChangeThatWasNotInstalledDoesNotShow() {
        val clone = create(PROBE, "5").first
        try {
            SeparateCloneStore(context).save(clone.clone.copy(name = "Refused", badgeText = "X", badgeColor = Color.RED))
            assertEquals(clone.clone, (listed(clone) as Clone.Separate).clone)
        } finally {
            runBlocking { repository.delete(clone) }
        }
    }

    @Test
    fun aProfileAndItsDrawerEntryGetAnotherLook() {
        val clone = runBlocking {
            repository.createProfile(PROBE, "Probe 8", Badge("8", 0xFF43A047.toInt()), hideGoogleServices = true)
        } as Clone.InProfile
        try {
            runBlocking {
                repository.addToDrawer(clone.profile)
                repository.changeLook(clone.profile, "Probe W", Badge("W", Color.RED))
            }
            val changed = listed(clone)
            assertEquals(Badge("W", Color.RED), changed.badge)
            assertEquals("Probe W", changed.name)
            val entry = context.packageManager.getApplicationInfo("com.eillance.appclone.launcher.p${clone.profile.id}", 0)
            assertEquals(changed.name, entry.loadLabel(context.packageManager))
        } finally {
            runBlocking { repository.delete(clone) }
        }
    }

    private fun listed(clone: Clone): Clone = runBlocking { repository.all() }.single { it.key == clone.key }

    /** Goes through the system's own resource loading, which is stricter than this app's. */
    @Test
    fun theSystemShowsTheBadgeOfAnInstalledClone() {
        val clone = create(PROBE, "🏠").first
        try {
            assertShowsBadge(clone)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val icon = context.packageManager.getApplicationIcon(clone.clone.packageName) as AdaptiveIconDrawable
                assertNotNull(icon.monochrome)
            }
        } finally {
            runBlocking { repository.delete(clone) }
        }
    }

    private fun assertShowsBadge(clone: Clone.Separate) {
        val icons = IconRenderer(context.packageManager)
        val expected = icons.render(PROBE, clone.badge)
        val shown = icons.render(clone.clone.packageName, badge = null)
        val differing = (0 until IconRenderer.SIZE step 4).sumOf { y ->
            (0 until IconRenderer.SIZE step 4).count { x -> isDifferent(expected.getPixel(x, y), shown.getPixel(x, y)) }
        }
        assertTrue("$differing samples differ", differing < 100)
    }

    private fun isDifferent(a: Int, b: Int): Boolean =
        listOf(Color::red, Color::green, Color::blue).any { channel -> abs(channel(a) - channel(b)) > 48 }

    @Test
    fun aProfileGetsAnEntryInTheDrawer() {
        val clone = runBlocking {
            repository.createProfile(PROBE, "Drawer probe", Badge("8", 0xFF43A047.toInt()), hideGoogleServices = true)
        } as Clone.InProfile
        val name = "com.eillance.appclone.launcher.p${clone.profile.id}"
        try {
            runBlocking {
                repository.addToDrawer(clone.profile)
                repository.changeLook(clone.profile, "Renamed probe", clone.badge)
            }
            val info = context.packageManager.getApplicationInfo(name, 0)
            assertEquals("Renamed probe", info.loadLabel(context.packageManager).toString())
            context.startActivity(checkNotNull(context.packageManager.getLaunchIntentForPackage(name)))
            assertTrue("The profile did not start", generateSequence { Thread.sleep(200) }.take(75).any { isRunning(clone.profile) })
        } finally {
            runBlocking { repository.delete(clone) }
        }
        assertTrue(context.packageManager.getInstalledPackages(0).none { it.packageName == name })
    }

    /** Clones the app named by the argument `source` and leaves the clone installed, to try it by hand. */
    @Test
    fun cloneTheAppFromTheArguments() {
        val source = InstrumentationRegistry.getArguments().getString("source")
        assumeNotNull(source)
        val number = runBlocking { repository.nextNumber(source!!) }
        val label = context.packageManager.run { getApplicationInfo(source!!, 0).loadLabel(this) }
        runBlocking { repository.open(create(source!!, "$number", "$label $number").first) }
        Thread.sleep(5_000)
    }

    private fun isRunning(profile: Profile) =
        runBlocking { repository.all() }.any { it is Clone.InProfile && it.profile.id == profile.id && it.isRunning }

    private companion object {
        const val TAG = "SeparateCloneTest"
        const val PROBE = "com.eillance.appclone.probe"
    }
}
