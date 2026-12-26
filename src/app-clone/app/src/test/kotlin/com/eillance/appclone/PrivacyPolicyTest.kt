package com.eillance.appclone

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Google Play requires a link to the privacy policy inside the app. */
class PrivacyPolicyTest {
    private val published = "https://github.com/dmllr/app-clone/blob/master/"

    @Test
    fun `the link leads to the policy in this repository`() {
        val texts = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/values/strings.xml")).getElementsByTagName("string")
        val link = (0 until texts.length).map { texts.item(it) as Element }.singleOrNull { it.getAttribute("name") == "privacy_policy_url" }?.textContent
        assertTrue("$link", link != null && link.startsWith(published))
        assertTrue("$link", File("../../..", link!!.removePrefix(published)).isFile)
    }
}
