package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;

/**
 * Chapter 4, The Quiet Earth (game plan stage 4): the holds the Restless built in forty years (When
 * Dungeons Arise's structures), the Vigilite lens, and the Choir, a ring of Restless bound to a
 * glowing heart. Entering any hold is a story event, and each kind of hold is its own event for the
 * Atlas.
 */
public final class QuietEarth {
    private QuietEarth() {}

    static final String WDA = "dungeons_arise";
    /** How far the lens shows the Restless. */
    static final int LENS_RANGE = 24;
    /** Kinds of hold in the Atlas. */
    static final int ATLAS_HOLDS = 29;
    /** Every heart grown for a player and, from 0.0.187 and older, the only one they got. */
    private static final String CHOIR_HEARTS = "ChoirHearts", CHOIR_HEART = "ChoirHeart";

    /** Every second, from {@link StoryEvents}. */
    static void tick(ServerPlayer player, ServerLevel level) {
        if (player.tickCount % 100 == 0) holds(player, level);
        if (player.tickCount % 100 == 0) heartGone(player, level);
        lens(player, level);
        SuitAbilities.oreSense(player, level);   // D7: Cradle
        mourning(player, level);
    }

    /** Which hold (if any) the player is standing in. */
    static void holds(ServerPlayer player, ServerLevel level) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var entry : level.structureManager().getAllStructuresAt(player.blockPosition()).entrySet()) {
            var key = registry.getKey(entry.getKey());
            if (key == null || !key.getNamespace().equals(WDA)) continue;
            var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), entry.getKey());
            if (!start.isValid()) continue;
            WayFinder.enteredHold(player, start.getChunkPos());
            boolean first = Story.award(player, "hold_entered");
            if (player.server.getAdvancements().get(Story.eventId("hold_" + key.getPath())) != null && Story.award(player, "hold_" + key.getPath())) {
                // Atlas milestones: five kinds, fifteen, every one.
                int kinds = holdKinds(player);   // counted from the advancements, so older worlds count right too
                if (kinds >= 5) Story.award(player, "holds_5");
                if (kinds >= 15) Story.award(player, "holds_15");
                if (kinds >= ATLAS_HOLDS) Story.award(player, "holds_all");
                VoicedBounties.newHold(player);   // D9: Somewhere New
            }
            if (first) {
                Thoughts.think(player, "hold");
                Thoughts.think(player, level.isDay() ? "hold_day" : "hold_night");
            }
            if (wantsChoir(player, level, start.getBoundingBox())) choir(player, level);
            return;
        }
    }

    /** How many kinds of hold this player has entered (their {@code story/hold_*} events). */
    static int holdKinds(ServerPlayer player) {
        int n = 0;
        for (var adv : player.server.getAdvancements().getAllAdvancements()) {
            String path = adv.id().getPath();
            if (adv.id().getNamespace().equals(AllClear.MODID) && path.startsWith("story/hold_") && !path.equals("story/hold_entered")
                    && player.getAdvancements().getOrStartProgress(adv).isDone()) n++;
        }
        return n;
    }

    /** Holding the Vigilite lens: every Restless within range glows, through walls, for a moment. */
    public static void lens(ServerPlayer player, ServerLevel level) {
        boolean held = player.getMainHandItem().is(StoryItems.VIGILITE_LENS.get()) || player.getOffhandItem().is(StoryItems.VIGILITE_LENS.get());
        if (!held && !SuitAbilities.visorLens(player)) return;   // D7: Vigil, sneaking
        var near = level.getEntitiesOfClass(RestlessEntity.class, player.getBoundingBox().inflate(LENS_RANGE));
        for (RestlessEntity r : near) r.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
        if (!near.isEmpty() && Story.award(player, "lens_used")) Thoughts.think(player, "lens");
    }

    /** At dawn, near a grave, watching them stand over their dead. */
    static void mourning(ServerPlayer player, ServerLevel level) {
        if (Story.has(player, "saw_mourning") || player.tickCount % 40 != 0) return;
        long t = level.getDayTime() % 24000L;
        if (t > 1500 && t < 23000) return;
        for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, player.getBoundingBox().inflate(20))) {
            if (r.isMourning() && player.hasLineOfSight(r)) {
                Story.award(player, "saw_mourning");
                Thoughts.think(player, "mourning");
                return;
            }
        }
    }

    // ---------------------------------------------------------------- the Choir

    /**
     * Any hold a player enters from chapter 4 on, until they've broken a Choir: somewhere deeper in, a Vigilite
     * heart with six Restless round it. While the heart stands they heal and shrug off blows. Break it and the
     * ring breaks with it. Hearts left behind stay, and breaking any of them counts, so none can be the one lost.
     */
    public static boolean wantsChoir(ServerPlayer player, ServerLevel level, BoundingBox hold) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return false;
        if (AllClearState.get(level).getChapter() < 4 || Story.has(player, "choir_broken")) return false;
        // One per hold. The heart can sit a little outside the hold's own box (openFloor walks up to 18 blocks).
        BoundingBox near = hold.inflatedBy(HEART_MARGIN);
        for (long heart : hearts(player)) if (near.isInside(BlockPos.of(heart))) return false;
        return true;
    }

    static final int HEART_MARGIN = 20;

    /** Every heart grown for this player, the one from before 0.0.188 included. */
    static long[] hearts(ServerPlayer player) {
        var d = StoryEvents.data(player);
        long[] all = d.getLongArray(CHOIR_HEARTS);
        return d.contains(CHOIR_HEART) ? java.util.stream.LongStream.concat(java.util.stream.LongStream.of(d.getLong(CHOIR_HEART)),
                java.util.Arrays.stream(all)).distinct().toArray() : all;
    }

    static void choir(ServerPlayer player, ServerLevel level) {
        BlockPos spot = openFloor(level, player.blockPosition(), 10, 18);
        if (spot == null) return;
        growChoir(player, level, spot);
    }

    /** The heart at {@code spot}, remembered as this player's, and its ring. Public for tests. */
    public static void growChoir(ServerPlayer player, ServerLevel level, BlockPos spot) {
        Story.award(player, "choir_started");
        level.setBlockAndUpdate(spot, StoryItems.VIGILITE_HEART.get().defaultBlockState());
        StoryEvents.data(player).putLongArray(CHOIR_HEARTS, java.util.stream.LongStream.concat(
                java.util.Arrays.stream(hearts(player)), java.util.stream.LongStream.of(spot.asLong())).distinct().toArray());
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            BlockPos at = openFloor(level, spot.offset((int) Math.round(Math.cos(a) * 3), 0, (int) Math.round(Math.sin(a) * 3)), 0, 3);
            if (at == null) at = spot.above();
            RestlessEntity r = ModEntities.RESTLESS.get().spawn(level, at, MobSpawnType.EVENT);
            if (r != null) {
                r.setPersistenceRequired();
                r.getPersistentData().putBoolean("allclear_choir", true);
                r.getPersistentData().putLong("allclear_choir_heart", spot.asLong());
            }
        }
        // The thought plays once ever; a later hold's Choir says so on the action bar.
        if (!Thoughts.think(player, "choir")) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.choir_again"), true);
        }
        AllClear.LOGGER.info("[STORY] the Choir for {} at {}", player.getGameProfile().getName(), spot);
    }

    /** The heart was broken: the ring falls apart (from {@link com.tmac2k.allclear.block.VigiliteHeartBlock}). */
    public static void choirBroken(ServerLevel level, BlockPos heart, ServerPlayer breaker) {
        for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, new AABB(heart).inflate(12))) {
            if (!r.getPersistentData().getBoolean("allclear_choir")) continue;
            r.breakPack(heart, 200);
            r.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400, 2, false, false));
            r.getPersistentData().putBoolean("allclear_choir", false);
        }
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(heart).inflate(24))) {
            if (Story.award(p, "choir_broken")) Thoughts.think(p, "choir_broken");
        }
        if (breaker != null && Story.award(breaker, "choir_broken")) Thoughts.think(breaker, "choir_broken");
        // Whoever this Choir was raised for gets the credit, however far away the heart was broken from.
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (java.util.Arrays.stream(hearts(p)).anyMatch(l -> l == heart.asLong()) && Story.award(p, "choir_broken")) {
                Thoughts.think(p, "choir_broken");
            }
        }
    }

    /** A heart that's gone however it went (while offline, an explosion, a drill): the Choir counts as broken. */
    static void heartGone(ServerPlayer player, ServerLevel level) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD || Story.has(player, "choir_broken")) return;
        for (long l : hearts(player)) {
            BlockPos heart = BlockPos.of(l);
            if (!level.isLoaded(heart) || level.getBlockState(heart).is(StoryItems.VIGILITE_HEART.get())) continue;
            if (Story.award(player, "choir_broken")) Thoughts.think(player, "choir_broken");
            return;
        }
    }

    /** Within the ring, while the heart stands: healing and toughness (called from the heart's tick). */
    public static void choirPulse(ServerLevel level, BlockPos heart) {
        // The ring is bound to its heart: strays are called back.
        for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, new AABB(heart).inflate(24),
                r -> r.getPersistentData().getBoolean("allclear_choir") && r.getPersistentData().getLong("allclear_choir_heart") == heart.asLong())) {
            if (r.getTarget() == null && r.distanceToSqr(heart.getX() + 0.5, heart.getY(), heart.getZ() + 0.5) > 7 * 7) {
                r.getNavigation().moveTo(heart.getX() + 0.5, heart.getY(), heart.getZ() + 0.5, 1.2);
            }
        }
        for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, new AABB(heart).inflate(8))) {
            r.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, false, true));
            r.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 1, false, true));
        }
    }

    /** Open cells walked before a space counts as tunnels (a cave system) rather than a shut room. */
    static final int SEALED_CAP = 4000;

    /**
     * True if the open space around {@code from} is shut in: walking through open cells (an open door counts, a shut
     * one doesn't) never reaches open sky, and the whole space is smaller than {@link #SEALED_CAP} cells. A closed
     * cockpit, a sealed bunker, a walled-up room. A mine with a way out, or a big cave system, isn't.
     */
    static boolean sealedIn(ServerLevel level, BlockPos from) {
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        q.add(from);
        seen.add(from);
        while (!q.isEmpty()) {
            if (seen.size() >= SEALED_CAP) return false;
            BlockPos p = q.poll();
            if (level.canSeeSky(p)) return false;
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                if (level.isLoaded(n) && !seen.contains(n) && Shelter.open(level, n) && seen.add(n)) q.add(n);
            }
        }
        return true;
    }

    /** An open, solid-floored spot between {@code min} and {@code max} blocks away by walking, or null. */
    static BlockPos openFloor(ServerLevel level, BlockPos from, int min, int max) {
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        q.add(from);
        seen.add(from);
        BlockPos best = null;
        while (!q.isEmpty() && seen.size() < 4000) {
            BlockPos p = q.poll();
            double d = Math.sqrt(p.distSqr(from));
            if (d >= min && d <= max && Shelter.open(level, p) && Shelter.open(level, p.above()) && !Shelter.open(level, p.below())) {
                best = p;
                if (d >= (min + max) / 2.0) return p;
            }
            if (d > max) continue;
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                if (seen.add(n) && Shelter.open(level, n)) q.add(n);
            }
        }
        return best;
    }
}
