package com.eillance.appclone.apk

internal const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

/** An attribute of a compiled XML element; [resourceId] is 0 when the name has none. */
data class XmlAttribute(val namespace: String?, val name: String, val resourceId: Int, val value: ResValue)

/** An element of a compiled XML document. */
class XmlElement(
    val name: String,
    val namespace: String? = null,
    val attributes: MutableList<XmlAttribute> = mutableListOf(),
    val children: MutableList<XmlElement> = mutableListOf(),
    val line: Int = 0,
) {
    operator fun get(attr: AndroidAttr): ResValue? = attributes.firstOrNull { it.resourceId == attr.id }?.value

    fun string(attr: AndroidAttr): String? = get(attr)?.string

    operator fun set(attr: AndroidAttr, value: ResValue) =
        put(XmlAttribute(ANDROID_NAMESPACE, attr.attrName, attr.id, value)) { it.resourceId == attr.id }

    fun remove(attr: AndroidAttr) {
        attributes.removeAll { it.resourceId == attr.id }
    }

    fun plain(name: String): ResValue? = attributes.firstOrNull { it.namespace == null && it.name == name }?.value

    fun setPlain(name: String, value: ResValue) =
        put(XmlAttribute(null, name, 0, value)) { it.namespace == null && it.name == name }

    fun children(name: String): List<XmlElement> = children.filter { it.name == name }

    fun descendants(): Sequence<XmlElement> = sequence {
        for (child in children) {
            yield(child)
            yieldAll(child.descendants())
        }
    }

    fun with(vararg values: Pair<AndroidAttr, ResValue>) = apply { values.forEach { (attr, value) -> set(attr, value) } }

    fun containing(vararg elements: XmlElement) = apply { children += elements }

    private fun put(attribute: XmlAttribute, matches: (XmlAttribute) -> Boolean) {
        val index = attributes.indexOfFirst(matches)
        if (index < 0) attributes += attribute else attributes[index] = attribute
    }
}
