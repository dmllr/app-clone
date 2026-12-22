package com.eillance.appclone.icon

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.BadgeGeometry

/** Paints the same badge that `VectorIconBadger` writes as XML. */
object BadgePainter {
    fun paint(canvas: Canvas, size: Float, badge: Badge, geometry: BadgeGeometry) {
        canvas.save()
        canvas.scale(size / BadgeGeometry.CANVAS, size / BadgeGeometry.CANVAS)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(geometry.centerX, geometry.centerY, geometry.ringRadius, fill)
        fill.color = badge.color
        canvas.drawCircle(geometry.centerX, geometry.centerY, geometry.radius, fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = geometry.strokeWidth
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (points in geometry.digits(badge.text)) {
            val path = Path().apply {
                points.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(x, y) else lineTo(x, y) }
            }
            canvas.drawPath(path, stroke)
        }
        canvas.restore()
    }
}
