package com.eillance.appclone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayManifestTest {
    private val manifest = MergedManifest()

    @Test
    fun `it has a target SDK that Google Play accepts`() = assertEquals(36, manifest.targetSdk)

    @Test
    fun `it cannot install or remove apps`() {
        assertEquals(
            listOf("android.permission.QUERY_ALL_PACKAGES"),
            manifest.requestedPermissions.filter { "PACKAGES" in it },
        )
    }

    /** Android refuses two apps that share authorities or permissions, and mixes the tasks of those that share affinities. */
    @Test
    fun `it shares nothing with the build from GitHub`() {
        assertEquals("com.eillance.appclone.play", manifest.applicationId)
        for (names in listOf(manifest.declaredPermissions, manifest.authorities, manifest.taskAffinities)) {
            assertTrue(names.isNotEmpty())
            assertEquals(emptyList<String>(), names.filterNot { it.startsWith("com.eillance.appclone.play.") })
        }
    }
}
