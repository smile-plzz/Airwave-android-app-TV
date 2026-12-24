# Airwave-android-app-TV

A live TV app for Android TV and Google TV, built on the public iptv-org channel list.

- **Download:** [latest release](https://github.com/smile-plzz/Airwave-android-app-TV/releases/latest)
- [Install, remote control and build instructions](docs/INSTALL.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Known limitations and next steps](docs/LIMITATIONS.md)

Airwave is not affiliated with iptv-org or any broadcaster. It hosts no video, and listed streams are not verified or licensed by this project.

The product and engineering brief the app is built from follows.

# **Product & Engineering Handoff: Android TV IPTV Application**

PROJECT BRIEF · ANDROID TV · PRODUCT DESIGN & DEVELOPMENT

## **1. Product vision**

Build a modern, lightweight Android TV application using the open-source [iptv-org/iptv](https://github.com/iptv-org/iptv?utm_source=chatgpt.com) repository as its primary IPTV channel catalogue and playlist source.

The objective is to create a significantly better television-watching experience than navigating traditional IPTV playlists.

The application should prioritize three things:

1. **Discoverability:** Organize thousands of available channels into intuitive categories, countries and languages.
2. **Navigation:** Make browsing effortless using a television remote, directional controls and minimal interaction.
3. **Playback:** Make starting a live stream quick, reliable and seamless.

This should feel like a thoughtfully designed streaming platform, not an IPTV playlist player.

### **Product positioning**

# **A better way to watch live television.**

Minimal interface. Organized channels. Effortless discovery. Instant playback.

[TIVRA TV — IPTV Media Player for Android TV](https://images.openai.com/static-rsc-4/urQL8wC23megCvH5ztFnBg2lguKvzMKHreeBoI0aocEXkftVezQdvE8MqaDbJBvNJYRzZKx4IxadTXweRezT-cyuZjFAOQSKlKyprCGHT6VV6sRObd232V8mlAhH_Euc7PemreU7YXuomZAPIoRpUzUMwixEUOzp7a8aEZkpohk?purpose=inline)

[Jetstream  |  TV  |  Android Developers](https://images.openai.com/static-rsc-4/dp7XjFpiMBCYMj8ZXrBuYd3TWC33ZkmUNgGacEEdEGbL2mO4k6WaqidYQT5i2aso3RAYgsjhseuGyXd_7JaaJFS-d3b8pRjAfoKcrGXgzygw-cBnd25FK0e3JwgIP6w0BR2e5Tpcp7oh6Bi7vG-BVcxGC_8DpT3TweQRm0yLi0U?purpose=inline)

[Global TV Metadata Provider | Simply.TV](https://images.openai.com/static-rsc-4/Mqp4hohk-Gt5Ads6OXnOY7q6GwuuCiVUGd51fTweByr_AwSn7ixTKlxNz3QbAv85PlqfcEElCaWuJRQiqIlLnc_c0kfE56bNXW3yxXv5pP8hAtJH3MvkKsPZEI8Rj7sKCFVkjU4hl3azDItQDd0CkHGM914tSrh0nwE-woNp4dg?purpose=inline)

[Your TCL TV just got even more free channels — here’s what you can watch now](https://images.openai.com/static-rsc-4/ugg_ZUFqYGlHFCoub3uMuzdvExLqDMyhzTU1CMiglQ9-EQbxbCMY0DnZPudJa43itKIIrxPOW9RKy0L4RDAXIVbQEDBw2g9Ma0I2Pm7NYIFYWYkm5vh4mDvr-Cq-Fjwo6tdU0EWQ7aTMsEO6gxIPlNBFa5ZDGImTYuVEYkMcBWA?purpose=inline)

20

**Design philosophy:** Take inspiration from the visual restraint of Apple TV, the content discovery experience of modern streaming services, and the simplicity of a dedicated live television interface. Do not copy any existing platform's interface.

## **2. Source repository assessment**

The repository is suitable as a starting point. However, the application should not simply load its main playlist and display a massive list of channels.

The source provides several useful data structures:

| Source                        | Application purpose        |
| ----------------------------- | -------------------------- |
| `index.m3u`                   | Complete channel catalogue |
| `index.category.m3u`          | Category-based discovery   |
| `index.country.m3u`           | Country-based discovery    |
| `index.language.m3u`          | Language-based discovery   |
| `index.region.m3u`            | Regional discovery         |
| Individual category playlists | Efficient category loading |

These playlists are available through GitHub Pages, so the application can retrieve them without cloning the entire repository.&#x20;

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub+1



**Important data consideration:** The IPTV repository contains stream playlists, while channel information such as names, categories, languages and logos is sourced from the separate `iptv-org/database` project. EPG information is maintained separately in `iptv-org/epg`.&#x20;

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub+1



### **Recommended data sources**

**Primary channel catalogue**

[All channels](https://iptv-org.github.io/iptv/index.m3u?utm_source=chatgpt.com)

Master playlist

**Category index**

[Category playlists](https://iptv-org.github.io/iptv/index.category.m3u?utm_source=chatgpt.com)

**Country index**

[Country playlists](https://iptv-org.github.io/iptv/index.country.m3u?utm_source=chatgpt.com)

**Language index**

[Language playlists](https://iptv-org.github.io/iptv/index.language.m3u?utm_source=chatgpt.com)

**Channel metadata**

[iptv-org/database](https://github.com/iptv-org/database?utm_source=chatgpt.com)

**Electronic Programme Guide**

[iptv-org/epg](https://github.com/iptv-org/epg?utm_source=chatgpt.com)

### **Bangladesh-focused discovery**

The repository's language index includes Bengali channels, and its country index supports country-specific playlists. The current documentation lists 93 Bengali-language channels. This is a useful starting point for a dedicated Bangladesh discovery experience, although Bengali language does not necessarily mean a channel originates from Bangladesh.&#x20;

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub



Recommended discovery filters:

- Bangladesh
- Bengali
- South Asia
- India
- English
- International

Country and language must remain separate filters.

## **3. Product experience and navigation**

The application should have a simple, television-oriented information architecture.

### **Main navigation**

**TV / Home**

Primary screen

**Home**

Continue and discover

**Live TV**

Browse all channels

**Categories**

Content discovery

**Favourites**

Personal channels

**Search**

Find anything

**Settings**

Playback and preferences

Conceptual navigation structure, not a finalized visual design.

### **Home screen**

The home screen should prioritize immediate access to content rather than displaying every available channel.

Recommended sections:

1. **Continue Watching** – Previously opened channels.
2. **Recently Watched** – Recently accessed channels.
3. **Your Favourites** – Pinned channels.
4. **Popular Categories** – News, Sports, Movies, Music, Entertainment, Documentary.
5. **From Bangladesh** – Country-specific channels.
6. **Bengali Channels** – Language-based collection.
7. **Explore by Country** – Country discovery.
8. **Explore by Language** – Language discovery.

Do not invent popularity rankings. Until reliable viewing analytics exist, use editorially selected or recently updated collections instead.

### **Live TV screen**

[Connected Devices & Smart TV User Interface – Help Centre](https://images.openai.com/static-rsc-4/EEEwC7fbqzJqO27UmyMsDuhmAVT_MRaOqlymD2u4E6BStgq7NiH0wl_SrSAbs4XdzxizRrP7hb1dnC4qyRgmVTsLt-KEPgrgLGOdqsg6-eBpJea1r7WEl4gGb_zHo0s-I6Ky8eWtv7RfBahQi9YaVd_IvZD-BYMCapMDnEuJlwo?purpose=inline)

[support.fubo.tv](https://support.fubo.tv/hc/en-ca/articles/115003421412-Connected-Devices-Smart-TV-User-Interface?utm_source=chatgpt.com)

The Live TV screen should provide:

- Channel logo and name.
- Country and language indicators.
- Category.
- Stream availability status, when verified.
- Favourite indicator.
- Quick playback action.

Use a compact channel list with a clear selected-channel preview rather than a dense mobile-style grid.

### **Category screen**

[제트 개울  |  TV  |  Android Developers](https://images.openai.com/static-rsc-4/sOjwybyQ7CjGUnj_3v5qJnSYwr1gGGLRi2JmD8hqJuFeK8jgiSnx-61TpyrD2ZNGOw8kibJNKZLJG4qBOj-PujIcANqRruwXsPKNNP5ibAw0ajGfWR6HCnob9yLhLr3F-WbCOBx7awuj6KhIsAXKaMJRnNDMt5Uc89xuIuolBmQ?purpose=inline)

[developer.android.com](https://developer.android.com/design/ui/tv/samples/jet-stream?hl=ko\&utm_source=chatgpt.com)

Suggested initial categories:

- News
- Sports
- Movies
- Music
- Entertainment
- Documentary
- Kids
- Education
- Science
- Travel
- Lifestyle
- Religious

Categories should be populated dynamically from the repository rather than maintained as an independent hardcoded channel database.

## **4. Television playback experience**

[Tuneline — The Modern Media Player](https://images.openai.com/static-rsc-4/yyhTve81cMihnw8cHYaswXOwcXAyJExBVZK1EJ2KoY6AnceeShLHYhmNNTJQmbmb1FhlwSSKS-sRf9IndUp2Tp6OD_NibmpFY7NVRUkmNjQ1ICt2mxeyXb-rY7l3MENAFvwF7H9s0RMPwMAQ3Biu8gk9WRieDpD-T3qi7Dqh79w?purpose=inline)

[tuneline.app](https://tuneline.app/?utm_source=chatgpt.com)

Playback is the central experience. It must feel immediate and predictable.

### **Player requirements**

- Native Android Media3 ExoPlayer.
- Full-screen landscape playback.
- Hardware decoding where supported.
- Adaptive streaming support where the source supports it.
- Buffering indicator.
- Error and retry handling.
- Automatic recovery from recoverable playback failures.
- Channel switching.
- Previous and next channel.
- Favourite toggle.
- Audio and subtitle selection when supported by the stream.
- Player controls that disappear automatically after inactivity.

### **Remote-control interaction**

| Remote button | Expected action                               |
| ------------- | --------------------------------------------- |
| OK / Select   | Toggle playback controls                      |
| Left / Right  | Seek or navigate controls                     |
| Up / Down     | Open channel navigation                       |
| Back          | Return to previous screen or dismiss controls |
| Long press OK | Open channel actions                          |
| Channel +/-   | Switch channels                               |

Avoid forcing users to navigate back to the home screen every time they want another channel.

### **Channel switching**

Provide a quick channel-switching overlay.

When playback is active, users should be able to:

- Browse nearby channels.
- See channel logos and names.
- Switch immediately.
- Return to full-screen playback.
- Access favourites without leaving the player.

A dedicated mini-guide accessible from the player would be a valuable differentiator.

## **5. Visual design system**

The visual language should be minimal, premium and optimized for a large television display.

## **Visual direction**

# **Aa**

**Dark surfaces**

Near-black backgrounds, subtle elevation.

# **Aa**

**Typography**

Clear hierarchy, readable from a distance.

**Accent palette**

Restrained indigo, neutral white and grey.

**Interaction**

Rounded surfaces and restrained transitions.

### **Design requirements**

- Native 16:9 television layout.
- 1920×1080 reference canvas.
- 10-foot UI readability.
- Consistent spacing and alignment.
- Clear focus states for every interactive element.
- Smooth focus transitions.
- Subtle animations, not excessive motion.
- High-quality channel logos.
- No unnecessary gradients, glass effects or oversized cards.
- Avoid mobile-style bottom navigation.
- Avoid unnecessary screens and confirmation dialogs.

**Focus visibility is non-negotiable.** At every point, the user must understand which item is selected and what pressing OK will do.

## **6. Technical architecture**

### **Recommended technology stack**

| Component            | Recommendation                                      |
| -------------------- | --------------------------------------------------- |
| Platform             | Android TV                                          |
| Language             | Kotlin                                              |
| UI                   | Jetpack Compose for TV / TV-compatible Compose      |
| Architecture         | MVVM                                                |
| State management     | StateFlow                                           |
| Playback             | AndroidX Media3 ExoPlayer                           |
| Networking           | Retrofit / OkHttp                                   |
| Image loading        | Coil                                                |
| Local database       | Room                                                |
| Preferences          | DataStore                                           |
| Background tasks     | WorkManager                                         |
| Dependency injection | Hilt                                                |
| Minimum Android      | API 26 target baseline, verify device compatibility |

The application should be developed as a native Android TV application, not a WebView wrapper.

### **Architecture overview**

**Presentation layer**

Home · Live TV · Categories · Player · Search · Settings

**Domain layer**

Channel discovery · Filtering · Favourites · Playback orchestration

**Data layer**

M3U parser · Repository · Cache · Room · DataStore

**IPTV source**

Playlists

**Local storage**

Cache

**Media3**

Streams

### **Suggested project structure**

```plaintext
app/
├── core/
│   ├── network/
│   ├── database/
│   ├── preferences/
│   ├── player/
│   ├── ui/
│   └── utils/
│
├── data/
│   ├── remote/
│   ├── parser/
│   ├── repository/
│   ├── local/
│   └── models/
│
├── domain/
│   ├── model/
│   ├── repository/
│   └── usecase/
│
├── feature/
│   ├── home/
│   ├── live/
│   ├── categories/
│   ├── countries/
│   ├── languages/
│   ├── search/
│   ├── favourites/
│   ├── player/
│   └── settings/
│
└── MainActivity.kt
```

## **7. Data processing and channel management**

This is one of the most important engineering components.

The application must convert the IPTV repository's M3U playlists into a consistent internal channel catalogue.

### **M3U parser**

Support at least:

- `#EXTM3U`
- `#EXTINF`
- `tvg-id`
- `tvg-name`
- `tvg-logo`
- `group-title`
- Stream URL
- Multiple metadata attributes.
- Missing or malformed metadata.

Example internal model:

```kotlin
data class Channel(
    val id: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String?,
    val category: String?,
    val country: String?,
    val languages: List<String>,
    val isFavourite: Boolean = false
)
```

This is a starting model. Extend it to accommodate multiple categories, alternative stream URLs, EPG identifiers and source attribution.

### **Data ingestion strategy**

Do not download every category playlist independently and repeatedly.

Instead:

1. Download the master channel catalogue.
2. Parse channel metadata.
3. Normalize channel identifiers.
4. Build category, country and language indexes locally.
5. Cache the normalized catalogue.
6. Refresh periodically or on demand.
7. Preserve the previous working catalogue if an update fails.

Use the individual playlists as an optional fallback or targeted refresh mechanism.

### **Search and filtering**

Search should support:

- Channel name.
- Alternative channel names.
- Country.
- Language.
- Category.

Filtering must happen locally after catalogue ingestion. It should not trigger a network request for every remote-control interaction.

### **Favourites and history**

Persist:

- Favourite channels.
- Recently watched channels.
- Last played channel.
- User preferences.
- Last successful catalogue refresh.

Avoid storing large stream playlists redundantly in multiple places.

## **8. Stream reliability and playback intelligence**

A large channel catalogue does not automatically mean a good viewing experience.

Some public streams may be offline, slow, geo-restricted or incompatible with a particular device.

The application must distinguish between:

- Available channel metadata.
- Reachable stream URL.
- Successfully playable stream.

These are three different things.

### **Recommended reliability features**

| Feature            | Expected behaviour                         |
| ------------------ | ------------------------------------------ |
| Connection timeout | Avoid indefinite loading                   |
| Playback timeout   | Show an actionable error                   |
| Retry              | Retry with controlled backoff              |
| Broken stream      | Mark temporarily unavailable               |
| Network loss       | Offer automatic recovery                   |
| Stream switching   | Try another available feed when configured |
| Buffering          | Display clear playback status              |
| Catalogue failure  | Continue using cached data                 |

Do not test every channel by playing it during startup. This would be unnecessarily expensive and slow.

Use lightweight stream checks where appropriate, but recognize that an HTTP response alone does not prove that a stream can be decoded.

### **Optional future feature: Channel health**

Build a local channel reliability system.

For example:

- Recently played successfully.
- Playback failed.
- Last successful playback.
- Average startup time.
- Consecutive failures.

Use this information to improve discovery and hide repeatedly failing channels from default recommendations, without permanently deleting them.

## **9. Electronic Programme Guide (EPG)**

EPG should be considered a separate feature rather than a dependency for the first release.

The [iptv-org/epg](https://github.com/iptv-org/epg?utm_source=chatgpt.com) repository provides an additional source of programme-guide information.

Future functionality:

- Current programme.
- Next programme.
- Programme duration.
- Channel schedule.
- Now / Next guide.
- Timeline-based TV guide.

Match programme data using channel identifiers, especially `tvg-id`, where available.

Do not fabricate programme titles or show schedules when EPG data is missing.

## **10. Performance and device optimization**

The target is a responsive television application, including devices with limited memory and processing power.

Requirements:

- Lazy-load channel logos.
- Use image caching.
- Avoid rendering thousands of channel cards simultaneously.
- Use lazy lists and pagination where appropriate.
- Keep catalogue parsing off the main thread.
- Avoid blocking playback during catalogue refresh.
- Reuse player instances where practical.
- Release playback resources appropriately.
- Minimize unnecessary recompositions.
- Support landscape orientation.
- Handle D-pad focus restoration when navigating between screens.

Test on actual Android TV hardware, not just an emulator.

## **11. Android TV platform requirements**

The application must behave like a first-class Android TV application.

Implementation requirements:

- Declare the Leanback launcher intent.
- Declare TV feature compatibility in the manifest.
- Set touchscreen as not required.
- Support D-pad navigation throughout the application.
- Support remote-control Back and OK actions.
- Hide unnecessary system UI during playback where permitted.
- Handle activity lifecycle and playback restoration.
- Support landscape layouts.
- Provide appropriate application icons and TV banners.
- Avoid requiring a mouse, touchscreen or keyboard for normal operation.

Use the official [Android TV development guidance](https://developer.android.com/training/tv/get-started?utm_source=chatgpt.com) as a reference.

## **12. Legal and source attribution**

The source repository is distributed under the Unlicense, but that does not automatically grant rights to rebroadcast every individual channel.

The repository itself explains that it contains user-submitted stream links, does not host video files and does not control the destination of those links.&#x20;

[image](https://www.google.com/s2/favicons?domain=https://github.com\&sz=32)

GitHub+1



Therefore:

- Use streams that are legally available for the intended audience.
- Respect copyright-holder removal requests.
- Include source attribution.
- Provide a way to report problematic streams.
- Do not imply affiliation with IPTV-org.
- Do not represent all listed streams as verified or officially licensed.
- Clearly distinguish the app from the independent stream providers.

## **13. Development roadmap**

The project should be delivered incrementally. Do not attempt to build every feature simultaneously.

1. **Phase 1 — Foundation**
   - Android TV project setup.
   - Native application architecture.
   - Design system.
   - D-pad navigation.
   - M3U parser.
   - Initial catalogue ingestion.

   Essential
2. **Phase 2 — Discovery experience**
   - Home screen.
   - Live TV browsing.
   - Category browsing.
   - Country and language filters.
   - Search.
   - Channel details.
3. **Phase 3 — Playback**
   - Media3 integration.
   - Full-screen player.
   - Channel switching.
   - Player controls.
   - Error handling.
   - Stream recovery.
4. **Phase 4 — Personalization**
   - Favourites.
   - Watch history.
   - Continue Watching.
   - Last played channel.
   - Local preferences.
5. **Phase 5 — Reliability and optimization**
   - Background catalogue refresh.
   - Offline catalogue access.
   - Logo caching.
   - Channel health.
   - Performance optimization.
   - Hardware testing.
6. **Phase 6 — Advanced features**
   - EPG.
   - Now / Next guide.
   - Advanced channel filtering.
   - Optional user-provided M3U playlists.
   - Additional stream sources.

## **14. MVP acceptance criteria**

The first release should not be considered complete until the following are verified.

| Area         | Acceptance criteria                              |
| ------------ | ------------------------------------------------ |
| Installation | Installs and launches on Android TV              |
| Navigation   | Entire interface works with a remote             |
| Catalogue    | Successfully retrieves and parses IPTV data      |
| Categories   | Channels are grouped correctly                   |
| Countries    | Country filtering works                          |
| Languages    | Language filtering works                         |
| Search       | Search works locally                             |
| Playback     | Compatible streams play successfully             |
| Player       | Full-screen playback and channel switching work  |
| Favourites   | Persist after restarting the app                 |
| History      | Recently opened channels are retained            |
| Offline      | Previously cached catalogue remains accessible   |
| Stability    | No crashes during normal navigation and playback |
| Performance  | Large channel lists do not freeze the interface  |

## **15. Out of scope for the initial release**

To maintain focus, do not initially implement:

- User accounts or authentication.
- Subscription management.
- Payment systems.
- Cloud synchronization.
- Social features.
- AI-powered recommendations.
- Custom backend infrastructure.
- Recording live television.
- Video-on-demand aggregation.
- Complex EPG timeline functionality.

These can be evaluated after the core application works reliably.

## **16. Final implementation instructions for AI development agents**

The following is the actual handoff brief to use when assigning implementation work.

# Android TV IPTV Application — Engineering Handoff

## Objective

Build a native Android TV application using the `iptv-org/iptv` GitHub repository as its primary source of publicly listed live television streams.

The product must prioritize a premium, minimal, modern interface, intuitive television navigation, category-based discovery and reliable playback.

Repository: [https://github.com/iptv-org/iptv](https://github.com/iptv-org/iptv)

Primary playlist: [https://iptv-org.github.io/iptv/index.m3u](https://iptv-org.github.io/iptv/index.m3u)

## Product principles

1. Television-first, not mobile-first.
2. Remote-control navigation must feel natural.
3. Content discovery must be faster than navigating traditional IPTV playlists.
4. Playback must be immediate, predictable and reliable.
5. The interface must remain visually clean, minimal and uncluttered.
6. Catalogue data must be cached locally.
7. The application must remain responsive with thousands of channels.

## Required technology

- Kotlin
- Native Android TV
- Jetpack Compose with TV-compatible interaction patterns
- MVVM
- StateFlow
- AndroidX Media3 ExoPlayer
- Retrofit / OkHttp
- Room
- DataStore
- Coil
- WorkManager
- Hilt

Confirm library compatibility and available TV components before implementation.

## Core application screens

1. Home
2. Live TV
3. Categories
4. Countries
5. Languages
6. Search
7. Favourites
8. Full-screen Player
9. Settings

## Core functionality

- Download and parse M3U playlists.
- Extract channel metadata and stream URLs.
- Normalize channel identifiers.
- Build local category, country and language indexes.
- Support search and filtering.
- Display channel logos.
- Persist favourites and viewing history.
- Play compatible streams using Media3.
- Support quick channel switching.
- Implement playback error recovery.
- Cache catalogue data and images.
- Refresh the catalogue without interrupting playback.

## Design direction

Create a premium, minimal, dark television interface.

Visual inspiration:

- Apple TV's visual restraint.
- Modern streaming-service discovery layouts.
- Dedicated live TV navigation experiences.

Use:

- Dark neutral backgrounds.
- Restrained accent colors.
- Consistent typography.
- Large readable text.
- Subtle rounded surfaces.
- Smooth focus transitions.
- Highly visible D-pad selection states.
- Carefully spaced channel lists and category layouts.

Avoid:

- Mobile-style bottom navigation.
- Excessive gradients.
- Dense tables.
- Unnecessary animations.
- Overcrowded channel grids.
- Unnecessary menus and dialogs.

## Playback requirements

Use Media3 ExoPlayer.

Support:

- Full-screen playback.
- Buffering states.
- Retry and recovery.
- Channel switching.
- Previous/next channel.
- Audio and subtitle selection where available.
- Playback controls that automatically disappear.
- Graceful handling of offline or unsupported streams.

Do not assume that every stream in the repository works.

## Technical requirements

- Parse catalogues asynchronously.
- Avoid blocking the main thread.
- Cache previous catalogue versions.
- Avoid downloading all playlists repeatedly.
- Use efficient lazy rendering.
- Preserve remote-control focus.
- Handle Android activity lifecycle correctly.
- Test playback on actual TV hardware.

## Implementation sequence

Phase 1: Project foundation, architecture and design system.

Phase 2: M3U parser, catalogue ingestion and local database.

Phase 3: Home screen, navigation and discovery.

Phase 4: Media3 player and channel switching.

Phase 5: Favourites, history and settings.

Phase 6: Reliability, caching and device optimization.

Phase 7: Optional EPG and advanced features.

## Engineering expectations

Before coding:

1. Inspect the existing repository and device requirements.
2. Confirm Android TV compatibility.
3. Verify library versions.
4. Define navigation and state-management architecture.
5. Establish the visual design system.
6. Create a clear implementation plan.

During development:

- Implement in independently testable modules.
- Keep UI, business logic and data access separated.
- Do not use mock channel data as the final catalogue.
- Do not hardcode channel categories.
- Handle missing metadata gracefully.
- Do not fabricate playback availability.
- Maintain proper D-pad focus behavior.
- Build and test after each major phase.

## Deliverables

1. Functional Android TV application.
2. Complete source code.
3. Documented project architecture.
4. Working IPTV catalogue integration.
5. Functional live TV player.
6. Screens optimized for television navigation.
7. Buildable APK.
8. Installation and testing instructions.
9. Known limitations and future development recommendations.

## Definition of success

A user should be able to open the application, discover a channel through categories or search, select it using a television remote, start playback and switch to another channel without fighting the interface.

The experience should feel like a purpose-built streaming television platform rather than a conventional IPTV playlist reader.

