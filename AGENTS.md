# AGENTS.md — App Clone

**App Clone** is an Android app that makes additional copies of installed apps, either as profiles that run inside it
or as separate installed apps. Package root: `com.eillance.appclone`.

Read `docs/requirements.md` before doing anything; it is the specification. When the spec is unclear, ask the owner
instead of guessing.

## Repository layout

```
├── README.md
├── AGENTS.md
├── CHANGELOG.md                  texts of the GitHub releases
├── VERSION                       raised by packaging builds; commit it with the change it was built for
├── taskfile.yaml                 Task (go-task) entry points for build, test and install
├── .gitignore, .gitattributes, .editorconfig
├── .github/workflows/            release.yml builds and publishes a release for a version tag
├── docs/                         requirements.md, profile-engine.md, separate-clones.md
└── src/
    ├── assets/                   sources of the app icon (src/assets/README.md)
    └── app-clone/                Gradle build root: wrapper, gradle/ (version catalog)
        ├── build-logic/          included build: version file and its increments
        ├── app/                  UI (Compose), clone management, signing, installation, launcher entries;
        │                         flavors: github (everything) and play (profiles only)
        ├── engine/               runs apps in profiles: guest boot, system service proxies, slots
        ├── apk/                  patches and signs APKs: plain JVM code without Android dependencies
        ├── launcher/             template of the app drawer entries; Java only, to stay tiny
        └── probe/                test app that checks platform features from the inside; never shipped
```

## How we work

- **Interactive, one step at a time.** Work in small vertical steps. At the start of each step, state the goal, describe
  principal changes and any new dependencies. Do not chain several steps without confirmation.
- **Ask, don't assume.** Ambiguous requirement, missing decision, trade-off with lasting consequences → ask. Record the
  answer where it applies (see Decisions).
- **Language.** Code, comments, identifiers, commit messages, docs: English. Talk to the owner in the language they
  write in.
- **Actions over words.** Keep reports short and factual: what changed, test results, what is next. No flattery, no
  filler, no restating the request.
- **Push back.** If an idea or instruction from the owner is an anti-pattern, conflicts with the spec or these rules, or
  is simply wrong, say so immediately and explain why, with an alternative.

## Engineering standards

Work as an experienced senior engineer. Code must be production-ready, not a sketch.

- Follow SOLID principles. One file - one purpose.
- Current, non-deprecated APIs and libraries only. If the only option is deprecated, say so and explain the trade-off
  before using it. The engine is the exception: it needs non-SDK interfaces (see below).
- Idiomatic Kotlin naming and organization; small focused classes and functions; clear module boundaries.
- Error handling where failure is possible: I/O, parsing, installation. Fail explicitly with typed errors
  (`ApkFormatException`, `CloneException`); never swallow exceptions or return silent defaults.
- No work on the main thread. APKs can exceed 100 MB: copy entries, do not recompress or load whole archives.
- Security: treat APKs as untrusted input; the signing key stays in the Android Keystore; exported components verify
  their caller (`LaunchCloneActivity`); no secrets in logs.

## Comments

- Good code documents itself through naming and structure; prefer renaming or extracting over commenting.
- Comment only complex logic and non-obvious decisions — explain *why*, not *what*. Framework behaviour that a line of
  the engine depends on is such a reason.
- Comment the code, not your actions. Never add comments like "added", "changed", "fixed", "new".
- No provenance in code: no owner, device, date or test run. Evidence belongs in docs and commit messages.
- Public APIs get concise KDoc where the contract is not obvious from the signature.

## Rules for the engine

- All access to framework internals goes through `Reflection`, which fails with the name of the missing member. Write a
  member that only some releases have with `writeIfPresent` or check for it; never catch and ignore.
- Before relying on an internal, read it in AOSP for the oldest and the newest supported release, and name the release
  in a comment when they differ.
- A translator finds arguments by type or meaning, not by a fixed position, where signatures differ between releases.
- Whatever a guest sends out must name the host's package, also inside component names, and whatever it gets back must name the guest's.
- Behaviour that a guest can observe gets a check in the probe app first; that is the failing test.
- Slots and stub kinds are declared twice, in `engine/build.gradle.kts` and in `StubNames.kt`; `StubNamesTest` compares
  them.
- Read `docs/profile-engine.md` before changing the target SDK.

## TDD — tests first, always

1. Write a failing test that expresses the next small behaviour. Run it and show that it fails for the right reason.
2. Write the minimum code to make it pass.
3. Refactor with all tests green.
4. Run the **full** relevant test suite to confirm new changes, not just the new test.

Rules:
- Never weaken, skip, `@Ignore` or delete a test to get green without the owner's explicit approval.
- Bug fix = first a test that reproduces the bug.
- `:apk` is tested on the JVM against the real APK of the probe app. `:engine` and `:app` need a device: run
  `task test:device` on the oldest and the newest supported release.

## Git

- Commit only when **all** tests are green (`task check`, plus `task test:device` if the engine or cloning was touched).
  Show the test summary before committing.
- Small commits, one logical change each, Conventional Commits style (`feat:`, `fix:`, `test:`, `refactor:`, `build:`,
  `docs:`).
- **Never push.** Never force-push, rewrite published history, or change remotes. The owner pushes.
- Never commit secrets, keystores, `local.properties`, or APKs of other apps.

## Environment

- Task runner: `task` (go-task, `taskfile.yaml` at the repository root). Run `task --list` to see all tasks; pass extra
  Gradle flags after `--`.
- JDK: Android Studio's bundled JBR (`C:\Program Files\Android\Android Studio\jbr`, via `JAVA_HOME`; `taskfile.yaml`
  defaults to this path on Windows).
- Emulators may be launched and shut down at any time without asking.
- A connected physical device may be used for tests without asking. The Sony Xperia 5 II (adb serial QV7808P057,
  Android 12) is always available. `uiautomator` returns no window content on it; use instrumented tests or
  screenshots.
- On the owner's devices, do not turn off Play Protect, and do not choose *Scan app* for clones: it uploads them to
  Google.
- Before adding a dependency, check the current stable version yourself rather than relying on memory; avoid releases
  younger than ~2 weeks. Propose new dependencies with a one-line justification and wait for approval.

## Decisions

There are no ADR files. Record a lasting decision where it applies: product rules in `docs/requirements.md`, technical
choices in the docs of the module or the KDoc of the code they shape.

## Definition of done for a step

- Tests written first, all green.
- New decisions recorded; README and docs updated if behaviour or setup changed.
- Commit made (not pushed), test summary shown.
