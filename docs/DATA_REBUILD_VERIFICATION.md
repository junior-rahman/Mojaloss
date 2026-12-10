# Data integration evidence for 0.1.11

This is a new rebuild using the verified older source and preserved binary references.
It does not claim source or binary equivalence with the preserved 0.1.10 APK.

## Multiple genres

The official Kotlin SDK documents `GetItemsRequest.genres` as a collection supporting
multiple pipe-delimited values:
https://kotlin-sdk.jellyfin.org/dokka/jellyfin-model/org.jellyfin.sdk.model.api.request/-get-items-request/genres.html

Primary server implementation inspected through the GitHub connector at tag `v10.11.0`:

- `Jellyfin.Server.Implementations/Item/BaseItemRepository.cs`, lines 2057–2062;
  Git blob `eb88eac00a66d8a2142f8861c83dbe63131cc242`.
  It selects genre item values with `Any(cleanGenres)`.
  https://github.com/jellyfin/jellyfin/blob/v10.11.0/Jellyfin.Server.Implementations/Item/BaseItemRepository.cs
- `src/Jellyfin.Database/Jellyfin.Database.Implementations/JellyfinQueryHelperExtensions.cs`,
  `OneOrManyExpressionBuilder`, line 121 onward;
  Git blob `8cb483f49171f66cd2a93007867a2bc3782340b8`.
  Multiple values are tested using a collection `Contains` expression.
  https://github.com/jellyfin/jellyfin/blob/v10.11.0/src/Jellyfin.Database/Jellyfin.Database.Implementations/JellyfinQueryHelperExtensions.cs

Together these establish ANY-selected-genre semantics in upstream Jellyfin 10.11.0.
The SDK fixture checks that both selected genres, person ID, and year are sent together.
No development tool has queried the actual MojaLoss service. The deployed provider's
behavior remains a separate native customer-triggered acceptance check.

## Release ordering

Bounded requests retain the supported server ordering PremiereDate descending,
ProductionYear descending, SortName ascending. Per-response fallback compares a valid
production year as January 1 only when an exact premiere date is missing. This does not
prove a global mixed exact-date/year-only fallback order across server page boundaries.
No whole-library traversal or invented global-order guarantee is introduced.

## Platform and progress boundaries

Platform discovery reads bounded named directories and authorized UserViews. Each
accepted target retains its actual server ID and name. A twelve-card preview is admitted
only for a currently recognized target and uses that exact parent ID. Provider IDs,
studios, generic popularity and local demo titles never create platform availability.

Observed playback reports are serialized through Start, Progress/Stop, service user-data
readback and Resume cache invalidation. Home Resume awaits the same repository mutex;
the endpoint controls actual Resume membership. Failed/unobserved cleanup reports use
Failed=true and never publish watched progress. Tests are local intercepted SDK fixtures.

The coordinator owns executing and recording the combined build and tests. Test source
presence alone is not a passing result.
