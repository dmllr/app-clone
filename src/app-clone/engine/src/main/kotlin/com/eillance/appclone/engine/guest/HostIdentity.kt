package com.eillance.appclone.engine.guest

import android.content.AttributionSource
import android.content.Context
import android.content.ContextWrapper
import android.os.Process
import com.eillance.appclone.engine.reflect.write

/**
 * The system checks that the package a caller names belongs to its uid. A guest's contexts keep reporting the guest's
 * package to the guest's code, but name the host in what they send out.
 */
internal object HostIdentity {
    fun apply(context: Context, hostPackage: String) {
        var base = context
        while (base is ContextWrapper) base = base.baseContext ?: return
        base.write("mBasePackageName", hostPackage)
        base.write("mOpPackageName", hostPackage)
        base.write("mAttributionSource", AttributionSource.Builder(Process.myUid()).setPackageName(hostPackage).build())
        base.contentResolver.write("mPackageName", hostPackage)
    }
}
