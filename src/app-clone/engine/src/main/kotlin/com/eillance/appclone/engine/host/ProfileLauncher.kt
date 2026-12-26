package com.eillance.appclone.engine.host

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.engine.ProfileStore
import com.eillance.appclone.engine.guest.Envelope
import com.eillance.appclone.engine.hook.NotificationTranslator
import com.eillance.appclone.engine.hook.ProfileJobs
import com.eillance.appclone.engine.stub.StubNames
import com.eillance.appclone.engine.stub.StubPlan
import java.io.File
import java.util.zip.ZipFile

/** Starts, stops and removes profiles. Main process only. */
class ProfileLauncher(private val context: Context) {
    private val packages = context.packageManager
    private val slots = SlotAllocator(context)
    private val store = ProfileStore(context)
    private val consent = ContainerConsent(context)

    /** Why an app cannot run as a profile. */
    enum class Obstacle { NOT_INSTALLED, NO_LAUNCHER_ACTIVITY, ONLY_32_BIT, REFUSES_CONTAINERS }

    fun obstacle(packageName: String): Obstacle? {
        val info = try {
            packages.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return Obstacle.NOT_INSTALLED
        }
        return when {
            consent.isRefusedBy(packageName) -> Obstacle.REFUSES_CONTAINERS
            packages.getLaunchIntentForPackage(packageName) == null -> Obstacle.NO_LAUNCHER_ACTIVITY
            isOnly32Bit(listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()) -> Obstacle.ONLY_32_BIT
            else -> null
        }
    }

    /** Opens the profile's app, or brings it back to the front. Returns the obstacle if there is one. */
    fun launch(profile: Profile): Obstacle? {
        obstacle(profile.packageName)?.let { return it }
        val intent = packages.getLaunchIntentForPackage(profile.packageName) ?: return Obstacle.NO_LAUNCHER_ACTIVITY
        start(Envelope(profile.id, intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED), Envelope.Action.ACTIVITY))
        return null
    }

    /** Blocks until the process of the profile has ended; not for the main thread. */
    fun stop(profileId: Int) = slots.evict(profileId)

    fun running(): Set<Int> = slots.runningProfiles()

    /** Stops the profile and deletes everything it owns. Blocks; not for the main thread. */
    fun delete(profileId: Int) {
        stop(profileId)
        ProfileJobs.cancelAll(context, profileId)
        val notifications = context.getSystemService(NotificationManager::class.java)
        val prefix = NotificationTranslator.prefix(profileId)
        notifications.activeNotifications.filter { it.tag?.startsWith(prefix) == true }.forEach { notifications.cancel(it.tag, it.id) }
        notifications.notificationChannels.filter { it.id.startsWith(prefix) }.forEach { notifications.deleteNotificationChannel(it.id) }
        store.delete(profileId)
    }

    /** Starts the activity in [envelope], whose intent names a component of the profile's app. */
    internal fun start(envelope: Envelope) {
        val profile = store.find(envelope.profileId) ?: return
        val component = envelope.intent.component ?: return
        val activity = packages.getActivityInfo(ComponentName(profile.packageName, component.className), PackageManager.MATCH_DISABLED_COMPONENTS)
        val slot = checkNotNull(slots.acquire(profile.id, mayStopOthers = true))
        val (kind, index) = StubPlan.of(context, profile.packageName).stubFor(activity)
        context.startActivity(envelope.seal(Intent().setComponent(StubNames.activity(context, slot, kind, index))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** The slot in which to run [profileId] in the background, or null if it is deleted or would displace another. */
    internal fun backgroundSlot(profileId: Int): Int? = store.find(profileId)?.let { slots.acquire(it.id, mayStopOthers = false) }

    private fun isOnly32Bit(apks: List<String>): Boolean {
        val abis = apks.map(::File).filter(File::exists).flatMapTo(HashSet()) { apk ->
            ZipFile(apk).use { zip -> zip.entries().asSequence().mapNotNull { NATIVE_LIBRARY.matchEntire(it.name)?.groupValues?.get(1) }.toSet() }
        }
        return abis.isNotEmpty() && android.os.Build.SUPPORTED_64_BIT_ABIS.none { it in abis }
    }

    private companion object {
        val NATIVE_LIBRARY = Regex("""lib/([^/]+)/[^/]+\.so""")
    }
}
