package com.eillance.appclone.probe

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import kotlin.concurrent.thread

/** Runs one [DemoFeature] at a time in the foreground, until it is done or the user stops it. */
class DemoService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var work: Thread? = null

    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent, flags: Int, startId: Int): Int {
        val feature = DemoFeature.valueOf(intent.getStringExtra(FEATURE)!!)
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Running features", NotificationManager.IMPORTANCE_LOW))
        startForeground(NOTIFICATION, notification(feature), feature.type)
        state = State(feature, "")
        work?.interrupt()
        work = thread(name = "demo") {
            val self = Thread.currentThread()
            feature.run(this, { !self.isInterrupted }) { progress -> main.post { if (work === self) state = State(feature, progress) } }
            main.post { if (work === self) stopSelf() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        work?.interrupt()
        work = null
        state = null
    }

    private fun notification(feature: DemoFeature): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, DemoActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_probe_foreground)
            .setContentTitle(feature.running).setContentText("Tap to open and stop it").setContentIntent(open).setOngoing(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).build()
    }

    data class State(val feature: DemoFeature, val progress: String)

    companion object {
        private const val CHANNEL = "demo"
        private const val NOTIFICATION = 9
        private const val FEATURE = "feature"

        /** What is running, for the activity. Main thread only. */
        var state: State? = null
            private set(value) {
                field = value
                onChange?.invoke()
            }
        var onChange: (() -> Unit)? = null

        fun intent(context: Context, feature: DemoFeature): Intent = Intent(context, DemoService::class.java).putExtra(FEATURE, feature.name)
    }
}
