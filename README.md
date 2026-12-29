# Nocturne

A standalone, 100% free, zero-bloat Android music streaming and local playback app (`com.shahid.nocturne`) built from scratch in Kotlin + Jetpack Compose + Media3 — no forked code, no paid API keys, no ads, and zero UI clutter.

Optimized strictly for **Nothing Phone (4a)** (Snapdragon 7s Gen 4, 120Hz AMOLED, Android 17 / API 37) and **GOBOULT Z60** earbuds.

## Highlights
- **ColorOS 17 × Apple Music × Pure AMOLED Design**
  - True `#000000` AMOLED base with translucent Aquamorphic Glass cards (`1dp` specular hairline borders) and `24dp` / `28dp` / `999dp` radii.
  - Dynamic low-luminance ambient glow extracted off the main thread from active album art via Coil 3 + Palette.
  - Centralized 120Hz springs (`MotionTokens.kt`) driven via `Modifier.graphicsLayer`, plus tabular numbers (`tnum`) for all timestamps.
  - Automatic `PowerManager.isPowerSaveMode` fallback to flat `#000000` AMOLED surfaces.
- **3-Tab Minimal Navigation**
  - **Home**: Time-aware greeting, Mood Pills (*Late Night*, *Romantic*, *Chill*, *Focus*), Quick Picks carousel, and Recently Played.
  - **Search**: Instant live search (*All · Songs · Artists · Albums · Playlists*) + **Play / Import Link** bar for YouTube Music, YouTube, and Spotify URLs.
  - **Library**: Liked Songs, Downloads (`Music/Nocturne/`), Local Files (`MP3`/`FLAC`/`M4A`/`Opus`), and Custom Playlists.
  - Detached morphing **Glass Mini-Player** (swipe left/right to skip, drag up/tap to expand) over the floating pill dock.
- **Hero Now Playing & Audio Engine**
  - Tap album art to morph smoothly into **LRCLIB word/line-synced lyrics** (with YouTube Music fallback and tap-to-seek).
  - Media3 (`ExoPlayer`) `MediaSessionService` with lockscreen controls, gapless playback, optional crossfade, and **Audio Offload** enabled by default (automatically paused only when DSP EQ/boost/wide-stage effects are active).
  - 4 **GOBOULT Z60** presets: *Pure (Flat)*, *Late-Night Vocal*, *Deep Bass*, and *8D / Wide Stage*, plus **instant auto-pause on Bluetooth disconnect**.
  - **Vibe Match** radio queue, **SimpMusic-style SponsorBlock** auto-skip (toggleable), and **Sleep Timer** (`15m / 30m / 45m / End of Track` with smooth 30s fade-out).
  - Scoped-storage safe `WorkManager` downloads written straight into `Music/Nocturne/` via `MediaStore`.

## Build
Triggered manually via **Actions → Build & Release Nocturne APK** (`workflow_dispatch`, `arm64-v8a` only, R8 + resource shrinking enabled). Release APKs fall back to debug signing automatically if repository signing secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) are not set.
