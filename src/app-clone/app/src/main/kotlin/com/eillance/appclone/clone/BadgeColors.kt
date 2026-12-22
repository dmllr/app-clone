package com.eillance.appclone.clone

/** The colors a badge can have. */
object BadgeColors {
    val all: List<Int> =
        listOf(0xFFE53935, 0xFFFB8C00, 0xFF43A047, 0xFF00897B, 0xFF1E88E5, 0xFF8E24AA, 0xFF37474F).map { it.toInt() }

    /** The color proposed for a clone; numbers start at 2. */
    fun forNumber(number: Int): Int = all[(number - 2).mod(all.size)]
}
