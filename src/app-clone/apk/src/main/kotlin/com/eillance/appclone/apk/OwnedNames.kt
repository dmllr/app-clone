package com.eillance.appclone.apk

/** The system-wide unique names an app declares. Two installed apps cannot declare the same ones. */
class OwnedNames(val packageName: String, val authorities: Set<String>, val permissions: Set<String>) {

    /** The constant that replaces [value] in dex code, or null when it is not one of the owned names. */
    fun replaceConstant(value: String, identity: CloneIdentity): String? = when {
        value == packageName -> identity.target
        value in authorities || value in permissions -> identity.constant(value)
        value.startsWith(CONTENT_SCHEME) -> {
            val authority = value.substring(CONTENT_SCHEME.length).substringBefore('/')
            if (authority in authorities) CONTENT_SCHEME + identity.constant(authority) + value.substring(CONTENT_SCHEME.length + authority.length) else null
        }
        else -> null
    }

    companion object {
        private const val CONTENT_SCHEME = "content://"
        private val PERMISSION_TAGS = setOf("permission", "permission-tree", "permission-group")

        fun of(manifests: List<XmlElement>, string: (Int) -> String?): OwnedNames {
            val base = manifests.first()
            val elements = manifests.flatMap { it.descendants() }
            return OwnedNames(
                packageName = base.plain("package")?.string ?: throw ApkFormatException("The manifest names no package"),
                authorities = elements.filter { it.name == "provider" }
                    .mapNotNull { it[AndroidAttr.AUTHORITIES]?.resolve(string) }
                    .flatMapTo(LinkedHashSet()) { it.split(';') }
                    .apply { remove("") },
                permissions = elements.filter { it.name in PERMISSION_TAGS }
                    .mapNotNullTo(LinkedHashSet()) { it[AndroidAttr.NAME]?.resolve(string) },
            )
        }
    }
}

internal fun ResValue.resolve(string: (Int) -> String?): String? = this.string ?: if (isReference) string(data) else null
