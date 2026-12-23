package com.eillance.appclone.ui

import java.text.Collator
import java.util.Locale

data class InstalledApp(val packageName: String, val label: String)

fun List<InstalledApp>.sortedByLabel(locale: Locale = Locale.getDefault()): List<InstalledApp> {
    val order = Collator.getInstance(locale)
    return sortedWith { a, b -> order.compare(a.label, b.label) }
}
