package com.eillance.appclone.apk

/** Outline of a badge on a 108 x 108 canvas, the coordinate space of adaptive icon layers. */
class BadgeGeometry(val centerX: Float, val centerY: Float, val radius: Float) {
    val ringRadius: Float get() = radius * 1.16f
    val strokeWidth: Float get() = radius * 0.2f

    companion object {
        const val CANVAS = 108

        /** Inside the circle of radius 33 that every launcher mask keeps visible. */
        val ADAPTIVE = BadgeGeometry(67f, 67f, 12.5f)

        /** [ADAPTIVE] in the top corner, for icons whose bottom corner the launcher covers. */
        val ADAPTIVE_TOP = BadgeGeometry(67f, 41f, 12.5f)

        /** For icons that are drawn whole, up to their corners. */
        val LEGACY = BadgeGeometry(82f, 82f, 21f)
    }
}
