package com.eillance.appclone.clone

import com.eillance.appclone.apk.Badge
import com.eillance.appclone.engine.Profile

/** A clone of either kind, as the user sees it. */
sealed interface Clone {
    val key: String
    val sourcePackage: String
    val name: String
    val badge: Badge
    val createdAt: Long

    data class InProfile(val profile: Profile, val isRunning: Boolean) : Clone {
        override val key get() = "profile-${profile.id}"
        override val sourcePackage get() = profile.packageName
        override val name get() = profile.name
        override val badge get() = Badge(profile.badgeText, profile.badgeColor)
        override val createdAt get() = profile.createdAt
    }

    /** [newVersion] is the original's version name if it is ahead of the clone. */
    data class Separate(val clone: SeparateClone, val newVersion: String?) : Clone {
        override val key get() = "separate-${clone.packageName}"
        override val sourcePackage get() = clone.sourcePackage
        override val name get() = clone.name
        override val badge get() = Badge(clone.badgeText, clone.badgeColor)
        override val createdAt get() = clone.createdAt
    }
}
