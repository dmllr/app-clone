package com.eillance.appclone.icon

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.BadgeImages
import com.eillance.appclone.apk.BadgeStyle
import java.io.ByteArrayOutputStream

object PngBadges : BadgeImages {
    override fun draw(badge: Badge, style: BadgeStyle): ByteArray {
        val bitmap = Bitmap.createBitmap(IconRenderer.SIZE, IconRenderer.SIZE, Bitmap.Config.ARGB_8888)
        BadgePainter.paint(Canvas(bitmap), bitmap.width.toFloat(), badge, style)
        return png(bitmap)
    }

    override fun drawOver(image: ByteArray, badge: Badge): ByteArray? {
        val options = BitmapFactory.Options().apply { inMutable = true }
        val bitmap = BitmapFactory.decodeByteArray(image, 0, image.size, options) ?: return null
        BadgePainter.paint(Canvas(bitmap), bitmap.width.toFloat(), badge, BadgeStyle.LEGACY)
        return png(bitmap)
    }

    private fun png(bitmap: Bitmap): ByteArray =
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
