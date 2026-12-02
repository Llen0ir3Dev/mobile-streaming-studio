# Testing

## Automated

- Rust unit and integration tests: `cargo test --workspace`.
- Rust linting/formatting: `cargo fmt --all -- --check`, `cargo clippy -Dwarnings`.
- Android APK build verification in CI.

## Hardware validation

Real camera/microphone/streaming validation requires physical devices. Until
then, unit tests use mock sources. Physical-device checklists live in the issue
tracker under hardware validation milestones.
