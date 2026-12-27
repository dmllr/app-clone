# Google Play listing

Texts and answers for the Play Console. They describe the build `com.eillance.appclone.play`, which makes profiles only.

## Store listing (en-GB, default)

**App name** (30 characters at most)

App Clone

**Short description** (80 characters at most)

Run a second copy of your apps, each with its own accounts, data and settings.

**Full description** (4000 characters at most)

<!-- full description: start -->
App Clone runs a second copy of an app you already have, and a third, and as many as you like. Each copy is a profile with its own data, accounts and settings, kept apart from the original and from the other copies.

Use it for a second account, to keep work and private life apart, or to try something without touching the setup you rely on.

FEATURES
• Ready at once: a profile uses the app that is already installed, so it takes no extra space except for its data.
• Always up to date: when the original is updated, so are its profiles.
• Easy to tell apart: give every clone a name and a colored badge with a number, up to two characters or an emoji. You can change both later.
• Opens from App Clone or from a shortcut on your home screen.
• A language of its own: a language that an app sets for itself stays in its profile.
• No root and no work profile.

GOOD TO KNOW
• Some apps do not work in a profile. Banking apps, games with cheat protection and other apps that check their environment may refuse to run.
• Google Play services are not available in profiles, so Google sign-in and push messages do not work there.
• Apps that contain 32-bit code only cannot be cloned.
• A profile works in the background only while App Clone keeps it running. Up to 10 profiles run at the same time.
• Calls, navigation and other features that need the camera, the location or a connected device may stop when you leave a clone.
• Apps in a profile cannot read your contacts or your whole photo library, and get only your approximate location. They can still ask you to pick a photo.
• Permissions are shared: what you allow for one profile is allowed for all of them.
• If you uninstall App Clone, its profiles and their data are deleted.

PRIVACY
App Clone has no accounts, no ads and no analytics, and sends nothing to us. Your profiles stay on your device. The apps you clone connect to their own services as they always do.

PERMISSIONS
App Clone asks for a permission such as the camera or microphone only when an app in a profile asks for it. It sees the list of installed apps so that you can choose which one to clone.

App Clone is not affiliated with the developers of the apps you clone. Please follow their terms of use.

The source code is on GitHub: https://github.com/dmllr/app-clone
<!-- full description: end -->

**Graphics:** `icon.png` (512 x 512), `feature-graphic.png` (1024 x 500) and the phone screenshots in `screenshots/` (1080 x 1920),
in the order of their numbers. They show the Play build with clones of the probe app; icons of other apps are blurred.

## Store settings

| Field | Value |
|---|---|
| Type, price | App, free |
| Category | Tools |
| Website | https://github.com/dmllr/app-clone |
| Privacy policy | https://github.com/dmllr/app-clone/blob/master/docs/play-store/privacy-policy.md, also linked from the main screen |

## App content

| Section | Answer |
|---|---|
| Ads | None |
| App access | Everything is available without an account |
| Data safety | App Clone collects and shares no data. The apps in profiles send data to their own services |
| Target audience | 18 and over: App Clone does not control what a cloned app shows |
| News, health, financial features, government | None |

## Permission declarations

**`QUERY_ALL_PACKAGES`.** The core purpose of App Clone is to run a second copy of any installed app that the user chooses. It
has to list the installed apps for this choice, and to read the components of the chosen one in order to run it. The apps are
not known in advance, so `<queries>` cannot name them. The list never leaves the device.
Usage: app functionality. The form also asks for a video: `4-app-list.mp4` shows an app being chosen from the list and its
clone being opened.

**Opt-out of other apps.** App Clone is an on-device Android container app. It checks every app for `REQUIRE_SECURE_ENV` when a
profile is made and whenever one starts, and does not load an app that declares it.

**Foreground services.** App Clone runs other apps, so it is their features that need a foreground service. The user opens a
clone in App Clone, starts the feature in it, and can leave the app while it goes on. Its notification names the clone. The
videos show this with the probe app; upload them (for example unlisted on YouTube) and enter their links.

| Type | Use case in the form | Description | If the system defers or interrupts it | Video |
|---|---|---|---|---|
| `mediaPlayback` | Media playback | A music or podcast app that the user runs as a clone plays on after they leave it | The playback that the user started stays silent or breaks off | `1-media-playback.mp4` |
| `microphone` | Background audio input | A voice recorder that the user runs as a clone records on after they leave it, until they stop it | The recording misses its beginning or is cut off, and cannot be repeated | `2-microphone.mp4` |
| `dataSync` | Importing, exporting | An app that the user runs as a clone finishes the export they started after they leave it | The exported file is late or incomplete | `3-data-sync.mp4` |

`shortService` needs no permission, and Google Play exempts it from the criteria. App Clone uses it for a moment when a cloned
app starts a service of a type that this build does not have; the service then runs on in the background.

To record the videos again: put an empty file named `demo` into the probe app's external directory in a profile
(`Android/data/com.eillance.appclone.play/files/profiles/<id>/Android/data/com.eillance.appclone.probe/files/`). The probe app
then opens with a button for each type. The videos are not in git.

**Not requested.** The Play build asks for no access to all photos and videos, contacts, precise location or full-screen
notifications, so none of these needs a declaration.
