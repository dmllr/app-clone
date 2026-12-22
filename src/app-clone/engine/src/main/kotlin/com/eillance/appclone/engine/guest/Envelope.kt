package com.eillance.appclone.engine.guest

import android.content.Intent

/** A guest's intent on its way through the system inside an intent for one of the host's components. */
@Suppress("DEPRECATION")
class Envelope(val profileId: Int, val intent: Intent, val action: Action) {

    enum class Action { ACTIVITY, BROADCAST, SERVICE, FOREGROUND_SERVICE }

    /**
     * Addresses the envelope with [carrier]. The visible parts of the inner intent are repeated outside, because the
     * system decides by them whether two intents are the same.
     */
    fun seal(carrier: Intent): Intent = carrier
        .setAction(intent.action)
        .setDataAndType(intent.data, intent.type)
        .setIdentifier("$profileId|$action|${intent.component?.flattenToString()}|${intent.identifier}")
        .addFlags(intent.flags)
        .apply { intent.categories?.forEach(::addCategory) }
        .putExtra(EXTRA_PROFILE, profileId)
        .putExtra(EXTRA_ACTION, action.name)
        .putExtra(EXTRA_INTENT, intent)

    companion object {
        private const val EXTRA_PROFILE = "appclone.profileId"
        private const val EXTRA_ACTION = "appclone.action"
        private const val EXTRA_INTENT = "appclone.intent"

        /** Returns null for an intent that carries no envelope. */
        fun open(carrier: Intent?): Envelope? {
            if (carrier == null || !carrier.hasExtra(EXTRA_INTENT)) return null
            val inner = carrier.getParcelableExtra<Intent>(EXTRA_INTENT) ?: return null
            val action = Action.entries.firstOrNull { it.name == carrier.getStringExtra(EXTRA_ACTION) } ?: return null
            return Envelope(carrier.getIntExtra(EXTRA_PROFILE, 0), merged(Intent(inner), carrier), action)
        }

        /** Whoever sends a pending intent may add to it, for example the text of an inline reply. */
        private fun merged(inner: Intent, carrier: Intent): Intent {
            val added = carrier.extras?.apply {
                remove(EXTRA_PROFILE)
                remove(EXTRA_ACTION)
                remove(EXTRA_INTENT)
            }
            if (added != null && !added.isEmpty) inner.putExtras(added)
            if (inner.clipData == null) inner.clipData = carrier.clipData
            inner.sourceBounds = carrier.sourceBounds
            inner.flags = carrier.flags
            return inner
        }
    }
}
