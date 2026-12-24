# Architecture

Airwave is a single-module native Android TV app: Kotlin, Compose for TV, MVVM with StateFlow, Hilt, Room, DataStore, WorkManager, OkHttp, Coil and Media3 ExoPlayer.

```
app/src/main/kotlin/io/github/smileplzz/airwave/
├── core/        network, database, preferences, player, shared UI
├── data/        remote client, M3U parser, repositories, refresh worker
├── domain/      models, repository interfaces, use cases
├── feature/     home, browse (Live TV), categories, search, favourites, player, settings, actions
├── di/          Hilt modules
├── AirwaveRoot  navigation graph and side rail
└── MainActivity
```

## Catalogue

1. `IptvOrgApi` downloads the master playlist and five metadata files from `iptv-org.github.io`. The playlist has names, logos, categories and stream URLs. Countries, languages, alternative names, the adult flag and the takedown list are only in the metadata.
2. `M3uParser` streams the playlist and skips malformed entries.
3. `CatalogueBuilder` separates name, quality and labels, joins the metadata on `tvg-id`, and drops adult channels, takedowns, duplicates and protocols the player cannot open.
4. `Catalogue` holds the channels in memory with category, country and language indexes, and is shown straight away. Browsing, filtering and search use only this, never the network.
5. Room then replaces the stored catalogue in one transaction. Writing comes last because it is slow on a cheap TV.

The metadata is about 16 MB of JSON, so it is read with Android's own `JsonReader`. That code is already compiled on the device, which matters most on the first launch.

A refresh never makes things worse. If the download fails, or the result is less than half its previous size, the stored catalogue stays. If only the metadata fails, no channel that has not already passed the adult and takedown filter is added, and a first run stops with an error.

Refreshes run daily through WorkManager, on launch when the catalogue is over a day old, and on demand from Settings.

## Library

Favourites, history and channel health are separate tables keyed by channel id, with no foreign key to the catalogue. A channel that disappears from one refresh keeps its favourite and reappears when the source lists it again.

Health records only what happened on this TV: last success, last failure, consecutive failures and average startup time. The interface never claims a stream works because it is listed.

## Playback

`ChannelPlayer` wraps one reused ExoPlayer. `RecoveryPolicy` decides what follows a failure:

| Problem | Response |
| --- | --- |
| Server unreachable | Retry after 1 s, then 3 s |
| No start within 20 s, or a stall over 15 s | Retry once |
| Refused (4xx) or undecodable | No retry |
| Retries used up | Next feed of the same channel, then an error screen with actions |
| TV offline | Wait, and resume when the connection returns |

`PlaybackQueue` holds the list the viewer came from, so channel up/down continues through that list.

## Focus

`FocusMemory` stores the key of the focused item for each screen and restores it on return, because Compose restores scroll but not focus. `FocusSurface` is the only interactive surface, and focus always turns it near-white.

## Differences from the handoff brief

- **OkHttp without Retrofit.** The app fetches six static files, two of them large enough to need streaming. Retrofit would add a layer with nothing to do.
- **Metadata from the published API** (`iptv-org.github.io/api`), which is generated from `iptv-org/database`.
- **Countries and Languages are tabs inside Categories**, which keeps the main navigation at the six entries in the brief.
