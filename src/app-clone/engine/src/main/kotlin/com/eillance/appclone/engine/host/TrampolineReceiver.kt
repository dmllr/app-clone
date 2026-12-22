package com.eillance.appclone.engine.host

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.eillance.appclone.engine.guest.Envelope
import com.eillance.appclone.engine.stub.StubProvider
import kotlin.concurrent.thread

/** Takes alarms and other pending broadcasts of guests, and starts the profile to receive them. */
class TrampolineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val envelope = Envelope.open(intent) ?: return
        val pending = goAsync()
        thread(name = "deliver") {
            try {
                val slot = ProfileLauncher(context).backgroundSlot(envelope.profileId)
                val delivered = slot != null && StubProvider.deliver(context, slot, envelope)
                if (!delivered) Log.w(TAG, "Profile ${envelope.profileId} did not take ${envelope.intent}")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "TrampolineReceiver"

        internal fun intent(context: Context, envelope: Envelope): Intent =
            envelope.seal(Intent(context, TrampolineReceiver::class.java))
    }
}
