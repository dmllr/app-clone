# Changelog

The text of a section is the description of its [GitHub release](https://github.com/dmllr/app-clone/releases).

## 0.1.0

The first public release. Android 12 or later.

- **Clone any app as a profile**, which runs inside App Clone with its own data, or **as a separate app**, which installs
  beside the original.
- No root, no Shizuku, no work profile, and no limit on the number of clones.
- Every clone has a name and a colored badge of your choice: a number, up to two characters or an emoji. Both can be changed
  later.
- Profiles open from App Clone, from the home screen or from the app drawer.
- The warnings of Android and Play Protect are explained before the first installation.
- English, Arabic, Chinese (Simplified), French, German, Hindi, Portuguese (Brazil), Russian and Spanish.

Google Play services are not available in profiles, and apps that check their signature or their environment may refuse to
run as a clone. See
[What does not work](https://github.com/dmllr/app-clone#what-does-not-work).

**Installing:** download the `.apk` without `-play` in its name and open it. Android asks to allow your browser to
install apps, and Play Protect may offer to scan App Clone. Each `.sha256` file holds the checksum of a download. The
`-play` files are the build for Google Play, which makes profiles only. If you uninstall App Clone, its profiles are
deleted, and separate clones keep working but can no longer be updated.
