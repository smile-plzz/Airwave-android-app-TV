# Known limitations and next steps

## Limitations

- **Many listed streams do not work.** They are run by independent broadcasters and go offline, move or are limited to certain regions. Airwave says why a stream failed, tries other feeds, and keeps repeated failures off the Home screen, but it cannot fix them.
- **Tested on an Android TV 14 emulator, not yet on a physical TV.** Hardware decoding, HDMI audio and real remotes still need checking.
- **The first launch is the slow one.** The app reads about 19 MB of channel data to build its list. After that it starts from the saved copy.
- **SRT and RTMP streams are left out.** There are about 14 in the list, and the player does not support them.
- **Pausing is limited by the broadcaster.** Most live streams keep only a short window, so a long pause resumes at the live point.
- **Quality limits only work on streams that offer several qualities.**
- **There is no region filter** such as South Asia. Country and language filters are available.
- **The interface is in English only.**

## Next steps

1. Test on real TVs, including a low-memory one.
2. Programme guide: now and next from `iptv-org/epg`, matched on `tvg-id`.
3. Region filter.
4. The viewer's own M3U playlists.
5. Bengali interface translation.
