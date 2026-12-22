package com.eillance.appclone.apk

/** One APK of an app: its base or a split. */
internal class ApkPart(val archive: ApkArchive) {
    val manifest: XmlDocument = XmlDocument.parse(archive.require(ApkArchive.MANIFEST))
    val table: ResourceTable? = archive.read(ApkArchive.RESOURCE_TABLE)?.let(ResourceTable::parse)
}
