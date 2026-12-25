# Aperture

**Aperture** is a universal Android video & audio media player powered by **LibVLC (`3.6.5`)**, **yt-dlp (`youtubedl-android 0.18.1`) + FFmpeg**, **Jetpack Compose**, and **Material 3** — combining full VLC codec parity and web media extraction with a deeply sculpted **Tactile Extrusion Claymorphism** UI, **Material You dynamic theming**, and **15 handcrafted built-in themes**.

Built by **[Solus D. Monkey (`@Solus-001`)](https://github.com/Solus-001)** • Repository: **[`Solus-001/aperture`](https://github.com/Solus-001/aperture)** • Releases: **[Per-ABI `arm64-v8a` & `armeabi-v7a` APKs](https://github.com/Solus-001/aperture/releases)**

---

## What's New in v1.1.0

- **Separate ARM ABI APKs (`arm64-v8a` & `armeabi-v7a`)**: Lean, dedicated per-ABI release builds with distinct `versionCode` offsets (`arm64-v8a` & `armeabi-v7a`) and `extractNativeLibs="true"` for fast installs and smaller APK sizes.
- **Built-in `yt-dlp` + FFmpeg Engine**: Paste or Android-Share (`ACTION_SEND`) links from YouTube and 1,000+ supported web sites to pick resolutions (`Best`, `2160p`, `1440p`, `1080p`, `720p`, `480p`, `360p`, `Audio Only`), **stream directly in LibVLC** (including adaptive DASH audio slaves), or **download offline** into `Movies/Aperture` / `Music/Aperture` (`m4a` / `mp3` / `opus` audio extraction & DASH merging) — plus in-app **Stable / Nightly yt-dlp self-updater**.
- **Tactile Extrusion Claymorphism**: Sculpted 3D extruded cards, plump pill buttons that physically depress into their base skirt on press, and concave recessed wells across every screen and player control — calibrated to Material You, all 15 built-in themes, and OLED Pure Black (with an instant toggle in Theme Studio & Settings).
- **Hardened Cold-Start Stability**: Strictly lazy native `LibVLC` & `yt-dlp` initialization (zero main-thread native library loading on launch), guarded dynamic color / splash / permission lifecycle, DataStore corruption recovery, and local diagnostic crash logging.

---

## Highlights

### Universal LibVLC + yt-dlp Codec & Format Support
Powered natively by `org.videolan.android:libvlc-all:3.6.5` and `io.github.junkfood02.youtubedl-android:library:0.18.1` + `ffmpeg:0.18.1`, Aperture plays virtually every local, LAN, and web media format without transcoding:

| Category | Supported Formats & Protocols |
| :--- | :--- |
| **Video Containers & Codecs** | `MKV`, `MP4`, `M4V`, `WEBM`, `AVI`, `MOV`, `FLV`, `WMV`, `TS`, `M2TS`, `VOB`, `MPG/MPEG`, `RMVB`, `3GP`, `OGV`, `AV1`, `HEVC (H.265)`, `H.264/AVC`, `VP9`, `MPEG-2` |
| **Audio & Lossless** | `FLAC`, `OPUS`, `ALAC`, `AAC`, `MP3`, `OGG`, `WAV`, `AC3`, `EAC3`, `DTS`, `WMA`, `APE`, `WV`, `DSD (DSF/DFF)`, `AIFF` |
| **Web & `yt-dlp`** | YouTube, Vimeo, Twitch, SoundCloud, TikTok, Reddit, Bilibili & 1,000+ yt-dlp extractors — direct LibVLC streaming (progressive + adaptive DASH) & FFmpeg-merged offline downloads |
| **Network & LAN** | `HTTP/HTTPS`, `HLS (.m3u8)`, `DASH (.mpd)`, `RTSP`, `RTMP`, `MMS`, `UDP/RTP`, `SMB / CIFS`, `UPnP / DLNA`, `mDNS`, `FTP`, `SFTP`, `WebDAV` |
| **Subtitles** | Embedded multi-track & external `SRT`, `ASS/SSA`, `VTT`, `SUB`, `PGS` with font size, color, opacity, bold styling & millisecond sync delay |

---

### Tactile Extrusion Claymorphism + Material You + 15 Handcrafted Themes
Aperture's **Theme Studio** offers real-time animated color morphing across **Material You (Android 12+ wallpaper dynamic color)** plus **15 calibrated built-in themes** (all verified `>= 4.5:1` WCAG AA contrast), alongside **Tactile Clay Extrusion**, **OLED Pure Black**, **Reduced Motion**, and **Haptic Feedback** toggles:

| Family | Themes | Style |
| :--- | :--- | :--- |
| **System** | **Material You** | Live Android 12+ wallpaper palette (System / Light / Dark) + curated API 26–30 fallback |
| **Gruvbox** | **Gruvbox Dark**, **Gruvbox Light** | Warm retro amber, earthy charcoal & sunlit parchment |
| **Catppuccin** | **Mocha**, **Macchiato**, **Frappé**, **Latte** | Velvety espresso, twilight indigo, dusk slate & crisp daylight studio |
| **Tokyo Night** | **Tokyo Night**, **Tokyo Night Storm** | Neon Shibuya midnight & rain-washed electric blue slate |
| **Rosé Pine** | **Rosé Pine**, **Rosé Pine Moon**, **Rosé Pine Dawn** | Soho midnight plum, luminous violet & warm cream silk |
| **Classic** | **Nord**, **Dracula**, **Kanagawa Wave**, **Everforest Dark** | Polar frost, gothic violet, sumi-ink indigo & calm woodland sage |

---

### Full VLC+ Playback Feature Set
- **Precision Gestures**: Left vertical brightness drag, right vertical volume drag (with optional **200% software audio boost**), horizontal timeline scrub with delta preview, configurable double-tap seek (`5s / 10s / 15s / 30s`), double-tap center play/pause, pinch-to-zoom Fit/Fill toggle, and **long-press 2× speed boost**.
- **Pro Playback Controls**: Playback speed (`0.25× – 4.0×`), 10 aspect ratio modes (`Best Fit`, `Fit Screen`, `Fill`, `Center`, `16:9`, `16:10`, `4:3`, `21:9`, `2.35:1`, `Original`), hardware acceleration (`Auto / Full / Decoding Only / Software`), deinterlacing (`Auto / Off / Blend / Yadif / Yadif 2×`), **A-B Loop**, **Chapters & Custom Bookmarks**, **Frame-by-Frame Stepping**, and **Video Snapshot** export (`Pictures/Aperture`).
- **Audio & 10-Band Equalizer**: Full LibVLC 10-band equalizer with built-in VLC presets, preamp (`-20 dB` to `+20 dB`), and persistent custom presets; background playback foreground service (`MediaSessionCompat` + media notification); audio focus & headset unplug auto-pause; **Play Video as Audio** mode; **Sleep Timer** (countdown or End of Current Media).
- **Multi-Track Audio & Subtitles**: Instant switching of embedded audio/subtitle tracks, external subtitle loading via SAF, and fine `±50ms` audio & subtitle sync delay adjustment.
- **Picture-in-Picture (PiP)**: Seamless Android PiP with Play/Pause/Previous/Next remote actions and optional auto-enter on leaving the app.
- **Real-Time Codec Inspector**: Live LibVLC stream metadata (container, resolution, FPS, video/audio codec, bitrate, sample rate, channel layout, hardware acceleration state).
- **Clean 5-Tab Shell**:
  1. **Video** — Continue Watching rail, Grid / List / Folders views, instant search, sort, pull-to-refresh, and unrestricted SAF file picker.
  2. **Audio** — Tracks, Albums, Artists, Genres, and Playlists with Play All / Shuffle All, lossless badges, and animated EQ bars.
  3. **Browse** — Direct network stream & `yt-dlp` resolver/quality picker, live `yt-dlp` download queue, LAN Discovery (`UPnP / SMB / mDNS`), saved SMB/FTP/SFTP/WebDAV shares, SAF folder browser, Favorites & Watch History.
  4. **Settings** — Appearance & Theme Studio (with Tactile Clay toggle), `yt-dlp` Engine settings & updater, Video & LibVLC Engine, Gestures, Equalizer, live Subtitle style preview, and Library/Cache controls.
  5. **About** — Animated iris logo, live LibVLC & `yt-dlp` version & format showcase, developer (`Solus-001`) & repository (`Solus-001/aperture`) quick links, crash log helper, and open-source licenses.

---

## Architecture & Tech Stack

- **Language & Build**: Kotlin `2.1.21`, AGP `8.9.3`, Gradle `8.11.1`, KSP `2.1.21-2.0.2`, JVM Target 17
- **SDK Targets**: `minSdk = 26` (Android 8.0), `targetSdk = 35`, `compileSdk = 36`
- **APK Packaging**: Per-ABI splits (`arm64-v8a`, `armeabi-v7a`) with `useLegacyPackaging = true` & `extractNativeLibs = true`
- **UI**: Jetpack Compose BOM `2025.05.01`, Material 3 `1.3.2`, Navigation Compose `2.9.0`, Coil `2.7.0` (`coil-compose` + `coil-video`)
- **Media & Web Extraction**: `org.videolan.android:libvlc-all:3.6.5`, `io.github.junkfood02.youtubedl-android:library:0.18.1`, `io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1`, `androidx.media:media:1.7.0`
- **Persistence**: Room `2.7.2` & DataStore Preferences `1.1.7` (with corruption handler)
- **DI**: Lightweight manual singleton `AppContainer` in `ApertureApplication.kt` (strictly lazy native init)

```text
app/src/main/java/dev/solus/aperture/
├── ApertureApplication.kt         # Manual DI AppContainer + crash log capture + Coil VideoFrameDecoder
├── MainActivity.kt                # Edge-to-edge host, deferred permissions, share/view intents & PiP
├── domain/                        # Models (incl. YtDlpModels), Room DB, DataStore prefs & scanner
├── theme/                         # TactileClay primitives, Material You + 15 palettes, typography & motion
├── player/
│   ├── engine/                    # LibVlcEngine, LibVlcNativeLoader, PlayerController, EQ, Discoverer, Service
│   ├── ytdlp/                     # YtDlpManager (lazy yt-dlp + FFmpeg info/stream/download/update)
│   └── ui/                        # VideoPlayerScreen, Gestures, Overlay, MiniPlayer, AudioSheet, Sheets
└── ui/
    ├── components/                # ApertureLogo, FloatingBottomBar, MediaCards, Badges
    ├── navigation/                # ApertureDestinations & ApertureNavHost
    ├── video/                     # Video library & folder drill-down
    ├── audio/                     # Audio sub-tabs, albums, artists, genres & playlists
    ├── browse/                    # Network streams, yt-dlp format sheet & downloads, LAN, SMB/FTP & SAF
    ├── settings/                  # Settings (incl. yt-dlp engine), ThemeStudioScreen & EqualizerScreen
    └── about/                     # About screen, GitHub links, crash report copy & open-source credits
```

---

## Building & Testing

Ensure an Android SDK (API 36 platform + Build Tools 35.0.0) and JDK 17+ are installed, then configure `local.properties` with `sdk.dir=/path/to/android-sdk` (or export `ANDROID_HOME`).

```bash
# Run JVM unit tests (theme WCAG contrast + player & yt-dlp logic)
./gradlew :app:testDebugUnitTest

# Build separate arm64-v8a & armeabi-v7a debug APKs
./gradlew :app:assembleDebug

# Run Android Lint checks
./gradlew :app:lintDebug
```

Separate per-ABI debug APKs are generated at:
- `app/build/outputs/apk/debug/app-arm64-v8a-debug.apk` (64-bit ARM — modern Android devices)
- `app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk` (32-bit ARM — older Android devices)

---

## Open-Source Credits

- **LibVLC / VideoLAN** — LGPLv2.1+
- **yt-dlp** — Unlicense
- **youtubedl-android (JunkFood02)** — GPL-3.0
- **FFmpeg** — LGPL / GPL
- **Jetpack Compose, Material 3, Room, DataStore & AndroidX** — Apache-2.0
- **Coil & Coil Video** — Apache-2.0
- **Kotlin Coroutines** — Apache-2.0
- Theme palettes inspired by the **Gruvbox**, **Catppuccin**, **Tokyo Night**, **Rosé Pine**, **Nord**, **Dracula**, **Kanagawa**, and **Everforest** communities.
