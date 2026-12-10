# GitHub source and app updates

The confirmed public repository is **junior-rahman/Mojaloss**, repository ID
**1421546274**. This is the same repository previously named
`JuelHossain/Mojaloss`; only the owner's account name changed. The customer requires
GitHub operations through MCP. The connected MCP tools can upload source to this
existing repository. They do not currently expose release creation or release-asset
uploads. Source publication and an operational APK update feed are separate results.
Do not report a feed live until the release and exact asset bytes are verified.

Builds up to 0.1.8 check `JuelHossain/MojaLoss`, which does not resolve to this
repository, so they cannot find updates here. Install the first build that targets
this repository manually over the old app (same signer); later updates then work in-app.

## Release identity

| Item | Release target (decision: Dec 10, 2026) |
| --- | --- |
| Repository | `junior-rahman/Mojaloss` |
| Intended stable tag | `v0.1.24` (or latest verified release tag) |
| APK asset | `MojaLoss-0.1.24-release.apk` (`MojaLoss-<version>-release.apk`) |
| Release Application ID | `com.mojaloss.android` (`MojaLoss`) |
| Debug Application ID | `com.mojaloss.android.debug` (`applicationIdSuffix = ".debug"`, `MojaLoss Debug`) |
| Version / code | `0.1.24` / `25` |
| Minimum Android API | `26` |
| Release signer SHA-256 | `ac00d76597b7b5b2d7d65e5dad514e0ae6355c8adf228a48f5e55b11981b7e3b` (`AC:00:D7:65:97:B7:B5:B2:D7:D6:5E:5D:AD:51:4E:0A:E6:35:5C:8A:DF:22:8A:48:F5:E5:5B:11:98:1B:7E:3B`, PKCS12 RSA 4096, alias `mojaloss-release`) |
| Legacy / lost signers | `3d7ae182c0cb3a7498fb654d3ac180fcd7b9c71742d0f22214bb521c36faeae6` (original `0.1.11`–`0.1.17` rebuild key, **lost Dec 10, 2026**, retired); `abe1e757e92aff257f4c545d18412e919ca13dc9347c30e5a35fc09398c5971a` (`0.1.18+` interim box key, retained in `AppUpdatePolicy.TRUSTED_SIGNERS` only for existing interim installs) |
| Update metadata asset | `update.json` |

### Application ID, signing & upgrade behavior

Per Juel's decisions on **Dec 10, 2026**:
- **Release** builds use `applicationId = "com.mojaloss.android"` (`app_name = "MojaLoss"`) and require the dedicated `release` signing configuration (`storeFile` / `MOJALOSS_STORE_FILE`, `storePassword` / `MOJALOSS_STORE_PASSWORD`, `keyAlias` / `MOJALOSS_KEY_ALIAS`, `keyPassword` / `MOJALOSS_KEY_PASSWORD`). `:app:assembleRelease` stays unsigned with any debug key and fails fast before packaging if any release signing value or keystore file is missing.
- **Debug** builds add `applicationIdSuffix = ".debug"` (`com.mojaloss.android.debug`, `app_name = "MojaLoss Debug"`), matching `origin/main` so debug and release builds install side by side using the standard Android debug key unless a local store is configured.
- **Original key `3d7ae182...` lost (Dec 10, 2026):** The `3d7ae182c0cb3a7498fb654d3ac180fcd7b9c71742d0f22214bb521c36faeae6` rebuild keystore was lost and cannot be recovered, so it is **retired** from `AppUpdatePolicy.TRUSTED_SIGNERS` and rejected by `tools/generate_update_manifest.py`. A new dedicated PKCS12 release keystore (`ac00d765...`) signs `com.mojaloss.android` release APKs going forward.
- **Installed phone `0.1.17` (`com.mojaloss.android.rebuild`, signed `3d7ae182...`):** Because both package ID (`com.mojaloss.android`) and signing key (`ac00d765...`) differ, `0.1.24+` release builds install as a separate app alongside `0.1.17` (private account, settings, and offline downloads are not shared).
- **Phones with an original `com.mojaloss.android` install:** The original development signing key (`dd4c36aa...`) was not recovered. Android PackageManager rejects an in-place upgrade over an existing `com.mojaloss.android` install signed by a different certificate (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`), so an existing older `com.mojaloss.android` install must be uninstalled first (removing its local account, settings, and offline downloads) before installing a release signed with `ac00d765...`.
- **Never commit signing keys, passwords, server credentials, customer accounts, or tokens.** Dev Lead holds the offline backup of the new PKCS12 release keystore outside the repository. If this key ever needs rotation, generate a new keystore offline, update `RELEASE_CERTIFICATE_SHA256` (in `AppUpdatePolicy.kt`, `tools/generate_update_manifest.py`, and `.github/workflows/android-release.yml`), update the four GitHub Actions secrets, and plan for a clean reinstall because Android blocks cross-signer in-place upgrades.

`AppUpdatePolicy` accepts `com.mojaloss.android` release APKs (`MojaLoss-<version>-release.apk`) signed by `RELEASE_CERTIFICATE_SHA256` (`ac00d765...`, or interim `abe1e757...` only for same-signer interim builds). `tools/generate_update_manifest.py` accepts **only** `com.mojaloss.android` release APKs signed by `ac00d765...`. The `.debug` and historical `.rebuild` packages and lost certificates (`3d7ae182...`, `dd4c36aa...`) are rejected.

## Manual signed release workflow (`.github/workflows/android-release.yml`)

Repository secrets configured on `junior-rahman/Mojaloss` (names only — values are never stored in git or printed in logs):
- `MOJALOSS_RELEASE_KEYSTORE_BASE64`
- `MOJALOSS_RELEASE_STORE_PASSWORD`
- `MOJALOSS_RELEASE_KEY_ALIAS`
- `MOJALOSS_RELEASE_KEY_PASSWORD`

How to run and verify a signed release build:
1. Trigger **Android signed release build** (`.github/workflows/android-release.yml`) manually via GitHub Actions **Run workflow** (`workflow_dispatch` only; never triggers on push, PR, or tag). Both `android-ci.yml` and `android-release.yml` use Node 24 action majors (`actions/checkout@v5`, `actions/setup-java@v5`, `actions/upload-artifact@v6`, `gradle/actions/*@v5`); `android-ci.yml` also runs `python3 -m unittest discover -s tools -p "test_*.py"`.
2. The job uses `permissions: contents: read`, decodes `MOJALOSS_RELEASE_KEYSTORE_BASE64` into `$RUNNER_TEMP` with `umask 077` / `chmod 600`, runs `./gradlew --no-daemon :app:assembleRelease`, reads `versionName` and `outputFile` from AGP's `app/build/outputs/apk/release/output-metadata.json`, verifies the APK signer with `apksigner verify --print-certs` against `ac00d76597b7b5b2d7d65e5dad514e0ae6355c8adf228a48f5e55b11981b7e3b`, renames the APK to `MojaLoss-<versionName>-release.apk` (matching `AppUpdatePolicy.assetNames` and `tools/generate_update_manifest.py`), uploads that named APK as a workflow artifact (`retention-days: 7`), and deletes the decoded keystore in an `if: always()` step.
3. The workflow **never** creates a GitHub Release, tag, or public update feed entry; publishing remains a separate manual/authorized step after testing the downloaded APK.

## Prepare exact release assets

Build and finish checks, then freeze the APK. Independently verify its signature using Android SDK apksigner and extract package/version/minimum API using Android SDK package inspection. Record exact length and SHA-256. The generator below hashes bytes but does not extract APK identity or verify signatures itself.

```sh
python3 tools/generate_update_manifest.py generate \
  --apk /absolute/path/MojaLoss-0.1.24-release.apk \
  --version-code 25 --version-name 0.1.24 --min-sdk 26 \
  --application-id com.mojaloss.android --installed-version-code 0 \
  --verified-certificate-sha256 ac00d76597b7b5b2d7d65e5dad514e0ae6355c8adf228a48f5e55b11981b7e3b \
  --expected-sha256 VERIFIED_APK_SHA256 \
  --notes-file /absolute/path/release-notes.txt \
  --output /absolute/path/update.json
```

Replace VERIFIED_APK_SHA256 with the independently recorded real APK digest and require apksigner's signer result to match the pinned release certificate (`ac00d76597b7b5b2d7d65e5dad514e0ae6355c8adf228a48f5e55b11981b7e3b`). Installed version 0 in this example represents a fresh installation. The same arguments plus `validate --manifest /absolute/path/update.json` can check the prepared manifest; omit `generate`, `--notes-file` and `--output` for that call. The tool is offline and does not publish, sign or install anything.

## Public feed format

The latest stable GitHub release must contain exactly one matching APK asset and
one `update.json` asset. Metadata fields are `versionCode` (integer), `versionName`
(string), `minSdk` (integer), `applicationId` (string), `assetName` (string), `size`
(integer bytes), `sha256` (lowercase digest), and `notes` (plain text). The entire
metadata file is limited to 64 KiB; the APK to 200 MiB. Do not add a download URL or
certificate field: source location is derived from the verified release and the
trusted signer is pinned in the app.

When an authorized MCP capability supports the missing release operations:

1. Create a draft release/tag for the exact audited source commit; preserve
   existing remote files and branch changes.
2. Attach the frozen signed APK and its matching update.json to the same release.
3. Read back names, byte lengths and available sha256 digests, then publish stable
   (not draft or prerelease), with the intended release marked latest.
4. Read back `https://api.github.com/repos/junior-rahman/Mojaloss/releases/latest`.
   Require exact asset paths under
   `https://github.com/junior-rahman/Mojaloss/releases/download/v0.1.24/`.
   Verify public downloaded bytes against the frozen assets before claiming success.
5. Test from a same-signer previous build: Check for updates, Download, verification,
   explicit Install update, Android confirmation; then confirm installed version
   and retained account/downloads.

A repository-root manifest, source ZIP, Actions artifact or Drive link is not this
feed. Do not bypass an MCP-only instruction with GitHub CLI or browser publishing.
If required tools remain absent, deliver the signed APK and source, and state that
release-asset publishing is blocked.

## App behavior

Checks happen only on request. Download displays actual byte progress, verifies
size/digest and package/version/signer, and opens Android's installer only after
an explicit tap. Android installation confirmation remains required; opening the
installer is not installation success. Interrupted partial downloads restart;
complete verified downloads can recover after process recreation. Media-server
credentials are never sent to GitHub. A latest-release metadata 404 displays the
neutral “No published update available” state; it does not claim that the installed
version is latest. Missing manifest/APK assets, rate limits, timeouts and connection
failures remain separate errors. A new APK can be installed manually over the
same-signer previous app.

Redirects are followed manually for at most four hops. Metadata may stay only on
the known owner aliases or `/repositories/1421546274/releases/latest` at GitHub's
API host. GitHub asset redirects must preserve the exact tag and filename; approved
release-asset CDN hosts must use the same repository's release-asset namespace.
Every target is checked before opening its connection. HTTPS downgrade, unrelated
repositories, unexpected paths/ports, URL credentials, fragments, encoded path
separators, loops and malformed locations are blocked. Response cookies or
authorization headers are not copied into subsequent requests.

This rebuild is a new version prepared from recovered, reviewed source. Preserve
the original v0.1.10 APK and recovery checkpoints. Prior v0.1.10 test results do not
establish v0.1.11 correctness: final assembly, source/build reproducibility, tests,
same-signer installation and required real-device/server checks need their own
evidence before release approval. Do not generate a final `update.json` from an
intermediate or untested APK, and do not publish a reconstruction as recovered
original v0.1.10 source.
