pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "app-clone"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app", ":apk", ":engine", ":launcher", ":probe")
