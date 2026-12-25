import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.eillance.appclone.probe"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "com.eillance.appclone.probe"
        minSdk = libs.versions.android.minSdk.get().toInt()
        // An older target shows whether a profile keeps the rules its guest was made for.
        targetSdk = providers.gradleProperty("appclone.probeTargetSdk").orElse(libs.versions.android.compileSdk).get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    buildFeatures.buildConfig = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin.compilerOptions.jvmTarget = JvmTarget.JVM_17

dependencies {
    implementation(libs.androidx.core.ktx)
}
