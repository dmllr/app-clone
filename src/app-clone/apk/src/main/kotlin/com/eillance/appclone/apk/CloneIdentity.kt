package com.eillance.appclone.apk

/**
 * How the names an app owns translate for one clone.
 *
 * An app reaches its own authorities and permissions in two ways: built at run time from its package name, or as a
 * constant compiled into its code. The first way follows the package name; the second needs a replacement that fits
 * the sorted dex string table, for which appending `-` works because it sorts before `.` and `/`. A clone declares
 * both names.
 */
class CloneIdentity(val source: String, val target: String, private val tag: String) {

    fun derived(name: String): String = if (ownsName(name)) target + name.removePrefix(source) else constant(name)

    fun constant(name: String): String = "$name-$tag"

    private fun ownsName(name: String) = name == source || name.startsWith("$source.")

    fun renameOwned(name: String): String = if (ownsName(name)) target + name.removePrefix(source) else name
}
