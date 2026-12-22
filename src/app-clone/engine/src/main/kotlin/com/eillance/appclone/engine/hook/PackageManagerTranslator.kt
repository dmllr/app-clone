package com.eillance.appclone.engine.hook

import android.content.ComponentName
import android.content.pm.ApplicationInfo
import android.content.pm.ComponentInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Process
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.guest.GuestRuntime
import com.eillance.appclone.engine.reflect.call
import java.util.concurrent.ConcurrentHashMap

/**
 * Shows the guest its own package as installed: the package manager knows the original, whose data directory and uid
 * give way to those of the profile.
 */
internal object PackageManagerTranslator : ServiceTranslator {
    private val GOOGLE_SERVICES = setOf("com.google.android.gms", "com.google.android.gsf", "com.android.vending")

    private val componentStates = ConcurrentHashMap<ComponentName, Int>()

    fun isHidden(guest: Guest, packageName: String?): Boolean = guest.profile.hideGoogleServices && packageName in GOOGLE_SERVICES

    override fun invoke(guest: Guest, call: ServiceCall): Any? = when (call.name) {
        "getPackagesForUid" -> if (call.arguments[0] == Process.myUid()) arrayOf(guest.packageName) else call.proceed()
        "getNameForUid" -> if (call.arguments[0] == Process.myUid()) guest.packageName else call.proceed()
        "getPackageUid" -> if (call.arguments[0] == guest.packageName) Process.myUid() else call.proceed()
        "setComponentEnabledSetting" -> setComponentState(guest, call)
        // A list of settings for the guest's own components; none of them concerns the system.
        "setComponentEnabledSettings", "setApplicationEnabledSetting" -> null
        "getComponentEnabledSetting" -> call.first<ComponentName>()?.let(componentStates::get) ?: call.proceed()
        "notifyDexLoad", "notifyPackageUse", "registerDexModule" -> call.nothing()
        "checkPermission" -> PermissionTranslator.invoke(guest, call)
        "canRequestPackageInstalls", "isInstantApp" -> IdentityTranslator.invoke(guest, call)
        else -> show(guest, call.proceed())
    }

    private fun setComponentState(guest: Guest, call: ServiceCall): Any? {
        val component = call.first<ComponentName>()
        if (component?.packageName != guest.packageName) return call.proceed()
        componentStates[component] = call.first<Int>() ?: PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        return null
    }

    private fun show(guest: Guest, result: Any?): Any? = when (result) {
        is ApplicationInfo -> result.takeUnless { isHidden(guest, it.packageName) }?.also { isolate(guest, it) }
        is PackageInfo -> result.takeUnless { isHidden(guest, it.packageName) }?.also { info ->
            info.applicationInfo?.let { isolate(guest, it) }
            listOf(info.activities, info.receivers, info.services, info.providers).forEach { components ->
                components?.forEach { isolate(guest, it) }
            }
            if (info.packageName == guest.packageName) showGrants(guest, info)
        }
        is ComponentInfo -> result.takeUnless { isHidden(guest, it.packageName) }?.also { isolate(guest, it) }
        is ResolveInfo -> result.takeUnless { isHidden(guest, it.component()?.packageName) }?.also { info -> info.component()?.let { isolate(guest, it) } }
        else -> result.also { showList(guest, it) }
    }

    private fun ResolveInfo.component(): ComponentInfo? = activityInfo ?: serviceInfo ?: providerInfo

    /** Lists come as `ParceledListSlice`, whose list can be changed in place. */
    private fun showList(guest: Guest, result: Any?) {
        if (result?.javaClass?.simpleName != "ParceledListSlice") return
        @Suppress("UNCHECKED_CAST")
        val list = result.call("getList") as MutableList<Any?>
        if (list.none { it is PackageInfo || it is ApplicationInfo || it is ResolveInfo || it is ComponentInfo }) return
        val shown = list.mapNotNull { show(guest, it) }
        list.clear()
        list.addAll(shown)
    }

    private fun isolate(guest: Guest, component: ComponentInfo) = component.applicationInfo?.let { isolate(guest, it) }

    private fun isolate(guest: Guest, info: ApplicationInfo) {
        if (info.packageName == guest.packageName) GuestRuntime.isolate(info, guest.profile)
    }

    private fun showGrants(guest: Guest, info: PackageInfo) {
        val flags = info.requestedPermissionsFlags ?: return
        info.requestedPermissions?.forEachIndexed { index, permission ->
            val granted = guest.ownsPermission(permission) || guest.host.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
            val bit = PackageInfo.REQUESTED_PERMISSION_GRANTED
            flags[index] = if (granted) flags[index] or bit else flags[index] and bit.inv()
        }
    }
}
