package com.eillance.appclone

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class TranslationsTest {
    private val languages = setOf("ar", "de", "es", "fr", "hi", "pt", "ru", "zh")

    /** Regional variants hold only what differs from their language. */
    private val variants = setOf("b+es+419")

    private val modules = listOf(File("src/main/res"), File("src/play/res"), File("../launcher/src/main/res"))

    private fun elements(file: File, tag: String): List<Element> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName(tag)
        return List(nodes.length) { nodes.item(it) as Element }
    }

    private fun texts(resources: File, qualifier: String = ""): Map<String, String> =
        elements(File(resources, "values$qualifier/strings.xml"), "string")
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }

    private fun placeholders(text: String): List<String> = Regex("""%\d\${'$'}\w""").findAll(text).map { it.value }.sorted().toList()

    @Test
    fun `every language has every text`() {
        for (module in modules) for (language in languages) {
            assertEquals("$language in $module", texts(module).keys, texts(module, "-$language").keys)
        }
    }

    @Test
    fun `translations keep the placeholders`() {
        for (module in modules) for (qualifier in languages + variants) {
            if (!File(module, "values-$qualifier").exists()) continue
            val originals = texts(module)
            for ((name, text) in texts(module, "-$qualifier")) {
                assertEquals("$name in $qualifier", placeholders(originals.getValue(name)), placeholders(text))
                assertTrue("$name in $qualifier is empty", text.isNotBlank())
            }
        }
    }

    @Test
    fun `Android offers every language for the app`() {
        val offered = elements(File("src/main/res/xml/locales_config.xml"), "locale").map { it.getAttribute("android:name") }
        assertEquals(languages + "en", offered.mapTo(HashSet()) { it.substringBefore('-') })
        assertTrue("es-419" in offered)
    }
}
