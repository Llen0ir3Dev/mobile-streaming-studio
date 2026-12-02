# VEYRA Studio — UI/UX Design Specification

> **Status:** implementation baseline (v0.1.x)
> **Direction:** PRISM accessibility + OBS production power + VEYRA identity
> **Form factor:** landscape-first Android phone/tablet

## 1. Product vision

VEYRA Studio is a mobile production studio, not a ported desktop NLE. It must
feel like one coherent app: a live preview in the center, stream modes on the
left, contextual production tools on the right, and always-reachable GO LIVE
controls at the bottom.

The interface has two depths:

- **Simple Mode** — preview-first. Minimal chrome, one scene, one GO LIVE
  control. Suitable for a first-time streamer.
- **Advanced Mode** — production-first. Contextual panel for scenes, sources
  and audio, scene selector, diagnostics. Suitable for multi-source production.

The user can switch modes at any time, including while live. Hiding panels never
hides the GO LIVE control or the stream status.

## 2. Reference synthesis

### Borrowed from PRISM Live Studio

- Three obvious capture modes: **Camera**, **Screen**, **Avatar**.
- One-tap streaming setup and a low-friction Simple Mode.
- Creative assets/overlays surfaced as first-class items.
- Floating controls where the platform permits them.

### Borrowed from OBS Studio

- Scene list with a selected scene and scene switching.
- Sources list per scene, ordered top-to-bottom by layer order.
- Per-source visibility toggle.
- Contextual properties for the selected source.
- Independent audio mixer.
- Transitions and stream diagnostics.

### VEYRA original identity

- Landscape-first three-column layout.
- Restrained violet accent on a near-black studio surface.
- Compact text nav rail instead of a desktop menu bar.
- Contextual panel that collapses to give the preview more room.
- Honest feature states: unfinished modules are labelled, never faked.

### Explicitly avoided

- Desktop OBS panels squeezed onto a phone.
- More than two levels of nested navigation.
- Tiny tap targets and icon-only controls without labels.
- Decorative animation while live.

## 3. Device and layout constraints

Reference device: **Samsung Galaxy A17 4G** (6.7", 1080 × 2340 px).

| Property | Value |
| --- | --- |
| Native orientation | Portrait 1080 × 2340 px |
| Landscape pixels | 2340 × 1080 px |
| Approximate density | 420 dpi (2.625×) |
| Logical landscape | ≈ 891 × 411 dp |
| Usable height after system bars | ≈ 363–387 dp |

A 411 dp height is the hard constraint. The shell therefore uses a fixed 56 dp
top bar, a 72 dp bottom bar, and a body that consumes the rest (≈ 283 dp in the
worst case). The preview is cropped/fit inside the body rather than forcing a
16:9 box that would overflow vertically.

### Width breakpoints

| Class | Width | Behaviour |
| --- | --- | --- |
| Compact | < 600 dp | Nav rail collapses to 64 dp; contextual panel overlays the preview instead of taking width. |
| Medium | 600–839 dp | 72 dp rail + 300 dp panel; center preview takes the remainder. |
| Expanded | ≥ 840 dp | 76 dp rail + 320 dp panel; preview can show 16:9 without letterboxing. |

Implementation baseline uses the Medium layout. Compact overlay behaviour and
tablet expansion are Phase 2 refinements.

## 4. Screen map

```
MainActivity (Studio shell, landscape)
├── Top bar
│   ├── Brand mark + wordmark "VEYRA" + tagline
│   ├── Mode switch: [ SIMPLE | ADVANCED ]
│   └── Settings
├── Left navigation rail
│   ├── Capture modes
│   │   ├── Camera        (working)
│   │   ├── Screen        (Phase 2, labelled)
│   │   └── Avatar        (Phase 3, labelled)
│   └── Production panels
│       ├── Scenes
│       ├── Sources
│       └── Audio
├── Center stage
│   ├── Live PreviewView
│   ├── Preview badge
│   └── Scene selector (Advanced)
├── Right contextual panel (Advanced; collapsible)
│   ├── Sources panel
│   │   ├── Camera source + visibility switch
│   │   ├── Microphone source (read-only status)
│   │   └── Add source (Phase 3, labelled)
│   ├── Audio panel
│   │   └── Mixer placeholder (Phase 4, labelled)
│   └── Scenes panel
│       └── Scene 1 (selected) + add scene (Phase 3, labelled)
└── Bottom production bar
    ├── Status dot + READY / LIVE
    ├── Current target (host only, stream key never shown)
    ├── Output profile (720p · 25 fps)
    ├── GO LIVE / ON AIR label
    └── Record-style live toggle

SettingsActivity (portrait-friendly form)
├── Brand header
├── Protocol selector (RTMP / RTMPS / SRT)
├── Server URL
├── Stream key (RTMP/RTMPS)
├── SRT stream ID + passphrase (SRT)
└── Save / Cancel
```

## 5. Navigation architecture

### Modes

`Simple` and `Advanced` are a property of the shell, not separate screens.
Switching modes must not recreate the streaming session.

- Simple: right panel hidden, scene selector hidden, live control always visible.
- Advanced: right panel visible, scene selector visible, panel tabs active.

### Panel tabs

The left rail panel buttons (Scenes / Sources / Audio) select one panel at a time
inside the right contextual panel. Selecting a tab while in Simple Mode switches
to Advanced Mode automatically. The panel close button returns to Simple Mode.

### Capture modes

Camera is active. Screen and Avatar are visible entry points that explain their
roadmap status and never pretend to capture. Selecting them does not break an
active stream.

## 6. Design tokens

### Colour

| Token | Value | Usage |
| --- | --- | --- |
| `veyra_background` | `#0B0B12` | App background, system bars |
| `veyra_surface` | `#16122B` | Top bar, rail, panel, bottom bar |
| `veyra_primary` | `#7C4DFF` | Primary accent, selection |
| `veyra_primary_dark` | `#4A2FBF` | Pressed primary |
| `veyra_accent` | `#00E5A0` | Ready state, live indicator, highlights |
| `veyra_live` | `#FF3B5C` | LIVE state, stop affordance |
| `veyra_on_surface` | `#F2F2F7` | Primary text |
| `veyra_muted` | `#99FFFFFF` | Secondary text, labels |
| `veyra_divider` | `#22FFFFFF` | Hairline separators |
| `black` / `white` | `#000000` / `#FFFFFF` | Preview stage, icon tint |

Accent usage is restrained: selection, live status and the primary action only.

### Typography

| Role | Size | Weight | Notes |
| --- | --- | --- | --- |
| Brand wordmark | 18 sp | Bold | Letter spacing 0.12 |
| Tagline | 9 sp | Medium | All caps, accent colour |
| Panel title | 14 sp | Bold | Uppercase |
| Nav label | 11 sp | Bold | Uppercase, letter spacing 0.08 |
| Body | 14 sp | Regular | Source names |
| Meta | 11 sp | Regular | Descriptions, metrics |
| Status | 12 sp | Bold | Uppercase, letter spacing 0.1 |

### Spacing and sizing

| Token | Value |
| --- | --- |
| `space_xs` | 4 dp |
| `space_sm` | 8 dp |
| `space_md` | 12 dp |
| `space_lg` | 16 dp |
| `space_xl` | 24 dp |
| `touch_target` | 48 dp minimum |
| `nav_rail_width` | 76 dp |
| `panel_width` | 300 dp |
| `top_bar_height` | 56 dp |
| `bottom_bar_height` | 72 dp |
| `scene_selector_height` | 52 dp |
| `live_button_size` | 56 dp |

### Shape and elevation

- Buttons: Material pill (default Material Components radius).
- Cards/rows: 12 dp radius when cards are introduced.
- Panel: no shadow; separated by colour and a 1 dp divider.
- Elevation is avoided while live; colour carries state.

### Motion

- Panel show/hide: no more than 150 ms fade/slide, and only when not live.
- Mode switch: instant; no animation that could hide GO LIVE.
- Live indicator: slow 2 s pulse in Advanced Mode only, disabled when Reduce
  Motion is on.

## 7. Reusable components

| Component | Responsibility |
| --- | --- |
| `VeyraTopBar` | Brand, mode switch, settings entry. |
| `VeyraNavRail` | Capture modes + production panel tabs, 48 dp+ targets. |
| `PreviewStage` | PreviewView, badge, safe-area aware. |
| `SceneSelector` | Horizontal scene chips; selected scene is obvious. |
| `ContextPanel` | Title, close control, one active panel body. |
| `SourceRow` | Name, description, visibility switch. |
| `StatusDot` | READY (mint) / LIVE (red) / ERROR (amber). |
| `GoLiveControl` | Record-style toggle with persistent label. |
| `SectionNote` | Honest roadmap/placeholder explanation. |

## 8. Landscape wireframes

### 8.1 Simple Mode (default)

```
┌──────────────────────────────────────────────────────────────────────────┐
│ ▣ VEYRA  CREATE. CONNECT. GO LIVE.          [ SIMPLE | ADVANCED ]   ⚙   │ 56
├──────┬───────────────────────────────────────────────────────────────────┤
│ CAM  │                                                                   │
│ SCR  │                                                                   │
│ AVT  │                    LIVE CAMERA PREVIEW                            │
│──────│                                                                   │
│ SCN  │                                                                   │
│ SRC  │                                                                   │
│ AUD  │                                                                   │
│      │                                                                   │
├──────┴───────────────────────────────────────────────────────────────────┤
│ ● READY   → rtmp://live.example.com    TARGET 720p · 25 fps   GO LIVE ◉  │ 72
└──────────────────────────────────────────────────────────────────────────┘
```

### 8.2 Advanced Mode — Sources

```
┌──────────────────────────────────────────────────────────────────────────┐
│ ▣ VEYRA  CREATE. CONNECT. GO LIVE.          [ SIMPLE | ADVANCED ]   ⚙   │
├──────┬────────────────────────────────────────┬─────────────────────────┤
│ CAM  │                                        │ SOURCES             ✕   │
│ SCR  │                                        │ Camera            [on]  │
│ AVT  │          LIVE CAMERA PREVIEW           │ Rear camera             │
│──────│                                        │ Microphone          ON  │
│ SCN  │                                        │ Built-in mic            │
│ SRC  │                                        │ + Add source (Phase 3)  │
│ AUD  │                                        │                         │
│      ├────────────────────────────────────────┤                         │
│      │ [Scene 1]  + SCENE   Scenes Phase 3    │                         │
├──────┴────────────────────────────────────────┴─────────────────────────┤
│ ● READY   → rtmp://live.example.com    TARGET 720p · 25 fps   GO LIVE ◉  │
└──────────────────────────────────────────────────────────────────────────┘
```

### 8.3 Advanced Mode — Audio

```
│ AUD  │                                        │ AUDIO               ✕   │
│      │          LIVE CAMERA PREVIEW           │ Microphone          ON  │
│      │                                        │ Meter / gain / mute     │
│      │                                        │ arrive in Phase 4.      │
```

### 8.4 Advanced Mode — Scenes

```
│ SCN  │                                        │ SCENES              ✕   │
│      │          LIVE CAMERA PREVIEW           │ ▸ Scene 1        active │
│      │                                        │ + Scene (Phase 3)       │
```

### 8.5 Settings

```
┌──────────────────────────────────────────────┐
│ ← Stream settings                            │
│ CREATE. CONNECT. GO LIVE.                    │
│                                              │
│ Protocol        [ RTMP        ▾ ]            │
│ Server URL      [ rtmp://…                ]  │
│ Stream key      [ ••••••••                ]  │
│                                              │
│              [ Cancel ]   [ Save ]           │
└──────────────────────────────────────────────┘
```

## 9. Interaction rules

1. GO LIVE and status are rendered in every mode and never covered by a panel.
2. Changing settings during a live stream affects the next connection only; the
   current stream is not interrupted.
3. The stream key is never shown in the bottom bar or in diagnostics.
4. Selecting an unfinished feature surfaces a short explanation; it never
   changes capture state silently.
5. Hiding the preview source does not stop audio or the stream; it only changes
   the visible preview. This must be labelled clearly.
6. Panel closing during live production is allowed because it only affects the
   editor chrome.

## 10. Accessibility

- Minimum 48 × 48 dp targets for every control.
- Text contrast ≥ 4.5:1 on studio surfaces.
- Every nav item has a descriptive content description, not just an acronym.
- State is conveyed by text as well as colour (READY/LIVE).
- Motion is minimal; no essential information is animation-only.
- Focus order: top bar → rail → preview → scene selector → panel → live control.

## 11. Implementation phases

| Phase | Deliverable |
| --- | --- |
| 1 (this change) | Studio shell: top bar, rail, preview stage, contextual panel, bottom bar, Simple/Advanced, brand tokens, landscape lock. |
| 2 | Compact overlay panel, screen capture, foreground service, adaptive breakpoints. |
| 3 | Real scenes/sources model, layer ordering, transforms, transitions, avatar pipeline. |
| 4 | Audio mixer with real meters, gain, mute, noise suppression. |
| 5 | Diagnostics, reconnection, multi-destination, recording. |

Placeholders in Phase 1 are labelled with their phase and never masquerade as
working features.
