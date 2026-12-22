package com.eillance.appclone.apk

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal fun ByteArray.littleEndian(): ByteBuffer = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)

internal fun ByteBuffer.u8(offset: Int): Int = get(offset).toInt() and 0xFF

internal fun ByteBuffer.u16(offset: Int): Int = getShort(offset).toInt() and 0xFFFF

internal fun ByteBuffer.copyRange(from: Int, to: Int): ByteArray {
    if (from < 0 || to < from || to > limit()) throw ApkFormatException("Range $from..$to is outside of ${limit()} bytes")
    return ByteArray(to - from).also { duplicate().position(from).get(it) }
}

/** Little-endian output for the chunk formats of Android resources. */
internal class ByteWriter {
    private val out = ByteArrayOutputStream()

    val size: Int get() = out.size()

    fun u8(value: Int) = apply { out.write(value) }

    fun u16(value: Int) = apply { u8(value and 0xFF).u8(value ushr 8 and 0xFF) }

    fun u32(value: Int) = apply { u16(value and 0xFFFF).u16(value ushr 16) }

    fun bytes(value: ByteArray) = apply { out.write(value, 0, value.size) }

    fun align(alignment: Int) = apply { while (size % alignment != 0) u8(0) }

    fun toByteArray(): ByteArray = out.toByteArray()
}
