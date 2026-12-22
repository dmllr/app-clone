package com.eillance.appclone.clone

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.eillance.appclone.apk.SigningIdentity
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Calendar
import javax.security.auth.x500.X500Principal

/**
 * The key all clones on this device are signed with. It never leaves the Android Keystore and disappears with this
 * app, after which existing clones keep working but cannot be updated.
 */
object CloneSigner {
    private const val PROVIDER = "AndroidKeyStore"
    private const val ALIAS = "clone-signing"
    private const val VALID_YEARS = 50

    @Synchronized
    fun identity(): SigningIdentity {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        if (!store.containsAlias(ALIAS)) generate()
        return SigningIdentity(store.getKey(ALIAS, null) as PrivateKey, store.getCertificate(ALIAS) as X509Certificate)
    }

    private fun generate() {
        val end = Calendar.getInstance().apply { add(Calendar.YEAR, VALID_YEARS) }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            .setCertificateSubject(X500Principal("CN=App Clone"))
            .setCertificateSerialNumber(BigInteger.valueOf(System.currentTimeMillis()))
            .setCertificateNotAfter(end.time)
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, PROVIDER).apply { initialize(spec) }.generateKeyPair()
    }
}
