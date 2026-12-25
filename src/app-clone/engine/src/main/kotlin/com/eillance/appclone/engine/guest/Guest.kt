package com.eillance.appclone.engine.guest

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.engine.stub.StubNames
import com.eillance.appclone.engine.stub.StubPlan
import java.io.File

/** The app that runs in this process, and what the hooks need to know about it. */
class Guest internal constructor(
    val profile: Profile,
    val slot: Int,
    /** The host's own context; its package manager is the one from before the hooks. */
    val host: Context,
    val packageInfo: PackageInfo,
    val appInfo: ApplicationInfo,
    /** `android.app.LoadedApk` of the guest. The framework itself only keeps a weak reference. */
    internal val loadedApk: Any,
    val externalDir: File?,
    internal val languages: GuestLanguages,
    internal val configuration: GuestConfiguration,
    private val plan: StubPlan,
) {
    val packageName: String get() = profile.packageName
    val hostPackage: String get() = host.packageName

    lateinit var application: Application
        internal set

    private val activities = packageInfo.activities.orEmpty().associateBy { it.name }
    private val services = packageInfo.services.orEmpty().associateBy { it.name }

    val authorities: Set<String> = packageInfo.providers.orEmpty().flatMapTo(HashSet()) { it.authority.orEmpty().split(';') }

    /** Permissions the guest declares itself. The host does not hold them, though the guest expects to. */
    fun ownsPermission(name: String?): Boolean =
        name != null && packageInfo.permissions.orEmpty().any { it.name == name }

    fun activity(className: String): ActivityInfo? = activities[className]

    fun service(className: String): ServiceInfo? = services[className]

    /** The guest activity [intent] starts, or null when it leads out of the guest. */
    fun resolveActivity(intent: Intent): ActivityInfo? {
        intent.component?.let { return if (it.packageName == packageName) activity(it.className) else null }
        val match = host.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
            ?: if (intent.`package` == packageName) host.packageManager.resolveActivity(intent, 0)?.activityInfo else null
        return match?.takeIf { it.packageName == packageName }?.let { activity(it.name) }
    }

    fun resolveService(intent: Intent): ServiceInfo? {
        intent.component?.let { return if (it.packageName == packageName) service(it.className) else null }
        val match = host.packageManager.resolveService(intent, 0)?.serviceInfo
        return match?.takeIf { it.packageName == packageName }?.let { service(it.name) }
    }

    /** What the system knows [component] of the guest as: an activity runs under the name of its stub. */
    fun hostComponent(component: ComponentName): ComponentName {
        val activity = activity(component.className) ?: return ComponentName(hostPackage, component.className)
        val (kind, index) = plan.stubFor(activity)
        return StubNames.activity(host, slot, kind, index)
    }

    /** Wraps [intent] for the stub that stands for [activity]. */
    fun activityIntent(intent: Intent, activity: ActivityInfo): Intent {
        val (kind, index) = plan.stubFor(activity)
        val inner = Intent(intent).setComponent(ComponentName(packageName, activity.name))
        return Envelope(profile.id, inner, Envelope.Action.ACTIVITY)
            .seal(Intent().setComponent(StubNames.activity(host, slot, kind, index)))
    }

    fun isSelfTargeted(intent: Intent): Boolean =
        intent.component?.let { it.packageName == packageName } ?: (intent.`package` == packageName)
}
