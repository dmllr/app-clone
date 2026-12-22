package com.eillance.appclone.apk

internal class XmlDocumentWriter(private val namespaces: List<Pair<String, String>>) {
    private val strings = ArrayList<String>()
    private val stringIndex = HashMap<String, Int>()

    /** Attribute names with a resource id lead the pool: the resource map pairs with it by position. */
    private val attributeNameIndex = HashMap<Pair<String, Int>, Int>()

    fun write(root: XmlElement): ByteArray {
        val resourceIds = (sequenceOf(root) + root.descendants())
            .flatMap { it.attributes }
            .filter { it.resourceId != 0 }
            .map { it.name to it.resourceId }
            .distinct()
            .sortedBy { it.second }
            .toList()
        resourceIds.forEachIndexed { index, name ->
            strings += name.first
            attributeNameIndex[name] = index
        }

        val body = ByteWriter()
        for ((prefix, uri) in namespaces) namespace(body, ChunkType.XML_START_NAMESPACE, prefix, uri, root.line)
        element(body, root)
        for ((prefix, uri) in namespaces.asReversed()) namespace(body, ChunkType.XML_END_NAMESPACE, prefix, uri, root.line)

        val pool = StringPool.of(strings).toByteArray()
        val resourceMapSize = 8 + resourceIds.size * 4
        return ByteWriter()
            .u16(ChunkType.XML).u16(8).u32(8 + pool.size + resourceMapSize + body.size)
            .bytes(pool)
            .u16(ChunkType.XML_RESOURCE_MAP).u16(8).u32(resourceMapSize)
            .apply { resourceIds.forEach { u32(it.second) } }
            .bytes(body.toByteArray())
            .toByteArray()
    }

    private fun index(value: String?): Int =
        if (value == null) -1 else stringIndex.getOrPut(value) { strings.add(value).let { strings.lastIndex } }

    private fun node(out: ByteWriter, type: Int, size: Int, line: Int) {
        out.u16(type).u16(NODE_HEADER_SIZE).u32(size).u32(line).u32(-1)
    }

    private fun namespace(out: ByteWriter, type: Int, prefix: String, uri: String, line: Int) {
        node(out, type, NODE_HEADER_SIZE + 8, line)
        out.u32(index(prefix)).u32(index(uri))
    }

    private fun element(out: ByteWriter, element: XmlElement) {
        // The framework looks attributes up with a merge over ascending resource ids.
        val attributes = element.attributes.sortedBy { if (it.resourceId == 0) Long.MAX_VALUE else it.resourceId.toLong() }
        fun position(matches: (XmlAttribute) -> Boolean) = attributes.indexOfFirst(matches) + 1

        node(out, ChunkType.XML_START_ELEMENT, NODE_HEADER_SIZE + 20 + attributes.size * ATTRIBUTE_SIZE, element.line)
        out.u32(index(element.namespace)).u32(index(element.name))
            .u16(20).u16(ATTRIBUTE_SIZE).u16(attributes.size)
            .u16(position { it.resourceId == ID_ATTRIBUTE })
            .u16(position { it.namespace == null && it.name == "class" })
            .u16(position { it.namespace == null && it.name == "style" })
        for (attribute in attributes) {
            val name = attributeNameIndex[attribute.name to attribute.resourceId] ?: index(attribute.name)
            val string = attribute.value.string
            out.u32(index(attribute.namespace)).u32(name).u32(index(string))
                .u16(8).u8(0).u8(attribute.value.type)
                .u32(if (string != null) index(string) else attribute.value.data)
        }
        element.children.forEach { element(out, it) }
        node(out, ChunkType.XML_END_ELEMENT, NODE_HEADER_SIZE + 8, element.line)
        out.u32(index(element.namespace)).u32(index(element.name))
    }

    private companion object {
        const val NODE_HEADER_SIZE = 16
        const val ATTRIBUTE_SIZE = 20
        const val ID_ATTRIBUTE = 0x010100d0
    }
}
