package com.eillance.appclone

import android.content.Context
import android.content.pm.PackageInstaller
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eillance.appclone.install.PackageInstalls
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PackageInstallsTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val installer = context.packageManager.packageInstaller

    /** Android ends a session on its own schedule, at times between a look at it and the attempt to abandon it. */
    @Test
    fun aSessionThatHasEndedCanBeAbandoned() {
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        PackageInstalls(context).abandon(id)
        PackageInstalls(context).abandon(id)
    }
}
