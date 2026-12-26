package com.eillance.appclone

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** The manifest that ships with the variant under test, after everything is merged into it. */
class MergedManifest {
    private val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File(checkNotNull(System.getProperty("merged.manifest")) { "The build must name the merged manifest" }))
        .documentElement

    val applicationId: String = root.getAttribute("package")
    val targetSdk: Int = elements("uses-sdk").single().getAttribute("android:targetSdkVersion").toInt()
    val requestedPermissions: Set<String> = values("uses-permission", "android:name")
    val declaredPermissions: Set<String> = values("permission", "android:name")
    val authorities: Set<String> = values("provider", "android:authorities")
    val taskAffinities: Set<String> = values("activity", "android:taskAffinity")

    private fun elements(tag: String): List<Element> =
        root.getElementsByTagName(tag).let { nodes -> List(nodes.length) { nodes.item(it) as Element } }

    private fun values(tag: String, attribute: String): Set<String> =
        elements(tag).map { it.getAttribute(attribute) }.filterTo(LinkedHashSet(), String::isNotEmpty)
}
