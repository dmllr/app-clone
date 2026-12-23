package com.eillance.appclone.engine.host

import android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

/** The state of a slot. [importance] is that of its process, as `RunningAppProcessInfo` ranks it; null while there is none. */
internal data class Slot(val number: Int, val isOwned: Boolean, val importance: Int?, val usedAt: Long) {

    /** Between the request to start an activity and its process, a slot has an owner but nothing to show for it. */
    private fun isStarting(now: Long): Boolean = isOwned && importance == null && now - usedAt in 0 until START_MS

    fun isBusy(now: Long): Boolean = importance != null || isStarting(now)

    /** The user has just asked for a starting profile, so it ranks with the one on screen. Lower numbers are more important. */
    fun rank(now: Long): Int? = importance ?: IMPORTANCE_FOREGROUND.takeIf { isStarting(now) }

    private companion object {
        const val START_MS = 10_000L
    }
}

/** The slot to give away: a free one if there is any, else that of the least important profile that was started longest ago. */
internal fun List<Slot>.leastNeeded(now: Long): Slot =
    minWith(compareBy({ it.isOwned }, { it.isBusy(now) }, { slot -> slot.rank(now)?.let { -it } }, { it.usedAt }))
