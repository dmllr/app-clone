import org.gradle.api.GradleException
import java.io.File
import java.io.IOException

class AppVersionException(message: String, cause: Throwable? = null) : GradleException(message, cause)

/**
 * The app's version, kept in `<repo>/VERSION` as `MAJOR=`, `MINOR=`, `REVISION=`, `BUILD=` and `RELEASE=` lines.
 * BUILD counts the builds that package the app and ends the versionName; RELEASE counts the release builds and is
 * Android's versionCode.
 */
data class AppVersion(val major: Int, val minor: Int, val revision: Int, val build: Int, val release: Int) {
    val name: String get() = "$major.$minor.$revision.$build"
    val versionCode: Int get() = release

    companion object {
        private const val BUILD = "BUILD"
        private const val RELEASE = "RELEASE"
        private val KEYS = listOf("MAJOR", "MINOR", "REVISION", BUILD, RELEASE)
        private val ENTRY = Regex("""^\s*([A-Za-z_]+)\s*=\s*(.*?)\s*$""")
        private val NUMBER = Regex("""\d{1,9}""")

        fun parse(text: String, source: String = "VERSION"): AppVersion {
            val values = text.lines().mapNotNull { ENTRY.find(it)?.destructured }
                .filter { (key, _) -> key in KEYS }
                .associate { (key, value) ->
                    if (!NUMBER.matches(value)) throw AppVersionException("$source: $key is \"$value\", not a number")
                    key to value.toInt()
                }
            val missing = KEYS - values.keys
            if (missing.isNotEmpty()) throw AppVersionException("$source lacks $missing")
            val build = values.getValue(BUILD)
            if (build < 1) throw AppVersionException("$source: BUILD is $build; it counts from 1")
            val release = values.getValue(RELEASE)
            if (release < 1) {
                throw AppVersionException("$source: RELEASE is $release; Android's versionCode must be at least 1")
            }
            return AppVersion(
                major = values.getValue("MAJOR"),
                minor = values.getValue("MINOR"),
                revision = values.getValue("REVISION"),
                build = build,
                release = release,
            )
        }

        fun read(file: File): AppVersion = parse(readText(file), file.path)

        /** Raises the numbers [bump] names by one in [file], leaving its other lines as they are. */
        fun bump(file: File, bump: VersionBump): AppVersion {
            val text = readText(file)
            val current = parse(text, file.path)
            if (bump == VersionBump.NONE) return current
            val bumped = current.copy(
                build = current.build + 1,
                release = if (bump == VersionBump.BUILD_AND_RELEASE) current.release + 1 else current.release,
            )
            try {
                file.writeText(text.replaceNumber(BUILD, bumped.build).replaceNumber(RELEASE, bumped.release))
            } catch (e: IOException) {
                throw AppVersionException("Cannot write ${file.path}", e)
            }
            return bumped
        }

        private fun readText(file: File): String {
            if (!file.isFile) throw AppVersionException("Missing ${file.path}")
            return try {
                file.readText()
            } catch (e: IOException) {
                throw AppVersionException("Cannot read ${file.path}", e)
            }
        }

        private fun String.replaceNumber(key: String, value: Int): String =
            Regex("""(?m)^(\s*$key\s*=\s*)\d+""").replace(this) { "${it.groupValues[1]}$value" }
    }
}
