package com.eillance.appclone.apk

import kotlin.math.hypot
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeGeometryTest {
    @Test
    fun `the adaptive badge stays inside the area every mask shows`() {
        val badge = BadgeGeometry.ADAPTIVE
        assertTrue(hypot(badge.centerX - 54f, badge.centerY - 54f) + badge.ringRadius <= 33f)
    }
}
