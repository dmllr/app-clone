# Separate clones

`:apk` turns the APKs of an installed app, the base and its splits, into an app that installs beside it.

## What changes

| Part | Change | Why |
|---|---|---|
| Manifest `package`, resource package name | `com.foo` → `com.foo.A2` | Same effect as Gradle's `applicationIdSuffix`: `getPackageName()` and `getIdentifier()` agree |
| Class names | Made absolute | They must keep pointing at the original code |
| Provider authorities, own permissions | Renamed | Android refuses two apps that declare the same ones |
| `sharedUserId`, `testOnly`, `original-package` | Removed | They tie the app to its original or block the installation |
| Label, icon | New name, badge | To tell the clones apart |
| Dex string constants | The package name, authorities and permissions | See below |

Everything else is copied without recompression, then aligned to 16 KB and signed (v2 and v3).

## Names in code

`BuildConfig.APPLICATION_ID + ".files"` is compiled into a string constant. If only the manifest changed, the clone
would ask for a provider that belongs to the original, and crash or read the wrong app.

Rebuilding a dex file on a phone is slow and needs much memory. `DexStrings` replaces constants in place instead. Code
refers to strings by index, and the runtime requires the index to be sorted, so a constant can only become a string that
sorts into the same position:

- `com.foo.files` becomes `com.foo.files-2`. `-` sorts before `.` and `/`, so it stays ahead of every longer name.
- `com.foo` becomes `com.foo.A2`. An upper-case segment sorts before most package and class names. If some dex file has a
  string in between, `PackageNaming` takes a name with a changed last letter.
- The new string data goes to the end of the file; the old section is zeroed. No other offset moves.

Names built at run time follow the package name instead (`com.foo.A2.files`), so the manifest declares both. Constants
that cannot be replaced are reported to the user after cloning.

## The badge

An adaptive icon stays adaptive: its foreground becomes a layer list of the original foreground and the badge, inside the
area every launcher mask keeps visible. The monochrome layer gets an outline, because launchers tint it by alpha; the
lightness of an emoji becomes alpha there. Other XML icons are wrapped the same way; PNG and WebP icons are repainted in
every density.

The badge is an image, not a vector: its text can be anything, and emoji exist only as pictures in the system's font. XML
can refer to an image only by a resource id, so `ResourceTable.addFiles` adds a resource type of its own to the table.
Existing ids stay as they are.

The manifest carries the badge's text and color as `<meta-data>`. App Clone shows what the installed clone carries, not what
it recorded, because the user can stop a change in the installer; a lost record is restored the same way. The number in the
package name is independent of the badge.

A new name or badge means a new APK: the clone is rebuilt from the original's current version and installed over itself,
which keeps its data.

## Limits

- The signature differs from the original's: Google sign-in, Maps keys, Firebase messaging, licensing and anti-tampering
  checks can fail.
- Constants in native libraries and in dex containers (version 41) stay as they are.
- App links open the original, because the clone cannot be verified for the domain.
