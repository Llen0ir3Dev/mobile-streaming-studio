# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Persistent stream settings screen: protocol (RTMP/RTMPS/SRT), server URL,
  RTMP stream key, SRT stream ID and passphrase, stored in `SharedPreferences`.
- URL builder tests for RTMP/RTMPS/SRT composition.
- Landscape-first studio shell combining PRISM-style capture modes with an
  OBS-style production layout: navigation rail, central preview, scene selector,
  collapsible contextual panel (Sources/Audio/Scenes), Simple/Advanced modes and
  a bottom status/GO LIVE bar.
- VEYRA design tokens, dark studio theme, branded launcher icon and Android 12+
  splash screen.
- UI/UX design specification with screen map, tokens, components and landscape
  wireframes (`docs/design/UI_UX_SPEC.md`).

## [0.1.0] - 2026-12-02

### Added

- Initial public repository `Llen0ir3Dev/mobile-streaming-studio`.
- Android application adapted from StreamPack-boilerplate (Apache-2.0):
  camera preview, microphone capture, RTMP/RTMPS/SRT streaming, permission and
  rotation handling.
- StreamPack 3.2.x integration (Camera2 + MediaCodec + RTMP/SRT).
- Rust workspace with `app-core` crate and unit tests.
- GitHub Actions: Android CI (debug APK + tests + artifact), Android Release
  (tag → release APK + SHA256 + GitHub Release), Rust Tests, Dependency Audit.
- Open-source documentation and community files, third-party attribution.

[Unreleased]: https://github.com/Llen0ir3Dev/mobile-streaming-studio/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/Llen0ir3Dev/mobile-streaming-studio/releases/tag/v0.1.0
