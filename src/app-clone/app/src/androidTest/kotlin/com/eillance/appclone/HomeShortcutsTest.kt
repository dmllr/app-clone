package com.eillance.appclone

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.eillance.appclone.apk.BadgeGeometry
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.launch.HomeShortcuts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeShortcutsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Launchers cover the bottom corner with the icon of the app that made the shortcut. */
    @Test
    fun theBadgeIsInTheTopRightCorner() {
        val profile = Profile(
            id = 1,
            packageName = context.packageName,
            name = "Shortcut",
            badgeText = "W",
            badgeColor = COLOR,
            token = "",
            createdAt = 0,
        )
        val icon = HomeShortcuts(context).icon(profile)
        assertEquals(COLOR, icon.discPixel(centerX = 67f, centerY = 41f))
        assertNotEquals(COLOR, icon.discPixel(centerX = 67f, centerY = 67f))
    }

    /** A pixel of the badge's disc above its text. */
    private fun Bitmap.discPixel(centerX: Float, centerY: Float): Int {
        val unit = width / BadgeGeometry.CANVAS.toFloat()
        return getPixel((centerX * unit).toInt(), ((centerY - 0.95f * BadgeGeometry.ADAPTIVE.radius) * unit).toInt())
    }

    private companion object {
        const val COLOR = 0xFFFF00FF.toInt()
    }
}
