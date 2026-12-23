package com.eillance.appclone.apk

/** Draws badges. Their text can be anything, emoji included, so this takes the platform's fonts. */
interface BadgeImages {
    /** A square PNG of [BadgeGeometry.CANVAS] units with nothing but the badge. */
    fun draw(badge: Badge, style: BadgeStyle): ByteArray

    /** Draws [badge] over a PNG or WebP image. Returns null for a file that is not an image it can decode. */
    fun drawOver(image: ByteArray, badge: Badge): ByteArray?
}
