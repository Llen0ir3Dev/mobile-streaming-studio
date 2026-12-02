# Known Limitations

- **Stream URL:** the default server URL currently comes from the app's
  `StorageRepository`; a persistent settings UI is in progress.
- **Single output:** one output stream at a time (`SingleStreamer`). Local
  recording and simultaneous multi-destination output are not implemented yet.
- **No scene system yet:** the camera is the only visual source.
- **No audio mixer yet:** microphone only, fixed configuration.
- **Internal audio capture:** not implemented (Android restrictions apply).
- **Replay buffer / widgets / OBS WebSocket:** not implemented (Phase 6).
- **Signing:** release builds fall back to the debug keystore when production
  signing secrets are not configured.
- **Hardware validation:** streaming has not been validated on physical hardware
  by the project maintainers yet; validate on your device before relying on it.
