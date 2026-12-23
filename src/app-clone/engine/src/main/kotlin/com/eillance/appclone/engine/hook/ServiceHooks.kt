package com.eillance.appclone.engine.hook

import android.app.NotificationManager
import android.content.Context
import android.os.IBinder
import android.widget.Toast
import com.eillance.appclone.engine.guest.GuestRuntime
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.reflect.write
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap

/** Routes all of a slot process's calls to system services through translators. */
internal object ServiceHooks {
    /** The system's activity manager without the hooks. */
    lateinit var activityManager: Any
        private set

    lateinit var activityManagerProxy: Any
        private set

    private val wrapped = ConcurrentHashMap<String, IBinder>()

    private val translators: Map<String, ServiceTranslator> = mapOf(
        "activity" to ActivityManagerTranslator,
        "activity_task" to ActivityTaskTranslator,
        "package" to PackageManagerTranslator,
        "permissionmgr" to PermissionTranslator,
        "notification" to NotificationTranslator,
        "jobscheduler" to JobTranslator,
        "mount" to StorageTranslator,
        "locale" to LocaleTranslator,
    )

    fun install(context: Context) {
        hookSingletons()
        hookServiceManager()
        dropCachedServices(context)
    }

    private fun hookSingletons() {
        val activity = Reflection.field(Reflection.type("android.app.ActivityManager"), "IActivityManagerSingleton").get(null)!!
        activityManager = checkNotNull(activity.call("get"))
        activityManagerProxy = ServiceProxy.wrap(activityManager, ActivityManagerTranslator)
        activity.write("mInstance", activityManagerProxy)

        val task = Reflection.field(Reflection.type("android.app.ActivityTaskManager"), "IActivityTaskManagerSingleton").get(null)!!
        task.write("mInstance", ServiceProxy.wrap(checkNotNull(task.call("get")), ActivityTaskTranslator))

        val thread = GuestRuntime.activityThread
        val packages = checkNotNull(Reflection.invoke(thread.javaClass, null, "getPackageManager"))
        Reflection.field(thread.javaClass, "sPackageManager").set(null, ServiceProxy.wrap(packages, PackageManagerTranslator))
        val permissions = checkNotNull(Reflection.invoke(thread.javaClass, null, "getPermissionManager"))
        Reflection.field(thread.javaClass, "sPermissionManager").set(null, ServiceProxy.wrap(permissions, PermissionTranslator))
    }

    private fun hookServiceManager() {
        val type = Reflection.type("android.os.ServiceManager")
        val original = checkNotNull(Reflection.invoke(type, null, "getIServiceManager"))
        val proxy = Proxy.newProxyInstance(type.classLoader, arrayOf(Reflection.type("android.os.IServiceManager"))) { _, method, arguments ->
            val result = try {
                method.invoke(original, *(arguments ?: emptyArray()))
            } catch (e: InvocationTargetException) {
                throw e.targetException
            }
            val name = arguments?.firstOrNull() as? String
            when {
                name == null || result == null || !method.name.startsWith("getService") && !method.name.startsWith("checkService") -> result
                result is IBinder -> wrap(name, result)
                else -> result.also { wrapUnion(name, it) }
            }
        }
        Reflection.field(type, "sServiceManager").set(null, proxy)

        @Suppress("UNCHECKED_CAST")
        val cache = Reflection.field(type, "sCache").get(null) as MutableMap<String, IBinder?>
        for (name in cache.keys.toList()) cache[name]?.let { cache[name] = wrap(name, it) }
    }

    /** Since Android 16 the service manager answers with a union of a binder and its metadata. */
    private fun wrapUnion(name: String, union: Any) {
        if (Reflection.methods(union.javaClass, "getServiceWithMetadata").isEmpty()) return
        val service = union.call("getServiceWithMetadata") ?: return
        (service.read("service") as IBinder?)?.let { service.write("service", wrap(name, it)) }
    }

    private fun wrap(name: String, binder: IBinder): IBinder =
        wrapped.getOrPut(name) { ServiceProxy.wrap(binder, translators[name] ?: IdentityTranslator) }

    /** Clients some class fetched before the hooks; they fetch them again when these are empty. */
    private fun dropCachedServices(context: Context) {
        Reflection.fieldOrNull(NotificationManager::class.java, "sService")?.set(null, null)
        Reflection.fieldOrNull(Toast::class.java, "sService")?.set(null, null)
        Reflection.fieldOrNull(Reflection.type("android.app.job.JobScheduler"), "sService")?.set(null, null)
        // Touches the package manager's caches while they still answer for the host.
        context.applicationInfo
    }
}
