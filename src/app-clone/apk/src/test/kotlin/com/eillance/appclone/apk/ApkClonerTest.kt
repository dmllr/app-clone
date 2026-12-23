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
    private val badge = Badge("🏠", 0xFF3366CC.toInt())

    /** Stands in for real drawing with the names of what was asked for. */
    private object NamedImages : BadgeImages {
        override fun draw(badge: Badge, style: BadgeStyle) = "${badge.text} $style".toByteArray()
        override fun drawOver(image: ByteArray, badge: Badge): ByteArray? = null
    }

    private fun clone(): Pair<ApkCloner.Result, String> {
        val target = PackageNaming.choose(listOf(ProbeFixture.apk), source, 3)
        val spec = CloneSpec(source, target, "3", "Probe 3", badge)
        val cloner = ApkCloner(ProbeFixture.signer, NamedImages)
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
    fun `every layer that shows gets a badge`() = read(clone().first.apks.single()) { archive ->
        val manifest = XmlDocument.parse(archive.require(ApkArchive.MANIFEST)).root
        val table = ResourceTable.parse(archive.require(ApkArchive.RESOURCE_TABLE))
        val id = manifest.children("application").single()[AndroidAttr.ICON]!!.data
        val icon = XmlDocument.parse(archive.require(table.string(id)!!)).root
        for ((layer, style) in listOf("foreground" to BadgeStyle.ADAPTIVE, "monochrome" to BadgeStyle.MONOCHROME)) {
            val items = icon.children(layer).single().children("layer-list").single().children("item")
            assertNotNull(items[0][AndroidAttr.DRAWABLE])
            val bitmap = items[1].children.single()
            assertEquals("bitmap", bitmap.name)
            assertEquals("🏠 $style", String(archive.require(table.string(bitmap[AndroidAttr.SRC]!!.data)!!)))
        }
        assertNotNull(icon.children("background").single()[AndroidAttr.DRAWABLE])
    }

    @Test
    fun `the clone carries its badge, to be recognized without a record`() = read(clone().first.apks.single()) { archive ->
        val application = XmlDocument.parse(archive.require(ApkArchive.MANIFEST)).root.children("application").single()
        val metaData = application.children("meta-data").associate { it.string(AndroidAttr.NAME) to it[AndroidAttr.VALUE] }
        assertEquals(badge.text, metaData[Badge.TEXT_META_DATA]?.string)
        assertEquals(badge.color, metaData[Badge.COLOR_META_DATA]?.data)
    }
}
