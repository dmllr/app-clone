package com.eillance.appclone.clone

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import org.json.JSONArray
import org.json.JSONObject

/** Remembers which installed apps are clones, and of what. */
class SeparateCloneStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "separate-clones.json"))

    @Synchronized
    fun all(): List<SeparateClone> {
        if (!file.baseFile.exists()) return emptyList()
        val array = JSONArray(String(file.readFully()))
        return List(array.length()) { decode(array.getJSONObject(it)) }
    }

    @Synchronized
    @Throws(IOException::class)
    fun save(clone: SeparateClone) = write(all().filter { it.packageName != clone.packageName } + clone)

    @Synchronized
    @Throws(IOException::class)
    fun remove(packageName: String) = write(all().filter { it.packageName != packageName })

    private fun write(clones: List<SeparateClone>) {
        val out = file.startWrite()
        try {
            out.write(JSONArray(clones.map(::encode)).toString().toByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    private fun encode(clone: SeparateClone) = JSONObject()
        .put("package", clone.packageName).put("source", clone.sourcePackage).put("name", clone.name)
        .put("badgeText", clone.badgeText).put("badgeColor", clone.badgeColor).put("createdAt", clone.createdAt)

    private fun decode(json: JSONObject) = SeparateClone(
        json.getString("package"), json.getString("source"), json.getString("name"),
        json.getString("badgeText"), json.getInt("badgeColor"), json.getLong("createdAt"),
    )
}
