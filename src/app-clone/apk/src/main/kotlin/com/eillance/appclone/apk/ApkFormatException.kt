package com.eillance.appclone.apk

/** An APK, or a part of it, that does not have the structure this module understands. */
class ApkFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
