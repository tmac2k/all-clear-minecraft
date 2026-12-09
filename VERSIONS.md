# All Clear versions

All Clear uses one version number, `0.0.X`, for the whole project: the modpack
(`pack/pack.toml`) and the All Clear Core mod (`mod/gradle.properties`). Each
version gets a git tag (`v0.0.X`) and an entry here, newest first.

When we cut a version:

1. Bump `version` in `pack/pack.toml` and `mod_version` in `mod/gradle.properties`.
2. Add an entry at the top of this file.
3. Commit, then tag that commit: `git tag -a v0.0.X -m "All Clear 0.0.X"`.

---

## 0.0.156 (2026-12-08)

**All Clear 0.0.156: the Forgotten**

- **The Forgotten.** Masked scavengers, real people left behind on Earth, now turn up by day after the
  first night: 1 to 3 at a time, never near the settlement, in six looks (bandannas, scarves, a respirator,
  a wrapped shemagh), with only their eyes showing. Look their way and they scatter, each in a different
  direction. Leave a door open and one may creep in crouched, rummage in a chest or barrel ("Something
  rummages in a chest") and take up to 8 of one thing, shown in its hand. They never open doors. Hit or
  corner a thief and it cries out ("Please, no!") and drops what it took. They never take All Clear items,
  named things, shulker boxes or backpacks. Tamed dogs go after them.
- **They steal vehicles.** A thief leaves in any unlocked aircraft (the Kestrel included), a boat in the
  water, or a tamed, saddled horse that isn't tied up, and you're told which way it went. The vehicle is
  left at the nearest ruined town, never deleted. The skiff is never taken.
- **Aircraft keys.** Right-click an aircraft with an uncut Aircraft Key (crafted from an iron ingot and an
  iron nugget) to cut it and lock the aircraft; right-click again to unlock it. Locked, nobody can board
  without the key. The starter Kestrel carries an uncut key in its cargo.
- **Kestrel landings.** Throttling down to land used to drop the Kestrel like a stone and blow it up on
  touchdown. Within 8 blocks of the ground it now eases down to a soft landing, and a stalled Kestrel
  settles instead of plunging.
- **Kestrel sound.** The Kestrel's engines now roar with the same thruster loop as the scout lander's
  rockets, louder and higher with throttle.
- **/back is on**, and /back, /home, /spawn, /tpa and /warp have no cooldowns.
- Settings: `config/allclear-common.toml`, section `forgotten` (spawn chance, cap, ranges, vehicle theft).

## 0.0.155 (2026-12-08)

**All Clear 0.0.155: the cockpit holds**

- **The shut cockpit counts as solid.** Right-clicking the crash seat in the Pilgrim's cockpit said
  "Sealed, but 3 walls are soft": the orange light strips on the ceiling counted as weak walls. The
  shelter check now looks past light strips to the wall they're mounted on.
- **Says how to check.** The "Make a Shelter" objective, the crash seat's hint and every shelter result
  now say to right-click the crash seat (again, after you fix a gap). Soft walls are marked with smoke,
  wood walls with sparks, and the messages say so.

## 0.0.154 (2026-12-08)

**All Clear 0.0.154: the objective card stays put**

- **The objective card stays on screen.** The card in the top left (the task, its hint, a counter like
  0/12) used to fade after 8 seconds, often before you'd read it. Now it stays up and updates in place, with
  a dim "Press O to hide" line at the bottom. O hides it, O again brings it back, and the choice is saved
  (`objectiveCardPinned` in `config/allclear-story-client.toml`). O can be rebound under All Clear in Controls.

## 0.0.153 (2026-12-08)

**All Clear 0.0.153: new worlds draw every block again**

- **Mods load in parallel again.** With 0.0.152's `maxThreads = 1`, blocks in a new world were solid but
  invisible. `config/fml.toml` is back to `maxThreads = -1` (it stays in the pack so 0.0.152 instances are
  reset). The rare "Duplicate client extensions registration for create:cardboard_helmet" startup crash
  from Azimuth API can come back; relaunching gets past it.

## 0.0.152 (2026-12-08)

**All Clear 0.0.152: no more random startup crash**

- **Mods load one at a time.** Now and then the game crashed while starting, with "Duplicate client
  extensions registration for create:cardboard_helmet". Azimuth API 1.4.10 (the newest version) patches
  Registrate in a way that isn't safe when NeoForge sets up several mods at once, so once in a while an
  item got registered twice. The pack now ships `config/fml.toml` with `maxThreads = 1`, so mods set up
  one after another. Startup is a little slower, but this crash can't happen.

## 0.0.151 (2026-12-07)

**All Clear 0.0.151: a shut hatch keeps the hunt out**

- **No packs inside a shut-in shelter.** Under a roof, the hunt pack (Packleader included) was placed on
  open floor 14-30 blocks away as if you were in a mine, so the Pilgrim's cockpit with its hatch shut got
  the whole pack spawned inside it. Now the pack only comes through the tunnels when your space really is
  tunnels (it reaches the sky, or it's cave-sized) and you're not in the Pilgrim's hull. Otherwise it
  spawns outside and has to get in, and the shut cockpit is the shelter it was meant to be.

## 0.0.150 (2026-12-06)

**All Clear 0.0.150: every quest finishes where it is**

- **Mission objectives in their own chapters.** The Mission Brief's row of five objectives finished in
  chapters 2 and 3. Each objective is now a quest in the section where it's done: Verify the All-Clear in
  The Welcome, mining and power in Dig In, communications in Our Own Voice, landing sites in Skyward.
- **The Keystone teaser is a read.** It no longer asks for the Keystone itself on the first page.
- **Field Manuals finish in the manual.** Each manual still opens with its chapter, but no quest inside it
  waits on a later story beat any more, the For the Keystone quests included. Chapter locks on items stay.
- **No "finished later" text.** No quest says it completes in another chapter.

## 0.0.149 (2026-12-06)

**All Clear 0.0.149: ready for CurseForge**

- **One mod jar.** The score and the loading-screen bridge now ship inside All Clear Core
  (`allclear-0.0.149.jar`) instead of as two extra jars, so the whole mod can be a single CurseForge
  project.
- **Mods from CurseForge.** 44 mods and resource packs that came from Modrinth now come from CurseForge,
  as the same files. Six stay on Modrinth because their authors block third-party launchers on CurseForge.
- **Underground Villages removed.** CurseForge only has an older version.
- **CurseForge export.** `tools/export-curseforge.ps1` builds the CurseForge zip, with the numbered resource
  packs bundled where OpenLoader loads them.
