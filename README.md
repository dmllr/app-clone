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

Details and reasons: [profile engine](docs/profile-engine.md), [separate clones](docs/separate-clones.md).

## Installing

`task build` makes `src/app-clone/app/build/outputs/apk/debug/app-debug.apk`; `task install` puts it on the connected
device.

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
task --list         everything else
```

The version lives in `VERSION`: the version name is `MAJOR.MINOR.REVISION.BUILD`, Android's `versionCode` is `RELEASE`.
Every build that packages the app raises `BUILD` first; a release build, or one of the aggregates `assemble`, `bundle` and
`build`, raises `RELEASE` too. Tests, checks and the other modules leave the file alone, and so do CI (`CI=true`) and
`-Pappclone.noVersionBump=true`. Commit the file with the change it was built for.

`src/app-clone/` is the Gradle build:

| Module | Purpose |
|---|---|
| `app` | UI, clone management, signing, installation, launcher entries |
| `engine` | Runs apps in profiles |
| `apk` | Patches and signs APKs; plain JVM code, tested without a device |
| `launcher` | Template of the app drawer entries |
| `build-logic` | Version of the app; an included build |
| `probe` | Test app that checks 28 platform features from the inside; never shipped |

Dependencies: Jetpack Compose with Material 3, `apksig` (signs APKs) and `zipflinger` (copies APK entries without
recompressing them), both Google's and part of its build tools, and
[AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) (lets the engine reach framework internals).
