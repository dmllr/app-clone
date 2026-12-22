package com.eillance.appclone.icon

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.BadgeGeometry
import com.eillance.appclone.apk.RasterIconBadger
import java.io.ByteArrayOutputStream

object BitmapIconBadger : RasterIconBadger {
    override fun badge(image: ByteArray, badge: Badge): ByteArray? {
        val options = BitmapFactory.Options().apply { inMutable = true }
        val bitmap = BitmapFactory.decodeByteArray(image, 0, image.size, options) ?: return null
        BadgePainter.paint(Canvas(bitmap), bitmap.width.toFloat(), badge, BadgeGeometry.LEGACY)
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }
}
