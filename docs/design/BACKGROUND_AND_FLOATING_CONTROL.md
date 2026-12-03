# VEYRA Studio — Background streaming & floating live control

> **Status:** architecture baseline, implemented incrementally
> **Goal:** keep the live running while the user leaves VEYRA Studio, and expose a
> movable floating control (a "pocket production desk").

## 1. Why this is architectural, not an add-on

The original boilerplate stopped the stream in `Activity.onPause` through
`StreamerLifeCycleObserver`. Background streaming therefore requires three
changes made together:

1. **Session ownership** — the `SingleStreamer` must live at application scope.
   It is owned by `StreamSession`, created once by `VeyraApplication`.
2. **Foreground service** — `StreamingService` keeps the process alive with a
   `camera|microphone` foreground service and a persistent notification whose
   action can stop the live.
3. **UI as a client** — the Activity and ViewModel only configure/observe the
   session. Leaving the Activity must not stop or release the streamer.

The floating control is a `WindowManager` overlay hosted by the same foreground
service, so it shares the process and the session; opening, moving or resizing
it never touches the audio/video pipeline.

## 2. Components

| Component | Responsibility |
| --- | --- |
| `VeyraApplication` | Creates the process-wide `StreamSession`. |
| `StreamSession` | Owns `SingleStreamer`; start/stop/mute commands on an app scope. |
| `StreamingService` | Foreground service (`camera|microphone`), persistent notification, stop action, overlay host. |
| `MainViewModel` | Configures sources/encoders and exposes state to the studio UI. |
| `MainActivity` | Starts/stops the service with GO LIVE; real mute controls; overlay permission entry. |
| `FloatingControlSettings` | Persisted enable/alpha/size/shape/position. |
| `FloatingControlView` | Draggable, resizable, collapsible overlay with LIVE controls. |

## 3. Lifecycle

```
GO LIVE
  └─ MainActivity starts StreamingService (foreground immediately)
  └─ ViewModel starts the stream on the session streamer
  └─ StreamingService optionally attaches the floating control
Home / other app / screen off
  └─ Activity stops; session + service keep streaming
Stop (notification, overlay, or studio)
  └─ StreamSession.stop() → isStreamingFlow = false
  └─ StreamingService stops foreground and removes the overlay
```

`StreamingService` observes `streamer.isStreamingFlow`: once it has been live,
the first `false` shuts the service down. This makes every stop path converge.

## 4. Permissions

| Permission | Why |
| --- | --- |
| `FOREGROUND_SERVICE` | Host the live session. |
| `FOREGROUND_SERVICE_CAMERA` | Camera use from a foreground service (Android 14+). |
| `FOREGROUND_SERVICE_MICROPHONE` | Microphone use from a foreground service (Android 14+). |
| `POST_NOTIFICATIONS` | Visible persistent notification (Android 13+). |
| `SYSTEM_ALERT_WINDOW` | Floating control overlay (special access, user-granted). |

Overlay access is requested with `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`.
If it is denied the studio still streams; the floating control is simply not
shown. This is the documented fallback for devices/OEMs that block overlays.

## 5. Floating control

- Shapes: circle, rounded rectangle, compact bar, collapsed bubble.
- Draggable anywhere; position persisted.
- Alpha and size adjustable from settings; applied live.
- Controls: stop live, microphone mute, live duration, open VEYRA Studio.
- Metrics (FPS, bitrate, dropped frames) are shown **only** when the engine
  exposes real values; no fabricated numbers.
- "Pause" is not offered because the encoder cannot pause without breaking the
  RTMP/SRT timeline; the control offers Stop, which is technically correct.

## 6. Verification plan

- CI: compile, unit tests, resource/link validation.
- Device: background for 5+ minutes, lock/unlock, switch apps, move/resize the
  overlay, toggle mute, stop from notification and from the overlay.
- Regression: foreground streaming, reconnection error handling, settings.

Hardware behaviour (camera while backgrounded, OEM overlay policy) is only
proven on a physical device; the project records this explicitly.
