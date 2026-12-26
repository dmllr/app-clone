package com.eillance.appclone

import android.app.Application
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eillance.appclone.clone.CloneRepository
import com.eillance.appclone.install.InstallHints
import com.eillance.appclone.ui.InstalledApp
import com.eillance.appclone.ui.MainViewModel
import com.eillance.appclone.ui.Mode
import com.eillance.appclone.ui.Screen
import com.eillance.appclone.ui.UiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The explanation of Android's warnings comes before the first installation, and only there. */
@RunWith(AndroidJUnit4::class)
class InstallHintsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val application = instrumentation.targetContext.applicationContext as Application

    /** Committed, because an interrupted run can leave the store behind, and a pending write outlives its deletion. */
    private fun clearStore() = check(application.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().clear().commit())

    private val hints = clearStore().let { InstallHints(application, STORE) }
    private val model = MainViewModel(application, hints)

    @After
    fun forget() {
        clearStore()
        application.deleteSharedPreferences(STORE)
    }

    private fun await(condition: (UiState) -> Boolean): UiState = runBlocking { withTimeout(10_000) { model.state.first(condition) } }

    private fun create(mode: Mode) {
        model.choose(InstalledApp(PROBE, "Probe"))
        val screen = await { it.screen is Screen.Create }.screen as Screen.Create
        model.edit(screen.draft.copy(mode = mode))
        instrumentation.runOnMainSync(model::create)
    }

    @Test
    fun theFirstSeparateCloneIsExplainedBeforeItIsMade() {
        create(Mode.SEPARATE)
        val state = await { it.guide != null }
        assertNull(state.work)
        assertFalse(state.guide!!.wasStopped)

        model.dismissGuide()
        assertNull(model.state.value.guide)
        assertNull(model.state.value.work)
        assertFalse("Dismissed is not read", hints.wereRead)
    }

    @Test
    fun aProfileNeedsNoExplanation() {
        create(Mode.PROFILE)
        val state = await { it.ready != null || it.guide != null }
        runBlocking { state.ready?.let { CloneRepository(application).delete(it) } }
        assertNull(state.guide)
    }

    @Test
    fun hintsAreRememberedAsRead() {
        hints.wereRead = true
        assertTrue(InstallHints(application, STORE).wereRead)
        assertEquals(!application.packageManager.canRequestPackageInstalls(), hints.needPermission())
    }

    private companion object {
        const val STORE = "install-hints-test"
        const val PROBE = "com.eillance.appclone.probe"
    }
}
