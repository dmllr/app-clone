package com.eillance.appclone.engine.stub

import android.app.Activity
import android.os.Bundle
import com.eillance.appclone.engine.guest.Envelope
import com.eillance.appclone.engine.host.TrampolineActivity

/** Shown in place of a guest activity whose slot belongs to another profile by now: starts it again in the right one. */
class LostActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Envelope.open(intent)?.let { startActivity(TrampolineActivity.intent(this, it)) }
        finishAndRemoveTask()
    }
}
