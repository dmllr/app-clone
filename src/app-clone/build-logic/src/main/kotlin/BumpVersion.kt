import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/** Raises the version numbers [bump] names; either way [versionFile] is what the version is read from. */
@DisableCachingByDefault(because = "Changes the version file in the repository on every packaging build")
abstract class BumpVersion : DefaultTask() {
    @get:OutputFile
    abstract val versionFile: RegularFileProperty

    @get:Input
    abstract val bump: Property<VersionBump>

    init {
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun run() {
        val version = AppVersion.bump(versionFile.get().asFile, bump.get())
        val raised = when (bump.get()) {
            VersionBump.NONE -> ""
            VersionBump.BUILD -> " (BUILD raised)"
            VersionBump.BUILD_AND_RELEASE -> " (BUILD and RELEASE raised)"
        }
        logger.lifecycle("App Clone ${version.name}, versionCode ${version.versionCode}$raised")
    }
}
