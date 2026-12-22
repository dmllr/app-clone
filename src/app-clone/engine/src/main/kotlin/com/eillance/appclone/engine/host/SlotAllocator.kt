package com.eillance.appclone.engine.host

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Process
import android.util.Log
import com.eillance.appclone.engine.stub.StubNames

/**
 * Decides which profile runs in which slot. Any number of profiles share the slots; when all are taken, the least
 * important one has to stop, and among equals the one that was started longest ago. Main process only.
 */
internal class SlotAllocator(private val context: Context) {
    private val owners: SharedPreferences = context.getSharedPreferences("slots", Context.MODE_PRIVATE)
    private val activityManager = context.getSystemService(ActivityManager::class.java)

    /**
     * The slot for [profileId], freed of its previous owner if necessary. Returns null when that would stop a running
     * profile and [mayStopOthers] does not allow it.
     */
    fun acquire(profileId: Int, mayStopOthers: Boolean): Int? = synchronized(LOCK) {
        slotOf(profileId)?.let { return@synchronized take(it, profileId) }
        val running = processes()
        val slot = (0 until StubNames.SLOT_COUNT).minWith(
            compareBy({ owner(it) != null }, { it in running }, { running[it]?.let { process -> -process.importance } }, ::usedAt),
        )
        if (slot in running && !mayStopOthers) return@synchronized null
        release(slot)
        take(slot, profileId)
    }

    /** Whether the process of [slot] may run [profileId]. A slot nobody owns goes to whoever asks. */
    fun claim(slot: Int, profileId: Int): Boolean = synchronized(LOCK) {
        val owned = slotOf(profileId)
        when {
            owner(slot) == profileId -> true
            owner(slot) == null && owned == null -> true.also { take(slot, profileId) }
            else -> false
        }
    }

    /** Stops [profileId] wherever it runs and forgets its slot. */
    fun evict(profileId: Int) = synchronized(LOCK) {
        slotOf(profileId)?.let(::release)
        Unit
    }

    fun runningProfiles(): Set<Int> = processes().keys.mapNotNullTo(HashSet(), ::owner)

    private fun slotOf(profileId: Int): Int? = (0 until StubNames.SLOT_COUNT).firstOrNull { owner(it) == profileId }

    private fun owner(slot: Int): Int? = owners.getInt("owner$slot", 0).takeIf { it != 0 }

    private fun usedAt(slot: Int): Long = owners.getLong("used$slot", 0)

    private fun take(slot: Int, profileId: Int): Int {
        owners.edit().putInt("owner$slot", profileId).putLong("used$slot", System.currentTimeMillis()).apply()
        return slot
    }

    private fun release(slot: Int) {
        if (owner(slot) == null) return
        Log.i(TAG, "Slot $slot is taken from profile ${owner(slot)}")
        // Its tasks go first: a task that outlives the process would bring the old profile back.
        activityManager.appTasks
            .filter { task -> task.taskInfo?.baseIntent?.component?.className?.let(StubNames::slotOfClass) == slot }
            .forEach { it.finishAndRemoveTask() }
        processes()[slot]?.let { Process.killProcess(it.pid) }
        owners.edit().remove("owner$slot").remove("used$slot").apply()
    }

    private fun processes(): Map<Int, ActivityManager.RunningAppProcessInfo> = activityManager.runningAppProcesses.orEmpty()
        .mapNotNull { process -> StubNames.slotOfProcess(process.processName)?.let { it to process } }.toMap()

    private companion object {
        const val TAG = "SlotAllocator"
        val LOCK = Any()
    }
}
