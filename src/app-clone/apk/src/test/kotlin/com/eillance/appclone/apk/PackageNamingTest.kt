package com.eillance.appclone.apk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PackageNamingTest {
    @Test
    fun `a chosen name tells its source and number`() {
        val name = PackageNaming.choose(listOf(ProbeFixture.apk), ProbeFixture.PACKAGE, 12)
        assertEquals(ProbeFixture.PACKAGE to 12, PackageNaming.parse(name))
    }

    @Test
    fun `both forms are understood`() {
        assertEquals("com.foo" to 3, PackageNaming.parse("com.foo.A3"))
        assertEquals("com.foo" to 42, PackageNaming.parse("com.foOz42"))
    }

    @Test
    fun `other names are not taken for clones`() {
        assertNull(PackageNaming.parse("com.eillance.appclone.launcher.p1"))
        assertNull(PackageNaming.parse("com.foo"))
    }
}
