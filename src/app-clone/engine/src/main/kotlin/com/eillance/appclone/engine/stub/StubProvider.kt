package com.eillance.appclone.engine.stub

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import com.eillance.appclone.engine.guest.Envelope
import com.eillance.appclone.engine.guest.GuestReceivers
import com.eillance.appclone.engine.guest.GuestRuntime
import com.eillance.appclone.engine.guest.UriBridge

/** The way into a slot: takes deliveries for the guest, and passes other apps through to the guest's providers. */
class StubProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != METHOD_DELIVER) return super.call(method, arg, extras)
        @Suppress("DEPRECATION")
        val envelope = Envelope.open(extras?.getParcelable(EXTRA_ENVELOPE)) ?: return null
        return Bundle().apply { putBoolean(RESULT, GuestRuntime.onMainThread { deliver(envelope) }) }
    }

    private fun deliver(envelope: Envelope): Boolean {
        if (!GuestRuntime.ensure(envelope.profileId)) return false
        val guest = GuestRuntime.guest ?: return false
        when (envelope.action) {
            Envelope.Action.ACTIVITY -> guest.application.startActivity(envelope.intent)
            Envelope.Action.BROADCAST -> GuestReceivers.deliver(guest, envelope.intent)
            Envelope.Action.SERVICE -> guest.application.startService(envelope.intent)
            Envelope.Action.FOREGROUND_SERVICE -> guest.application.startForegroundService(envelope.intent)
        }
        return true
    }

    /** Resolves a bridged [uri]; the guest must be running, because the grant came from it. */
    private fun <T> guestProvider(uri: Uri, block: (android.content.ContentResolver, Uri) -> T): T? {
        val guest = GuestRuntime.guest ?: return null
        val inner = UriBridge.inward(guest, uri) ?: return null
        return block(guest.application.contentResolver, inner)
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? =
        guestProvider(uri) { resolver, inner -> resolver.query(inner, projection, selection, args, order) }

    override fun getType(uri: Uri): String? = guestProvider(uri) { resolver, inner -> resolver.getType(inner) }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? =
        guestProvider(uri) { resolver, inner -> resolver.openFileDescriptor(inner, mode) }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? =
        guestProvider(uri) { resolver, inner -> resolver.openAssetFileDescriptor(inner, mode) }

    override fun openTypedAssetFile(uri: Uri, type: String, options: Bundle?, signal: CancellationSignal?): AssetFileDescriptor? =
        guestProvider(uri) { resolver, inner -> resolver.openTypedAssetFileDescriptor(inner, type, options, signal) }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        guestProvider(uri) { resolver, inner -> resolver.insert(inner, values) }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int =
        guestProvider(uri) { resolver, inner -> resolver.update(inner, values, selection, args) } ?: 0

    override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int =
        guestProvider(uri) { resolver, inner -> resolver.delete(inner, selection, args) } ?: 0

    companion object {
        private const val METHOD_DELIVER = "deliver"
        private const val EXTRA_ENVELOPE = "envelope"
        private const val RESULT = "result"

        /** Hands [envelope] to the guest in [slot], starting it if needed. Blocks; not for the main thread. */
        fun deliver(context: Context, slot: Int, envelope: Envelope): Boolean {
            val uri = Uri.parse("content://${StubNames.authority(context, slot)}")
            val extras = Bundle().apply { putParcelable(EXTRA_ENVELOPE, envelope.seal(Intent())) }
            return context.contentResolver.call(uri, METHOD_DELIVER, null, extras)?.getBoolean(RESULT) == true
        }
    }
}
