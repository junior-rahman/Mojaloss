# MojaLoss 0.1.13 — episode switching and compact details

Updates the 0.1.12 phone-test candidate, package `com.mojaloss.android.rebuild`,
with version code 14. Preserve the original rebuild signing key when building.

## Episode transition

- Clear the exposed player reference before releasing the outgoing controller.
- Ignore a navigation visibility effect if it captured a controller that no longer
  owns playback. Read the current title in the ViewModel rather than combining
  independently collected UI values.
- Transport callbacks retained by the outgoing screen become harmless after
  release. They cannot seek, pause, retry or select tracks on a closed player.
  Main-thread enforcement remains, and preparing an already released controller
  remains a programmer error.
- Bind Previous/Next actions to the episode that rendered the button, preventing
  a late tap from skipping another episode after a replacement has opened.
- Retain an inline loading slot during preparation instead of flashing back to
  the taller poster layout.

The focused Robolectric regression uses real controller/Media3 construction with
a simulated Android main looper, without a stream or emulator. It reproduced
`IllegalStateException: Player already released` with the original controller.
This establishes a vulnerable code path; the supplied phone screenshot does not
contain a stack trace identifying its exact exception. The accompanying verification
file records the result of the same test against the patched source.

## Player and details layout

- Overlay controls share the whole inline video viewport. Previously the adaptive
  layout reserved 35% of that rectangle as though it had a separate controls pane.
- Size the inline container from the decoded video dimensions, including the
  pixel aspect ratio. Unknown/invalid sizes use a 16:9 placeholder. Keep the
  existing fullscreen picture-size preference; no new automatic cropping.
- Keep Previous/Next in the top row when cinema-aspect video is too short for
  a separate centre transport row.
- Reduce outer spacing and title size. Group Save, Download and Trailer into a
  wrapping row while playing, retaining 48dp touch targets.
- Hide the duplicate static resume bar and idle Save helper text during playback.
  Pending, confirmed and failed Save feedback remains available.
- Limit the synopsis to three lines with Read more/Show less, bringing the season
  and episode section closer to the player while keeping the full description.

Trending/data-source selection and download admission are unchanged from 0.1.12.
The user's phone report confirms Trending worked in that build. Previous/Next
continues to apply to streaming episodes, not offline downloads.

## Phone retest

Install over 0.1.12 without uninstalling. Open a middle episode and switch Next,
Previous, then Next again, both inline and fullscreen. Confirm the episode caption,
picture, season selection and saved position agree. Check player width, the action
row, synopsis expansion and Back returning to the episode list.

No emulator, physical-phone session or live-account playback is performed as part
of this build. Android instrumentation source compilation is not a runtime pass.
