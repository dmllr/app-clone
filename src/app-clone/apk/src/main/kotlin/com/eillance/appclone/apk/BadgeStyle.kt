package com.eillance.appclone.apk

/** The kinds of icon a badge is made for. */
enum class BadgeStyle(val geometry: BadgeGeometry) {
    ADAPTIVE(BadgeGeometry.ADAPTIVE),

    /** Launchers tint this one by its alpha, so it is an outline instead of a filled disc. */
    MONOCHROME(BadgeGeometry.ADAPTIVE),

    LEGACY(BadgeGeometry.LEGACY),
}
