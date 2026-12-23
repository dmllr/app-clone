package com.eillance.appclone.apk

import java.nio.ByteBuffer

/**
 * A `ResStringPool` that keeps every untouched string in its original encoding, so that indexes, styles and
 * oddly encoded entries survive a rewrite.
 */
internal class StringPool private constructor(
    private val utf8: Boolean,
    private val entries: MutableList<ByteArray>,
    private val styleOffsets: ByteArray,
    private val styles: ByteArray,
) {
    val size: Int get() = entries.size

    operator fun get(index: Int): String =
        if (utf8) decodeUtf8(entries[index].littleEndian(), 0) else decodeUtf16(entries[index].littleEndian(), 0)

    fun getOrNull(index: Int): String? = if (index in entries.indices) get(index) else null

    /** Replaces every string for which [transform] returns a different one, and tells whether there was any. */
    fun replaceAll(transform: (String) -> String): Boolean {
        var changed = false
        for (index in entries.indices) {
            val old = get(index)
            val new = transform(old)
            if (new != old) {
                entries[index] = encode(new, utf8)
                changed = true
            }
        }
        return changed
    }

    /** Returns the index of the new string. */
    fun add(value: String): Int {
        entries += encode(value, utf8)
        return entries.lastIndex
    }

    fun toByteArray(): ByteArray {
        val data = ByteWriter()
        val offsets = IntArray(entries.size)
        entries.forEachIndexed { index, entry ->
            offsets[index] = data.size
            data.bytes(entry)
        }
        data.align(4)
        val stringsStart = HEADER_SIZE + entries.size * 4 + styleOffsets.size
        val stylesStart = if (styleOffsets.isEmpty()) 0 else stringsStart + data.size
        val total = stringsStart + data.size + styles.size
        return ByteWriter()
            .u16(ChunkType.STRING_POOL).u16(HEADER_SIZE).u32(total)
            .u32(entries.size).u32(styleOffsets.size / 4).u32(if (utf8) FLAG_UTF8 else 0)
            .u32(stringsStart).u32(stylesStart)
            .apply { offsets.forEach(::u32) }
            .bytes(styleOffsets).bytes(data.toByteArray()).bytes(styles)
            .toByteArray()
    }

    companion object {
        private const val HEADER_SIZE = 28
        private const val FLAG_UTF8 = 0x100

        fun of(strings: List<String>): StringPool =
            StringPool(false, strings.mapTo(mutableListOf()) { encode(it, utf8 = false) }, ByteArray(0), ByteArray(0))

        fun parse(source: ByteBuffer, start: Int): StringPool {
            if (source.u16(start) != ChunkType.STRING_POOL) throw ApkFormatException("No string pool at $start")
            val headerSize = source.u16(start + 2)
            val end = start + source.getInt(start + 4)
            val count = source.getInt(start + 8)
            val styleCount = source.getInt(start + 12)
            val utf8 = source.getInt(start + 16) and FLAG_UTF8 != 0
            val stringsStart = start + source.getInt(start + 20)
            val stylesStart = source.getInt(start + 24)
            val offsets = start + headerSize
            val entries = (0 until count).mapTo(ArrayList(count)) { index ->
                val at = stringsStart + source.getInt(offsets + index * 4)
                source.copyRange(at, if (utf8) endOfUtf8(source, at) else endOfUtf16(source, at))
            }
            val styleTable = offsets + count * 4
            return StringPool(
                utf8,
                entries,
                source.copyRange(styleTable, styleTable + styleCount * 4),
                if (styleCount == 0) ByteArray(0) else source.copyRange(start + stylesStart, end),
            )
        }

        private fun encode(value: String, utf8: Boolean): ByteArray = if (utf8) encodeUtf8(value) else encodeUtf16(value)

        private fun encodeUtf8(value: String): ByteArray {
            val bytes = value.toByteArray(Charsets.UTF_8)
            if (bytes.size > 0x7FFF) throw ApkFormatException("String of ${bytes.size} bytes does not fit a UTF-8 pool")
            val out = ByteWriter()
            for (length in intArrayOf(value.length, bytes.size)) {
                if (length > 0x7F) out.u8(length ushr 8 or 0x80)
                out.u8(length and 0xFF)
            }
            return out.bytes(bytes).u8(0).toByteArray()
        }

        private fun encodeUtf16(value: String): ByteArray {
            val out = ByteWriter()
            if (value.length > 0x7FFF) out.u16(value.length ushr 16 or 0x8000)
            out.u16(value.length and 0xFFFF)
            value.forEach { out.u16(it.code) }
            return out.u16(0).toByteArray()
        }

        private fun lengthSizeUtf8(source: ByteBuffer, at: Int): Int = if (source.u8(at) and 0x80 != 0) 2 else 1

        private fun lengthUtf8(source: ByteBuffer, at: Int): Int {
            val first = source.u8(at)
            return if (first and 0x80 != 0) (first and 0x7F shl 8) or source.u8(at + 1) else first
        }

        private fun bodyUtf8(source: ByteBuffer, at: Int): IntRange {
            val byteLengthAt = at + lengthSizeUtf8(source, at)
            val body = byteLengthAt + lengthSizeUtf8(source, byteLengthAt)
            return body until body + lengthUtf8(source, byteLengthAt)
        }

        private fun decodeUtf8(source: ByteBuffer, at: Int): String {
            val body = bodyUtf8(source, at)
            return String(source.copyRange(body.first, body.last + 1), Charsets.UTF_8)
        }

        private fun endOfUtf8(source: ByteBuffer, at: Int): Int = bodyUtf8(source, at).last + 2

        private fun bodyUtf16(source: ByteBuffer, at: Int): IntRange {
            val first = source.u16(at)
            if (first and 0x8000 == 0) return at + 2 until at + 2 + first * 2
            val length = (first and 0x7FFF shl 16) or source.u16(at + 2)
            return at + 4 until at + 4 + length * 2
        }

        private fun decodeUtf16(source: ByteBuffer, at: Int): String {
            val body = bodyUtf16(source, at)
            return String(source.copyRange(body.first, body.last + 1), Charsets.UTF_16LE)
        }

        private fun endOfUtf16(source: ByteBuffer, at: Int): Int = bodyUtf16(source, at).last + 3
    }
}
