package com.eillance.appclone.engine.guest

import android.app.Application
import android.app.Instrumentation
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.engine.ProfileStore
import com.eillance.appclone.engine.hook.ServiceHooks
import com.eillance.appclone.engine.host.HostProvider
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.reflect.write
import com.eillance.appclone.engine.reflect.writeIfPresent
import com.eillance.appclone.engine.stub.StubPlan
import java.util.concurrent.FutureTask
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Turns a slot process into the process of a guest: once, for the first component that arrives.
 *
 * The guest gets a `LoadedApk` made from its installed package, so that the framework loads its original code and
 * resources, with the data directory of the profile in place of its own.
 */
object GuestRuntime {
    private const val TAG = "GuestRuntime"

    private lateinit var host: Context
    private var slot = -1

    @Volatile
    var guest: Guest? = null
        private set

    internal val activityThread: Any by lazy {
        val type = Reflection.type("android.app.ActivityThread")
        checkNotNull(Reflection.invoke(type, null, "currentActivityThread"))
    }

    /** Prepares a slot process, before any of its components exists. */
    fun attach(context: Context, slot: Int) {
        host = context
        this.slot = slot
        // The host's package manager must exist before the hooks, to see the system as it is.
        context.packageManager
        HiddenApiBypass.addHiddenApiExemptions("")
        ServiceHooks.install(context)
        LaunchInterceptor.install()
    }

    /** Boots the guest of [profileId], and tells whether this process runs it. Main thread only. */
    fun ensure(profileId: Int): Boolean {
        check(Looper.myLooper() == Looper.getMainLooper()) { "Guests boot on the main thread" }
        guest?.let { return it.profile.id == profileId }
        if (!HostProvider.claim(host, slot, profileId)) return false
        val profile = ProfileStore(host).find(profileId) ?: return false
        return try {
            boot(profile)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "${profile.packageName} is not installed any more", e)
            false
        }
    }

    /** Runs [block] on the main thread and waits for its result. */
    fun <T> onMainThread(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        val task = FutureTask(block)
        Handler(Looper.getMainLooper()).post(task)
        return task.get()
    }

    private fun boot(profile: Profile) {
        val packageInfo = packageInfo(profile.packageName)
        val appInfo = ApplicationInfo(packageInfo.applicationInfo).also { isolate(it, profile) }
        val loadedApk = loadedApk(appInfo)
        val languages = GuestLanguages(host, profile.id)
        val booted = Guest(
            profile, slot, host, packageInfo, appInfo, loadedApk,
            ProfileStore(host).externalDir(profile.id)?.apply { mkdirs() },
            languages,
            GuestConfiguration(languages, GuestScreen(host, appInfo.targetSdkVersion)),
            StubPlan.of(host, profile.packageName),
        )
        packageInfo.activities?.forEach { it.applicationInfo = appInfo }
        packageInfo.services?.forEach { it.applicationInfo = appInfo }
        packageInfo.receivers?.forEach { it.applicationInfo = appInfo }
        packageInfo.providers?.forEach { it.applicationInfo = appInfo }
        guest = booted
        FrameworkCaches.clear()
        bindProcess(booted)
        CompatChanges.follow(appInfo.targetSdkVersion)
        startApplication(booted)
        Log.i(TAG, "Slot $slot runs ${profile.packageName} for profile ${profile.id}")
    }

    private fun packageInfo(packageName: String): PackageInfo {
        // Asked for in parts: together, the components of a large app exceed the size of a transaction.
        fun query(flags: Int) = host.packageManager.getPackageInfo(packageName, flags or PackageManager.MATCH_DISABLED_COMPONENTS)
        return query(PackageManager.GET_META_DATA or PackageManager.GET_SHARED_LIBRARY_FILES or PackageManager.GET_PERMISSIONS).apply {
            activities = query(PackageManager.GET_ACTIVITIES or PackageManager.GET_META_DATA).activities
            services = query(PackageManager.GET_SERVICES or PackageManager.GET_META_DATA).services
            receivers = query(PackageManager.GET_RECEIVERS or PackageManager.GET_META_DATA).receivers
            providers = query(PackageManager.GET_PROVIDERS or PackageManager.GET_META_DATA).providers
        }
    }

    /** Points [info] at the data of [profile]; everything about the code stays. */
    internal fun isolate(info: ApplicationInfo, profile: Profile) {
        val dataDir = ProfileStore(host).dataDir(profile.id).apply { mkdirs() }.path
        info.dataDir = dataDir
        info.deviceProtectedDataDir = dataDir
        info.writeIfPresent("credentialProtectedDataDir", dataDir)
        info.uid = Process.myUid()
    }

    private fun loadedApk(appInfo: ApplicationInfo): Any {
        val compatibility = Reflection.type("android.content.res.CompatibilityInfo")
        val default = Reflection.field(compatibility, "DEFAULT_COMPATIBILITY_INFO").get(null)
        return checkNotNull(activityThread.call("getPackageInfoNoCheck", appInfo, default))
    }

    /** Makes the framework's record of this process name the guest. */
    private fun bindProcess(guest: Guest) {
        val name = guest.appInfo.processName ?: guest.packageName
        checkNotNull(activityThread.read("mBoundApplication")).apply {
            write("appInfo", guest.appInfo)
            write("info", guest.loadedApk)
            write("processName", name)
        }
        Reflection.invoke(Process::class.java, null, "setArgV0", name)
        val runtime = Reflection.type("dalvik.system.VMRuntime")
        Reflection.invoke(runtime, null, "getRuntime")?.call("setTargetSdkVersion", guest.appInfo.targetSdkVersion)
    }

    private fun startApplication(guest: Guest) {
        val instrumentation = GuestInstrumentation(guest)
        instrumentation.write("mThread", activityThread)
        activityThread.write("mInstrumentation", instrumentation)

        guest.configuration.start()
        clearNetworkRules()
        val application = makeApplication(guest.loadedApk)
        guest.application = application
        activityThread.write("mInitialApplication", application)
        guest.configuration.adopt(application)
        applyNetworkRules()
        installProviders(guest)
        GuestReceivers.start(guest)
        instrumentation.callApplicationOnCreate(application)
        ConfigurationRelay.follow(application)
    }

    private fun makeApplication(loadedApk: Any): Application {
        val name = if (Reflection.methods(loadedApk.javaClass, "makeApplicationInner").isEmpty()) "makeApplication" else "makeApplicationInner"
        return loadedApk.call(name, false, null as Instrumentation?) as Application
    }

    /**
     * The process started with the host's rules for cleartext traffic and certificates. The framework reads those of
     * the guest when it makes the application, but only merges them into rules that exist, or fails if both have
     * exceptions for single domains.
     */
    private fun clearNetworkRules() {
        Reflection.invoke(Reflection.type(NETWORK_CONFIG), null, "setDefaultInstance", null)
    }

    /** HTTP clients ask a second object, which still holds the host's rules. */
    private fun applyNetworkRules() {
        val rules = checkNotNull(Reflection.invoke(Reflection.type(NETWORK_CONFIG), null, "getDefaultInstance"))
        val policy = Reflection.constructors(Reflection.type("android.security.net.config.ConfigNetworkSecurityPolicy")).first().newInstance(rules)
        Reflection.invoke(Reflection.type("libcore.net.NetworkSecurityPolicy"), null, "setInstance", policy)
    }

    private fun installProviders(guest: Guest) {
        val providers = guest.packageInfo.providers.orEmpty().filter { it.enabled }.sortedByDescending { it.initOrder }
        if (providers.isNotEmpty()) activityThread.call("installContentProviders", guest.application, providers)
    }

    internal val userId: Int get() = Process.myUid() / UIDS_PER_USER

    private const val UIDS_PER_USER = 100_000
    private const val NETWORK_CONFIG = "android.security.net.config.ApplicationConfig"
}
