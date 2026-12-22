# Peglaona Radio Player Specification

## 1. Product definition

Peglaona is a native Android application that lets users discover, browse,
favorite, and play public internet radio stations from around the world. It
provides a conventional radio-player experience: a station directory, a
compact now-playing screen, persistent background playback, and a system
media notification.

This specification converts the original user document into an implementable
MVP. The ambiguous phrase "glass categorization according to genre to country"
is interpreted as station classification and filtering by genre and country.
"Favorite list blades most played" is interpreted as dedicated Favorites and
Most Played lists.

## 2. Goals

The MVP must:

1. Obtain and refresh a worldwide radio-station catalog from an open registry.
2. Search stations by name.
3. Browse and filter stations by genre (tag) and country.
4. Let users add and remove stations from Favorites.
5. Track listening history and provide a Most Played list.
6. Start, pause, resume, stop, and switch stations.
7. Continue audio playback when the app is in the background or the screen is
   off.
8. Expose playback controls and station metadata in Android's media
   notification and connected-device/media controls.
9. Preserve favorites and listening statistics locally.
10. Work with ordinary HTTP/HTTPS radio streams, including common streaming
    formats supported by the selected playback stack.

## 3. Non-goals for the MVP

- Recording streams or downloading audio for offline playback.
- User accounts, cloud synchronization, or shared playlists.
- Uploading/editing stations in the public directory.
- Payments, advertising, or premium features.
- Podcasts, local audio files, or alarm/clock-radio behavior.
- Guaranteed offline playback. Cached metadata may be browsed offline, but live
  streams still require a network connection.
- A server operated by Peglaona.

## 4. Personas and primary journeys

### Listener

A listener opens the app, searches or browses the directory, chooses a station,
then listens with the phone in a pocket or with its screen off. The listener can
return to frequently used stations, favorite them, and control playback from
the notification.

### Core journeys

1. **Discover**: open the app -> choose Browse -> select country or genre ->
   select station -> playback begins.
2. **Search**: enter a station name -> inspect matching cached/fresh results ->
   select station.
3. **Favorite**: from a station row or player screen, toggle Favorite -> find
   it later in the Favorites tab.
4. **Resume**: reopen the app -> see the last selected station and controls
   reflecting the active service.
5. **Revisit**: open Most Played -> see the locally ranked stations -> resume
   one.
6. **Background control**: turn off the screen or leave the app -> use the
   media notification to pause, resume, or stop.

## 5. Functional requirements

### 5.1 Station catalog

- The catalog source for MVP is **Radio Browser**, a public, open radio-station
  directory and API.
- The application never downloads the complete directory. A search/filter
  request retrieves at most 250 stations. Repeating the search refreshes that
  bounded active browse cache; unrelated cached catalog rows are removed.
- The app connects directly to the directory; it does not require a Peglaona
  backend.
- On first launch, the app loads station metadata, countries, and tags.
- Normal browsing reads from the local catalog. A pull-to-refresh action or
  periodic stale-data policy fetches updated data.
- The app must use Radio Browser's documented server discovery where available
  and must not assume one hard-coded API host is permanently available.
- API requests identify the application with a stable, descriptive user-agent.
- The app reports successful station clicks according to the directory API's
  intended usage so popularity information remains useful.
- Invalid, inactive, or unplayable station entries are handled as recoverable
  errors and do not remove unrelated cached data.
- The refresh operation is incremental from the UI's perspective: existing
  cached results remain visible until fresh data is successfully committed.

### 5.2 Search and browse

- A search field accepts station names and trims leading/trailing whitespace.
- Advanced browse filters include country, region/state, language, genre/tag,
  codec, bitrate range, health, HLS/progressive transport, HTTPS-only, minimum
  votes/clicks, and popularity/vote/trend/quality/recency/name sorting.
- "Surprise me" selects uniformly from the currently visible filtered station
  set; if no stations match, it shows an actionable empty-state message.
- Catalog pooling is explicitly user-triggered and runs as a constrained
  WorkManager job. Radio Browser and MIT-licensed IPRD snapshots are bounded
  per provider, merged into Room, deduplicated by canonical stream identity,
  and tracked with persistent queued/running/succeeded/failed/cancelled state.
- On app launch, a pooled refresh is queued only when auto-refresh is enabled
  and the last completed pool is at least 24 hours old. Pool completion posts
  an Android system notification; opening it navigates to persisted sync
  progress in Settings.
- Results are paginated or bounded to prevent excessive memory/UI work.
- Country and genre can each be selected independently and combined.
- Filters show clear selected states and can be reset.
- Search and filter operations display loading, populated, empty, and error
  states.
- Ordering defaults to station name within a filtered result set. A trusted
  popularity field from the registry may be offered as an optional sort.
- Every station row shows, at minimum, station name and country; genre and a
  thumbnail are shown when available.

### 5.3 Favorites

- A user may favorite or unfavorite a station from Browse, Search, and the
  player.
- Favorites are stored locally and survive app restarts.
- The Favorites list is ordered with the most recently favorited item first.
- Backup and restore are supported through a ZIP containing one XML document.
  The backup includes only locally owned Favorites/Most Played station
  snapshots and app settings, not the complete public catalog.
- Import merges personal data without duplicating play counts: a station keeps
  the larger stored play count, active time, and latest timestamp. Imported
  Favorites are retained and imported app settings replace local settings.
- If a favorite disappears from a refreshed registry, its saved copy remains
  available in Favorites and is clearly marked as unavailable if playback
  repeatedly fails.
- Deleting app storage removes favorites; there is no cloud recovery.

### 5.4 Most Played

- A "play event" is counted after the same station has accumulated at least
  30 seconds of active, audible playback in a session.
- Rapid switching does not inflate the count.
- Paused time and buffering time do not count toward the threshold.
- Most Played is ordered by play-event count, descending, with the latest play
  as a stable tie-breaker.
- The list stores and ranks station-specific lifetime play counts and last
  played time.
- Most Played contains no more than 100 locally retained ranked entries;
  metadata needed by Favorites is retained independently.
- A clear-history action requires explicit confirmation and clears play counts
  but does not delete Favorites.

### 5.5 Playback

- Selecting a station starts playback in an application-owned media service.
- The player supports Play, Pause, Resume, Stop, and station switching.
- Playback survives activity destruction, app backgrounding, and a locked
  screen.
- Playback applies Android audio focus rules:
    - pause or duck for transient interruptions as policy requires;
    - recover only when the platform indicates it is safe;
    - never override an active phone call.
- The player reconnects after temporary network loss with bounded exponential
  backoff and an explicit Retry action after retries are exhausted.
- The UI distinguishes Idle, Loading, Playing, Paused, Buffering,
  Reconnecting, and Error states.
- Radio streams do not present a seek bar unless seekable content is confirmed.
  Duration and progress are shown as "Live" or omitted.
- The player follows autoplay rules: normal station selection starts playback;
  app launch alone does not.
- On stream failure, favorites and history remain intact.

### 5.6 Media notification and system controls

- Playing, buffering, reconnecting, and paused sessions expose a media-style
  notification.
- Notification content includes station name, artwork when available, playback
  state, and Play/Pause and Stop actions.
- Android system media controls and supported external controls route commands
  to the same session, not directly to UI code.
- The foreground service ends, and its notification is removed, when playback
  is stopped.
- The persistent compact notification always includes the available Play/Pause
  and Stop commands for radio playback.
- Opening the notification returns to the app's Now Playing destination.

### 5.7 Permissions and user consent

The application requests only permissions needed for its current behavior:

| Permission                                                 | Requirement                                                       | Timing                                                         |
|------------------------------------------------------------|-------------------------------------------------------------------|----------------------------------------------------------------|
| `INTERNET`                                                 | Network catalog and streams                                       | Manifest, normal permission                                    |
| `ACCESS_NETWORK_STATE`                                     | Diagnose/recover connectivity changes                             | Manifest, normal permission                                    |
| `FOREGROUND_SERVICE`                                       | Keep the playback service alive                                   | Manifest, Android baseline                                     |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK`                        | Declare media-playback foreground-service behavior where required | Manifest on applicable API levels                              |
| `POST_NOTIFICATIONS`                                       | Show playback/system notification on Android 13+                  | Runtime request with a pre-permission explanation              |
| `WAKE_LOCK` only through the media stack/service lifecycle | Keep playback processing alive while the display sleeps           | Manifest only if the framework does not manage the requirement |

Rules:

- Do not request location, contacts, storage, Bluetooth, or microphone access.
- The app must remain usable if notification permission is denied. On the
  relevant Android versions, the user gets an explicit in-app indication that
  background playback may be limited or difficult to control because Android
  can suppress its notification.
- Do not request battery-optimization exemptions in the initial MVP. Such a
  request is disruptive, is not broadly justified, and may violate store
  policy.
- A network wake mode keeps the CPU/network path alive for active radio
  playback, while the foreground media service and ongoing notification let
  Android prioritize and identify playback correctly. The app does not attempt
  to bypass force-stop or Android/OEM power-management policy.
- Playback remains subject to Android's foreground-service, battery, and OEM
  power-management policies.

### 5.8 Accessibility and localization

- All interactive elements have content descriptions, visible focus, and touch
  targets following Android accessibility guidance.
- Playback state is not communicated by color alone.
- Text scales with system font settings without truncating critical controls.
- The UI supports dark mode and dynamic color where feasible.
- All user-facing strings are resource based.
- English is the MVP language; locale-independent sorting and country names are
  implemented so localization can be added without a schema rewrite.

## 6. UX and navigation

### Information architecture

Use one activity with Compose navigation and these root destinations:

1. **Browse**
    - search;
    - country filter;
    - genre/tag filter;
    - station results.
2. **Favorites**
    - saved stations;
    - empty state and direct route to Browse.
3. **Most Played**
    - ranked history;
    - clear-history action.
4. **Now Playing**
    - artwork, station, country, genre, favorite state, live state, playback
      controls, and status/error/retry.
5. **Settings**
    - catalog refresh;
    - About, license, and privacy information;
    - playback/notification troubleshooting text.

The mini-player remains visible above bottom navigation while a station is
selected, with Play/Pause and a tap target for Now Playing.

### State expectations

- Loading does not erase already displayed cached stations.
- Empty search/filter combinations explain how to clear filters.
- Network and stream errors identify the affected operation and provide Retry.
- Favorite toggles are optimistic only after the local write request is
  accepted; failures restore the prior state and show an error.
- Screen state survives configuration changes and process recreation by
  observing persisted/domain state rather than holding data in the Activity.

## 7. Technical architecture

### 7.1 Stack

- Language: Kotlin.
- UI: Jetpack Compose, Material 3, single-activity navigation.
- Architecture: MVVM + unidirectional data flow for presentation; use cases
  mediate the UI, repositories, and services.
- Dependency injection: Hilt.
- Networking: Retrofit/OkHttp or Ktor with one JSON codec consistently.
- Local persistence: Room.
- Images: Coil.
- Concurrency: Kotlin coroutines and Flow.
- Media: AndroidX Media3 ExoPlayer + `MediaSessionService`.
- Background/background work: the foreground media service handles active
  playback. WorkManager may be used for non-urgent catalog refresh when policy
  is needed; it must not own playback.
- Build: Gradle Kotlin DSL, Kotlin serialization-compatible DTOs where used.

### 7.2 Module boundaries

```text
app                  application wiring, navigation, app theme
core:common          result/error types, dispatchers, telemetry-free logging
core:network         API clients, certificate/network configuration
core:database        Room entities, DAOs, migrations
core:ui              shared Compose components and state helpers
feature:catalog      browse, search, filters, catalog synchronization
feature:favorites    favorites list and mutations
feature:history      play statistics and Most Played
feature:player       player UI, media controller, playback state
service:playback     Media3 session/service, notification, audio focus
```

A smaller initial implementation may place these as packages rather than
separate Gradle modules, but dependencies must follow the same direction:
UI -> domain/use cases -> data/service abstractions. No feature should access
Room or Radio Browser DTOs through another feature.

### 7.3 Data flow

1. `StationRepository` exposes Flow-based catalog, search/filter, and refresh
   operations.
2. `RadioBrowserDataSource` maps remote DTOs to domain entities at the data
   boundary.
3. Room is the local source of truth for browse results and personal data.
4. `PlaybackController` connects UI to the `MediaSession`/browser service.
5. `PlaybackSessionTracker` receives confirmed active playback progress and
   records counts and elapsed listening through a domain use case.
6. Favorites and history remain local; no personal data is sent to Radio
   Browser.

### 7.4 Proposed domain model

```kotlin
data class Station(
    val id: String,              // Registry-provided stable identity
    val name: String,
    val streamUrl: String,
    val resolvedStreamUrl: String?,
    val homepageUrl: String?,
    val faviconUrl: String?,
    val country: String,
    val countryCode: String,
    val tags: Set<String>,
    val codec: String?,
    val bitrateKbps: Int?,
    val isOnline: Boolean,
    val updatedAt: Instant,
)

data class Favorite(
    val stationId: String,
    val stationSnapshot: Station,
    val createdAt: Instant,
)

data class ListeningStat(
    val stationId: String,
    val stationSnapshot: Station,
    val playCount: Long,
    val activePlaybackMs: Long,
    val lastPlayedAt: Instant,
)
```

The production model should preserve normalized tags/countries where useful,
but personal rows retain enough snapshot metadata to keep a station useful when
it vanishes from the remote catalog.

### 7.5 Persistence

Core tables:

| Table                                       | Key                         | Purpose                                        |
|---------------------------------------------|-----------------------------|------------------------------------------------|
| `stations`                                  | station registry ID         | Cached public station catalog                  |
| `favorites`                                 | station ID                  | Favorite flag and timestamp                    |
| `listening_stats`                           | station ID                  | Count, listening duration, last played         |
| `sync_metadata`                             | singleton/key               | Last successful sync and schema/source version |
| `station_tags` or equivalent FTS/join table | station ID + normalized tag | Efficient genre filtering                      |

Requirements:

- Store timestamps in UTC and treat them as monotonic app metadata, not user
  display data.
- Add indices for normalized station name, country code, and last played/count.
- Use Room migrations; never destructively clear user data to upgrade a
  schema.
- A failed catalog refresh leaves the previous committed catalog untouched.
- Remote URLs and IDs are untrusted text. Do not interpolate them into SQL.
- Only permit expected `http`/`https` stream and artwork schemes.

### 7.6 Radio Browser integration contract

Keep API behavior behind `RadioBrowserDataSource`. The integration should
support server discovery and retrieve:

- station lists/search results;
- countries;
- tags/genres;
- a station click notification when a valid play is attempted.

Implement a capability-checked adapter rather than making UI code depend on raw
endpoint payloads. Use server-side pagination/limits, request timeouts,
malformed-item isolation, and a bounded list of discovered server fallbacks.
Record only coarse catalog/source diagnostics locally; the MVP does not send
analytics.

The directory is a mutable third-party source. Treat station metadata and URLs
as untrusted, test failover when a host is unreachable, and pin no single
station endpoint in code.

### 7.7 Playback design

- A `MediaSessionService` owns one `ExoPlayer`.
- `MediaSession` is the command boundary. Compose observes state through a
  `MediaController` and does not call `ExoPlayer` directly.
- Create `MediaItem` and `MediaMetadata` from the validated station model.
- Attach a foreground-service notification provider through Media3.
- Configure a custom data source for redirects and supported media transport as
  needed; do not implement a second streaming stack.
- Register exactly one network retry controller to avoid competing reconnect
  loops.
- Retain the active station and desired play state outside the Activity.
- Count playback only from `isPlaying == true` progress, excluding buffering,
  pause, and error time.
- Stop removes the foreground state and active media notification.
- On process recreation while playback remains alive, the UI reconnects to the
  session and restores metadata from the session state.

## 8. Error model

Represent expected failures explicitly instead of catching all throwables:

| Failure                                | User behavior                                                                   |
|----------------------------------------|---------------------------------------------------------------------------------|
| No network while cached catalog exists | Show cache and non-blocking offline indicator; allow retry                      |
| No network on empty first launch       | Explain that catalog loading needs a connection; Retry                          |
| Registry/server failure                | Try the next discovered host within bounds; otherwise show Retry                |
| Malformed station entry                | Skip/report malformed record; do not discard valid page                         |
| Stream URL invalid/unsupported         | Mark attempt failed; show station-specific error                                |
| Stream HTTP/auth/codec failure         | Stop reconnecting after policy limit; allow Retry/choose another station        |
| Playback interrupted                   | Follow Android audio focus/session rules and retain selected station            |
| Notification denied                    | Continue foreground playback where Android permits; explain controls limitation |
| Local write failure                    | Show actionable error and do not claim favorite/history was saved               |

Unexpected errors should be logged through a privacy-preserving logger without
station secrets/user identifiers and may be routed to a crash tool only if a
later privacy decision explicitly approves it.

## 9. Security and privacy

- Network transport to the registry uses HTTPS.
- Stations may expose valid HTTP stream URLs. This is a functional requirement,
  not an instruction to disable TLS for the rest of the app.
- Cleartext traffic policy must be narrowly configured for streams and tested
  against the target OS version and distribution channel's requirements.
- Never load arbitrary HTML or execute scripts from station/homepage content.
- Artwork is loaded as an image with no JavaScript or WebView execution.
- The MVP has no login, analytics SDK, ad SDK, or personal-data backend.
- Favorites and statistics stay on device.
- Privacy policy states: third-party registry requests reveal network metadata (including IP
  address) to that service; playback requests contact the
  station's stream host; both are outside Peglaona's control.
- Log only coarse errors. Do not log complete authorization headers, local
  storage paths, or copied stream URLs in release builds.

## 10. Quality attributes and targets

| Area                            | MVP target                                                                       |
|---------------------------------|----------------------------------------------------------------------------------|
| Cold start to interactive shell | < 2.5 seconds on a representative mid-range device, excluding first network sync |
| Station selection feedback      | within 100 ms after tap (Loading state)                                          |
| Catalog refresh                 | bounded and cancellable; never blocks playback                                   |
| Browse scrolling                | no sustained jank on 60 Hz reference hardware                                    |
| Background continuity           | playback continues with locked display under normal Android battery policy       |
| Accessibility                   | critical flows operable with TalkBack and font scaling                           |
| Offline                         | cached browsing, Favorites, and history function without connectivity            |
| Privacy                         | no account or Peglaona-operated collection in MVP                                |

## 11. Acceptance criteria

The MVP is acceptable when all of the following are demonstrable on a
physical Android device and Android emulator:

1. A first install loads public station metadata and renders Browse.
2. A user can search by station name and combine country and genre filters.
3. A station starts playing, and the UI shows loading then playing.
4. Locking the screen for at least 5 minutes does not stop normal playback.
5. Leaving the app retains playback; the media notification displays the
   station and working Play/Pause and Stop actions.
6. Pausing and resuming both work from the app and notification.
7. If a phone call or a conforming audio-focus request interrupts playback, the
   application follows focus policy and resumes only when appropriate.
8. Favorites can be added and removed from Browse and Now Playing and survive
   process restart.
9. Thirty seconds of active playback creates exactly one counted play for that
   station in the session; subsequent pauses do not duplicate it.
10. Most Played ranks count first and last-played time second.
11. Clearing listening history does not remove Favorites.
12. Airplane mode leaves cached Browse, Favorites, and Most Played available.
13. A registry host failure can fall back and a stream failure exposes a
    recoverable error/retry state.
14. Notification denial does not crash the app and is explained in context.
15. TalkBack exposes meaningful names for station, favorite, and media controls.
16. A database upgrade preserves favorites and history.

## 12. Test strategy

### Unit tests

- Radio Browser DTO-to-domain mapping, including malformed fields.
- Server discovery/failover ordering and bounded retries.
- Search/filter query construction and normalization.
- Favorite mutation and rollback behavior.
- Play-event threshold, pause/buffering exclusion, session deduplication, and
  tie-breaking.
- Error-to-user-state mapping.

### Database tests

- Catalog refresh transaction behavior.
- Favorites and history survive an explicitly versioned Room migration.
- Country/tag and Most Played index/query correctness.
- Clear-history leaves Favorites unchanged.

### UI tests

- Empty, loading, error, populated, and no-result states.
- Combined filter/reset flow.
- Favorite toggle across Browse and Favorites.
- Mini-player and Now Playing synchronization.
- Notification-permission denied path.
- Accessibility semantics for primary controls.

### Instrumented/media tests

- Real foreground service lifecycle: start, pause, stop, and process/activity
  recreation.
- Media-session notification action routing.
- Locked-device continuity.
- Network interruption and bounded reconnection.
- Audio focus.
- Local test stream covering supported codecs/redirects plus deterministic
  failure fixtures.

### Release verification

Before each release, test on the minimum supported API, current target API, and
at least one OEM power-management profile. Exercise background playback in
debuggable and release/minified builds.

## 13. Delivery plan

### Phase 0: Foundation (1-2 days)

1. Create the Android project, package structure, version catalog, and CI
   checks.
2. Add Compose, navigation, Hilt, Retrofit/Ktor, Room, Coil, and Media3.
3. Establish the app theme, `Result`/error conventions, and deterministic test
   infrastructure.
4. Decide the exact supported API range from the project's distribution target.

**Exit:** project builds, static checks run, and an instrumented smoke test
passes.

### Phase 1: Catalog and filters (3-5 days)

1. Implement server discovery, registry DTOs, repository, and Room cache.
2. Add country and genre filter endpoints/models.
3. Build Browse, search, filters, pagination, and loading/error/empty states.
4. Add refresh and an offline cache indicator.
5. Cover mapping, failover, refresh transactions, and UI states.

**Exit:** users can discover/search/filter cached and fresh registry stations.

### Phase 2: Media playback (4-6 days)

1. Implement `MediaSessionService`, Media3 player, command routing, metadata,
   and notification.
2. Build Now Playing and mini-player.
3. Implement buffering/error/retry and bounded reconnection.
4. Implement audio focus and process/activity recreation.
5. Validate background and locked-screen behavior on a physical device.

**Exit:** station audio and system controls work for a sustained background
session.

### Phase 3: Personal collections (2-3 days)

1. Add Favorites persistence and UI actions across all entry points.
2. Add active-play tracking and the Most Played query/ranking.
3. Add clear-history confirmation and migration tests.

**Exit:** both personal lists survive restart and meet counting rules.

### Phase 4: Hardening and release (3-5 days)

1. Add notification permission education and denied-state handling.
2. Complete accessibility, TalkBack, font scaling, dark theme, and localization
   readiness.
3. Test low-quality networks, malformed registry data, stream redirects/codecs,
   OS background policies, and Room migrations.
4. Add About/privacy/license screens, R8/proguard rules, and release CI.
5. Run the complete acceptance matrix and fix blocking defects.

**Exit:** every acceptance criterion has recorded evidence; release candidate
can be installed and used without debug tooling.

## 14. Architecture decision records to create during implementation

Before or during the named phase, record decisions for:

1. Retrofit/OkHttp versus Ktor (Phase 0).
2. Single package-structured app versus Gradle modules (Phase 0).
3. Station identifier fallback if the registry changes IDs (Phase 1).
4. Supported media codecs/transports and HTTP cleartext policy (Phase 2).
5. Exact offline catalog retention/sync size and stale-data policy (Phase 1).
6. Play-event threshold/deduplication implementation (Phase 3; fixed by this
   specification as 30 seconds).

## 15. Open release decisions

These do not block the architecture, but product ownership must resolve them
before release:

- Minimum Android API level and exact target API/toolchain version.
- Whether Search All Stations should also offer state/region/language filters.
- Catalog refresh frequency and maximum retained station count.
- Attribution text and link presentation required by the selected directory and
  individual data sources.
- Distribution channel and its current foreground-service/background-playback
  declarations.
- Whether an optional sleep timer belongs in the first post-MVP release.

## 16. Definition of done

A feature is done only when its behavior is implemented for offline/error/empty
states, has unit or instrumented coverage appropriate to its risk, uses
resource-based accessible UI, and passes the relevant acceptance criterion.
Active playback must be tested as an Android service lifecycle, not only with a
ViewModel or simulated player.
