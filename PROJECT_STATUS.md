# Project Status

> **Last updated:** 2026-12-02

## Current state

- **Phase:** Phase 0 — Research and Architecture (initial scaffold delivered).
- **Milestone:** First real Android APK compiled by GitHub Actions — **pending CI verification**.
- **Version:** 0.1.0 (initial scaffold).

## Delivered

- Public GitHub repository `Llen0ir3Dev/mobile-streaming-studio` (Apache-2.0).
- Main branch: `main` — Development branch: `develop`.
- Rust workspace with `crates/app-core` (cdylib for Android native activity).
- Android build pipeline through `cargo-apk2` (Rust + NDK + `android.app.NativeActivity`).

## In progress

- GitHub Actions workflows (Android CI, Android Release, Rust Tests, Dependency Audit).
- First green Android APK build on GitHub-hosted runner.

## Not started (planned)

- Scene engine, source manager, compositor, audio engine, video engine,
  streaming engine, recording engine, network monitor, configuration crates.
- UI implementation (Slint).
- Camera / screen capture / streaming features.

## Honest reporting rules

- Feature claims in this file must match delivered software; placeholders are
  never described as complete.
- Hardware validation requires a physical device; mocks only cover unit tests.
