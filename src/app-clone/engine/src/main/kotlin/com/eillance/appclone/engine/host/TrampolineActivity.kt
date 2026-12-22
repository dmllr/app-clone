package com.eillance.appclone.engine.host

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.eillance.appclone.engine.guest.Envelope

/** Opens a guest activity from outside of its slot, for example from a notification. */
class TrampolineActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Envelope.open(intent)?.let { ProfileLauncher(this).start(it) }
        finish()
    }

    companion object {
        internal fun intent(context: Context, envelope: Envelope): Intent =
            envelope.seal(Intent(context, TrampolineActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
