import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.eillance.appclone.engine"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        // The engine is built on framework internals; the profile engine document explains the risk.
        disable += setOf("PrivateApi", "DiscouragedPrivateApi", "SoonBlockedPrivateApi", "BlockedPrivateApi")
    }
    testOptions.unitTests.isReturnDefaultValues = true
}

kotlin.compilerOptions.jvmTarget = JvmTarget.JVM_17

/** Declares the components guests run in: every slot is a process with its own set of stubs. */
abstract class StubManifestTask : DefaultTask() {
    @get:Input
    abstract val slots: Property<Int>

    /** Stub kind to its launch mode, theme and count; the names match `StubKind`. */
    @get:Input
    abstract val kinds: MapProperty<String, List<String>>

    @get:OutputFile
    abstract val manifest: RegularFileProperty

    @TaskAction
    fun generate() {
        val stub = "com.eillance.appclone.engine.stub"
        manifest.get().asFile.writeText(buildString {
            appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
            appendLine("""<manifest xmlns:android="http://schemas.android.com/apk/res/android" xmlns:tools="http://schemas.android.com/tools">""")
            appendLine("""<application tools:ignore="MissingClass">""")
            for (slot in 0 until slots.get()) {
                for ((kind, spec) in kinds.get().toSortedMap()) {
                    val (launchMode, theme, count) = spec
                    for (index in 0 until count.toInt()) {
                        appendLine(
                            """<activity android:name="$stub.P$slot${'$'}$kind$index" android:process=":p$slot" android:exported="false" """ +
                                """android:launchMode="$launchMode" android:theme="@style/$theme" android:taskAffinity="${'$'}{applicationId}.p$slot" """ +
                                """android:configChanges="$CONFIG_CHANGES" android:resizeableActivity="true" android:supportsPictureInPicture="true" />""",
                        )
                    }
                }
                appendLine("""<service android:name="$stub.P$slot${'$'}Service" android:process=":p$slot" android:exported="false" android:foregroundServiceType="$SERVICE_TYPES" />""")
                appendLine("""<service android:name="$stub.P$slot${'$'}Job" android:process=":p$slot" android:exported="false" android:permission="android.permission.BIND_JOB_SERVICE" />""")
                appendLine("""<provider android:name="$stub.P$slot${'$'}Provider" android:process=":p$slot" android:exported="false" android:grantUriPermissions="true" android:authorities="${'$'}{applicationId}.p$slot" />""")
            }
            appendLine("</application>")
            appendLine("</manifest>")
        })
    }

    private companion object {
        const val CONFIG_CHANGES = "mcc|mnc|locale|touchscreen|keyboard|keyboardHidden|navigation|orientation|screenLayout|uiMode|" +
            "screenSize|smallestScreenSize|density|layoutDirection|fontScale|colorMode"
        const val SERVICE_TYPES = "dataSync|mediaPlayback|phoneCall|location|connectedDevice|mediaProjection|camera|microphone|specialUse"
    }
}

val slotCount = 10

val stubManifest = tasks.register<StubManifestTask>("generateStubManifest") {
    slots = slotCount
    kinds = mapOf(
        "Standard" to listOf("standard", "AppClone.Stub", "24"),
        "Translucent" to listOf("standard", "AppClone.Stub.Translucent", "8"),
        "SingleTop" to listOf("singleTop", "AppClone.Stub", "6"),
        "SingleTask" to listOf("singleTask", "AppClone.Stub", "6"),
        "SingleInstance" to listOf("singleInstance", "AppClone.Stub", "2"),
    )
    manifest = layout.buildDirectory.file("generated/stubs/AndroidManifest.xml")
}

androidComponents {
    onVariants { variant ->
        variant.sources.manifests.addGeneratedManifestFile(stubManifest, StubManifestTask::manifest)
    }
}

val stubManifestFile = stubManifest.flatMap { it.manifest }

class StubManifestArgument(@get:InputFile @get:PathSensitive(PathSensitivity.NONE) val manifest: Provider<RegularFile>) :
    CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Dstub.manifest=${manifest.get().asFile.path}")
}

tasks.withType<Test>().configureEach { jvmArgumentProviders += StubManifestArgument(stubManifestFile) }

dependencies {
    implementation(projects.apk)
    implementation(libs.hiddenapibypass)
    testImplementation(libs.junit4)
}
