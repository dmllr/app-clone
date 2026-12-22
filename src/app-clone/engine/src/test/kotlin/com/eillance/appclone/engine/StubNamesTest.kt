package com.eillance.appclone.engine

import com.eillance.appclone.engine.stub.StubKind
import com.eillance.appclone.engine.stub.StubNames
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StubNamesTest {
    private val manifest = File(System.getProperty("stub.manifest")).readText()
    private val prefix = "com.eillance.appclone.engine.stub.P"

    private fun declared(tag: String): Set<String> =
        Regex("""<$tag android:name="([^"]+)"""").findAll(manifest).mapTo(HashSet()) { it.groupValues[1] }

    @Test
    fun `the manifest declares exactly the activities the code uses`() {
        val used = (0 until StubNames.SLOT_COUNT).flatMap { slot ->
            StubKind.entries.flatMap { kind -> (0 until kind.count).map { "$prefix$slot$$kind$it" } }
        }
        assertEquals(used.toSet(), declared("activity"))
    }

    @Test
    fun `every slot has its services and its provider`() {
        val slots = 0 until StubNames.SLOT_COUNT
        assertEquals(slots.flatMap { listOf("$prefix$it\$Service", "$prefix$it\$Job") }.toSet(), declared("service"))
        assertEquals(slots.map { "$prefix$it\$Provider" }.toSet(), declared("provider"))
    }

    @Test
    fun `slots are read from the names of processes and classes`() {
        assertEquals(7, StubNames.slotOfProcess("com.eillance.appclone:p7"))
        assertNull(StubNames.slotOfProcess("com.eillance.appclone"))
        assertEquals(3, StubNames.slotOfClass("$prefix${3}\$Standard12"))
        assertNull(StubNames.slotOfClass("com.eillance.appclone.MainActivity"))
    }
}
