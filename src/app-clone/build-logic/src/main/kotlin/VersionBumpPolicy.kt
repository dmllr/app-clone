enum class VersionBump { NONE, BUILD, BUILD_AND_RELEASE }

/**
 * Decides from the requested Gradle tasks which numbers go up: BUILD on every build that packages the app (assemble,
 * install, bundle, build), from the command line or the IDE; RELEASE too when that build includes the release variant.
 *
 * Tests, checks, lint and the other modules leave both alone: unit tests read the merged manifest, so a new version on
 * each run would make them all run again. CI (`CI=true`) and `-Pappclone.noVersionBump=true` never change them.
 */
object VersionBumpPolicy {
    private val PACKAGING = Regex("""^(assemble|install|bundle|build)(?!.*(UnitTest|AndroidTest)$)""")
    private val RELEASE_PACKAGING =
        Regex("""^(build|(assemble|bundle)(Github|Play)?|(assemble|install|bundle)(Github|Play)?Release)$""")

    fun bump(ci: String, noBump: String, tasks: List<String>): VersionBump {
        if (ci.toBoolean() || noBump.toBoolean()) return VersionBump.NONE
        val names = tasks.mapNotNull(::appTaskName)
        return when {
            names.any(RELEASE_PACKAGING::matches) -> VersionBump.BUILD_AND_RELEASE
            names.any(PACKAGING::containsMatchIn) -> VersionBump.BUILD
            else -> VersionBump.NONE
        }
    }

    /** The name without its path, or null if the task belongs to a module other than the app. */
    private fun appTaskName(task: String): String? {
        val path = task.removePrefix(":")
        return if (':' in path) path.removePrefix("app:").takeUnless { ':' in it } else path
    }
}
