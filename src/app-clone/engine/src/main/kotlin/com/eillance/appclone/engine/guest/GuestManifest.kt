package com.eillance.appclone.engine.guest

import android.content.IntentFilter
import com.eillance.appclone.apk.AndroidAttr
import com.eillance.appclone.apk.ApkFormatException
import com.eillance.appclone.apk.XmlDocument
import com.eillance.appclone.apk.XmlElement
import java.io.IOException
import java.util.zip.ZipFile

/** Intent filters of an app's receivers: the package manager does not tell them. */
internal object GuestManifest {

    @Throws(IOException::class, ApkFormatException::class)
    fun receiverFilters(apkPath: String, packageName: String): Map<String, List<IntentFilter>> {
        val bytes = ZipFile(apkPath).use { zip -> zip.getInputStream(zip.getEntry("AndroidManifest.xml")).use { it.readBytes() } }
        return XmlDocument.parse(bytes).root.children("application").flatMap { it.children("receiver") }
            .associate { receiver ->
                qualify(receiver.string(AndroidAttr.NAME).orEmpty(), packageName) to receiver.children("intent-filter").map(::filter)
            }
    }

    private fun qualify(name: String, packageName: String) = when {
        name.startsWith(".") -> packageName + name
        '.' !in name -> "$packageName.$name"
        else -> name
    }

    private fun filter(element: XmlElement) = IntentFilter().apply {
        element[AndroidAttr.PRIORITY]?.let { priority = it.data.coerceIn(IntentFilter.SYSTEM_LOW_PRIORITY, IntentFilter.SYSTEM_HIGH_PRIORITY) }
        element.children("action").forEach { it.string(AndroidAttr.NAME)?.let(::addAction) }
        element.children("category").forEach { it.string(AndroidAttr.NAME)?.let(::addCategory) }
        for (data in element.children("data")) {
            data.string(AndroidAttr.SCHEME)?.let(::addDataScheme)
            data.string(AndroidAttr.HOST)?.let { addDataAuthority(it, data[AndroidAttr.PORT]?.data?.toString()) }
            data.string(AndroidAttr.MIME_TYPE)?.let {
                try {
                    addDataType(it)
                } catch (e: IntentFilter.MalformedMimeTypeException) {
                    throw ApkFormatException("Receiver filter with MIME type $it", e)
                }
            }
        }
    }
}
