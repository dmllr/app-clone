package com.eillance.appclone

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.engine.ProfileStore
import com.eillance.appclone.engine.host.ProfileLauncher

/** The test app, whose manifest declares `REQUIRE_SECURE_ENV`, and a profile made before it did. */
class RefusingApp {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = ProfileStore(context)
    private val launcher = ProfileLauncher(context)
    val packageName: String = InstrumentationRegistry.getInstrumentation().context.packageName

    fun <T> withOlderProfile(block: (Profile) -> T): T {
        val profile = Profile(
            id = store.nextId(), packageName = packageName, name = "Refusing", badgeText = "2", badgeColor = 0,
            hideGoogleServices = true, token = "token", createdAt = 0,
        )
        store.save(profile)
        try {
            return block(profile)
        } finally {
            launcher.delete(profile.id)
        }
    }

    /** Asks as slot processes do before they load an app, whatever they were started for. A slot with another owner refuses anyway. */
    fun mayLoad(profile: Profile): Boolean = (0 until SLOTS).any { slot ->
        val extras = Bundle().apply {
            putInt("slot", slot)
            putInt("profile", profile.id)
        }
        val answer = context.contentResolver.call(Uri.parse("content://${context.packageName}.host"), "claim", null, extras)
        checkNotNull(answer).getBoolean("granted")
    }

    private companion object {
        const val SLOTS = 10
    }
}
