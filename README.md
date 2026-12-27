<img src="src/assets/icon/app-icon.svg" width="72" alt="">

# App Clone

Runs any Android app more than once, each copy with its own data, accounts and settings. No root, no Shizuku, no work
profile, no limit on the number of clones. Android 12 (API 31) and later.

## Two ways to clone

| | Profile | Separate app |
|---|---|---|
| How | The original's code runs inside App Clone, with a data directory of its own | A renamed, re-signed copy of the APK is installed |
| Extra space | Data only | A full copy of the app |
| Updates | Together with the original | On request, from the clone's menu; keeps the data |
| Opens from | App Clone, a home screen shortcut, an app drawer entry | Its own icon |
| Background work | While its process lives; alarms and jobs start it again | Like any installed app |
| Signature the app sees | The original's | This device's clone key |
| Best for | Trying things, second accounts, large apps | Notifications, background sync |

Every clone is marked with a colored badge on its icon: a number, or up to two characters or emoji of your choice. A
separate clone has it in its APK, including the themed icon. *Edit name and badge* in a clone's menu changes it later.

An app drawer lists installed apps only. *Add to app drawer* therefore installs a tiny launcher app per
profile that does nothing but open it.

## What does not work

- **Google Play services in profiles.** They reject callers whose package does not belong to their uid. They are hidden
  from profiles by default, so that apps take their own way without them; the switch is on the create screen.
- **Apps that check their signature or their environment**: banking, DRM, games with anti-cheat, Google sign-in and
  Firebase Cloud Messaging in separate clones. Profiles pass signature checks, but not checks for a container.
- **Permissions are shared by all profiles**: to Android they all are App Clone.
- **Profiles run in one process each**, up to 10 at a time. When an eleventh starts, the least important one stops.
  After a reboot, alarms and jobs of a profile come back when it is opened.
- **32-bit-only apps** cannot run in a profile. Clone them as a separate app.
- **Apps that opt out**, with `REQUIRE_SECURE_ENV` in their manifest, cannot be cloned with the build from Google Play.

Details and reasons: [profile engine](docs/profile-engine.md), [separate clones](docs/separate-clones.md).

## Installing

Download `app-clone-<version>.apk` of the latest [release](https://github.com/dmllr/app-clone/releases) and open it. Android
asks to allow the browser to install apps. A later release installs over it and keeps the clones.

The `-play` files of a release are the build for Google Play. Play's rules do not allow App Clone to install apps, so that
build makes profiles only, without separate apps and app drawer entries. It is an app of its own
(`com.eillance.appclone.play`) that installs beside the full one and does not share its profiles.

- For the first separate clone, or the first app drawer entry, Android asks to allow App Clone to install apps.
- **App scan recommended.** Play Protect has never seen a freshly made clone and offers to scan it. It has not found
  anything wrong. *Scan app* sends the clone to Google; *More details → Install without scanning* does not. App Clone's
  own APK can bring up the same question.
- **Unsafe app blocked.** The original was made for an older Android and lacks newer privacy protections, and so does its
  clone. If you trust the original: *More details → Install anyway*.
- If Play Protect calls an app harmful, do not install it. Leave Play Protect turned on.
- App Clone explains all this before the first installation, and again when one was stopped.
- The key that signs the clones lives in the Android Keystore and disappears with App Clone. After reinstalling App
  Clone, existing clones keep working but cannot be updated.

## Languages

English, Arabic, Chinese (Simplified), French, German, Hindi, Portuguese (Brazil), Russian and Spanish. Android 13 and later
can set a language for App Clone alone.

To add one: translate `strings.xml` in `app` and `launcher`, list the language in `locales_config.xml` and in
`TranslationsTest`, which finds missing texts and placeholders.

## Development

Requirements: Android Studio (its JDK), Android SDK 37 and [go-task](https://taskfile.dev).

```
task check          unit tests and lint
task test:device    instrumented tests on the connected devices, with the probe app
task install        build the debug APK and put it on the connected device
task --list         everything else
```

The version lives in `VERSION`: the version name is `MAJOR.MINOR.REVISION.BUILD`, Android's `versionCode` is `RELEASE`.
Every build that packages the app raises `BUILD` first; a release build, or one of the aggregates `assemble`, `bundle` and
`build`, raises `RELEASE` too. Tests, checks and the other modules leave the file alone, and so do CI (`CI=true`) and
`-Pappclone.noVersionBump=true`. Commit the file with the change it was built for.

`src/app-clone/` is the Gradle build:

`app` comes in two flavors: `github`, with everything, and `play`, for Google Play. What only one of them has is in
`app/src/github` and `app/src/play`, or depends on `BuildConfig.INSTALLS_APPS`.

| Module | Purpose |
|---|---|
| `app` | UI, clone management, signing, installation, launcher entries |
| `engine` | Runs apps in profiles |
| `apk` | Patches and signs APKs; plain JVM code, tested without a device |
| `launcher` | Template of the app drawer entries |
| `build-logic` | Version of the app; an included build |
| `probe` | Test app that checks 28 platform features from the inside; never shipped |

### Making a release

Releases are signed with a key of their own. Android accepts an update only with the same key, so keep the keystore and its
password backed up: without them, users have to uninstall App Clone and lose their profiles. For the same reason a release
does not install over a debug build.

Once, make the key outside the repository; `keytool` is part of the JDK and asks for a password:

```
keytool -genkeypair -keystore app-clone.jks -alias app-clone -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=App Clone"
```

and describe it in `keystore.config` at the repository root, which git ignores. Both passwords are the one you chose:

```properties
# With forward slashes; a relative path counts from the repository root
storeFile=C:/path/to/app-clone.jks
storePassword=...
keyAlias=app-clone
keyPassword=...
```

Then, for each release:

1. Describe it in `CHANGELOG.md`.
2. `task release` raises the version and puts these files, each with its checksum, in `src/app-clone/app/build/release/`.
   Without a key it fails.

   | File | For |
   |---|---|
   | `app-clone-<version>.apk` | Users who download it: everything App Clone can do |
   | `app-clone-<version>-play.apk` | Trying the Google Play build on a device |
   | `app-clone-<version>-play.aab` | Upload to the Play Console |

3. Commit `VERSION` and `CHANGELOG.md`, tag the commit `v<version>` and push both.
4. The tag starts the workflow *Release*, which builds the same files again from the commit and publishes them on GitHub with
   the section of the changelog as the text. It fails if the tag does not match `VERSION`.

The workflow takes the key from these secrets (*Settings → Secrets and variables → Actions*), and fails without them:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | The keystore: `base64 -w0 app-clone.jks`, or in PowerShell `[Convert]::ToBase64String([IO.File]::ReadAllBytes("app-clone.jks"))` |
| `KEYSTORE_PASSWORD` | `storePassword` |
| `KEYSTORE_ALIAS` | `keyAlias` |
| `KEY_PASSWORD` | `keyPassword` |

Started by hand (*Actions → Release → Run workflow*), it only builds and keeps the files with its run: a dry run. The bundle is
signed with the same key, which becomes the upload key of the app in the Play Console.

To test the variants that ship, install the probe app and run the instrumented tests with
`-Pappclone.testBuildType=release` (`:app:connectedGithubReleaseAndroidTest`, `:app:connectedPlayReleaseAndroidTest`), on an
emulator without a debug build of App Clone.

Dependencies: Jetpack Compose with Material 3, `apksig` (signs APKs) and `zipflinger` (copies APK entries without
recompressing them), both Google's and part of its build tools, and
[AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) (lets the engine reach framework internals).
