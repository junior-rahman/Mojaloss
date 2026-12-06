# MojaLoss 0.1.17 — download service startup

Includes the twenty-title hero limit from `cd8dd45d59da9f340b5ffa5aec2eefe623d0a68b` (0.1.16),
hero cleanup `4e34d0eb3a65e29819d28ec6f256ecb3d7503b89` (0.1.15),
the 0.1.14 Recently released carousel, and the 0.1.13 player/layout repairs.
The download repair was independently committed as `9aaaff371281faa4437932269a1fe6d54cf394a8`
and merged with the latest hero changes for this release.
Package `com.mojaloss.android.rebuild`, version code 18.

## Confirmed defect and repair

The offline engine called `DownloadManager.addDownload`, then immediately
checked `currentDownloads` before starting the Android service. Media3 updates
that list asynchronously, so the first accepted download could miss service
startup entirely. Its transfer could run inside the process without a
foreground service protecting background work. The previous service call also
requested a regular service start rather than a foreground start.

The engine now starts the foreground service from Media3's accepted-download
callback. Both the immediate and callback paths use the foreground flag. The
existing notification, queue, pause/resume, account checks, storage limits and
Wi-Fi preference continue to apply.

Preparation and queue failures now stay in an actionable dialog with the exact
user-facing reason and Retry/Close, rather than disappearing in a short notice.
Account changes clear the pending failure. Retrying an already accepted row
opens Downloads and retries that row, preserving its identity and saved bytes.

Coordinator scope for this repair: download runtime/transport, focused regression
tests, app error presentation and build/package delivery. No live service request
or change to account/download permission checks was made.

## Executed regression checks

`DownloadTransferRegressionTest` uses real Media3 queue/cache and the production
HTTP adapter, with Android framework behavior simulated by Robolectric API 28.
An OkHttp interceptor supplies the local MP4 fixture before DNS; a DNS handler
fails any attempted external connection. The test verifies:

- A full transfer starts the foreground service, completes, and reads back the
  exact original bytes through the account-bound cache-only data source.
- An absent metadata size is filled from the original response and completes.
- An interrupted response preserves verified bytes, retries with Range/If-Range,
  completes, and reads back the exact original bytes without another HTTP call.

The first case failed on the previous startup code with
`Active downloads must start the foreground service`. All three cases pass after
the repair. The intentional baseline failure is retained separately in the
verification archive.

`DownloadSdkContractTest` also checks the installed Jellyfin SDK's authenticated
download URL remains on the expected original-file path without query credentials.

## Validation boundary and phone retest

Unit tests, package/signature checks, lint, and Android test-source compilation
are included in the verification archive. No emulator was provisioned or run.
No phone installation, native notification execution, live account transfer or
device codec playback was tested here. Cache-only byte verification is not a
claim that the video was decoded and played on a phone.

The reproduced startup defect is real, but the user's exact failing title and
error were not supplied, so a separate permission/format/server error remains
possible and is now kept visible.

Install over the existing build. On an allowed network, download a playable
movie or episode, confirm the download notification, briefly background the
app, and return to Downloads. Check completion, interrupt/retry once, then play
the completed copy with the network disconnected. If preparation is blocked,
capture the persistent error dialog and title name.
