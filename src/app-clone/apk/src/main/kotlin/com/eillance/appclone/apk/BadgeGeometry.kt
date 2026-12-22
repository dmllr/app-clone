package com.eillance.appclone.apk

/** Outline of a badge on a 108 x 108 canvas, the coordinate space of adaptive icon layers. */
class BadgeGeometry(val centerX: Float, val centerY: Float, val radius: Float) {
    val ringRadius: Float get() = radius * 1.16f
    val strokeWidth: Float get() = radius * 0.2f

    fun circle(r: Float): String {
        val diameter = 2 * r
        return "M${centerX - r},${centerY}a$r,$r 0 1,0 $diameter,0a$r,$r 0 1,0 ${-diameter},0z"
    }

    /** The digits of [text] as polylines, scaled to fit the circle. */
    fun digits(text: String): List<List<Pair<Float, Float>>> {
        val glyphs = text.filter(Char::isDigit).take(MAX_DIGITS)
        val width = glyphs.length * GLYPH_WIDTH + (glyphs.length - 1) * GLYPH_GAP
        val scale = minOf(radius * 1.05f / GLYPH_HEIGHT, radius * 1.35f / width)
        return glyphs.flatMapIndexed { index, digit ->
            val left = centerX - width * scale / 2 + index * (GLYPH_WIDTH + GLYPH_GAP) * scale
            val top = centerY - GLYPH_HEIGHT * scale / 2
            STROKES[digit - '0'].map { stroke -> stroke.map { (x, y) -> left + x * scale to top + y * scale } }
        }
    }

    fun digitPath(text: String): String = digits(text).joinToString("") { stroke ->
        stroke.withIndex().joinToString("") { (index, point) -> "${if (index == 0) 'M' else 'L'}${point.first},${point.second}" }
    }

    companion object {
        const val CANVAS = 108

        /** Inside the circle of radius 33 that every launcher mask keeps visible. */
        val ADAPTIVE = BadgeGeometry(69f, 69f, 10.5f)

        /** For icons that are drawn whole, up to their corners. */
        val LEGACY = BadgeGeometry(82f, 82f, 21f)

        private const val MAX_DIGITS = 3
        private const val GLYPH_WIDTH = 4f
        private const val GLYPH_HEIGHT = 6f
        private const val GLYPH_GAP = 2f

        private fun stroke(vararg xy: Int): List<Pair<Float, Float>> = xy.toList().chunked(2) { (x, y) -> x.toFloat() to y.toFloat() }

        private val STROKES = listOf(
            listOf(stroke(1, 0, 3, 0, 4, 1, 4, 5, 3, 6, 1, 6, 0, 5, 0, 1, 1, 0)),
            listOf(stroke(1, 1, 2, 0, 2, 6), stroke(1, 6, 3, 6)),
            listOf(stroke(0, 1, 1, 0, 3, 0, 4, 1, 4, 2, 0, 6, 4, 6)),
            listOf(stroke(0, 0, 4, 0, 2, 2, 4, 4, 4, 5, 3, 6, 1, 6, 0, 5)),
            listOf(stroke(3, 6, 3, 0, 0, 4, 4, 4)),
            listOf(stroke(4, 0, 0, 0, 0, 3, 3, 3, 4, 4, 4, 5, 3, 6, 0, 6)),
            listOf(stroke(3, 0, 1, 0, 0, 1, 0, 5, 1, 6, 3, 6, 4, 5, 4, 4, 3, 3, 0, 3)),
            listOf(stroke(0, 0, 4, 0, 4, 1, 1, 6)),
            listOf(stroke(1, 3, 0, 2, 0, 1, 1, 0, 3, 0, 4, 1, 4, 2, 3, 3, 1, 3, 0, 4, 0, 5, 1, 6, 3, 6, 4, 5, 4, 4, 3, 3)),
            listOf(stroke(4, 3, 1, 3, 0, 2, 0, 1, 1, 0, 3, 0, 4, 1, 4, 5, 3, 6, 1, 6)),
        )
    }
}
