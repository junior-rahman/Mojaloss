# MojaLoss for Android

Current phone-test candidate: **0.1.12**. See [playback fixes and phone checks](docs/PLAYBACK_FIXES_0.1.12.md). Older verification records below describe their original candidates.

A single native Kotlin / Jetpack Compose entertainment app with a Sage, Forest
and Porcelain palette that follows the device's light or dark mode. Stacked
artwork and compact glass surfaces form one Home feed; Search, Explore and My
List open contextual sheets without a bottom navigation bar or rail. The Media3
player adapts to the available window and supported measured folding panes.

## Current package identity (`0.1.24`, versionCode `25`)

Per Juel's decision (**Dec 10, 2026, 12:52 AM ET**):
- **Release (`MojaLoss`):** `com.mojaloss.android`.
- **Debug (`MojaLoss Debug`):** `com.mojaloss.android.debug` (`applicationIdSuffix = ".debug"`, matching `origin/main` so debug and release builds install side by side).
- **Update feed (`AppUpdatePolicy` & `tools/generate_update_manifest.py`):** `AppUpdatePolicy` accepts `com.mojaloss.android` release APKs (`MojaLoss-<version>-release.apk`) signed by the active release key (`ac00d765...`, or interim `abe1e757...` only for same-signer interim builds). Original rebuild key `3d7ae182...` was lost on Dec 10, 2026 and is retired.
- **Installed phone `0.1.17` (`com.mojaloss.android.rebuild`, signed `3d7ae182...`):** Because `0.1.17` uses the `com.mojaloss.android.rebuild` package ID and the lost `3d7ae182...` key, `com.mojaloss.android` installs alongside it as a separate app rather than updating it in place (account, preferences, and offline downloads remain isolated).
- **Phones with an original `com.mojaloss.android` install:** Neither the original `0.1.x` key nor `3d7ae182...` was recovered, so Android PackageManager refuses an in-place update (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`) when certificates differ; an existing older `com.mojaloss.android` install must be uninstalled first (wiping its local account, preferences, and offline downloads) before installing a release signed with the new `ac00d765...` key.

Earlier rebuild checkpoints (`0.1.11`–`0.1.17`) used `com.mojaloss.android.rebuild` (**MojaLoss Rebuild**); see [rebuild provenance and acceptance](docs/REBUILD_0.1.11.md) for historical background.

## Recovered baseline history

Version 0.1.8 opens all releases directly when the viewer deliberately swipes
right on the last featured title. Forward/left continuation at that same boundary
also opens it. There is no extra card to tap. Short gestures stay on the title,
Back retains selection, and the catalog opens movies and series together with
newest releases first.

Shared finite page fades and press feedback make navigation, cards and supporting
pages consistent. App Reduce motion, disabled system animation or battery saver
turn custom motion off. Player/trailer route ownership transfers instantly;
their existing control animations remain independent of playback.

Home keeps automatic Hindi, English and International movie/series sections.
Title queries explicitly disable Jellyfin's collection grouping, so a server
preference cannot substitute BoxSets for individual Movie/Series cards. Language
source discovery supports explicitly labelled server categories and authorized
library views with bounded requests; unknown-language titles are not guessed
into a language section. Recently uploaded remains a separate, bounded bottom
row sorted by server upload date.

Release discovery requests premiere date descending, then production year
descending and name ascending. Each bounded page falls back to January 1 of a
known release year when the actual date is absent. Separate server sort keys do
not guarantee a global date/year fallback merge across unseen pages; the app
never scans the whole library to manufacture one.

The app retains compact artwork actions, on-demand paging with skeleton cards,
server-confirmed favorites, episode selection/resume, offline downloads and a
Media3 player with gestures and saved Fit/Crop/Stretch modes. Theme follows the
system. Immersive window behavior is implemented; actual system-bar visibility
and physical camera-cutout behavior still need phone acceptance.

Check for updates is available in Settings and Connect. Download and installation
require explicit taps; APK size, digest, package, version and signer must match.
The public source destination is **junior-rahman/Mojaloss**. A public update feed
requires matching APK and update.json release assets; source upload alone does
not publish that feed. See [release setup](docs/GITHUB_RELEASES.md).

Current checks and limits are recorded in
[0.1.8 verification](docs/ux-0.1.8-verification.md). Local fixtures do not prove
that the customer's specific live-server error has been reproduced.

## Build

Install JDK 17 and the Android SDK platform 36/build tools 35.0.0. Set `JAVA_HOME`
and `ANDROID_HOME`, or configure the SDK through Android Studio. The project
includes Gradle 8.13's checksum-pinned wrapper.

For a fresh Linux verification workspace, `python3 scripts/bootstrap-linux.py`
restores the recorded JDK and Android test tools beside the source tree. It
verifies pinned tool downloads and records installed SDK revisions. Android
Studio users can continue with their normal installed JDK and SDK.

```sh
./gradlew :app:assembleDebug
./gradlew :core:model:test :core:ui:testDebugUnitTest \
  :core:data:testDebugUnitTest :core:downloads:testDebugUnitTest \
  :core:player:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:assembleDebugAndroidTest :core:data:assembleDebugAndroidTest \
  :core:downloads:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

GitHub Actions runs the same debug build, JVM unit tests and instrumented-test
compilation on every push to `main` and every pull request
(`.github/workflows/android-ci.yml`). Instrumented tests still need a device or emulator.

`python3 scripts/run-gradle.py <tasks>` is available for environments where Java
needs to receive the standard `HTTP_PROXY` / `HTTPS_PROXY` settings explicitly.
It uses those environment settings, without storing credentials. Source archives
do not include toolchains, caches, local SDK settings or signing keys.

Debug application ID: `com.mojaloss.android.debug` (`MojaLoss Debug`). Release application ID:
`com.mojaloss.android` (`MojaLoss`). APK output: `app/build/outputs/apk/debug/app-debug.apk`.
Debug builds use Android's default debug key unless a local store is configured.
Release builds (`:app:assembleRelease`) require the dedicated PKCS12 release keystore
(public SHA-256 fingerprint `ac00d76597b7b5b2d7d65e5dad514e0ae6355c8adf228a48f5e55b11981b7e3b`,
alias `mojaloss-release`) via git-ignored `keystore.properties` or `MOJALOSS_STORE_*`
environment variables (failing fast if missing). Manual CI signing runs via
`.github/workflows/android-release.yml` (`workflow_dispatch`, using repository secrets
`MOJALOSS_RELEASE_KEYSTORE_BASE64`, `MOJALOSS_RELEASE_STORE_PASSWORD`,
`MOJALOSS_RELEASE_KEY_ALIAS`, `MOJALOSS_RELEASE_KEY_PASSWORD`); Dev Lead holds the
offline keystore backup outside the repository. See [release setup](docs/GITHUB_RELEASES.md).

The recovered public baseline omitted four optional generated debug-preview PNGs.
This rebuild archive restores their unchanged bytes from the preserved APK under
`app/src/debug/assets`. They illustrate the clearly labelled design preview;
live media artwork still comes from the verified server.

## Modules and integration

| Module | Responsibility |
| --- | --- |
| `app` | Activity, Navigation 3 routes, ViewModel, screens and adaptive layouts |
| `core:model` | Account-scoped contracts and observed-progress policies |
| `core:ui` | Sage theme, glass components, motion and confirmation feedback |
| `core:data` | Supported authentication, catalog, favorites, progress and private preferences |
| `core:player` | Media3 ownership, tracks, seek observation, bounded recovery and safe transport |
| `core:downloads` | Durable private offline queue/cache, Wi-Fi and storage policy, account boundaries |

Favorites are confirmed by service read-back. A confirmed removal can be undone;
delayed older operations cannot overwrite a newer intent. Account changes cancel
scoped work and clear account metadata/artwork caches. Tokens are encrypted with
Android Keystore and excluded from backup. HTTPS artwork rejects redirects;
authenticated playback resources must remain within the verified session origin.

Playback reports observed advancing positions, including the final observed
position at pause/close. Requested seek targets are never progress writes. Closing
the player is distinct from watched completion; cleanup before any advancement
must preserve existing service resume. Trailer playback does not use the main
progress path. Backgrounding pauses playback and returning never starts it
implicitly. Audio/subtitle preferences are applied when preparing a stream.

## Remaining acceptance work

Real provider behavior, download interruption/offline playback, battery use,
physical haptics, API37 hole-punch and Galaxy Z Fold behavior require customer
phone acceptance. Automatic next-episode playback and casting are not enabled.
The current verification document distinguishes these from local fixture checks.

Historical source archives may retain earlier verification evidence and Git history.
If a source archive includes `MojaLoss-Android-History.bundle`, restore it with
`git clone -b main MojaLoss-Android-History.bundle MojaLoss-Android`.
