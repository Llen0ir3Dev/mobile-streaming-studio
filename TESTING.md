# Testing

## Automated

- Android JVM unit tests: `cd android && ./gradlew testDebugUnitTest`.
- Android APK build verification: `android-ci.yml` builds `assembleDebug` and
  uploads the APK artifact.
- Rust: `cargo fmt --all -- --check`, `cargo clippy -Dwarnings`,
  `cargo test --workspace`.
- Dependency security audit: `dependency-audit.yml` (RustSec).

## Hardware validation

Real camera/microphone/streaming validation requires a physical device and a
real RTMP/SRT endpoint. Mock and JVM tests do not prove hardware behavior.

### Manual checklist (first run)

1. Install the CI debug APK on an Android 24+ arm64 device.
2. Grant camera and microphone permissions.
3. Verify live camera preview and rotation behavior.
4. Configure an RTMP endpoint and verify connection, video and audio.
5. Stop the stream and verify clean teardown.
6. Background the app during streaming and record observed behavior.
