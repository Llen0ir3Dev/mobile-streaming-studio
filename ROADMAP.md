# Roadmap

## Phase 0 — Research and Architecture (completed)

- [x] Inspect prioritized open-source projects (Ogh, KrinikCam, Vivid, Brix,
      RootEncoder, FFmpeg, GStreamer, OBS, Slint, cargo-apk2, android-activity, SRT).
- [x] License and compatibility audit.
- [x] Architecture decision: StreamPack media engine + Kotlin Android shell +
      Rust domain core; Gradle builds on GitHub Actions.
- [x] GitHub repository created; CI configured.

## Phase 1 — Android Foundation (in progress)

- [x] Installable Android APK built by GitHub Actions (camera → RTMP/SRT).
- [x] StreamPack integration (camera, mic, RTMP/RTMPS, SRT).
- [x] Stream settings UI (URL, stream key, persistence).
- [x] Landscape studio shell (Simple/Advanced, rail, preview, contextual
      panels, status/GO LIVE bar).
- [ ] Real scene/source/audio data behind the panels.
- [ ] App shell/navigation (Studio, Scenes, Settings).
- [ ] Rust core JNI bridge.

## Phase 2 — Capture Engine

- [ ] Front/rear camera switching.
- [ ] Screen capture (MediaProjection).
- [ ] Foreground service for background streaming.

## Phase 3 — Scene Studio

- [ ] Scene CRUD, reorder, switch.
- [ ] Layer compositor with transforms, opacity, z-order.
- [ ] Image, text and color sources.
- [ ] Transitions (cut, fade, slide).

## Phase 4 — Audio and Recording

- [ ] Audio mixer (per-source volume, mute, gain).
- [ ] Noise gate, limiter, noise suppression controls.
- [ ] MP4 recording (single + simultaneous with stream).
- [ ] Replay buffer.

## Phase 5 — Streaming

- [ ] RTMP/RTMPS/SRT (delivered at baseline via StreamPack).
- [ ] Connection status, reconnection, network monitoring.
- [ ] Bitrate/FPS/dropped-frame metrics.
- [ ] Multiple destinations.

## Phase 6 — Advanced Features

- [ ] Widgets (timer, clock, labels, chat overlays).
- [ ] OBS WebSocket.
- [ ] Platform integrations via official APIs.

## Phase 7 — Optimization and Stable Release

- [ ] Hardware testing (Samsung Galaxy A17 4G reference).
- [ ] Thermal/battery/memory profiling.
- [ ] Security audit.
- [ ] v1.0.0 release.
