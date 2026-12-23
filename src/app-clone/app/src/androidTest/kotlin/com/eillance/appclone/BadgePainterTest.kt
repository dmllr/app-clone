package com.eillance.appclone

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.BadgeStyle
import com.eillance.appclone.icon.BadgePainter
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BadgePainterTest {
    private val texts = listOf("0", "2", "42", "W", "WM", "gy", "Åß", "工作", "عم", "🏠", "👨‍👩‍👧", "🇩🇪", "🏠💼", "2❤️")

    private fun paint(text: String, style: BadgeStyle): Bitmap =
        Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888).also { BadgePainter.paint(Canvas(it), SIZE.toFloat(), Badge(text, COLOR), style) }

    /** Calls [visit] with the distance of every pixel from the badge's center, in units of its radius. */
    private fun Bitmap.forEachPixel(style: BadgeStyle, visit: (distance: Float, pixel: Int) -> Unit) {
        val geometry = style.geometry
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val distance = hypot((x + 0.5f) * UNIT - geometry.centerX, (y + 0.5f) * UNIT - geometry.centerY)
            visit(distance / geometry.radius, getPixel(x, y))
        }
    }

    @Test
    fun anyTextStaysInsideTheDiscAndShows() {
        for (style in listOf(BadgeStyle.ADAPTIVE, BadgeStyle.LEGACY)) for (text in texts) {
            var inside = 0
            var marked = 0
            paint(text, style).forEachPixel(style) { distance, pixel ->
                if (distance > 1.2f) assertEquals("$text paints outside of $style", Color.TRANSPARENT, pixel)
                if (distance in 0.93f..0.97f) assertEquals("$text touches the edge of $style", COLOR, pixel)
                if (distance < 0.93f) inside++
                if (distance < 0.93f && pixel != COLOR) marked++
            }
            assertTrue("$text covers $marked of $inside pixels of $style", marked > inside / 20)
        }
    }

    /** Launchers replace all colors of this layer, so only a varying alpha leaves something to recognize. */
    @Test
    fun aMonochromeEmojiIsMoreThanItsOutline() {
        val alphas = HashSet<Int>()
        paint("🏠", BadgeStyle.MONOCHROME).forEachPixel(BadgeStyle.MONOCHROME) { distance, pixel ->
            if (distance < 0.4f) alphas += Color.alpha(pixel) / 32
        }
        assertTrue("Only the alphas $alphas", alphas.size >= 3)
    }

    private companion object {
        const val SIZE = 432
        const val UNIT = 108f / SIZE
        const val COLOR = 0xFF1E88E5.toInt()
    }
}
