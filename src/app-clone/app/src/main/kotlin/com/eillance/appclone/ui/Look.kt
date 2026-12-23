package com.eillance.appclone.ui

import com.eillance.appclone.apk.Badge

/** The name and badge of a clone while the user edits them. The initial ones apply as long as nothing is typed. */
data class Look(
    val initialName: String,
    val initialBadge: Badge,
    val color: Int = initialBadge.color,
    val typedBadge: String = "",
    /** Null until the user changes the proposed name. */
    val typedName: String? = null,
) {
    val badge: Badge get() = Badge(typedBadge.ifEmpty { initialBadge.text }, color)

    /** A name that ends with the badge follows it. */
    val proposedName: String
        get() {
            val ending = " ${initialBadge.text}"
            return if (initialName.endsWith(ending)) "${initialName.removeSuffix(ending)} ${badge.text}" else initialName
        }

    val name: String get() = typedName?.trim().orEmpty().ifEmpty { proposedName }

    val isChanged: Boolean get() = name != initialName || badge != initialBadge

    fun withBadge(text: String): Look = copy(typedBadge = Badge.limit(text))
}
