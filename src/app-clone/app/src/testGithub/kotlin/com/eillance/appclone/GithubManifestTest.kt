package com.eillance.appclone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GithubManifestTest {
    private val manifest = MergedManifest()

    /** Another name would be another app: earlier releases could not be updated. */
    @Test
    fun `it keeps the identity of the earlier releases`() {
        assertEquals("com.eillance.appclone", manifest.applicationId)
        assertEquals(34, manifest.targetSdk)
        assertTrue("com.eillance.appclone.p0" in manifest.taskAffinities)
    }

    @Test
    fun `it can install and remove apps`() {
        val needed = listOf("REQUEST_INSTALL_PACKAGES", "REQUEST_DELETE_PACKAGES", "UPDATE_PACKAGES_WITHOUT_USER_ACTION")
        assertEquals(emptyList<String>(), needed.map { "android.permission.$it" } - manifest.requestedPermissions)
    }

    @Test
    fun `profiles can run every foreground service that needs no special role`() {
        val types = setOf(
            "camera", "connectedDevice", "dataSync", "location", "mediaPlayback", "mediaProjection", "microphone", "phoneCall", "shortService", "specialUse",
        )
        assertEquals(types, manifest.foregroundTypes)
        val permissions = (types - "shortService").mapTo(HashSet()) { it.replace(Regex("[A-Z]")) { letter -> "_${letter.value}" }.uppercase() }
        assertEquals(permissions, manifest.foregroundPermissions)
    }

    @Test
    fun `profiles can use what Google Play restricts`() {
        val restricted = listOf(
            "USE_FULL_SCREEN_INTENT", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_EXTERNAL_STORAGE", "READ_CONTACTS", "WRITE_CONTACTS",
            "ACCESS_FINE_LOCATION",
        )
        assertEquals(emptyList<String>(), restricted.map { "android.permission.$it" } - manifest.requestedPermissions)
    }
}
