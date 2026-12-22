package com.eillance.appclone.apk

import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

/** The debug APK of the probe app, and a throwaway key to sign its clones. */
internal object ProbeFixture {
    const val PACKAGE = "com.eillance.appclone.probe"

    val apk = File(System.getProperty("probe.apk"))

    val signer: SigningIdentity by lazy {
        val store = File.createTempFile("clone", ".p12").apply { delete(); deleteOnExit() }
        val keytool = File(System.getProperty("java.home"), "bin/keytool").path
        val process = ProcessBuilder(
            keytool, "-genkeypair", "-keystore", store.path, "-storetype", "PKCS12", "-storepass", "test-pass",
            "-alias", "clone", "-keyalg", "RSA", "-keysize", "2048", "-dname", "CN=Test",
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        check(process.waitFor() == 0) { output }
        val password = "test-pass".toCharArray()
        val keys = KeyStore.getInstance("PKCS12").apply { store.inputStream().use { load(it, password) } }
        SigningIdentity(keys.getKey("clone", password) as PrivateKey, keys.getCertificate("clone") as X509Certificate)
    }
}
