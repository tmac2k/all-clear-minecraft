# All Clear versions

All Clear uses one version number, `0.0.X`, for the whole project: the modpack
(`pack/pack.toml`) and the All Clear Core mod (`mod/gradle.properties`). Each
version gets a git tag (`v0.0.X`) and an entry here, newest first.

When we cut a version:

1. Bump `version` in `pack/pack.toml` and `mod_version` in `mod/gradle.properties`.
2. Add an entry at the top of this file.
3. Commit, then tag that commit: `git tag -a v0.0.X -m "All Clear 0.0.X"`.

---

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
