package com.eillance.appclone

import android.Manifest
import android.app.LocaleManager
import android.app.NotificationManager
import android.app.UiAutomation
import android.content.Context
import android.os.Build
import android.os.LocaleList
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.clone.Clone
import com.eillance.appclone.clone.CloneRepository
import com.eillance.appclone.engine.ProfileStore
import com.eillance.appclone.engine.stub.StubNames
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the probe app, which must be installed, in profiles and collects the verdicts of its own checks. */
@RunWith(AndroidJUnit4::class)
class ProfileProbeTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = CloneRepository(context)
    private val created = ArrayList<Clone.InProfile>()

    private fun create(number: Int): Clone.InProfile = runBlocking {
        repository.createProfile(PROBE, "Probe test $number", Badge("$number", 0xFF1E88E5.toInt()), hideGoogleServices = true) as Clone.InProfile
    }.also(created::add)

    private fun run(clone: Clone.InProfile): Map<String, String> {
        val results = probeFile(clone, "results.txt")
        results.delete()
        runBlocking { repository.open(clone) }
        await(results, clone)
        return results.readLines().associate { it.substringBefore('=') to it.substringAfter('=') }.onEach { Log.i("ProfileProbeTest", it.toString()) }
    }

    private fun probeFile(clone: Clone.InProfile, name: String) =
        File(ProfileStore(context).externalDir(clone.profile.id), "Android/data/$PROBE/files/$name")

    private fun await(file: File, clone: Clone.InProfile) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        var started = false
        while (!file.exists()) {
            check(System.currentTimeMillis() < deadline) { "The probe did not finish in ${clone.name}" }
            check(isRunning(clone).also { started = started || it } || !started) { "The probe died in ${clone.name}" }
            Thread.sleep(200)
        }
    }

    private fun isRunning(clone: Clone.InProfile): Boolean =
        runBlocking { repository.all() }.any { it is Clone.InProfile && it.key == clone.key && it.isRunning }

    /** Without it the system shows no notification, not even that of a foreground service. */
    private fun allowNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        automation.grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun deleteProfiles() = runBlocking { created.forEach { repository.delete(it) } }

    @Test
    fun everyCheckPassesInAProfile() {
        allowNotifications()
        val failed = run(create(901)).filterValues { !it.startsWith("OK") }
        assertEquals(emptyMap<String, String>(), failed)
    }

    @Test
    fun profilesKeepTheirDataApart() {
        val (first, second) = create(902) to create(903)
        val results = listOf(run(first), run(second))
        assertEquals(emptyList<String>(), results.flatMap { it.values }.filterNot { it.startsWith("OK") })
        val (firstRun, secondRun) = results.map { it.getValue("launches") }
        assertTrue(firstRun, firstRun.startsWith("OK 1 "))
        assertTrue(secondRun, secondRun.startsWith("OK 1 "))
        assertNotEquals(firstRun, secondRun)

        runBlocking { repository.stop(first.profile) }
        val again = run(first).getValue("launches")
        assertTrue(again, again.startsWith("OK 2 "))
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
    fun profilesKeepTheirLanguagesApart() = withHostLanguage(LocaleList.getEmptyLocaleList()) { manager ->
        val (first, second) = create(904) to create(905)
        val firstRun = languages(run(first))
        val (systemLanguage, chosen) = firstRun
        assertEquals("App Clone must not follow the first profile", "", manager.applicationLocales.toLanguageTags())
        assertEquals("The second profile must not follow the first", firstRun, languages(run(second)))

        runBlocking { repository.stop(first.profile) }
        assertEquals("The first profile must start in its language", listOf(chosen, systemLanguage), languages(run(first)).take(2))
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
    fun aProfilesLanguageOverridesThatOfAppClone() = withHostLanguage(LocaleList.forLanguageTags("es")) { manager ->
        val clone = create(906)
        assertEquals(listOf("es", "ja"), languages(run(clone)))
        assertEquals("es", manager.applicationLocales.toLanguageTags())

        runBlocking { repository.stop(clone.profile) }
        assertEquals(listOf("ja", "es", "ko"), languages(run(clone)))
    }

    /** A turn while the app starts sends its window and its process configurations in changing order. */
    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
    fun aProfileKeepsItsLanguageWhenTheScreenTurnsDuringTheStart() = withRotation { turn ->
        val clone = create(907).also(::keepIdle)
        ProfileStore(context).saveLanguages(clone.profile.id, LocaleList.forLanguageTags("ja"))
        val report = probeFile(clone, "languages.txt")
        val reports = (0 until 12).map { round ->
            report.delete()
            runBlocking { repository.open(clone) }
            Thread.sleep(round % 6 * 80L)
            turn(round % 2)
            await(report, clone)
            // The report may come from the activity before the turn; the one after it needs as long again.
            Thread.sleep(900)
            runBlocking { repository.stop(clone.profile) }
            report.readText()
        }
        assertEquals(List(reports.size) { "ja ja" }, reports)
    }

    /** The system moves its bars only some time after the screen has turned, and the start may bring the only configuration. */
    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
    fun aProfileThatStartsWhileTheScreenTurnsKnowsItsSize() = withRotation { turn ->
        val clone = create(909).also(::keepIdle)
        val report = probeFile(clone, "size.txt")
        turn(0)
        val reports = (1..10).map { round ->
            Thread.sleep(1_000)
            report.delete()
            turn(round % 2)
            Thread.sleep(round / 2 * 60L)
            runBlocking { repository.open(clone) }
            await(report, clone)
            runBlocking { repository.stop(clone.profile) }
            report.readText()
        }
        assertEquals(emptyList<String>(), reports.filterNot { it.startsWith("OK") })
    }

    private fun withRotation(block: (turn: (Int) -> Unit) -> Unit) {
        val before = listOf("user_rotation", "accelerometer_rotation").associateWith { shell("settings get system $it") }
        try {
            block { assertTrue(automation.setRotation(it)) }
        } finally {
            before.forEach { (name, value) -> shell("settings put system $name $value") }
        }
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.reader().readText().trim() }

    private fun withHostLanguage(locales: LocaleList, block: (LocaleManager) -> Unit) {
        val manager = context.getSystemService(LocaleManager::class.java)
        val before = manager.applicationLocales
        try {
            manager.applicationLocales = locales
            block(manager)
        } finally {
            manager.applicationLocales = before
        }
    }

    /** The languages a probe went through, once all its checks have passed. */
    private fun languages(results: Map<String, String>): List<String> {
        assertEquals(emptyMap<String, String>(), results.filterValues { !it.startsWith("OK") })
        return results.getValue("language").removePrefix("OK ").split(' ')
    }

    @Test
    fun theBackKeyArrivesTheWayTheGuestExpects() {
        val clone = create(908).also { mark(it, "back") }
        runBlocking { repository.open(clone) }
        await(probeFile(clone, "waiting-for-back.txt"), clone)
        shell("input keyevent KEYCODE_BACK")
        val report = probeFile(clone, "back.txt")
        await(report, clone)
        assertTrue(report.readText(), report.readText().startsWith("OK"))
    }

    /** Its process ends a moment after it is told to, and until then the system keeps the channel of the service's notification. */
    @Test
    fun aProfileCanBeDeletedWhileItsServiceIsInTheForeground() = repeat(3) { round ->
        val clone = create(930 + round).also { mark(it, "service") }
        assertTrue(probeFile(clone, "idle").createNewFile())
        runBlocking { repository.open(clone) }
        await(probeFile(clone, "service.txt"), clone)
        runBlocking { repository.delete(clone) }
        created.remove(clone)
        val channels = context.getSystemService(NotificationManager::class.java).notificationChannels.map { it.id }
        assertEquals(emptyList<String>(), channels.filter { it.startsWith("profile${clone.profile.id}:") })
    }

    @Test
    fun moreProfilesThanSlotsTakeTurns() {
        val clones = (1..StubNames.SLOT_COUNT + 1).map { create(910 + it).also(::keepIdle) }
        clones.forEach(::start)
        val stopped = clones.filterNot(::isRunning)
        assertTrue("One slot too few for all", stopped.isNotEmpty())
        assertFalse("The latest profile must not make room", clones.last() in stopped)
        start(stopped.first())
        assertTrue(isRunning(stopped.first()))
    }

    /** The checks open activities, and with many probes at once one covers the other before it has a process. */
    private fun keepIdle(clone: Clone.InProfile) = mark(clone, "idle")

    /** Leaves a file that the probe looks for when it starts. */
    private fun mark(clone: Clone.InProfile, name: String) {
        val marker = probeFile(clone, name)
        assertTrue(marker.parentFile!!.mkdirs() && marker.createNewFile())
    }

    private fun start(clone: Clone.InProfile) {
        runBlocking { repository.open(clone) }
        assertTrue("${clone.name} did not start", generateSequence { Thread.sleep(100) }.take(100).any { isRunning(clone) })
        // Long enough for the activity to show, so that the next start finds a running guest.
        Thread.sleep(700)
    }

    companion object {
        private lateinit var automation: UiAutomation

        /** When it disconnects, it restores the rotation it found: so it must connect before a probe turns the screen. */
        @BeforeClass
        @JvmStatic
        fun connect() {
            automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        }

        private const val PROBE = "com.eillance.appclone.probe"
        private const val TIMEOUT_MS = 60_000L
    }
}
