# VEYRA Studio — Floating overlay & foreground continuity research

> **Status:** research recommendation, 2026-12-03  
> **Scope:** reusable open-source components/patterns for a draggable, resizable, collapsible floating control over other apps, plus foreground-service (FGS) streaming continuity.  
> **Constraint:** research only. This document does **not** change code or dependencies.

## 1. Decision

**Keep VEYRA’s existing raw `WindowManager` overlay. Do not add an overlay library dependency now.**

VEYRA already has the hard, product-specific parts in place: a session-bound overlay hosted by the same `camera|microphone` foreground service, user gestures for drag/resize/collapse, persisted settings, and stop/mute/open actions that do not own the media pipeline. The maintained third-party libraries cover useful pieces—especially edge snap, permission fallbacks, and generic drag rules—but none covers VEYRA’s full gesture set plus FGS/session semantics well enough to justify replacing working code. Several older libraries are unmaintained or target obsolete SDKs; one wants to own the FGS with `specialUse`, which conflicts with VEYRA’s declared streaming service type.

### Ranked recommendations

| Rank | Option | Verdict |
| --- | --- | --- |
| 1 | **Raw `WindowManager` / current VEYRA implementation** | **Adopt/keep.** Lowest dependency and licensing risk; already integrated with FGS and `StreamSession`. Harden the known gaps below. |
| 2 | **FloatingX** | **Pattern reference only.** Strongest maintained library, MIT, but no drop-in resize handle or VEYRA-specific collapse/session/FGS behavior; migration cost exceeds current benefit. |
| 3 | **EasyWindow** | **Do not adopt.** Maintained and Apache-2.0, useful drag-rule patterns, but no permission helper, persistence, collapse, interactive resize, or session/FGS ownership. |
| 4 | **Floating-Bubble-View** | **Reject as dependency.** Collapse/drag fit is close, but the library owns an FGS and its docs use `specialUse`; that conflicts with VEYRA’s `camera|microphone` FGS and can produce manifest/permission friction. |
| 5 | **EasyFloat / compose-floating-window / legacy bubble libraries** | **Reject as dependencies.** Unmaintained, Compose-only, or too old for `targetSdk 37`. Some remain useful as historical pattern references. |
| — | **GPL/AGPL overlay projects** | **Incompatible** with Apache-2.0 distribution unless the lead explicitly accepts the license obligation. |

## 2. VEYRA baseline

Relevant local implementation:

- `android/app/src/main/java/dev/lenoir/nexus/overlay/FloatingControlManager.kt`
  - Uses `WindowManager.addView/updateViewLayout/removeView`.
  - Uses `TYPE_APPLICATION_OVERLAY` on API 26+ with deprecated `TYPE_PHONE` fallback for older devices.
  - Uses flags `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_IN_SCREEN`.
  - Checks `Settings.canDrawOverlays(appContext)` and detaches safely when permission is unavailable.
  - Catches OEM attach/remove/move/resize failures.
- `android/app/src/main/java/dev/lenoir/nexus/overlay/FloatingControlSettings.kt`
  - Persists `enabled`, `alpha`, `scale`, `shape`, `showMic`, `showDuration`, `showOpenApp`, `collapsed`, `x`, and `y` in `SharedPreferences`.
  - Scale range is `0.9f`–`1.5f`.
- `android/app/src/main/java/dev/lenoir/nexus/overlay/FloatingControlView.kt`
  - Implements drag with `ViewConfiguration.get(context).scaledTouchSlop`.
  - Implements a corner resize handle, collapsed bubble state, and content descriptions.
- `android/app/src/main/java/dev/lenoir/nexus/stream/StreamingService.kt`
  - Starts FGS via `ServiceCompat.startForeground` with `ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ..._MICROPHONE`.
  - Hosts overlay lifecycle only while a stream session is active.
  - Persistent notification exposes stop/mute actions; wake lock prevents sleep during live capture.
- `android/app/src/main/AndroidManifest.xml`
  - Declares `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CAMERA`, `FOREGROUND_SERVICE_MICROPHONE`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, and `WAKE_LOCK`.
  - Service declares `foregroundServiceType="camera|microphone"`.

Reference docs: `docs/design/FLOATING_CONTROL_UX.md` and `docs/design/BACKGROUND_AND_FLOATING_CONTROL.md`.

Known gaps to harden in the existing implementation, none of which require a new dependency:

1. **Permission UX is incomplete.** The Java/Kotlin sources check `Settings.canDrawOverlays()` but do not appear to launch `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`. Play’s sensitive-permissions policy says special permissions such as overlay access should be requested through system settings and that denial must be respected with alternatives ([Play sensitive permissions](https://support.google.com/googleplay/android-developer/answer/16558241)).
2. **Edge snap is not implemented** despite being in the UX spec.
3. **Resize handle is smaller than the 48dp target** called for by the UX spec.
4. **Safe-area logic uses `displayMetrics`**, not current window insets; this matters more on cutout/multi-window/large-screen devices.
5. **No long-press quick menu** or current-inset-aware auto-repositioning yet.

## 3. Platform baseline and policy constraints

### 3.1 `SYSTEM_ALERT_WINDOW` + `WindowManager`

Android’s baseline is the platform `WindowManager` plus the special `SYSTEM_ALERT_WINDOW` permission. Android’s own reference says: “Very few apps should use this permission”; it requires an explicit user grant through system settings on API 23+, checked with `Settings.canDrawOverlays()` ([permission reference](https://developer.android.com/reference/android/Manifest.permission#SYSTEM_ALERT_WINDOW)).

For API 26+, the correct overlay type is `TYPE_APPLICATION_OVERLAY`, which sits above app windows and below key system surfaces such as the status bar and IME, and requires `SYSTEM_ALERT_WINDOW`; older `TYPE_PHONE`, `TYPE_SYSTEM_ALERT`, and `TYPE_TOAST` are deprecated for non-system apps ([LayoutParams reference](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_APPLICATION_OVERLAY)). VEYRA’s `minSdk 24` means the legacy fallback is unavoidable for API 24–25, but it should remain isolated and never be the primary path.

This baseline is not “free” of risk: third-party libraries still need the same permission and still face OEM restrictions. However, `WindowManager` provides the exact primitives VEYRA needs—attach, update layout, remove—without adding another lifecycle owner.

### 3.2 Android bubbles are not a substitute

- **Notification bubbles** are user-enabled, conversation-oriented, backed by `BubbleMetadata`, and are not a persistent control surface. Collapsing or dismissing a bubble can destroy the embedded activity ([notification bubbles](https://developer.android.com/develop/ui/views/notifications/bubbles)).
- **App bubbles** on Android 17 are a user-created system windowing mode for adaptive apps, not a replacement for a service-owned live-control overlay ([app bubbles](https://developer.android.com/develop/adaptive-apps/guides/support-bubbles)).
- Android 17 / API 37 also removes resizability/orientation opt-outs for large-screen apps targeting API 37 ([Android 17 release notes](https://developer.android.com/about/versions/17/blog-release)). The existing overlay should therefore be tested in multi-window and large-screen layouts regardless of library choice.

### 3.3 FGS continuity

A library cannot solve streaming continuity. Continuity comes from VEYRA’s FGS/session ownership:

- Android 14+ requires apps to declare and use an appropriate FGS type; camera and microphone types require runtime camera/microphone grants ([FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types), [guide](https://developer.android.com/guide/components/fg-service-types)).
- Play requires apps targeting Android 14+ to declare FGS types in Play Console ([Play FGS declaration](https://support.google.com/googleplay/android-developer/answer/13392821)).
- Media projection is separate: it needs user consent via `createScreenCaptureIntent()` before starting capture and cannot be treated as a reusable background token ([Android 14 media projection](https://developer.android.com/guide/topics/large-screens/media-projection)).
- On Android 15+, holding `SYSTEM_ALERT_WINDOW` does **not** by itself exempt an app from background FGS start restrictions; the exemption applies only when a visible `TYPE_APPLICATION_OVERLAY` window exists ([Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15), [background FGS restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)). VEYRA should keep the stream start user-initiated and use the notification/overlay as continuity surfaces, not as a workaround.

Play also prohibits interfering with other apps or device access outside the user’s intended use ([device/network abuse](https://support.google.com/googleplay/android-developer/answer/16559646)). The overlay must be visibly user-controlled, must not obscure unrelated UI deceptively, and must stop with the stream/session.

### 3.4 Accessibility-service abuse risk

Avoid any library path that uses `AccessibilityService` or `TYPE_ACCESSIBILITY_OVERLAY` merely to draw a floating control. Play restricts the AccessibilityService API, requires disclosure and declaration for non-accessibility tools, and treats deceptive or undeclared use as enforcement-worthy ([Play AccessibilityService policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)). EasyWindow exposes an accessibility-service constructor; VEYRA should not use it.

## 4. Candidate evaluation

Dates below are as reviewed on 2026-12-03 from the linked repositories/releases/commits.

### 4.1 Raw `WindowManager` (current VEYRA) — recommended

- **Project / URL:** Android platform APIs: [`WindowManager`](https://developer.android.com/reference/android/view/WindowManager), [`WindowManager.LayoutParams`](https://developer.android.com/reference/android/view/WindowManager.LayoutParams), [`SYSTEM_ALERT_WINDOW`](https://developer.android.com/reference/android/Manifest.permission#SYSTEM_ALERT_WINDOW).
- **License:** Platform API; no third-party dependency or new attribution.
- **Maintenance status:** Platform-supported; API 37 behavior is documented in the [Android 17 release notes](https://developer.android.com/about/versions/17/blog-release).
- **Android/API coverage:** `minSdk 24` is covered via deprecated pre-O types; API 26+ uses `TYPE_APPLICATION_OVERLAY`; API 37 requires multi-window/resizability testing.
- **Covers:** drag, resize, collapse, persistence, alpha/scale/shape settings, stop/mute/open actions, service-bound lifetime, safe detach on permission denial.
- **Does not cover automatically:** permission settings launch UX, edge snap, current-inset safe area, 48dp resize target, quick menu, OEM-specific quirks.
- **Integration cost:** Already paid. Remaining work is targeted hardening, not migration.
- **Risks:** The app must justify `SYSTEM_ALERT_WINDOW` to users and Play; overlay flags and bounds need careful testing across OEMs, foldables, multi-window, and API 24–25.
- **Verdict:** **Keep.** Best cost/risk balance.

### 4.2 FloatingX — strongest third-party option; use as pattern reference only

- **Project / URL:** [Petterpx/FloatingX](https://github.com/Petterpx/FloatingX).
- **License:** [MIT](https://github.com/Petterpx/FloatingX/blob/main/LICENSE). Permissive and acceptable for Apache-2.0 distribution with normal attribution, but still adds a third-party notice.
- **Maintenance status:** Active. Release [`3.0.0`](https://github.com/Petterpx/FloatingX/releases/tag/3.0.0) was published 2026-08-30; latest reviewed commit is [`53d22ca`](https://github.com/Petterpx/FloatingX/commit/53d22ca1e75531c5dbdf1d19971a7122c6e2b8a6) dated 2026-11-22; repository is not archived.
- **Android/API coverage:** Library `minSdk 21`; Compose module requires `minSdk 23`; repository builds against `compileSdk/targetSdk 36` ([build logic](https://github.com/Petterpx/FloatingX/blob/main/build-logic/src/main/kotlin/floatingx.library.gradle.kts), [Compose module](https://github.com/Petterpx/FloatingX/blob/main/floatingx-compose/build.gradle.kts)). VEYRA’s `minSdk 24` fits, but there is no evidence in-tree of targetSdk 37 validation.
- **Covers:** system/app/scope windows; `WindowManager` overlays; permission auto/manual/skip strategies with transparent-Activity fallback; Service installation; drag region, long-press, scroll conflict handling; edge snapping, half-hide, bounds, no-clip overflow; custom animations; position persistence by tag/orientation; black/whitelist and modal behavior; Compose support ([README](https://github.com/Petterpx/FloatingX#readme), [system host wiki](https://github.com/Petterpx/FloatingX/wiki/System-Host)).
- **Does not cover well:** VEYRA’s user-facing resize handle. The project demonstrates content-resize/anchor stability ([resize example](https://github.com/Petterpx/FloatingX/issues/187)), not a built-in corner resize affordance. Its “half-hide” is not VEYRA’s semantic collapsed bubble. It does not own `StreamSession`, FGS type, stop/mute actions, or VEYRA settings.
- **Integration cost:** Medium-to-high for an existing implementation: replace custom host, map persisted settings into FloatingX tags/config, retain VEYRA view/actions, and re-test permission flows and FGS lifetime.
- **Risks:** 3.x is a significant rewrite versus older 2.x guidance; permission Activity flows are constrained on modern Android; registry-managed window lifetime must be reconciled with service/session lifetime; targetSdk 36 only.
- **Verdict:** **Pattern reference only.** Borrow ideas for edge snap, permission fallback, and gesture conflict handling; do not adopt the dependency now.

### 4.3 EasyWindow — maintained, but incomplete for VEYRA

- **Project / URL:** [getActivity/EasyWindow](https://github.com/getActivity/EasyWindow).
- **License:** [Apache-2.0](https://github.com/getActivity/EasyWindow/blob/15.8/LICENSE).
- **Maintenance status:** Maintained. Tag [`15.8`](https://github.com/getActivity/EasyWindow/releases/tag/15.8) published 2026-06-08; latest reviewed commit is [`5b8961c`](https://github.com/getActivity/EasyWindow/commit/5b8961cf99d9d0af7392c26794a1d0a6d7d51b46) dated 2026-06-08.
- **Android/API coverage:** Library `minSdk 14`, `compileSdk/targetSdk 34` ([library build config](https://github.com/getActivity/EasyWindow/blob/15.8/library/build.gradle)). Uses `TYPE_APPLICATION_OVERLAY` on Android O+ and legacy `TYPE_SYSTEM_ALERT` below; fits VEYRA’s `minSdk 24`, but not validated at API 37.
- **Covers:** local/global windows, programmatic size/location/percent positioning, drag rules including `MovingWindowDraggableRule` and `SpringBackWindowDraggableRule`, rotation callback, flags/theme controls ([README](https://github.com/getActivity/EasyWindow#readme)).
- **Does not cover:** permission helper (README suggests a separate permissions library), persistence, collapse UX, built-in interactive user resize, FGS/session integration, or VEYRA controls.
- **Integration cost:** Medium: JitPack dependency (`com.github.getActivity:EasyWindow:15.8`), Java API from Kotlin, and substantial custom wrappers would still be required.
- **Risks:** Its `AccessibilityService` constructor uses `TYPE_ACCESSIBILITY_OVERLAY`; using that path would create unnecessary Play policy and disclosure exposure ([Play AccessibilityService policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)). No targetSdk 37 evidence.
- **Verdict:** **Reject as dependency.** At most, use as a reference for spring-back/drag rules.

### 4.4 Floating-Bubble-View — close collapse UX, wrong service ownership

- **Project / URL:** [dofire/Floating-Bubble-View](https://github.com/dofire/Floating-Bubble-View).
- **License:** [Apache-2.0](https://github.com/dofire/Floating-Bubble-View/blob/main/LICENSE).
- **Maintenance status:** Active enough to consider. Release `0.6.5` was published 2024-03-27; latest reviewed commit is [`7405880`](https://github.com/dofire/Floating-Bubble-View/commit/740588051acffb0382cf7c33bcd54e7ccb87820b) dated 2026-05-24, moving to `0.6.6` and a new Maven repository.
- **Android/API coverage:** Current library build uses `compileSdk 37` and `minSdk 23`, so API coverage is compatible with VEYRA’s `minSdk 24`/`targetSdk 37` ([library build config](https://github.com/dofire/Floating-Bubble-View/blob/main/FloatingBubbleView/build.gradle)).
- **Covers:** `ExpandableBubbleService`, `minimize()`/`expand()`, bubble drag, edge animation, drag-to-close, expanded draggable view, XML and Compose content ([README](https://github.com/dofire/Floating-Bubble-View#readme)).
- **Does not cover:** user resize handle, position/settings persistence, VEYRA stop/mute/open controls, or the existing `StreamSession` contract.
- **Integration cost:** High in practice because the library wants to own host service lifecycle. Its manifest contributes `SYSTEM_ALERT_WINDOW` and `FOREGROUND_SERVICE`; its docs use `FOREGROUND_SERVICE_SPECIAL_USE` / `foregroundServiceType="specialUse"` and warn that missing overlay permission crashes the app ([manifest](https://github.com/dofire/Floating-Bubble-View/blob/main/FloatingBubbleView/src/main/AndroidManifest.xml), [README setup](https://github.com/dofire/Floating-Bubble-View#readme)).
- **Risks:** VEYRA already declares `camera|microphone` FGS types; a `specialUse` service is both a misrepresentation of the streaming use case and a manifest/merge/source-of-truth conflict. Crash-on-denied-permission behavior conflicts with VEYRA’s safe detach approach and Play guidance to respect denial.
- **Verdict:** **Reject.** Collapse behavior is a useful UX reference only.

### 4.5 compose-floating-window — Compose-only, incomplete

- **Project / URL:** [only52607/compose-floating-window](https://github.com/only52607/compose-floating-window).
- **License:** [Apache-2.0](https://github.com/only52607/compose-floating-window/blob/main/LICENSE).
- **Maintenance status:** Last reviewed commit [`148f5e9`](https://github.com/only52607/compose-floating-window/commit/148f5e9bd7cb0caa18f539a29ff7bf0fcf78831e) dated 2025-04-03; no releases found.
- **Android/API coverage:** Compose global window with ViewModel support; no published evidence of targetSdk 37 validation.
- **Covers:** Compose-defined floating content, `Modifier.dragFloatingWindow()`, ViewModel support, system dialogs for token issues ([README](https://github.com/only52607/compose-floating-window#readme)).
- **Does not cover:** resize, snap, collapse, persistence, permission helper, FGS/session integration.
- **Integration cost:** High because VEYRA’s control surface is View-based; adopting this would mean rewriting the overlay UI in Compose.
- **Risks:** Small project, no releases, token/dialog caveats with application context.
- **Verdict:** **Reject.**

### 4.6 EasyFloat — useful historical reference, not a dependency

- **Project / URL:** [princekin-f/EasyFloat](https://github.com/princekin-f/EasyFloat).
- **License:** [Apache-2.0](https://github.com/princekin-f/EasyFloat/blob/master/LICENSE).
- **Maintenance status:** Unmaintained for VEYRA’s target. Release `2.0.4` published 2021-12-01; last reviewed commit [`1a65226`](https://github.com/princekin-f/EasyFloat/commit/1a65226084a46cafc7ebcb27f0a077aebefa9b0e) dated 2022-07-21.
- **Android/API coverage:** Library `minSdk 17`, `compileSdk/targetSdk 29`; sample `targetSdk 31` ([library build config](https://github.com/princekin-f/EasyFloat/blob/master/easyfloat/build.gradle)). No evidence for API 37.
- **Covers:** single-page/foreground/system windows, permission detection/request helpers, page filtering, drag, many side/edge snap modes, callbacks, animations, drag-to-close, and README mentions of scaling ([README](https://github.com/princekin-f/EasyFloat#readme)).
- **Does not cover:** VEYRA-specific resize handle, collapse UX, settings persistence, or FGS/session semantics.
- **Integration cost:** Low mechanically via JitPack, high in maintenance risk because it would need patching.
- **Risks:** Stale SDK target, old permission flows, unmaintained targetSdk changes.
- **Verdict:** **Reject as dependency.** Useful only as a snap-mode pattern reference.

### 4.7 Legacy chat-head / bubble libraries — reject

- **[txusballesteros/bubbles-for-android](https://github.com/txusballesteros/bubbles-for-android)**  
  - License: [Apache-2.0](https://github.com/txusballesteros/bubbles-for-android/blob/master/LICENSE).  
  - Maintenance: last reviewed commit [`d23a6c0`](https://github.com/txusballesteros/bubbles-for-android/commit/d23a6c03436ee67eb75e51141391163e6341abb8) dated 2018-03-01; `compileSdk/targetSdk 22`.  
  - Features: `BubbleLayout`, `BubblesManager`, `BubblesService`, drag/trash dismissal; manifest declares `SYSTEM_ALERT_WINDOW`.  
  - Risks: ancient SDK, Bintray/JCenter-era coordinates, no resize/collapse/persistence/permission UX. **Reject.**
- **[flipkart-incubator/springy-heads](https://github.com/flipkart-incubator/springy-heads)**  
  - License: [Apache-2.0](https://github.com/flipkart-incubator/springy-heads/blob/master/LICENSE).  
  - Maintenance: README explicitly says “THIS PROJECT IS NO MORE MAINTAINED”; last reviewed commit [`59c6b72`](https://github.com/flipkart-incubator/springy-heads/commit/59c6b7203617e7efa647a44a931514a1095a4547) dated 2018-02-21; `targetSdk 23`.  
  - Features: in-app chat-head UI.  
  - Risks: explicitly unmaintained, no system-overlay/FGS contract. **Reject.**
- **[recruit-lifestyle/FloatingView](https://github.com/recruit-lifestyle/FloatingView)**  
  - License: [Apache-2.0](https://github.com/recruit-lifestyle/FloatingView/blob/master/LICENSE).  
  - Maintenance: archived; last release `2.4.5` published 2020-02-03; last reviewed commit [`dae0fb7`](https://github.com/recruit-lifestyle/FloatingView/commit/dae0fb7d8c4f6bfc233de21a5998096606b38053); `targetSdk 29`.  
  - Features: draggable floating views.  
  - Risks: archived and stale. **Reject.**
- **[leotyndale/EnFloatingView](https://github.com/leotyndale/EnFloatingView)**  
  - License: no license detected in GitHub metadata at review time; also cited as an origin project by FloatingX.  
  - Risk: **no license means no reuse rights** for source/binary distribution. **Reject before technical evaluation.**

### 4.8 GPL/AGPL projects — license-incompatible

Projects such as [Extendroid](https://github.com/legendsayantan/Extendroid) and [AppFloater](https://github.com/JustinScott/AppFloater) (GPL-3.0/GPL-2.0) and [VoiceStudio](https://github.com/debpalash/VoiceStudio) (AGPL-3.0) were screened out at the license gate. GPL/AGPL obligations are incompatible with VEYRA’s Apache-2.0 distribution unless the project lead explicitly accepts the license consequences. No further integration evaluation is recommended.

## 5. What must remain custom regardless of library

Even if VEYRA later adopts a library, these responsibilities should stay in VEYRA code:

1. **Permission UX:** explain why “display over other apps” is needed, launch system settings, handle denial with a usable no-overlay mode, and re-check on resume.
2. **FGS/session lifecycle:** overlay appears only for an active stream and must never own or interrupt the camera/microphone pipeline.
3. **VEYRA controls:** stop, mute/unmute, open app, duration/status, and accessibility content descriptions.
4. **Bubble collapse UX:** VEYRA’s compact state and transition rules, not a generic half-hide behavior.
5. **Gesture behavior:** drag/resize thresholds, edge snap, resize-handle target size, and conflict handling with content controls.
6. **Safe area and insets:** current `WindowInsets`, cutouts, multi-window, foldables, and Android 17 large-screen behavior.
7. **Settings/preview:** persisted alpha/scale/shape/visibility and a preview that matches the live overlay.
8. **OEM fallbacks:** safe attach/update/remove failures and graceful degradation when overlay permission is unavailable.
9. **Foreground continuity:** notification actions, correct FGS types, wake lock, and media-projection consent flows.

## 6. Suggested hardening path (no new dependency)

1. Add explicit overlay-permission request UX tied to the existing settings/preview screen; respect denial and continue streaming without overlay.
2. Replace `displayMetrics`-only bounds with current insets/window bounds; re-test API 37 large-screen and multi-window cases.
3. Enlarge the resize handle hit area to the spec’s 48dp target.
4. Add edge snap and long-press quick menu using the existing gesture/view layer.
5. Keep FGS type declarations truthful (`camera|microphone`); do not introduce `specialUse` or accessibility service overlays.
6. If a library is revisited later, prototype **FloatingX only** behind a small internal interface and compare ROC/ANR/crash data before replacing the current host.

## 7. Sources

### Android / Play

- [`SYSTEM_ALERT_WINDOW` permission](https://developer.android.com/reference/android/Manifest.permission#SYSTEM_ALERT_WINDOW)
- [`WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY`](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_APPLICATION_OVERLAY)
- [Android 15 behavior changes](https://developer.android.com/about/versions/15/behavior-changes-15)
- [Background FGS start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
- [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types) and [guide](https://developer.android.com/guide/components/fg-service-types)
- [Android 14 media projection](https://developer.android.com/guide/topics/large-screens/media-projection)
- [Notification bubbles](https://developer.android.com/develop/ui/views/notifications/bubbles)
- [App bubbles in adaptive apps](https://developer.android.com/develop/adaptive-apps/guides/support-bubbles)
- [Android 17 release notes](https://developer.android.com/about/versions/17/blog-release)
- [Play sensitive permissions](https://support.google.com/googleplay/android-developer/answer/16558241)
- [Play device and network abuse](https://support.google.com/googleplay/android-developer/answer/16559646)
- [Play FGS declaration](https://support.google.com/googleplay/android-developer/answer/13392821)
- [Play AccessibilityService policy](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)

### Repositories

- [FloatingX](https://github.com/Petterpx/FloatingX) — MIT
- [EasyWindow](https://github.com/getActivity/EasyWindow) — Apache-2.0
- [Floating-Bubble-View](https://github.com/dofire/Floating-Bubble-View) — Apache-2.0
- [compose-floating-window](https://github.com/only52607/compose-floating-window) — Apache-2.0
- [EasyFloat](https://github.com/princekin-f/EasyFloat) — Apache-2.0
- [bubbles-for-android](https://github.com/txusballesteros/bubbles-for-android) — Apache-2.0
- [springy-heads](https://github.com/flipkart-incubator/springy-heads) — Apache-2.0, unmaintained
- [FloatingView](https://github.com/recruit-lifestyle/FloatingView) — Apache-2.0, archived
- [EnFloatingView](https://github.com/leotyndale/EnFloatingView) — no license detected
