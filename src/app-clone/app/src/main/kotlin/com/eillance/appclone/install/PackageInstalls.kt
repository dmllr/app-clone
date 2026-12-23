package com.eillance.appclone.install

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Installs and removes packages with Android's own installer, which asks the user where it has to. */
class PackageInstalls(private val context: Context) {
    private val installer = context.packageManager.packageInstaller

    /** Installs [apks], the parts of one app. Updating an app this app installed needs no confirmation. */
    @Throws(IOException::class)
    suspend fun install(packageName: String, apks: List<File>): InstallResult {
        val sessionId = withContext(Dispatchers.IO) { stage(packageName, apks) }
        return try {
            awaitStatus { sender -> installer.openSession(sessionId).use { it.commit(sender) } }
        } finally {
            if (installer.getSessionInfo(sessionId) != null) abandon(sessionId)
        }
    }

    /** A session can end by itself between the look at it and this call. Some releases then deny that it belongs to this app. */
    internal fun abandon(sessionId: Int) {
        try {
            installer.abandonSession(sessionId)
        } catch (e: SecurityException) {
            Log.i(TAG, "Session $sessionId had already ended", e)
        }
    }

    suspend fun uninstall(packageName: String): InstallResult = awaitStatus { installer.uninstall(packageName, it) }

    private fun stage(packageName: String, apks: List<File>): Int {
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setSize(apks.sumOf(File::length))
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                for (apk in apks) {
                    session.openWrite(apk.name, 0, apk.length()).use { out ->
                        apk.inputStream().use { it.copyTo(out, BUFFER_SIZE) }
                        session.fsync(out)
                    }
                }
            }
        } catch (e: IOException) {
            installer.abandonSession(sessionId)
            throw e
        }
        return sessionId
    }

    private suspend fun awaitStatus(start: (IntentSender) -> Unit): InstallResult = suspendCancellableCoroutine { continuation ->
        val action = "${context.packageName}.INSTALL.${UUID.randomUUID()}"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    val confirmation = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                    confirmation?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    return
                }
                context.unregisterReceiver(this)
                if (continuation.isActive) continuation.resume(result(status, intent))
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        continuation.invokeOnCancellation { context.unregisterReceiver(receiver) }
        // The installer adds the outcome to the intent, so it has to stay mutable.
        val pending = PendingIntent.getBroadcast(context, 0, Intent(action).setPackage(context.packageName), PendingIntent.FLAG_MUTABLE)
        start(pending.intentSender)
    }

    private fun result(status: Int, intent: Intent): InstallResult = when (status) {
        PackageInstaller.STATUS_SUCCESS -> InstallResult.Success
        PackageInstaller.STATUS_FAILURE_ABORTED -> InstallResult.Cancelled
        else -> InstallResult.Failure(intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "status $status")
    }

    private companion object {
        const val TAG = "PackageInstalls"
        const val BUFFER_SIZE = 1 shl 20
    }
}
