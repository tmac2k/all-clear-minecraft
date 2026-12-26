package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.BlankEntity;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Chapter 7, The Facility (game plan stage 8): STEWARD's megastructure. Getting in, the growth
 * chambers full of Blanks, the map room that marks the player's own bases as landing sites (Twist 3),
 * freeing the crew one pod at a time (each has something to say), and the Likeness, a Facsimile
 * wearing the player's face and gear, which STEWARD sends the moment the first pod breaks.
 */
public final class Facility {
    private Facility() {}

    static final ResourceKey<Structure> FACILITY = ResourceKey.create(Registries.STRUCTURE, AllClear.id("facility"));

    /** Every second, from {@link StoryEvents}. */
    static void tick(ServerPlayer player, ServerLevel level) {
        if (player.tickCount % 60 != 0) return;
        var facility = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(FACILITY);
        if (facility == null || !level.structureManager().getStructureWithPieceAt(player.blockPosition(), facility).isValid()) return;
        boolean steward = !com.tmac2k.allclear.world.AllClearState.get(level).isStewardDestroyed();
        // A teammate who was away when the fifth pod opened still gets the credit.
        if (!Story.has(player, "crew_all") && Story.has(player, "facility_entered")) {
            var st = com.tmac2k.allclear.world.AllClearState.get(level);
            int out = 0;
            for (int v = 1; v <= 5; v++) if (st.has("crew_freed:" + v)) out++;
            if (out >= 5) Story.award(player, "crew_all");
        }
        // The lattice field: without a Vigil suit nothing here counts, and it burns (SuitGates).
        Monolith.ensure(player);   // v3: the arena and the tower in the vault
        FacilityHardware.ensure(player);   // and STEWARD's hardware in the other rooms
        // STEWARD's perimeter still live: however they got past the spires, nothing in here counts yet. Checked before the
        // field, so an early player hears STEWARD's "You're early", not only the suit line (the field still burns them).
        if (steward && FacilityDefenses.blocksEntry(player, level)) {
            Thoughts.say(player, "steward_perimeter_inside", Thoughts.STEWARD);   // once: why nothing in here answers
            SuitGates.facility(player);
            return;
        }
        if (steward && !SuitGates.facility(player)) return;
        boolean exempt = player.isCreative() || player.isSpectator();
        if (!exempt) FacilityDefenses.clearSkipped(player);   // in for real: survival, past a down line or none at all
        if (Story.award(player, "facility_entered")) {
            // A creative visit past a live perimeter starts the story, but the spires still count once in survival.
            if (exempt && steward && !FacilityDefenses.down(level)) FacilityDefenses.markSkipped(player);
            Thoughts.think(player, "facility");
            if (steward) Thoughts.say(player, FacilityDefenses.cutCount(level) > 0 ? "steward_facility_forced" : "steward_facility", Thoughts.STEWARD);
        }
        if (steward && !exempt) likenessOwed(player);
        if (!Story.has(player, "blanks_seen") && !level.getEntitiesOfClass(BlankEntity.class, player.getBoundingBox().inflate(12)).isEmpty()) {
            Story.award(player, "blanks_seen");
            Thoughts.think(player, "blanks");
            if (steward) Thoughts.say(player, "steward_blanks", Thoughts.STEWARD);
        }
        if (!Story.has(player, "map_room")) {
            for (BlockPos p : BlockPos.betweenClosed(player.blockPosition().offset(-6, -3, -6), player.blockPosition().offset(6, 4, 6))) {
                if (level.getBlockState(p).is(ModBlocks.HOLOGRAM_LAND.get())) {
                    // The realisation first, then STEWARD; its confession about the seat is a beat of its own, later.
                    Story.award(player, "map_room");
                    Thoughts.think(player, "map_room");
                    if (steward) Thoughts.say(player, "steward_map", Thoughts.STEWARD);
                    if (steward && StewardOffer.accepted(player)) Scenes.afterThoughts(player, 120, () -> Thoughts.say(player, "steward_map_watched", Thoughts.STEWARD));
                    if (steward) Scenes.afterThoughts(player, 200, () -> Thoughts.say(player, "steward_left_you", Thoughts.STEWARD));
                    break;
                }
            }
        }
        // Once STEWARD has had its say in the map room: this visit is over, and there will be another.
        if (steward && workDone(player) && Thoughts.had(player, "steward_left_you") && Thoughts.idle(player)) Thoughts.think(player, "facility_done");
    }

    /**
     * Everything the first visit is for is done (the Likeness, the growth chambers, the map room), and the story hasn't
     * moved on to the End yet: the moment to say that STEWARD itself waits for another day. Public for the tests.
     */
    public static boolean workDone(ServerPlayer p) {
        return Story.has(p, "likeness_down") && Story.has(p, "blanks_seen") && Story.has(p, "map_room") && !Story.has(p, "debris_ring");
    }

    /** Crew names by face (variant 1-5), for the line that introduces each one as they come out. */
    static final String[] CREW = {"", "adeyemi", "voss", "castillo", "mori", "haddad"};

    /**
     * Haddad, freed: the captain's log you found ends "Don't trust the dark". He wrote "the lights": STEWARD corrected one
     * word, the one that would have kept you away from the settlement. Only if you read the log; otherwise he just says
     * what he wrote. Public for the tests.
     */
    public static void haddad(ServerPlayer player) {
        if (!Story.has(player, "read_log")) {
            Thoughts.speak(player, "crew_haddad_freed_alt", Thoughts.crew(5));
            return;
        }
        Thoughts.speak(player, "crew_haddad_freed", Thoughts.crew(5));
        Thoughts.speak(player, "crew_haddad_freed_2", Thoughts.crew(5));
        Thoughts.speak(player, "haddad_log", Thoughts.SELF);
        if (!com.tmac2k.allclear.world.AllClearState.get(player.server).isStewardDestroyed())
            Thoughts.speak(player, "steward_haddad_log", Thoughts.STEWARD);
        Story.award(player, "haddad_log");
    }

    /**
     * A crew member stumbles out of a broken pod (from {@link CrewEntity}). Who they are depends on the
     * pod; what they say depends on how many are out, so the story reads in order whoever comes first.
     * The count is the world's, so in a team every rescue counts for everyone.
     */
    public static void onCrewFreed(ServerPlayer player, CrewEntity crew) {
        int n = Math.max(1, Math.min(5, crew.getVariant()));
        var state = com.tmac2k.allclear.world.AllClearState.get(player.level());
        if (!state.firstTime("crew_freed:" + n)) {   // that face is already out (a second pod of the same crew)
            Story.award(player, "crew_freed");
            if (!Story.has(player, "likeness_met")) likeness(player);
            return;
        }
        FacilityHardware.podFreed(player, n);   // that pod's rack drops to standby
        int count = 0;
        for (int v = 1; v <= 5; v++) if (state.has("crew_freed:" + v)) count++;
        for (ServerPlayer p : player.serverLevel().getEntitiesOfClass(ServerPlayer.class, crew.getBoundingBox().inflate(32))) {
            Story.award(p, "crew_freed");
        }
        Story.award(player, "crew_freed");
        CrewTalk.freed(player, n, count);   // C1: who they are, and what they say
        FacilityAlert.onCrewFreed(player, n);   // B3: freed unseen, unlogged
        StoryEvents.data(player).putInt("CrewFreed", count);
        if (count >= 5) {
            for (ServerPlayer p : player.server.getPlayerList().getPlayers()) if (Story.has(p, "facility_entered")) Story.award(p, "crew_all");
            Story.award(player, "crew_all");
        }
        if (!Story.has(player, "likeness_met")) likeness(player);   // retried on the next pod if there was no room
    }

    /** The nearest Likeness still standing, or null. */
    @org.jetbrains.annotations.Nullable
    static FacsimileEntity likenessNear(ServerPlayer p) {
        FacsimileEntity best = null;
        for (var f : p.serverLevel().getEntitiesOfClass(FacsimileEntity.class, p.getBoundingBox().inflate(96), f -> f.isAlive() && f.getPersistentData().getBoolean("allclear_likeness")))
            if (best == null || f.distanceToSqr(p) < best.distanceToSqr(p)) best = f;
        return best;
    }

    /**
     * The card sends a player to the pods room for their Likeness. If a friend broke every pod, or put it down while
     * they were away, there would be nothing there and nothing to break: so it comes when they walk in.
     */
    static void likenessOwed(ServerPlayer p) {
        if (Story.has(p, "likeness_down") || !Story.has(p, "crew_all")) return;
        Arena arena = Arena.find(p);
        if (arena == null || likenessNear(p) != null) return;
        var r = com.tmac2k.allclear.worldgen.design.Facility.PODS;
        BlockPos at = arena.world((r.x0() + r.x1()) / 2, 0, (r.z0() + r.z1()) / 2);
        if (at.closerThan(p.blockPosition(), 9)) likeness(p);
    }

    /** The Likeness: a Facsimile with your face, your name, your armour and your weapon. */
    public static final float LIKENESS_HEALTH = 160;

    static void likeness(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (com.tmac2k.allclear.world.AllClearState.get(level).isStewardDestroyed()) return;
        BlockPos spot = QuietEarth.openFloor(level, player.blockPosition(), 8, 14);
        if (spot == null) return;
        FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, spot, MobSpawnType.EVENT);
        if (f == null) return;
        f.setRole(FacsimileEntity.Role.SQUAD);
        f.setCustomName(player.getName().copy());
        f.setCustomNameVisible(true);
        f.getPersistentData().putBoolean("allclear_likeness", true);
        f.getPersistentData().putUUID("allclear_likeness_of", player.getUUID());
        // Your armour, so it looks like you; an iron sword, so a late-game weapon copied 1:1 can't one-shot you.
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            f.setItemSlot(slot, player.getItemBySlot(slot).copy());
            f.setDropChance(slot, 0F);
        }
        f.setItemSlot(EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        f.setDropChance(EquipmentSlot.MAINHAND, 0F);
        var hp = f.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(LIKENESS_HEALTH);   // B1: the chapter 7 mini-boss, four or five Vigil swings
        f.setHealth(LIKENESS_HEALTH);
        f.setPersistenceRequired();
        f.setTarget(player);
        Story.award(player, "likeness_met");
        Thoughts.say(player, "steward_likeness", Thoughts.STEWARD);
        Thoughts.think(player, "likeness");
        AllClear.LOGGER.info("[STORY] the Likeness for {} at {}", player.getGameProfile().getName(), spot);
    }

    /** The Likeness fell (from {@link StoryEvents}'s death hook): Hexium spills out. */
    public static void onLikenessDown(ServerLevel level, FacsimileEntity f) {
        f.spawnAtLocation(new net.minecraft.world.item.ItemStack(StoryItems.HEXIUM_SHARD.get(), 6));
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, f.getBoundingBox().inflate(32))) {
            if (Story.award(p, "likeness_down")) Thoughts.think(p, "likeness_down");
        }
        // Whoever's face it wore gets the credit however far off they were: it only ever comes once.
        if (f.getPersistentData().hasUUID("allclear_likeness_of")) {
            ServerPlayer of = level.getServer().getPlayerList().getPlayer(f.getPersistentData().getUUID("allclear_likeness_of"));
            if (of != null && Story.award(of, "likeness_down")) Thoughts.think(of, "likeness_down");
        }
    }

    static Component name(ServerPlayer p) {
        return p.getName();
    }
}
