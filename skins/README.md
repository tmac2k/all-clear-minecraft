# All Clear skins

| File | What it is |
|---|---|
| `all-clear-player.png` | The player skin: 64×64, classic (4px) arms |
| `all-clear-player-preview.png` | Front and back with the helmet, front without it, and the raw texture |
| `BuildPlayerSkin.java` | Generates both files |

The look follows the key art (`title-screen/source/all-clear-original.png`) and the player notes in
`docs/characters-and-mobs.md`: a white survey suit with rust stains, orange shoulder, forearm, knee
and boot bands, orange side panels, dark gray gloves and boots, a chest control unit with an amber
light, a wrist unit on the left forearm, and a backpack mount plate on the back. The second layer
adds a raised neck seal, shoulder pads and knee pads.

**Helmet:** it sits on the skin's hat layer: a white, rust-stained shell, an orange-rimmed amber visor
with one crack (as in the key art), orange comms pods on the sides, an air valve on the back and a
gray neck ring. Under it is a plain face with short dark brown hair. Players can hide the helmet
with **Options → Skin Customization → Hat**.

The backpack is left for the survey suit armor, which is planned separately. The crew (mob plan W1
and W6) wear the same suit with no helmet, so this texture's base layer can be the start of their
five faces.

## Rebuild

From the repo root (Java 21, no other tools needed). The rust pattern uses a fixed seed, so it comes
out the same every run.

```
java skins/BuildPlayerSkin.java
```

## Using it

Upload `all-clear-player.png` as a **Classic** skin at minecraft.net (Profile → Skins). The pack has
no mod that sets a default skin for everyone yet.
