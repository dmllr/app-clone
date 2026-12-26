# Requirements

App Clone makes additional copies of installed Android apps.

1. An easy, good-looking UI.
2. Two modes of cloning:
   - **A, profile.** The same binaries with a new profile. The clone starts from App Clone's UI and from an entry of its
     own in the app drawer or on the home screen, which opens App Clone with the profile as a parameter. The profiles are
     App Clone's own, not Android users or work profiles. Services may be limited.
   - **B, separate app.** A full physical clone, installed beside the original, with a mark on its icon.
3. No third-party apps such as Shizuku if it can be avoided. It can: the system's package installer is enough.
4. The number of clones is unlimited.

5. While cloning, the user can choose the badge and the name. The badge is the next free number by default, the name is the
   original's name followed by the badge. Both can be changed later, together, for clones of both kinds.

6. The app speaks English, Arabic, Chinese (Simplified), French, German, Hindi, Portuguese (Brazil), Russian and Spanish, and
   supports right-to-left layouts.

## Decisions

- **Minimum Android 12.** Each release changes the internals mode A depends on. API 31 to 37 are supported; tests cover
  both ends of that range.
- **Target SDK 34.** See [profile engine](profile-engine.md#target-sdk).
- **An app drawer entry is a generated app.** Android has no other way into the drawer.
- **Google Play services are hidden from profiles by default**, because the alternative is a crash in many apps.
- **A language that an app sets for itself belongs to its profile.** App Clone and the other profiles keep theirs.
- **A badge holds up to two characters**, and an emoji counts as one. Three are not legible at the size of a launcher icon.
- **Clones may share a badge.** Package names count on their own, so the badge is free to mean what the user wants.
- **A name that ends with the badge follows it** while the user edits the badge. Any other name stays.
- **Home screen shortcuts carry the badge in the top right corner.** Launchers cover the bottom right one with App Clone's
  own icon, in right-to-left layouts too, so the position is not mirrored.
- **Android's warnings are explained, not avoided.** The guide comes before the first installation and after a stopped one.
  It covers every warning instead of predicting one, because Play Protect does not follow its documented rules exactly. It
  says what *Scan app* sends to Google, and never advises to turn Play Protect off.
- **Quoted warnings use Google's own translations**, taken from the resources of the Play Store and Settings apps, so that
  users find the words on their screen. Latin American Spanish differs there and has its own variants.
- **Two builds: GitHub gets everything, Google Play gets profiles only.** Play requires target SDK 36 and allows
  `REQUEST_INSTALL_PACKAGES` only to other kinds of apps, so its build has no separate clones and no app drawer entries. Play
  may still refuse it: mode A uses non-SDK interfaces, and the app needs `QUERY_ALL_PACKAGES`.
- **The Play build is an app of its own**, `com.eillance.appclone.play`. Both can be installed side by side, and Play never
  replaces the full build with the reduced one. Profiles cannot move between them.
- **The Play build shows what it cannot do.** Separate apps and app drawer entries are visible there, disabled, with the reason.
  It does not link to the build from GitHub: Google Play treats a link to an APK as an external content link, which needs an
  enrollment, works for users in the US only and costs a fee per installation.
- **The Play build never loads an app that declares `REQUIRE_SECURE_ENV`**, as Google Play demands of apps that run others. It
  checks when a profile is made and whenever something starts one, because an update can bring the declaration. The refusal
  does not mention the build from GitHub, which ignores the declaration: Play forbids to help around it.
- **The Play build has three types of foreground services**: media playback, microphone and data sync. Google Play wants a reason
  and a video for each. A service of another type (calls, location, camera, connected devices, screen capture) does not crash its
  app, but from Android 14 on it runs in the background, where Android can stop it.
- **The Play build leaves out the permissions that Google Play restricts most**: contacts, all photos and videos, precise location
  and full-screen notifications. Up to Android 12 the one for photos covers all shared media, so audio files are out of reach there
  too. Searching for Bluetooth devices needs the precise location, so it finds nothing in a profile.
- **A release is signed with its own key or not at all.** Falling back to the debug key would make a release that can never
  be updated.
