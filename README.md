# Ultra-Amp

An offline-first Android music and video player built with Kotlin, Jetpack Compose, and Jetpack Media3 (ExoPlayer).

## Features

- **Offline Audio & Video Playback:** Plays local audio, video, and synced `.lrc` lyrics with background foreground-service playback, playlists, library scanning, playback speed control, and sleep timer.
- **10-Band Biquad IIR Equalizer:** In-process ExoPlayer `AudioProcessor` with preamp, L/R balance, clickless parameter smoothing, soft-knee limiter, and automatic per-output-route EQ profiles (speaker, wired, Bluetooth, USB).
- **OpenGL ES 2.0 Audio Visualizers & 3D Video Theater:** Ping-pong FBO GPU visualizer engine with live audio reactivity, customizer presets, and a 3D concave video display mode.
- **Skin & Theme Engine:** Built-in theme library, full sculpted skins, custom HSV skins, and animated live skins.
- **Optional Online Directory & Community Chat:** Browse public radio stations, podcasts, and Internet Archive streams, plus an optional opt-in listener chat panel with end-to-end encrypted direct messages and built-in room/bot chess (`Ultra-Bot`).

## Build & Flavors

- **Package ID:** `com.retroamp.player` (preserved for Google Play and in-place upgrade compatibility)
- **Min / Target SDK:** Android 8.0 (API 26) / API 36
- **Build Flavors:**
  - `github` — Direct-install signed APK with GitHub Releases update checker (`gradle assembleGithubRelease`)
  - `play` — Google Play Store AAB with Play In-App Updates (`gradle bundlePlayRelease`)
- **Unit Tests:** `gradle testGithubDebugUnitTest`

CI builds signed APKs and Play AABs automatically on pushes to `main` via `.github/workflows/build-apk.yml`, including GLSL shader validation (`glslangValidator`) and JVM unit tests.

## Privacy

Ultra-Amp requires no account, shows no ads, and includes no third-party analytics SDKs. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) for full details.