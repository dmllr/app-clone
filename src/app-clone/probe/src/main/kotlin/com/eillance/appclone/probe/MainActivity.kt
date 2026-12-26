package com.eillance.appclone.probe

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Application
import android.app.LocaleManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.IBinder
import android.os.LocaleList
import android.os.PersistableBundle
import android.os.SystemClock
import android.security.NetworkSecurityPolicy
import android.util.Log
import android.view.View
import android.view.autofill.AutofillManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.net.InetAddress
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Runs every check once per start, and shows and logs one `name=OK|FAIL detail` line for each. If a file named `idle` is in its
 * external directory, it only reports its languages and size; if one named `back` is there, it opens [WindowActivity] and leaves it open.
 * One named `demo` makes it open [DemoActivity] instead of running anything.
 * One named `service` makes it start a service that stays in the foreground.
 */
class MainActivity : Activity() {
    private lateinit var output: TextView
    private val lines = ArrayList<String>()
    private var isWaiting = false
    private var language = ""
    private var chosenLanguage: String? = null
    private val start = Runnable(::startChecks)

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (File(getExternalFilesDir(null), "demo").exists()) {
            startActivity(Intent(this, DemoActivity::class.java))
            return finish()
        }
        output = TextView(this).apply { textSize = 12f; setPadding(24, 120, 24, 24) }
        setContentView(ScrollView(this).apply { addView(output) })
        isWaiting = state?.getBoolean(WAITING) ?: true
        language = languageOf(resources.configuration)
        if (!isWaiting) {
            Signals.send("recreated", resources.configuration.orientation.toString())
            Signals.send("recreated-language", language)
            output.post { Signals.send("recreated-size", ScreenSize.verdict(this)) }
        }
        if (idle.exists()) {
            output.postDelayed(::reportLanguages, 700)
            output.postDelayed(::reportSize, 2_500)
        }
        if (back.exists() && back.delete()) startActivity(Intent(this, WindowActivity::class.java).putExtra(WindowActivity.STAY, true))
        if (File(getExternalFilesDir(null), "service").exists()) {
            createChannel()
            startForegroundService(Intent(this, ProbeService::class.java).setAction("stay"))
        }
    }

    /** Tells the languages of the activity and of the process, once the activity has settled. */
    private fun reportLanguages() = report("languages.txt", "${languageOf(resources.configuration)} ${Locale.getDefault().language}")

    /** Later than the languages: after a turn, the system takes more than a second to put its bars in place. */
    private fun reportSize() = report("size.txt", ScreenSize.verdict(this))

    private val idle get() = File(getExternalFilesDir(null), "idle")
    private val back get() = File(getExternalFilesDir(null), "back")

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val changed = languageOf(newConfig)
        if (changed != language) Signals.send("language", changed)
        language = changed
    }

    private fun languageOf(configuration: Configuration): String = configuration.locales[0].language

    override fun onSaveInstanceState(state: Bundle) {
        super.onSaveInstanceState(state)
        state.putBoolean(WAITING, isWaiting)
    }

    /**
     * The system may recreate the activity right after its app was installed, or when the screen turns back from the
     * orientation of the app before. The checks belong to the one that stays.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        output.removeCallbacks(start)
        if (hasFocus && isWaiting && !idle.exists()) output.postDelayed(start, 1_000)
    }

    override fun onDestroy() {
        if (::output.isInitialized) output.removeCallbacks(start)
        super.onDestroy()
    }

    private fun startChecks() {
        isWaiting = false
        thread(name = "checks") { runChecks() }
    }

    private fun check(name: String, block: () -> String) {
        val line = try {
            "$name=OK ${block()}"
        } catch (e: Throwable) {
            Log.w(TAG, name, e)
            "$name=FAIL $e"
        }
        Log.i(TAG, line)
        lines += line
        runOnUiThread { output.append(line + "\n") }
    }

    private fun runChecks() {
        check("package") { "$packageName ${application.javaClass.simpleName} created=${ProbeApplication.created}" }
        check("process") { Application.getProcessName().also { require(it == packageName) { it } } }
        check("launches") {
            val preferences = getSharedPreferences("probe", MODE_PRIVATE)
            val count = preferences.getInt("launches", 0) + 1
            require(preferences.edit().putInt("launches", count).commit())
            "$count in $dataDir"
        }
        check("database") {
            openOrCreateDatabase("probe.db", MODE_PRIVATE, null).use { it.execSQL("CREATE TABLE IF NOT EXISTS t(x)"); it.path }
        }
        check("external") {
            val file = File(requireNotNull(getExternalFilesDir(null)), "probe.txt").apply { writeText("x") }
            "$file on ${Environment.getExternalStorageDirectory()}"
        }
        check("resources") {
            require(resources.getIdentifier("app_name", "string", packageName) == R.string.app_name)
            require(resources.getIdentifier("app_name", "string", BuildConfig.APPLICATION_ID) == R.string.app_name)
            getString(R.string.app_name)
        }
        check("signature") {
            val info = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            "${info.signingInfo!!.apkContentsSigners.size} dataDir=${info.applicationInfo!!.dataDir}"
                .also { require(info.applicationInfo!!.dataDir == dataDir.path) { it } }
        }
        for ((name, authority) in listOf("provider-const" to "${BuildConfig.APPLICATION_ID}.data", "provider-derived" to "$packageName.data")) {
            check(name) {
                contentResolver.query(Uri.parse("content://$authority/x"), null, null, null, null)!!.use {
                    it.moveToFirst()
                    it.getString(0).also { dir -> require(dir == dataDir.path) { dir } }
                }
            }
        }
        check("fileprovider") {
            val file = File(filesDir, "shared.txt").apply { writeText("hello") }
            val uri = FileProvider.getUriForFile(this, getString(R.string.files_authority), file)
            contentResolver.openInputStream(uri)!!.use { it.reader().readText() } + " $uri"
        }
        check("own-permission") {
            require(checkSelfPermission("$packageName.OWN") == PackageManager.PERMISSION_GRANTED)
            "granted"
        }
        check("service") {
            startService(Intent(this, ProbeService::class.java).putExtra("value", "hi"))
            Signals.await("service") + " destroyed=" + Signals.await("destroyed")
        }
        check("bind") { bind() }
        check("dynamic-receiver") {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) = Signals.send("dynamic", intent.action!!)
            }
            ContextCompat.registerReceiver(this, receiver, IntentFilter("probe.LOCAL"), ContextCompat.RECEIVER_NOT_EXPORTED)
            sendBroadcast(Intent("probe.LOCAL").setPackage(packageName))
            Signals.await("dynamic").also { unregisterReceiver(receiver) }
        }
        check("manifest-receiver") {
            sendBroadcast(Intent(this, ProbeReceiver::class.java).putExtra("signal", "manifest"))
            Signals.await("manifest")
        }
        check("alarm") {
            val intent = Intent(this, ProbeReceiver::class.java).putExtra("signal", "alarm")
            val pending = PendingIntent.getBroadcast(this, 1, intent, PendingIntent.FLAG_IMMUTABLE)
            getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis(), pending)
            Signals.await("alarm", 20)
        }
        check("job") {
            val extras = PersistableBundle().apply { putString("value", "v") }
            val job = JobInfo.Builder(11, ComponentName(this, ProbeJob::class.java)).setExtras(extras).setOverrideDeadline(0).build()
            val scheduler = getSystemService(JobScheduler::class.java)
            require(scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS)
            Signals.await("job", 20).also { require(it == "11:v") { it } }
        }
        check("notification") { notifyOnce() }
        check("foreground-service") {
            startForegroundService(Intent(this, ProbeService::class.java).setAction("foreground"))
            Signals.await("foreground")
        }
        check("foreground-service-again") {
            // Each start meets the end of the service before it.
            repeat(30) {
                startForegroundService(Intent(this, ProbeService::class.java).setAction("foreground"))
                Signals.await("foreground")
            }
            "30 times"
        }
        check("foreground-service-special") { runSpecialService() }
        check("activity-result") {
            runOnUiThread { startActivityForResult(Intent(this, ResultActivity::class.java).putExtra("value", "ping"), 5) }
            Signals.await("result").also { require(it == "ping") { it } }
        }
        check("single-top") {
            runOnUiThread { startActivity(Intent(this, TopActivity::class.java)) }
            "${Signals.await("top")} ${Signals.await("top")}".also { require(it == "create new") { it } }
        }
        check("edge-to-edge") {
            runOnUiThread { startActivity(Intent(this, WindowActivity::class.java)) }
            val (top, statusBar) = Signals.await("window").split(' ').map(String::toInt)
            val isEnforced = Build.VERSION.SDK_INT >= 35 && applicationInfo.targetSdkVersion >= 35
            require(statusBar > 0) { "no status bar" }
            require(top == if (isEnforced) 0 else statusBar) { "content at $top, status bar $statusBar, enforced=$isEnforced" }
            "content at $top"
        }
        check("screen-size") { ScreenSize.verdict(this).also { require(it.startsWith("OK")) { it } } }
        check("format-rules") {
            val isStrict = Build.VERSION.SDK_INT >= 35 && applicationInfo.targetSdkVersion >= 35
            val refused = runCatching { String.format("%0\$s", "x") }.isFailure
            require(refused == isStrict) { "refused=$refused strict=$isStrict" }
            "strict=$isStrict"
        }
        check("settings-provider") {
            android.provider.Settings.Global.getString(contentResolver, android.provider.Settings.Global.DEVICE_NAME) ?: "unset"
        }
        check("network") { InetAddress.getByName("example.com").hostAddress!! }
        check("network-rules") {
            val policy = NetworkSecurityPolicy.getInstance()
            require(policy.isCleartextTrafficPermitted("127.0.0.1")) { "127.0.0.1 is refused" }
            require(!policy.isCleartextTrafficPermitted("example.com")) { "example.com is permitted" }
            "own"
        }
        check("text-field") { focusTextField() }
        check("webview") { web() }
        check("language") { chooseLanguage() }
        check("rotation") {
            // The app before may have left the screen in either orientation.
            val isPortrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
            val request = if (isPortrait) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            val expected = if (isPortrait) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
            runOnUiThread { requestedOrientation = request }
            Signals.await("recreated").also { require(it == expected.toString()) { it } }
        }
        check("language-after-rotation") {
            val expected = chosenLanguage ?: language
            Signals.await("recreated-language").also { require(it == expected) { "$it instead of $expected" } }
        }
        check("screen-size-after-rotation") { Signals.await("recreated-size").also { require(it.startsWith("OK")) { it } } }
        check("permissions") {
            val state = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            "notifications=$state"
        }
        Log.i(TAG, "done")
        report("results.txt", lines.joinToString("\n"))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        Signals.send("result", data?.getStringExtra("echo") ?: "none")
    }

    private fun bind(): String {
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) =
                Signals.send("bound", (service as? ProbeService.Handle)?.owner ?: "foreign binder")

            override fun onServiceDisconnected(name: ComponentName) = Unit
        }
        require(bindService(Intent(this, ProbeService::class.java), connection, BIND_AUTO_CREATE))
        return Signals.await("bound").also { unbindService(connection); require(it == packageName) { it } }
    }

    private fun createChannel() = getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel(CHANNEL, "Probe", NotificationManager.IMPORTANCE_LOW))

    private fun notifyOnce(): String {
        val manager = getSystemService(NotificationManager::class.java)
        createChannel()
        require(manager.getNotificationChannel(CHANNEL).id == CHANNEL)
        val tap = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_probe_foreground)
            .setContentTitle("Probe").setContentText(packageName).setContentIntent(tap).build()
        manager.notify("tag", 3, notification)
        Thread.sleep(700)
        return manager.activeNotifications.joinToString { "${it.tag}/${it.id}" }
    }

    /** The service must live on, and its notification must go with it, even where its type is not available. */
    private fun runSpecialService(): String {
        val service = Intent(this, SpecialService::class.java)
        val manager = getSystemService(NotificationManager::class.java)
        fun isShown() = manager.activeNotifications.any { it.id == SpecialService.NOTIFICATION }
        startForegroundService(service)
        Signals.await("special").also { require(it == "started") { it } }
        Thread.sleep(1_000)
        val wasShown = isShown()
        require(wasShown == manager.areNotificationsEnabled()) { "shown=$wasShown" }
        require(stopService(service)) { "it did not live on" }
        Signals.await("special").also { require(it == "destroyed") { it } }
        Thread.sleep(500)
        require(!isShown()) { "the notification stayed" }
        return "shown=$wasShown"
    }

    /** Focus starts an autofill session, for which the main thread waits. A refused one costs it five seconds. */
    private fun focusTextField(): String {
        val started = SystemClock.uptimeMillis()
        runOnUiThread {
            val field = EditText(this).apply { setAutofillHints(View.AUTOFILL_HINT_USERNAME) }
            (output.parent as ScrollView).run {
                removeAllViews()
                addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; addView(field); addView(output) })
            }
            // Autofill ignores views without a size.
            field.post {
                field.requestFocus()
                field.post { Signals.send("focused", field.hasFocus().toString()) }
            }
        }
        require(Signals.await("focused", 15).toBoolean()) { "no focus" }
        val duration = SystemClock.uptimeMillis() - started
        require(duration < 3_000) { "the main thread stood still for $duration ms" }
        return "$duration ms, autofill enabled=${getSystemService(AutofillManager::class.java)?.isEnabled}"
    }

    /** Reports the languages the app went through: a choice from an earlier start is taken back first. */
    private fun chooseLanguage(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return "not for a single app on this release"
        val manager = getSystemService(LocaleManager::class.java)
        val before = language
        Locale.getDefault().language.also { require(it == before) { "the default is $it instead of $before" } }
        val languages = arrayListOf(before)
        if (!manager.applicationLocales.isEmpty) {
            manager.applicationLocales = LocaleList.getEmptyLocaleList()
            languages += Signals.await("language")
        }
        val chosen = if (before == "ja") "ko" else "ja"
        chosenLanguage = chosen
        manager.applicationLocales = LocaleList.forLanguageTags(chosen)
        Signals.await("language").also { require(it == chosen) { "the activity got $it" } }
        manager.applicationLocales.toLanguageTags().also { require(it == chosen) { "the system answers $it" } }
        languageOf(application.resources.configuration).also { require(it == chosen) { "the application got $it" } }
        Locale.getDefault().language.also { require(it == chosen) { "the default is $it" } }
        return (languages + chosen).joinToString(" ")
    }

    private fun web(): String {
        runOnUiThread {
            val web = WebView(this)
            web.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) = Signals.send("web", view.title.orEmpty())
            }
            web.loadDataWithBaseURL("https://probe.invalid/", "<title>loaded</title>", "text/html", "utf-8", null)
        }
        return Signals.await("web", 20)
    }

    companion object {
        const val TAG = "Probe"
        const val CHANNEL = "probe"
        const val WAITING = "waiting"
    }
}
