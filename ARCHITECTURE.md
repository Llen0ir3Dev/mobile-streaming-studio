# Architecture

## Overview

NEXUS uses a modular Rust architecture. Rust is the primary language for the
application core, scene management, source management, compositing, audio and
streaming orchestration, configuration and state management. Thin Android
specific integration layers (Camera2, MediaProjection, permissions, foreground
services, lifecycle) are provided by Kotlin/Java bindings when Android APIs
require native integration.

## Module map

```
crates/
├── app-core/         # Application state, orchestration, configuration entry points
├── scene-engine/     # Scene graph, transitions, persistence
├── source-manager/   # Source factories and source lifecycle
├── compositor/       # Layer composition, transforms, blending
├── audio-engine/     # Audio graph, mixing, effects, level metering
├── video-engine/     # Capture, processing, encoding orchestration
├── streaming-engine/ # RTMP/SRT/WHIP output, connection management
├── recording-engine/ # Local MP4 recording
├── network-monitor/  # Network, bitrate, dropped frame, thermal monitoring
└── configuration/    # Persistence and settings model
```

## Initial technical decisions (Phase 0)

1. **Primary language:** Rust. The first scaffold crate (`app-core`) is a Rust
   cdylib consumed by the Android native layer.
2. **Android UI/native bridge:** `android.app.NativeActivity` via the Rust
   Windowing stack (`winit` with `android-native-activity`) and `cargo-apk2` as
   the Android packaging tool. Slint is the selected UI framework for the
   production interface and will replace the initial native window surface.
3. **First milestone artifact:** a minimal Rust `hello_world` Android APK
   produced by GitHub Actions and consumed by the native activity.

## Future direction

See [ROADMAP.md](ROADMAP.md).
