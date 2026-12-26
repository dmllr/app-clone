package com.eillance.appclone.probe

import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.app.job.JobParameters
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.IBinder

class ProbeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Signals.send(intent.getStringExtra("signal") ?: "receiver", context.packageName)
        pending.finish()
    }
}

class ProbeService : Service() {
    class Handle(val owner: String) : Binder()

    override fun onBind(intent: Intent): IBinder = Handle(packageName)

    private fun enterForeground() = startForeground(
        7, Notification.Builder(this, MainActivity.CHANNEL).setSmallIcon(R.drawable.ic_probe_foreground).setContentTitle("Foreground").build(),
    )

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stay") {
            enterForeground()
            report("service.txt", "in the foreground")
            return START_NOT_STICKY
        }
        if (intent?.action == "foreground") {
            enterForeground()
            val shown = getSystemService(NotificationManager::class.java) != null
            stopForeground(STOP_FOREGROUND_REMOVE)
            Signals.send("foreground", shown.toString())
        } else {
            Signals.send("service", intent?.getStringExtra("value") ?: "none")
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onDestroy() = Signals.send("destroyed", "yes")
}

/** Stays in the foreground, with a type that a build of App Clone may not have, until it is stopped. */
class SpecialService : Service() {
    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notification.Builder(this, MainActivity.CHANNEL)
            .setSmallIcon(R.drawable.ic_probe_foreground).setContentTitle("Special")
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).build()
        Signals.send("special", runCatching { startForeground(NOTIFICATION, notification) }.exceptionOrNull()?.toString() ?: "started")
        return START_NOT_STICKY
    }

    override fun onDestroy() = Signals.send("special", "destroyed")

    companion object {
        const val NOTIFICATION = 8
    }
}

class ProbeJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Signals.send("job", "${params.jobId}:${params.extras.getString("value")}")
        jobFinished(params, false)
        return true
    }

    override fun onStopJob(params: JobParameters) = false
}

class DataProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?) =
        MatrixCursor(arrayOf("dir")).apply { addRow(arrayOf(context!!.dataDir.path)) }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
}

class ResultActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setResult(RESULT_OK, Intent().putExtra("echo", intent.getStringExtra("value")))
        finish()
    }
}

class TopActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Signals.send("top", "create")
        startActivity(Intent(this, TopActivity::class.java))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Signals.send("top", "new")
        finish()
    }
}
