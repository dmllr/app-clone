package com.eillance.appclone

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.clone.CloneException
import com.eillance.appclone.clone.CloneRepository
import com.eillance.appclone.engine.host.ProfileLauncher
import com.eillance.appclone.engine.host.ProfileLauncher.Obstacle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/** Google Play requires that apps which declare `REQUIRE_SECURE_ENV` are never loaded into a profile. */
@RunWith(AndroidJUnit4::class)
class SecureEnvironmentTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = RefusingApp()

    @Test
    fun anAppThatRefusesContainersGetsNoProfile() {
        val refusal = assertThrows(CloneException.Blocked::class.java) {
            runBlocking { CloneRepository(context).createProfile(app.packageName, "Refusing", Badge("2", 0), hideGoogleServices = true) }
        }
        assertEquals(Obstacle.REFUSES_CONTAINERS, refusal.obstacle)
    }

    /** An update can bring the flag to an app that already has profiles. */
    @Test
    fun aProfileDoesNotOpenOnceItsAppRefusesContainers() = app.withOlderProfile { profile ->
        assertEquals(Obstacle.REFUSES_CONTAINERS, ProfileLauncher(context).launch(profile))
    }

    /** Alarms, jobs and services start a profile without the launcher. */
    @Test
    fun nothingElseLoadsAnAppThatRefusesContainers() = app.withOlderProfile { profile -> assertFalse(app.mayLoad(profile)) }
}
