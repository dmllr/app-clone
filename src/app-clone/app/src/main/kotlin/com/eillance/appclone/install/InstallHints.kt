package com.eillance.appclone.install

import android.content.Context
import androidx.core.content.edit

/** Remembers whether the user has read what Android and Play Protect ask before they install a clone. */
class InstallHints(private val context: Context, storeName: String = "install-hints") {
    private val store = context.getSharedPreferences(storeName, Context.MODE_PRIVATE)

    var wereRead: Boolean
        get() = store.getBoolean(READ, false)
        set(value) = store.edit { putBoolean(READ, value) }

    /** Android asks for this permission once, in its settings. */
    fun needPermission(): Boolean = !context.packageManager.canRequestPackageInstalls()

    private companion object {
        const val READ = "read"
    }
}
