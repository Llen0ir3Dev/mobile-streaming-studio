# VEYRA Studio — Floating Live Control UX/UI Spec

> **Status:** design baseline (v0.1.x)
> **Scope:** floating live-control overlay (WindowManager) and its Settings UX
> **Related:** `docs/design/UI_UX_SPEC.md`, `docs/design/BACKGROUND_AND_FLOATING_CONTROL.md`
> **Rule:** this document defines UX/UI only. It does not authorize fabricated runtime metrics or encoder behaviors the engine cannot guarantee.

## 1. Purpose and constraints

The floating live control is a **pocket production desk**: a movable overlay hosted by `StreamingService` that keeps critical live actions reachable while the user is outside VEYRA Studio. It shares the process and `StreamSession`; opening, moving, resizing, collapsing, or changing its appearance never touches the audio/video pipeline.

### Reference device

All sizes are grounded in the reference device and must scale by dp on other devices.

| Property | Value | Design implication |
| --- | --- | --- |
| Device | Samsung Galaxy A17 4G, 6.7" | Landscape-first phone |
| Native pixels | 1080 × 2340 px | Portrait native |
| Landscape pixels | 2340 × 1080 px | Overlay layout reference |
| Density | ~420 dpi, 2.625× | 1 dp ≈ 2.625 px |
| Logical landscape | ~891 × 411 dp | Total overlay canvas |
| Usable body height | ~283 dp worst case; ~363–387 dp after system bars | Overlay must never depend on studio body height; it floats over other apps |

### Global rules

- **GO LIVE is never blocked.** The overlay is optional. If overlay permission is denied, OEM-blocked, or disabled, the studio still streams normally.
- **No fake controls.** "Pause" is not offered because RTMP/SRT timelines cannot be paused safely by the encoder; use **Stop**.
- **No fabricated metrics.** FPS/bitrate/dropped frames appear only when the engine exposes real values. This spec reserves no placeholder numeric metric slots.
- **Minimum touch target:** 48 × 48 dp for every interactive control, including when the visual icon is smaller.
- **State is not color-only.** Every live/error/connecting state has text and/or icon shape plus color.
- **Minimal motion.** Animations are short, functional, and disabled/reduced when Reduce Motion is enabled.

## 2. Design tokens

Reuse VEYRA Studio tokens from `UI_UX_SPEC.md`. Overlay-specific tokens are semantic aliases; do not introduce a second palette.

| Token | Value | Overlay usage |
| --- | --- | --- |
| `veyra_background` | `#0B0B12` | Overlay shadow/scrim context only; avoid large opaque fills outside overlay |
| `veyra_surface` | `#16122B` | Overlay background base |
| `veyra_surface_elevated` | `#20193A` | Overlay pressed/active surface; derived from existing surface/primary family, used sparingly |
| `veyra_primary` | `#7C4DFF` | Focus ring, selected shape, active settings control |
| `veyra_primary_dark` | `#4A2FBF` | Pressed primary action |
| `veyra_accent` | `#00E5A0` | Ready/healthy accent; optional positive detail, not primary live state |
| `veyra_live` | `#FF3B5C` | Live state, stop affordance, critical error accent |
| `veyra_warning` | `#FFB020` | Connecting/reconnecting/warning; amber with text label |
| `veyra_on_surface` | `#F2F2F7` | Primary text/icons |
| `veyra_muted` | `#99FFFFFF` | Secondary text/icons |
| `veyra_divider` | `#22FFFFFF` | Hairline separators, resize handle dots |
| `scrim_overlay` | `#CC0B0B12` | Optional settings preview backdrop, not runtime overlay |

### Typography

| Role | Size | Weight | Usage | Notes |
| --- | --- | --- | --- | --- |
| Overlay status | 11 sp | Bold | `LIVE`, `CONNECTING`, `ERROR`, `STOPPING` | Uppercase, letter spacing 0.08 |
| Overlay timer | 12 sp | Medium | `00:12:34` | Tabular numerals where available |
| Control label | 10 sp | Medium | Optional compact labels | Only when space allows; icon + TalkBack label always required |
| Settings title | 14 sp | Bold | Section/card titles | Matches UI spec panel title scale |
| Settings body | 14 sp | Regular | Row labels/descriptions | |
| Settings meta | 11 sp | Regular | Helper text, permission state | |

### Size and spacing

| Token | Value | Notes |
| --- | --- | --- |
| `space_xs` | 4 dp | Icon/text gap |
| `space_sm` | 8 dp | Internal compact padding |
| `space_md` | 12 dp | Default internal padding |
| `space_lg` | 16 dp | Settings row padding |
| `touch_target` | 48 dp | Minimum interactive area |
| `overlay_corner_lg` | 20 dp | Rounded rectangle/bar |
| `overlay_corner_md` | 16 dp | Smaller cards/menus |
| `focus_ring` | 2 dp | Outside visual component, `veyra_primary` |

## 3. Overlay shapes

All shapes share: `veyra_surface` background at user-selected opacity, 1 dp `veyra_divider` border, elevation/shadow kept subtle (max 6 dp shadow) to remain visible over arbitrary apps without looking heavy. Default opacity is **88%** (see Section 6).

### 3.1 Collapsed bubble

The smallest resting state. Used when the user wants presence without controls.

```
   56 dp
  ┌──────┐
  │ LIVE │  56 dp circle
  │  ●   │  red dot + short state
  └──────┘
```

| Property | Value |
| --- | --- |
| Size | 56 × 56 dp (default), scalable by Size setting 48–72 dp |
| Shape | Circle, radius = size/2 |
| Padding | 8 dp internal |
| Content | State dot 8 dp + 2-letter/short icon state; no timer by default |
| Hit target | Entire bubble, minimum 56 × 56 dp |
| Primary tap | Expand to last expanded shape |
| Long press | Open bubble quick menu |

### 3.2 Circle

Compact single-cluster control for minimal footprint.

```
      72 dp
   ┌──────────┐
  /   ● LIVE   \
 │   00:12     │ 72 dp
  \  [STOP]   /
   └──────────┘
```

| Property | Value |
| --- | --- |
| Size | 72 × 72 dp default; range 64–96 dp via Size setting |
| Shape | Circle |
| Padding | 10 dp |
| Content | Top: 8 dp status dot + `LIVE`/state 11 sp; middle: timer 12 sp; bottom: stop icon 20 dp visual / 48 dp hit area centered in lower half |
| Hit targets | Whole circle is drag surface; lower 48 × 40 dp region = Stop; upper 48 × 32 dp region = expand/open quick action when configured. If conflicting, Stop gets priority and drag starts only after movement threshold |
| Use case | Quick glance + emergency stop; not for full control set |

### 3.3 Rounded rectangle

Default expanded shape. Balances readability and footprint.

```
┌──────────────────────────────────────────────┐
│ ● LIVE  00:12:34   [Mic] [Open] [Collapse] [X]│  72 dp
└──────────────────────────────────────────────┘
                292 dp default
```

| Property | Value |
| --- | --- |
| Size | 292 × 72 dp default; width 248–360 dp, height 64–88 dp |
| Radius | 20 dp |
| Padding | 12 dp horizontal, 8 dp vertical |
| Left cluster | Status dot 8 dp + status label 11 sp + timer 12 sp; min width 116 dp |
| Right cluster | Icon buttons, each 48 × 48 dp hit target, 24 dp icon, 4 dp gap |
| Controls shown | Mic mute, Open VEYRA Studio, Collapse, Stop. Chat is future slot, hidden by default and disabled in settings unless implemented |
| Drag region | Left status/timer cluster and empty padding; buttons are tap targets |

### 3.4 Compact bar

Wider, lower-profile shape for users who want a production strip.

```
┌──────────────────────────────────────────────────────────────────┐
│ ≡  ● LIVE 00:12:34  [Mic] [Chat*] [Open] [Collapse] [Stop]      │ 56 dp
└──────────────────────────────────────────────────────────────────┘
                           392 dp default
```

| Property | Value |
| --- | --- |
| Size | 392 × 56 dp default; width 320–520 dp, height 56–72 dp |
| Radius | 20 dp |
| Padding | 8 dp left, 8 dp right, 4 dp vertical around buttons |
| Left cluster | Drag handle icon 20 dp visual / 48 × 48 dp hit; status dot; state; timer |
| Right cluster | Up to 5 command slots, each 48 × 48 dp hit target, 24 dp icon |
| Drag handle | Visible `≡`/grip icon; also whole non-button area draggable |
| Use case | Most commands visible with low vertical obstruction |

### Shape comparison

| Shape | Default size | Best for | Command capacity | Default |
| --- | --- | --- | --- | --- |
| Collapsed bubble | 56 × 56 dp | Minimal presence | Expand/menu only | No |
| Circle | 72 × 72 dp | Quick stop/glance | 1 primary + expand | No |
| Rounded rectangle | 292 × 72 dp | Balanced daily use | 3–4 commands + status | **Yes** |
| Compact bar | 392 × 56 dp | Power users | 4–5 commands + status | No |

## 4. States by shape

State is conveyed by: status text, icon shape, color, and TalkBack state announcement. Timer runs only while live; it freezes at stop/final value during stopping and is hidden/`--:--` when idle.

| State | Color/text | Collapsed bubble | Circle | Rounded rectangle | Compact bar |
| --- | --- | --- | --- | --- | --- |
| **Idle / not live** | Muted dot `veyra_muted`, label `READY` or hidden; no red | 56 dp bubble shows VEYRA mark or neutral dot; tap opens Studio | Shows `READY`, no timer, Stop disabled/hidden, Open enabled | Status `READY`, timer `--:--:--` dimmed, Stop disabled, Open enabled, Mic reflects pre-live preference but disabled if no active capture | Same as rectangle; drag handle visible |
| **Connecting** | Amber `veyra_warning`, label `CONNECTING` | Amber dot; optional subtle static ring (no pulse in reduced motion) | `CONNECTING`, timer `00:00:00` or `--:--:--`, Stop enabled as Cancel | `CONNECTING` + timer starting at 00:00:00 only after service/start confirmed; Stop label becomes `Cancel` | Same; Cancel/Stop button enabled |
| **Live** | Red `veyra_live`, label `LIVE` | Red dot + `LIVE` abbreviation or dot only; double-tap/expand available | `LIVE`, running timer, Stop enabled | `LIVE`, running timer, configured commands enabled | `LIVE`, running timer, configured commands enabled |
| **Error / reconnect** | Amber/red depending severity; label `RECONNECTING` or `ERROR` | Amber dot for reconnecting, red for unrecoverable error; tap opens Studio/error detail | `RECONNECTING` with amber; Stop enabled; Open enabled | `RECONNECTING 00:12:34` if still attempting; `ERROR` if stopped/failed; message not truncated to color alone | Same; optional short error chip "Tap to open" only if space permits |
| **Stopping** | Muted/red transitioning, label `STOPPING` | Dim red/muted dot, non-interactive except expand | `STOPPING`, timer frozen, Stop shows spinner/disabled | `STOPPING`, commands disabled except none; timer frozen | Same |

### State copy rules

- Use `LIVE`, `READY`, `CONNECTING`, `RECONNECTING`, `ERROR`, `STOPPING` — short, uppercase, screen-reader friendly.
- Do not show stream key, full URL, or secret stream ID in the overlay.
- Error detail is opened in VEYRA Studio; overlay shows only state + safe short text.

## 5. Controls, hit targets, and gestures

### 5.1 Controls

| Control | Visual | Hit target | Availability | Behavior | TalkBack label |
| --- | --- | --- | --- | --- | --- |
| Stop live | Red square/stop icon 24 dp | 48 × 48 dp | Connecting/Live/Reconnecting/Error when session active | Requests stop; transitions to Stopping; never immediate destructive without visual state change | "Stop live stream" / "Cancel connection" when connecting |
| Mic mute | Mic/mic-off icon 24 dp | 48 × 48 dp | Live or when mic source active | Toggles mute; icon and label state change immediately; actual mute follows session command | "Mute microphone, currently on" / "Unmute microphone, currently muted" |
| Live duration | Timer text | 48 dp tall read region; not a tap action by default | Live/Reconnecting/Stopping final value | Read-only duration; tabular numerals; freezes on stopping | "Live duration, 12 minutes 34 seconds" |
| Open VEYRA Studio | App/arrow icon 24 dp | 48 × 48 dp | All states | Brings Studio to foreground; no stream state change | "Open VEYRA Studio" |
| Collapse/Expand | Chevron/minimize icon 24 dp | 48 × 48 dp | Expanded shapes | Collapse to bubble; expand restores last expanded shape | "Collapse floating control" / "Expand floating control" |
| Drag handle | Grip 20 dp | 48 × 48 dp or entire drag region | All shapes | Starts move after threshold | "Move floating control" |
| Resize handle | Corner dots/diagonal 20 dp | 48 × 48 dp | Expanded shapes, when Size mode allows manual resize | Resizes within allowed range; snaps to size steps on release | "Resize floating control" |
| Chat | Chat icon 24 dp | 48 × 48 dp | **Future** | Not implemented in v0.1.x; setting is visible but disabled with "Coming in a future phase" | N/A until implemented |

### 5.2 Gesture map

| Gesture | Area | Threshold | Result | Conflict rule |
| --- | --- | --- | --- | --- |
| Tap | Any control hit target | < 200 ms, movement < 8 dp | Activates control | Buttons win over drag |
| Long press | Collapsed bubble or drag handle | 500 ms, movement < 8 dp | Opens quick menu | Cancel if drag threshold exceeded |
| Drag/move | Non-button surface, drag handle, bubble body | Movement ≥ 8 dp | Moves overlay | Starts only after threshold; button tap cancelled on drag |
| Resize drag | Bottom-right resize handle | Movement ≥ 8 dp | Resizes overlay | Active only in expanded shapes; disabled in collapsed bubble |
| Edge snap | During move release | Within 24 dp of safe edge | Snaps to nearest horizontal edge | Snap is optional visual assist; final position always within safe margins |
| Double tap | Bubble | Two taps < 300 ms, same area | Expand | Long-press menu is cancelled on second tap |

### 5.3 Safe margins and system insets

The overlay must remain fully reachable and never hide under system bars, display cutouts, or gesture areas.

| Margin | Value | Rationale |
| --- | --- | --- |
| Minimum edge margin | 8 dp from visible screen edge | Prevent clipping |
| System status/cutout inset | `max(system inset, 8 dp)` | Avoid camera cutout/status bar |
| Navigation/gesture inset | `max(system inset, 16 dp)` | Avoid back/home gesture conflict on A17 landscape |
| Bottom bar exclusion | 8 dp + gesture inset; never sit directly over home gesture strip | Prevent accidental system navigation |
| Max overlay bounds | Within safe area only | Overlay cannot be dragged/resized outside safe area |

On the A17 landscape reference (~891 × 411 dp), a default rounded rectangle at bottom-right should sit at least 16 dp above gesture inset and 16 dp from right edge, keeping the GO LIVE-equivalent stop action away from system gestures.

## 6. Transparency and size settings

### 6.1 Transparency

| Property | Value |
| --- | --- |
| Setting name | Overlay transparency |
| User-facing control | Slider, with live preview |
| Range | 40%–100% opacity |
| Default | 88% |
| Step | 4% |
| Numeric readout | `88%` |
| Preview behavior | Changes apply immediately to the preview overlay in settings and to the live overlay if enabled |
| Accessibility floor | Below 60%, show warning text: "Low opacity may reduce readability over bright apps." Do not block. |

Implementation note: persist opacity as integer percent. Apply to overlay background; text/icons remain fully opaque (`veyra_on_surface`) to preserve contrast. If computed contrast falls below WCAG 4.5:1 for text over the effective overlay background, automatically add a 1 dp `veyra_divider` border and increase background scrim behind text cluster by 8% without changing the user's stored value.

### 6.2 Size

| Property | Value |
| --- | --- |
| Setting name | Overlay size |
| User-facing control | Slider with 3 detents + continuous drag within range |
| Range | 85%–125% |
| Default | 100% |
| Step | 5% detents; continuous values rounded to nearest 1% on release |
| Affects | Layout dimensions, icon container, padding, timer/status text up to cap |
| Does not affect | Minimum touch target (stays >= 48 dp) |

| Size | Rounded rectangle | Compact bar | Circle | Bubble |
| --- | --- | --- | --- | --- |
| 85% | 248 × 64 dp | 333 × 56 dp | 64 × 64 dp | 48 × 48 dp visual; hit target remains 56 × 56 dp if possible, else 48 dp minimum |
| 100% | 292 × 72 dp | 392 × 56 dp | 72 × 72 dp | 56 × 56 dp |
| 125% | 360 × 88 dp | 490 × 72 dp | 96 × 96 dp | 72 × 72 dp |

Text scaling: status/timer may scale up to 120% of base overlay text at 125% size; beyond that keep text size stable and increase padding to preserve clarity. Overlay respects Android font scaling; at large font sizes, compact bar may switch to rounded-rectangle two-row layout rather than clipping.

## 7. Collapsed bubble behavior

### 7.1 Position memory

- Store bubble position separately from expanded shape position? **No:** store one anchor position per orientation/context as `xDp, yDp, edgeSnap, shape, expanded`. Collapsed bubble uses the same anchor point, clamped to safe area.
- On collapse, bubble appears at the nearest safe point to the expanded shape's top-right corner.
- On expand, expanded shape opens away from the nearest edge to stay on screen.
- Position persists across app restarts and service restarts.
- "Reset position" restores default: bottom-right safe area, 16 dp from right inset, 16 dp above navigation/gesture inset.

### 7.2 Snap to edge

| Behavior | Spec |
| --- | --- |
| Snap trigger | On drag release within 24 dp of left/right safe edge |
| Snap animation | 120 ms, ease-out; disabled in Reduce Motion |
| Snap target | Flush to safe margin, not physical screen edge |
| Vertical movement | Free within safe area; no top/bottom snap by default |
| Manual override | Next drag moves freely; snap applies again on release |

### 7.3 Expand gesture

- **Tap** collapsed bubble: expand to last expanded shape.
- **Double tap**: also expand (accessibility/redundancy); single tap wins after tap timeout if no double-tap listener conflict.
- Expand animation: scale/fade from 96% to 100%, 120 ms, ease-out.

### 7.4 Long-press menu

Long press (500 ms) on bubble opens a compact quick menu anchored near bubble, inside safe area.

```
┌──────────────────────┐
│ Open VEYRA Studio    │ 48 dp
│ Mute microphone      │ 48 dp
│ Stop live            │ 48 dp (red text/icon)
│ Floating control…    │ 48 dp
└──────────────────────┘
```

| Rule | Spec |
| --- | --- |
| Menu width | 200–240 dp |
| Row height | 48 dp minimum |
| Dismiss | Tap outside, Back, drag bubble, or 5 s inactivity |
| TalkBack | Menu opens as modal focus; focus lands on first item; Escape/Back dismisses and returns focus to bubble |
| Destructive action | Stop live requires a second tap confirmation in-menu (`Tap again to stop`) or opens Studio confirmation if stream state is ambiguous; no accidental single long-press stop |

## 8. Settings screen section

Add a section in Settings (`SettingsActivity`) titled **Floating live control**. It appears below stream settings or as a dedicated card section; it must be usable in portrait settings screen and readable in landscape.

### 8.1 Layout

```
┌─ Floating live control ───────────────────────────────────────┐
│ Enable floating control                          [ ON/OFF ]   │
│ Show live controls over other apps while streaming.           │
│                                                               │
│ Overlay permission                     Granted ✓ / Denied !   │
│ [Grant overlay permission]                                    │
│                                                               │
│ Shape        ( ● ) Circle  ( ▢ ) Rounded  ( ▭ ) Bar  ( ○ ) Bubble │
│                                                               │
│ Size         [──────●────────] 100%                           │
│                                                               │
│ Transparency [──────────●────] 88%                            │
│                                                               │
│ Visible commands                                              │
│ [x] Stop live (required)                                      │
│ [x] Microphone mute                                           │
│ [x] Live duration                                             │
│ [x] Open VEYRA Studio                                         │
│ [x] Collapse/expand                                           │
│ [ ] Resize handle                                             │
│ [ ] Chat (Coming in a future phase)                           │
│                                                               │
│ [Reset position]                                              │
│                                                               │
│ Preview                                                       │
│ ┌──────────────────────────────────────────────────────────┐  │
│ │  [overlay preview over neutral background]               │  │
│ └──────────────────────────────────────────────────────────┘  │
└───────────────────────────────────────────────────────────────┘
```

### 8.2 Controls

| Setting | Type | Default | Behavior |
| --- | --- | --- | --- |
| Enable floating control | Switch | Off until user enables; or Off by default per privacy/permission posture | Turning on when permission denied triggers permission CTA, not silent failure |
| Overlay permission | Status row + button | Unknown/Denied/Granted | Shows current `SYSTEM_ALERT_WINDOW` state; button opens `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` |
| Shape | Single-select segmented cards/radio group | Rounded rectangle | Live preview updates immediately; persisted on selection |
| Size | Slider | 100% | 85–125%, step 5% detents; live preview |
| Transparency | Slider | 88% | 40–100%, step 4%; live preview |
| Visible commands | Checkboxes/toggles | Stop, Mic, Timer, Open, Collapse on; Resize off; Chat off/disabled | Stop live is required and cannot be disabled. Chat is disabled until implemented |
| Reset position | Secondary button | N/A | Resets saved position and edge snap; confirms with snackbar "Floating control position reset" |

### 8.3 Permission denied / fallback

| Case | UI behavior |
| --- | --- |
| Permission denied | Show status `Denied` with warning icon and text: "Overlay permission is off. VEYRA Studio can still go live; the floating control won't appear over other apps until permission is granted." |
| Permission granted | Show `Granted` with check icon; hide grant CTA or change to "Manage permission" |
| OEM blocked / overlay unavailable | If permission flow returns unavailable or overlay attach fails, show non-blocking message: "Floating control isn't available on this device. You can still control the live stream from VEYRA Studio and the notification." |
| Service/notification unavailable | Do not present overlay as the only stop path; notification and studio remain stop paths |

The GO LIVE button in Studio must never be disabled because overlay permission is denied.

## 9. Motion

| Interaction | Duration | Easing | Reduced Motion |
| --- | --- | --- | --- |
| Expand/collapse | 120 ms | `cubic-bezier(0.2, 0, 0, 1)` ease-out | Instant state change |
| Edge snap | 120 ms | ease-out | Instant snap |
| Opacity/size preview | 80 ms | linear/ease-out | Instant apply |
| Button press feedback | 80 ms | ease-out | Color/opacity change only, no scale |
| State change (LIVE/ERROR) | 120 ms color fade | ease-out | Instant color/text change |
| Connecting indicator | Static amber label; optional 1.5 s opacity fade 100%→70%→100% | linear | **No pulse/fade loop**; static label only |

No bouncy springs, parallax, or continuous decorative animation while live.

## 10. Accessibility

### 10.1 TalkBack

| Element | Label | Hint/behavior |
| --- | --- | --- |
| Overlay root | "VEYRA floating live control, {state}" | Announces state changes politely |
| Stop | "Stop live stream" / "Cancel connection" | Action |
| Mic | "Mute microphone, currently on/off" | Toggles |
| Timer | "Live duration, {hh:mm:ss spoken}" | Read-only |
| Open Studio | "Open VEYRA Studio" | Action |
| Collapse/Expand | "Collapse/expand floating control" | Action |
| Drag handle | "Move floating control" | Custom action or drag description |
| Resize handle | "Resize floating control" | Custom action; announce size percent on change |
| Shape selector | "Shape, {shape}, selected/not selected" | Radio semantics |
| Sliders | "Overlay size, 100 percent" | Adjustable |

### 10.2 Focus order

**Overlay expanded:** drag handle/move → status/timer → mic mute → open Studio → collapse → stop → resize handle. Only visible enabled controls are in order.

**Collapsed bubble:** bubble (expand) → long-press menu items top-to-bottom when open.

**Settings section:** enable toggle → permission status/button → shape selector → size slider → transparency slider → visible command toggles in visual order → reset position → preview (preview is non-focusable unless it exposes a meaningful action; prefer no focus).

### 10.3 Non-color state

- Live: red dot + `LIVE` text.
- Connecting/reconnecting: amber dot + `CONNECTING`/`RECONNECTING` text.
- Error: red/amber warning icon shape + `ERROR` text.
- Muted: mic-off icon + "muted" in TalkBack/state, not only color change.

### 10.4 Contrast and large text

- Text contrast >= 4.5:1 against overlay surface at default opacity. `veyra_on_surface` on `veyra_surface` passes.
- `veyra_muted` used only for secondary, non-essential text; critical state labels use `veyra_on_surface` or semantic color with sufficient contrast.
- At 200% font scale, controls wrap into two rows where needed (rounded rectangle becomes 292 × 88 dp minimum) or bar switches to rectangle. No clipped labels for essential state.
- Touch targets remain >= 48 dp regardless of font or overlay size.

## 11. Anti-patterns

- **Do not block GO LIVE** because overlay permission is missing, denied, or OEM-blocked.
- **Do not offer Pause** for RTMP/SRT live streams; offer Stop.
- **Do not show fake FPS/bitrate/dropped frames**; show only real engine-provided metrics.
- **Do not hide state in color only**; always include text/icon state.
- **Do not make tiny controls** or place tap targets below 48 dp.
- **Do not let the overlay cover system gestures/cutouts** or become unreachable off-screen.
- **Do not use continuous decorative animation** while live or in reduced-motion mode.
- **Do not expose secrets** (stream key, passphrase, full protected URL) in overlay or previews.
- **Do not couple overlay lifecycle to Activity lifecycle**; service/session owns live state.

## 12. QA acceptance checklist

- [ ] Overlay permission denied: Studio can still GO LIVE; settings show denied state and CTA; no crash.
- [ ] Overlay permission granted: enabling overlay shows it only during/after appropriate stream lifecycle as designed.
- [ ] All shapes render correctly at 85%, 100%, 125% on A17 landscape and respect safe margins.
- [ ] Every interactive control has >= 48 × 48 dp hit target.
- [ ] Tap/drag/resize/long-press gestures do not conflict; drag threshold prevents accidental taps.
- [ ] Edge snap keeps overlay inside safe area; Reset position restores default.
- [ ] Transparency 40–100% applies live; text remains readable; low-opacity warning appears below 60%.
- [ ] States `READY/CONNECTING/LIVE/RECONNECTING/ERROR/STOPPING` are visible by text and color.
- [ ] Stop is available where specified; Pause is absent.
- [ ] Mic mute toggles state and TalkBack announces current state.
- [ ] Open VEYRA Studio returns user to app without changing stream state.
- [ ] Collapsed bubble remembers position, expands, and long-press menu works with keyboard/TalkBack.
- [ ] Overlay never blocks GO LIVE in Studio; notification and studio stop paths still work.
- [ ] Reduce Motion disables pulse/snap/expand animations.
- [ ] TalkBack focus order is logical; all controls have descriptive labels.
- [ ] No stream key/passphrase/secret appears in overlay, quick menu, or settings preview.
- [ ] Chat control is hidden or clearly marked future/disabled; no dead-end tap.
- [ ] Overlay survives app background/home/switch and is removed/updated correctly when stream stops.

## 13. Implementation alignment (v0.2 development)

> Snapshot: 2026-12-03. Reviewed: `FloatingControlView.kt`, `FloatingControlManager.kt`,
> `FloatingControlSettings.kt`. Sections 1–12 remain the target UX; this section records
> the current code state. Where they differ, this section is the implementation truth.

### 13.1 Actual current implementation

| Area | Current code |
| --- | --- |
| Defaults | `enabled=true`, `alpha=0.92f`, `scale=1.0f`, `shape=ROUNDED`, `showMic=true`, `showDuration=true`, `showOpenApp=true`, `collapsed=false`, x/y unset |
| Persisted ranges | Alpha `0.30–1.00`; scale `0.90–1.50`; values are coerced on load; no slider steps/detents enforced in these files |
| Window sizes | Collapsed bubble `56×56 dp` (scale ignored); circle `208×208 dp × scale`; compact `300×72 dp × scale`; ROUNDED/RECTANGLE `240×140 dp × scale` |
| Radii | Circle `104 dp` fixed; ROUNDED `20 dp`; RECTANGLE `4 dp`; COMPACT `28 dp`; collapsed bubble oval with 2 dp live stroke; panel 1 dp accent/live stroke; panel padding `8 dp` horizontal / `6 dp` vertical |
| Type | Status `11 sp`, duration `12 sp`, action buttons `10 sp`, bubble `10 sp`, collapse glyph `18 sp` |
| Controls and hit targets | Mic/Stop/Open `48×48 dp`; header collapse `36×36 dp`; compact collapse `36×48 dp`; resize handle `20×20 dp`; drag surfaces are header row, duration text and bubble, with no declared minimum hit size |
| Position | Default x = screen width − width − `24 dp`, y = `72 dp`; clamped only to raw screen bounds; x/y saved after move; `resetPosition()` exists; no edge snap and no system inset/cutout/gesture-safe margin |
| Gestures | Drag starts after system `scaledTouchSlop`; bubble tap expands; resize uses `max(dw, dh)` and persists scale immediately; no long-press menu, double-tap or snap animation |
| State | `setLive()` shows `LIVE`/`OFFLINE`; `setConnecting()` shows `LINKING`; mic button shows `MIC ON`/`MIC OFF`; duration refreshes every 1 s from session elapsed time; no explicit `RECONNECTING`, `ERROR` or `STOPPING` state |
| Stop behavior | Stop button is enabled only when `isStreamingFlow=true`; it calls `session.stop()`; it is disabled during connecting |
| Permission/fallback | Overlay detaches when disabled or `Settings.canDrawOverlays()` is false; attach failure is logged only; streaming continues; streaming is not blocked by missing overlay permission |
| Metrics/actions | No FPS/bitrate/dropped-frame values are implemented or shown; no Pause control is implemented. Both are correct for v0.2 — no fake metrics, no encoder-breaking pause |

### 13.2 Mismatches vs the target spec

- **Sizes:** target circle `72 dp` (64–96), rounded rectangle `292×72 dp` (248–360 × 64–88), compact bar `392×56 dp` (320–520 × 56–72); current defaults are `208`, `240×140` and `300×72 dp`.
- **Shapes:** code has `CIRCLE`, `ROUNDED`, `RECTANGLE` and `COMPACT`; the spec has circle, rounded rectangle, compact bar and collapsed bubble as a state. The extra 4 dp-radius RECTANGLE is not specified, and "collapsed bubble" is not an explicit shape enum.
- **Circle radius:** fixed `104 dp`; at 150% scale the window is `312 dp`, so it is not a true circle.
- **Transparency:** target 40–100%, default 88%, background-only opacity with opaque text; current 30–100%, default 92%, and `alpha` is applied to the whole view, dimming text and icons too.
- **Size range:** target 85–125% with 5% detents; current 90–150%, continuous.
- **Safe area:** target uses insets/cutouts/gesture margins, bottom-right default and edge snapping; current defaults to top-right `72 dp`, clamps to raw screen bounds only and saves every dragged position.
- **State copy:** target `CONNECTING/RECONNECTING/ERROR/STOPPING`; current `LINKING/OFFLINE` plus live red/muted color. Collapsed bubble text is always `LIVE`.
- **Connecting stop:** target allows Stop/Cancel while connecting; current Stop is disabled until live.
- **Visible commands:** persistence covers mic, duration and open-app only. There are no flags for collapse visibility, resize-handle visibility, chat future-state or settings preview. `setResizeEnabled()` exists but is not wired to a persisted setting; the handle is always visible for expanded non-compact shapes.
- **Long-press bubble menu:** specified in Section 7.4; not implemented here.

### 13.3 Concrete UX gaps to fix next

1. **Highest-priority accessibility gap — overlay focusability:** the window is created with `TYPE_APPLICATION_OVERLAY` + `FLAG_NOT_FOCUSABLE`, so the overlay is not reliably in normal keyboard/TalkBack focus traversal. Before other polish, make Stop/Mic/Open/Collapse reachable and announced, and add a root state announcement ("VEYRA floating live control, LIVE"). Also add labels to bubble, status, duration and drag surfaces; current labels exist mainly on action buttons and the resize view.
2. **Under-size touch targets:** resize handle is `20×20 dp` and collapse buttons are `36×36/36×48 dp`; raise all to `48×48 dp` and re-check at 90% and 150% scale.
3. **Reconcile geometry:** either change code to the Section 3 sizes/radii or amend the spec to the v0.2 geometry; at minimum make circle radius scale with window size and decide whether the 4 dp RECTANGLE is a supported shape.
4. **Fix opacity application:** enforce the agreed alpha range/step and apply opacity to the background layer, not the entire view, so state text and icons keep contrast.
5. **Apply safe-area rules:** use window metrics/insets, default bottom-right clear of gesture navigation, clamp to visible safe area, add edge snapping, and make Reset position restore that default.
6. **Complete state model:** add `CONNECTING`, `RECONNECTING`, `ERROR`, `STOPPING` text and bubble state; enable Cancel while connecting; freeze duration on stopping.
7. **Complete interactions/settings:** add the long-press bubble menu, visible-command toggles for collapse/resize, and user-facing denied/OEM-attach fallback messaging; current fallback is silent except logs.

