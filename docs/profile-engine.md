# Profile engine

`:engine` runs an installed app, the *guest*, inside a process of App Clone, the *host*. The guest's code and resources
are loaded from its installed APK; only its data directory is another one.

## Slots

A process must be declared in the manifest. The build generates 10 *slots*: a process (`:p0` to `:p9`) with stub
activities, a stub service, a stub job service and a stub provider each. The stubs have no classes;
`StubComponentFactory` supplies them. `SlotAllocator`, in the main process, assigns slots to profiles. A profile that
is deleted loses its slot, and a background delivery never stops a running profile.

## Starting a guest

1. The host resolves the guest's activity, picks a stub with the same launch mode and translucency (`StubPlan`), and
   starts it. The original intent travels inside (`Envelope`).
2. In the slot's process, `LaunchInterceptor` sees the launch before the framework does and puts the guest's intent and
   `ActivityInfo` in place of the stub's.
3. The first time, `GuestRuntime` boots the guest: a `LoadedApk` from its `ApplicationInfo` with `dataDir` and `uid`
   changed, then its application, its content providers and its manifest receivers, in the framework's own order.

The framework creates the activity as usual from there. Nothing of the stub remains but its token.

## System calls

The system checks that a caller's package belongs to its uid, and does not know the guest's components as the host's.
`ServiceHooks` puts a proxy in front of every system service that has an AIDL interface:

| Service | Translation |
|---|---|
| All | The guest's package name in arguments becomes the host's, and the names of its activities those of their stubs |
| Activity task manager | Starts inside the guest go to stubs |
| Activity manager | Services, broadcasts, pending intents, foreground notifications, process list |
| Package manager | The guest sees itself installed with the profile's data directory and uid; Google services are hidden |
| Notifications | Tags and channels carry the profile's id; the clone's name shows in the header |
| Job scheduler | Jobs run in the stub job service, with ids that differ between profiles |
| Storage | Shared storage is a directory of the profile |
| Languages | A language the guest sets for itself stays in the profile |

- **Services** run inside the slot's one stub service (`GuestServices`).
- **Broadcasts to the guest itself** are delivered in the process (`GuestReceivers`). The system could only hand them to
  the original app or to other profiles.
- **Pending intents** outlive the process, so they name a host component (`TrampolineActivity`, `TrampolineReceiver`)
  that starts the profile in whichever slot it gets.
- **Content URIs** that leave the guest lead to the slot's stub provider (`UriBridge`).

### Languages

Since Android 13 an app can set its own language. The system would file a guest's choice under the host and change App
Clone and all other profiles with it. `GuestLanguages` keeps the choice in the profile and puts it at the head of the
languages in every configuration that reaches the process. Those arrive in three ways: in the activity manager's
transactions (`LaunchInterceptor`), and through two callbacks by which a window updates the process and its activity. Which
one comes first changes from start to start, so `GuestConfiguration` translates all three.

### Refused calls

A wrong name is not always answered with an exception. The autofill service refuses a component of another uid without
answering, and the guest's main thread waits five seconds for the answer: exactly the time after which Android reports
an app that does not respond. So a stall of five seconds in a guest points to a name that was not translated; the system
log then has a line like `passed component (...) owned by UID`.

## Target SDK

Android applies its rules by the host's target SDK to all guests. The host's is 34: Play Protect blocks apps with an old
target (30 was refused), and a higher one brings more rules that the engine cannot lift. The build for Google Play has to
target 36 and lives with those rules, which are listed below.

The engine gives a guest the rules of its own target where they take effect in the guest's process:

| Rule | Since | Where |
|---|---|---|
| Windows are drawn edge to edge | 35, without a way out from 36 | `CompatChanges` |
| Width, line height and fonts of text; strict formats and other changes of the Java library | 35, 36 | `CompatChanges` |
| Pending intents need a mutability flag | 31 | `CompatChanges` |
| The size of the screen includes the system bars | 35 | `GuestScreen` |
| The back key no longer calls `onBackPressed` | 36 | Android reads the guest's own `ApplicationInfo` |

The system server decides the size of the screen, so `GuestScreen` corrects it in every configuration: it starts from the
bounds of the window, which do not depend on a target, and takes the bars off for a guest below 35.

Where the host's target is stricter than an older guest expects, the engine also adapts receivers without an export flag,
foreground services without a type, and the notification permission.

A guest can ask for a type of foreground service that the host does not declare. From Android 14 on the system then throws, and
a service that was started with `startForegroundService` has to enter the foreground, or the system ends the process. So
`GuestForeground` enters it as a `shortService`, which needs no permission, leaves it at once, and shows the notification as an
ordinary one. Before Android 14 the service enters the foreground without a type.

All services of a guest share one stub service. When the last of them ends, the stub stops only if no other start is on its
way: a start that promised the foreground would otherwise meet a stopped service, for which the system ends the process.

When App Clone ends the process of a slot, it stops the stub service too. The system would otherwise start it again in a new
process, and until then refuse to delete the notification channel of a service in the foreground.

### Trying another target

`-Pappclone.targetSdk=36` builds the host with another target, and `-Pappclone.probeTargetSdk=34` the probe app like an older
guest. The profile tests pass on Android 17 with the host at 34 and 36 and the probe at 34 and 37. Rules that the system
server applies to a host from 35 or 36 on are not adapted, and the tests do not cover them: time limits of foreground
services, foreground services after a reboot, audio focus in the background, and orientation on large screens.

## Limits

- Autofill services see App Clone in place of the guest, so they suggest what is saved for App Clone.
- Every guest runs in one process, whatever its manifest says.
- A language that is set for App Clone alone (Android 13 and later) applies to the guests that did not choose their own.
- Manifest receivers listen only while the guest runs. Alarms and jobs start it, but not after a reboot.
- `singleInstance` and task affinities apply within a slot's task.
- Native code that opens `/data/data/<package>` directly finds the original's directory, and no access. There are no
  native hooks.
- A new Android release can move an internal. `Reflection` then fails with the name of the missing member;
  `ProfileProbeTest` finds most of these cases.

## Isolation

Profiles protect against mix-ups, not against malice: all guests share the host's uid, so a hostile app in one profile
could read the files of the others. Untrusted apps belong in a separate clone.
