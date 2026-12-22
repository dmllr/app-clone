package com.eillance.appclone.apk

import java.security.PrivateKey
import java.security.cert.X509Certificate

class SigningIdentity(val key: PrivateKey, val certificate: X509Certificate)
