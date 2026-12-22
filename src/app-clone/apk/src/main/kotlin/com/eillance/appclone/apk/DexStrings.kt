package com.eillance.appclone.apk

import java.security.MessageDigest
import java.util.zip.Adler32

/**
 * Replaces string constants of a dex file in place of a full rebuild.
 *
 * Code refers to strings by index and the runtime requires the index to be sorted, so a constant can only become a
 * string that sorts into the same position; [replace] leaves out the replacements that would not. The new string data
 * goes to the end of the file, which keeps every other offset valid.
 */
class DexStrings private constructor(private val bytes: ByteArray) {
    private val source = bytes.littleEndian()
    private val count = source.getInt(STRING_IDS_SIZE)
    private val idsOffset = source.getInt(STRING_IDS_OFFSET)

    data class Replacement(val bytes: ByteArray, val replaced: Set<String>)

    operator fun get(index: Int): String = decode(source.getInt(idsOffset + index * 4))

    /** Whether [replacement] can take the place of [value]; true as well when the file does not contain [value]. */
    fun accepts(value: String, replacement: String): Boolean {
        val index = indexOf(value)
        return index < 0 ||
            (index == 0 || get(index - 1) < replacement) && (index == count - 1 || replacement < get(index + 1))
    }

    /** Returns null when no constant changes. */
    fun replace(transform: (String) -> String?): Replacement? {
        val changes = sortedMapOf<Int, String>()
        for (index in 0 until count) transform(get(index))?.let { changes[index] = it }
        dropMisplaced(changes)
        if (changes.isEmpty()) return null
        return Replacement(rewrite(changes), changes.keys.mapTo(HashSet(), ::get))
    }

    /** Dropping one replacement can misplace its neighbour, hence the repetition. */
    private fun dropMisplaced(changes: MutableMap<Int, String>) {
        fun current(index: Int) = changes[index] ?: get(index)
        do {
            val misplaced = changes.keys.filter { index ->
                index > 0 && current(index - 1) >= current(index) || index < count - 1 && current(index) >= current(index + 1)
            }
            changes.keys.removeAll(misplaced.toSet())
        } while (misplaced.isNotEmpty())
    }

    private fun rewrite(changes: Map<Int, String>): ByteArray {
        val oldStart = (0 until count).minOf { source.getInt(idsOffset + it * 4) }
        val oldEnd = (0 until count).maxOf { endOf(source.getInt(idsOffset + it * 4)) }
        val out = ByteWriter().bytes(bytes).align(4)
        val newStart = out.size
        val offsets = IntArray(count) { index ->
            val at = out.size
            val old = source.getInt(idsOffset + index * 4)
            val data: ByteArray = changes[index]?.let { encode(it) } ?: bytes.copyOfRange(old, endOf(old))
            out.bytes(data)
            at
        }
        val result = out.align(4).toByteArray()
        val target = result.littleEndian()
        result.fill(0, oldStart, oldEnd)
        offsets.forEachIndexed { index, offset -> target.putInt(idsOffset + index * 4, offset) }
        moveStringSection(result, newStart)

        target.putInt(FILE_SIZE, result.size)
        target.putInt(DATA_SIZE, result.size - target.getInt(DATA_OFFSET))
        MessageDigest.getInstance("SHA-1").run {
            update(result, FILE_SIZE, result.size - FILE_SIZE)
            digest(result, SIGNATURE, SIGNATURE_LENGTH)
        }
        val checksum = Adler32().apply { update(result, SIGNATURE, result.size - SIGNATURE) }.value
        target.putInt(CHECKSUM, checksum.toInt())
        return result
    }

    /** The map lists the sections by ascending offset, so the moved section becomes its last entry. */
    private fun moveStringSection(result: ByteArray, offset: Int) {
        val target = result.littleEndian()
        val map = target.getInt(MAP_OFFSET)
        val items = (0 until target.getInt(map)).map { target.copyRange(map + 4 + it * MAP_ITEM_SIZE, map + 4 + (it + 1) * MAP_ITEM_SIZE) }
        val (strings, others) = items.partition { it.littleEndian().u16(0) == MAP_STRING_DATA }
        strings.single().littleEndian().putInt(8, offset)
        (others + strings).forEachIndexed { index, item -> item.copyInto(result, map + 4 + index * MAP_ITEM_SIZE) }
    }

    private fun indexOf(value: String): Int {
        var low = 0
        var high = count - 1
        while (low <= high) {
            val middle = (low + high) ushr 1
            val order = get(middle).compareTo(value)
            if (order == 0) return middle
            if (order < 0) low = middle + 1 else high = middle - 1
        }
        return -1
    }

    private fun skipLength(offset: Int): Int {
        var at = offset
        while (source.u8(at) and 0x80 != 0) at++
        return at + 1
    }

    private fun endOf(offset: Int): Int {
        var at = skipLength(offset)
        while (bytes[at] != 0.toByte()) at++
        return at + 1
    }

    private fun decode(offset: Int): String {
        var at = skipLength(offset)
        val start = at
        while (bytes[at] > 0) at++
        if (bytes[at] == 0.toByte()) return String(bytes, start, at - start, Charsets.ISO_8859_1)

        at = start
        return buildString {
            while (true) {
                val first = source.u8(at++)
                when {
                    first == 0 -> break
                    first < 0x80 -> append(first.toChar())
                    first and 0xE0 == 0xC0 -> append((first and 0x1F shl 6 or (source.u8(at++) and 0x3F)).toChar())
                    else -> append((first and 0x0F shl 12 or (source.u8(at++) and 0x3F shl 6) or (source.u8(at++) and 0x3F)).toChar())
                }
            }
        }
    }

    private fun encode(value: String): ByteArray {
        val out = ByteWriter()
        var length = value.length
        while (length > 0x7F) {
            out.u8(length and 0x7F or 0x80)
            length = length ushr 7
        }
        out.u8(length)
        for (char in value) {
            val code = char.code
            when {
                code in 1..0x7F -> out.u8(code)
                code < 0x800 -> out.u8(0xC0 or (code ushr 6)).u8(0x80 or (code and 0x3F))
                else -> out.u8(0xE0 or (code ushr 12)).u8(0x80 or (code ushr 6 and 0x3F)).u8(0x80 or (code and 0x3F))
            }
        }
        return out.u8(0).toByteArray()
    }

    companion object {
        private const val CHECKSUM = 8
        private const val SIGNATURE = 12
        private const val SIGNATURE_LENGTH = 20
        private const val FILE_SIZE = 32
        private const val HEADER_SIZE = 36
        private const val MAP_OFFSET = 52
        private const val STRING_IDS_SIZE = 56
        private const val STRING_IDS_OFFSET = 60
        private const val DATA_SIZE = 104
        private const val DATA_OFFSET = 108
        private const val STANDARD_HEADER_SIZE = 0x70
        private const val MAP_ITEM_SIZE = 12
        private const val MAP_STRING_DATA = 0x2002

        /** Returns null for dex containers (version 41), whose sections are shared between several headers. */
        fun parse(bytes: ByteArray): DexStrings? {
            if (bytes.size < STANDARD_HEADER_SIZE || String(bytes, 0, 4, Charsets.ISO_8859_1) != "dex\n") {
                throw ApkFormatException("Not a dex file")
            }
            val source = bytes.littleEndian()
            val standard = source.getInt(HEADER_SIZE) == STANDARD_HEADER_SIZE && source.getInt(FILE_SIZE) == bytes.size
            return if (standard && source.getInt(STRING_IDS_SIZE) > 0) DexStrings(bytes) else null
        }
    }
}
