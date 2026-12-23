package com.eillance.appclone.apk

/** Puts a badge over an icon that is compiled XML, by nesting the original in a layer list. [badges] are drawable ids. */
internal class VectorIconBadger(private val badges: Map<BadgeStyle, Int>) {

    fun badge(icon: XmlDocument): XmlDocument = when (icon.root.name) {
        "adaptive-icon" -> icon.also { document ->
            for (layer in document.root.children) {
                when (layer.name) {
                    "foreground" -> wrap(layer, BadgeStyle.ADAPTIVE)
                    "monochrome" -> wrap(layer, BadgeStyle.MONOCHROME)
                }
            }
        }
        else -> XmlDocument(layers(XmlElement("item").containing(icon.root), BadgeStyle.LEGACY))
    }

    private fun wrap(layer: XmlElement, style: BadgeStyle) {
        val original = XmlElement("item").containing(*layer.children.toTypedArray())
        layer[AndroidAttr.DRAWABLE]?.let { original[AndroidAttr.DRAWABLE] = it }
        layer.remove(AndroidAttr.DRAWABLE)
        layer.children.clear()
        layer.containing(layers(original, style))
    }

    private fun layers(original: XmlElement, style: BadgeStyle): XmlElement {
        val badge = XmlElement("bitmap").with(AndroidAttr.SRC to ResValue.reference(badges.getValue(style)))
        return XmlElement("layer-list").containing(original, XmlElement("item").containing(badge))
    }
}
