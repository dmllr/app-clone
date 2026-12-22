package com.eillance.appclone.apk

/** A compiled XML document (AXML). Text content is dropped: neither manifests nor drawables carry any. */
class XmlDocument(val root: XmlElement, private val namespaces: List<Pair<String, String>> = ANDROID_ONLY) {

    fun toByteArray(): ByteArray = XmlDocumentWriter(namespaces).write(root)

    companion object {
        private val ANDROID_ONLY = listOf("android" to ANDROID_NAMESPACE)

        fun parse(bytes: ByteArray): XmlDocument = try {
            parseChunks(bytes)
        } catch (e: IndexOutOfBoundsException) {
            throw ApkFormatException("Truncated compiled XML", e)
        }

        private fun parseChunks(bytes: ByteArray): XmlDocument {
            val source = bytes.littleEndian()
            if (bytes.size < 8 || source.u16(0) != ChunkType.XML) throw ApkFormatException("Not a compiled XML document")
            val end = minOf(source.getInt(4), bytes.size)
            var pool = StringPool.of(emptyList())
            var resourceIds = IntArray(0)
            val namespaces = LinkedHashMap<String, String>()
            val open = ArrayDeque<XmlElement>()
            var root: XmlElement? = null

            var at = source.u16(2)
            while (at + 8 <= end) {
                val headerSize = source.u16(at + 2)
                val size = source.getInt(at + 4)
                if (size < 8) throw ApkFormatException("Chunk of $size bytes at $at")
                val body = at + headerSize
                when (source.u16(at)) {
                    ChunkType.STRING_POOL -> pool = StringPool.parse(source, at)
                    ChunkType.XML_RESOURCE_MAP ->
                        resourceIds = IntArray((size - headerSize) / 4) { source.getInt(body + it * 4) }
                    ChunkType.XML_START_NAMESPACE ->
                        namespaces[pool[source.getInt(body + 4)]] = pool.getOrNull(source.getInt(body)).orEmpty()
                    ChunkType.XML_START_ELEMENT -> {
                        val attributesAt = body + source.u16(body + 8)
                        val attributeSize = source.u16(body + 10)
                        val attributes = (0 until source.u16(body + 12)).mapTo(mutableListOf()) { index ->
                            val attribute = attributesAt + index * attributeSize
                            val name = source.getInt(attribute + 4)
                            val type = source.u8(attribute + 15)
                            val data = source.getInt(attribute + 16)
                            XmlAttribute(
                                pool.getOrNull(source.getInt(attribute)),
                                pool[name],
                                resourceIds.getOrElse(name) { 0 },
                                ResValue(type, data, if (type == ResValue.TYPE_STRING) pool[data] else null),
                            )
                        }
                        val element = XmlElement(
                            pool[source.getInt(body + 4)],
                            pool.getOrNull(source.getInt(body)),
                            attributes,
                            line = source.getInt(at + 8),
                        )
                        open.lastOrNull()?.children?.add(element)
                        if (root == null) root = element
                        open.addLast(element)
                    }
                    ChunkType.XML_END_ELEMENT -> open.removeLastOrNull()
                }
                at += size
            }
            return XmlDocument(
                root ?: throw ApkFormatException("Compiled XML has no root element"),
                namespaces.map { (uri, prefix) -> prefix to uri },
            )
        }
    }
}
