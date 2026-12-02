# Project Status

> **Last updated:** 2026-12-02

## Current state

- **Phase:** Phase 1 — Android foundation.
- **Version:** 0.1.0.
- **Build system:** Gradle Android app built on GitHub Actions.

## Delivered

- Public repository `Llen0ir3Dev/mobile-streaming-studio` (Apache-2.0).
- Branches: `main` (stable), `develop` (development).
- Android application (`android/`) adapted from StreamPack-boilerplate:
  - Camera2 preview, microphone capture, hardware encoding via StreamPack.
  - RTMP/RTMPS and SRT streaming.
  - Permission and rotation handling.
  - Landscape studio shell with Simple/Advanced modes, navigation rail,
    preview stage, contextual panels and status/GO LIVE bar.
  - Persistent stream settings (protocol, URL, key, SRT parameters).
  - VEYRA brand palette, launcher icon and Android 12+ splash screen.
- StreamPack dependency (Apache-2.0, Maven Central) with attribution.
- Rust workspace (`crates/app-core`) with unit tests.
- CI workflows: Android CI (APK + tests + artifact), Android Release
  (tag → APK + checksum + GitHub Release), Rust Tests, Dependency Audit.

## Verification status

- Local cross-compilation of the Rust core: verified (`cargo check`).
- Android APK build: verified by GitHub Actions — see workflow runs.
- Physical-device streaming: **not yet verified on hardware** (requires a
  physical Android device and a real RTMP/SRT endpoint).

## In progress

- Scene engine and layer compositor.
- Rust core JNI bridge.

## Honest reporting rules

- Feature claims in this file must match delivered software; placeholders are
  never described as complete.
- Hardware validation requires a physical device; mocks only cover unit tests.
