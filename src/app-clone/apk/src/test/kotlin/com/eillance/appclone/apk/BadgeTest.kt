package com.eillance.appclone.apk

import org.junit.Assert.assertEquals
import org.junit.Test

class BadgeTest {
    @Test
    fun `text is cut to what a badge can show`() {
        assertEquals("", Badge.limit(""))
        assertEquals("W", Badge.limit("W"))
        assertEquals("WM", Badge.limit("WMX"))
        assertEquals("工作", Badge.limit("工作人"))
    }

    @Test
    fun `an emoji is one character however many code points it has`() {
        for (emoji in listOf("🏠", "❤️", "👍🏽", "🇩🇪", "👨‍👩‍👧")) {
            assertEquals(emoji, Badge.limit(emoji))
            assertEquals("2$emoji", Badge.limit("2$emoji!"))
        }
    }

    @Test
    fun `an accent stays with its letter`() = assertEquals("e\u0301e\u0301", Badge.limit("e\u0301e\u0301e\u0301"))

    @Test
    fun `white space and control characters take no place`() = assertEquals("AB", Badge.limit(" A\n\tB C"))
}
