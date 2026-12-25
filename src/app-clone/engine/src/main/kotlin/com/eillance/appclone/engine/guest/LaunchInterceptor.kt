package com.eillance.appclone.engine.guest

import android.content.Intent
import android.content.res.Configuration
import android.os.Handler
import android.os.IBinder
import android.os.Message
import com.eillance.appclone.engine.reflect.Reflection
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.read
import com.eillance.appclone.engine.reflect.write

/**
 * Sees the system's activity transactions before the framework does. A launch of a stub becomes a launch of the guest's
 * activity: the framework then creates it from the guest's `LoadedApk` with nothing left of the stub but its token.
 * Configurations become those of the guest.
 */
internal class LaunchInterceptor private constructor(private val executeTransaction: Int) : Handler.Callback {

    override fun handleMessage(message: Message): Boolean {
        if (message.what == executeTransaction) message.obj?.let(::rewrite)
        GuestRuntime.guest?.configuration?.keep()
        return false
    }

    private fun rewrite(transaction: Any) {
        for (item in items(transaction)) {
            when (item.javaClass.simpleName) {
                "LaunchActivityItem" -> rewriteLaunch(item, transaction)
                "NewIntentItem" -> rewriteNewIntents(item)
            }
            GuestRuntime.guest?.configuration?.let { configurations(item).forEach(it::translate) }
        }
    }

    private fun configurations(item: Any): List<Configuration> = when (item.javaClass.simpleName) {
        "LaunchActivityItem" -> listOf(item.read("mCurConfig"), item.read("mOverrideConfig"))
        "ConfigurationChangeItem", "ActivityConfigurationChangeItem", "MoveToDisplayItem" -> listOf(item.read("mConfiguration"))
        "ActivityRelaunchItem" -> item.read("mConfig")?.run { listOf(call("getGlobalConfiguration"), call("getOverrideConfiguration")) }.orEmpty()
        else -> emptyList()
    }.filterIsInstance<Configuration>()

    /** Releases differ in which list of the transaction holds its items. */
    private fun items(transaction: Any): List<Any> = LIST_FIELDS
        .mapNotNull { Reflection.fieldOrNull(transaction.javaClass, it)?.get(transaction) as? List<*> }
        .flatten().filterNotNull().distinct()

    private fun rewriteLaunch(item: Any, transaction: Any) {
        val envelope = Envelope.open(item.read("mIntent") as Intent?) ?: return
        if (!GuestRuntime.ensure(envelope.profileId)) return
        val guest = checkNotNull(GuestRuntime.guest)
        val activity = envelope.intent.component?.let { guest.activity(it.className) } ?: return
        item.write("mIntent", envelope.intent)
        item.write("mInfo", activity)
        launchingRecord(transaction)?.apply {
            write("intent", envelope.intent)
            write("activityInfo", activity)
            write("packageInfo", guest.loadedApk)
        }
    }

    /** Android 12 creates the activity's record on arrival, before this interceptor can see the item. */
    private fun launchingRecord(transaction: Any): Any? {
        val thread = GuestRuntime.activityThread
        if (Reflection.fieldOrNull(thread.javaClass, "mLaunchingActivities") == null) return null
        val token = transaction.read("mActivityToken") as IBinder?
        return (thread.read("mLaunchingActivities") as Map<*, *>)[token]
    }

    private fun rewriteNewIntents(item: Any) {
        @Suppress("UNCHECKED_CAST")
        val intents = item.read("mIntents") as? MutableList<Intent> ?: return
        for (index in intents.indices) {
            val inner = Envelope.open(intents[index])?.intent ?: continue
            inner.setExtrasClassLoader(GuestRuntime.guest?.application?.classLoader)
            intents[index] = referrerIntent(inner, intents[index].read("mReferrer") as String?)
        }
    }

    private fun referrerIntent(intent: Intent, referrer: String?): Intent =
        Reflection.constructors(Reflection.type("com.android.internal.content.ReferrerIntent"))
            .first { it.parameterTypes.contentEquals(arrayOf(Intent::class.java, String::class.java)) }
            .newInstance(intent, referrer) as Intent

    companion object {
        private val LIST_FIELDS = listOf("mTransactionItems", "mActivityCallbacks")

        fun install() {
            val handler = GuestRuntime.activityThread.read("mH") as Handler
            val code = Reflection.field(handler.javaClass, "EXECUTE_TRANSACTION").getInt(null)
            handler.write("mCallback", LaunchInterceptor(code))
        }
    }
}
