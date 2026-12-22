package com.eillance.appclone.engine.hook

import android.os.storage.StorageVolume
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.reflect.write
import com.eillance.appclone.engine.reflect.writeIfPresent

/** Gives every profile shared storage of its own, by moving the root of the volumes the guest sees. */
internal object StorageTranslator : ServiceTranslator {
    override fun invoke(guest: Guest, call: ServiceCall): Any? {
        val result = IdentityTranslator.invoke(guest, call)
        val root = guest.externalDir
        if (call.name == "getVolumeList" && root != null) {
            (result as Array<*>).filterIsInstance<StorageVolume>().filter { it.isPrimary }.forEach { volume ->
                volume.write("mPath", root)
                volume.writeIfPresent("mInternalPath", root)
            }
        }
        return result
    }
}
