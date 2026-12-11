# Architecture decisions

## Single-module boundary

The MVP uses one Gradle module with explicit `ui`, `domain`, `data`, `service`,
and `core` package boundaries. This keeps the first release easier to build and
diagnose while enforcing dependency direction in reviews. Feature modules can
be extracted later without changing public domain contracts.

## Registry integration

The app uses Radio Browser's public API directly. Retrofit and OkHttp provide
DTO decoding, request timeouts, retries across discovered/fallback API hosts,
and a stable application user-agent. Registry DTOs are never exposed to UI
code. Station UUIDs are the primary identity.

The catalog is queried on demand with station name, country, and genre and is
capped at 250 registry entries per active search. A fresh search replaces
unowned cached catalog rows in one transaction while preserving station rows
owned by Favorites or Most Played. A 24-hour cache policy avoids re-fetching an
unchanged default browse page. A manual refresh bypasses the age check.

## Advanced discovery

Radio Browser name, country, genre, region, language, codec, and bitrate
constraints are sent to the server to keep network and storage work bounded.
Health, HLS/progressive transport, HTTPS, vote/click thresholds, and sorting
are enforced in Room against the resulting station page. A cache is reused only
when both its age and complete filter signature match. "Surprise me" samples
only from that current filtered query, never from an unrelated global cache.

## Playback

AndroidX Media3 ExoPlayer runs inside `MediaSessionService`. All app and system
controls pass through the media session. ExoPlayer handles progressive live
streams, redirects, Android audio focus, buffering, and bounded network retry.
HTTP stream URLs are allowed for station compatibility; the Radio Browser API
itself remains HTTPS-only.

## Personal data

Favorites and listening counts remain in the same station row as a cached
metadata snapshot. The refresh transaction copies existing personal fields
onto fresh catalog rows and never deletes a station owned by Favorites or
history. No personal data is sent to Radio Browser.

## Play counting

A station creates one play event per playback session after 30 seconds of
player-confirmed active playback. Paused and buffering time is excluded.
Switching station resets the threshold for the new media ID.

## Portable backup

The app exports a ZIP containing `peglaona-backup.xml`. The XML is versioned,
contains only local Favorites, Most Played station snapshots, and settings,
and excludes the public registry cache. Import validates the ZIP entry size,
schema, counts, URLs, and station limits before merging into Room. Imports are
idempotent for listening statistics by retaining the maximum values, so a
repeated restore cannot inflate play counts.

## Catalog providers and pooling

Radio Browser remains the primary live search source. IPRD is an optional
secondary provider because its repository is MIT-licensed and its M3U files
contain direct broadcaster-side streams. PCRADIO is intentionally excluded
until its catalog/API reuse terms are explicitly confirmed.

Pooling is a user-triggered WorkManager operation with network and
not-low-battery constraints. Each selected provider is capped independently
(default 2,000, maximum 5,000), fetches occur off the main thread, progress is
stored in Room, and the last snapshot remains queryable while a replacement
runs. Provider station IDs and last-seen timestamps are retained separately
from the merged station row, and canonical URL hashes deduplicate cross-source
entries. Browse queries never delete a station referenced by a provider
snapshot, a Favorite, or listening history.

Each provider has its own persisted progress row keyed by sync job. The UI
observes those rows directly, so it reconnects to queued/fetching/merging state
after navigation, app process recreation, or device restart. Provider failures
and cancellation are represented independently from overall job status.
