package com.eillance.appclone.apk

import java.nio.ByteBuffer

/** Rebuilds a package chunk of a resource table with one more resource type, whose entries are files. */
internal class AddedFiles(private val table: ByteBuffer, private val packageAt: Int) {
    private val headerSize = table.u16(packageAt + 2)
    private val end = packageAt + table.getInt(packageAt + 4)
    private val typeNamesAt = packageAt + table.getInt(packageAt + TYPE_NAMES)
    private val keyNamesAt = packageAt + table.getInt(packageAt + KEY_NAMES)
    private val typeNames = StringPool.parse(table, typeNamesAt)
    private val keyNames = StringPool.parse(table, keyNamesAt)

    /** The new package chunk, and the ids of the files in it. */
    class Result(val chunk: ByteArray, val ids: List<Int>)

    /** [paths] maps the names of the new resources to indexes in the table's string pool. */
    fun add(typeName: String, paths: Map<String, Int>): Result {
        val typeIdOffset = if (headerSize >= TYPE_ID_OFFSET + 4) table.getInt(packageAt + TYPE_ID_OFFSET) else 0
        val typeId = typeNames.add(typeName) + 1 + typeIdOffset
        if (typeId > 0xFF) throw ApkFormatException("No room for another resource type")
        val added = ByteWriter().bytes(typeSpec(typeId, paths.size)).bytes(type(typeId, paths)).toByteArray()

        val types = typeNames.toByteArray()
        val keys = keyNames.toByteArray()
        val rest = otherChunks()
        val header = table.copyRange(packageAt, packageAt + headerSize).littleEndian()
            .putInt(4, headerSize + types.size + keys.size + rest.size + added.size)
            .putInt(TYPE_NAMES, headerSize)
            .putInt(KEY_NAMES, headerSize + types.size)
        val chunk = ByteWriter().bytes(header.array()).bytes(types).bytes(keys).bytes(rest).bytes(added).toByteArray()
        val firstId = table.getInt(packageAt + 8) shl 24 or (typeId shl 16)
        return Result(chunk, paths.keys.indices.map { firstId or it })
    }

    private fun otherChunks(): ByteArray {
        val out = ByteWriter()
        var at = packageAt + headerSize
        while (at + 8 <= end) {
            val size = table.getInt(at + 4)
            if (size < 8 || at + size > end) throw ApkFormatException("Broken resource chunk at $at")
            if (at != typeNamesAt && at != keyNamesAt) out.bytes(table.copyRange(at, at + size))
            at += size
        }
        return out.toByteArray()
    }

    private fun typeSpec(typeId: Int, count: Int) = ByteWriter()
        .u16(ChunkType.TABLE_TYPE_SPEC).u16(TYPE_SPEC_HEADER_SIZE).u32(TYPE_SPEC_HEADER_SIZE + count * 4)
        .u8(typeId).u8(0).u16(0).u32(count)
        .apply { repeat(count) { u32(0) } }
        .toByteArray()

    private fun type(typeId: Int, paths: Map<String, Int>): ByteArray {
        val entriesStart = TYPE_HEADER_SIZE + paths.size * 4
        val out = ByteWriter()
            .u16(ChunkType.TABLE_TYPE).u16(TYPE_HEADER_SIZE).u32(entriesStart + paths.size * ENTRY_SIZE)
            .u8(typeId).u8(0).u16(0).u32(paths.size).u32(entriesStart)
            .bytes(configuration())
        repeat(paths.size) { out.u32(it * ENTRY_SIZE) }
        for ((name, path) in paths) {
            out.u16(8).u16(0).u32(keyNames.add(name))
            out.u16(8).u8(0).u8(ResValue.TYPE_STRING).u32(path)
        }
        return out.toByteArray()
    }

    /** Any device; the density tells the system the size the images are drawn for. */
    private fun configuration(): ByteArray =
        ByteArray(CONFIG_SIZE).littleEndian().putInt(0, CONFIG_SIZE).putShort(14, DENSITY_XXXHDPI).array()

    private companion object {
        const val TYPE_NAMES = 268
        const val KEY_NAMES = 276
        const val TYPE_ID_OFFSET = 284
        const val TYPE_SPEC_HEADER_SIZE = 16
        const val CONFIG_SIZE = 64
        const val TYPE_HEADER_SIZE = 20 + CONFIG_SIZE
        const val ENTRY_SIZE = 16
        const val DENSITY_XXXHDPI: Short = 640
    }
}
