package com.eillance.appclone.apk

import java.security.MessageDigest
import java.util.zip.Adler32
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DexStringsTest {
    private val authority = "${ProbeFixture.PACKAGE}.data"
    private val dex: ByteArray = ApkArchive(ProbeFixture.apk).use { archive ->
        archive.dexNames.map(archive::require).first { bytes -> strings(bytes).contains(authority) }
    }

    private fun strings(bytes: ByteArray): List<String> {
        val parsed = DexStrings.parse(bytes)!!
        return List(bytes.littleEndian().getInt(56), parsed::get)
    }

    @Test
    fun `a fitting constant is replaced and everything else stays`() {
        val result = DexStrings.parse(dex)!!.replace { if (it == authority) "$authority-1" else null }!!
        assertEquals(setOf(authority), result.replaced)
        assertEquals(strings(dex).map { if (it == authority) "$authority-1" else it }, strings(result.bytes))
    }

    @Test
    fun `checksum, signature and section map match the new content`() {
        val bytes = DexStrings.parse(dex)!!.replace { if (it == authority) "$authority-1" else null }!!.bytes
        val source = bytes.littleEndian()
        assertEquals(bytes.size, source.getInt(32))
        assertEquals(bytes.size, source.getInt(104) + source.getInt(108))
        assertEquals(Adler32().apply { update(bytes, 12, bytes.size - 12) }.value.toInt(), source.getInt(8))
        assertArrayEquals(MessageDigest.getInstance("SHA-1").digest(bytes.copyOfRange(32, bytes.size)), bytes.copyOfRange(12, 32))
        val map = source.getInt(52)
        val offsets = List(source.getInt(map)) { source.getInt(map + 4 + it * 12 + 8) }
        assertEquals(offsets.sorted(), offsets)
    }

    @Test
    fun `a replacement that would sort elsewhere is refused`() {
        assertNull(DexStrings.parse(dex)!!.replace { if (it == authority) "zzz" else null })
        assertTrue(!DexStrings.parse(dex)!!.accepts(authority, "zzz"))
    }

    @Test
    fun `no match means no rewrite`() = assertNull(DexStrings.parse(dex)!!.replace { null })
}
