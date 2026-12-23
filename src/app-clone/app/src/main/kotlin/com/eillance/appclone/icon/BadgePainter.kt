package com.eillance.appclone.icon

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.BadgeGeometry
import com.eillance.appclone.apk.BadgeStyle
import kotlin.math.hypot

/** Paints a badge on a square canvas that shows an icon. */
object BadgePainter {
    private const val REFERENCE_SIZE = 100f

    /** The text size for a radius of 1 at which a capital letter fills the disc comfortably. */
    private const val MAX_TEXT_SIZE = 1.55f

    /** How far the corners of the text may reach towards the edge of the disc. */
    private const val REACH = 0.88f

    fun paint(canvas: Canvas, size: Float, badge: Badge, style: BadgeStyle, geometry: BadgeGeometry = style.geometry) {
        canvas.save()
        canvas.scale(size / BadgeGeometry.CANVAS, size / BadgeGeometry.CANVAS)
        if (style == BadgeStyle.MONOCHROME) paintOutline(canvas, geometry) else paintDisc(canvas, geometry, badge.color)
        paintText(canvas, badge.text, style, geometry)
        canvas.restore()
    }

    private fun paintDisc(canvas: Canvas, geometry: BadgeGeometry, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        canvas.drawCircle(geometry.centerX, geometry.centerY, geometry.ringRadius, paint)
        paint.color = color
        canvas.drawCircle(geometry.centerX, geometry.centerY, geometry.radius, paint)
    }

    private fun paintOutline(canvas: Canvas, geometry: BadgeGeometry) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = geometry.strokeWidth
        }
        canvas.drawCircle(geometry.centerX, geometry.centerY, geometry.radius, paint)
    }

    private fun paintText(canvas: Canvas, text: String, style: BadgeStyle, geometry: BadgeGeometry) {
        // Linear text scales without the rounding that hinting would add at this canvas' tiny text sizes.
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.DEFAULT_BOLD
            textSize = REFERENCE_SIZE
            if (style == BadgeStyle.MONOCHROME) colorFilter = ColorMatrixColorFilter(LIGHTNESS_TO_ALPHA)
        }
        val bounds = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        val reach = hypot(bounds.width().toFloat(), bounds.height().toFloat()) / 2
        val scale = geometry.radius * minOf(MAX_TEXT_SIZE / REFERENCE_SIZE, REACH / reach)
        canvas.save()
        canvas.translate(geometry.centerX, geometry.centerY)
        canvas.scale(scale, scale)
        canvas.drawText(text, -bounds.exactCenterX(), -bounds.exactCenterY(), paint)
        canvas.restore()
    }

    /** Leaves white text as it is, and turns the shades of an emoji into something that survives tinting. */
    private val LIGHTNESS_TO_ALPHA = ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0.15f, 0.5f, 0.05f, 0.3f, 0f,
        ),
    )
}
