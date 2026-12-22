package com.eillance.appclone.engine.stub

import android.app.job.JobParameters
import android.app.job.JobService
import android.os.Binder
import android.util.Log
import com.eillance.appclone.engine.guest.GuestRuntime
import com.eillance.appclone.engine.guest.GuestServices
import com.eillance.appclone.engine.hook.JobTranslator
import com.eillance.appclone.engine.reflect.write

/** The job service the system knows; passes each job to the guest's service that was scheduled for it. */
class StubJobService : JobService() {
    private val running = HashMap<Int, JobService>()

    override fun onStartJob(params: JobParameters): Boolean {
        val profileId = params.extras.getInt(JobTranslator.EXTRA_PROFILE)
        val className = params.extras.getString(JobTranslator.EXTRA_SERVICE)
        if (className == null || !GuestRuntime.ensure(profileId)) return false
        val guest = GuestRuntime.guest ?: return false
        if (guest.service(className) == null) {
            Log.w(TAG, "$className is no service of ${guest.packageName} any more")
            return false
        }
        val jobId = params.jobId
        params.write("jobId", JobTranslator.mapId(profileId, jobId))
        val service = GuestServices.instantiate(guest, className, null, Binder()) as JobService
        // Creates the engine jobFinished() reports to; it answers the system through params.
        service.onBind(null)
        running[jobId] = service
        return service.onStartJob(params)
    }

    override fun onStopJob(params: JobParameters): Boolean {
        val service = running.remove(params.jobId) ?: return false
        params.write("jobId", JobTranslator.mapId(params.extras.getInt(JobTranslator.EXTRA_PROFILE), params.jobId))
        return service.onStopJob(params)
    }

    private companion object {
        const val TAG = "StubJobService"
    }
}
