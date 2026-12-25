package com.eillance.appclone.probe

import android.content.Context
import java.io.File

/** Gives the file its name only when it is complete, for the instrumented tests that wait for it. */
fun Context.report(name: String, text: String) {
    val file = File(getExternalFilesDir(null), "$name.tmp").apply { writeText(text) }
    file.renameTo(File(file.parentFile, name))
}
