package com.eillance.appclone.engine.stub

import android.content.ComponentName
import android.content.Context

/** Launch behaviour the system must know from the manifest; the names match the generated stub manifest. */
enum class StubKind(val count: Int) {
    Standard(24),
    Translucent(8),
    SingleTop(6),
    SingleTask(6),
    SingleInstance(2),
}

/** Names of the components the build generates for every slot. A slot is one process that hosts one guest. */
object StubNames {
    const val SLOT_COUNT = 10

    private const val PREFIX = "com.eillance.appclone.engine.stub.P"
    private const val SERVICE = "Service"
    private const val JOB = "Job"
    private const val PROVIDER = "Provider"

    fun activity(context: Context, slot: Int, kind: StubKind, index: Int) = component(context, slot, "$kind$index")

    fun service(context: Context, slot: Int) = component(context, slot, SERVICE)

    fun job(context: Context, slot: Int) = component(context, slot, JOB)

    fun authority(context: Context, slot: Int) = "${context.packageName}.p$slot"

    fun processName(context: Context, slot: Int) = "${context.packageName}:p$slot"

    fun slotOfProcess(processName: String): Int? = processName.substringAfter(":p", "").toIntOrNull()

    fun slotOfClass(className: String): Int? =
        if (className.startsWith(PREFIX)) className.removePrefix(PREFIX).substringBefore('$').toIntOrNull() else null

    internal fun isService(className: String) = className.isStub(SERVICE)

    internal fun isJob(className: String) = className.isStub(JOB)

    internal fun isProvider(className: String) = className.isStub(PROVIDER)

    private fun String.isStub(role: String) = startsWith(PREFIX) && endsWith("$$role")

    private fun component(context: Context, slot: Int, role: String) = ComponentName(context.packageName, "$PREFIX$slot$$role")
}
