package com.eillance.appclone.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DraftTest {
    private val draft = Draft(appLabel = "Mail", number = 2, color = 0)

    @Test
    fun `the number is the badge until the user types one`() {
        assertEquals("2", draft.badge.text)
        assertEquals("W", draft.withBadge("W").badge.text)
        assertEquals("2", draft.withBadge("W").withBadge("").badge.text)
    }

    @Test
    fun `the badge field takes no more than a badge can show`() = assertEquals("Wo", draft.withBadge("Work").typedBadge)

    @Test
    fun `the name follows the badge`() {
        assertEquals("Mail 2", draft.name)
        assertEquals("Mail 🏠", draft.withBadge("🏠").name)
    }

    @Test
    fun `a name of the user's own stays when the badge changes`() =
        assertEquals("Work mail", draft.copy(typedName = " Work mail ").withBadge("W").name)

    @Test
    fun `a name that was cleared falls back to the proposed one`() =
        assertEquals("Mail W", draft.copy(typedName = " ").withBadge("W").name)
}
