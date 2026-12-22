package com.eillance.appclone.apk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class XmlDocumentTest {
    private fun describe(element: XmlElement): String =
        element.name + element.attributes.sortedBy { it.name }.map { listOf(it.namespace, it.name, it.resourceId, it.value.type, it.value.string ?: it.value.data) } +
            element.children.joinToString("", "{", "}", transform = ::describe)

    @Test
    fun `a real manifest survives a round trip`() {
        val original = ApkArchive(ProbeFixture.apk).use { XmlDocument.parse(it.require(ApkArchive.MANIFEST)) }
        assertEquals(describe(original.root), describe(XmlDocument.parse(original.toByteArray()).root))
    }

    @Test
    fun `equal names with different resource ids stay apart`() {
        val root = XmlElement("root").apply {
            attributes += XmlAttribute(ANDROID_NAMESPACE, "name", AndroidAttr.NAME.id, ResValue.string("a"))
            attributes += XmlAttribute(null, "name", 0, ResValue.string("b"))
        }
        val parsed = XmlDocument.parse(XmlDocument(root).toByteArray()).root
        assertEquals("a", parsed.string(AndroidAttr.NAME))
        assertEquals("b", parsed.plain("name")?.string)
    }

    @Test
    fun `foreign bytes are rejected`() {
        assertThrows(ApkFormatException::class.java) { XmlDocument.parse("<manifest/>".toByteArray()) }
    }
}
