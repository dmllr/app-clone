package com.eillance.appclone.engine.hook

import android.content.pm.PackageManager
import com.eillance.appclone.engine.guest.Guest

/** A guest holds what the host was granted, and the permissions it declares itself. */
internal object PermissionTranslator : ServiceTranslator {
    override fun invoke(guest: Guest, call: ServiceCall): Any? {
        val asksForGrant = call.name.startsWith("check") && call.method.returnType == Int::class.javaPrimitiveType
        if (asksForGrant && call.arguments.any { it is String && guest.ownsPermission(it) }) return PackageManager.PERMISSION_GRANTED
        return IdentityTranslator.invoke(guest, call)
    }
}
