# Building

## Mandatory build environment

All Android builds run on GitHub Actions (`.github/workflows/android-ci.yml`
and `android-release.yml`). The developer machine does not need Android Studio,
the Android SDK, Gradle or an NDK.

## Android application

The Gradle project lives in `android/`.

```bash
cd android
./gradlew assembleDebug     # APK: app/build/outputs/apk/debug/
./gradlew assembleRelease   # APK: app/build/outputs/apk/release/
./gradlew testDebugUnitTest # JVM unit tests
```

Requirements if building locally: JDK 21 and an Android SDK. The Gradle wrapper
downloads the correct Gradle version.

### Release signing

- Debug builds are signed with the standard debug keystore and need no secrets.
- Release builds use the debug keystore unless production signing secrets are
  provided:
  - `RELEASE_KEYSTORE_BASE64` (base64-encoded keystore, GitHub secret)
  - `RELEASE_KEYSTORE_PASSWORD`
  - `RELEASE_KEY_ALIAS`
  - `RELEASE_KEY_PASSWORD`

Keystores are never committed.

## Rust core

```bash
cargo fmt --all -- --check
cargo clippy --workspace --all-targets --all-features -- -Dwarnings
cargo test --workspace
```

## CI workflows

| Workflow | Trigger | Purpose |
| --- | --- | --- |
| `android-ci.yml` | push/PR to `main`/`develop` | Build debug APK, run tests, upload artifact |
| `android-release.yml` | tag `v*.*.*` | Build release APK, checksum, publish GitHub Release |
| `rust-tests.yml` | push/PR | Rust format, clippy, tests, docs |
| `dependency-audit.yml` | push/PR/weekly | RustSec advisory audit |
