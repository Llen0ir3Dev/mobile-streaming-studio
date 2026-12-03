# QA Audit — Background streaming & floating live control

> **Audit date:** 2026-12-03
> **Baseline commit:** `c25a754` (studio shell) + current uncommitted working tree
> **Scope:** application-scoped `StreamSession`, `StreamingService`, floating-control
> overlay, manifest/permission wiring, and the studio integration contract.
> **Method:** static review only. Local Gradle is unavailable; this audit did not
> compile the app and did not run on a device or emulator.
> **Edit rule:** this file is the only file changed by QA.

## 0. What was reviewed and how to read this report

Reviewed:

- `android/app/src/main/java/dev/lenoir/nexus/VeyraApplication.kt`
- `android/app/src/main/java/dev/lenoir/nexus/stream/StreamSession.kt`
- `android/app/src/main/java/dev/lenoir/nexus/stream/StreamingService.kt`
- `android/app/src/main/java/dev/lenoir/nexus/overlay/FloatingControlManager.kt`
- `android/app/src/main/java/dev/lenoir/nexus/overlay/FloatingControlView.kt`
- `android/app/src/main/java/dev/lenoir/nexus/overlay/FloatingControlSettings.kt`
- `android/app/src/main/java/dev/lenoir/nexus/MainViewModel.kt`
- `android/app/src/main/java/dev/lenoir/nexus/MainViewModelFactory.kt`
- `android/app/src/main/AndroidManifest.xml`
- `android/app/src/main/res/values/strings.xml`
- `android/app/src/main/java/dev/lenoir/nexus/SettingsActivity.kt` (in-flight, read-only)
- `android/app/src/main/res/layout/activity_settings.xml` (in-flight, read-only)
- `docs/design/BACKGROUND_AND_FLOATING_CONTROL.md`
- `docs/design/FLOATING_CONTROL_UX.md`
- `.github/workflows/android-ci.yml`, `android/app/build.gradle.kts`, `android/gradle/libs.versions.toml`

`MainActivity.kt`, `activity_main.xml`, `SettingsActivity.kt`, `activity_settings.xml`
and `strings.xml` were being edited by other agents during this audit. Findings that
depend on those files are called **in-flight** and must be re-checked against the
final merge. Everything else is judged against the current working tree.

| Label | Meaning |
| --- | --- |
| **VERIFIED (static)** | Proven by reading exact code/resource/manifest content or a named upstream API source. No device needed. |
| **ASSUMED** | Plausible runtime behaviour that cannot be proven with the available static evidence (e.g. exact Android/OEM behaviour, exact StreamPack concurrency semantics). |
| **HARDWARE-UNTESTABLE** | Only observable on a physical device/emulator with real camera/mic, overlay, notification and network conditions. |

Severity is ordered: **P0 build blocker → P1 live-session breaker → P2 major UX/correctness → P3 minor/cleanup**.

---

## 1. Executive summary

The core ownership migration is directionally correct:

- `VeyraApplication` owns one lazy `StreamSession` (`VeyraApplication.kt:10`).
- `MainViewModel` is now a client of `StreamSession`; it has **no** `onCleared()`
  release (`MainViewModel.kt:1-146`).
- `MainActivity` no longer registers `StreamerLifeCycleObserver`; the observer
  class was removed from the imports and replaced with an explicit comment
  (`MainActivity.kt:111-113`).
- `StreamingService` is declared with `camera|microphone` FGS type and the
  required manifest permissions (`AndroidManifest.xml:20-25,56-60`).

That removes the original “stop on pause / release in `onCleared`” defects.
**However, the working tree cannot currently build**, and the live/stop path has a
real start/stop race. The overlay also diverges from the design spec in several
concrete, testable ways.

### Top risks (do these first)

1. **P0 — compile blocker:** `StreamSession` calls `setMuted()` on StreamPack
   inputs, but StreamPack 3.2.1 exposes mute as a `var isMuted` property. The
   project will not compile until this is corrected.
2. **P1 — live-session race:** `StreamSession.stop()` clears `_isConnecting`
   asynchronously; a quick GO LIVE while the first start is still in progress can
   start a second transport, and `stopRequested` can be reset before the first
   start observes it.
3. **P1 — service start without a permission guarantee:** the service calls
   `startForeground()` with camera/microphone types unconditionally. On Android
   14+ a missing/revoked capture permission can throw from `startForeground`; the
   API-level guard for the FGS type is also too low (API 30 instead of API 34).
4. **P1 — notification is a documented stop path but can be invisible:** when
   `POST_NOTIFICATIONS` is denied, `updateNotification()` returns early; the
   drawer stop action is not available. The studio still works, but the
   documented background stop path is missing.
5. **P2 — overlay defaults/spec drift:** overlays are enabled by default, alpha/
   scale ranges and sizes differ from the UX spec; drag position can be lost on
   resize/collapse; safe insets are not applied; some controls are below 48 dp
   and `ERROR`/`RECONNECTING`/`STOPPING` states are never rendered.
6. **P2 — GO LIVE is touch-only:** the `view.isPressed` guard in the
   `OnCheckedChangeListener` prevents TalkBack/keyboard/switch-access activation
   of the live toggle.

> **Merge-state note:** while this audit was running, the in-flight owners added
> the previously missing `notification_*`/`floating_control_*` strings and the
> microphone switch IDs in `activity_main.xml`. They now resolve in the working
> tree and are **no longer counted as open build blockers**, but they must stay
> resolved on the final merge commit. See §2 “Resolved during audit”.

---

## 2. Findings in severity order

### P0 — build blockers

#### F-01 — `setMuted()` does not exist on StreamPack audio/video inputs → Kotlin compile error

- **Evidence (project):** `android/app/src/main/java/dev/lenoir/nexus/stream/StreamSession.kt:126`
  and `:137` call `streamer.audioInput.setMuted(muted)` and
  `streamer.videoInput.setMuted(muted)`.
- **Evidence (dependency):** project pins StreamPack `3.2.1`
  (`android/gradle/libs.versions.toml:12`). In the resolved StreamPack source,
  `IAudioInput` exposes `var isMuted: Boolean`
  (`/tmp/opencode/sp/s-core/io/github/thibaultbee/streampack/core/pipelines/inputs/AudioInput.kt:72-76`)
  and `IVideoInput` exposes `var isMuted: Boolean`
  (`.../pipelines/inputs/VideoInput.kt:73-77`). A repository-wide search of the
  StreamPack source for `fun setMuted`/`setMuted(` returned **no matches**.
- **Impact:** `./gradlew assembleDebug` fails with unresolved references. Mute,
  camera mute, notification mic action and overlay mic action are all blocked.
- **Fix contract:** set the property, e.g. `streamer.audioInput.isMuted = muted`
  and `streamer.videoInput.isMuted = muted`, then update `_micMuted`/`_cameraMuted`
  only after the assignment (it is not suspend). Add a unit-testable wrapper so
  the session state machine can be tested without Android media.
- **Status:** **VERIFIED (static) build break.** The exact fix is a code change
  owned by the Android developer; QA must not edit it.

#### F-02 — missing string resources referenced by `StreamingService` and the new settings UI

- **Evidence (service):** `StreamingService.kt` references:
  - `notification_unmute_microphone` at `:256`
  - `notification_mute_microphone` at `:258`
  - `notification_live_text` at `:261`
  - `notification_connecting_text` at `:262`
  - `notification_idle_text` at `:263`
  - `notification_live_title` at `:268`
  - `notification_stop_live` at `:278`
  - `notification_channel_name` at `:287`
  - `notification_channel_description` at `:290`
- **Evidence (settings):** `SettingsActivity.kt` references new
  `floating_control_*` resources, including `:116`, `:153`, `:155`, `:159`,
  `:162`, `:164`, `:178`, `:205-211`, and `:273-276`; the settings layout also
  uses `floating_control_*` labels. None of these names exist in the current
  `android/app/src/main/res/values/strings.xml` (65 lines, no `notification_` or
  `floating_control_` entries; verified by grep at audit time).
- **Impact:** aapt fails to generate `R.string.notification_*` /
  `R.string.floating_control_*`; `assembleDebug` fails. This is **in-flight**:
  the strings owner is editing `strings.xml`, so the failure may disappear
  before merge, but the current tree is red.
- **Verification:** CI must be green on the final commit; grep must show every
  referenced ID in `strings.xml`. Do not rely on a local IDE cache.
- **Status:** **VERIFIED (static) build break at snapshot.** Re-check on merge.

#### F-03 — in-flight layout/activity ID contract is broken

- **Evidence:** `MainActivity.kt:163-164` observes and assigns
  `binding.sourceMicrophoneSwitch` and `binding.microphoneMuteSwitch`;
  `:245-258` registers listeners for both. The current
  `activity_main.xml` only contains `previewVisibilitySwitch` (`:348`); there is
  no `sourceMicrophoneSwitch`/`microphoneMuteSwitch` ID.
- **Impact:** generated `ActivityMainBinding` will not have those fields →
  unresolved reference / compile failure. This is **in-flight** because the lead
  is editing `activity_main.xml`; it must be added, or the activity references
  removed, before merge.
- **Status:** **VERIFIED (static) at snapshot; in-flight contract.** Add to the
  merge checklist.

#### F-04 — `hasStreamTarget()` was added to the ViewModel; verify it is final

- **Evidence:** `MainViewModel.kt:140-141` now exposes
  `suspend fun hasStreamTarget(): Boolean`; `MainActivity.kt:104` calls it inside
  `lifecycleScope.launch`. No compile defect is visible now.
- **QA note:** this is listed because the same code path is in-flight. Confirm the
  final `MainActivity` does not call a removed/renamed method. If the URL is
  blank the button is unchecked and a toast is shown — see F-09 for the
  orphan-service edge case.

### P1 — live-session breakers

#### F-05 — start/stop race can double-start the streamer or leave it running

- **Evidence:**
  - `StreamSession.start()` guards on `url.isBlank() || isStreaming || _isConnecting`
    (`StreamSession.kt:85-90`), then launches on `Dispatchers.Default`.
  - `StreamSession.stop()` sets `stopRequested = true` (`:107-108`), launches a
    coroutine that only calls `stopStream()` when `isStreamingFlow.value` is
    already true, then sets `_isConnecting.value = false` (`:109-118`).
  - A second `start()` can therefore observe `_isConnecting == false` while the
    first `startStream()` coroutine is still inside the transport handshake. It
    also sets `stopRequested = false` (`:88`), so the first in-flight start will
    no longer stop itself at `:95-97`.
- **Impact:** rapid “GO LIVE → Stop → GO LIVE” (or notification stop followed by a
  quick studio start) can call `startStream()` twice, corrupt the streamer state,
  duplicate camera/mic sessions, or leave an unowned live running. StreamPack may
  also throw when `startStream()` is called while already starting.
- **Status:** race is **VERIFIED (static)**; the exact StreamPack failure mode is
  **ASSUMED** and **HARDWARE-UNTESTABLE** without a transport fixture.
- **Required fix/verification:** serialize start/stop on a single app-scope
  `Mutex`/actor; keep `_isConnecting = true` until the start coroutine finishes;
  do not reset `stopRequested` until the previous start has completed. Add a
  deterministic unit test for the state machine (no Android camera needed).

#### F-06 — foreground service starts with camera/microphone type without a permission/type guarantee

- **Evidence:**
  - `StreamingService.onCreate()` calls `startForegroundCompat()` unconditionally
    (`StreamingService.kt:56-61`); `onStartCommand()` does it again (`:63-74`).
  - `startForegroundCompat()` requests
    `FOREGROUND_SERVICE_TYPE_CAMERA | FOREGROUND_SERVICE_TYPE_MICROPHONE` whenever
    `SDK_INT >= R` (API 30) (`:188-200`). `ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA`
    and `..._MICROPHONE` are API 34 concepts; the guard should be API 34+, not R.
  - `StreamingService.start()` is called before the transport
    (`MainActivity.kt:178-181`).
- **Impact:** on Android 14+ `startForeground()` with camera/microphone types can
  throw `SecurityException` if `CAMERA` / `RECORD_AUDIO` is missing/revoked, and a
  service start can throw `ForegroundServiceStartNotAllowedException` if invoked
  while the app is not allowed to start an FGS. The API 30–33 path passes type
  bits the platform may reject; that specific platform behaviour is **ASSUMED**
  until tested on API 30–33.
- **Required fix/verification:** gate `camera|microphone` types behind API 34;
  verify all capture permissions immediately before `startForeground`; catch the
  FGS exception and fall back to a normal start/error path; consider
  `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_NONE` on older
  APIs. Run `lintDebug` (NewApi/MissingPermission) in CI.
- **Status:** **VERIFIED (static) unconditional start + wrong guard**;
  platform exception specifics **ASSUMED/HARDWARE-UNTESTABLE**.

#### F-07 — `POST_NOTIFICATIONS` denial removes a documented stop path

- **Evidence:** `StreamingService.updateNotification()` returns early when
  `POST_NOTIFICATIONS` is not granted (`StreamingService.kt:216-227`).
  `MainActivity` asks for notification permission only from
  `onPermissionsGranted()` → `requestNotificationPermissionIfNeeded()`
  (`MainActivity.kt:293-300`), and the launcher intentionally does nothing on
  denial (`:75-79`). The service keeps running as an FGS.
- **Impact:** on Android 13+ a user who denies notifications still has a live
  stream but no drawer notification/Stop action. The design lists the
  notification as a stop path (`docs/design/BACKGROUND_AND_FLOATING_CONTROL.md:31,46-48`).
  The user can still stop from Studio or the overlay, but the “background stop”
  guarantee is not met.
- **Verification:** device test D5/D20. If notifications are denied, the app
  should surface a non-blocking explanation and ensure the overlay/studio stop
  paths are reachable; optionally use the FGS task-manager entry (platform-owned,
  not an app UI guarantee).
- **Status:** **VERIFIED (static) early return**; actual drawer/task-manager
  visibility is **HARDWARE-UNTESTABLE**.

#### F-08 — service can remain foreground/idle when `session.start()` is a no-op

- **Evidence:** `MainActivity.beginStream()` starts the service **before**
  asking the session to start (`MainActivity.kt:178-181`). `StreamSession.start()`
  returns silently for a blank URL, an already-streaming streamer, or a
  concurrent connecting attempt (`StreamSession.kt:85-90`). The service only
  stops itself when it has seen `connecting` or `live`
  (`StreamingService.kt:96-103,106-119`).
- **Impact:** a race where the URL becomes blank between the `hasStreamTarget()`
  check and `start()`, or a double-tap/duplicate call, can leave an FGS with an
  “idle” notification indefinitely. That is a privacy/battery/UX defect and can
  confuse the user into thinking the live is still up.
- **Required fix/verification:** make GO LIVE a single command owned by the
  session/service (service should start only when the session acknowledges
  `connecting` or `live`), or add an explicit idle timeout/stop when start is a
  no-op. Device test rapid taps and settings-cleared URL.
- **Status:** **VERIFIED (static) control-flow risk; runtime occurrence ASSUMED.**

#### F-09 — notification `ACTION_STOP` relies on a later flow emission, not a direct stop

- **Evidence:** `onStartCommand(ACTION_STOP)` calls `session.stop()`
  (`StreamingService.kt:63-68`); it does not call `stopSelf()` directly. The
  service only stops when `isConnectingFlow` goes false while not streaming
  (`:96-103`) or when `isStreamingFlow` goes false (`:106-119`), or on
  `lastErrorFlow` while not streaming (`:122-129`).
- **Impact:** if `stopStream()` throws, the session records an error but the
  service may stay foreground/live-looking. If the streamer is stuck in a
  transport call, the notification can remain indefinitely. The UI has no
  “STOPPING” state, so the user sees no progress.
- **Status:** **VERIFIED (static) indirect-stop design; failure mode ASSUMED.**
  Device test D5/D17.

### P2 — major UX/correctness

#### F-10 — overlay defaults and sizing diverge from the UX spec

- **Evidence:**
  - `FloatingControlSettings.enabled` defaults to `true`
    (`overlay/FloatingControlSettings.kt:20`). The UX spec says the setting is
    Off until the user enables it (`docs/design/FLOATING_CONTROL_UX.md:360`).
  - Alpha default is `0.92f` with range `0.3..1.0`
    (`FloatingControlSettings.kt:21,33-34`); the spec default is 88% and the
    range is 40–100% (`FLOATING_CONTROL_UX.md:240-246`).
  - Scale range is `0.9..1.5` (`FloatingControlSettings.kt:35-36`); the spec
    range is 85–125% (`FLOATING_CONTROL_UX.md:256-259`).
  - Sizes: `FloatingControlManager.sizeFor()` uses 208 dp circle, 300×72 dp
    compact, 240×140 dp rectangle (`FloatingControlManager.kt:159-167`); the
    spec uses 72 dp circle, 392×56 dp compact, 292×72 dp rectangle
    (`FLOATING_CONTROL_UX.md:263-267`).
- **Impact:** the overlay can appear without explicit opt-in (privacy/UX), and
  its footprint/transparency do not match the reviewed design. The settings
  screen reads the same repository, so any user-visible range/value is
  inconsistent with the spec.
- **Status:** **VERIFIED (static) mismatch.** Align constants or update the spec
  deliberately; do not leave both as “truth”.

#### F-11 — overlay position is lost after resize/collapse/expand

- **Evidence:** `FloatingControlManager` loads `settings` once (`:39`) and keeps
  it in memory. `onMoveFinished()` persists only x/y via
  `savePosition(layoutParams.x, layoutParams.y)` (`:212-215`) but does **not**
  update the in-memory `settings`. Later `onResizeBy()` (`:217-232`),
  `onExpand()` (`:236-243`) and `onCollapse()` (`:245-252`) call
  `settingsRepository.save(settings)`, which writes the stale `x`/`y` back over
  the position just saved.
- **Impact:** a user who drags the overlay and then resizes or collapses it can
  see the saved position reset after the next service/overlay start. The position
  memory requirement in `FLOATING_CONTROL_UX.md:273-279` is not met.
- **Status:** **VERIFIED (static) state bug.**
- **Fix contract:** update `settings = settings.copy(x = ..., y = ...)` on move
  finished, or save position and other fields through one `update {}` operation.

#### F-12 — overlay ignores system insets/cutouts and safe margins

- **Evidence:** `FloatingControlManager.createLayoutParams()` uses raw
  `displayMetrics.widthPixels/heightPixels` (`:110-116`) and clamps only to
  `0..screen-width/height` (`:133-136`, `:271-276`). There is no
  `WindowInsets`, `displayCutout`, status-bar or gesture-navigation handling.
- **Impact:** on notched devices, edge-to-edge Android 15+ and gesture navigation,
  the overlay can sit under the status bar, camera cutout or home gesture strip —
  the exact failure the spec forbids (`FLOATING_CONTROL_UX.md:220-232`).
- **Status:** **VERIFIED (static) absence of insets logic;** actual clipping is
  **HARDWARE-UNTESTABLE**.

#### F-13 — overlay controls below 48 dp and several required states missing

- **Evidence:**
  - Collapse button is 36×36 dp (`overlay/FloatingControlView.kt:120`).
  - Resize handle is 20×20 dp (`:141`), below the 48 dp minimum in the spec
    (`FLOATING_CONTROL_UX.md:30,206`).
  - `setLive()` only renders `LIVE`/`OFFLINE` (`:184-190`), `setConnecting()`
    only renders `LINKING` (`:192-198`), and there are no
    `ERROR`/`RECONNECTING`/`STOPPING` states anywhere in the view. The spec
    defines all of them (`FLOATING_CONTROL_UX.md:180-190`).
  - Labels/content descriptions are hardcoded English strings
    (`FloatingControlView.kt:69,83,86-90,98,185,194,201`) rather than resources,
    so they cannot be localized and drift from TalkBack requirements
    (`FLOATING_CONTROL_UX.md:394-407`).
  - `applySettings()` sets `bubbleView.text = if (compact) "LIVE" else "LIVE"`
    (`:174`) — both branches are identical (dead code).
  - `setCollapsed(false)` always makes the resize handle visible (`:181`),
    ignoring compact shapes; `applySettings()` later corrects it, but the
    intermediate state is inconsistent.
- **Impact:** accessibility hit-target violation; overlay cannot communicate
  reconnect/error/stopping states, so users may not know the live is failing;
  localization is blocked.
- **Status:** **VERIFIED (static).**

#### F-14 — overlay error/reconnect state is not fed to the overlay

- **Evidence:** `StreamSession` deliberately discards errors while live
  (`StreamSession.kt:70-78`: it only stores `_lastError` when
  `!isStreamingFlow.value`). `FloatingControlManager` observes only
  `isStreamingFlow`, `isConnectingFlow`, `micMutedFlow` and duration
  (`FloatingControlManager.kt:170-199`); it never observes `lastErrorFlow` or
  `throwableFlow`.
- **Impact:** transport errors during live are invisible in the overlay; the
  overlay will continue to show `LIVE` until the flow flips to false. The
  studio still receives `throwableFlow` through `MainViewModel.throwableLiveData`
  (`MainViewModel.kt:57-59`), so the two clients disagree.
- **Status:** **VERIFIED (static) observation gap.** Device test D17.

#### F-15 — `MainViewModelFactory` hard-casts `Application` to `VeyraApplication`

- **Evidence:** `MainViewModelFactory.kt:20` does
  `val veyraApplication = application as VeyraApplication`; the factory accepts
  any `Application` (`:12`). Instrumentation tests or previews that construct the
  factory with a plain `Application` will throw `ClassCastException`.
- **Impact:** testability/future embedding risk; production manifest registers
  `VeyraApplication` (`AndroidManifest.xml:27-28`), so production launch is fine.
- **Status:** **VERIFIED (static) cast risk; production occurrence ASSUMED none.**

#### F-16 — eager session construction at application start

- **Evidence:** `VeyraApplication.onCreate()` touches `streamSession`
  (`VeyraApplication.kt:12-17`), and `StreamSession` constructs
  `SingleStreamer(applicationContext)` and reads `audioInput.isMuted` /
  `videoInput.isMuted` in field initializers (`StreamSession.kt:34,50,53`).
- **Impact:** every process start creates the streamer even if the user never
  goes live; if the library ever makes input access lazy/require a source, this
  becomes a startup crash. Current StreamPack `SingleStreamer` has audio/video
  inputs by default, so this is **ASSUMED** to be safe today, but the eager touch
  is unnecessary and should be justified (it was added “so observers are ready”;
  the service can subscribe on its own start).
- **Status:** **VERIFIED (static) eager construction; crash risk ASSUMED none for
  StreamPack 3.2.1.**

### P3 — minor/cleanup

#### F-17 — `StreamSession.release()` is never called by any lifecycle owner

- **Evidence:** `StreamSession.release()` exists (`StreamSession.kt:153-156`) but
  neither `StreamingService.onDestroy()` (`StreamingService.kt:84-92`) nor
  `VeyraApplication` calls it. The service only runs `stopForeground`, overlay
  cleanup, wake-lock release; the streamer remains allocated for the process
  lifetime.
- **Impact:** intentional app-scope ownership makes some retention expected, but
  if the process stays cached after a live ends, the camera/mic source may stay
  open or the streamer may report `isClosedFlow = false`. Verify with the camera
  privacy indicator and by starting a second app that needs the camera.
- **Status:** **VERIFIED (static) no call site;** resource-release behaviour is
  **HARDWARE-UNTESTABLE**.

#### F-18 — notification ID is a fixed literal; document the single-session assumption

- **Evidence:** `NOTIFICATION_ID = 0x5645` (`StreamingService.kt:299`) is used for
  both `startForeground` and updates (`:197,229`). PendingIntent request codes
  0/1/2 are distinct (`:234-253`).
- **Impact:** no collision with another app notification because the ID is in the
  app’s own namespace; the design is single-session, so a fixed ID is acceptable.
  If multi-destination/multi-session is added, this becomes an overwrite bug.
  The channel ID `veyra_live` (`:298,285-293`) is stable; changing it later
  creates a second channel for existing users.
- **Status:** **VERIFIED (static), no current defect; record the assumption.**

#### F-19 — notification actions use launcher/default icons (`addAction(0, ...)`)

- **Evidence:** `StreamingService.kt:277-278` passes `0` as the action icon.
- **Impact:** functional on modern Android (text labels are shown), but OEM
  renderers may show a blank/placeholder icon; the design requires clear
  controls. Low severity; use a real monochrome vector for consistency.
- **Status:** **VERIFIED (static) cosmetic risk.**

---

## 3. Architecture-risk list: app scope + foreground service + overlay

This is the “what commonly breaks” checklist, mapped to the current tree.

| Risk | Why it breaks | Current status / required test |
| --- | --- | --- |
| **Double start** | Studio, notification, overlay and service each call start/stop. Without one serialized command owner, `startStream()` runs twice or after a stop. | `StreamSession` has a guard but a stop/start race remains (F-05). Test rapid GO LIVE/Stop/GO LIVE, notification Stop then immediate studio GO LIVE. |
| **Streamer leak** | App-scope streamer outlives the Activity/service; if the service is destroyed without `stop()`, camera/mic stay open. | `release()` is never called (F-17). Check camera privacy indicator after stop, after swipe-away, after service kill. |
| **Service started without permission** | `startForeground(type=camera\|microphone)` requires capture permissions and a valid FGS start window. SecurityException / FGS-start-not-allowed crash. | Unconditional start (F-06). Test permission revoked mid-session, GO LIVE with one permission denied, service intents from background. |
| **Notification ID collision** | Reusing IDs overwrites the live notification; PendingIntent collisions deliver the wrong action. | Single fixed ID + distinct request codes are fine for a single session (F-18). Revisit for multi-session. |
| **Overlay added from wrong thread** | `WindowManager.addView/updateViewLayout/removeView` must run on the main thread; a `Default` coroutine callback crashes or silently fails. | Manager uses `Dispatchers.Main.immediate` (`FloatingControlManager.kt:36`) and view listeners are main-thread; **no current defect**. Keep this invariant if adding flows. |
| **Activity leak in overlay** | Holding an Activity context in `WindowManager` params/inflated view leaks the studio and can crash after rotation. | Manager uses `applicationContext` (`:32,74,263`); no Activity stored. **No current defect.** Verify no future `requireActivity()`/`ContextThemeWrapper` regression. |
| **Overlay permission revoked while visible** | `updateViewLayout` throws `BadTokenException`; stale view remains. | `detach()` catches `Throwable` (`:96-106`); `refresh()` rechecks `Settings.canDrawOverlays` (`:54-59`). But no periodic recheck → overlay may freeze until next refresh. Test revoke in system settings during live. |
| **Overlay added before service is foreground** | Some OEMs reject `TYPE_APPLICATION_OVERLAY` or the app is not yet allowed. | Overlay is created only after `isStreamingFlow == true` (`StreamingService.kt:106-114`), after `startForeground` in `onCreate`. Good ordering; test OEM. |
| **Service/Activity state divergence** | Activity reads session LiveData; service reads flows. After process death the new session starts idle while a notification may remain. | `START_NOT_STICKY` (`:74`) means no automatic restart; test swipe-away/process death. Document that a killed process ends the live (no resurrection). |
| **Foreground service while idle** | Starting FGS on GO LIVE but no transport success leaves a persistent idle service. | F-08. Add an idle timeout or start service only after session acknowledges. |
| **Wake lock leak / battery** | No timeout on `PARTIAL_WAKE_LOCK`; held until stop/destroy. | `acquireWakeLock()` has no timeout (`:169-179`), released on stop/destroy (`:181-186,207-213`). Test 30–60 min live + battery/thermal; verify release after notification stop. |
| **FGS type API mismatch** | Camera/microphone FGS types do not exist below API 34; wrong guard can reject/ignore types. | Guard is API 30 (`:189`), should be API 34 (F-06). `lintDebug` would flag NewApi; CI does not currently run lint. |
| **`onTaskRemoved` expectation** | Swiping the studio away is not the same as force-stop; OEMs differ. | `onTaskRemoved` only calls `super` (`:79-82`). Test on Samsung/Pixel; document that swipe-away is best-effort and force-stop ends the live. |
| **Notification channel/importance** | Recreating a channel with different importance does not change it for existing users. | Channel is `IMPORTANCE_LOW` (`:282-294`); fine for persistent status. Do not assume a later change to DEFAULT will apply to upgraded installs. |
| **Overlay setting default on** | Privacy expectation and design spec say off until enabled; code defaults true. | F-10. Change default or get explicit product sign-off; test fresh install with overlay permission pre-granted. |

---

## 4. Manual device test plan

**Environment matrix (minimum):**

- Samsung Galaxy A17 4G (reference) on Android 14 or 15, plus a Pixel/emulator on
  API 33 and API 34+ if available; if API 37 device is available, include it.
- Build: CI `assembleDebug` artifact from the merge commit (not a locally
  modified build). Use a real RTMP or SRT test endpoint; never paste the stream
  key/passphrase into bug reports.
- Network: Wi-Fi with a controllable access point (for disconnect tests) and
  cellular fallback.
- Overlay permission: test once denied and once granted. For “granted” use
  Settings → Apps → Special access → Display over other apps.

For every test record: device/API, build SHA, start/end time, grant state,
notification visibility, camera/mic privacy indicators, battery/temperature,
`adb logcat` filtered on `Veyra`, `StreamingService`, `FloatingControl`, and
whether the stream remained live on the ingest side (not just in-app UI).

### D1 — Foreground live baseline

1. Fresh install; grant camera, microphone and notifications.
2. Open Studio, configure a valid RTMP/SRT target, tap GO LIVE.
3. Wait for LIVE and 60 s of playback on the ingest.
4. Observe camera/mic privacy indicators and battery/thermal.
   **Expected:** LIVE status, running timer, real frames/audio at ingest; no
   crash; no duplicate stream; overlay appears only if enabled/permitted.

### D2 — Home / background continuation (5+ min)

1. Start live, confirm LIVE; note ingest timestamp.
2. Press Home; wait 5 minutes with the screen on.
3. Check the ingest and the notification; reopen Studio.
   **Expected:** live continues without reconnection; notification remains;
   returning to Studio shows LIVE and the same elapsed time; no second stream;
   camera indicator stays on while live (expected for capture).

### D3 — Lock screen (5+ min)

1. Start live; lock the device.
2. Wait 5 minutes; use a second device to monitor the ingest.
3. Unlock, reopen Studio; stop live.
   **Expected:** live continues with audio/video; no service crash; notification
   is visible on the lock screen as allowed; stop works after unlock.

### D4 — Switch to another app (5+ min)

1. Start live; open a browser/video app for 5+ minutes.
2. If overlay is enabled, drag it, mute/unmute mic, then open Studio from it.
   **Expected:** stable stream; overlay remains on top and interactive; Open
   returns to the existing Studio task (`singleTop`); no Activity recreation that
   stops the stream.

### D5 — Notification stop

1. Start live; pull down the notification shade.
2. Tap Stop live.
3. Observe notification, Studio status, overlay, ingest, camera indicator.
   **Expected:** stream stops once; notification/service/overlay disappear; the
   Studio toggle returns to GO LIVE; wake lock released; camera released.

### D6 — Studio stop

1. Start live; tap the ON AIR toggle in Studio.
2. Immediately tap GO LIVE again after it returns to READY.
   **Expected:** stop is clean; a new start creates exactly one new session; no
   duplicate service or overlay; no orphan notification.

### D7 — Overlay stop / mic / open

1. Start live with overlay permission granted and enabled.
2. Tap MIC OFF, then MIC ON; monitor audio at ingest.
3. Tap APP; confirm Studio opens without stopping the live.
4. Return to the overlay and tap STOP.
   **Expected:** mute affects only audio (video continues); APP does not change
   stream state; STOP converges with D5/D6 (single stop). TalkBack announces the
   changed mic state.

### D8 — Microphone mute from Studio and overlay

1. Start live; toggle Studio mic OFF; speak; toggle ON; speak.
2. Repeat from the overlay; then rotate/background between toggles.
   **Expected:** no audio while muted, audio resumes after unmute; UI state is
   consistent between Studio and overlay; no transport reconnection on mute.

### D9 — Camera mute

1. Start live; toggle the camera/preview switch OFF.
2. Confirm the ingest receives black frames (or the documented equivalent) while
   audio continues; toggle ON.
   **Expected:** no stream stop/reconnect; audio uninterrupted; Studio/overlay
   state agrees. Record whether “camera mute” means black frames, source stop, or
   preview-only; the code claims frames are dropped (`StreamSession.kt:132-139`).

### D10 — Overlay drag

1. Start live; drag the overlay by its background/header to all four edges and
   over a notch/gesture area.
2. Release; stop and restart the live; reopen the overlay.
   **Expected:** overlay follows the finger after the touch slop; never leaves
   the reachable area; position persists; controls remain tappable after drag;
   drag does not trigger an accidental stop/mute.

### D11 — Overlay resize

1. Start live; drag the bottom-right handle smaller and larger through the
   allowed range.
2. At both extremes, tap every control; then stop/restart and inspect size.
   **Expected:** min/max clamp; controls stay ≥ 48 dp hit area; text does not
   clip; position remains in bounds; size persists; resize never stops the
   stream.

### D12 — Overlay collapse/expand and position persistence

1. Start live; collapse to the bubble; tap to expand; collapse again.
2. Drag the bubble; force-stop and relaunch (or restart the live); check the
   restored position and shape.
   **Expected:** collapse/expand preserves the live and the last expanded shape;
   bubble tap expands; position is not reset after resize/collapse (this is
   currently expected to fail per F-11); after force-stop the live is ended and
   the next live starts from persisted UI settings only.

### D13 — Overlay permission denied

1. Fresh install or revoke “Display over other apps”; do not grant it.
2. Go live; background the app; open Settings and the Studio.
   **Expected:** GO LIVE works; no overlay; no crash; no repeated permission
   dialog loop; notification/studio stop still work. Settings shows Denied and a
   grant CTA (in-flight settings UI).

### D14 — Overlay permission revoked while live

1. Start live with overlay visible.
2. Revoke overlay permission in system settings while the live continues.
3. Return to Studio and/or wait for an overlay refresh.
   **Expected:** no crash; overlay is removed/hidden; live continues; stopping
   still works. Check logcat for caught `BadTokenException`/`SecurityException`,
   not an uncaught crash.

### D15 — Settings persistence

1. Save RTMP URL + stream key; go live; stop; force-stop the app.
2. Relaunch; verify the target is masked to host only in the status bar and the
   saved URL/key are used on the next start.
3. Repeat with SRT stream ID/passphrase; change overlay shape/size/alpha/enabled;
   force-stop; relaunch.
   **Expected:** settings survive process death; secrets never appear in the
   status bar/overlay; changing settings during a live does not interrupt the
   current stream; overlay refresh applies to the next/current overlay as
   designed. **Known risk:** `StorageRepository` instances do not observe each
   other (see §5, “settings staleness”); verify the Studio uses the newly saved
   target without requiring an app restart.

### D16 — Rotation

1. Start live in landscape; rotate the device 180° (and try portrait).
2. Repeat while CONNECTING (before LIVE), and while STOPPING.
3. Open Settings (portrait-friendly) and rotate there.
   **Expected:** while live, orientation is locked and the stream is not
   recreated; while connecting, rotation does not double-start or lose the
   service; the Studio toggle/state restores after any required recreation;
   Settings retains entered text and protocol selection.

### D17 — Reconnect/error

1. Start live; disable Wi-Fi/put the ingest offline; wait for the error and
   recovery window; watch Studio and overlay.
2. Restore the network; if auto-reconnect is not implemented, tap GO LIVE again.
3. Repeat with an invalid URL/port and with a revoked permission.
   **Expected:** an error is surfaced (toast/notification/overlay state), the
   service does not spin forever, the camera is released on a terminal failure,
   and a manual retry establishes one stream. There must be no crash from
   `startStream`/`stopStream` after a failed attempt.

### D18 — Battery/thermal sanity

1. Start live with overlay enabled; record battery %, device temperature and
   `dumpsys power` wake-lock state at t=0.
2. Run 30–60 minutes backgrounded with screen off; monitor the ingest.
3. Stop; record battery/temperature and verify the wake lock is gone.
   **Expected:** no unexpected battery drain beyond capture/encode/network; no
   thermal shutdown; the partial wake lock is held only while live and released
   on stop/destroy; OEM battery saver does not silently kill the FGS (document
   any OEM exemption requirement).

### D19 — Swipe away / process death / force-stop

1. Start live; swipe Studio from recents; check ingest/service.
2. Then force-stop the app from system settings; check ingest/service/camera.
3. Relaunch and inspect state.
   **Expected:** swipe-away should not stop the live on stock Android
   (`stopWithTask=false`, `onTaskRemoved` no-op); force-stop is allowed to end the
   live and must not leave an orphan notification; relaunch starts idle. Record
   any OEM difference.

### D20 — Notification permission denied

1. Revoke notifications (or deny at first prompt); start live; background.
2. Try to stop from the notification shade, then from Studio/overlay.
   **Expected:** the live still runs; the drawer stop action is absent (document
   this limitation); Studio/overlay stop work; no crash from
   `startForeground`/`updateNotification`; the app explains the limitation
   without blocking GO LIVE.

### D21 — Concurrent camera/mic use

1. Start live; open another camera app or a voice recorder.
2. Return to VEYRA, stop, then start the other app’s camera.
   **Expected:** Android’s camera/mic arbitration is visible (one app loses
   access); VEYRA must surface the error and release resources on stop. This is
   the practical test for F-17’s leak risk.

---

## 5. CI verification checklist

### What CI can prove (current workflow)

`.github/workflows/android-ci.yml` runs on push/PR to `main`/`develop`:

1. JDK 21 and Android SDK license acceptance.
2. `./gradlew --no-daemon assembleDebug` (lines 34–35).
3. `./gradlew --no-daemon testDebugUnitTest` (lines 37–38).
4. APK presence and artifact upload (lines 40–51).

CI **can** catch:

- F-01 (`setMuted` unresolved reference) — Kotlin compilation.
- F-02/F-03 (missing `R.string`/`R.id` resources) — resource linking and
  generated binding compilation.
- Manifest merge errors for the new service/permissions.
- Unit-test regressions in `StreamSettingsTest` and any new pure-Kotlin session
  tests.
- Basic APK packaging (service class present, resources packaged).

CI **cannot** prove:

- Background camera/mic capture, lock-screen continuation, or OEM service kills.
- Android 14+ FGS permission/type enforcement and `ForegroundServiceStartNotAllowedException`.
- Notification visibility/actions with `POST_NOTIFICATIONS` denied.
- `WindowManager` overlay attach/drag/resize/collapse, insets, cutouts, OEM
  overlay policy, permission revocation.
- Start/stop races, camera arbitration, thermal/battery behaviour, network
  reconnection.
- Real RTMP/SRT ingest correctness (the unit tests only build URL strings).

### CI additions recommended before calling this feature “verified”

- Add `./gradlew --no-daemon lintDebug` (or `lintVitalRelease`) to the Android CI
  job. It will flag NewApi for the API-30 FGS type guard, missing permissions and
  unused/missing resources.
- Add a pure-JVM session state-machine test (fake streamer interface) for
  start/stop/stop-during-connect; do not depend on Android media classes.
- Add a resource-reference check: every `R.string`/`R.id` used in Kotlin/layout
  exists; fail the job on any `MISSING` result.
- Add an instrumentation/smoke job on an emulator only for service declaration
  and notification channel creation; do **not** claim background capture from an
  emulator without a real camera feed.
- Publish the APK SHA/commit with the artifact; device testers must record the
  same SHA.

### Merge gate

Do not merge until:

1. `assembleDebug` and `testDebugUnitTest` are green on the final commit.
2. `lintDebug` is green or all NewApi/MissingPermission findings are triaged.
3. The in-flight `strings.xml`, `activity_main.xml` and settings UI are complete
   and the notification/floating-control resources resolve.
4. F-05 (start/stop serialization) and F-06 (FGS permission/type guard) are
   fixed or explicitly accepted with a hardware-test owner.

---

## 6. Verified / assumed / untestable split

| Finding | Verification |
| --- | --- |
| F-01 `setMuted` unresolved | **VERIFIED (static):** StreamPack 3.2.1 source exposes `var isMuted` only. |
| F-02 missing notification/settings strings | **VERIFIED (static) at snapshot:** `strings.xml` has no matching IDs. In-flight owner may fix before merge. |
| F-03 missing microphone switch IDs | **VERIFIED (static) at snapshot:** layout only has `previewVisibilitySwitch`. In-flight. |
| F-05 start/stop race | **VERIFIED (static) code race;** exact StreamPack failure mode **ASSUMED/hardware-untestable**. |
| F-06 FGS start/permission/type guard | **VERIFIED (static) unconditional start and API-30 guard;** platform exception behaviour **ASSUMED/hardware-untestable**. |
| F-07 notification stop path when denied | **VERIFIED (static) early return;** actual shade/task-manager visibility **hardware-untestable**. |
| F-08 orphan idle FGS | **VERIFIED (static) control-flow gap;** concrete occurrence **ASSUMED** (race/settings change). |
| F-09 indirect notification stop | **VERIFIED (static) design;** failure mode **ASSUMED**. |
| F-10 overlay spec drift | **VERIFIED (static):** constants vs UX spec lines cited. |
| F-11 position lost after resize/collapse | **VERIFIED (static):** stale `settings` saved over `savePosition`. |
| F-12 no insets/safe margins | **VERIFIED (static) absence;** actual clipping **hardware-untestable**. |
| F-13 <48 dp controls / missing states / hardcoded strings | **VERIFIED (static).** |
| F-14 overlay never observes errors | **VERIFIED (static) observation gap;** live reconnect visibility **hardware-untestable**. |
| F-15 test-only `Application` cast | **VERIFIED (static) cast;** production crash **ASSUMED none**. |
| F-16 eager streamer construction | **VERIFIED (static) eager touch;** crash risk **ASSUMED none for 3.2.1**. |
| F-17 no release call site | **VERIFIED (static) no caller;** leak/resource behaviour **hardware-untestable**. |
| F-18 fixed notification ID | **VERIFIED (static), no current defect;** multi-session collision is future risk. |
| F-19 zero action icon | **VERIFIED (static) cosmetic.** |
| Background continuation/lock/app switch | **HARDWARE-UNTESTABLE locally:** requires real capture + FGS + network. |
| Overlay drag/resize/collapse/insets/OEM policy | **HARDWARE-UNTESTABLE locally.** |
| Battery/thermal/reconnect | **HARDWARE-UNTESTABLE locally.** |

### Additional integration fact: settings staleness (not a new architecture file, but relevant to D15)

`StorageRepository` keeps its own `MutableStateFlow` loaded from prefs
(`data/storage/StorageRepository.kt:20-24,26-35`) and does not register a
`SharedPreferences` listener. `MainViewModelFactory` creates one instance
(`MainViewModelFactory.kt:15`) and `SettingsActivity` creates a separate one
(`SettingsActivity.kt:38`). Saving in Settings updates only the settings
instance’s flow; the Studio ViewModel’s `urlStringFlow` / `streamTargetLiveData`
can remain stale until the Activity/ViewModel is recreated. This is **VERIFIED
(static)** and must be included in D15 (save a new URL, return to Studio, go
live, inspect the ingest target). It is not caused by the background architecture
but it directly affects “settings persistence” acceptance.

---

## 7. Report summary / handoff

**Report file:** `docs/qa/AUDIT_BACKGROUND_STREAMING.md` (this file).

**Top risks to fix before device sign-off:**

1. **P0:** `StreamSession.kt:126,137` uses a non-existent `setMuted()` API; fix
   to `isMuted` property assignment and rerun CI.
2. **P0 (in-flight):** missing `notification_*` / `floating_control_*` strings
   and microphone switch IDs; reconcile `strings.xml`, `activity_main.xml` and
   the activity/settings code.
3. **P1:** serialize `StreamSession.start/stop`; add a deterministic state-machine
   test for Stop→GO LIVE and Stop-during-connect.
4. **P1:** gate FGS camera/microphone types to API 34+, check permissions
   immediately before `startForeground`, and handle the FGS-start exception.
5. **P1/P2:** decide the notification-denied stop path; align overlay defaults/
   ranges/sizes to the UX spec; fix position persistence and safe insets; render
   ERROR/RECONNECTING/STOPPING and enforce 48 dp targets.
6. **P2:** make settings updates observable across `StorageRepository`
   instances so the Studio uses the saved target without an app restart.

**Must be validated on hardware (cannot be proven by static review or CI):**

- Background/lock/app-switch continuation for 5+ minutes with real camera/mic.
- Android 14+ FGS permission/type enforcement and notification-denied behaviour.
- Overlay attach/drag/resize/collapse, permission revocation, cutout/gesture
  insets, and OEM overlay policy.
- Start/stop race under real transport latency; error/reconnect and camera
  arbitration.
- Battery/thermal behaviour and wake-lock release after every stop path.

**No code was modified and nothing was committed or pushed.**
