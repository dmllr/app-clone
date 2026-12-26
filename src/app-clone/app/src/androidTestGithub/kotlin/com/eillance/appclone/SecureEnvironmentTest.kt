package com.eillance.appclone

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eillance.appclone.engine.host.ProfileLauncher
import com.eillance.appclone.engine.host.ProfileLauncher.Obstacle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** `REQUIRE_SECURE_ENV` is a rule of Google Play, and this build does not come from there. */
@RunWith(AndroidJUnit4::class)
class SecureEnvironmentTest {
    private val app = RefusingApp()

    @Test
    fun theFlagOfGooglePlayIsNoObstacle() {
        val launcher = ProfileLauncher(InstrumentationRegistry.getInstrumentation().targetContext)
        assertEquals("The test app has no screen", Obstacle.NO_LAUNCHER_ACTIVITY, launcher.obstacle(app.packageName))
        app.withOlderProfile { profile -> assertTrue(app.mayLoad(profile)) }
    }
}
