package com.eillance.appclone.apk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StringPoolTest {
    private val strings = listOf("", "plain", "カナ 😀", "x".repeat(300), "y".repeat(40_000))

    @Test
    fun `strings survive writing and parsing`() {
        val parsed = StringPool.parse(StringPool.of(strings).toByteArray().littleEndian(), 0)
        assertEquals(strings, List(parsed.size, parsed::get))
    }

    @Test
    fun `replacing keeps indexes`() {
        val pool = StringPool.of(strings)
        assertTrue(pool.replaceAll { if (it == "plain") "a longer replacement" else it })
        val parsed = StringPool.parse(pool.toByteArray().littleEndian(), 0)
        assertEquals("a longer replacement", parsed[1])
        assertEquals(strings[4], parsed[4])
    }

    @Test
    fun `an identity transform reports no change`() = assertFalse(StringPool.of(strings).replaceAll { it })
}
