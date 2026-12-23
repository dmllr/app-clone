package com.eillance.appclone.apk

import java.text.BreakIterator

/** The mark that tells a clone from its original. */
data class Badge(val text: String, val color: Int) {
    companion object {
        /** More than this is not legible at the size of a launcher icon. */
        const val MAX_CHARACTERS = 2

        /** `<meta-data>` of a clone, from which its badge can be read back. */
        const val TEXT_META_DATA = "com.eillance.appclone.badge.text"
        const val COLOR_META_DATA = "com.eillance.appclone.badge.color"

        /** The part of [input] that fits a badge. Counts characters as people see them: an emoji is one. */
        fun limit(input: String): String {
            val text = input.filterNot { it.isWhitespace() || it.isISOControl() }
            val characters = BreakIterator.getCharacterInstance().apply { setText(text) }
            val end = characters.next(MAX_CHARACTERS)
            return if (end == BreakIterator.DONE) text else text.substring(0, end)
        }
    }
}
