package com.eillance.appclone.apk

/** A `Res_value`: a type tag with 32 bits of data, or a string. */
data class ResValue(val type: Int, val data: Int, val string: String? = null) {
    val isReference: Boolean get() = type == TYPE_REFERENCE && data != 0

    companion object {
        const val TYPE_REFERENCE = 0x01
        const val TYPE_STRING = 0x03
        const val TYPE_FLOAT = 0x04
        const val TYPE_DIMENSION = 0x05
        const val TYPE_DECIMAL = 0x10
        const val TYPE_BOOLEAN = 0x12
        const val TYPE_COLOR = 0x1c

        private const val UNIT_DP = 1

        fun string(value: String) = ResValue(TYPE_STRING, 0, value)
        fun reference(id: Int) = ResValue(TYPE_REFERENCE, id)
        fun float(value: Float) = ResValue(TYPE_FLOAT, value.toRawBits())
        fun int(value: Int) = ResValue(TYPE_DECIMAL, value)
        fun color(argb: Int) = ResValue(TYPE_COLOR, argb)
        fun dp(value: Int) = ResValue(TYPE_DIMENSION, value shl 8 or UNIT_DP)
    }
}
