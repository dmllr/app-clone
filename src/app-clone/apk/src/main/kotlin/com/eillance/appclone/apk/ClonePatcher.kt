package com.eillance.appclone.apk

/** Applies a [CloneSpec] to the parts of an app, in memory. */
internal class ClonePatcher(
    private val spec: CloneSpec,
    private val names: OwnedNames,
    private val parts: List<ApkPart>,
    private val string: (Int) -> String?,
    private val rasterBadger: RasterIconBadger,
) {
    private val identity = CloneIdentity(spec.sourcePackage, spec.targetPackage, spec.tag)
    private val iconIds = parts.flatMapTo(LinkedHashSet()) { iconIds(it.manifest.root) }
    private val shortcutIds = parts.flatMapTo(LinkedHashSet()) { shortcutIds(it.manifest.root) }

    /** Returns the owned names that stay in the part's code because their replacement would not sort in place. */
    fun patch(part: ApkPart): Set<String> {
        // Files are found through the table, so they go before the strings of the table change.
        spec.badge?.let { badge -> files(part, iconIds).forEach { badgeIcon(part.archive, it, badge) } }
        files(part, shortcutIds).forEach { renameShortcuts(part.archive, it) }
        ManifestRenamer(identity, names, spec.label, string).rename(part.manifest.root)
        overrideMetaData(part)
        part.archive.replace(ApkArchive.MANIFEST, part.manifest.toByteArray())
        part.table?.let { table ->
            table.renamePackage(spec.sourcePackage, spec.targetPackage)
            table.replaceStrings(::renameResourceString)
            part.archive.replace(ApkArchive.RESOURCE_TABLE, table.toByteArray())
        }
        return part.archive.dexNames.flatMapTo(LinkedHashSet()) { patchDex(part.archive, it) }
    }

    private fun renameResourceString(value: String): String = when (value) {
        spec.sourcePackage -> spec.targetPackage
        in names.authorities, in names.permissions -> identity.derived(value)
        else -> value
    }

    private fun patchDex(archive: ApkArchive, name: String): Set<String> {
        val dex = DexStrings.parse(archive.require(name)) ?: return emptySet()
        val wanted = HashSet<String>()
        val result = dex.replace { value -> names.replaceConstant(value, identity)?.also { wanted += value } }
        result?.let { archive.replace(name, it.bytes) }
        return wanted - result?.replaced.orEmpty()
    }

    private fun overrideMetaData(part: ApkPart) {
        for (element in part.manifest.root.children("application").flatMap { it.children("meta-data") }) {
            val name = element.string(AndroidAttr.NAME) ?: continue
            spec.metaData[name]?.let { element[AndroidAttr.VALUE] = ResValue.string(it) }
            val content = spec.metaDataFiles[name] ?: continue
            val resource = element[AndroidAttr.RESOURCE]?.takeIf { it.isReference } ?: continue
            files(part, setOf(resource.data)).forEach { part.archive.replace(it, content) }
        }
    }

    private fun badgeIcon(archive: ApkArchive, path: String, badge: Badge) {
        val bytes = archive.read(path) ?: return
        val badged = if (path.endsWith(".xml")) {
            VectorIconBadger(badge).badge(XmlDocument.parse(bytes)).toByteArray()
        } else {
            rasterBadger.badge(bytes, badge)
        }
        badged?.let { archive.replace(path, it) }
    }

    private fun renameShortcuts(archive: ApkArchive, path: String) {
        val document = XmlDocument.parse(archive.read(path) ?: return)
        for (element in document.root.descendants()) {
            if (element.string(AndroidAttr.TARGET_PACKAGE) == spec.sourcePackage) {
                element[AndroidAttr.TARGET_PACKAGE] = ResValue.string(spec.targetPackage)
            }
        }
        archive.replace(path, document.toByteArray())
    }

    /** The files of [part] behind the resources [ids], following references between resources in any part. */
    private fun files(part: ApkPart, ids: Set<Int>): Set<String> {
        val visited = HashSet<Int>()
        val pending = ArrayDeque(ids)
        while (pending.isNotEmpty()) {
            val id = pending.removeFirst()
            if (visited.add(id)) {
                parts.flatMap { it.table?.values(id).orEmpty() }.filter { it.isReference }.mapTo(pending) { it.data }
            }
        }
        return visited.flatMap { part.table?.values(it).orEmpty() }.mapNotNullTo(LinkedHashSet()) { it.string }
    }

    private fun iconIds(manifest: XmlElement): List<Int> = manifest.descendants()
        .filter { it.name == "application" || it.isLauncherEntry() }
        .flatMap { sequenceOf(it[AndroidAttr.ICON], it[AndroidAttr.ROUND_ICON]) }
        .filterNotNull().filter { it.isReference }.map { it.data }.toList()

    private fun shortcutIds(manifest: XmlElement): List<Int> = manifest.descendants()
        .filter { it.name == "meta-data" && it.string(AndroidAttr.NAME) == "android.app.shortcuts" }
        .mapNotNull { it[AndroidAttr.RESOURCE] }.filter { it.isReference }.map { it.data }.toList()
}
