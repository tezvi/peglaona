# ICY Stream Metadata Plan

## Goal

Show the current song title when an internet-radio stream provides ICY
metadata, without affecting playback when it does not.

When a compatible stream provides a current song title, display it:

- below the station name in the Mini Player;
- below the station name on the unified Station Details screen, only while
  that station is the one playing.

Unsupported, blank, or malformed metadata must be ignored without interrupting
playback.

## Non-goals

- **Android playback notification.** The notification keeps showing the
  station name and existing controls only. `MediaItem` metadata is immutable,
  so showing the song there needs either a `MediaItem` replacement (risking a
  stream restart) or a `ForwardingPlayer`/custom notification layer. Deferred.
- **HLS and ID3/Vorbis metadata.** Only `IcyInfo` is handled. The
  `media3-exoplayer-hls` module is not a dependency today, so HLS stations are
  outside this feature regardless.
- **Artist/title splitting.** ICY carries one free-form `StreamTitle` string.
  It is displayed as sent; no `Artist - Title` guessing.
- **Catalog changes.** RadioBrowser and IPRD supply station data only. Song
  titles come solely from the audio stream; no provider, DTO, database, or
  backup changes.

## Verified facts (Media3 1.6.1)

These were checked against the Media3 1.6.1 artifacts used by the build:

- `ProgressiveMediaPeriod` already sends `Icy-MetaData: 1` on every
  progressive request and wraps the stream in `IcyDataSource` when the server
  answers with `icy-metaint`. **No data source or header configuration is
  needed**, and the feature adds no request, connection, or bandwidth.
- Titles are decoded by `IcyDecoder` (UTF-8, falling back to ISO-8859-1) and
  delivered as `IcyInfo` entries through `Player.Listener.onMetadata`, timed
  to the playback position.
- `onMetadata` is not forwarded to a `MediaController`, so it must be captured
  on the `ExoPlayer` instance inside `PeglaonaPlaybackService`.
- `IcyInfo` also populates `MediaMetadata.title`, but the `MediaItem`'s own
  metadata takes precedence. `PlaybackManager` always sets the title to the
  station name, so the session title and notification are unaffected. This
  also means the song title cannot be read from `MediaController.mediaMetadata`.
- The service declares no `android:process`, so it shares a process with the
  UI and a Hilt `@Singleton` can carry the value between them.
- Compose Foundation 1.8.2 (BOM 2025.05.01) provides a stable
  `Modifier.basicMarquee()`, which only animates when content overflows.

## Implementation

1. **Add a title sanitizer** (`service/playback/StreamTitleSanitizer.kt`)
    - Pure Kotlin function `String? -> String?` with no Android or Media3 types.
    - Replace control characters and line breaks with spaces, collapse
      whitespace, trim, and preserve all other Unicode.
    - Return `null` for null, blank, or punctuation-only values such as `-`.
    - Truncate to 200 characters so a hostile stream cannot inflate UI state.

2. **Add a shared metadata store** (`service/playback/StreamMetadataStore.kt`)
    - Hilt `@Singleton` exposing `StateFlow<StreamMetadata?>`.
    - `StreamMetadata(stationId: String, title: String)`; no timestamp, so
      identical updates are dropped by `StateFlow` equality.
    - `update(stationId, rawTitle)` sanitizes and sets, or clears when the
      sanitized value is `null`; `clear()` resets to `null`.

3. **Capture metadata in the service** (`PeglaonaPlaybackService`)
    - Inject the store and override `onMetadata` in the existing
      `playerListener`.
    - Take the last `IcyInfo` entry, and call `update` with
      `player.currentMediaItem?.mediaId`; ignore the callback if there is no
      current item.
    - Call `clear()` in `onMediaItemTransition`, on `STATE_IDLE`/`STATE_ENDED`
      (which covers stop and player errors), and in `onDestroy`.
    - Keep the title while paused or rebuffering: it still describes the
      buffered audio.

4. **Expose it through playback state** (`PlaybackManager`, `PlaybackStatus.kt`)
    - Add `streamTitle: String? = null` to `PlaybackUiState`.
    - Inject the store, collect it in the existing scope, and copy the title
      into state only when `stationId == currentStation?.id`; otherwise `null`.
    - Call `store.clear()` in `play()` and `stop()` so a retry of the same
      station never flashes the previous title. Both already reset
      `PlaybackUiState`.
    - `PlayerViewModel` and `StationDetailsViewModel` need no changes; both
      already expose `PlaybackUiState`.

5. **Add a shared title row** (`ui/player/StreamTitleText.kt`)
    - Single-line `Text` with `Modifier.basicMarquee(iterations = Int.MAX_VALUE)`
      and an optional `onLongClick`.
    - `MiniPlayer`: render between the station name and the status label when
      `state.streamTitle` is non-null.
    - `StationDetailsScreen`: render below the station name only when
      `isCurrent` and the title is non-null. Pass the title into
      `StationDetails` as a parameter.
    - Render nothing when the title is `null`.

6. **Add clipboard interaction** (Station Details only)
    - Long-press via `combinedClickable` with an `onLongClickLabel` string so
      the action is exposed to TalkBack.
    - Copy the full title with `LocalClipboard` (`LocalClipboardManager` is
      deprecated in Compose 1.8).
    - Show a Snackbar only on API 32 and below; Android 13+ shows its own
      clipboard confirmation.
    - `StationDetailsScreen` has no Snackbar access today: pass the existing
      `snackbarHostState` from `PeglaonaApp`, as the other screens do.

## Relevant Areas

- `service/playback/PeglaonaPlaybackService.kt`
- `service/playback/PlaybackManager.kt`
- `service/playback/PlaybackStatus.kt` (contains `PlaybackUiState`)
- `service/playback/StreamTitleSanitizer.kt` (new)
- `service/playback/StreamMetadataStore.kt` (new)
- `ui/player/StreamTitleText.kt` (new)
- `ui/player/MiniPlayer.kt`
- `ui/details/StationDetailsScreen.kt`
- `ui/PeglaonaApp.kt`
- `res/values/strings.xml` and any translated variants

## Performance

- Network: unchanged. The header is already sent and metadata arrives inline.
- CPU: one short string sanitization per song change, typically every few
  minutes. Stations that repeat the same title are deduplicated by the store.
- State: one extra nullable string in `PlaybackUiState`; recomposition happens
  only when the title actually changes.
- Marquee: animates only while visible and overflowing. The Mini Player is
  hidden on Station Details, so at most one marquee runs at a time.
- No database, network, or notification work is triggered by a title change.

## Verification

1. Unit-test `StreamTitleSanitizer`:
    - plain and Unicode titles are preserved;
    - surrounding whitespace, control characters, and line breaks are removed;
    - null, blank, and punctuation-only values return `null`;
    - over-length values are truncated.
2. Unit-test `StreamMetadataStore`:
    - update then clear;
    - blank update clears the current title;
    - duplicate updates emit once.
3. Compose-test `StreamTitleText` and its hosts:
    - no row when the title is `null`;
    - row shown in the Mini Player when a title is present;
    - Station Details hides the row for a station that is not playing;
    - long-press copies the full, untruncated title.
4. Manual checks on a device:
    - ICY station: title appears and changes with the song;
    - station without ICY: plays normally with no title row;
    - switching stations and stop: old title disappears immediately;
    - retrying the same station: no stale title flash;
    - notification still shows the station name and Play/Pause/Stop.
5. Run:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
```

## Risks

- Many stations send no ICY metadata, or send station slogans and adverts in
  `StreamTitle`. The row simply shows what the stream provides.
- Titles in encodings other than UTF-8 or ISO-8859-1 (for example
  Windows-1250/1251) will display as mojibake. Media3's decoding is trusted;
  no second-guessing of encodings.
- Some servers send a title once and never update it, so a title can be
  outdated for the rest of the session. No age-based expiry is applied.
- The shared store relies on the service staying in the app process. If
  `android:process` is ever added to the service, the title must instead be
  sent over the session (custom command or session extras).
