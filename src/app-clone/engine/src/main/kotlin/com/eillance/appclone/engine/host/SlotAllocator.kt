package com.eillance.appclone.engine.host

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Process
import android.os.SystemClock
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
        val now = System.currentTimeMillis()
        val slot = List(StubNames.SLOT_COUNT) { Slot(it, owner(it) != null, running[it]?.importance, usedAt(it)) }.leastNeeded(now)
        if (slot.isBusy(now) && !mayStopOthers) return@synchronized null
        release(slot.number)
        take(slot.number, profileId)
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

    /**
     * Stops [profileId] wherever it runs, waits until its process has ended, and forgets its slot. Blocks; not for the main
     * thread. Until the end the process may still write its data and hold on to its service.
     */
    fun evict(profileId: Int) {
        val slot = synchronized(LOCK) { slotOf(profileId)?.also(::release) } ?: return
        val deadline = SystemClock.uptimeMillis() + END_TIMEOUT_MS
        while (slot in processes() && owner(slot) == null && SystemClock.uptimeMillis() < deadline) Thread.sleep(END_POLL_MS)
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
        // The system would start the service again in a new process, and until then keep the channel of its notification.
        context.stopService(Intent().setComponent(StubNames.service(context, slot)))
        owners.edit().remove("owner$slot").remove("used$slot").apply()
    }

    private fun processes(): Map<Int, ActivityManager.RunningAppProcessInfo> = activityManager.runningAppProcesses.orEmpty()
        .mapNotNull { process -> StubNames.slotOfProcess(process.processName)?.let { it to process } }.toMap()

    private companion object {
        const val TAG = "SlotAllocator"
        const val END_TIMEOUT_MS = 5_000L
        const val END_POLL_MS = 20L
        val LOCK = Any()
    }
}
