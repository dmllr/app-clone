package com.eillance.appclone

import android.content.Context
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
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
        val results = File(ProfileStore(context).externalDir(clone.profile.id), "Android/data/$PROBE/files/results.txt")
        results.delete()
        runBlocking { repository.open(clone) }
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        var started = false
        while (!results.exists()) {
            check(System.currentTimeMillis() < deadline) { "The probe did not finish in ${clone.name}" }
            check(isRunning(clone).also { started = started || it } || !started) { "The probe died in ${clone.name}" }
            Thread.sleep(200)
        }
        return results.readLines().associate { it.substringBefore('=') to it.substringAfter('=') }.onEach { Log.i("ProfileProbeTest", it.toString()) }
    }

    private fun isRunning(clone: Clone.InProfile): Boolean =
        runBlocking { repository.all() }.any { it is Clone.InProfile && it.key == clone.key && it.isRunning }

    @After
    fun deleteProfiles() = runBlocking { created.forEach { repository.delete(it) } }

    @Test
    fun everyCheckPassesInAProfile() {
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
    private fun keepIdle(clone: Clone.InProfile) {
        val marker = File(ProfileStore(context).externalDir(clone.profile.id), "Android/data/$PROBE/files/idle")
        assertTrue(marker.parentFile!!.mkdirs() && marker.createNewFile())
    }

    private fun start(clone: Clone.InProfile) {
        runBlocking { repository.open(clone) }
        assertTrue("${clone.name} did not start", generateSequence { Thread.sleep(100) }.take(100).any { isRunning(clone) })
        // Long enough for the activity to show, so that the next start finds a running guest.
        Thread.sleep(700)
    }

    private companion object {
        const val PROBE = "com.eillance.appclone.probe"
        const val TIMEOUT_MS = 60_000L
    }
}
