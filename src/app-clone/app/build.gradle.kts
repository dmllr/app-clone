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

/** Name of the field in `BuildConfig` that tells whether this build can make separate clones and app drawer entries. */
val INSTALLS_APPS = "INSTALLS_APPS"

/** What profiles may run in the foreground for. The manifests hold the permission for each type; the engine needs `shortService`. */
val FOREGROUND_SERVICE_TYPES = "foregroundServiceTypes"

fun requestedTargetSdk(default: Provider<String>): Int = providers.gradleProperty("appclone.targetSdk").orElse(default).get().toInt()

android {
    namespace = "com.eillance.appclone"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "com.eillance.appclone"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = requestedTargetSdk(libs.versions.android.targetSdk)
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
    buildFeatures {
        buildConfig = true
        compose = true
    }
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            isDefault = true
            buildConfigField("boolean", INSTALLS_APPS, "true")
            manifestPlaceholders[FOREGROUND_SERVICE_TYPES] =
                "camera|connectedDevice|dataSync|location|mediaPlayback|mediaProjection|microphone|phoneCall|shortService|specialUse"
        }
        // Without all that needs the permission to install apps, which Google Play does not allow this kind of app.
        create("play") {
            applicationIdSuffix = ".play"
            targetSdk = requestedTargetSdk(libs.versions.android.playTargetSdk)
            buildConfigField("boolean", INSTALLS_APPS, "false")
            // Google Play wants a justification and a video for each but the last: docs/play-store/listing.md.
            manifestPlaceholders[FOREGROUND_SERVICE_TYPES] = "dataSync|mediaPlayback|microphone|shortService"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging.resources.excludes += setOf("META-INF/*.version", "META-INF/LICENSE*", "META-INF/NOTICE*")
    lint {
        // The version catalog explains the target SDKs.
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

/** Tells unit tests where the manifest of their variant is. */
class MergedManifestArgument(@get:InputFile @get:PathSensitive(PathSensitivity.NONE) val manifest: Provider<RegularFile>) :
    CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Dmerged.manifest=${manifest.get().asFile.path}")
}

val appVersion = rootProject.tasks.named<BumpVersion>("bumpVersion")
    .flatMap { it.versionFile }
    .map { AppVersion.read(it.asFile) }

val collectRelease = tasks.register<CollectRelease>("collectRelease") {
    signed = releaseKeystore != null
    versionName = appVersion.map { it.name }
    releaseDirectory = layout.buildDirectory.dir("release")
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.versionCode = appVersion.map { it.versionCode }
            output.versionName = appVersion.map { it.name }
        }
        when (variant.name) {
            "githubRelease" -> collectRelease.configure { githubApk = variant.artifacts.get(SingleArtifact.APK) }
            "playRelease" -> collectRelease.configure {
                playApk = variant.artifacts.get(SingleArtifact.APK)
                playBundle = variant.artifacts.get(SingleArtifact.BUNDLE)
            }
        }
        if (variant.flavorName == "github") {
            variant.sources.assets?.addGeneratedSourceDirectory(launcherTemplate, LauncherTemplateTask::assets)
        }
        val unitTest = "test${variant.name.replaceFirstChar(Char::uppercase)}UnitTest"
        val manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
        tasks.withType<Test>().configureEach {
            if (name == unitTest) jvmArgumentProviders += MergedManifestArgument(manifest)
        }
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
