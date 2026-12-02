# Third-Party Licenses

The project itself is licensed under Apache-2.0.

This section lists the open-source components considered during the Phase 0
research and license audit; a complete, continuously updated dependency license
report will be maintained as the dependency tree grows.

## Audited candidates

| Project | License | Notes |
| --- | --- | --- |
| Rust Windowing (`winit`, `ndk`) | MIT OR Apache-2.0 | Rust-native windowing for Android |
| Slint | MIT OR Apache-2.0 | Rust UI framework (selected UI) |
| cargo-apk2 | Apache-2.0 | Android packaging tool from the Slint team |
| rust-mobile/android-activity | Apache-2.0 | Android Rust bindings |
| FFmpeg | various | Reference media engine |
| GStreamer | LGPL | Reference media engine |
| OBS Studio | GPL-2.0 | Inspiration only, not a dependency |
| Haivision SRT | MPL-2.0 | Streaming protocol |
| RootEncoder | Apache-2.0 | Android hardware encoding research |

## License compatibility

Apache-2.0 combined with MIT OR Apache-2.0 components and MPL-2.0 protocol
implementations is compatible for this project's distribution strategy.

## Adding new dependencies

When adding a dependency, update this file and the dependency audit workflow in
the same change.
