# All Clear menu screens

Every menu screen outside a world (world list, create world, options, multiplayer, and the
loading/saving screens) used to show Minecraft's spinning, blurred panorama under the dark default
menu tiles, and world generation showed a black chunk-map square. They now show ALL CLEAR artwork
generated with ChatGPT from the storyboard's art direction (shader-lit brutalism, orange for humanity,
cold white for STEWARD), in the title screen's charcoal-and-orange chrome.

## Inventory of default images

| Vanilla image | Where it showed | Now |
|---|---|---|
| `gui/title/background/panorama_0..5.png` (spinning cube map) + blur | Behind every menu outside a world, incl. the world-loading screen | **Replaced** by `MenuArt`: one of three backdrops (menus) or the descent art (loading screens), no blur |
| Chunk-map square on `LevelLoadingScreen` | World generation (the black box with `0%`) | **Replaced** by a segmented PILGRIM DESCENT bar with status lines |
| `gui/menu_background.png`, `menu_list_background.png` (+ `inworld_*`) | Dark tile over the panorama; list backgrounds | **Replaced** with charcoal tiles (lists get faint scanlines) |
| `gui/header_separator.png`, `footer_separator.png` (+ `inworld_*`) | Lines above/below lists | **Replaced** with an orange rule |
| `gui/sprites/widget/button*`, `slider*`, `text_field*`, `tab*`, `scroller*`, `checkbox*` | Every vanilla button, slider, text box, tab, scrollbar and checkbox, in menus and in a world | **Replaced** with the title screen's terminal controls: charcoal, chamfered corners, orange border and corner ticks, amber with an inner glow on hover, grey when disabled. Each ships its own nine-slice `.mcmeta` |
| `misc/unknown_server.png` | Worlds and servers with no icon | **Replaced** with the ALL CLEAR icon |
| `misc/unknown_pack.png` | Resource/data packs with no icon | **Replaced** with the ALL CLEAR icon |
| `gui/title/minecraft.png`, `edition.png`, splash text | Title screen | **Not needed**: already hidden by the FancyMenu title screen (`title-screen/`) |
| `gui/title/mojangstudios.png` | Resource loading overlay | **Not needed**: covered by the Drippy loading screen (`loading-screen/`) |
| `gui/title/background/panorama_overlay.png` | Panorama vignette | **Not needed**: the panorama is no longer drawn |
| Realms images | Title screen Realms button/news | **Not needed**: hidden by the title screen layout |
| `gui/demo_background.png` | Demo mode only | **Not needed**: never shown in this pack |
| Nether/End portal loading backgrounds | `ReceivingLevelScreen` when changing dimension | **Kept**: they are in-game moments, not menus |
| In-world pause menu background | Blurred game world | **Kept** (only its tiles and separators are restyled) |
| `gui/title/minecraft.png` on the credits/win screen | After the dragon fight | **Kept**: not reachable in normal All Clear play |

## Artwork

All four images are 1672x941, generated in the ChatGPT chat "Generate voxel concept art" (2026-12-02).

| File | Texture | Used for |
|---|---|---|
| `source/loading-descent.png` | `allclear:textures/gui/menu/descent.png` | World generation, "Loading terrain", connecting, saving: the Pilgrim lander descending through storm cloud toward the overgrown city, STEWARD's beacon on the horizon |
| `source/menu-lander-day.png` | `.../lander_day.png` | Menu backdrop: the lone astronaut beside the torn-open lander in amber haze |
| `source/menu-shelter-night.png` | `.../shelter_night.png` | Menu backdrop: the block shelter's orange window, green eyes in the fog |
| `source/menu-marian-dusk.png` | `.../marian_dusk.png` | Menu backdrop: Marian Colony on Mars at dusk |

The backdrop changes each time the player returns to the title screen (sub-menus keep the same one).
The art is drawn cover-fit, 6 % oversize, drifting slowly (140 s / 97 s sways), smoothly filtered, with a
dark gradient so lists and text stay readable.

## Files

| Path | What it is |
|---|---|
| `menu-screens/BuildMenuScreens.java` | Generator: copies the art into the mod, paints the chrome tiles and separators, scales the icon |
| `mod/.../client/menu/MenuArt.java` | Draws the artwork and the world-generation progress bar |
| `mod/.../mixin/client/PanoramaRendererMixin.java` | Artwork instead of the panorama |
| `mod/.../mixin/client/ScreenMixin.java` | No blur pass over the artwork (only outside a world) |
| `mod/.../mixin/client/LevelLoadingScreenMixin.java` | Progress bar instead of the chunk map |
| `mod/src/main/resources/allclear.mixins.json` | Mixin config (client only) |
| `tools/shots/menu_screens.txt` | ShotDirector script that captures every screen above |

Regenerate after changing the art or the palette, from the repository root:

```powershell
java menu-screens/BuildMenuScreens.java
```

Status lines of the progress bar are translatable (`allclear.menu.descent*` in the mod's `en_us.json`).
