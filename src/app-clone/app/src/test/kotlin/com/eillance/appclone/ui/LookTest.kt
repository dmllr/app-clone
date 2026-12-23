package com.eillance.appclone.ui

import com.eillance.appclone.apk.Badge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    private val look = Look(initialName = "Mail 2", initialBadge = Badge("2", 0))

    @Test
    fun `the number is the badge until the user types one`() {
        assertEquals("2", look.badge.text)
        assertEquals("W", look.withBadge("W").badge.text)
        assertEquals("2", look.withBadge("W").withBadge("").badge.text)
    }

    @Test
    fun `the badge field takes no more than a badge can show`() = assertEquals("Wo", look.withBadge("Work").typedBadge)

    @Test
    fun `the name follows the badge`() {
        assertEquals("Mail 2", look.name)
        assertEquals("Mail 🏠", look.withBadge("🏠").name)
    }

    @Test
    fun `a name of the user's own stays when the badge changes`() =
        assertEquals("Work mail", look.copy(typedName = " Work mail ").withBadge("W").name)

    @Test
    fun `a name that was cleared falls back to the proposed one`() =
        assertEquals("Mail W", look.copy(typedName = " ").withBadge("W").name)

    @Test
    fun `an existing name without the badge stays when the badge changes`() {
        assertEquals("Work", look.copy(initialName = "Work").withBadge("W").name)
        assertEquals("Area52", Look("Area52", Badge("2", 0)).withBadge("W").name)
    }

    @Test
    fun `only a different name, badge or color is a change`() {
        assertFalse(look.isChanged)
        assertFalse(look.withBadge("2").copy(typedName = "Mail 2 ").isChanged)
        assertTrue(look.withBadge("W").isChanged)
        assertTrue(look.copy(color = 1).isChanged)
        assertTrue(look.copy(typedName = "Post").isChanged)
    }
}
