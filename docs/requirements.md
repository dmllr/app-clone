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

## Decisions

- **Minimum Android 12.** Each release changes the internals mode A depends on. API 31 to 37 are supported; tests cover
  both ends of that range.
- **Target SDK 34.** See [profile engine](profile-engine.md#target-sdk).
- **An app drawer entry is a generated app.** Android has no other way into the drawer.
- **Google Play services are hidden from profiles by default**, because the alternative is a crash in many apps.
- **Not for Google Play.** Mode A uses non-SDK interfaces, and the app needs `QUERY_ALL_PACKAGES`.
