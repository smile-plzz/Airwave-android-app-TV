# Known limitations and next steps

## Limitations

- **Many listed streams do not work.** They are run by independent broadcasters and go offline, move or are limited to certain regions. Airwave says why a stream failed, tries other feeds, and keeps repeated failures off the Home screen, but it cannot fix them.
- **Tested on one physical TV and an Android TV 14 emulator.** Other models, especially low-memory ones, may behave differently.
- **Some options have not been specifically tested:** choosing audio or subtitles, switching to another feed after a failure, "Start with the last channel", and updating the channel list during playback.
- **The first launch is the slow one.** The app reads about 19 MB of channel data to build its list. After that it starts from the saved copy.
- **SRT and RTMP streams are left out.** There are about 14 in the list, and the player does not support them.
- **Pausing is limited by the broadcaster.** Most live streams keep only a short window, so a long pause resumes at the live point.
- **Quality limits only work on streams that offer several qualities.**
- **There is no region filter** such as South Asia. Country and language filters are available.
- **The interface is in English only.**

## Next steps

1. Test on more TVs, including a low-memory one, and cover the untested options above.
2. Programme guide: now and next from `iptv-org/epg`, matched on `tvg-id`.
3. Region filter.
4. The viewer's own M3U playlists.
5. Bengali interface translation.
