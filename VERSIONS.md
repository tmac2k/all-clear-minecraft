# All Clear versions

All Clear uses one version number, `0.Y.X`, for the whole project: the modpack
(`pack/pack.toml`) and the All Clear Core mod (`mod/gradle.properties`). Each
version gets a git tag (`v0.Y.X`) and an entry here, newest first.

Local builds bump X. A CurseForge release bumps Y and resets X to 0, and its entry covers everything since the
previous CurseForge release (before 0.1.0, that was 0.0.186).

When we cut a version:

1. Bump `version` in `pack/pack.toml`, `mod_version` in `mod/gradle.properties` and `modpackVersion` in
   `pack/config/bcc-common.toml`.
2. Add an entry at the top of this file.
3. Commit, then tag that commit: `git tag -a v0.Y.X -m "All Clear 0.Y.X (beta)"`.

**All Clear is in beta** (from 0.0.177). Versions carry no `-beta` suffix; each entry below is a beta, and every
CurseForge upload (the modpack zip and the All Clear Core jar) is marked Release Type: Beta.

---

## 0.5.0 (2027-01-02, beta)

**All Clear 0.5.0: The lab under the mountain**

This covers everything added since 0.4.0.

### MAJOR NEW FEATURES

- **CRADLE-01, a laboratory built into a mountain.** It has 39 rooms to explore, with working machines you can use and floor
  space for your own. Reaching it is now part of Chapter 2.
- **You can take the machines on the Porchlight and CANOPY.** They come up with a pickaxe or a wrench. The hull, the doors,
  the lights and anything the story needs stay where they are.
- **The locate command knows All Clear's places.** Type `/locate allclear` and pick one, such as the Pilgrim, CRADLE-01 or
  the Porchlight.

### Detailed release notes

**CRADLE-01**

- Every world gets one lab, in a mountain at least 600 blocks from the Pilgrim. Right-click a survey beacon and it tells you
  in chat where the gate is.
- You can ride the lifts, start the Tunneler and mine with it, run the First Loop and the Ore Hall, and turn the reactor
  back on.
- Orange floor squares mark the space that is kept free for your own machines.
- The people who stayed behind left notes around the lab. The ones you find are kept in the Archive.

**Quests and story**

- Chapter 2 has four new main quests: find the gate, ride the Deep Lift, start the Tunneler and reach the Reactor Hall. You
  need them to finish Signed, which opens Chapter 3. If you have already finished Signed, it stays finished.
- There are optional quests for the reactor, the first polonium pellet, the First Loop, the Ore Hall, the Builder Pit and
  the roof garden.

**The Porchlight and CANOPY**

- Machines and storage from other mods can now be taken from both stations. Taking them doesn't stop the story.
- If you try to take something that has to stay, the game now tells you so. Before, a wrench from some mods could pull out
  parts that a pickaxe couldn't.
- On CANOPY, using Create's wrench on some blocks could give you a copy while the block stayed in place. That is fixed.
- The cutting torch no longer cuts CANOPY's hull.

**Commands**

- `/locate allclear` covers the Pilgrim, the settlement, the nearest bunker, the STEWARD facility, CRADLE-01, HORIZON-01, the
  Porchlight, CANOPY, the five ground stations and Lifeboat Field on Mars. It needs cheats, like the normal locate command.
- `/allclear goto lab` takes you to the gate of CRADLE-01.

**If you're updating an existing world**

- Make a backup first. The lab is added to your world too, and it is built when somebody comes near it.
- It stays away from places where players have spent a lot of time or left chests, beds, rails or machines. It can't
  recognise a small build without any of those, so put a chest in anything you want to keep.
- If there is no room nearby, it looks up to 10,800 blocks out, so the walk can be long. A world with no mountain at all, such
  as a superflat one, has no lab, and the four main quests are marked done for you.

## 0.4.0 (2027-01-01, beta)

**All Clear 0.4.0: Drawers you can see**

This covers everything added since 0.3.0.

### MAJOR NEW FEATURES

- **The invisible storage drawers are fixed.** Drawers on the Porchlight, HORIZON-01 and CANOPY now show up, in existing
  worlds as well as new ones.
- **The Armistice fight is part of the main story.** It now has its own place in the Line of Sight chapter and its own card
  on your visor.
- **Vigilite has a new color.** The ore, metal, tools and Vigil suit are now a soft pastel green.

### Detailed release notes

**Fixes**

- Some of the storage drawers on the Porchlight, HORIZON-01 and CANOPY only showed an outline when you looked at them. They
  now show up and face the right way. In an existing world they are put right as you come near them, and anything stored
  in them stays there.

**Quests and story**

- The Armistice fight now comes between Fluix and the Long-Range Relay in the Line of Sight chapter. Everyone within 64
  blocks gets credit for the kill.
- If your world's statistics show that you've already killed a Wither, the quest is marked done.
- You can still bring the relay online first and carry on with the story. The quest stays open, and a note in the quest
  book reminds you that it's there to do. You need the star it drops to craft the Keystone Cell.
- The Launch is optional, so it now sits with the chapter's other optional quests. The main line ends at What They Hear.

**Vigilite**

- Vigilite used to be a bright yellow-green, except for the block, nugget and plating. The ore, ingot, shard, tools, lens
  and Vigil suit now match those.
- Items made with Vigilite match too: the Concord and Vesper ingots and seals, the Concord Bell, the Vesper Cloak, the
  Keystone and its cell.
- Vigilite ore glows green with shaders on.

**If you're updating a server**

- Everyone who joins needs 0.4.0, the same as the server.

## 0.3.4 (2027-01-01, beta)

**All Clear 0.3.4: Drawers you can see**

- **The stations' storage drawers are no longer invisible.** Some drawers on the Porchlight, HORIZON-01 and CANOPY only
  showed an outline when you looked at them. They now show up and face the right way.
- **Existing worlds are fixed too.** The drawers are put right as you come near them, and anything stored in them stays there.

## 0.3.3 (2026-12-30, beta)

**All Clear 0.3.3: Line of Sight, put straight**

- **Chapter 3 no longer shows as complete while the Armistice is open.** 0.3.2 opened the quest again but left the chapter's
  title green. It's put right when you load your world, and turns green again when you beat the Wither.
- **The Launch has moved off the main line.** It's optional, so it now sits below with the chapter's other optional quests.
  The main line ends at What They Hear.

## 0.3.2 (2026-12-30, beta)

**All Clear 0.3.2: The Armistice can wait**

- **The Armistice quest is only marked done if you beat the Wither.** 0.3.1 ticked it for any world that was already past
  the relay, even if you had never fought it. If that happened to you, the quest opens again when you load your world. The
  quests after it stay done, and you'll get its reward again when you win the fight.
- **You can still bring the relay online first.** The story carries on without the fight, and a note in the quest book
  reminds you that it's still there to do. You need the star it drops to craft the Keystone Cell.
- **Older Wither kills count.** If your world's statistics show that you've killed a Wither, the quest is marked done.

## 0.3.1 (2026-12-30, beta)

**All Clear 0.3.1: Pastel Vigilite**

- **Vigilite is now a soft pastel green.** It used to be a bright yellow-green, except for the block, nugget and plating,
  which were already this color. The ore, ingot, shard, tools, lens and Vigil suit now match them.
- **Items made with Vigilite match too.** That covers the Concord and Vesper ingots and seals, the Concord Bell, the Vesper
  Cloak, the Keystone and its cell.
- **Vigilite ore glows green with shaders on.** The ore is a little darker than the metal so the glow doesn't wash it out
  to white.
- **The Armistice fight is on the main line of the Line of Sight chapter.** It now comes between Fluix and the Long-Range
  Relay, and it has its own card on your visor. Everyone within 64 blocks gets credit for the kill, and a kill from before
  this update counts. If your relay is already online, you won't be sent back to do it.

## 0.3.0 (2026-12-30, beta)

**All Clear 0.3.0: Server files**

This covers everything added since 0.2.0.

### MAJOR NEW FEATURES

- **You can run All Clear on a dedicated server.** The server pack comes with a start script that installs NeoForge and
  downloads the mods for you.
- **The shield relays are easier to work out.** The quest card lists all three relays, and the breaker you need to hit has
  an orange outline.
- **The STEWARD facility is a fairer fight.** Better suits block more damage, and squads stay away while you fight the
  Likeness.

### Detailed release notes

**Servers**

- You need Java 21 and about 10 GB of free memory. The README in the server pack has the steps.
- You have to download two mods by hand, Create Aeronautics and Subtle Effects, because their authors only allow
  downloads from the CurseForge site. The start script gives you the links.
- Servers are new and have only been tested with one player on Windows. Co-op and Linux haven't been tested yet, so keep
  backups of your world and tell us what breaks.
- The skiff's fuel now stays topped up on a server. The Pilgrim has the same fix, but nobody has flown it on a server yet.
- Everyone who joins needs the same All Clear version as the server.

**Shield relays**

- The Cut the Feed card lists relays 1, 2 and 3, ticks the ones you have cut, and says which one the arrow points at. The
  numbers match the ones in chat.
- A breaker that is ready to hit has a bright orange frame when you are near it. This works in the STEWARD fight too.

**The facility**

- Facsimiles, their bolts and the Likeness now do 30% of their damage through a full Vigil suit and 20% through a full
  Sovereign suit. It used to be 40% through any suit. The Cradle suit and STEWARD's own attacks haven't changed.
- While the Likeness is alive, the alarm can still rise, but it won't send a squad or call other watchers in. Squads come
  back once the Likeness is dead.
- The game now makes it clear that your first trip is to get your crew, and that you'll come back for STEWARD later.
- Black Glass has survival tips. Bring a shield and food, and sneak when you break a Crew Pod so the noise doesn't raise
  the alarm.
- The hints for Cut the Feed and Landing Lights are shorter, so they fit on their cards.

## 0.2.4 (2026-12-26, beta)

**All Clear 0.2.4: Server files**

- **All Clear can run on a dedicated server.** There is now a server pack with a start script that installs NeoForge and
  downloads the mods. Two mods, Create Aeronautics and Subtle Effects, have to be downloaded by hand, and the script gives
  you the links. No one has played co-op on it yet, so keep backups of your world.
- **The skiff works on a server.** On a dedicated server the game could not find the skiff once it was in the air, so its
  fuel was never topped up. The Pilgrim uses the same code and has the same fix. Single-player worlds were not affected.

## 0.2.3 (2026-12-26, beta)

**All Clear 0.2.3: You'll be back**

- **No squads during the Likeness.** While the copy of you is alive in STEWARD's facility, the alarm can still rise, but
  it no longer sends a squad or calls other watchers in. Squads come again once the Likeness is dead.
- **Better suits block more.** Facsimiles, their bolts and the Likeness used to get 40% of their damage through any suit.
  It is now 30% through a full Vigil suit and 20% through a full Sovereign suit. A Cradle suit is unchanged, and so are the
  attacks STEWARD makes itself in the last fight.
- **The game says the first trip to the facility isn't the last.** Where They Took Them, Landing Lights and your own
  character now tell you that you are there for your crew, and that you will come back for STEWARD later.
- **Black Glass has survival tips.** Bring a shield and food, and sneak when you break a Crew Pod so the noise doesn't raise
  the alarm.

## 0.2.2 (2026-12-25, beta)

**All Clear 0.2.2: That one**

- **Breakers you can hit are outlined in orange.** A shield relay's breaker used to look just like the lanterns beside it.
  Now any breaker that is ready has a bright frame round it when you are nearby, in the STEWARD fight too.
- **The hints say so.** The Cut the Feed card and the message at a relay tell you to right-click the outlined block.

## 0.2.1 (2026-12-25, beta)

**All Clear 0.2.1: Which relay**

- **The Cut the Feed card names the shield relays.** It lists relays 1, 2 and 3, ticks the ones you have cut, and says
  which one the arrow is pointing at. The numbers match the ones in chat.

## 0.2.0 (2026-12-25, beta)

**All Clear 0.2.0: Line of Sight**

This covers everything added since 0.1.0.

### MAJOR NEW FEATURES

- **A new story chapter, Line of Sight.** You finally have a working relay, but nobody answers. This chapter is about
  finding out why. It comes after the Keystone and before the Facility.
- **Three big new places to explore:** a giant radio dish, a support ship you can board, and a station up in the sky.
- **Villages with people in them.** Some villages are now home to the First Settlers, who will trade with you.
- **Five radio stations to track down** with your Short-Range Radio.
- **No more countdowns** in the STEWARD fight or at the shield relays. Take as long as you need.
- **Better directions.** The card in the top left tells you what to do next, and its arrow now leads to far more places.

### Detailed release notes

**New places**

- **HORIZON-01** is a radio dish in a valley. Start it up, clear out the Restless living in it, and see what it picks up.
- **The Porchlight** is your support ship, hovering over the sea near the crash. Fly up to the amber light and find your
  bunk. There's a Domeglass Visor waiting there, and more of the ship opens up as you get further into the story.
- **CANOPY** is the station in the sky. You can land on it and go inside. Bring a weapon.
- **Radio stations:** right-click a Short-Range Radio, pick a station and follow the arrow. Each one takes a single right-click or one fight.

**Villages**

- Villages and houses no longer generate within 1,000 blocks of the crash, and most of the ones farther out are empty.
- Once you reach The Quiet Earth, about one village in four has First Settlers living in it. They don't use emeralds. They
  swap items, like food and tools for seeds, wool and clay.
- If you hurt one, the whole village stops dealing with you for three days.

**Combat and survival**

- The Custodian is a much tougher fight. It has three times as much health, and its attacks do about three times the
  damage. Wear a full Vigil suit.
- The air is thin above height 230. You'll take damage out in the open unless your helmet has a Domeglass Visor. Bases you
  build up there are safe.
- The Restless are better at getting around walls and overhangs.
- If you leave, die or restart partway through Cut the Feed, you keep your progress.

**Quests and story**

- Arrows now point to holds, bunkers, Ancient Cities, meteorites, rooms in the Facility and more.
- We rewrote the quest steps so each one says where to go and what to use.
- Story choices open in their own window instead of chat, and they don't expire.
- The opening cinematic has new music.
- The loading screen has 48 new tips. It also shows which version of All Clear you're playing, and so does the title screen.

**Fixes**

- Ancient Cities generate again, so you can finish the First Listener quest. You'll need to explore new land to find one.
- The story could get stuck if you missed a checkmark in the quest book. If that happened to you, it fixes itself when you
  log in.
- Some story scenes were lost for good if you died or were away when they happened. They now come back.
- In co-op, a boss kill now counts for everyone nearby. If one player destroys STEWARD, the others can still make their own
  choice.
- One of the Fusion quests couldn't be completed.
- The spire warning had no sound.

**If you're updating an existing world**

- Your quest progress carries over, and the new places won't appear on top of anything you've built.
- **Regular villagers and wandering traders are removed.** Any you've traded with or named will stay. If you placed one but
  never traded with it, give it a name tag before you update.
- If you've already talked to Marian Colony, the new chapter is marked as done, but you can still visit everything in it.
- If there's already a Custodian in your world, it gets the new health and damage too.

## 0.1.10 (2026-12-25, beta)

**All Clear 0.1.10: This way in**

- **CANOPY shows you the way in.** Once you land on its deck, the arrow and the card lead to the airlock.
- **Your bunk is easier to find.** On the Porchlight, the card tells you to climb the ladder by the airlock, and the arrow
  leads to the ladder until you are on the upper deck.
- **The quest book says the same.** The To Do lines for both trips mention the ladder and the airlock.

## 0.1.9 (2026-12-25, beta)

**All Clear 0.1.9: Take your time**

- **No countdowns in the STEWARD fight.** The four relays stay open until you cut them, the core stays open until you have
  hit it enough, and each attempt to throw out the Vesper lasts until you beat it. Crew you have freed now help by slowing
  STEWARD's floor blasts and cutting breakers, not by buying seconds.
- **No countdown on the shield relays.** Cut the Feed: right-click a relay's breaker, beat the people STEWARD sends, and it
  is cut. Leaving, dying or a restart loses nothing.
- **Every card shows the way.** Arrows now lead to holds, the Choir's heart, bunker rooms, Ancient Cities, silos, meteorites
  and the Facility's rooms, and the last card of a chapter names the quests still open.
- **A clearer quest book.** Every step says where to go and what to use, with one name for each thing.
- **Smarter Restless.** They find a way round overhangs and long walls instead of getting stuck.
- **Fixed: story scenes you could miss.** Hunt Night and STEWARD's help at your first beacon come back if you were away or
  died, notebook pages on the crew trail always have a chest, and an interrupted ending still gets its flight home.
- **Fixed in co-op.** Boss kills count for everyone who was close, and the others can still choose to destroy STEWARD after
  one of you has.
- **Fixed: a spire warning with no sound, and a Fusion quest that couldn't be done.**
- **Fewer pauses** while the game places the ring and the ships.

## 0.1.8 (2026-12-24, beta)

**All Clear 0.1.8: Dark means dark**

- **Fixed: "What They Hear" could get stuck.** A quest page you never ticked could hold up its whole chapter, so the next one
  never opened. The story now ticks those pages for you as you pass them. A world that is already stuck puts itself right
  when you log in.
- **Fixed: the last quests could stay open after the ending.** The same kind of page, among the Keystone's parts.
- **Fixed: the ring goes dark, and stays dark.** Once you take the carrier down, the lights inside go out too, all but one
  sector. The stairs, the landing deck, the tram and the airlock keep power, so you can get out.
- **Fixed: worlds that start part way through the story** now have the earlier quests done in the book.

## 0.1.7 (2026-12-24, beta)

**All Clear 0.1.7: The missing quests**

- **Fixed: quests missing from the book.** In 0.1.6, most of Chapter 4, the whole last chapter and the Ad Astra, AE2 and
  Aeronautics manuals were hidden until late in Chapter 3. They all show again. No progress was lost.
- **New Pro Tips on the loading screen.** 48 of our own, about surviving the Restless and using the pack's mods. They replace
  the vague ones.

## 0.1.6 (2026-12-23, beta)

**All Clear 0.1.6: Line of Sight**

A new chapter between the Keystone and the Facility. Your relay works, and nobody answers. Find out why.

- **A new quest page, Chapter 3: Line of Sight.** The old Chapter 3 is now Chapter 4. Progress you already have carries over.
- **HORIZON-01.** A deep-space dish in a valley. Pull one lever, beat what has nested in it, and listen.
- **Something in the sky.** What the dish finds is up there, and you can fly to it. One lever, one fight, then a real
  person on the radio.
- **The Porchlight.** Your support ship holds station above the sea near the wreck. Follow the amber light up, claim your bunk
  and take the Domeglass Visor in it. More rooms open as the mission goes on.
- **Five radio stations.** Right-click a Short-Range Radio to pick one and follow the arrow. Each is one right-click or one fight.
- **Thin air.** Above height 230 in open sky, your suit warns you, then it starts to hurt. A Domeglass Visor stops that, and it
  fits any helmet. Bases built up there are safe.
- **Choices open in a window.** The first report, reports to Marian, STEWARD's offers and the endings no longer sit in chat, and
  none of them run out.
- **Clearer guidance.** The card in the top left says where to go and what to do, and the marker says how far up it is.
- **STEWARD's jamming no longer runs on a clock.** The card shows you what to break to end it.
- **Marian Colony has a voice** in the new chapter.
- **Existing worlds:** the new places appear by themselves and keep off ground where anybody has built or lived. If you have already
  spoken to Marian Colony, the new chapter counts as done and you can still visit all of it.
- **Fixed:** captions showed "25C6" and similar codes before a speaker's name instead of a symbol.

## 0.1.5 (2026-12-22, beta)

**All Clear 0.1.5: The First Settlers**

- **Nobody lives near the crash site any more.** Villages, taverns and lone houses from other mods no longer appear
  within 1,000 blocks of the crash, and no other building lands on top of it. This applies to land you haven't visited yet.
- **Villages now belong to the story.** Ordinary villagers and wandering traders are gone, in existing worlds too. Any
  you have traded with or named stay, and so does any you place from now on. In an older world, one you placed but never
  traded with or named is removed, so name it in the previous version first. Most villages stand empty, with the beds made.
- **From chapter 4, about one village in four has people in it: the First Settlers.** STEWARD grew them before it
  built the settlement's machines. They wear the settlers' clothes, gone old, and nearly the same face. Look for smoke
  from chimneys.
- **They live there.** They tend crops, eat, and go in to sleep at dusk. The Restless walk past them. Hurt one
  and the whole village stays indoors and won't deal with you for three days.
- **They swap goods for goods.** Right-click to talk, again to swap: food, light and tools for seeds, dyes, wool, clay,
  candles and the like. No emeralds.
- **New to find:** a book, *Instructions for Settlers*, in each of their villages, an optional chapter 4 quest, two
  Archive entries, a line on the facility's growth hall screens, one from Castillo, and one more line in five of the endings if
  you met them.

## 0.1.4 (2026-12-22, beta)

**All Clear 0.1.4: The Recall under the opening**

- **The opening cinematic now plays The Recall,** the title theme, in place of its quiet drone. The world stays
  silent under it as before, and the signal cue still sounds on its three scenes.
- With the story music setting Off, the cinematic keeps its old ambient bed.

## 0.1.3 (2026-12-22, beta)

**All Clear 0.1.3: the version on screen**

- **The All Clear version now shows on the loading screen and the title screen,** next to the Minecraft and NeoForge
  versions. It always matches the installed All Clear Core, so you can tell at a glance which version you're playing.

## 0.1.2 (2026-12-22, beta)

**All Clear 0.1.2: a quiet opening**

- **The opening cinematic plays without the game's noise behind it.** The world is silent while it runs, and its sound
  fades in with the picture as you wake in the lander. Your volume settings aren't changed.

## 0.1.1 (2026-12-22, beta)

**All Clear 0.1.1: Ancient Cities are back**

- **Ancient Cities generate again,** so the First Listener quest in Chapter 5 has a place to send you, and the
  Explorer's Compass can point to one.
- In an existing world they only appear in chunks nobody has explored yet, so expect to travel.

## 0.1.0 (2026-12-22, beta)

**All Clear 0.1.0: ship's storage, open mods, and safe pipes**

Everything since 0.0.186, the last CurseForge release.

- **The Restless leave your pipes alone.** They no longer break pipes, cables, belts, conveyors or shafts, and Burrowers
  no longer cut the ones beside your machines. Packs still come for your loudest machine.
- **A new game's Pilgrim has ship's storage.** On the flight deck: an AE2 controller, a drive with four 1k storage
  cells, and a crafting terminal, running on its own lava-fed Powah power from the moment you wake. The cockpit locker
  moved to the port wall. New worlds only.
- **Every gated mod except Ad Astra opens with Chapter 2** (STEWARD's reveal), including the higher Powah tiers and the
  MekaSuit. Create still opens at The Welcome. Ad Astra, the End and our story items open where they did.
- **Ad Astra's doors are open from the start,** with new recipes from iron and other early materials. The Glacian,
  Aeronos and Strophar doors can be placed, but still need their planet's wood.
- **The Choir can't be lost.** Every hold (When Dungeons Arise structure) you enter in The Quiet Earth or later grows
  its own green heart until you've broken one. Before, only the first hold had one. Hearts left behind still count.
- **The singing at dusk is gone,** along with its two thoughts.
- **The Custodian stays in its bunker.** It wakes underground in the monitor room, not on open ground outside, and is
  there on every visit until a player kills it. There is one per world.
- **Every quest names its mods.** A "Mods:" line sits under each "To do" line, worked out from the quest's items and
  All Clear's own recipes.
- **About 35 quests are clearer.** Accord Gems go by the name JEI shows, and Nitro Crystals, Overcharged Crystals and
  the Polonium Pellet give their real steps. The Long-Range Relay quest explains its parts on page two.
- **The Explorer's Compass is in the quest book:** how to craft it, and which quests' structures it can point to.
- Works in existing worlds; quest progress is kept.

## 0.0.190 (2026-12-22, beta)

**All Clear 0.0.190: the Custodian stays in its bunker**

- The Custodian now wakes underground in the monitor room, not on open ground outside.
- It is there on every visit until a player kills it: it wakes again if it has gone, and comes back if it
  has wandered out. There is one per world.

## 0.0.189 (2026-12-22, beta)

**All Clear 0.0.189: every mod but Ad Astra opens with Chapter 2**

- Every gated mod except Ad Astra now unlocks at Chapter 2 (STEWARD's reveal), including the higher
  Powah tiers and the MekaSuit. Create still opens at The Welcome.
- Ad Astra's doors are open from the start, with new recipes from iron and other early materials.
  The Glacian, Aeronos and Strophar doors can be placed, but still need their planet's wood.
- Ad Astra, the End and our story items open where they did.

## 0.0.188 (2026-12-22, beta)

**All Clear 0.0.188: a green heart in every hold, and quests that name their mods**

- **The Choir can't be lost.** Every hold (When Dungeons Arise structure) you enter in The Quiet Earth or later grows
  its own green heart until you've broken one. Before, only the first hold had one. Hearts left behind still count.
- **The singing at dusk is gone**, along with its two thoughts.
- **Every quest names its mods.** A "Mods:" line sits under each "To do" line, worked out from the quest's items and
  All Clear's own recipes.
- **About 35 quests are clearer.** Accord Gems go by the name JEI shows, and Nitro Crystals, Overcharged Crystals and
  the Polonium Pellet give their real steps. The Long-Range Relay quest explains its parts on page two.
- **The Explorer's Compass is in the quest book:** how to craft it, and which quests' structures it can point to.
- Works in existing worlds; quest progress is kept.

## 0.0.187 (2026-12-21, beta)

**All Clear 0.0.187: the Pilgrim starts with a working AE2 stores console**

- **A new game's Pilgrim has ship's storage.** On the flight deck, let into the starboard wall: an AE2 controller, a
  drive with four 1k storage cells, and a crafting terminal on a smart cable, running from the moment you wake.
- **It powers itself.** A fluid drawer with three Dripping Upgrades makes lava, a Pipez fluid pipe feeds it to a
  basic Powah Magmator, and a Pipez energy pipe carries the power through the deck to an Energy Acceptor under
  the controller.
- **The cockpit locker moved** to the port wall, clear of the console.
- New worlds only: a Pilgrim that has already generated is not changed. `/allclear pilgrim station` logs the
  console block by block (dev).

## 0.0.186 (2026-12-21, beta)

**All Clear 0.0.186: the ore tools match the pack's tool art**

- **Cradlium, Vigilite and Hexium tools are redrawn.** The sword, pickaxe, axe and shovel of each set now have the same
  shapes and shading as the rest of the pack's tools, shadows included, in the set's own colours.
- **The ore swords are a touch bigger** than an ordinary sword: a broader blade and a longer guard.

## 0.0.185 (2026-12-21, beta)

**All Clear 0.0.185: leaves clear quickly once a tree is cut**

- **Fast Leaf Decay is in the pack.** Cut all of a tree's logs and its leaves break down within seconds instead of
  lingering.

## 0.0.184 (2026-12-19, beta)

**All Clear 0.0.184: the Restless and the Forgotten always drop rotten flesh**

- **Every ordinary Restless and every Forgotten leaves one rotten flesh,** however it dies. It used to be an occasional
  drop from the Restless only. Their other drops are unchanged.

## 0.0.183 (2026-12-19, beta)

**All Clear 0.0.183: the "too loud" warnings stop once you know them**

- **The repeating noise warnings retire.** "Something out there is listening" and "They'll follow it home tonight" each
  play on three days at most, once a day, then never again. In a world where a noise pack has already come for you,
  they are off from the start.
- **They only play when they're true:** not before noise packs begin, not after tonight's has come, not off Earth, and
  not at a base STEWARD watches. A day that starts already too loud now warns you too.
- **Noise no longer blocks your bed once that night's pack has come.** Restless close by and hunt nights still do.

## 0.0.182 (2026-12-18, beta)

**All Clear 0.0.182: Powah's Aerial Pearl works on the Restless**

- **You can get a Player Aerial Pearl.** Powah makes one from a zombie or husk, and All Clear has neither. Right-click
  any Restless with an Aerial Pearl instead: it spends the pearl and the Restless. Packleaders, Elders and the Seventh
  are exempt. The Energy Cell quest says how.

## 0.0.181 (2026-12-18, beta)

**All Clear 0.0.181: the music plays again, and the survey skiff flies from day one**

- **Music plays again.** Since 0.0.149 the two quiet minutes after a death were on from launch, so no music played,
  All Clear's or Minecraft's, until you had died once. Now only a death starts them.
- **The survey skiff flies from day one.** Her assembly lever, throttles and keyboard no longer wait for Chapter 2, and
  her hatch and pilot's seat no longer wait for Create. Building your own aircraft still waits for The Facility.

## 0.0.180 (2026-12-18, beta)

**All Clear 0.0.180: the Scorch is the Nether, and vanilla music is back at night**

- **The quest book names the real places.** Wherever a quest sends you to the Scorch it now says "(the Nether)",
  and the debris ring says "(the End)". The Lifeboat Silo quest names the End portal frame, and the relic bosses'
  sites read without stacked brackets. The Vigilite and silo guidance hints say the same.
- **The Kestrel sounds like rockets only.** Immersive Aircraft's propeller no longer plays under the Kestrel's
  rocket loop when the engine spins up or down.
- **Minecraft's own music plays on more nights.** Nights without "What the Dark Keeps" (60% of them) used to be
  silent; they now play vanilla's music. Night one stays silent.

## 0.0.179 (2026-12-18, beta)

**All Clear 0.0.179: a quest book that says what to do**

- **Every quest opens with a plain "To do" line.** It says exactly what to do, with counts, recipes and the mod
  to use ("Walk inside any When Dungeons Arise structure"). Hidden Archive and Bestiary entries say what unlocks
  them, and every task hover reads as an instruction.
- **The Atlas explains itself.** A new "How the Atlas Works" quest is on the page from the start, and each hold is
  named after its When Dungeons Arise structure, the same name `/locate` uses.
- **You can hear the singing.** The far-off choir that points toward a hold at dusk was too quiet to hear (about 7%
  volume). It now plays at about 60%.
- **Diamonds need only a lit Blaze Burner.** Two Carbon Cores compact into a diamond over a heated basin; it no
  longer has to be superheated.
- **Fixes in the book:** the Ad Astra Steel quest takes the pack's steel ingot (it could never complete before);
  the crew patch is in the settlers' Hall; the Sky Vane takes a Silo Key.

## 0.0.178 (2026-12-17, beta)

**All Clear 0.0.178: the survey skiff flies from Chapter 2**

- **The skiff unlocks at the start of Chapter 2 (Dig In).** Her assembly lever, throttles and keyboard used to wait
  with the rest of Create Aeronautics for Chapter 3, part 2 (The Facility). Worlds already past that point have them at once.
- **Building your own aircraft still waits for The Facility.** Levitite, propellers and the rest of Create Aeronautics
  open there, as before. The quest book says which opens where.

## 0.0.177 (2026-12-13, beta)

**All Clear 0.0.177: music you can hear, a softer piano, the ore hammer, glowing ores**

- **Music comes more often.** Every track, All Clear's and Minecraft's, waits at most 1-3 minutes after the last one.
  Minecraft's day music waited 10-20 minutes, also after joining a world, so a short session often heard nothing.
- **A rebuilt piano.** The whole score is re-rendered with a modelled felt upright (24 stiff-string partials,
  three detuned strings, a soft hammer, a piano's two-stage decay, hammer knock and damper) in place of six sine
  partials that sounded like an organ. The calm pieces lose some low end, closer to Minecraft's own piano tracks.
- **The ore hammer.** Chapter 1's day two has two optional quests, Twice the Iron and Gold Too: an ore hammer
  cracks raw iron or gold into two dust, and each dust smelts to an ingot.
- **Ores glow under shaders.** Cradlite, vigilite and hexium are now single baked textures that Complementary
  reads as modded ores, so they glow at night like every other ore.

## 0.0.176 (2026-12-13)

**All Clear 0.0.176: All Clear ingots look like every other ingot**

- **Vanilla's ingot shape.** Cradlium, Vigilite, Hexium, Concord, Mandate and Vesper ingots now use the vanilla
  iron ingot's diagonal silhouette and shading, as All The Ores' ingots do, in place of the boxy outlined bar.
  Each metal keeps its own colours; the three alloys keep the streaks of their second metal.

## 0.0.175 (2026-12-13)

**All Clear 0.0.175: renewable diamonds and netherite, story ores from seeds and bees, the Accord Comb**

- **Create makes diamonds.** Nine coal or charcoal, pressed hot, become Pressed Carbon; a sequenced assembly line
  (press, 250 mB lava, powdered obsidian, three loops) turns it into a Carbon Core; two cores compacted on a
  superheated basin make a diamond. About 22 charcoal and 2 buckets of lava per diamond. Opens in chapter 3.
- **Create makes netherite scrap.** Two diamonds, a gold ingot, four blackstone and lava, mixed superheated, make a
  Debris Compound; haunt it for one netherite scrap. Opens in chapter 4.
- **Mystical Agriculture can be started.** Prosperity ore is off, so prosperity shards now come from Create: four
  quartz, a gold nugget, an iron nugget and water, mixed hot, make two.
- **Cradlium, Vigilite and Hexium grow as crops**, the way ATM10 grows Allthemodium: a Magical tier above insanium,
  seeds from four blocks of the metal and four insanium blocks, Magical Soil under the farmland (made with nether
  stars and dragon scales), and 8 essence for a nugget. Botany Pots grow them too (Botany Pots Mystical Agriculture
  compat joins the pack, with Mystical Customization). Hexium seeds open in chapter 8.
- **Three ore bees** (Productive Bees): Cradlium from Diamond × Magmatic, Vigilite from Cradlium × Zombie, Hexium
  from Vigilite × Ender. Each works a block of its metal; its comb centrifuges to wax and, now and then, nuggets.
- **The Accord Comb**, the Keystone's seventh part: two combs of each ore bee, two honey blocks and a block of
  Cradlium. It sits at the centre of the Keystone recipe, where the Cradlium block was.
- New items: Cradlium, Vigilite and Hexium nuggets; blocks of Vigilite and Hexium.
- **Plain dusts are back.** Almost Unified now prefers All The Ores (as ATM10 does), so the ore hammer's iron and
  gold dusts show and smelt from day one instead of turning into Mekanism's chapter-5 dusts.
- **Ingots are bars.** The six All Clear ingots use the same bar shape as every other ingot in the pack.
- AE2 and its add-ons open from the start.

## 0.0.174 (2026-12-13)

**All Clear 0.0.174: lights glow under shaders, Inventory Essentials, ore in cave walls**

- **The lights glow under shaders.** With Iris and Euphoria Patches, light strips, the flood strip, hex nodes and panels,
  holograms, the jammer core, Vigilite and Cradlium glow and bloom about as brightly as glowstone.
- **Inventory Essentials** joins the pack: ctrl-click moves one item, ctrl-shift-click moves every item of that kind.
- **Ore shows in cave walls.** Cradlite and Hexium no longer skip the blocks that face air, so a vein that meets a
  cave shows all of itself, like Vigilite already did. Only newly generated chunks change.
- **Music comes back sooner after silence.** After a silent night, a death or a cinematic the quiet spell lasts 1-3
  minutes instead of the next track's full 10-20 minute delay.
- The CurseForge export asks for 8 GB of RAM.

## 0.0.173 (2026-12-11)

**All Clear 0.0.173: every thruster heard, Ctrl brings the Pilgrim down**

- **Thrusters no longer go quiet.** Each firing thruster played its own streamed sound, and Minecraft has only eight
  streams for everything, music and ambience included: a climbing Pilgrim filled them and most of her thrusters made no
  sound. Their loops now play as ordinary sounds. The Kestrel's engine too.
- **Ctrl lowers the Pilgrim.** Her keels carry nearly all her weight, so Ctrl barely moved her: it took six seconds to
  stop a climb, then she sank under a block a second. Ctrl now eases her Lattice Keels as well, and she sinks at up to
  four blocks a second within about three seconds. Let go of Space and she brakes instead of coasting on up. A Lattice
  Keel on a signal under 15 lifts a little less.
- **The launch pad blends in.** The scorch round her refitted hull is the dark ground she lay on (deepslate, tuff, mud
  and char) in clumps, thinning raggedly into the meadow instead of a brown rectangle, and cut hillsides at its edge
  slope back up. New crash sites get the same dark burn.

## 0.0.172 (2026-12-11)

**All Clear 0.0.172: the Pilgrim lifts off level, and the Forgotten come at night**

- **The Pilgrim no longer flies nose-down.** Her keels were placed for a centre of mass measured before her dress, about
  half a block aft of where it really is, so her nose dipped about 6° as she climbed. They now sit on her real centre:
  she climbs within 1.5° of level.
- **A launch pad round her.** Her refit levels the natural ground round her to the plane her feet stand on and burns it
  black, out past the earth ridge the crash ploughed up ahead of her bow, which her nose caught on lifting off. Anything
  built there is left alone. New crash sites get a wider ring of scorched ground round the wreck.
- **The Forgotten raid the wreck at night.** While you're near the Pilgrim after dark, groups of three to five creep in
  and circle her. One or two slip inside to take something from a locker ("Footsteps inside the Pilgrim."), then they
  all run. Turn it off or tune it in `allclear-common.toml` (`nightRaids`, `nightRaidChance`, `nightMaxNearShip`).
- **`/allclear pilgrim reset`** (cheats) puts the unrefitted wreck back in her berth and lets Lattice Keels refit her
  again, for trying the refit a second time. A keel used on the console of a copy of her now says it isn't this
  world's Pilgrim instead of doing nothing.

## 0.0.171 (2026-12-11)

**All Clear 0.0.171: the survey skiff Mk II**

- **The survey skiff is rebuilt from a design review.** No longer a box: a wedge nose over an undercut graphite chin,
  hollow sponsons that widen her amidships (orange ID panels, recessed vents), a three-step roof with a dark vented
  spine and cable trays, raked twin fins, chamfered engine casings and landing lights. 22 long, 13 wide, 10 high.
  Her steps, checklist lectern and the Kestrel's mark moved out to clear the wider hull.
- **New block: the Pilgrim Hull Bevel** (white and dark), a standing 45° wedge for corners where two faces meet.
  Stonecut two from a hull plate.
- **`/allclear skiff place` and `/allclear pilgrim place`** set a new ship down in its berth. Each refuses while the
  old one is parked there or hovering over it, and says to fly it clear first. With the Pilgrim's wreck still in
  her berth, the command refits her in place. Both need cheats.
- **Hull slopes, bevels and panels weigh almost nothing in flight.** They have their own weight class, so dressing a
  ship no longer slows it. The Pilgrim is a little lighter for it.

## 0.0.170 (2026-12-11)

**All Clear 0.0.170: the Pilgrim dressed**

- **The refitted Pilgrim looks like a ship, not a shoebox.** Her refit now dresses the whole exterior: a bevelled roof
  shoulder and keel, a dark lower band under a clean light flank, one shadow ledge under the orange stripe, ribs, amber
  slots and belly lights, an engine section at the stern with swept fins and nav lamps, roof equipment housings,
  shrouded belly thrusters, side sponsons, a chin under the bow and a prow that leans out over it.
- **Unlimited fuel.** All of the Pilgrim's thrusters stay full however she's flown: from her typewriter, on the
  throttle levers alone, after a restart or after parking.
- **Keys.** O no longer opens Iris's shader menu (it's unbound by default); Crafting on a Stick opens on Ctrl+E.
  Existing players' bindings move once.
- **STEWARD's fight plays no music.**

## 0.0.169 (2026-12-10)

**All Clear 0.0.169: the Pilgrim flies**

- **The Pilgrim flies again.** Late in the game, craft Lattice Keels (a Hexium ingot ringed with levitite and dark hull plate; she takes about 13) and use them on the wreck's
  flight console: she's refitted where she lies. Her back straightens, the breach is plated over with a
  boarding hatch and ladder, she stands on four legs, and she gets lattice keels along her spine, sixteen
  belly thrusters, engines, a retro and descent thrusters, plus a dash on the flight deck (typewriter, four
  throttles, lattice lever, Physics Assembler). Pull the assembler and fly her from the typewriter with the
  skiff's keys. Hands off, she finds and holds her own hover. To park, set her down on her legs and pull the
  assembler again; she can take off again later. You get a Pilgrim Flight Card with the steps.
- **Quests.** "Lattice Keel" and "The Pilgrim Flies" on Skyward's page (optional), with story advancements.
- **Under the hood.** The keels are sized just under her weight and centred on her real centre of mass. The
  crater bed stays behind. Blocks the assembler leaves at the crash site (mast rods, hidden lights) are
  swept so she can climb, and doorways the straightening blocked are freed. `/allclear pilgrim` has
  refit, assemble, throttle, key, bodies, thrusters, envelope and doors for testing.

## 0.0.168 (2026-12-09)

**All Clear 0.0.168: the boss pass**

- **The First Listener.** The Warden is the war's first listening weapon, the reason the Restless hunt by
  sound. Chapter 5's Signed now waits on putting it down in an ancient city, and the visor card asks for it.
  Everyone within 48 blocks gets the credit. Worlds already past Signed aren't affected; a Warden killed
  before this version doesn't count.
- **The Armistice is required.** The Wither quest in chapter 6 is on the main line, and every Keystone Cell
  recipe now takes its star (renamed the Armistice Star) in place of one Cradlium block.
- **War Relics.** A new optional page beside the Bestiary: seven of L_Ender's Cataclysm's bosses as pre-war
  weapons nobody switched off. Three of their drops stand in for a Keystone input: the Harbinger's witherite
  block (Mandate Seal), the Netherite Monstrosity's lava power cells (Keystone Cell) and Ignis's ignitium
  (Vesper Seal).
- **ARGUS's Keeper.** The Ender Guardian is an optional quest on Skyward's page.
- **Baubley Heart Canisters** added (extra hearts, worn in Curios slots).

## 0.0.167 (2026-12-09)

**All Clear 0.0.167: Wave 4, finished**

- **Landing point: From the Facility.** A new world can now start at chapter 7, on day 30, outside STEWARD's
  warning band, in a full Vigil suit with a long-range relay of your own. The Create World screen asks what you
  have told Marian: the truth opens the Leave and Amend endings. `/allclear_landing facility [truth]` applies it
  to a test world.
- **Somewhere to stand in a surge.** If the hex hall or a pod room has too little raised cover, the Facility
  gains service steps along its walls.
- **The service port sits in the relay substation's side wall,** level with the breaker, so a cable can reach
  it from outside. Ports from 0.0.166 move into the wall unless a feed is running.
- **Technicians behave like technicians.** They walk to the port and work on it, ignore you until you hit them,
  and, walled out, wait as close as they can get.

## 0.0.166 (2026-12-09)

**All Clear 0.0.166: Wave 4**

- **The Amend hearing.** Choosing Amend now opens a hearing. STEWARD defends its directive point by point, and
  you answer each point with evidence you carry: the field log, the diary, the candle, the forged sheets, the
  flight log, or a witness at your side. Each point you can't answer stays in the new directive, and the
  ending (and Noor, on Mars) says what it kept.
- **STEWARD fights back.** The first Marian Uplink you tune raises a jamming mast near your relay. Reports and
  shipments fail until you find the mast and break its core, and STEWARD speaks for you each day it stands.
  Crafting the Mandate Seal brings a raid: the next dusk, your own likeness and three figures walk up to your base.
- **Lattice surges.** In the Facility's hex hall and pod rooms, the floor charges every 40-60 seconds. There's
  a short warning, then anyone left standing on the floor burns. Get up on anything raised.
- **The engineer's cut.** Each perimeter relay has a service port. Arm it in a Vigil suit and run power into
  it (12 million FE) until the relay burns out. A long-range relay of your own nearby jams it and doubles the
  rate. STEWARD sends technicians to undo the work, and escorts at each quarter. Wall the port in. New optional
  quest.
- **Co-op.** STEWARD sometimes speaks to one player about another: polite, true, and quietly divisive (can be
  turned off in allclear-mission.toml). Two relays cut at the same time leave STEWARD unable to reroute. Two
  players tripping the Monolith's breakers together open a longer window and skip its next purge.
- **The flight log writes itself.** The captain's log adds a terse line for each beat of the story, naming who
  did it in co-op. At the homecoming a mission card sums up your run, and the log's last page reopens it.
- **Landing points.** A new world can start From Dig In (chapter 3) from the All Clear options on the Create
  World screen: no opening, day 9, the first chapters done.
- **Graphics picker.** On the first launch, choose Cinematic (shaders, far terrain) or Performance. A Graphics
  button on the title screen brings the choice back.

## 0.0.165 (2026-12-09)

**All Clear 0.0.165: Wave 3, depth**

- **STEWARD learns.** Each relay hold answers how you won the last one: fight up close and Gunners take the
  substation roof; fight from range and Bulwarks lead; hold a team together and the squads split and flank.
  STEWARD tells you it noticed.
- **The Facility's alert level.** Being seen, loud work, a watcher shot and a pod broken open raise it, from
  calm to amber to red. At amber a squad comes to where you were last seen; at red the pod rooms seal behind
  shutters for half a minute. It falls again if you stay out of sight. Crew freed unseen aren't logged, and
  they help in the last fight.
- **STEWARD's ledger.** A screen in the Facility keeps count of your days, the nights the packs came, the
  nights they were called off, and what STEWARD sent Marian Colony about you.
- **Forged reports.** STEWARD's reports to the colony turn up as sheets in your base's cache: your own work,
  written up as a success. The Archive shelves them.
- **The first report is a choice.** Hopeful, wary or alarmed, and it moves Marian's readiness (+5, 0, −5).
  The colony answers in kind, and STEWARD remembers it in the last fight.
- **A Letter to Ana**, at the port, once you've met Noor. The Archive also gains its open questions, one per
  thing you've seen but don't yet understand.
- **Suit abilities.** A full Cradle set quiets every other block you break; Vigil feels for ore seams below
  and dims a Restless's notice; Sovereign makes STEWARD's figures misread you for a moment once the
  perimeter is down. The armour's tooltip names it.
- **Evidence.** Two holds of a kind on the Atlas (open country, underground, old places, the coast, the sky),
  the choir and the Elder are evidence. A warning to the colony that carries it can't be countered by STEWARD,
  spent once each.
- **Voiced bounties.** Six repeating bounties on the Bounties page, two each from STEWARD, Marian Colony and
  the crew: a second site, metal for the arrivals, a Caller killed before it calls, a new kind of hold, the
  crew's keepsakes (they turn up in the holds' chests), and a night's watch over a crew member.
- **Mission profiles.** "All Clear options..." on the Create World screen: Story (the nights with fewer
  teeth), Survivor (as made, the default) or Hunted (bigger packs, every blood moon a hunt, no sleeping
  through it). The perimeter is the same on all three. An opt-in Open toolbox takes the mod locks off; space
  and the MekaSuit still wait for the story. Ops can change a running world with /allclear_mission.
- **Comfort options.** Mods → All Clear → Config now opens: caption size and time, a speaker mark before each
  line, reduce flashes, reduce motion, and the readiness line.
- **STEWARD has a voice.** Two to four glass tones in the Recall motif; Marian's lines open with a radio
  click, the crew's with a helmet-radio double click.
- **The visor sound ring** (off by default): pips round the crosshair toward a Restless call, a sniff, a
  lunge, the Forgotten, a Custodian's windup or the perimeter's lock. The far call now comes from the way
  tonight's pack will.

## 0.0.164 (2026-12-09)

**All Clear 0.0.164: Wave 2, the middle of the game**

- **STEWARD's forces scale.** Facsimiles get tougher as the story goes on. Two new kinds guard the Facility:
  the Lineman, who walks to a relay's breaker and holds your override back while it works, and the Bulwark,
  bigger, slow to turn, behind a panel that turns blows from the front. Get round it, or bring an axe.
- **Machines make noise.** A loud factory brings the night's pack, and it goes for the loudest machine, led by a
  Burrower that cuts the shafts and pipes beside it. Cradlium baffles walled round a machine muffle it. Flood
  strips, fed with power, light the dark all night and keep the Restless back. Jade shows how loud a machine is.
- **A radio of my own, in three parts.** A Cradlium mast in chapter 3, a Vigilite tuning crystal in chapter 4,
  and a Keystone-band core from a rack of old military radios in the bunker archive in chapter 5. The
  long-range relay is made from all three plus fluix, and the objective card ticks them off as you go.
- **STEWARD's Offer.** The night after the survey beacon marks your base as the landing site, the Restless come
  for it in two waves, the second led by an Elder. STEWARD offers to send them away if it can put one of its
  people on your roof. Accept and nothing comes for that base again, but STEWARD reports to Marian Colony in your
  name. Refuse and hold out until dawn.
- **The crew are people.** Adeyemi, Voss, Castillo, Mori and Haddad each have their own voice, colour and name.
  Each says something when freed and talks when you use them; sneak and use to make them follow or stay. They
  react to your reports, recognise their patches, and argue at the Keystone for an ending. From chapter 3 a
  full Cradle suit picks up their looped beacons on the crew band at night, high up under open sky, and the
  fourth bearing marks the Facility. Settled at your base in the late game, each one does a daily job that
  speeds up one Keystone part.
- **STEWARD's bribes.** From chapter 6, an all-is-well report can come with one hard Keystone input you're still
  missing. Taking it raises launch readiness at once, and STEWARD's mark carries into everything crafted from it,
  up to the Keystone. A Keystone with STEWARD's work in it can't amend the directive.
- **The black box.** While All Clear is in testing it keeps a local play log in `allclear-blackbox` in your game
  folder: story steps, chapters, deaths, where you got stuck, and notes you add with `/allclear_note`. It holds
  player names and positions, but no chat. Nothing leaves your computer. `/allclear_blackbox` shows a summary;
  turn it off in `config/allclear-blackbox.toml`.

## 0.0.163 (2026-12-09)

**All Clear 0.0.163: Wave 1, the gate holds**

- **The perimeter is a gate.** The first shot never kills: it leaves you on half a heart, and the second one
  kills. The relays won't take an override until you've sent your first report from your own relay, so a Vigil
  suit alone no longer gets you in. Logging out inside the line doesn't reset the lock, and you can't set your
  spawn point inside it. Turn up too early and the title and STEWARD tell you to turn back.
- **The mods added on Dec 4 open with the story.** Wireless chargers at chapter 3; Cataclysm, Mystical
  Agriculture, Productive Bees, Hostile Neural Networks, Industrial Foregoing and Mob Grinding Utils at chapter 5;
  MFFS, Pylons and the AE2 add-ons at chapter 6; the Aether at chapter 8. The Interdiction Pylon is gone (it
  switched off the night), Mystical Agriculture's ores are off, and Potions Master is removed (its potions showed
  ores through walls). Story mobs can't be picked up in mob-capture items. No more emeralds in the reward crates.
- **Shaders and subtitles on from the first launch**, once only, so turning them off sticks. The spires' sounds
  now have their own subtitles.
- **Story.** Haddad, once freed, tells you what his log really said. The masked Forgotten are now part of the
  story: STEWARD's census, the truth you send home, Noor, and every ending.
- **Guidance.** Chapters 4 and 8 now have objective cards. At dusk in chapter 4, you'll hear singing from the
  direction of the nearest hold. Come back after half an hour away and you'll recall where you were. From the
  reveal on, Marian Colony's launch readiness shows on the visor and changes as it moves.

## 0.0.162 (2026-12-09)

**All Clear 0.0.162: the perimeter bites**

- **Harder lasers.** Each shot from STEWARD's spires now takes 90% of your max health, and the next one comes
  3 s later. At full health, the second shot kills. The first lock-on still gives a 3 s warning.
- **No Creative shortcut.** Getting into the Facility in Creative or Spectator while the perimeter is live no
  longer counts as getting past it. Back in Survival the spires still fire and the way in stays shut until all
  three relays are cut. Players who got in before the perimeter existed are still let alone.

## 0.0.161 (2026-12-09)

**All Clear 0.0.161: STEWARD's perimeter**

- **The Facility is defended.** Eight lattice spires ring it. Come within the line and they lock on, then a
  solid laser takes half your health. Stay, and another takes a quarter every 10 s. A red bar counts down to
  each shot, and a dashed red thread shows the aim. You can't heal while locked, and stepping out and back in
  keeps the count.
- **Cut the Feed.** Three relay substations out in the wilds power the spires, each under a beam of light in
  the sky. In a full Vigil suit, hit a relay's breaker and hold it for 20 s while waves of Facsimiles try to
  stop you. Each cut darkens the spires on that side and drops a relay log and two Hexium shards. All three
  bring the perimeter down. Nobody gets inside while it's live.
- **Story:** new STEWARD lines ("Not yet, please. Your crew are being made comfortable"), a title card at the
  line, your own thoughts after each cut, and a voice from the pods when the last relay falls. A new quest,
  "Cut the Feed", is in chapter 7, and the visor marks the nearest relay.
- **Fair:** 30 s of grace after a respawn. Gear from a perimeter death is moved to just outside the line.
  Explosions can't wreck spires or relays, and relays aren't built out at sea.
- **Skiff deck:** no trees grow over the deck, and the crew trail's flags stay off it.
- **Tests:** game tests for the beam's schedule, a parked lock, spawn protection, the relay overrides,
  sectors, the spires and death drops.

## 0.0.160 (2026-12-09)

**All Clear 0.0.160: fuel in a box**

- **Starter aircraft start empty.** The Kestrel and the survey flyer stand with empty boilers, so a Forgotten
  can't fly off in them before you've flown them yourself. Each has an orange shulker box beside it
  ("Kestrel Fuel", "Survey Flyer Fuel") holding a full box of coal: 27 stacks.
- **The Forgotten never touch a shulker box.** They won't rummage in one, placed or carried, so a shulker
  box is a safe place for the fuel you take out.
- **Empty-boiler hint.** The first time you board an aircraft with an empty boiler, you're told how to fuel
  it and where the starter aircraft keep theirs.
- **Tests:** the deck test checks both boilers are empty and both coal boxes are there, full, and off
  limits to the Forgotten.

## 0.0.159 (2026-12-09)

**All Clear 0.0.159: empty the tank instead of keys**

Aircraft keys are gone. Keeping an aircraft safe from the Forgotten is now about fuel.

- **No fuel, no theft.** A Forgotten only flies off in an aircraft with fuel in its boiler. Take the fuel
  out when you leave it, and nobody can take it. Boats and horses are unchanged.
- **Reminders.** Once the Forgotten can turn up (after the radio call, or from day 4), the first three
  times you step out of an aircraft with fuel still in it, you're told to take it out.
- **Jade** now shows "Fuel aboard" or "Boiler empty" when you look at an aircraft.
- **Removed:** the Aircraft Key item, its recipe, and the blank key in the starter aircraft's cargo. Keys
  in existing worlds disappear.
- The first-sighting thought and the bestiary entry now say to take the fuel out.
- **Tests:** an aircraft with an empty boiler is left alone; the reminder comes three times and never
  for an empty boiler; the theft tests fuel their Kestrels.

## 0.0.158 (2026-12-08)

**All Clear 0.0.158: the Forgotten, finished**

The last open items from the 0.0.157 reviews, checked in game.

- **The Restless hunt them too.** At dusk a Restless goes for a Forgotten as readily as for you, and the
  Forgotten run from them. A thief's scream brings any Restless within about 24 blocks.
- **Bestiary entry.** Seeing a Forgotten for the first time unlocks "The Forgotten" in the bestiary: what
  they are, what they take, how to catch a thief and get things back.
- **Jade shows aircraft locks.** Looking at an aircraft says whether it's locked with a key.
- **First meeting by theft.** If a stolen aircraft is how you first hear of the Forgotten, you get the
  thoughts about who they are before the one about the aircraft.
- **Tests:** a Restless-hunts-a-Forgotten test; the theft test checks the aircraft is still in the world
  after it's moved; vehicle-theft tests no longer drop their vehicles on each other's ground.

## 0.0.157 (2026-12-08)

**All Clear 0.0.157: the Forgotten, reviewed**

Five play reviews of 0.0.156 (a veteran, a systems designer, a first-time player, a fun-first streamer and
QA), and the changes they led to.

- **You can tell when you've been robbed.** A thief only creeps in while someone is within about 48 blocks,
  and you're told "Something is rummaging through a chest to the north-east". The lid is left open, a scrap
  of Torn Cloth sits where the stack was, and opening the chest says what went ("Someone's been in here: 8
  Bread gone").
- **They only take everyday things.** Never anything enchanted or rare, nothing that holds items, fluid or
  energy (storage cells, toolboxes, tanks, batteries), and a chest of only junk doesn't tempt them.
- **Catch them at it.** A thief being chased drops a piece of its haul every few seconds. A stolen aircraft
  spools up loudly for 3 seconds first: get to the door and you pull the thief out. Hit a thief in mid-air
  and it drifts down under slow falling while the aircraft glides down unharmed. Each thief takes one
  vehicle, once.
- **Getting it back.** A stolen vehicle is left at street level in the nearest ruins (boats in the water,
  horses tied to a post), with a smoking signal fire and a barrel holding what the thief stole. The owner
  hears about it wherever they are: "A masked stranger took your Kestrel, heading north-east. Look for
  signal smoke over the ruins that way."
- **Kinder, clearer.** Dogs chase thieves off and make them drop it, without hurting them; a dog sitting on
  guard counts as a lookout. A thief you spare sometimes leaves a small gift. The cries are muffled
  voices, shown as "Masked stranger: “Please, no!”". The first time you see them, a thought tells you who
  they are and what to do.
- **Keys make sense.** A plain right-click boards; sneak and right-click to cut a key or lock and unlock.
  The first time you board the Kestrel or the survey flyer, its blank key is handed to you. Friends can
  ride with whoever holds the key. Lose the key and the aircraft's last pilot can cut a new one (the old
  one stops fitting). Keys now show which aircraft they fit (#1A2B).
- **Fewer, later.** They don't turn up until after the radio call (or day 4), never right by a home, and
  about half as often.
- **Kestrel.** Touchdown is softer still, and its engines carry about 40 blocks instead of 16.
- **Fixes.** Theft no longer stalls the server searching for a town or loading a far chunk; spawns no
  longer stop after switching worlds; thunderstorms don't send them home in daytime; lids no longer stay
  open when a thief is interrupted; a reloaded thief still gets away; tied boats aren't stolen.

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
