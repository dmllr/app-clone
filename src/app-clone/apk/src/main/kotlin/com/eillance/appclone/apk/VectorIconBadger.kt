package com.eillance.appclone.apk

/** Draws a [Badge] over an icon that is compiled XML, by nesting the original in a layer list. */
class VectorIconBadger(private val badge: Badge) {

    fun badge(icon: XmlDocument): XmlDocument = when (icon.root.name) {
        "adaptive-icon" -> icon.also { document ->
            for (layer in document.root.children) {
                when (layer.name) {
                    "foreground" -> wrap(layer, vector(BadgeGeometry.ADAPTIVE, monochrome = false))
                    "monochrome" -> wrap(layer, vector(BadgeGeometry.ADAPTIVE, monochrome = true))
                }
            }
        }
        else -> XmlDocument(layers(XmlElement("item").containing(icon.root), vector(BadgeGeometry.LEGACY, monochrome = false)))
    }

    private fun wrap(layer: XmlElement, badge: XmlElement) {
        val original = XmlElement("item").containing(*layer.children.toTypedArray())
        layer[AndroidAttr.DRAWABLE]?.let { original[AndroidAttr.DRAWABLE] = it }
        layer.remove(AndroidAttr.DRAWABLE)
        layer.children.clear()
        layer.containing(layers(original, badge))
    }

    private fun layers(original: XmlElement, badge: XmlElement) =
        XmlElement("layer-list").containing(original, XmlElement("item").containing(badge))

    /** Launchers tint monochrome layers by their alpha, so that variant is an outline instead of a filled disc. */
    private fun vector(geometry: BadgeGeometry, monochrome: Boolean): XmlElement {
        val canvas = BadgeGeometry.CANVAS
        val vector = XmlElement("vector").with(
            AndroidAttr.WIDTH to ResValue.dp(canvas),
            AndroidAttr.HEIGHT to ResValue.dp(canvas),
            AndroidAttr.VIEWPORT_WIDTH to ResValue.float(canvas.toFloat()),
            AndroidAttr.VIEWPORT_HEIGHT to ResValue.float(canvas.toFloat()),
        )
        if (monochrome) {
            vector.containing(outline(geometry.circle(geometry.radius), geometry))
        } else {
            vector.containing(
                disc(geometry.circle(geometry.ringRadius), WHITE),
                disc(geometry.circle(geometry.radius), badge.color),
            )
        }
        return vector.containing(outline(geometry.digitPath(badge.text), geometry))
    }

    private fun disc(path: String, color: Int) = XmlElement("path").with(
        AndroidAttr.PATH_DATA to ResValue.string(path),
        AndroidAttr.FILL_COLOR to ResValue.color(color),
    )

    private fun outline(path: String, geometry: BadgeGeometry) = XmlElement("path").with(
        AndroidAttr.PATH_DATA to ResValue.string(path),
        AndroidAttr.STROKE_COLOR to ResValue.color(WHITE),
        AndroidAttr.STROKE_WIDTH to ResValue.float(geometry.strokeWidth),
        AndroidAttr.STROKE_LINE_CAP to ResValue.int(ROUND),
        AndroidAttr.STROKE_LINE_JOIN to ResValue.int(ROUND),
    )

    private companion object {
        const val WHITE = -1
        const val ROUND = 1
    }
}
