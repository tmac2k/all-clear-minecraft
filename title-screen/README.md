# All Clear title screen

The custom title screen: the supplied artwork, with the game's own menu buttons moved under the
ALL CLEAR title and restyled as industrial terminal controls. Built with FancyMenu. No Java mod.

![1920x1080](screenshots/1920x1080-16x9.jpg)

## Versions

| | Version | Notes |
|---|---|---|
| Minecraft / NeoForge | 1.21.1 / 21.1.250 | from `pack/pack.toml` |
| FancyMenu | 3.9.14 (`fancymenu_neoforge_3.9.14_MC_1.21.1.jar`) | already in the pack; now `side = 'client'` |
| Konkrete | 1.9.9 | FancyMenu dependency, already in the pack |
| Melody | 1.0.10 | FancyMenu dependency, already in the pack |
| KubeJS | 2101.7.2 | loads `pack/kubejs/assets` as a resource pack (images and font) |

The layout format and every key in it were checked against FancyMenu's source at the 3.9.14 commit
and against a layout written by FancyMenu's own editor (Craftoria, 3.9.12).

## Files

| Path | What it is |
|---|---|
| `title-screen/source/all-clear-original.png` | The original artwork (1672x941). Never edited. |
| `title-screen/source/button-concept.svg` | The button concept the textures follow. |
| `title-screen/BuildTitleScreen.java` | Generator. Builds every file below from the source art. |
| `title-screen/screenshots/` | In-game screenshots from the test pass. |
| `pack/config/fancymenu/customization/allclear_title_screen.txt` | The FancyMenu layout (generated). |
| `pack/config/fancymenu/customizablemenus.txt` | Turns on FancyMenu for the title screen only. |
| `pack/config/fancymenu/options.txt` | FancyMenu settings: editor menu bar hidden for players. |
| `pack/config/create-client.toml` | Create's client config, shipped only to set `mainMenuConfigButtonRow = 0`: removes Create's goggles button, which otherwise lands on the astronaut's visor. Create's settings stay reachable from the mod list. |
| `pack/kubejs/assets/allclear/textures/gui/title_screen/backgrounds/` | `art-1280/1920/2560/3840.jpg` and `backdrop.jpg` (generated). |
| `pack/kubejs/assets/allclear/textures/gui/title_screen/buttons/` | Button, icon-button and focus-bracket textures (generated). |
| `pack/kubejs/assets/allclear/font/terminal.json`, `textures/font/terminal.png` | The menu font (generated, original glyphs, no licence needed). |

**Do not hand-edit generated files.** Change the constants at the top of `BuildTitleScreen.java` and run:

```powershell
java title-screen/BuildTitleScreen.java
```

from the repository root (Java 21, no other tools). Then `packwiz refresh` in `pack/`.

### Why images are resources, not FancyMenu "local" files

FancyMenu 3.9.14 refuses local image paths whose real location is outside the game folder, so any
setup that links `config/` into this repository (the `runClient` test setup below does) silently loses
`[source:local]` images. The layout uses `[source:location]allclear:textures/gui/title_screen/...`
instead, served from `pack/kubejs/assets`, which works in every setup.

## How the layout works

### The artwork

- The art is drawn as an image element at 16:9, as large as fits on screen (fit inside). It is never
  stretched or cropped, so the astronaut and the title are always fully visible.
- Behind it, `backdrop.jpg` fills screens that are not 16:9: the art's edge pixels stretched outward,
  blurred and faded to `#0A0B0C`. It repeats no picture content, so there is never a second title.
  It covers up to 32:9 wide and down to 5:4 tall. Beyond that is the plain colour.
- Minecraft draws FancyMenu images without smoothing, so there are four pre-resampled copies of the
  art (1280, 1920, 2560, 3840 wide, Lanczos). Each copy has window-size requirements and exactly one
  is visible: the one closest to the size the art is drawn at.

### The menu

- The five primary buttons are Minecraft's own buttons (`vanilla_button` entries), moved and given
  new textures and labels. Their behaviour is untouched. In the full pack, Better ModList replaces
  NeoForge's Mods button with its own (`modmenu_titlescreen_mods_button`); the MODS slot targets both
  ids, so it opens Better ModList in the pack and NeoForge's list without it.
- Every position is a FancyMenu `calc` formula in **fractions of the artwork rectangle**, not of the
  screen. The menu therefore stays in the same dark patch under the title at any window size,
  aspect ratio and GUI scale. The values (top of `BuildTitleScreen.java`):

  | Constant | Value | Meaning |
  |---|---|---|
  | `MENU_CENTER_X` | 0.750 | stack centre, of art width |
  | `MENU_TOP` | 0.320 | first button top, of art height |
  | `BUTTON_WIDTH` | 0.320 | of art width |
  | `BUTTON_HEIGHT` | 0.075 | of art height (minimum 12 GUI units) |
  | `BUTTON_GAP` | 0.015 | of art height (minimum 2 GUI units) |
  | `FONT_SIZE_STEP` | 14 | label scale = max(1, floor(button height / 14)), always a whole number |
  | `MAX_ICON` | 20 | icon buttons follow button height up to this many GUI units |

- Language, accessibility and All Clear Core's "replay opening cinematic" are small icon buttons centred
  under the menu. The replay button is added by the mod 4 units right of accessibility, so FancyMenu
  identifies it by position as `628388` (`REPLAY_IDS`); without the mod it simply isn't there.
- Language and accessibility are small icon buttons. On 1.21.1 FancyMenu
  does not know these two buttons by name and identifies them by their vanilla position instead
  (`376388` and `604388`). If a Minecraft or NeoForge update moves them, see Troubleshooting.
- Hidden: the Minecraft logo and edition subtitle, the splash text, the Realms button and Realms
  notifications. The panorama is replaced. The version/loader text (bottom left) and the copyright
  notice (bottom right) stay where vanilla puts them. All Clear Core adds an "All Clear <version>" line on
  top of the version text (`BrandingControlMixin`), read from the installed mod, so releases need no change here.

### Button states

| State | How |
|---|---|
| Default | `button.png`: charcoal, subdued orange border, off-white label |
| Hover | `button-hover.png`: lighter fill, amber border with inner glow, amber label |
| Keyboard focus | hover texture plus orange brackets either side (`focus-left/right.png`, shown by an `is_element_focused` requirement) |
| Disabled | `button-disabled.png`: grey border and accents |
| Pressed | Not supported by FancyMenu 3.9.14 (no pressed texture). Vanilla's click sound plays. |

Textures are pixel art drawn 1 texel = 1 GUI unit through FancyMenu's nine-slice (main button
40x14, borders 16/6; icon button 14x14, border 6). Labels are text, not baked into textures.

## Common changes

- **Change the artwork.** Replace `title-screen/source/all-clear-original.png` (keep it about 16:9
  and keep the dark area right of centre), adjust `MENU_*` if the title moved, and re-run the generator.
- **Move or resize the buttons.** Edit the `MENU_*` / `BUTTON_*` constants and re-run.
- **Colours.** Edit the palette block (`BTN_*`, `ACCENT*`, `LABEL_*`, `BG_FILL`) and re-run.
- **Button artwork.** Edit `button()` / `iconButton()` in the generator. The stretch region
  (columns 16-23, rows 6-7 of the main button) must stay uniform.
- **Labels.** `MENU` in the generator. The font covers A-Z, 0-9 and `- . , : / ' ( ) ! ? & +`.
  Lowercase is drawn as capitals.

## Editing in FancyMenu's editor

Press **Ctrl+Alt+C** on the title screen to show FancyMenu's menu bar, then Customization >
Edit layout. The editor rewrites `allclear_title_screen.txt`, and the next generator run
overwrites it, so port anything you like back into the generator. Ctrl+Alt+C again hides the bar.

## Restoring the vanilla title screen

- Temporarily: menu bar (Ctrl+Alt+C) > disable the layout, or set `is_enabled = false` in the layout's
  `layout-meta` block.
- Permanently: delete `pack/config/fancymenu/customization/allclear_title_screen.txt`, or remove the
  `TitleScreen` block from `customizablemenus.txt`.

## Testing in `runClient`

`mod/` `runClient` only loads the All Clear mod. For title-screen testing it was set up with:
FancyMenu, Konkrete and Melody jars copied into `mod/run/mods/`, `mod/run/config/fancymenu` as a
junction to `pack/config/fancymenu`, and `mod/run/resourcepacks/allclear-kubejs-assets` (a
`pack.mcmeta` plus an `assets` junction to `pack/kubejs/assets`), enabled in `mod/run/options.txt`.
All of `mod/run/` is git-ignored. Remove those pieces to get the plain dev client back.

## Test results (2026-11-28, runClient, Windows 11 at 150% scaling)

| Resolution | Ratio | GUI scale | Result |
|---|---|---|---|
| 1280x720 | 16:9 | auto (3) | pass |
| 1920x1080 | 16:9 | auto (4) | pass |
| 2560x1440 | 16:9 | auto (6) | pass |
| 3840x2160 | 16:9 | auto (9), and 2 | pass |
| 1920x1200, 2560x1600 | 16:10 | auto | pass, thin extension bands top and bottom |
| 3440x1440, 5120x2048 | ultrawide | auto | pass, extension bands at the sides |
| 1024x768 | 4:3 | auto (3) | pass. Vanilla's version text and copyright line nearly touch at this width. |

Also checked: buttons never overlap or leave the screen, the title is never covered or duplicated,
mouse hover, keyboard Tab focus, live window resizing, returning from the world list restores the
custom screen, layout survives restarts, Singleplayer opens the world list. No FancyMenu errors or
warnings in the log.

**Full pack (Prism "All Clear (dev)", 271 mods):** 1920x1080, 3440x1440 and 1024x768 pass; MODS
opens Better ModList; Esc returns to the custom screen; no FancyMenu errors. It needed Better ModList's
id and Create's button turned off (both above). At 1024x768 the version text (three lines with
ModernFix) and the copyright line overlap; both are vanilla text left where vanilla puts them.

**Not tested:** fullscreen toggling (F11), shaders (Iris), macOS and Linux, clicking
Multiplayer/Options/Quit through to their screens, GUI scales 1 and 5.

## Troubleshooting

| Symptom | Cause / fix |
|---|---|
| Plain dark background, grey vanilla buttons | Images not loading. Check `pack/kubejs/assets/allclear/textures/gui/title_screen/` exists and that KubeJS (or the runClient resource pack) is active. Don't switch sources back to `[source:local]` (see above). |
| Labels show as boxes | Font missing: same cause, `kubejs/assets/allclear/font/terminal.json`. |
| Language/accessibility icons back at vanilla spots | Their position IDs changed. Open the FancyMenu editor, right-click the icon, copy its identifier, and add it to `LANGUAGE_IDS` / `ACCESSIBILITY_IDS`. |
| Layout ignored entirely | `customizablemenus.txt` must contain the `net.minecraft.client.gui.screens.TitleScreen` block. |
| Art looks crunchy at an unusual size | The variant thresholds are 1600/2240/3200 px of art width (`t` in `layout()`). |
