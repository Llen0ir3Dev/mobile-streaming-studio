# Third-Party Licenses

The project itself is licensed under Apache-2.0 (see `LICENSE`).

This document lists significant third-party components used by the project and
the components audited during the Phase 0 research. A complete dependency-level
license report will be maintained as the dependency tree grows.

## Direct dependencies

### StreamPack — Apache-2.0

- Upstream: https://github.com/ThibaultBee/StreamPack
- Used for: Android Camera2 capture, MediaCodec hardware encoding,
  MediaProjection screen capture, RTMP/RTMPS and SRT streaming, MP4 recording
  primitives.
- Consumed as Maven Central artifacts (`io.github.thibaultbee.streampack`).
- License text: Apache-2.0.

### StreamPack-boilerplate — Apache-2.0

- Upstream: https://github.com/ThibaultBee/StreamPack-boilerplate
- Used for: the initial Android application skeleton under `android/`
  (adapted and rebranded for VEYRA Studio).
- Attribution preserved in `third_party/StreamPack-boilerplate/`.

### Rust crate dependencies

The Rust workspace uses crates from crates.io; their licenses are audited in CI
by the Dependency Audit workflow (`rustsec/audit-check`). Notable crates:

| Crate | License | Purpose |
| --- | --- | --- |
| `log` | MIT OR Apache-2.0 | Logging facade |

## Phase 0 audited candidates (not necessarily dependencies)

| Project | License | Decision |
| --- | --- | --- |
| Rust Windowing (`winit`, `ndk`) | MIT OR Apache-2.0 | Used only for the initial hello-world APK validation; replaced by the Gradle app |
| Slint | MIT OR Apache-2.0 | Candidate UI framework (evaluation ongoing) |
| cargo-apk2 | Apache-2.0 | Evaluated for Rust-only APK packaging |
| rust-mobile/android-activity | Apache-2.0 | Evaluated for Rust Android integration |
| FFmpeg | LGPL/GPL (component dependent) | Reference media engine; not bundled |
| GStreamer | LGPL | Reference media engine; not bundled |
| OBS Studio | GPL-2.0 | Inspiration only, not a dependency |
| Haivision SRT | MPL-2.0 | Protocol reference; SRT transport provided by StreamPack |
| RootEncoder | Apache-2.0 | Android hardware encoding research |
| Ogh | Apache-2.0 | Android streaming app research |
| KrinikCam | MIT | Camera app research |
| Vivid | MIT | Android streaming app research |

## License compatibility

Apache-2.0 (project), Apache-2.0 (StreamPack, StreamPack-boilerplate), and
MIT/Apache-2.0 (Rust crates) are compatible for this distribution strategy.

## Adding new dependencies

When adding a dependency:

1. Verify the license permits redistribution.
2. Add it to this document.
3. Preserve required copyright notices and license files.
