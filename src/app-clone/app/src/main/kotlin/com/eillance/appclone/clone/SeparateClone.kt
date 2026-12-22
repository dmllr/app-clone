package com.eillance.appclone.clone

/** A clone that is installed as an app of its own. */
data class SeparateClone(
    val packageName: String,
    val sourcePackage: String,
    val name: String,
    val badgeText: String,
    val badgeColor: Int,
    val createdAt: Long,
)
