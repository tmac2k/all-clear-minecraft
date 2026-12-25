package com.tmac2k.allclear.story;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.design.StewardArena;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Chapter 9, All Clear (game plan stage 10): the endings. Use the Keystone inside STEWARD's facility and
 * choose. Each ending is earned by what the player built and did, not picked from a list:
 * <ul>
 *   <li><b>Warn and leave</b>: you've told Marian the truth and you've left Earth once (needs both).</li>
 *   <li><b>Destroy STEWARD</b>: Mandate forged. A last defence first; then every Facsimile goes dark,
 *       including the ones who worked your base.</li>
 *   <li><b>Stay and fight</b>: Vesper forged. Earth reclaimed block by block; Marian comes home on your terms.</li>
 *   <li><b>The cure</b>: Concord forged, the Choir broken and the Restless seen mourning. You give what
 *       STEWARD wanted, on your terms: for a cure, not a new humanity.</li>
 *   <li><b>Amend the directive</b>: the Keystone itself. A genuine order; STEWARD obeys the Protocol's
 *       amendment clause.</li>
 *   <li><b>The launch</b> (once "too late"): Marian's launch readiness reaches the top after chapter 6. Not an
 *       ending: the colonists come down into STEWARD's hands, Leave closes, the Restless grow a step, and
 *       every ending after it answers for them.</li>
 * </ul>
 * Alloys count once forged (a story flag), not as items carried: the Keystone is made from them, so an
 * inventory check would grey out the very endings it opens. Endings need chapter 9 and the facility.
 * After any ending the world goes on.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = AllClear.MODID)
public final class Endings {
    private Endings() {}

    public static final String[] ALL = {"leave", "destroy", "fight", "cure", "amend"};
    /** Who speaks each of an ending's four lines: 0 you, 1 STEWARD, 2 Marian. */
    private static final java.util.Map<String, int[]> VOICES = java.util.Map.of(
            "leave", new int[] {0, 0, 2, 0},
            "destroy", new int[] {1, 0, 0, 0},
            "fight", new int[] {0, 1, 0, 0},
            "cure", new int[] {0, 1, 0, 0},
            "amend", new int[] {0, 1, 0, 1},
            "too_late", new int[] {2, 2, 1, 0});

    /**
     * A chosen ending is the end. The launch ("too late") is not: it happens to the world and the story goes
     * on (your decision, fun review r1 P0-2), so one player's reports can't end everyone else's game.
     */
    public static boolean ended(ServerPlayer p) {
        for (String e : ALL) if (Story.has(p, "ending_" + e)) return true;
        return false;
    }

    /** Marian launched in this world: the three thousand are coming down into STEWARD's hands. */
    public static boolean launched(net.minecraft.world.level.Level level) {
        return AllClearState.get(level).has("launched");
    }

    /** Every ending but Leave needs STEWARD there to answer: to fight it, bargain with it or order it. */
    static boolean needsSteward(String ending) {
        return !ending.equals("leave");
    }

    /** Someone in this world already destroyed STEWARD. */
    static boolean stewardGone(ServerPlayer p) {
        return AllClearState.get(p.level()).isStewardDestroyed();
    }

    public static boolean available(ServerPlayer p, String ending) {
        if (stewardGone(p) && ending.equals("destroy")) return true;   // already done, by someone in this world: it can be theirs too
        if (needsSteward(ending) && stewardGone(p)) return false;
        return switch (ending) {
            // Marian staying on Mars is gone once they've launched.
            case "leave" -> Story.has(p, "report_warned") && Story.has(p, "left_earth") && !launched(p.level());
            case "destroy" -> forged(p, "mandate");
            case "fight" -> forged(p, "vesper");
            case "cure" -> forged(p, "concord") && Story.has(p, "choir_broken") && (Story.has(p, "saw_mourning") || Seventh.cured(p));
            // The true ending is the hard one: everyone rescued, Marian told the truth, and STEWARD's own memo read.
            case "amend" -> Story.has(p, "crew_all") && Story.has(p, "report_warned") && Story.has(p, "directive_read")
                    && !StoryEvents.data(p).getBoolean("KeystoneSteward");   // D6: nothing of STEWARD's in it
            default -> false;
        };
    }

    /** Forged by this player, or by anyone in the world (a team, an autocrafter feeding a teammate). */
    static boolean forged(ServerPlayer p, String alloy) {
        return Story.has(p, "forged_" + alloy) || AllClearState.get(p.level()).has("forged_" + alloy);
    }

    /** Forging an alloy is remembered, so spending it on the Keystone keeps its ending open. */
    public static void onCrafted(ServerPlayer p, ItemStack made) {
        String alloy = made.is(StoryItems.MANDATE_INGOT.get()) ? "mandate" : made.is(StoryItems.VESPER_INGOT.get()) ? "vesper"
                : made.is(StoryItems.CONCORD_INGOT.get()) ? "concord" : null;
        if (alloy != null) AllClearState.get(p.level()).firstTime("forged_" + alloy);
        if (made.is(StoryItems.MANDATE_INGOT.get())) Story.award(p, "forged_mandate");
        if (made.is(StoryItems.VESPER_INGOT.get())) Story.award(p, "forged_vesper");
        if (made.is(StoryItems.CONCORD_INGOT.get())) Story.award(p, "forged_concord");
    }

    /** Using the Keystone. Inside the facility in chapter 9 it offers the endings; anywhere else it says where to go. */
    public static void useKeystone(ServerPlayer player) {
        if (ended(player)) {
            player.displayClientMessage(Component.translatable("message.allclear.keystone.spent").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (Hearing.again(player)) return;   // put away unanswered: STEWARD asks again
        if (defending(player)) {
            if (monolith(player)) keystoneInFight(player);
            return;
        }
        long now = player.level().getGameTime();
        var data = StoryEvents.data(player);
        if (now - data.getLong("LastKeystone") < 200 && data.contains("LastKeystone")) return;   // one offer at a time
        data.putLong("LastKeystone", now);
        if (AllClearState.get(player.level()).getChapter() < 9) {
            player.displayClientMessage(Component.translatable("message.allclear.keystone.early").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (!Story.has(player, "facility_entered") || !inFacility(player)) {
            player.displayClientMessage(Component.translatable("message.allclear.keystone.where").withStyle(ChatFormatting.GOLD), true);
            Thoughts.think(player, "keystone_where");
            return;
        }
        if (refuseBusy(player)) return;
        Story.award(player, "keystone_used");
        // D6: STEWARD's work in the Keystone you hold closes Amend.
        int marks = Math.max(Bribes.marks(player.getMainHandItem().is(StoryItems.KEYSTONE.get()) ? player.getMainHandItem() : ItemStack.EMPTY),
                Bribes.marks(player.getOffhandItem().is(StoryItems.KEYSTONE.get()) ? player.getOffhandItem() : ItemStack.EMPTY));
        data.putBoolean("KeystoneSteward", marks > 0);
        // D1: STEWARD remembers how the offer went; D6: and sees its own work.
        Thoughts.say(player, marks > 0 ? "steward_keystone_helped" : StewardOffer.accepted(player) ? "steward_keystone_watched"
                : StewardOffer.refused(player) ? "steward_keystone_held" : "steward_keystone", Thoughts.STEWARD);
        CrewTalk.keystone(player);   // C1: each freed crew member near argues for one ending
        Scenes.afterThoughts(player, 40, () -> offer(player));
    }

    public static boolean inFacility(ServerPlayer player) {
        var level = player.serverLevel();
        var facility = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Facility.FACILITY);
        return facility != null && level.structureManager().getStructureWithPieceAt(player.blockPosition(), facility).isValid();
    }

    /** The facility (its structure start's chunk) the player stands in, or null outside one. */
    @org.jetbrains.annotations.Nullable
    static Long facilityKey(ServerPlayer player) {
        var level = player.serverLevel();
        var facility = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Facility.FACILITY);
        if (facility == null) return null;
        var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), facility);
        return start.isValid() ? start.getChunkPos().toLong() : null;
    }

    /** The facility a defence was begun in (saved with it), else where the defender stands now. */
    @org.jetbrains.annotations.Nullable
    static Long defenceFacility(ServerPlayer p) {
        if (p.getPersistentData().contains(FACILITY_TAG)) return p.getPersistentData().getLong(FACILITY_TAG);
        return facilityKey(p);   // may be null: not in a ?: with a long, which would unbox it
    }

    /**
     * Multiplayer (review P1): another online player whose defence is running in the facility {@code asker} stands
     * in, or null. STEWARD answers one Keystone at a time; everyone else joins that fight.
     */
    @org.jetbrains.annotations.Nullable
    public static ServerPlayer answering(ServerPlayer asker) {
        return answering(asker, facilityKey(asker));
    }

    /** The same for a given facility key (tests: game-test facilities aren't registered structure starts). */
    @org.jetbrains.annotations.Nullable
    public static ServerPlayer answering(ServerPlayer asker, @org.jetbrains.annotations.Nullable Long here) {
        if (here == null) return null;
        for (ServerPlayer o : asker.server.getPlayerList().getPlayers()) {
            if (o == asker || o.level() != asker.level() || !defending(o) || ended(o)) continue;
            if (here.equals(defenceFacility(o))) return o;
        }
        return null;
    }

    /** Refuses a Keystone or a defence while someone else's is running here, and points the player at that fight. */
    static boolean refuseBusy(ServerPlayer player) {
        ServerPlayer o = answering(player);
        if (o == null) return false;
        player.sendSystemMessage(Component.translatable("message.allclear.keystone.busy", o.getDisplayName()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** A defence began: everyone else close by is told where it is, so they can join before the doors close. */
    static void callForHelp(ServerPlayer defender) {
        for (ServerPlayer o : defender.server.getPlayerList().getPlayers())
            if (o != defender && o.level() == defender.level() && !o.isSpectator() && o.distanceToSqr(defender) < HELP_RANGE * HELP_RANGE)
                o.sendSystemMessage(Component.translatable("message.allclear.defence.join", defender.getDisplayName()).withStyle(ChatFormatting.GOLD));
    }

    static final double HELP_RANGE = 64;

    static void offer(ServerPlayer player) {
        boolean gone = stewardGone(player);
        if (gone) player.sendSystemMessage(Component.translatable("ending.allclear.steward_gone").withStyle(ChatFormatting.GRAY));
        List<String> labels = new ArrayList<>(), details = new ArrayList<>(), commands = new ArrayList<>();
        for (String e : ALL) {
            boolean ok = available(player, e);
            labels.add("ending.allclear.choice." + e);
            details.add(ok ? "ending.allclear.hover." + e + (gone && e.equals("destroy") ? "_shared" : "") : "ending.allclear.needs."
                    + (gone && needsSteward(e) ? "steward_gone" : e.equals("leave") && launched(player.level()) ? "leave_launched" : e));
            commands.add(ok ? "allclear_ending " + e : "");      // no command: the button is grey, and says what it needs
        }
        com.tmac2k.allclear.network.StoryNetwork.sendChoice(player, new com.tmac2k.allclear.network.StoryNetwork.Choice("ending.allclear.prompt", labels, details, commands));
    }

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("allclear_ending")
                .then(Commands.argument("ending", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    String e = StringArgumentType.getString(ctx, "ending");
                    if (refuseBusy(p)) return 0;
                    if (needsSteward(e) && stewardGone(p) && !ended(p) && !available(p, e)) {
                        p.sendSystemMessage(Component.translatable("ending.allclear.steward_gone").withStyle(ChatFormatting.GRAY));
                        return 0;
                    }
                    if (!canChoose(p, e)) return 0;
                    choose(p, e);
                    return 1;
                })));
    }

    /** Everything the command checks: one ending, chosen in chapter 9, inside the facility, after using the Keystone. */
    static boolean canChoose(ServerPlayer p, String e) {
        return !ended(p) && !defending(p) && !Hearing.running(p) && Story.has(p, "keystone_used") && available(p, e)
                && AllClearState.get(p.level()).getChapter() >= 9 && inFacility(p) && answering(p) == null;
    }

    /** Plays an ending. */
    public static void choose(ServerPlayer player, String ending) {
        AllClear.LOGGER.info("[STORY] {} chose the ending: {}", player.getGameProfile().getName(), ending);
        StoryRecord.emit(player, "ending", "ending", ending);   // E S1
        // The two endings that fight go through STEWARD's last defence first (polish plan D, docs/steward-boss.md).
        if (ending.equals("destroy") && stewardGone(player)) { play(player, ending, true); return; }   // someone else won that fight
        if (ending.equals("destroy") || ending.equals("fight")) { lastDefence(player, ending); return; }   // "fight" is Stay and fight
        if (ending.equals("amend") && !Hearing.running(player)) { Hearing.begin(player); return; }   // C10: STEWARD contests three points first
        play(player, ending);
    }

    /** Squad members' tag (the owner's UUID) and the player's saved list of squad UUIDs. */
    static final String SQUAD_TAG = "allclear_squad", DEFENCE_TAG = "allclear_defence";

    static boolean defending(ServerPlayer p) {
        return p.getPersistentData().contains(DEFENCE_TAG);
    }

    /** Which fighting ending the defence leads to ("destroy" or "fight", Stay and fight). */
    static final String FIGHT_ENDING_TAG = "allclear_fight_ending";
    /** An older build's clock for the next wave: only cleared away now. */
    static final String NEXT_WAVE_TAG = "allclear_next_wave";
    /** The facility the defence runs in (its start chunk), so one Keystone is answered there at a time. */
    static final String FACILITY_TAG = "allclear_defence_facility";
    /** World time the player first stood in the hall unsealed: the doors wait for the others, up to SEAL_GRACE. */
    static final String GRACE_TAG = "allclear_seal_grace";
    public static final int SEAL_GRACE = 200;
    public static final double SEAL_NEAR = 32;

    /** Everything a defence keeps in player data besides its squad list. */
    static void clearDefence(ServerPlayer player) {
        var d = player.getPersistentData();
        for (String k : new String[] {DEFENCE_TAG, FIGHT_ENDING_TAG, NEXT_WAVE_TAG, FACILITY_TAG, GRACE_TAG, WITHDRAWN_TAG, Monolith.MONOLITH_TAG}) d.remove(k);
    }

    /** Forgets the world's death records for a squad, once its fight is over (they'd pile up in the save otherwise). */
    static void forgetSquad(ServerPlayer player, ListTag squad) {
        AllClearState state = AllClearState.get(player.level());
        for (Tag t : squad) {
            state.forgetOnce("squad_dead:" + t.getAsString());
            MISSING.remove(UUID.fromString(t.getAsString()));
        }
    }

    /** Stops STEWARD's fight music for this player (MUSIC_DRAGON on the music channel). */
    static void stopMusic(ServerPlayer player) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(SoundEvents.MUSIC_DRAGON.value().getLocation(), SoundSource.MUSIC));
    }
    /**
     * STEWARD's defence, increment 1 of the boss (docs/steward-boss.md v2): squads come in waves of
     * WAVE, each once the last is beaten (no clock), SQUAD_TOTAL in all, under a STEWARD boss bar.
     * Nodes, floor pulses, the Likenesses and the core follow in later increments.
     */
    public static final int SQUAD_TOTAL = 8, WAVE = 2, MAX_ALIVE = 6;
    /** Each fighting player's bar, rebuilt on login. */
    private static final java.util.Map<UUID, net.minecraft.server.level.ServerBossEvent> BARS = new java.util.HashMap<>();

    /** Before STEWARD goes dark (or is contained), it defends itself. Only real kills count. */
    static void lastDefence(ServerPlayer player, String ending) {
        if (defending(player) || refuseBusy(player)) return;
        // v3: the Directive Monolith in the vault, when this facility has one (every newer facility).
        Long here = facilityKey(player);
        if (Monolith.begin(player, ending)) {
            Thoughts.say(player, "steward_defend", Thoughts.STEWARD);
            player.getPersistentData().put(DEFENCE_TAG, new ListTag());
            player.getPersistentData().putString(FIGHT_ENDING_TAG, ending);
            if (here != null) player.getPersistentData().putLong(FACILITY_TAG, here);
            callForHelp(player);
            Story.award(player, "last_defence");
            return;
        }
        Thoughts.say(player, "steward_defend", Thoughts.STEWARD);
        StewardFight.music(player);
        player.getPersistentData().put(DEFENCE_TAG, new ListTag());
        player.getPersistentData().putString(FIGHT_ENDING_TAG, ending);
        Long facility = facilityKey(player);
        if (facility != null) player.getPersistentData().putLong(FACILITY_TAG, facility);
        callForHelp(player);
        spawnWave(player);
        // Phase 1: the wall's nodes, when the fight is in the hex hall; elsewhere STEWARD calls you there.
        if (!StewardFight.start(player)) Thoughts.say(player, "steward_come", Thoughts.STEWARD);
        Story.award(player, "last_defence");
        watchDefence(player.server, player.getUUID());
    }

    /** Up to WAVE more of STEWARD's people around the player, within the caps. */
    public static void spawnWave(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ListTag squad = player.getPersistentData().getList(DEFENCE_TAG, Tag.TAG_STRING);
        AllClearState state = AllClearState.get(level);
        int alive = 0;
        for (Tag t : squad) if (!state.has("squad_dead:" + t.getAsString())) alive++;
        int n = Math.min(WAVE, Math.min(SQUAD_TOTAL - squad.size(), MAX_ALIVE - alive));
        for (int i = 0; i < n; i++) {
            double a = (squad.size() + i) * Math.PI / 4;
            BlockPos at = QuietEarth.openFloor(level, player.blockPosition().offset((int) (Math.cos(a) * 9), 0, (int) (Math.sin(a) * 9)), 0, 4);
            if (at == null) at = player.blockPosition().offset((int) (Math.cos(a) * 6), 1, (int) (Math.sin(a) * 6));
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setPersistenceRequired();
            f.setTarget(player);
            f.getPersistentData().putString(SQUAD_TAG, player.getStringUUID());
            squad.add(StringTag.valueOf(f.getStringUUID()));
        }
        player.getPersistentData().put(DEFENCE_TAG, squad);
    }

    /** A squad member further off than this has lost its way: it is brought back to the player, or the next wave would never come. */
    static final double STRAY = 32;

    /** Checks in a row (two seconds each) a member can't be found in before somebody else comes in its place. It never counts as beaten. */
    static final int MISSING_CHECKS = 5;
    private static final java.util.Map<UUID, Integer> MISSING = new java.util.HashMap<>();

    static void gather(ServerPlayer player, ListTag squad) {
        if (!java.util.Objects.equals(defenceFacility(player), facilityKey(player))) return;   // out of the building: they wait inside
        ServerLevel level = player.serverLevel();
        AllClearState state = AllClearState.get(level);
        boolean gone = squad.removeIf(t -> {
            UUID id = UUID.fromString(t.getAsString());
            if (state.has("squad_dead:" + t.getAsString()) || level.getEntity(id) != null) { MISSING.remove(id); return false; }
            if (MISSING.merge(id, 1, Integer::sum) < MISSING_CHECKS) return false;
            MISSING.remove(id);
            return true;
        });
        if (gone) player.getPersistentData().put(DEFENCE_TAG, squad);
        for (Tag t : squad)
            if (level.getEntity(UUID.fromString(t.getAsString())) instanceof FacsimileEntity f && f.isAlive() && f.distanceToSqr(player) > STRAY * STRAY) {
                BlockPos at = QuietEarth.openFloor(level, player.blockPosition().offset(6, 0, 0), 0, 6);
                if (at == null) at = player.blockPosition();
                f.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                f.setTarget(player);
            }
    }

    /** The STEWARD bar: how much of its defence is down. */
    static void showBar(ServerPlayer player, int dead) {
        var bar = BARS.computeIfAbsent(player.getUUID(), k -> new net.minecraft.server.level.ServerBossEvent(
                Component.literal("STEWARD").withStyle(ChatFormatting.AQUA),
                net.minecraft.world.BossEvent.BossBarColor.WHITE, net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_6));
        if (!bar.getPlayers().contains(player)) bar.addPlayer(player);
        bar.setProgress(1F - Math.min(1F, dead / (float) SQUAD_TOTAL));
    }

    static void hideBar(UUID who) {
        var bar = BARS.remove(who);
        if (bar != null) bar.removeAllPlayers();
    }

    /** A squad member died (any cause): recorded with the world, so the count survives logouts and restarts. */
    public static void onSquadDeath(FacsimileEntity f) {
        if (f.level().isClientSide || !f.getPersistentData().contains(SQUAD_TAG)) return;
        AllClearState.get(f.level()).firstTime("squad_dead:" + f.getStringUUID());
    }

    /** Checks every two seconds; picked up again on login. A member that's merely unloaded is still alive. */
    /** Players with a defence watch running, so a quick relog doesn't start a second one. */
    private static final java.util.Set<UUID> WATCHING = new java.util.HashSet<>();

    static void watchDefence(MinecraftServer server, UUID who) {
        if (!WATCHING.add(who)) return;
        watchStep(server, who);
    }

    private static void watchStep(MinecraftServer server, UUID who) {
        Scenes.after(40, () -> {
            ServerPlayer player = server.getPlayerList().getPlayer(who);
            if (player != null && defending(player) && !player.isAlive()) { onPlayerDeath(player); return; }   // belt and braces
            if (player == null || !defending(player) || ended(player)) {
                WATCHING.remove(who);
                hideBar(who);
                long[] cells = SEALS.remove(who);
                if (player != null) Arena.open(player);
                else if (cells != null) Arena.open(server.overworld(), cells);
                return;
            }
            arenaStep(player);
            AllClearState state = AllClearState.get(server);
            ListTag squad = player.getPersistentData().getList(DEFENCE_TAG, Tag.TAG_STRING);
            int dead = 0;
            for (Tag t : squad) if (state.has("squad_dead:" + t.getAsString())) dead++;
            // Begun away from the wall: every 10 s, see whether the player has come to it.
            if (!StewardFight.active(player) && (player.serverLevel().getGameTime() / 40) % 5 == 0) StewardFight.start(player);
            StewardFight.step(player);
            boolean wall = StewardFight.active(player);
            showBar(player, wall ? StewardFight.bar(player, SQUAD_TOTAL) : dead);
            if (wall ? !StewardFight.done(player) : dead < SQUAD_TOTAL) {
                // The next wave comes when this one is beaten, however long that takes.
                if (dead >= squad.size() && squad.size() < SQUAD_TOTAL) spawnWave(player);
                else gather(player, squad);
                watchStep(server, who);
                return;
            }
            String ending = player.getPersistentData().getString(FIGHT_ENDING_TAG);
            if (ending.isEmpty()) ending = "destroy";   // a defence begun by an older build
            clearDefence(player);
            WATCHING.remove(who);
            hideBar(who);
            SEALS.remove(who);
            Arena.open(player);
            StewardFight.end(player);
            // With the wall down its people go dark where they stand (untagged first: no death records for them).
            for (Tag t : squad) if (player.serverLevel().getEntity(UUID.fromString(t.getAsString())) instanceof FacsimileEntity f) {
                f.getPersistentData().remove(SQUAD_TAG);
                f.kill();
            }
            forgetSquad(player, squad);
            if (ending.equals("destroy")) state.setStewardDestroyed(true);
            play(player, ending);
        });
    }

    /** Each fighting player's sealed cells, so a logout (no player to read) can still open them. */
    private static final java.util.Map<UUID, long[]> SEALS = new java.util.HashMap<>();

    /**
     * The hex hall is the arena: while you're inside it, its doorways stay sealed with hex panels (re-sealed if
     * broken); once you're out of it (left, died, logged out) or the fight ends, they open.
     */
    static void arenaStep(ServerPlayer player) {
        Arena arena = Arena.find(player);
        if (arena != null && arena.contains(player)) {
            // Review P1: the doors wait until everyone close by is in, or SEAL_GRACE has passed; outsiders are warned.
            if (!Arena.sealed(player)) {
                var d = player.getPersistentData();
                long now = player.serverLevel().getGameTime();
                List<ServerPlayer> out = outsiders(arena, player);
                if (!d.contains(GRACE_TAG)) {
                    d.putLong(GRACE_TAG, now);
                    for (ServerPlayer o : out)
                        o.sendSystemMessage(Component.translatable("message.allclear.arena.closing").withStyle(ChatFormatting.GOLD));
                }
                if (!out.isEmpty() && now - d.getLong(GRACE_TAG) < SEAL_GRACE) return;
            }
            if (arena.seal(player) > 0) {
                SEALS.put(player.getUUID(), player.getPersistentData().getLongArray(Arena.SEAL_TAG));
                Thoughts.say(player, "steward_sealed", Thoughts.STEWARD);
            }
            return;
        }
        player.getPersistentData().remove(GRACE_TAG);
        if (Arena.sealed(player)) {
            Arena.open(player);
            SEALS.remove(player.getUUID());
        }
    }

    /** Survival players within {@link #SEAL_NEAR} of the hall (horizontally, near its floors) who aren't inside it yet. */
    static List<ServerPlayer> outsiders(Arena arena, ServerPlayer defender) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer o : defender.server.getPlayerList().getPlayers()) {
            if (o == defender || o.level() != defender.level() || !o.isAlive() || o.isSpectator() || o.isCreative()) continue;
            if (arena.contains(o)) continue;
            BlockPos l = arena.local(o.blockPosition());
            int dx = Math.max(0, Math.max(StewardArena.X0 - l.getX(), l.getX() - StewardArena.X1));
            int dz = Math.max(0, Math.max(StewardArena.Z0 - l.getZ(), l.getZ() - StewardArena.Z1));
            if (l.getY() < -16 || l.getY() > StewardArena.H + 16) continue;
            if (dx * dx + dz * dz <= SEAL_NEAR * SEAL_NEAR) out.add(o);
        }
        return out;
    }

    /**
     * The player died during STEWARD's defence (fun review P0-1, P1-9): the fight resets. Its people withdraw, the
     * wall's nodes go back to sleep, the hall opens, and the Keystone can be used again to pick an ending. Nothing
     * ends while the player is dead.
     */
    public static void onPlayerDeath(ServerPlayer player) {
        if (!defending(player)) return;
        if (monolith(player)) return;   // the Monolith pauses itself and starts the phase again
        abortDefence(player);
        Thoughts.say(player, "steward_reset", Thoughts.STEWARD);
    }

    /**
     * The Keystone during a Monolith fight (review r3): if someone else took the fight over, you're out of it and free;
     * if your own fight is paused (you died and haven't stepped off the pad), it stands you down and opens the stairs.
     */
    public static void keystoneInFight(ServerPlayer player) {
        var core = Monolith.ownedBy(player);
        if (core == null) {
            var v = Monolith.locate(player);
            var there = v == null ? null : Monolith.core(player.serverLevel(), v);
            if (there != null && there.owner != null && !there.owner.equals(player.getUUID())) {
                clearDefence(player);
                player.displayClientMessage(Component.translatable("message.allclear.keystone.taken_over").withStyle(ChatFormatting.GOLD), true);
            }
            return;
        }
        if (Monolith.state(core) == Monolith.State.PAUSED) {
            abortDefence(player);
            player.displayClientMessage(Component.translatable("message.allclear.keystone.stood_down").withStyle(ChatFormatting.GOLD), true);
        } else player.displayClientMessage(Component.translatable("message.allclear.keystone.fighting").withStyle(ChatFormatting.GRAY), true);
    }

    /** Drops the defence without an ending, and puts the hall back as it was. */
    public static void abortDefence(ServerPlayer player) {
        AllClear.LOGGER.info("[STORY] {}'s fight with STEWARD reset", player.getGameProfile().getName());
        if (monolith(player)) {
            var core = Monolith.ownedBy(player);
            if (core != null) Monolith.abort(core);
        }
        ListTag squad = player.getPersistentData().getList(DEFENCE_TAG, Tag.TAG_STRING);
        for (Tag t : squad)
            if (player.serverLevel().getEntity(UUID.fromString(t.getAsString())) instanceof FacsimileEntity f && f.isAlive()) {
                f.getPersistentData().remove(SQUAD_TAG);   // withdrawn, not killed: no credit
                f.discard();
            }
        StewardFight.reset(player);
        forgetSquad(player, squad);
        clearDefence(player);
        WATCHING.remove(player.getUUID());
        hideBar(player.getUUID());
        SEALS.remove(player.getUUID());
        Arena.open(player);
        stopMusic(player);
        StoryEvents.data(player).remove("LastKeystone");
    }

    /** On login: a last defence that was under way carries on, and the squad withdrawn at logout comes back. */
    public static void resume(ServerPlayer player) {
        if (!defending(player) || ended(player)) return;
        if (monolith(player)) {
            // Someone else took this fight over while we were away: we're out of it, free to use the Keystone again.
            var v = Monolith.locate(player);
            var core = v == null ? null : Monolith.core(player.serverLevel(), v);
            if (core != null && core.owner != null && !core.owner.equals(player.getUUID())) clearDefence(player);
            return;   // the tower in the vault keeps its own state
        }
        if (player.getPersistentData().getBoolean(WITHDRAWN_TAG)) {
            player.getPersistentData().remove(WITHDRAWN_TAG);
            spawnWave(player);
        }
        watchDefence(player.server, player.getUUID());
    }

    /** Set at logout when the squad was stood down, so login brings a wave straight back. */
    static final String WITHDRAWN_TAG = "allclear_squad_withdrawn";

    /**
     * Logout mid-defence (review P2): the squad doesn't wander the facility hunting nobody. The ones still standing
     * are stood down (no kill credit, and off the squad list so later waves replace them); the dead stay counted.
     * {@link #resume} sends a wave in when the player is back.
     */
    public static int withdrawSquad(ServerPlayer player) {
        if (!defending(player)) return 0;
        ListTag squad = player.getPersistentData().getList(DEFENCE_TAG, Tag.TAG_STRING);
        AllClearState state = AllClearState.get(player.level());
        ListTag kept = new ListTag();
        int withdrawn = 0;
        for (Tag t : squad) {
            if (!state.has("squad_dead:" + t.getAsString())
                    && player.serverLevel().getEntity(UUID.fromString(t.getAsString())) instanceof FacsimileEntity f && f.isAlive()) {
                f.getPersistentData().remove(SQUAD_TAG);
                f.discard();
                withdrawn++;
                continue;
            }
            kept.add(t);
        }
        player.getPersistentData().put(DEFENCE_TAG, kept);
        player.getPersistentData().remove(NEXT_WAVE_TAG);
        player.getPersistentData().remove(GRACE_TAG);
        player.getPersistentData().putBoolean(WITHDRAWN_TAG, true);
        return withdrawn;
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && defending(player) && !monolith(player)) withdrawSquad(player);
        if (event.getEntity() instanceof ServerPlayer player) Hearing.abort(player);   // C10
    }

    static void clearAll() {
        Hearing.clearAll();   // C10
        BARS.values().forEach(b -> b.removeAllPlayers());
        BARS.clear();
        SEALS.clear();
        WATCHING.clear();   // the defence itself lives in player data and the world's saved state
    }

    /** This player's defence is the Monolith fight in the vault. */
    static boolean monolith(ServerPlayer p) {
        return p.getPersistentData().getBoolean(Monolith.MONOLITH_TAG);
    }

    /** The Monolith fight ended (destroyed or contained): the defence is over and the ending plays. */
    static void monolithDone(ServerPlayer player, String ending) {
        clearDefence(player);
        if (ending.equals("destroy")) AllClearState.get(player.level()).setStewardDestroyed(true);
        play(player, ending);
    }

    /** Lines, then the title, then the ending is recorded. */
    public static void play(ServerPlayer player, String ending) {
        play(player, ending, false);
    }

    /** With {@code shared}, STEWARD was already dark: the two lines of its going are the player's own, looking at what is left. */
    static void play(ServerPlayer player, String ending, boolean shared) {
        ServerLevel level = player.serverLevel();
        stopMusic(player);   // the fight is over: its score doesn't run under the ending
        Story.award(player, "ending_" + ending);
        Story.award(player, "the_end");
        com.tmac2k.allclear.network.StoryNetwork.sendReadiness(player, 0);   // the readiness line hides after your own ending
        facilityLights(player, ending);
        com.tmac2k.allclear.sky.Canopy.ending(player, ending);   // and the ring in the sky
        int[] voices = VOICES.getOrDefault(ending, new int[] {0, 0, 0, 0});
        for (int i = 0; i < voices.length; i++) {
            boolean after = shared && i < 2;
            Thoughts.speak(player, after ? "ending_destroy_" + (i + 1) + "_shared" : lineKey(player, ending, i + 1), after ? Thoughts.SELF : voices[i]);
        }
        if (ending.equals("amend")) for (String l : Hearing.endingLines(player)) Thoughts.speak(player, l, Thoughts.STEWARD);   // C10: what it kept
        CrewTalk.endingLine(player, ending);   // C1: the one who argued for it
        Adam.endingLine(player, ending);   // 8.3: Amend and the cure if he's beside you; Destroy if you killed or left him
        // After a launch, every ending also answers for the three thousand who came down.
        if (launched(level)) Thoughts.speak(player, "ending_" + ending + "_launched", 0);
        // The masked ones were never on its census; every ending answers for them too (thoughts, but STEWARD's on Amend).
        if (!ending.equals("too_late") && Story.has(player, "forgotten_seen"))
            Thoughts.speak(player, "ending_" + ending + "_forgotten", ending.equals("amend") ? Thoughts.STEWARD : Thoughts.SELF);
        // And, if you met them, for the people it grew and left waiting in the villages.
        if (!ending.equals("too_late") && Story.has(player, "first_settlers_seen"))
            Thoughts.speak(player, "ending_" + ending + "_first_settlers", ending.equals("amend") ? Thoughts.STEWARD : Thoughts.SELF);
        Seventh.afterEnding(player, ending);   // the Seventh calmed: one more line on the cure
        // Stage 16: the story ends at Mars. The Keystone is the decision; Marian's launch window and the last night
        // come next, and the ALL CLEAR title plays at the homecoming (FlightHome.title).
        FlightHome.owe(player, ending);
        Scenes.afterThoughts(player, 60, () -> FlightHome.begin(player, ending));
    }

    /** Blocks a wave of the ending's light change crosses (ring width), and ticks between waves. */
    static final int LIGHT_WAVE = 8, LIGHT_WAVE_TICKS = 12;
    /** Chunk sections the light gather reads per tick, so a whole facility never lands in one tick. */
    static final int SCAN_PER_TICK = 6;

    /**
     * The ending lands in the world (fun review backlog 14, polish plan D4): spreading out from the player in rings,
     * the facility's lights change. Destroy: they go out room by room (strips and lanterns dark, the hidden light
     * gone). Stay and fight: STEWARD's cyan turns the Pilgrim's orange. Amend: plain white. The cure: warm white.
     * Warn and leave changes nothing; you left.
     * <p>
     * Review P1/P2: the facility's own light cells are gathered once, a few chunk sections a tick, and then changed
     * ring by ring from that list. A player's sea lantern isn't the facility's (see {@link #facilityLantern}), and
     * while someone else's fight runs in the hex hall its lights are left alone. Returns how many rings.
     */
    public static int facilityLights(ServerPlayer player, String ending) {
        if (ending.equals("leave") || ending.equals("too_late")) return 0;
        ServerLevel level = player.serverLevel();
        var facility = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Facility.FACILITY);
        if (facility == null) return 0;
        var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), facility);
        if (!start.isValid()) return 0;
        var box = start.getBoundingBox();
        BlockPos c = player.blockPosition();
        UUID who = player.getUUID();
        Arena frame = Arena.find(player);
        boolean hallBusy = answering(player) != null;
        int reach = 0;
        for (int x : new int[] {box.minX(), box.maxX()}) for (int z : new int[] {box.minZ(), box.maxZ()})
            reach = Math.max(reach, (int) Math.ceil(Math.sqrt((x - c.getX()) * (double) (x - c.getX()) + (z - c.getZ()) * (double) (z - c.getZ()))));
        int waves = reach / LIGHT_WAVE + 1;
        // The gather: every chunk section the facility touches, SCAN_PER_TICK a tick.
        List<long[]> sections = new ArrayList<>();
        for (int sx = box.minX() >> 4; sx <= box.maxX() >> 4; sx++)
            for (int sz = box.minZ() >> 4; sz <= box.maxZ() >> 4; sz++)
                for (int sy = box.minY() >> 4; sy <= box.maxY() >> 4; sy++) sections.add(new long[] {sx, sy, sz});
        List<List<BlockPos>> rings = new ArrayList<>();
        for (int w = 0; w < waves; w++) rings.add(new ArrayList<>());
        int scanTicks = (sections.size() + SCAN_PER_TICK - 1) / SCAN_PER_TICK;
        for (int t = 0; t < scanTicks; t++) {
            final List<long[]> slice = sections.subList(t * SCAN_PER_TICK, Math.min(sections.size(), (t + 1) * SCAN_PER_TICK));
            Scenes.after(1 + t, () -> {
                for (long[] s : slice)
                    for (BlockPos p : gather(level, box, (int) s[0], (int) s[1], (int) s[2], ending, frame, hallBusy)) {
                        double d = Math.sqrt(p.distToCenterSqr(c.getX() + 0.5, p.getY() + 0.5, c.getZ() + 0.5));
                        rings.get(Math.min(waves - 1, (int) (d / LIGHT_WAVE))).add(p);
                    }
            });
        }
        for (int w = 0; w < waves; w++) {
            final List<BlockPos> ring = rings.get(w);
            Scenes.after(scanTicks + 2 + w * LIGHT_WAVE_TICKS, () -> {
                BlockPos near = changeRing(level, ring, ending, level.getServer().getPlayerList().getPlayer(who));
                // The sound of the lights going: from the changed cell nearest the player, so it comes from the room.
                if (near != null && ending.equals("destroy"))
                    level.playSound(null, near, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 0.5F);
            });
        }
        return waves;
    }

    /** A cell of the facility's light this ending changes. */
    static boolean changes(ServerLevel level, BlockPos p, BlockState s, String ending) {
        if (ending.equals("destroy"))
            return s.getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock || s.is(Blocks.LIGHT)
                    || (s.is(Blocks.SEA_LANTERN) && facilityLantern(level, p));
        return s.is(ModBlocks.LIGHT_STRIPS.get("cyan").get());
    }

    /**
     * Whether a sea lantern is the facility's: the facility only sets them in its own casing (black concrete, glossy
     * panel, cyan glass, STEWARD's hex blocks, its terracotta and white frames), so one with none of that beside it is
     * a player's. Another lantern beside it doesn't count (a player's lantern next to the facility's).
     */
    static boolean facilityLantern(ServerLevel level, BlockPos p) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            BlockState n = level.getBlockState(p.relative(d));
            if (FacilityLife.wall(n) || n.is(Blocks.CYAN_STAINED_GLASS) || n.is(Blocks.WHITE_CONCRETE)
                    || n.is(ModBlocks.STEWARD_HEX_NODE.get()) || n.is(ModBlocks.STEWARD_HEX_PANEL.get())) return true;
        }
        return false;
    }

    /** One chunk section's share of the gather (clipped to the facility's box); skips unloaded and empty sections. */
    static List<BlockPos> gather(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox box, int sx, int sy, int sz,
                                 String ending, @org.jetbrains.annotations.Nullable Arena frame, boolean hallBusy) {
        List<BlockPos> out = new ArrayList<>();
        if (!level.hasChunk(sx, sz)) return out;
        var chunk = level.getChunk(sx, sz);
        int idx = chunk.getSectionIndexFromSectionY(sy);
        if (idx < 0 || idx >= chunk.getSectionsCount()) return out;
        var section = chunk.getSection(idx);
        if (section.hasOnlyAir()) return out;
        var cyan = ModBlocks.LIGHT_STRIPS.get("cyan").get();
        boolean destroy = ending.equals("destroy");
        if (!section.maybeHas(s -> destroy
                ? s.getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock || s.is(Blocks.LIGHT) || s.is(Blocks.SEA_LANTERN)
                : s.is(cyan))) return out;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            p.set((sx << 4) + x, (sy << 4) + y, (sz << 4) + z);
            if (!box.isInside(p)) continue;
            BlockState s = section.getBlockState(x, y, z);
            if (!changes(level, p, s, ending)) continue;
            if (hallBusy && frame != null) {
                BlockPos l = frame.local(p);
                if (StewardArena.inHall(l.getX(), l.getY(), l.getZ())) continue;   // someone else's fight is using it
            }
            out.add(p.immutable());
        }
        return out;
    }

    /** One ring: changes what is still there to change; returns the changed cell nearest the player (or any), or null. */
    @org.jetbrains.annotations.Nullable
    static BlockPos changeRing(ServerLevel level, List<BlockPos> ring, String ending, @org.jetbrains.annotations.Nullable ServerPlayer player) {
        var to = switch (ending) {
            case "fight" -> ModBlocks.LIGHT_STRIPS.get("orange").get();
            case "amend" -> ModBlocks.LIGHT_STRIPS.get("white").get();
            case "cure" -> ModBlocks.LIGHT_STRIPS.get("warm_white").get();
            default -> null;
        };
        BlockPos near = null;
        double best = Double.MAX_VALUE;
        for (BlockPos p : ring) {
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (ending.equals("destroy")) {
                if (s.getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock)
                    Monolith.put(level, p, s.getFluidState().isEmpty() ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2);
                else if (s.is(Blocks.SEA_LANTERN)) Monolith.put(level, p, Blocks.BLACK_CONCRETE.defaultBlockState(), 2);
                else if (s.is(Blocks.LIGHT)) Monolith.put(level, p, Blocks.AIR.defaultBlockState(), 2);
                else continue;
            } else if (to != null && s.is(ModBlocks.LIGHT_STRIPS.get("cyan").get())) {
                Monolith.put(level, p, to.withPropertiesOf(s), 2);
            } else continue;
            double d = player != null && player.level() == level ? player.distanceToSqr(p.getCenter()) : 0;
            if (near == null || d < best) { near = p; best = d; }
        }
        return near;
    }

    /** Some lines depend on what the player actually did. */
    static String lineKey(ServerPlayer p, String ending, int n) {
        String key = "ending_" + ending + "_" + n;
        if (ending.equals("too_late") && n == 4 && Story.has(p, "report_warned")) return key + "_warned";
        if (ending.equals("too_late") && n == 4 && StoryEvents.data(p).getInt("Reports_hold") > 0 && StoryEvents.data(p).getInt("Reports_well") == 0) return key + "_held";
        if (ending.equals("destroy") && n == 3 && !Story.has(p, "base_settlers")) return key + "_alone";
        return key;
    }

    /** The launch has happened in this world: anyone who knows Marian lives it, now or when they next log in. */
    public static void lateArrivals(ServerPlayer p) {
        if (launched(p.level()) && !Story.has(p, "ending_too_late") && !ended(p) && !defending(p) && Story.has(p, "marian_contact")) launch(p);
    }

    /**
     * The launch, as a scene and not an ending: Marian's lines, STEWARD's welcome, your answer, and a title.
     * The advancement keeps its old id ({@code ending_too_late}) so quests, the port and saves still read it.
     */
    static void launch(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Story.award(player, "ending_too_late");
        int[] voices = VOICES.get("too_late");
        for (int i = 0; i < voices.length; i++) Thoughts.speak(player, lineKey(player, "too_late", i + 1), voices[i]);
        Thoughts.speak(player, "launch_after", 0);
        Scenes.afterThoughts(player, 40, () -> {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(30, 100, 50));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("ending.allclear.subtitle.too_late").withStyle(ChatFormatting.GRAY)));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("story.allclear.launch.title").withStyle(ChatFormatting.RED)));
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 0.5F);
            Motif.play(player, Motif.Variant.END_DARK);
            Scenes.after(player, 60, () -> MusicCues.ending(player, true));
            Scenes.after(player, 160, () -> player.sendSystemMessage(Component.translatable("story.allclear.launch.after").withStyle(ChatFormatting.GRAY)));
        });
    }

    /** Marian's launch readiness hit the top before the truth got out: they launch (from {@link OwnVoice}). */
    static void tooLate(MinecraftServer server) {
        if (AllClearState.get(server).getChapter() >= 6) AllClearState.get(server).firstTime("launched");
        for (ServerPlayer p : server.getPlayerList().getPlayers()) com.tmac2k.allclear.network.StoryNetwork.sendReadiness(p, 0);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // Only those who reached Marian live this ending; nobody else's story is hijacked by it.
            if (ended(p) || defending(p) || !Story.has(p, "marian_contact") || AllClearState.get(server).getChapter() < 6) continue;
            if (Story.has(p, "ending_too_late")) continue;
            AllClear.LOGGER.info("[STORY] the launch, for {}", p.getGameProfile().getName());
            launch(p);
        }
    }
}
