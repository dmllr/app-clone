package com.eillance.appclone.apk

import java.io.File

/** Chooses the package name of a clone. */
object PackageNaming {
    private val SEGMENT = Regex("""(.+)\.A(\d+)""")
    private val LAST_LETTER = Regex("""(.+)(.)z(\d+)""")

    /** Reads the original's name and the number back out of a name made by [choose]. */
    fun parse(packageName: String): Pair<String, Int>? {
        SEGMENT.matchEntire(packageName)?.destructured?.let { (source, number) -> return number.toIntOrNull()?.let { source to it } }
        val (start, last, number) = LAST_LETTER.matchEntire(packageName)?.destructured ?: return null
        return number.toIntOrNull()?.let { start + last.lowercase() to it }
    }

    /**
     * Prefers a name that can also replace the package name in the app's code (see [DexStrings]): an upper-case
     * segment sorts before the names of most packages and classes, a changed last letter before all of them.
     */
    fun choose(apks: List<File>, source: String, number: Int): String {
        val candidates = listOf("$source.A$number", source.dropLast(1) + source.last().uppercaseChar() + "z$number")
        val accepted = candidates.toMutableList()
        for (apk in apks) {
            ApkArchive(apk).use { archive ->
                for (name in archive.dexNames) {
                    val dex = DexStrings.parse(archive.require(name)) ?: continue
                    accepted.removeAll { !dex.accepts(source, it) }
                }
            }
        }
        return accepted.firstOrNull() ?: candidates.first()
    }
}
