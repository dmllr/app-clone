package com.eillance.appclone.engine.hook

import android.app.job.JobInfo
import android.content.ComponentName
import android.os.Parcel
import android.os.PersistableBundle
import com.eillance.appclone.engine.guest.Guest
import com.eillance.appclone.engine.reflect.call
import com.eillance.appclone.engine.reflect.write
import com.eillance.appclone.engine.stub.StubNames

/** Schedules a guest's jobs with the slot's stub job service, under ids that do not collide between profiles. */
internal object JobTranslator : ServiceTranslator {
    const val EXTRA_PROFILE = "appclone.profileId"
    const val EXTRA_SERVICE = "appclone.service"
    private const val GOLDEN_RATIO = -1640531535

    /** Its own inverse. */
    fun mapId(profileId: Int, jobId: Int): Int = jobId xor profileId * GOLDEN_RATIO

    override fun invoke(guest: Guest, call: ServiceCall): Any? {
        when (call.name) {
            "schedule", "enqueue" -> {
                val index = call.arguments.indexOfFirst { it is JobInfo }
                call.arguments[index] = outward(guest, call.arguments[index] as JobInfo)
            }
            "cancel", "getPendingJob", "getPendingJobReason", "getPendingJobReasons" -> {
                val index = call.arguments.indexOfLast { it is Int }
                call.arguments[index] = mapId(guest.profile.id, call.arguments[index] as Int)
            }
            "cancelAll", "cancelAllInNamespace" -> return cancelAll(guest)
        }
        return inward(guest, IdentityTranslator.invoke(guest, call))
    }

    private fun outward(guest: Guest, job: JobInfo): JobInfo = copy(job).apply {
        write("extras", PersistableBundle(job.extras).apply {
            putInt(EXTRA_PROFILE, guest.profile.id)
            putString(EXTRA_SERVICE, job.service.className)
        })
        write("service", StubNames.job(guest.host, guest.slot))
        write("jobId", mapId(guest.profile.id, job.id))
    }

    private fun inward(guest: Guest, result: Any?): Any? {
        when {
            result is JobInfo -> restore(guest, result)
            // One list per namespace.
            result is Map<*, *> -> result.values.forEach { inward(guest, it) }
            result?.javaClass?.simpleName == "ParceledListSlice" -> {
                @Suppress("UNCHECKED_CAST")
                val jobs = result.call("getList") as MutableList<Any?>
                jobs.removeAll { (it as JobInfo).extras.getInt(EXTRA_PROFILE) != guest.profile.id }
                jobs.forEach { restore(guest, it as JobInfo) }
            }
        }
        return result
    }

    private fun restore(guest: Guest, job: JobInfo) {
        val service = job.extras.getString(EXTRA_SERVICE) ?: return
        job.write("service", ComponentName(guest.packageName, service))
        job.write("jobId", mapId(guest.profile.id, job.id))
    }

    private fun cancelAll(guest: Guest): Any? {
        ProfileJobs.cancelAll(guest.host, guest.profile.id)
        return null
    }

    private fun copy(job: JobInfo): JobInfo {
        val parcel = Parcel.obtain()
        return try {
            job.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            JobInfo.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
    }
}
