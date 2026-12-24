// Applied to the root project, so that one Gradle invocation raises the version once.
tasks.register<BumpVersion>("bumpVersion") {
    versionFile = layout.settingsDirectory.file("../../VERSION")
    val requested = gradle.startParameter.taskNames.toList()
    val ci = providers.environmentVariable("CI").orElse("")
    val noBump = providers.gradleProperty("appclone.noVersionBump").orElse("")
    bump = ci.zip(noBump) { c, n -> VersionBumpPolicy.bump(c, n, requested) }
}
