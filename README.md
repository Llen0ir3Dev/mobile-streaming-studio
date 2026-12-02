# NEXUS (temporary codename) — Android Live Streaming Studio

> **Temporary project codename: NEXUS.**
> The final product name is undecided. Branding, package identity and product
> naming are intentionally kept configurable until a final decision is made.

**NEXUS** is an open-source Android live streaming and mobile broadcasting
studio. It aims to bring the most useful capabilities of OBS Studio into a
mobile application: multiple scenes, layered sources, real-time compositing,
audio mixing, hardware encoding and configurable streaming outputs.

The final deliverable is a fully functional, installable Android APK built
through GitHub Actions.

## Status

> **Honest status notice:** the current public state of the repository is an
> early scaffold. The first milestone (a real Android APK compiled by GitHub
> Actions) has been delivered; application features are under active
> development.

- **Current phase:** Phase 0 — Research and Architecture (initial scaffold delivered).
- **Current version:** `0.1.0` (initial scaffold).

## Quick facts

| Item | Value |
| --- | --- |
| Language | Rust (primary), Kotlin/Android SDK (thin integration layer) |
| UI framework | Slint (selected), via `cargo-apk2` for Android packaging |
| Streaming protocols | RTMP, RTMPS, SRT, WHIP (progressive rollout) |
| Initial hardware target | Samsung Galaxy A17 4G (ARM64, 4 GB RAM) |
| Initial stream target | 720p / 30 FPS / H.264 / AAC / 1–5 Mbps |
| Build system | GitHub Actions (mandatory) |
| Distribution | GitHub Releases |

## Documentation

- [Architecture](ARCHITECTURE.md)
- [Build](BUILDING.md)
- [Testing](TESTING.md)
- [Known limitations](KNOWN_LIMITATIONS.md)
- [Roadmap](ROADMAP.md)
- [Project status](PROJECT_STATUS.md)
- [Third-party licenses](THIRD_PARTY_LICENSES.md)
- [Design notes](docs/DESIGN_NOTES.md)

## License

Apache-2.0 — see [LICENSE](LICENSE).
