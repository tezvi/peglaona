# Peglaona

Peglaona is a native Android internet-radio browser and player for discovering,
organizing, and listening to public radio stations from around the world. It
combines Radio Browser and the optional MIT-licensed International Public Radio
Directory (IPRD), while keeping favorites, listening history, sound settings,
and app preferences on the device.

[View releases](https://github.com/tezvi/peglaona/releases) ·
[Product specification](SPECIFICATION.md) ·
[Architecture decisions](docs/architecture-decisions.md)

## Highlights

- Browse a worldwide station catalog by name, country, region, language, genre,
  codec, bitrate, stream type, availability, popularity, and HTTPS support.
- Start a random station from the current filtered result set or shuffle saved
  favorites.
- Save stations to Favorites and revisit listening activity in History and Most
  Played.
- Play streams in the foreground or background with Android's system media
  controls and notification.
- Optionally resume a disconnect-interrupted station when the same Bluetooth
  audio device reconnects, with a short fade-in to prevent a loud start.
- Expose a Play shortcut that Samsung Modes and Routines can run to resume the
  last station silently in the background.
- Inspect station artwork, stream metadata, health information, popularity,
  local activity, and technical details.
- Pool Radio Browser and IPRD into a bounded local catalog with deduplication,
  provider progress, cancellation, and persistent sync status.
- Customize theme, screen-awake behavior, equalizer bands, presets, bass boost,
  virtualizer, and loudness.
- Export and import Favorites, listening history, saved station details, and
  settings as a ZIP/XML backup.
- Use a Compose Material 3 interface with light, dark, and system themes.

Peglaona does not operate a server or upload personal listening data. The app
connects directly to the selected directory provider and, when playback starts,
to the broadcaster's stream host.

## Screens

| Browse and filters                                                                                                                   | Station details                                                                                                                 |
|--------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------|
| <img src="docs/screenshots/browse-stations.png" alt="Peglaona station browser" width="300">                                          | <img src="docs/screenshots/station-details.png" alt="Peglaona station details" width="300">                                     |
| Search a bounded catalog, filter by country or genre, inspect stream details, and use the alphabet rail to move through the results. | Review a station's identity, tags, playback controls, favorites state, and expandable technical and local-activity information. |

| Advanced filters                                                                                                                  | Favorites                                                                                    |
|-----------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------|
| <img src="docs/screenshots/browse-advanced-filters.png" alt="Peglaona advanced station filters" width="300">                      | <img src="docs/screenshots/favorites.png" alt="Peglaona favorite stations" width="300">      |
| Narrow results by region, language, codec, bitrate, votes, clicks, stream type, transport health, artwork, HTTPS, and sort order. | Keep a device-local collection of favorite stations, search it, and start a random favorite. |

| Listening history                                                                              | Most Played                                                                                       |
|------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------|
| <img src="docs/screenshots/history.png" alt="Peglaona listening history" width="300">          | <img src="docs/screenshots/most-played.png" alt="Peglaona most played stations" width="300">      |
| Revisit previously played stations and clear local play statistics without removing Favorites. | Rank previously played stations by local listening activity for quick access to frequent choices. |

| Settings                                                                                                                       | Catalog synchronization                                                                                            |
|--------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------|
| <img src="docs/screenshots/settings-overview.png" alt="Peglaona settings" width="300">                                         | <img src="docs/screenshots/catalog-sync-progress.png" alt="Peglaona catalog synchronization progress" width="300"> |
| Select catalog providers, set refresh limits, configure appearance and sound, and manage local backup and privacy information. | Follow overall and per-provider progress, merge statistics, the current station, and cancellation controls.        |

| Settings sync status                                                                                        | Equalizer and sound effects                                                                                      |
|-------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------|
| <img src="docs/screenshots/settings-sync-status.png" alt="Peglaona catalog status in settings" width="300"> | <img src="docs/screenshots/equalizer-sound-settings.png" alt="Peglaona equalizer and sound effects" width="300"> |
| See the latest catalog job and provider status from Settings after scrolling past the main controls.        | Adjust a five-band equalizer, choose or save presets, and tune bass boost, virtualizer, and loudness gain.       |

### About

<img src="docs/screenshots/about-peglaona.png" alt="About Peglaona" width="420">

The About screen identifies Peglaona as an open-source worldwide radio browser
and player, credits Andrej Vitez as the main author and contributor, and
acknowledges the Radio Browser and IPRD maintainers whose public directory data
makes discovery possible. It also displays the installed version and build
timestamp.

## Technology

- Kotlin and Jetpack Compose Material 3
- AndroidX Media3 for streaming and media-session playback
- Room for local catalog, Favorites, and listening data
- Hilt for dependency injection
- WorkManager for catalog pooling
- Retrofit, OkHttp, and Kotlin serialization for provider access
- Coil for station artwork

## Build from source

Requirements:

- JDK 17
- Android SDK 35
- Android Studio with the Android Gradle Plugin version managed by the project

Build a debug APK:

```bash
./gradlew assembleDebug
```

Run the standard build, unit tests, and lint checks:

```bash
./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug
```

The debug APK is generated at
`app/build/outputs/apk/debug/app-debug.apk`.

## Screenshots

Screenshots are captured on an Android AVD by the instrumentation test at
`app/src/androidTest/kotlin/com/peglaona/radio/screenshots/AppScreenshotsTest.kt`.
It seeds deterministic catalog data, navigates through the app, and writes PNG
files to `Pictures/Peglaona` through Android's media store.

```bash
adb shell rm -r /sdcard/Pictures/Peglaona 2>/dev/null || true
./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.peglaona.radio.screenshots.AppScreenshotsTest
adb pull /sdcard/Pictures/Peglaona/. docs/screenshots/
```

The manually dispatched `screenshots` job in
[`.github/workflows/android.yml`](.github/workflows/android.yml) runs the same
flow and uploads the emulator captures as a workflow artifact.

## Data sources and privacy

- [Radio Browser](https://github.com/segler-alex/radiobrowser-api-rust)
  provides a public worldwide station directory and API.
- [IPRD](https://github.com/iprd-org/iprd) provides optional curated,
  country-organized radio playlists under the MIT license.
- Broadcasters operate the underlying audio streams. Directory metadata does
  not grant additional rights to those broadcasts.
- Favorites, listening history, catalog metadata, sound preferences, and other
  app settings remain on the device unless the user explicitly exports them.
- Live playback requires a network connection; cached metadata can be browsed
  without an active station stream.

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for data-source notices.

## Project documentation

- [`SPECIFICATION.md`](SPECIFICATION.md) describes the product goals and
  functional requirements.
- [`docs/architecture-decisions.md`](docs/architecture-decisions.md) records the
  implementation choices.
- [`docs/icy-metadata-plan.md`](docs/icy-metadata-plan.md) describes stream
  metadata handling.

## Development acknowledgments

Peglaona was created by [Andrej Vitez](https://github.com/tezvi) with assistance
from GitHub Copilot and the Grok bot during design, implementation, testing,
and documentation.
