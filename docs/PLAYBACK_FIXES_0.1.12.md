# MojaLoss 0.1.12 phone-test candidate

This candidate updates MojaLoss Rebuild 0.1.11 (`com.mojaloss.android.rebuild`,
version code 13). It retains the existing rebuild signing certificate. It is
intended for the customer's phone check; no emulator or live-account media test
was run for this candidate.

## Changes

- Inline player Back closes playback and leaves the title, selected season and
  episode list available. Leaving fullscreen first returns to the inline player.
  The title page restores its earlier scroll position when playback closes.
- Inline video uses the available width with a 16:9 surface. Fullscreen uses the
  whole window, requests sensor landscape and restores the preceding orientation
  policy on exit. Episode switches keep the landscape presentation mounted.
- Streaming episodes have Previous/Next controls, using the service's adjacent
  episode response, including season boundaries. Missing or unplayable neighbors
  are disabled. Loading failures can be retried from playback options. The prior
  controller is released and its final report is awaited before the next starts.
- Real playback observations are saved in an encrypted, account-bound device
  bookmark, separately from server-confirmed progress. Resume uses the device
  bookmark while server confirmation is pending. Failed seeks and cleanup events
  that observed no playback do not create bookmarks. Cached Continue Watching
  can expose saved device observations while the account reconnects.
- Episode rows show Watched independently of resume time. A completed local
  observation remains completed until server read-back confirms Played; a zero
  resume position alone does not establish completion. Device-only progress is
  labelled accordingly. Device bookmark retention is bounded to 200 titles.
- Download compatibility checks accept a playable video/audio combination even
  if an optional audio track is unsupported. Fresh download permission and exact
  original-file checks remain required. This corrects a confirmed admission bug;
  it does not establish that the customer's failing download now transfers.
- Trending reads the public MojaLoss `/trending/` ranking and resolves exact,
  unambiguous name/year/type matches in the connected library. It keeps website
  order and rank, following Continue Watching. It reads the default 30-day list,
  considers the first 30 ranks, and skips unavailable or ambiguous library
  matches. A layout/network failure produces a retry state rather than substitute
  rankings. The signed-in API token is never sent to the public HTML request.

## Validation boundaries

The accompanying verification artifact records checks for these exact APK bytes.
JVM tests cover bookmark reopening, account separation, completed observations,
failed persistence, acknowledgement, Trending parsing and optional audio tracks.
Android test sources include new episode controls/inline Back cases. Compilation
of those cases is not an Android runtime pass. Existing device-specific decoder,
window, orientation and encrypted Android Keystore behavior still require the
phone test. Offline download playback retains its existing navigation behavior;
Previous/Next in this change applies to streaming episodes.

## Phone check

1. Install over MojaLoss Rebuild 0.1.11 and confirm the account remains present.
2. Open a middle episode of a season. Check the player size and both adjacent
   episode buttons, then press Back through fullscreen/inline and verify the
   selected season stays available.
3. Enter fullscreen from portrait. Confirm landscape and full-window controls;
   exit and check the former orientation policy returns without a playback reset.
4. Watch part of an episode, close playback and reopen the app. Check Resume.
   Finish an episode and check its Watched marker after reopening the series.
5. Download the title that previously failed, wait for completion, and play it
   with the network disconnected. A live download was not tested here.
6. Check Trending below Continue Watching and open a ranked title.

Do not treat this candidate as a published release or as verified live playback,
download, rotation, or installation evidence. No GitHub release was published.
