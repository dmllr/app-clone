package com.eillance.appclone.apk

/**
 * What a full clone of [sourcePackage] is called and how it is marked. [metaData] and [metaDataFiles] override
 * the values, and the files behind the resources, of the application's `<meta-data>` elements.
 */
data class CloneSpec(
    val sourcePackage: String,
    val targetPackage: String,
    val tag: String,
    val label: String,
    val badge: Badge?,
    val metaData: Map<String, String> = emptyMap(),
    val metaDataFiles: Map<String, ByteArray> = emptyMap(),
)
