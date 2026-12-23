package com.eillance.appclone.launch

import android.content.Context
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.apk.BadgeGeometry
import com.eillance.appclone.engine.Profile
import com.eillance.appclone.icon.IconRenderer

/** Shortcuts to profiles on the home screen. */
class HomeShortcuts(private val context: Context) {
    private val shortcuts = context.getSystemService(ShortcutManager::class.java)

    /** Lets the launcher ask where to put the shortcut. Returns false when it cannot hold any. */
    fun pin(profile: Profile): Boolean =
        shortcuts.isRequestPinShortcutSupported && shortcuts.requestPinShortcut(shortcut(profile), null)

    /** Brings the name and the icon up to date, if the profile has a shortcut. */
    fun update(profile: Profile) {
        if (shortcuts.pinnedShortcuts.any { it.id == id(profile) }) shortcuts.updateShortcuts(listOf(shortcut(profile)))
    }

    fun disable(profile: Profile) = shortcuts.disableShortcuts(listOf(id(profile)))

    /** Launchers put the icon of the app that made a shortcut in the bottom corner, so the badge goes to the top. */
    internal fun icon(profile: Profile): Bitmap {
        val badge = Badge(profile.badgeText, profile.badgeColor)
        return IconRenderer(context.packageManager).render(profile.packageName, badge, BadgeGeometry.ADAPTIVE_TOP)
    }

    private fun shortcut(profile: Profile): ShortcutInfo =
        ShortcutInfo.Builder(context, id(profile))
            .setShortLabel(profile.name)
            .setIcon(Icon.createWithAdaptiveBitmap(icon(profile)))
            .setIntent(LaunchCloneActivity.intent(context, profile))
            .build()

    private fun id(profile: Profile) = "profile-${profile.id}"
}
