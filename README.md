# VEYRA Studio — Android Live Streaming & Production Studio

> **CREATE. CONNECT. GO LIVE.**

**VEYRA Studio** is an open-source Android live streaming and mobile production
studio. It aims to bring the most useful capabilities of OBS Studio into a
mobile application: multiple scenes, layered sources, real-time compositing,
audio mixing, hardware encoding and configurable streaming outputs.

The final deliverable is a fully functional, installable Android APK built
through GitHub Actions.

## Status

> **Honest status notice:** the repository is in early development. The current
> APK is a functional camera → RTMP/SRT broadcasting app adapted from the
> StreamPack boilerplate (Apache-2.0), rebranded for VEYRA Studio. Scenes,
> compositing, audio mixing and the Rust core integration are in progress.

- **Current phase:** Phase 1 — Android foundation.
- **Current version:** `0.1.0`.

### Working today

- Camera preview (Camera2) with hardware-accelerated encoding.
- Microphone audio capture.
- RTMP / RTMPS and SRT streaming to a configurable server URL.
- Persistent stream settings (protocol, server URL, RTMP stream key, SRT stream ID
  and passphrase).
- Live start/stop control.
- Landscape studio shell: Simple/Advanced modes, navigation rail, central
  preview, contextual Sources/Audio/Scenes panel and a production status bar
  (scenes and audio panels are honest Phase 3/4 placeholders).
- Basic permission handling and rotation handling.

### In progress

- Scene system and layer compositor.
- Audio mixer.
- Recording.
- Rust core (JNI bridge) for scene/configuration logic.

## Built with

- [StreamPack](https://github.com/ThibaultBee/StreamPack) — Android live
  streaming SDK (Apache-2.0): Camera2 capture, MediaCodec encoding,
  RTMP/SRT endpoints.
- Kotlin + Android Views (Material Components).
- Rust workspace (`crates/`) for VEYRA domain logic.
- GitHub Actions for all Android builds and releases.

## Documentation

- [Architecture](ARCHITECTURE.md)
- [UI/UX design specification](docs/design/UI_UX_SPEC.md)
- [Building](BUILDING.md)
- [Testing](TESTING.md)
- [Known limitations](KNOWN_LIMITATIONS.md)
- [Roadmap](ROADMAP.md)
- [Project status](PROJECT_STATUS.md)
- [Third-party licenses](THIRD_PARTY_LICENSES.md)
- [Design notes](docs/DESIGN_NOTES.md)

## Brand

- **Brand:** VEYRA
- **Application:** VEYRA Studio
- **Category:** Mobile Live Streaming & Production Studio
- **Tagline:** CREATE. CONNECT. GO LIVE.

## License

Apache-2.0 — see [LICENSE](LICENSE). Adapted components and attribution are
documented in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
