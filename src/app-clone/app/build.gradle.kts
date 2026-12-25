import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val repositoryRoot: Directory = layout.settingsDirectory.dir("../..")
val releaseKeystore: ReleaseKeystore? =
    providers.fileContents(repositoryRoot.file(ReleaseKeystore.CONFIG)).asText.orNull
        ?.let { ReleaseKeystore.parse(it, repositoryRoot.asFile) }

android {
    namespace = "com.eillance.appclone"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "com.eillance.appclone"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = providers.gradleProperty("appclone.targetSdk").orElse(libs.versions.android.targetSdk).get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The instrumented tests can check the variant that ships: -Pappclone.testBuildType=release.
    testBuildType = providers.gradleProperty("appclone.testBuildType").getOrElse("debug")
    // Without a key the release variant stays unsigned. A debug signature would install, but could never be updated.
    releaseKeystore?.let { keystore ->
        signingConfigs.create("release") {
            storeFile = keystore.storeFile
            storePassword = keystore.storePassword
            keyAlias = keystore.keyAlias
            keyPassword = keystore.keyPassword
        }
        buildTypes.named("release") { signingConfig = signingConfigs.getByName("release") }
    }
    buildFeatures.compose = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging.resources.excludes += setOf("META-INF/*.version", "META-INF/LICENSE*", "META-INF/NOTICE*")
    lint {
        // The app is not for Google Play; the version catalog explains the target SDK.
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
}

kotlin.compilerOptions.jvmTarget = JvmTarget.JVM_17

/** Ships the launcher template as an asset, from which the app makes the entries of the app drawer. */
abstract class LauncherTemplateTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkDirectory: DirectoryProperty

    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    @TaskAction
    fun copy() {
        val apk = apkDirectory.get().asFile.walk().single { it.extension == "apk" }
        apk.copyTo(assets.file("launcher.apk").get().asFile, overwrite = true)
    }
}

val launcherTemplate = tasks.register<LauncherTemplateTask>("launcherTemplate") {
    dependsOn(":launcher:assembleRelease")
    apkDirectory = layout.settingsDirectory.dir("launcher/build/outputs/apk/release")
}

val appVersion = rootProject.tasks.named<BumpVersion>("bumpVersion")
    .flatMap { it.versionFile }
    .map { AppVersion.read(it.asFile) }

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.versionCode = appVersion.map { it.versionCode }
            output.versionName = appVersion.map { it.name }
        }
        if (variant.name == "release") {
            tasks.register<CollectRelease>("collectRelease") {
                apkDirectory = variant.artifacts.get(SingleArtifact.APK)
                signed = releaseKeystore != null
                versionName = appVersion.map { it.name }
                releaseDirectory = layout.buildDirectory.dir("release")
            }
        }
        variant.sources.assets?.addGeneratedSourceDirectory(launcherTemplate, LauncherTemplateTask::assets)
    }
}

dependencies {
    implementation(projects.apk)
    implementation(projects.engine)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit4)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
