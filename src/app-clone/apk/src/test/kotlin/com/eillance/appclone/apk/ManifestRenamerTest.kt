package com.eillance.appclone.apk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManifestRenamerTest {
    private val identity = CloneIdentity("com.foo", "com.foo.A1", "1")

    private fun rename(manifest: XmlElement): XmlElement {
        val names = OwnedNames.of(listOf(manifest)) { null }
        ManifestRenamer(identity, names, "Foo 1") { null }.rename(manifest)
        return manifest
    }

    private fun manifest(vararg children: XmlElement) = XmlElement("manifest").containing(*children)
        .apply { setPlain("package", ResValue.string("com.foo")) }

    private fun element(tag: String, vararg values: Pair<AndroidAttr, String>) =
        XmlElement(tag).with(*values.map { it.first to ResValue.string(it.second) }.toTypedArray())

    @Test
    fun `relative class names keep pointing at the original classes`() {
        val application = element("application", AndroidAttr.NAME to ".App").containing(
            element("activity", AndroidAttr.NAME to "Main"),
            element("activity-alias", AndroidAttr.NAME to "org.bar.Alias", AndroidAttr.TARGET_ACTIVITY to ".Main"),
        )
        rename(manifest(application))
        assertEquals("com.foo.App", application.string(AndroidAttr.NAME))
        assertEquals("com.foo.Main", application.children[0].string(AndroidAttr.NAME))
        assertEquals("org.bar.Alias", application.children[1].string(AndroidAttr.NAME))
        assertEquals("com.foo.Main", application.children[1].string(AndroidAttr.TARGET_ACTIVITY))
    }

    @Test
    fun `names of other owners stay`() {
        val uses = element("uses-permission", AndroidAttr.NAME to "android.permission.INTERNET")
        val service = element("service", AndroidAttr.NAME to ".S", AndroidAttr.PERMISSION to "android.permission.BIND_JOB_SERVICE", AndroidAttr.PROCESS to ":remote")
        rename(manifest(uses, element("application").containing(service)))
        assertEquals("android.permission.INTERNET", uses.string(AndroidAttr.NAME))
        assertEquals("android.permission.BIND_JOB_SERVICE", service.string(AndroidAttr.PERMISSION))
        assertEquals(":remote", service.string(AndroidAttr.PROCESS))
    }

    @Test
    fun `an authority outside of the package gets a unique name too`() {
        val provider = element("provider", AndroidAttr.NAME to ".P", AndroidAttr.AUTHORITIES to "shared;com.foo.p")
        rename(manifest(element("application").containing(provider)))
        assertEquals("shared-1;com.foo.A1.p;com.foo.p-1", provider.string(AndroidAttr.AUTHORITIES))
    }

    @Test
    fun `what ties the app to its original is removed`() {
        val manifest = manifest(element("application", AndroidAttr.TASK_AFFINITY to "com.foo.tasks", AndroidAttr.TEST_ONLY to "true"))
            .with(AndroidAttr.SHARED_USER_ID to ResValue.string("com.foo.uid"))
        rename(manifest)
        assertNull(manifest[AndroidAttr.SHARED_USER_ID])
        assertNull(manifest.children.single()[AndroidAttr.TEST_ONLY])
        assertEquals("com.foo.A1.tasks", manifest.children.single().string(AndroidAttr.TASK_AFFINITY))
    }
}
