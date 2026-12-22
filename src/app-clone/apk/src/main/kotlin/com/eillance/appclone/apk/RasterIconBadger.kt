package com.eillance.appclone.apk

/** Draws a [Badge] over a PNG or WebP image. Returns null for a file that is not an image it can decode. */
fun interface RasterIconBadger {
    fun badge(image: ByteArray, badge: Badge): ByteArray?
}
