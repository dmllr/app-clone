package com.eillance.appclone.ui

import com.eillance.appclone.apk.Badge

/** What the user has chosen for a clone that does not exist yet. [number] is the badge as long as [typedBadge] is empty. */
data class Draft(
    val appLabel: String,
    val number: Int,
    val color: Int,
    val typedBadge: String = "",
    /** Null until the user changes the proposed name. */
    val typedName: String? = null,
    val mode: Mode = Mode.PROFILE,
    val hideGoogleServices: Boolean = true,
) {
    val badge: Badge get() = Badge(typedBadge.ifEmpty { number.toString() }, color)

    val proposedName: String get() = "$appLabel ${badge.text}"

    val name: String get() = typedName?.trim().orEmpty().ifEmpty { proposedName }

    fun withBadge(text: String): Draft = copy(typedBadge = Badge.limit(text))
}
