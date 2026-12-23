package com.eillance.appclone.apk

/** A `Res_value`: a type tag with 32 bits of data, or a string. */
data class ResValue(val type: Int, val data: Int, val string: String? = null) {
    val isReference: Boolean get() = type == TYPE_REFERENCE && data != 0

    companion object {
        const val TYPE_REFERENCE = 0x01
        const val TYPE_STRING = 0x03
        const val TYPE_BOOLEAN = 0x12
        const val TYPE_COLOR = 0x1c

        fun string(value: String) = ResValue(TYPE_STRING, 0, value)
        fun reference(id: Int) = ResValue(TYPE_REFERENCE, id)
        fun color(argb: Int) = ResValue(TYPE_COLOR, argb)
    }
}
