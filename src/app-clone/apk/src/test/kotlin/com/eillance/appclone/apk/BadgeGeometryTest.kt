package com.eillance.appclone.apk

import kotlin.math.hypot
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeGeometryTest {
    @Test
    fun `the adaptive badge stays inside the area every mask shows`() {
        val badge = BadgeGeometry.ADAPTIVE
        assertTrue(hypot(badge.centerX - 54f, badge.centerY - 54f) + badge.ringRadius <= 36f)
    }

    @Test
    fun `digits of any clone number stay inside the badge`() {
        val badge = BadgeGeometry.LEGACY
        for (number in listOf("0", "1", "8", "42", "888", "12345")) {
            for ((x, y) in badge.digits(number).flatten()) {
                assertTrue("$number at $x,$y", hypot(x - badge.centerX, y - badge.centerY) < badge.radius)
            }
        }
    }
}
