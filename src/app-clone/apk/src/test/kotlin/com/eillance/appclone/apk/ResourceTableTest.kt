package com.eillance.appclone.apk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceTableTest {
    private val original = ApkArchive(ProbeFixture.apk).use { it.require(ApkArchive.RESOURCE_TABLE) }

    /** Every id an entry can have in the types and entries the probe app comes close to using. */
    private val ids = (1..0x20).flatMap { type -> (0..0x40).map { entry -> 0x7f shl 24 or (type shl 16) or entry } }

    @Test
    fun `added files are found under their new ids`() {
        val table = ResourceTable.parse(original)
        val added = table.addFiles("badge", listOf("res/one.png", "res/two.png"))
        val written = ResourceTable.parse(table.toByteArray())
        assertEquals(listOf("res/one.png", "res/two.png"), added.map(written::string))
        assertEquals(listOf("res/one.png", "res/two.png"), added.map(table::string))
    }

    @Test
    fun `adding files changes no other resource`() {
        val before = ResourceTable.parse(original)
        val table = ResourceTable.parse(original)
        val added = table.addFiles("badge", listOf("res/one.png"))
        val after = ResourceTable.parse(table.toByteArray())
        assertTrue(ids.any { before.values(it).isNotEmpty() })
        for (id in ids - added.toSet()) assertEquals(before.values(id), after.values(id))
        assertTrue(before.values(added.single()).isEmpty())
    }
}
