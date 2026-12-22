package com.eillance.appclone.engine

/** One isolated copy of an installed app: its original code, with data of its own. */
data class Profile(
    val id: Int,
    val packageName: String,
    val name: String,
    val badgeText: String,
    val badgeColor: Int,
    /** Google Play services reject callers whose package does not match their uid, so guests do not see them. */
    val hideGoogleServices: Boolean = true,
    /** Lets a launcher app prove that this profile was made for it. */
    val token: String,
    val createdAt: Long,
)
