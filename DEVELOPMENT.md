# All Clear: development

## One-time setup (done)
- **packwiz**: `%USERPROFILE%\go\bin\packwiz.exe` (installed with `go install github.com/packwiz/packwiz@latest`)
- **tools/packwiz-installer-bootstrap.jar**: syncs the dev instance before each launch
- **Prism instance "All Clear (dev)"**: MC 1.21.1, NeoForge 21.1.250, 10 GB RAM. Its pre-launch command
  syncs from `http://localhost:8080/pack.toml`. In `instance.cfg` the quotes inside that command must be
  escaped (`PreLaunchCommand="\"$INST_JAVA\" -jar \"C:/.../packwiz-installer-bootstrap.jar\" -g ..."`),
  otherwise Prism joins the words together (`javaw.exe-jar`) and the launch fails at the pre-launch step.
- packwiz is the only thing that writes into the instance. `kubejs/`, `config/` and `defaultconfigs/`
  there are ordinary folders that packwiz fills from `pack/` on every launch. (They used to be junctions
  into `pack/`. That clashed with packwiz-installer managing the same folders: game-written files leaked
  into the repo and pack index, files vanished between launches, and mods failed to create configs.)
  Files the game writes itself (default configs, caches) stay in the instance and never reach the repo.

## Daily loop
1. Start the pack server and leave it running:
   ```powershell
   .\dev.ps1
   ```
2. Launch **All Clear (dev)** in Prism. It syncs mods and resource packs from `pack/` first. If the server
   isn't running, the launch stops at the pre-launch step.
3. Edit files in `pack/`, then relaunch so packwiz copies them into the instance. Changes made inside
   the instance are not copied back.

| What you changed | How to see it |
|---|---|
| Anything in `pack/` (scripts, configs, assets, mods) | Relaunch the instance (the pre-launch sync copies it in) |
| Quick experiments | Edit the instance's own copy, then `/reload` (server scripts, data), `F3 + T` (client scripts, assets) or `/incontrol reload`. Copy the result into `pack/` when it works, or the next launch overwrites it. |
| FTB Quests | Generated: edit the Java in `quests/`, then run `sh quests/build.sh` (writes `pack/config/ftbquests/quests`). The build fails on the book checks in `quests/BookChecks.java` (spine quests: first page at most 50 words and no mod names, at most 16 of an item, never waiting on an optional quest; per story chapter: at most 12 quests open, at least one quest in three giving items); put how-to and mod names on a second page with `.more(...)`. `BOOK_CHECKS=warn` downgrades failures to warnings. |
| A config a mod generates that the pack should ship | Copy it from the instance's `config/` into `pack/config/`, then `packwiz refresh` |

## Adding and removing mods
Run these in `pack/`:
```powershell
packwiz mr add <modrinth-slug>
packwiz cf add <curseforge-url>
packwiz remove <name>
```
Relaunch the dev instance to pick up the change. Record why a mod was added or cut in
[docs/mod-curation.md](docs/mod-curation.md).

**API-excluded mods.** A few authors turn off CurseForge's download API: Create Aeronautics (bundled
jar), Subtle Effects, Loot Beams: Refork, Entity Culling, Not Enough Animations, Pretty X Smart Pipez,
Better SB Upgrades.
packwiz-installer can't download these. For the dev instance they were copied from your ATM10AERO and
Craftoria instances. If one of them updates, download the new file from its CurseForge page into the dev
instance's `mods/` folder (or `config/openloader/packs/` for the two resource packs, saved as
`07_Pretty X Smart Pipez.zip` and `08_Better SB Upgrades.zip`). Players installing the exported CurseForge zip aren't affected, because
the CurseForge app downloads these files itself.

## Resource packs
Resource packs live in `pack/config/openloader/packs/`, not `pack/resourcepacks/`. Open Loader turns on
every zip in that folder without touching `options.txt`, and loads them in filename order, with later
packs overriding earlier ones. That is why each `.pw.toml` there has a number prefix in its `filename`
(`10_Stay_True_1.21.zip`, `19_Freshly Modded 3.0.5.zip`). The numbers follow Craftoria's.

To add a pack: `packwiz mr add <slug>` (it lands in `pack/resourcepacks/`), move the `.pw.toml` into
`pack/config/openloader/packs/`, add a number prefix to its `filename`, then `packwiz refresh`. Give an
add-on pack a higher number than the pack it builds on. After `packwiz update`, put the prefix back.

A pack left in `resourcepacks/` is downloaded but stays off. For the CurseForge zip,
`tools/export-curseforge.ps1` bundles every numbered pack into `overrides/config/openloader/packs/` (as
Craftoria does), because the CurseForge app would otherwise put them in `resourcepacks/`.

## Release build (CurseForge)
Launch the dev instance once after pack changes (the export takes the resource packs from it), then:
```powershell
.\tools\export-curseforge.ps1
```
It writes `build\curseforge\AllClear-<version>.zip`. Everything ships in one mod jar: the rendered score
(`mod/music/allclear_music-1.0.0.jar`, made by `./gradlew renderMusic`) and the loading-screen bridge
are built into `allclear-<version>.jar`.

That jar is uploaded first to its own CurseForge project, **All Clear Core** (1856529). Add the new file's ID
to `$AllClearCoreFiles` in the export script; the zip then lists the jar in its manifest instead of bundling
it, and the export stops if the current version has no ID yet. The dev pack keeps the jar in `pack/mods`.

## Title screen
The custom title screen (FancyMenu layout, artwork, button textures, menu font) is generated by
`title-screen/BuildTitleScreen.java`. See [title-screen/README.md](title-screen/README.md).

## Loading screens
The custom loading screens (NeoForge early window and Minecraft loading overlay) are generated by
`loading-screen/BuildLoadingScreen.java` from the artwork and the shaders in `loading-screen/`, plus a
small client-only bridge in the mod (`com.tmac2k.allclear.loading`). See [loading-screen/README.md](loading-screen/README.md).

## Server pack
```powershell
.\tools\export-server.ps1
```
writes `build/server/AllClear-Server-<version>.zip`: the pack without its client part, plus the start files from
`tools/server/`. `start.bat` / `start.sh` install NeoForge and download the mods (Create Aeronautics and Subtle
Effects by hand, see the README in the zip), so the only jar in it is All Clear Core. A mod that stops a server
from starting goes in `$LeaveOut` in the script.

To try it, unzip it into a folder under `build/` and run `start.bat`. From the server console, `forceload` the
crash site and use `/allclear skiff assemble`, `key space down` and `track` to fly the skiff with nobody online.

Reflection into other mods: `Class.getMethod` resolves every public method of the class, so it throws on a server
if any overload mentions a client class. Use a `MethodHandles` lookup there, as `SkiffPilot.subLevels` does.
