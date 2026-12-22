package com.eillance.appclone.engine.hook

import android.app.job.JobScheduler
import android.content.Context
import android.os.Build

/** The jobs a profile has scheduled, as the system sees them. */
internal object ProfileJobs {
    fun cancelAll(host: Context, profileId: Int) {
        val scheduler = host.getSystemService(JobScheduler::class.java)
        val schedulers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            scheduler.pendingJobsInAllNamespaces.map { (namespace, jobs) -> (namespace?.let(scheduler::forNamespace) ?: scheduler) to jobs }
        } else {
            listOf(scheduler to scheduler.allPendingJobs)
        }
        for ((owner, jobs) in schedulers) {
            jobs.filter { it.extras.getInt(JobTranslator.EXTRA_PROFILE) == profileId }.forEach { owner.cancel(it.id) }
        }
    }
}
