package com.eillance.appclone.apk

import java.nio.ByteBuffer

/** `resources.arsc`: looks values up by id, renames the package and strings, and adds files. Existing ids never change. */
class ResourceTable private constructor(private val headerSize: Int, private val pool: StringPool, private var packages: ByteArray) {
    private var source: ByteBuffer = packages.littleEndian()

    /** All values of a resource, one per configuration; empty for complex resources and ids of other tables. */
    fun values(id: Int): List<ResValue> {
        val found = ArrayList<ResValue>()
        forEachChunk(0, packages.size) { at, size ->
            if (source.u16(at) == ChunkType.TABLE_PACKAGE && source.getInt(at + 8) == id ushr 24) {
                forEachChunk(at + source.u16(at + 2), at + size) { chunk, _ ->
                    if (source.u16(chunk) == ChunkType.TABLE_TYPE && source.u8(chunk + 8) == id ushr 16 and 0xFF) {
                        entry(chunk, id and 0xFFFF)?.let(found::add)
                    }
                }
            }
        }
        return found
    }

    fun string(id: Int): String? = values(id).firstNotNullOfOrNull { it.string }

    fun renamePackage(from: String, to: String) {
        if (to.length >= PACKAGE_NAME_CHARS) throw ApkFormatException("Package name $to is too long")
        forEachChunk(0, packages.size) { at, _ ->
            if (source.u16(at) == ChunkType.TABLE_PACKAGE && packageName(at) == from) {
                for (index in 0 until PACKAGE_NAME_CHARS) {
                    source.putShort(at + 12 + index * 2, to.getOrElse(index) { '\u0000' }.code.toShort())
                }
            }
        }
    }

    fun replaceStrings(transform: (String) -> String): Boolean = pool.replaceAll(transform)

    /** Adds the resource type [typeName] with the files [paths] to the first package, and returns their ids. */
    fun addFiles(typeName: String, paths: List<String>): List<Int> {
        if (packages.size < 8 || source.u16(0) != ChunkType.TABLE_PACKAGE) throw ApkFormatException("The resource table has no package")
        val end = source.getInt(4)
        val result = AddedFiles(source, packageAt = 0).add(typeName, paths.associate { it.substringAfterLast('/').substringBefore('.') to pool.add(it) })
        packages = result.chunk + source.copyRange(end, packages.size)
        source = packages.littleEndian()
        return result.ids
    }

    fun toByteArray(): ByteArray {
        val strings = pool.toByteArray()
        return ByteWriter()
            .u16(ChunkType.TABLE).u16(headerSize).u32(headerSize + strings.size + packages.size)
            .u32(packageCount())
            .bytes(strings).bytes(packages)
            .toByteArray()
    }

    private fun packageCount(): Int {
        var count = 0
        forEachChunk(0, packages.size) { at, _ -> if (source.u16(at) == ChunkType.TABLE_PACKAGE) count++ }
        return count
    }

    private fun packageName(at: Int): String = buildString {
        for (index in 0 until PACKAGE_NAME_CHARS) {
            val char = source.u16(at + 12 + index * 2)
            if (char == 0) break
            append(char.toChar())
        }
    }

    private fun entry(chunk: Int, index: Int): ResValue? {
        val flags = source.u8(chunk + 9)
        val count = source.getInt(chunk + 12)
        val entries = chunk + source.getInt(chunk + 16)
        val offsets = chunk + source.u16(chunk + 2)
        val offset = when {
            flags and FLAG_SPARSE != 0 ->
                (0 until count).firstOrNull { source.u16(offsets + it * 4) == index }?.let { source.u16(offsets + it * 4 + 2) * 4 }
            index >= count -> null
            flags and FLAG_OFFSET16 != 0 -> source.u16(offsets + index * 2).takeIf { it != 0xFFFF }?.times(4)
            else -> source.getInt(offsets + index * 4).takeIf { it != -1 }
        } ?: return null

        val at = entries + offset
        val entryFlags = source.u16(at + 2)
        return when {
            entryFlags and ENTRY_COMPACT != 0 -> value(entryFlags ushr 8, source.getInt(at + 4))
            entryFlags and ENTRY_COMPLEX != 0 -> null
            else -> (at + source.u16(at)).let { value(source.u8(it + 3), source.getInt(it + 4)) }
        }
    }

    private fun value(type: Int, data: Int) =
        ResValue(type, data, if (type == ResValue.TYPE_STRING) pool.getOrNull(data) else null)

    private inline fun forEachChunk(from: Int, to: Int, action: (at: Int, size: Int) -> Unit) {
        var at = from
        while (at + 8 <= to) {
            val size = source.getInt(at + 4)
            if (size < 8 || at + size > to) throw ApkFormatException("Broken resource chunk at $at")
            action(at, size)
            at += size
        }
    }

    companion object {
        private const val PACKAGE_NAME_CHARS = 128
        private const val FLAG_SPARSE = 0x01
        private const val FLAG_OFFSET16 = 0x02
        private const val ENTRY_COMPLEX = 0x0001
        private const val ENTRY_COMPACT = 0x0008

        fun parse(bytes: ByteArray): ResourceTable {
            val source = bytes.littleEndian()
            if (bytes.size < 12 || source.u16(0) != ChunkType.TABLE) throw ApkFormatException("Not a resource table")
            val headerSize = source.u16(2)
            val poolSize = source.getInt(headerSize + 4)
            return ResourceTable(
                headerSize,
                StringPool.parse(source, headerSize),
                source.copyRange(headerSize + poolSize, source.getInt(4)),
            )
        }
    }
}
