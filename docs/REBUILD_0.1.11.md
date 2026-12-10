# MojaLoss 0.1.11 rebuild

This is a separately versioned implementation derived from the verified public
0.1.8 baseline, recovered source fragments, preserved 0.1.10 compiled references,
the saved requirements and native evidence. It is not the recovered original
0.1.10 checkout and does not assert byte-for-byte equivalence to that APK.

The original APK and v3 recovery checkpoint are retained unchanged. Their SHA-256
values are respectively:

- `3db71d49a85db31edbde234dc82376aab10e5efdd2e332f620adc8af7cf06f7b`
- `19eef537db1ed09fc7455ac80827518d1e1a93c615fe6618efbed4d5fd098d21`

The rebuilt debug candidate is version 0.1.11 (12), application ID
`com.mojaloss.android.rebuild`, labelled **MojaLoss Rebuild**. Its separate package
preserves the existing installed app. The original development signing key was
not recovered, so this candidate cannot upgrade the existing debug installation
or inherit its private account/settings/download data. No signing key is included
in source archives.

## Build inputs

Use the included Gradle 8.13 checksum-pinned wrapper, JDK 17, Android platform 36
and build tools 35.0.0. Kotlin/Android/Compose/library versions are pinned in
`gradle/libs.versions.toml`. Project dependencies compile from the Kotlin source
in this tree. The preserved compiled 0.1.10 module JARs are reference evidence and
are not build inputs.

```
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest \
  :core:data:assembleDebugAndroidTest :core:downloads:assembleDebugAndroidTest
./gradlew :core:model:test :core:ui:testDebugUnitTest \
  :core:data:testDebugUnitTest :core:downloads:testDebugUnitTest \
  :core:player:testDebugUnitTest :app:testDebugUnitTest
```

`scripts/run-gradle.py` optionally supplies the standard environment proxy and
uses adjacent local toolchains when configured. Ordinary Android Studio builds
can use an installed JDK and SDK instead. Native tests use local HTTP fixtures,
cache-only video and synthetic account data. Development scripts must not call
the actual MojaLoss service.

## Acceptance boundaries

The playback session owns one native video view. Inline and fullscreen Compose
presentations use independent native containers rather than moving composition
slot groups through navigation or lazy-list subcompositions. Retired hosts
cannot reclaim or detach the current view. Both presentations use the Activity
lifecycle so a navigation-entry transition cannot pause an active session.
Regression checks retain exact view, controller, media item, clock and track
identity and exercise cleanup after playing and paused fullscreen round trips.

Validation results will be recorded for the exact rebuilt candidate. Historical
0.1.10 reports are not results for this implementation. Local tests do not prove
actual server membership, transfers, physical Fold/system-bar/cutout behavior or
real-device reliability. Platform/category identity and supported release order
limits are described in `DATA_REBUILD_VERIFICATION.md`.

Window brightness overrides belong to the retained playback session and survive
inline/fullscreen presentation changes. The original window value is captured on
the session's first brightness write and restored only when that session closes;
a closed owner cannot apply a late brightness change. Standalone player screens
close their own session surface when removed.

The public updater requires matching APK and update.json release assets; source
upload by itself does not create an update feed. No release publication is implied
by this source tree.
