package com.eillance.appclone.engine

import android.content.Context
import android.os.LocaleList
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/**
 * Profiles on disk, one directory each. Only the main process writes, and every slot reads; a profile's languages are
 * the exception, which only its own slot writes.
 */
class ProfileStore(private val context: Context) {
    private val root = File(context.filesDir.parentFile, "profiles")

    fun all(): List<Profile> =
        root.listFiles().orEmpty().mapNotNull { it.name.toIntOrNull() }.sorted().mapNotNull(::find)

    fun find(id: Int): Profile? {
        val file = record(id)
        return try {
            if (file.baseFile.exists()) decode(id, JSONObject(String(file.readFully()))) else null
        } catch (e: IOException) {
            Log.e(TAG, "Profile $id is unreadable", e)
            null
        } catch (e: JSONException) {
            Log.e(TAG, "Profile $id is damaged", e)
            null
        }
    }

    @Throws(IOException::class)
    fun save(profile: Profile) {
        val file = record(profile.id)
        file.baseFile.parentFile?.mkdirs()
        write(file, encode(profile).toString())
    }

    private fun write(file: AtomicFile, text: String) {
        val out = file.startWrite()
        try {
            out.write(text.toByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    /** The languages the guest chose for itself; empty while it follows the system. */
    @Throws(IOException::class)
    fun languages(id: Int): LocaleList {
        val file = languagesFile(id)
        return if (file.baseFile.exists()) LocaleList.forLanguageTags(String(file.readFully())) else LocaleList.getEmptyLocaleList()
    }

    @Throws(IOException::class)
    fun saveLanguages(id: Int, languages: LocaleList) = write(languagesFile(id), languages.toLanguageTags())

    /** Never the id of a deleted profile, whose alarms may still be pending. */
    fun nextId(): Int {
        val ids = context.getSharedPreferences("profiles", Context.MODE_PRIVATE)
        val id = ids.getInt(LAST_ID, 0) + 1
        check(ids.edit().putInt(LAST_ID, id).commit()) { "Cannot store the last profile id" }
        return id
    }

    fun dataDir(id: Int) = File(root, "$id/data")

    /** Holds the guest's shared storage; null while no storage is mounted. */
    fun externalDir(id: Int): File? = context.getExternalFilesDir(null)?.let { File(it, "profiles/$id") }

    fun clearData(id: Int) {
        dataDir(id).deleteRecursively()
        externalDir(id)?.deleteRecursively()
    }

    fun delete(id: Int) {
        clearData(id)
        File(root, id.toString()).deleteRecursively()
    }

    private fun record(id: Int) = AtomicFile(File(root, "$id/profile.json"))

    private fun languagesFile(id: Int) = AtomicFile(File(root, "$id/languages"))

    private fun encode(profile: Profile) = JSONObject()
        .put("package", profile.packageName)
        .put("name", profile.name)
        .put("badgeText", profile.badgeText)
        .put("badgeColor", profile.badgeColor)
        .put("hideGoogleServices", profile.hideGoogleServices)
        .put("token", profile.token)
        .put("createdAt", profile.createdAt)

    private fun decode(id: Int, json: JSONObject) = Profile(
        id = id,
        packageName = json.getString("package"),
        name = json.getString("name"),
        badgeText = json.getString("badgeText"),
        badgeColor = json.getInt("badgeColor"),
        hideGoogleServices = json.getBoolean("hideGoogleServices"),
        token = json.getString("token"),
        createdAt = json.getLong("createdAt"),
    )

    private companion object {
        const val TAG = "ProfileStore"
        const val LAST_ID = "lastId"
    }
}
