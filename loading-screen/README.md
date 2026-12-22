# All Clear loading screens

The Pilgrim's communications terminal picking up the Keystone recall signal: the ALL CLEAR loading
experience from the first NeoForge window to the title screen. Built with Drippy Loading Screen,
its Early Loading Module and FancyMenu, plus one tiny client-only helper mod for the two things those
mods cannot provide (live NeoForge messages, and knowing when loading has really finished).

| Stage | When | What it shows |
|---|---|---|
| A: NeoForge early window | mod discovery and construction (~25 s in the full pack) | The artwork with an animated radar (rotating rings, sweep, signal markers) around the globe, the segmented bar with INITIALIZING PILGRIM SYSTEMS, NeoForge's own log lines bottom left |
| B: Minecraft loading overlay | resource load, mod setup (~20 s) | A GLSL scene: a rotating voxel Earth, radar rings and sweep, gentle title interference, dust, lamp flicker; progress-driven waveforms; fictional status line and indicator lamps tied to real progress; real percentage, real NeoForge messages, Minecraft/NeoForge/mod-count line |
| C: title screen | load finished | Drippy fades the overlay out over the existing FancyMenu title screen (unchanged) |

Screenshots: [`screenshots/`](screenshots/).

## Versions

| | Version | Notes |
|---|---|---|
| Minecraft / NeoForge | 1.21.1 / 21.1.250 | `pack/pack.toml` |
| FancyMenu | 3.9.14 | already in the pack |
| Drippy Loading Screen | 3.1.5 | already in the pack |
| Drippy Early Loading Module | 3.1.5 (`drippyloadingscreen-earlywindow_neoforge_3.1.5_MC_1.21.1.jar`) | **added**, client only. Matches Drippy 3.1.5. On first launch it switches `fml.toml` `earlyWindowProvider` from `fmlearlywindow` to `drippy_early_window` itself. |
| Konkrete / Melody | 1.9.9 / 1.0.10 | FancyMenu dependencies, already in the pack |
| All Clear loading bridge | part of the All Clear mod (`com.tmac2k.allclear.loading`) | client only; was its own jar, `allclear_loading`, until the one-jar merge for CurseForge |

Every key in the generated files was checked against the source of these versions: FancyMenu at
commit `b56c8e4` ("Bump mod version to 3.9.14"), the Early Loading Module's published sources, and
Drippy 3.1.5's classes.

## Files

| Path | What it is |
|---|---|
| `loading-screen/source/ALL-CLEAR-loading-screen.png` | The supplied artwork, 1672x941. Never edited. |
| `loading-screen/source/ne_110m_land.geojson` | Natural Earth 1:110m land polygons (public domain, naturalearthdata.com). Source of the globe's continents. |
| `loading-screen/shaders/keystone-scene.glsl` | Stage B scene shader (globe, rings, sweep, title, dust, lamps). Readable source. |
| `loading-screen/shaders/keystone-waveform.glsl` | Stage B waveform shader. |
| `loading-screen/BuildLoadingScreen.java` | Generator. Builds everything below from the files above. |
| `pack/config/drippyloadingscreen/options.txt` | Drippy options incl. the early-window layout (generated). |
| `pack/config/fancymenu/customization/allclear_loading_screen.txt` | Stage B layout (generated). |
| `pack/config/fancymenu/customizablemenus.txt` | Enables FancyMenu on the title screen and Drippy's overlay. |
| `pack/config/fancymenu/assets/allclear/loading/` | Runtime images (generated), see below. |
| `pack/mods/drippy-early-loading-module.pw.toml` | packwiz entry (CurseForge 1390924, `side = client`). |

### Runtime images

| File | Size | Used by |
|---|---|---|
| `early/background.png` | 1920x1080 | A: artwork with the radar rings painted out (globe, title, waveforms stay) |
| `early/radar.png` | 400x400, 40-frame APNG, 10 fps | A: rings, sweep, markers (transparent elsewhere) |
| `early/bar-background.png`, `early/bar-progress.png` | 1264x68 | A: status label + empty bar / lit segments |
| `early/watermark.png` | 358x18 | A: bottom-right PILGRIM COMMS // KEYSTONE UPLINK |
| `art-1920.jpg` | 1920x1080 | B: original artwork, static mode only |
| `art-nowave-1920.jpg` | 1920x1080 | B: artwork without waveforms, under the shaders as a fallback |
| `clean-2560.jpg` | 2560x1440 | B shader iChannel0: artwork with title, globe, rings and waveforms painted out |
| `title-emissive.png` | 940x180 | B shader iChannel1: the title as light (artwork minus clean), added back on top |
| `landmask-96x48.png` | 96x48 | B shader iChannel2: one texel per voxel column (3.75 degrees) |
| `backdrop.jpg` | 2560x1080 | B: edge extension for screens that are not 16:9 (as on the title screen) |
| `bar-frame.png`, `bar-fill.png` | 1421x22 | B: segmented bar frame / lit segments |
| `status-0..6.png`, `lamp-*-on/off.png` | small | B: status lines and indicator lamps (title-screen pixel font) |

All images are local files under `config/`, not KubeJS resources: Minecraft's resource packs are
still loading while these screens are up, and the early window runs before Minecraft exists.

## Regenerating

**Do not hand-edit generated files.** Change the constants at the top of `BuildLoadingScreen.java`
(geometry, layout fractions, phase thresholds, palette) or the shaders, then from the repository root:

```powershell
java loading-screen/BuildLoadingScreen.java
```

(Java 21, nothing else, ~15 s.) Then `packwiz refresh` in `pack/`.

The bridge is part of the All Clear mod (`mod/src/main/java/com/tmac2k/allclear/loading/`) and ships
with every mod build.

## How it works

### Layer separation

The artwork is one flat image. The generator finds the lit orange pixels of the title and the
waveforms (colour test inside their boxes, dilated), takes the globe and ring zone as a disc, and
rebuilds those areas with push-pull inpainting (a pyramid fill from the surroundings) plus a little
grain. The title is kept as *light*: `artwork - clean`, which the shader adds back, so with no glitch
the result is the original pixels exactly. Nothing is drawn twice: in Stage A the background lacks
the rings the animation draws; in Stage B the scene shader draws over a background without globe,
rings, title or waveforms, and the waveform shader draws the only waveforms.

### Stage A: early window

The Early Loading Module renders a fixed set of things with plain OpenGL: a background (covers the
window), a "logo", a bar background/progress pair, four corner watermarks and NeoForge's message log
(white, bottom left). All accept PNG and APNG. So:

- The globe stays the artwork's own globe (static); the radar is the logo, an APNG centred on it. The
  4 s loop is seamless: the outer ring has six-fold symmetry and turns 60 degrees per loop (one turn
  per 24 s), the inner dotted ring turns 120 degrees per loop the other way (12 s), the sweep one turn
  per loop.
- The module scales its layout with `min(width/854, height/480)` from a base size; the options pin
  that base to 854x480 so a player's own `fml.toml` window size cannot misplace things. At 16:9 the
  radar sits exactly on the globe; at other shapes it stays centred on it and scales a few percent
  differently (the background covers, the layout fits).
- The bar box contains the status label above the bar; the module crops the progress texture to the
  real progress, so the label lives only in the background texture. When NeoForge reports no
  measurable progress the module slides a segment block instead (indeterminate).
- Memory: every APNG frame becomes its own texture, ~26 MB for the radar, freed when the early
  window closes. Window title: ALL CLEAR.

### Stage B: Drippy layout

A FancyMenu layout (`drippy_loading_overlay`), positioned in fractions of the 16:9 artwork rectangle
fitted inside the screen, exactly like the title screen, with the same backdrop for other shapes.

- **Scene shader** (`glsl_shader` element over the artwork): the globe is ray-cast as a sphere tilted
  12 degrees, turning once per 28 s; longitude/latitude are snapped to a 96x48 grid and each cell is a
  land or sea voxel from the Natural Earth mask, with bevels, per-block variation, an orange graticule,
  rim light and a scan-in when the stage starts ("Earth display activates"). Rings: dotted (11 s per
  turn), segmented (20 s, opposite way), static scale, a 5 s sweep with markers that light as it
  passes, a pulse every 6 s. The title flickers by 2 % and, about every eight seconds, a few bands slip
  sideways for ~0.1 s; very rarely the slipped band turns STEWARD cyan. The shader draws nothing until
  FancyMenu reports all three textures loaded, so the static artwork underneath shows meanwhile.
- **Waveform shader**: its signal strength is real progress without custom uniforms. The element's
  opacity multiplier is `0.45 + 0.55 * min(1, progress / 60)`; FancyMenu hands it to the shader as
  `fmOpacity` (and fades the output with it), so the waveforms are dim and quiet at first and bright and
  busy once the signal is "acquired". From 95 % the time scale drops to 0.4, which settles the motion.
- **Status line and lamps** use FancyMenu `is_number` requirements on Drippy's `game_loading_progress`:

  | Progress | Status | Lamps lit |
  |---|---|---|
  | (Stage A) | INITIALIZING PILGRIM SYSTEMS | |
  | 0-7 % | INITIALIZING PILGRIM SYSTEMS | SYS |
  | 8-24 % | SEARCHING FOR EARTH | + EARTH |
  | 25-49 % | ACQUIRING SIGNAL | + SIGNAL |
  | 50-74 % | DECODING KEYSTONE TRANSMISSION | + KEYSTONE |
  | 75 % until finished | AUTHENTICATING RECALL, then ESTABLISHING CONNECTION from 95 % | + AUTH |
  | load finished | ALL CLEAR — SIGNAL CONFIRMED | + LINK, readout shows 100% |

- **Bar and readout**: Drippy's real progress. The readout says 100% only when the bridge reports the
  load finished. Stage A and Stage B bars are separate (two different measurements); nothing is
  combined.
- **Messages**: `allclear_loading_messages` (bridge): NeoForge's current progress meter when it has
  steps, then the newest startup messages, verbatim. Minecraft's default font (custom fonts are not
  loaded yet), muted grey, no effects. Footer: FancyMenu's `modversion` (of `allclear`),
  `mcversion`, `loaderver`, `totalmods`. All are read live, so the All Clear version follows `mod_version` with
  every release and nothing here needs a bump.
- Drippy's own logo and bar are hidden. `early_fade_out_elements = false` keeps the confirmation
  visible during the 1 s fade into the title screen; nothing waits for the animation.

### The bridge

`com.tmac2k.allclear.loading` in the All Clear mod, ~150 lines, started from the client setup
(`AllClearClient`). Compiled against FancyMenu but does nothing without it.
Registers two placeholders on the main thread after mod construction (FancyMenu's registry is not
thread-safe):

- `allclear_loading_messages` (value `lines`, default 3): reads `StartupNotificationManager`.
- `allclear_loading_done`: `true` once the `LoadingOverlay`'s reload is done (an access transformer
  makes `LoadingOverlay.reload` readable).

If the bridge is missing, the messages element is hidden (it has an `is_mod_loaded allclear`
requirement; FancyMenu would otherwise print the raw placeholder) and the `allclear_loading_done`
requirements are never met, so the screen ends on ESTABLISHING CONNECTION until the fade. If
registration throws, the bridge logs one error and the same applies. Startup is never affected.

## Disabling or changing it

| Goal | How |
|---|---|
| No animation (reduced motion) | Create an empty file `config/allclear-loading-static` in the game folder. Stage B then shows the original artwork with the real status, bar and messages, and no shaders. Stage A's radar still turns (the early window has no switch for it); to stop that too, clear `early_loading_logo_texture_path` in `config/drippyloadingscreen/options.txt`. |
| Vanilla Stage B | Set `is_enabled = false` in the `layout-meta` block of `allclear_loading_screen.txt`, or remove the `DrippyOverlayScreen` block from `customizablemenus.txt`. |
| Vanilla Stage A | Remove the Early Loading Module (`packwiz remove drippy-early-loading-module` in `pack/`) and set `earlyWindowProvider = "fmlearlywindow"` in the instance's `config/fml.toml`. Clearing the `early_loading_*_path` options instead keeps Drippy's plain early window. |
| Change status texts or thresholds | `STATUS`, `PHASE_AT`, `LAMPS`, `LAMP_PHASE` in the generator. The pixel font covers A-Z, `/`, `-`, a long dash and a diamond (`^`). |
| Move things | The `*_Y`, `BAR_*` fractions (Stage B) and `EARLY_*` constants (Stage A). |
| Animation speed / look | The shaders. Keep them a single `mainImage` with no helpers, globals or `#` lines (see the header comment); the generator refuses sources it cannot put on one layout line. |

## Test results (2026-11-28)

Real cold starts of the Prism "All Clear (dev)" instance (full pack, 272 mods, packwiz sync before
each launch), Windows 11, RTX 5080, 5120x2160 display at 150 % scaling, no shader pack, offline
assets only. Screens were captured from the game window while loading; window sizes were set by
resizing the window during each stage (the early window always opens at 854x480).

| Check | Result |
|---|---|
| Early module active | Pass. Log: `Configured NeoForge to use the drippy_early_window early window provider`; window titled ALL CLEAR |
| Stage A at 854x480, 1280x720, 1920x1080, 1920x1200, 2560x1440, 3440x1440 | Pass. Radar on the globe, label and bar clear of the art, NeoForge log bottom left |
| Stage A at 1024x768 | Not captured (the early window handed over before the resize). By the module's maths the radar is ~25 % smaller than the globe zone there, see limitations |
| Stage B at 1280x720, 1920x1080, 1920x1200, 2560x1440, 2560x1600, 3440x1440, 5120x2048, 1024x768 | Pass. Globe round, nothing overlaps, backdrop fills non-16:9 |
| Stage B at 3840x2160 | Not testable windowed here: the window plus title bar is taller than the 2160 px screen, so Minecraft did not resize its framebuffer. Layout maths are the same as 1920x1080 |
| Live resize during both stages | Pass. One transient wrong-size frame right after a large Stage A resize, correct 2 s later |
| Phases and lamps follow real progress | Pass. Observed: INITIALIZING (Stage A), ACQUIRING SIGNAL at 31 %, ESTABLISHING CONNECTION at 99 %, SIGNAL CONFIRMED + LINK + 100% only after the load finished |
| Genuine messages | Pass, e.g. `Sided setup 268/270`, `REGISTERING veil:shader_buffer` |
| Title screen after load | Pass. Drippy crossfades into the unchanged FancyMenu title screen; buttons, layout and icon unaffected |
| Waveform and globe not duplicated | Pass (also in the fallback: artwork without waveforms + waveform shader) |
| Static mode (`config/allclear-loading-static`) | Pass. Original artwork, no shaders, live status/bar/messages |
| Missing `early/radar.png` and `clean-2560.jpg` | Startup completes (52.8 s); each logged once. Stage B shows the fallback artwork with live waveforms. Stage A has no radar and the module moves the bar up over the globe (see limitations) |
| Log | Nothing new at ERROR from the loading screen. Two WARN stack traces `Failed to load texture: minecraft:missingno` from FancyMenu 3.9.14's GLSL runtime while resources load (fixed upstream in FancyMenu 3.9.18) |
| Startup time | JVM start to title screen: 54.6, 52.0, 53.0, 52.8, 52.5 s with the loading screens; 62.5-68.3 s (4 runs) earlier the same day without. No slowdown measured (the earlier runs may have had colder disk caches) |
| Not tested | F3+T resource reload (needs real keyboard focus on the game window), fullscreen (F11), GUI scales other than auto, macOS/Linux, dedicated server packaging, other GPUs / older OpenGL drivers |

## Known limitations

- **Progress is Minecraft's own, and it is uneven.** Drippy's `game_loading_progress` reaches 99 %
  within a few seconds and then waits ~18 s for the last reload step, which reports nothing finer. So
  ESTABLISHING CONNECTION is on screen most of Stage B. The screen does not invent smoother progress.
- **Stage A is limited to what the early module draws**: no shaders, no text other than NeoForge's log,
  one status line (INITIALIZING PILGRIM SYSTEMS), the globe itself is static. The module cover-fits the
  background but fits the radar, so on tall windows (4:3, 5:4) the radar comes out up to ~25 % smaller
  than the globe zone and hugs the globe. 16:9, 16:10 and ultrawide match.
- If `early/radar.png` is missing, the module positions the bar relative to where the logo would be and
  the bar overlaps the globe. Startup is unaffected.
- The Stage B shaders restart when the window is resized (FancyMenu re-creates them), so the globe's
  scan-in replays after a resize or fullscreen toggle.
- Stage B text uses Minecraft's default font: the title screen's terminal font is a KubeJS resource
  and resources are still loading. Status lines and lamps are images in the terminal font instead.
- The GLSL element needs OpenGL 3.2 shaders compiled by FancyMenu; if a driver rejects them, the
  static artwork underneath shows (errors are not drawn on screen: `show_compile_errors = false`).
- The radar animation uses ~26 MB of video memory while the early window is up; Stage B uses about
  25 MB of textures. Both are released when their screen closes.
- The pixel font has no digits; status texts are letters only.
- No animation recording was made: the capture tool samples about once per second. The screenshots
  show the stages and states.
