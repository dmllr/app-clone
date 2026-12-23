package com.eillance.appclone.apk

import kotlin.math.hypot
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeGeometryTest {
    @Test
    fun `the adaptive badges stay inside the area every mask shows`() {
        for (badge in listOf(BadgeGeometry.ADAPTIVE, BadgeGeometry.ADAPTIVE_TOP)) {
            assertTrue(hypot(badge.centerX - 54f, badge.centerY - 54f) + badge.ringRadius <= 33f)
        }
    }
}
