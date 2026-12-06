# MojaLoss 0.1.14 — Recently released carousel

Builds on commit `379d0f21ed17bdc3be12156b9e0850f0e0529099` (0.1.13),
including its released-player safeguards and compact details layout.
The debug package remains `com.mojaloss.android.rebuild`, version code 15.

## Reference and behavior

The supplied `34765.mp4` reference shows a finite horizontal row of portrait
cards with narrow gaps and a background that follows each card's color.
Recently released uses the existing release feed and title artwork with those
interactions. It does not require a new service endpoint.

- Equal-height portrait cards expose neighboring cards and snap horizontally.
- Poster colors blend through the hero background during a swipe and tint the
  Home header, fading back into the existing Forest and Porcelain palette.
- The card retains title, metadata and Play / Resume / View series actions.
- See all remains available, including advancing beyond the final title.
- Selection is retained by title identity through feed refreshes and resets with
  account scope. Reduced motion and inactive screens avoid decorative animation.
- Artwork color sampling uses the image already loaded for the hero, off the
  main thread, without a separate image request or a new dependency.

## Validation boundary

Run the offline Gradle unit tests, Android test compilation, lint and debug APK
build. Build/test results and APK integrity metadata accompany the delivery.
Android instrumentation compilation is not an executed device test. No emulator
or live-account playback is part of this change.

On the phone, swipe both ways through Recently released, open a movie and a
series, return to the same card, and reach See all from the last card. Check the
header colors and adjacent-card peeks in both themes and folded/unfolded layouts.
