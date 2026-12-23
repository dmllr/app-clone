package com.eillance.appclone.icon

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.BadgeGeometry
import com.eillance.appclone.apk.BadgeStyle

/** Renders app icons as full-bleed adaptive images: 108 units wide, of which launchers show the inner 72. */
class IconRenderer(private val packages: PackageManager) {

    /** Falls back to the system's default icon for an app that is not installed. */
    fun render(packageName: String, badge: Badge?, position: BadgeGeometry = BadgeGeometry.ADAPTIVE): Bitmap {
        val icon = try {
            packages.getApplicationIcon(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            packages.defaultActivityIcon
        }
        return render(icon, badge, position)
    }

    private fun render(icon: Drawable, badge: Badge?, position: BadgeGeometry): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (icon is AdaptiveIconDrawable) {
            icon.background?.fill(canvas, 0)
            icon.foreground?.fill(canvas, 0)
        } else {
            canvas.drawColor(Color.WHITE)
            icon.fill(canvas, SIZE / 4)
        }
        if (badge != null) BadgePainter.paint(canvas, SIZE.toFloat(), badge, BadgeStyle.ADAPTIVE, position)
        return bitmap
    }

    private fun Drawable.fill(canvas: Canvas, inset: Int) {
        setBounds(inset, inset, SIZE - inset, SIZE - inset)
        draw(canvas)
    }

    companion object {
        const val SIZE = 432

        /** The part of the image that shows, relative to its size. */
        const val VISIBLE = 72f / 108f
    }
}
