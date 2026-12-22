import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
        // This code runs on Android: a newer JDK's additions must not compile.
        freeCompilerArgs.add("-Xjdk-release=11")
    }
}


dependencies {
    implementation(libs.apksig)
    implementation(libs.zipflinger)
    testImplementation(libs.junit4)
}

val probeApk = layout.settingsDirectory.file("probe/build/outputs/apk/debug/probe-debug.apk")

tasks.test {
    dependsOn(":probe:assembleDebug")
    inputs.file(probeApk).withPropertyName("probeApk").withPathSensitivity(PathSensitivity.NONE)
    systemProperty("probe.apk", probeApk.asFile.absolutePath)
}
