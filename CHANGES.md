# MojaLoss 0.1.18 (versionCode 19), changes from 0.1.17

Base: MojaLoss-0.1.17-source.zip (sha256 30ff4467...af73), imported unchanged as commit a02e41f. Local git only, nothing pushed.

| # | Commit | Change |
|---|--------|--------|
| 1 | 2bb7f7d | Media3 `@UnstableApi` file-level opt-in in 5 core:downloads files (102 lint errors -> 0) |
| 2 | 5c558a7 | Debug-only StrictMode: thread policy (network, disk read/write, slow calls) and VM policy (leaked closables/SQL/activities), penaltyLog (`DebugStrictMode.kt`) |
| 3 | 56a9093 | Fold/tablet: `navigationChrome()`: bottom bar <600dp, 88dp rail 600-839dp, 112dp rail >=840dp. `ListDetailSceneStrategy` (Navigation3 scene) shows catalog shell + title details side by side when `supportsSupportingPane` (>=600x480dp), using a Forest & Porcelain glass detail surface with no added motion. Tests: `AdaptiveLayoutPolicyTest` |
| 4 | 8bc1a6e | Downloads: automatic retry with exponential backoff (30s -> 8min, 5 attempts, cap 15 min) for transient failures (I/O, 408, 429, 5xx). Permanent failures (401/403/404/416/3xx, storage, account) are never retried. Media3 minRetryCount 1->3. Pause/Resume/Retry/Remove cancel pending retries. StorageManager allocatable bytes (2s cache) replace usableSpace. Android 15 dataSync `onTimeout` now persists asynchronously (no main-thread runBlocking) with a clear message that survives restart. Tests: `DownloadRetryPolicyTest` |
| 5 | fe9c8c9 | Updater space checks use StorageManager allocatable bytes; per-read check no longer stats the disk |
| 6 | dfa4a96 | Session token: `SessionHeaders`. Artwork without a token gets empty headers; playback returns "Sign in again" failure instead of throwing (5 `requireNotNull` sites). Tests: `SessionHeadersTest` |
| 7 | aa4a028 | Notification permission: result tracked; re-checked on every foreground; never re-prompts when on; Downloads shows an in-app banner with a Settings link (`NotificationAccess`). Tests: `NotificationAccessTest` |
| 8 | cc9902a | `data_extraction_rules.xml` and `backup_rules.xml` exclude all domains (cloud and device transfer) |
| 9 | 12fb68b | Browse draft genres: saveable `mutableStateListOf` |
| 10 | 8cf19e7 | Trending parser test against the real public page saved 2026-10-22 (`core/data/src/test/resources/fixtures`). Ranks must be contiguous from the page; a truncated page is rejected, not partially ranked |
| 11 | 635dd0e | `MojaLossPlaybackService` (MediaSessionService, `foregroundServiceType=mediaPlayback`) + `PlaybackSessionRegistry`: system media notification, lock screen, Bluetooth/headset controls. Swiping the task away pauses and stops. Audio focus and becoming-noisy were already on in ExoPlayer and stay |
| 12 | 36fb0f5 | Picture-in-picture: eligible only while a visible video is playing; auto-enter on Android 12+, `onUserLeaveHint` on 8-11. Tests: `PictureInPicturePolicyTest` |
| 13 | f32dfd2 | RECEIVE_BOOT_COMPLETED is kept on purpose: `JobInfo.setPersisted(true)` needs it so queued downloads resume after reboot. The 0.1.17 audit item asking to remove it was wrong |
| 14 | dbc6ec3 | Compose lint: `DownloadControl`/`DetailArrival` modifier params; PascalCase test composables. Accessibility review found every remaining `contentDescription = null` is decorative inside a labelled parent |
| 15 | 47328e3 | `.github/workflows/android-emulator-tests.yml` (KVM udev fix, API 30/34 matrix). Local only |
| 16 | 0f86ce9 | 0.1.18 (19); release R8 minify + resource shrink + `app/proguard-rules.pro`. Signing config reads git-ignored `keystore.properties` or `MOJALOSS_STORE_FILE/_STORE_PASSWORD/_KEY_ALIAS/_KEY_PASSWORD`. **TODO(Juel): swap in the original rebuild key (cert 3d7ae182...) and decide the final release package.** Release applicationId unchanged (`com.mojaloss.android`); debug stays `com.mojaloss.android.rebuild` |
| 17 | 43f047c | Deps: core-ktx 1.17.0, coroutines 1.11.0. Not taken: Compose BOM 2026.09.00, core-ktx 1.19.1, Coil 3.6.3 (all need AGP 9.1+); Jellyfin SDK 1.9.2 (breaking API changes in JellyfinMediaRepository) |
| 18 | d008ac3 | Lint follow-ups for the new code |

The local `keystore.properties` points at this computer's Android debug keystore. It is git-ignored and was never committed.

## 0.1.24 import decision (Dec 10, 2026, 12:52 AM ET — Juel)

- **Release `applicationId`:** `com.mojaloss.android` (`app_name = "MojaLoss"`, `versionCode = 25`, `versionName = "0.1.24"`).
- **Debug `applicationId`:** `com.mojaloss.android.debug` (`applicationIdSuffix = ".debug"`, `app_name = "MojaLoss Debug"`), matching `origin/main` so debug and release builds install side by side.
- **Update feed (`AppUpdatePolicy` & `tools/generate_update_manifest.py`):** Accepts only `com.mojaloss.android` release APKs (`MojaLoss-<version>-release.apk`) signed by a trusted signer (`TRUSTED_SIGNERS`: `3d7ae182...` and interim `abe1e757...`).
- **Phone `0.1.17` (`com.mojaloss.android.rebuild`, signed `3d7ae182...`):** Will not update in place to `com.mojaloss.android`; it installs side by side as a separate app.
- **Existing original `com.mojaloss.android` installs:** Per repo records, the original signing key was not recovered, so Android PackageManager blocks an in-place upgrade over a differently signed `com.mojaloss.android` install (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`); an older install must be uninstalled first.

## Release signing update (Dec 10, 2026, 1:32 AM ET — Juel / Dev Lead)

- **Lost original rebuild key:** `3d7ae182c0cb3a7498fb654d3ac180fcd7b9c71742d0f22214bb521c36faeae6` is confirmed lost on Dec 10, 2026 (unrecoverable) and retired from `AppUpdatePolicy.TRUSTED_SIGNERS` and `tools/generate_update_manifest.py`.
- **New release keystore:** Dedicated PKCS12 release keystore (RSA 4096, alias `mojaloss-release`, offline backup held by Dev Lead outside the repo), public SHA-256 fingerprint `ac00d76597b7b5b2d7d65e5dad514e0ae6355c8adf228a48f5e55b11981b7e3b` (`AC:00:D7:65:97:B7:B5:B2:D7:D6:5E:5D:AD:51:4E:0A:E6:35:5C:8A:DF:22:8A:48:F5:E5:5B:11:98:1B:7E:3B`).
- **Build & CI wiring (`app/build.gradle.kts`, `.github/workflows/android-release.yml`):** Dedicated `release` signingConfig requiring `storeFile`/`MOJALOSS_STORE_FILE`, `storePassword`/`MOJALOSS_STORE_PASSWORD`, `keyAlias`/`MOJALOSS_KEY_ALIAS`, and `keyPassword`/`MOJALOSS_KEY_PASSWORD` (no debug-key fallback; `:app:assembleRelease` fails fast with missing field names if unconfigured); manual `workflow_dispatch`-only release workflow verifies `ac00d765...` via `apksigner verify --print-certs` and uploads a 7-day artifact without publishing.

## Release APK naming & CI hygiene (Dec 10, 2026 — PR #4 merged at `4884311`)

- **PR #4 merged (`4884311`):** Merged `feat/release-signing` (`17dc15e`) into `main` (`4884311aefab2279556d5f65e3a83741dda33112`), preserving `feat/release-signing`.
- **Release APK asset name (`.github/workflows/android-release.yml`):** After verifying `apksigner` against `ac00d765...`, the workflow reads `versionName` and `outputFile` from AGP's `app/build/outputs/apk/release/output-metadata.json` and renames the artifact to `MojaLoss-<versionName>-release.apk` so it matches `AppUpdatePolicy.assetNames` and `tools/generate_update_manifest.py`.
- **CI Python manifest tests (`.github/workflows/android-ci.yml`):** Added `python3 -m unittest discover -s tools -p "test_*.py" -v`.
- **GitHub Actions Node 24 upgrades:** Bumped `actions/checkout@v5`, `actions/setup-java@v5`, `actions/upload-artifact@v6`, and `gradle/actions/*@v5` across `android-ci.yml` and `android-release.yml`.
