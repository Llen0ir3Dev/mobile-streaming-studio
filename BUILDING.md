# Building

## Prerequisites (for contributors)

- Rust stable toolchain (with `aarch64-linux-android` target).
- Android SDK + NDK (see workflow for exact versions).
- Android SDK Build Tools.

## Build the Android APK

The mandatory build path is GitHub Actions (see `.github/workflows/`).

Locally (development only):

```bash
rustup target add aarch64-linux-android
cargo install --locked cargo-apk2
cargo apk2 build --release -p app-core --target aarch64-linux-android --features hello_world
```

The APK is produced at `target/release/apk/`.

## GitHub Actions

- `.github/workflows/android-ci.yml` — on push/PR to `main`/`develop`: format,
  clippy, tests, APK build, artifact upload.
- `.github/workflows/android-release.yml` — on `v*.*.*` tag: full checks, release
  APK build, checksum, publish to GitHub Releases.

## Signing

Debug builds run without private signing credentials. Production signing uses
GitHub Actions secrets (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD`). Keystores are never committed.
