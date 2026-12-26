package com.eillance.appclone.engine.guest

import android.content.pm.ServiceInfo
import android.os.Build

/** Chooses what the stub service is in the foreground for, on behalf of a guest's service. */
internal object ForegroundTypes {
    private const val NONE = 0

    /**
     * The types to name to the system, or null if the host may not run this service in the foreground: from Android 14 on
     * every foreground service needs a type that its manifest declares.
     *
     * Without a type from the guest the system would take the stub's, which are all there are, and ask for the permissions
     * of each.
     */
    fun choose(requested: Int, declaredByGuest: Int, declaredByHost: Int, sdk: Int): Int? {
        val needsType = sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val wanted = when {
            requested != ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST && requested != NONE -> requested
            declaredByGuest != NONE -> declaredByGuest
            needsType -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            else -> NONE
        }
        val shared = wanted and declaredByHost
        return if (shared == NONE && needsType) null else shared
    }
}
