# License

All Clear has two kinds of content under two different licenses.

## Code: GNU GPL v3

The source code of the All Clear Core mod is free software under the **GNU General Public License,
version 3 only** (GPL-3.0-only). The full text is in [COPYING](COPYING). That covers:

- `mod/src/main/java/`, `mod/src/test/java/` and `mod/src/main/templates/` (the mod's Java source and metadata)
- `mod/tools/` (the music synthesizer and its tools) and the Gradle build files in `mod/`

The mod builds on [Immersive Aircraft](https://github.com/Luke100000/ImmersiveAircraft) by Luke100000,
which is GPL-3.0-only: two of All Clear's aircraft extend its classes. This license is what makes that
combination allowed. If you redistribute the mod or a changed version of it, the GPL's terms apply to the code.

## Assets and everything else: All Rights Reserved

Everything that isn't listed above is © tmac2k, All Rights Reserved. That includes:

- textures, models, sounds, music and language files (`mod/src/main/resources/assets/`, `mod/music/`)
- the story, dialogue in the language files, quests (`quests/`, `pack/config/ftbquests/`)
- the title screen, loading screens and store art (`title-screen/`, `loading-screen/`, `branding/`)
- the modpack's configuration and scripts (`pack/`)

These assets ship inside the mod jar, but they are separate works and stay under their own terms. You
may not reuse or redistribute them outside the All Clear modpack without permission. The GPL text in
COPYING doesn't grant any rights to them.

## Third-party mods

The modpack's other mods, shaders and resource packs keep their own licenses. None of their files are in
this repository: packwiz and the CurseForge app download them from their authors' pages.
