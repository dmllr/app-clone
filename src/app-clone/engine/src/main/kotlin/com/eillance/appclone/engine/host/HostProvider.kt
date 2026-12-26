package com.eillance.appclone.engine.host

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Bundle
import com.eillance.appclone.engine.ProfileStore

/** Lets slot processes ask the main process who may use a slot. */
class HostProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != METHOD_CLAIM || extras == null) return super.call(method, arg, extras)
        val host = requireNotNull(context)
        val profileId = extras.getInt(PROFILE)
        // Jobs of a deleted profile may still arrive, and an update of the app may have brought its refusal.
        val profile = ProfileStore(host).find(profileId)
        val granted = profile != null && !ContainerConsent(host).isRefusedBy(profile.packageName) &&
            SlotAllocator(host).claim(extras.getInt(SLOT), profileId)
        return Bundle().apply { putBoolean(GRANTED, granted) }
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?) = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    internal companion object {
        private const val METHOD_CLAIM = "claim"
        private const val SLOT = "slot"
        private const val PROFILE = "profile"
        private const val GRANTED = "granted"

        fun claim(context: Context, slot: Int, profileId: Int): Boolean {
            val extras = Bundle().apply {
                putInt(SLOT, slot)
                putInt(PROFILE, profileId)
            }
            val uri = Uri.parse("content://${context.packageName}.host")
            return context.contentResolver.call(uri, METHOD_CLAIM, null, extras)?.getBoolean(GRANTED) == true
        }
    }
}
