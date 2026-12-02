# Design Notes

## Why Slint

The master prompt selects Slint as the primary Rust UI framework. Slint
supports Android through the Rust Windowing stack and `cargo-apk2`. The first
APK milestone intentionally uses the minimal `hello_world` native activity to
validate the Rust -> NDK -> APK pipeline before committing to a full Slint UI
implementation.

## Why RTMP/SRT first

Proven, widely deployed protocols (RTMP, SRT) are prioritized over WHIP. The
streaming engine will not be built from scratch where a permissively licensed
proven implementation exists; the user's own StreamPack library (Apache-2.0) is
the leading candidate for the Android capture/pipeline layer.
