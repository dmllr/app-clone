package com.eillance.appclone.ui

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class InstalledAppTest {
    private fun sorted(locale: Locale, vararg labels: String) =
        labels.map { InstalledApp("package.$it", it) }.sortedByLabel(locale).map { it.label }

    @Test
    fun `apps are in the order of the user's language`() {
        assertEquals(listOf("Drive", "eBay", "École", "Zoom"), sorted(Locale.FRENCH, "Zoom", "École", "eBay", "Drive"))
        assertEquals(listOf("Диск", "Ёлка", "Жук"), sorted(Locale.forLanguageTag("ru"), "Жук", "Ёлка", "Диск"))
    }
}
