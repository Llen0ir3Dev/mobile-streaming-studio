# Architecture

## Overview

VEYRA Studio is an Android live streaming studio. It uses a layered
architecture:

1. **Android application layer** (`android/`) — Kotlin application shell, UI and
   Android platform integration (Camera2, MediaProjection, permissions,
   lifecycle, foreground services).
2. **Media engine** — [StreamPack](https://github.com/ThibaultBee/StreamPack)
   (Apache-2.0), a mature Android streaming SDK providing Camera2 capture,
   MediaCodec hardware encoding, audio capture, MP4/TS muxing and RTMP/SRT
   endpoints.
3. **VEYRA core** (`crates/`) — Rust workspace holding the application's unique
   domain logic: scene graph, source model, configuration, persistence and
   streaming orchestration. Exposed to the Android layer through a thin JNI
   bridge.

## Why this split

- Reuse instead of reinventing: proven open-source media implementations
  (StreamPack) handle capture/encode/mux/transport, which is exactly the layer
  where correctness and hardware compatibility matter most.
- Rust remains the primary language for VEYRA-specific logic (scenes, sources,
  configuration, orchestration), which is our unique value.
- Kotlin is limited to the Android shell and platform APIs that are not
  available to Rust without additional native plumbing.

## Repository layout

```
android/            Gradle Android application (Kotlin)
  app/              UI, permissions, lifecycle, StreamPack integration
crates/
  app-core/         Rust core (state, orchestration; JNI bridge planned)
.github/workflows/  CI: Android APK build, Rust tests, dependency audit
docs/               Design notes
third_party/        Attribution and licenses for adapted code
```

## Initial technical decisions (Phase 0)

1. **Media engine:** StreamPack 3.2.x (Apache-2.0) via Maven Central.
   Alternatives (RootEncoder, FFmpeg, GStreamer) were audited; StreamPack was
   selected for its RTMP/SRT support, Camera2 + MediaCodec hardware path,
   MediaProjection support, Compose/XML preview widgets and active maintenance.
2. **App skeleton:** adapted from the official StreamPack-boilerplate
   (Apache-2.0), rebranded for VEYRA Studio. Attribution preserved under
   `third_party/`.
3. **UI:** Android Views (Material Components) for the first functional build;
   migration to Jetpack Compose is evaluated for the scene editor.
4. **Build:** Gradle on GitHub-hosted runners (mandatory). Rust tests build the
   core crates in CI.
5. **Package identity:** `dev.lenoir.nexus` remains the application ID as a
   configurable technical identifier to avoid breaking changes. The user-facing
   brand is VEYRA Studio.

## Planned modules

```
crates/
├── app-core/         # Application state and orchestration (JNI entry)
├── scene-engine/     # Scene graph, transitions, persistence
├── source-manager/   # Source catalog and lifecycle
├── compositor/       # Layer transforms and composition model
├── audio-engine/     # Mixing model, metering, effects configuration
├── streaming-engine/ # Output configuration and connection state machine
├── recording-engine/ # Recording lifecycle and storage policies
├── network-monitor/  # Bitrate/fps/dropped-frame/thermal telemetry
└── configuration/    # Settings model and persistence
```

The media pipeline itself is provided by StreamPack; the Rust modules model
configuration, state and orchestration and will drive the pipeline through the
JNI bridge.
