package com.eillance.appclone.apk

import com.android.apksig.ApkVerifier
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkClonerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val source = ProbeFixture.PACKAGE

    private fun clone(): Pair<ApkCloner.Result, String> {
        val target = PackageNaming.choose(listOf(ProbeFixture.apk), source, 3)
        val spec = CloneSpec(source, target, "3", "Probe 3", Badge("3", 0xFF3366CC.toInt()))
        val cloner = ApkCloner(ProbeFixture.signer) { _, _ -> null }
        return cloner.clone(listOf(ProbeFixture.apk), spec, folder.newFolder()) to target
    }

    private fun <T> read(apk: File, block: (ApkArchive) -> T): T = ApkArchive(apk).use(block)

    @Test
    fun `the clone is a validly signed app under its own names`() {
        val (result, target) = clone()
        val apk = result.apks.single()
        val verification = ApkVerifier.Builder(apk).setMinCheckedPlatformVersion(31).build().verify()
        assertTrue(verification.errors.toString(), verification.isVerified)

        read(apk) { archive ->
            val manifest = XmlDocument.parse(archive.require(ApkArchive.MANIFEST)).root
            val table = ResourceTable.parse(archive.require(ApkArchive.RESOURCE_TABLE))
            val application = manifest.children("application").single()
            assertEquals(target, manifest.plain("package")?.string)
            assertEquals("Probe 3", application.string(AndroidAttr.LABEL))
            assertEquals("$source.ProbeApplication", application.string(AndroidAttr.NAME))

            val authorities = application.children("provider").flatMap { it.string(AndroidAttr.AUTHORITIES)!!.split(';') }
            assertTrue(authorities.containsAll(listOf("$target.data", "$source.data-3", "$target.files", "$source.files-3")))
            assertTrue("$source.data" !in authorities)
            val permissions = manifest.children("permission").map { it.string(AndroidAttr.NAME) }
            assertTrue(permissions.containsAll(listOf("$target.OWN", "$source.OWN-3")))

            assertNotNull(table.values(application[AndroidAttr.ICON]!!.data).firstNotNullOfOrNull { it.string })
        }
    }

    @Test
    fun `constants in code follow the new names`() {
        val (result, target) = clone()
        assertEquals(emptySet<String>(), result.unpatchedNames)
        val constants = read(result.apks.single()) { archive ->
            archive.dexNames.flatMap { name ->
                val bytes = archive.require(name)
                List(bytes.littleEndian().getInt(56), DexStrings.parse(bytes)!!::get)
            }.toSet()
        }
        assertTrue(target in constants && "$source.data-3" in constants)
        assertTrue(source !in constants && "$source.data" !in constants)
    }

    @Test
    fun `every layer that shows gets a badge`() {
        val icon = read(clone().first.apks.single()) { archive ->
            val manifest = XmlDocument.parse(archive.require(ApkArchive.MANIFEST)).root
            val table = ResourceTable.parse(archive.require(ApkArchive.RESOURCE_TABLE))
            val id = manifest.children("application").single()[AndroidAttr.ICON]!!.data
            XmlDocument.parse(archive.require(table.string(id)!!)).root
        }
        for (layer in listOf("foreground", "monochrome")) {
            val items = icon.children(layer).single().children("layer-list").single().children("item")
            assertNotNull(items[0][AndroidAttr.DRAWABLE])
            assertEquals("vector", items[1].children.single().name)
        }
        assertNotNull(icon.children("background").single()[AndroidAttr.DRAWABLE])
    }
}
