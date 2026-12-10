# MojaLoss 0.1.15 — uncluttered release hero

Applies the crossed-out controls from the user's `34770.jpg` annotation to
0.1.14 (`448f3167eca610f9a3edb3f1cfb8a1e5075b1d22`).

- Remove the Recently released / See all heading row.
- Remove Play, Resume and View series buttons from every hero card.
- Remove the bottom arrow buttons and page counter.
- Remove the deleted rows' spacing and button-height allowance from caption
  sizing, including the loading placeholder.

The full card opens its title details. Horizontal swipes, adjacent poster peeks,
artwork-derived background colors and title/metadata captions remain. The
existing terminal swipe into the full releases catalog remains available, as do
screen-reader navigation actions and position descriptions.

Version code 16; debug package `com.mojaloss.android.rebuild`.
The v0.1.13 player/details fixes and v0.1.14 carousel are included. Independent
download work still in progress in another working tree is not copied into this
source checkpoint.

Validation: compile the app and existing Android test sources, run unit tests,
lint, and verify APK signature/package metadata. Native phone/emulator tests are
not executed; phone visual confirmation is still pending.
