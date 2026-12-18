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
    private static final String CHOIR_HEART = "ChoirHeart";

    /** Every second, from {@link StoryEvents}. */
    static void tick(ServerPlayer player, ServerLevel level) {
        if (player.tickCount % 100 == 0) holds(player, level);
        if (player.tickCount % 100 == 0) heartGone(player, level);
        if (player.tickCount % 100 == 40) choirLead(player, level);
        lens(player, level);
        SuitAbilities.oreSense(player, level);   // D7: Cradle
        mourning(player, level);
    }


    /** Proposal D4: the hold structures the Choir lead listens toward (a tag: holds in the open, not the sky or sea). */
    public static final net.minecraft.tags.TagKey<Structure> HOLDS = net.minecraft.tags.TagKey.create(Registries.STRUCTURE, AllClear.id("holds"));
    /** Story data: dusks the lead has played (at most {@link #LEAD_NIGHTS}), the last day it played, and the hold found. */
    static final String LEAD_NIGHTS_KEY = "ChoirLeadNights", LEAD_DAY_KEY = "ChoirLeadDay", LEAD_AT_KEY = "ChoirLeadAt";
    static final int LEAD_NIGHTS = 3, LEAD_SEARCH_CHUNKS = 24, LEAD_WINDOW = 600, LEAD_GAP = 120;

    /**
     * Follow the singing (proposal D4): for the first three dusks of chapter 4, until the player's Choir has started,
     * a far-off choral line from the direction of the nearest hold, three times. No marker (holds never get one).
     * The structure search runs at most once per player (the result is kept), and only above ground. Public for tests.
     */
    public static boolean choirLead(ServerPlayer player, ServerLevel level) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return false;
        if (AllClearState.get(level).getChapter() != 4 || Story.has(player, "choir_started")) return false;
        var data = StoryEvents.data(player);
        int nights = data.getInt(LEAD_NIGHTS_KEY);
        long day = level.getDayTime() / 24000L;
        long t = level.getDayTime() % 24000L;
        if (nights >= LEAD_NIGHTS || t < StoryEvents.SUNSET || t >= StoryEvents.SUNSET + LEAD_WINDOW) return false;
        if (data.contains(LEAD_DAY_KEY) && data.getLong(LEAD_DAY_KEY) == day) return false;
        if (!level.canSeeSky(player.blockPosition().above())) return false;   // underground: the next dusk outside
        data.putLong(LEAD_DAY_KEY, day);
        data.putInt(LEAD_NIGHTS_KEY, nights + 1);
        BlockPos hold;
        if (data.contains(LEAD_AT_KEY)) hold = BlockPos.of(data.getLong(LEAD_AT_KEY));
        else {
            var holds = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(HOLDS);
            var found = holds.isEmpty() ? null : level.getChunkSource().getGenerator().findNearestMapStructure(level,
                    holds.get(), player.blockPosition(), LEAD_SEARCH_CHUNKS, false);
            if (found == null) return true;   // none near: the night still counts
            hold = found.getFirst();
            data.putLong(LEAD_AT_KEY, hold.asLong());
        }
        if (nights == 0) Thoughts.think(player, "choir_lead_1");
        else if (nights == 1) Thoughts.think(player, "choir_lead_2");
        for (int i = 0; i < 3; i++) Scenes.after(player, i * LEAD_GAP, () -> singFrom(player, hold));
        return true;
    }

    /**
     * Packet volume for the lead. Above 1 it widens the falloff (16 blocks per unit) without making it louder up
     * close: at 0.4 the line, twelve blocks off, reached the ear at about 7% and nobody heard it. At 2 it's ~60%.
     */
    static final float LEAD_VOLUME = 2F;

    /** One far-off line, to this player only, from twelve blocks along the bearing to the hold. */
    static void singFrom(ServerPlayer player, BlockPos hold) {
        var dir = net.minecraft.world.phys.Vec3.atCenterOf(hold).subtract(player.position()).multiply(1, 0, 1);
        if (dir.lengthSqr() < 1) return;
        var at = player.position().add(dir.normalize().scale(12));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                com.tmac2k.allclear.registry.ModSounds.CHOIR_FAR, net.minecraft.sounds.SoundSource.AMBIENT,
                at.x, player.getEyeY(), at.z, LEAD_VOLUME, 1F, player.getRandom().nextLong()));
    }
    /** Which hold (if any) the player is standing in. */
    static void holds(ServerPlayer player, ServerLevel level) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var entry : level.structureManager().getAllStructuresAt(player.blockPosition()).entrySet()) {
            var key = registry.getKey(entry.getKey());
            if (key == null || !key.getNamespace().equals(WDA)) continue;
            var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), entry.getKey());
            if (!start.isValid()) continue;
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
            if (AllClearState.get(level).getChapter() >= 4 && !Story.has(player, "choir_started")) choir(player, level);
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
     * The first hold a player enters in chapter 4: somewhere deeper in, a Vigilite heart with six
     * Restless round it. While the heart stands they heal and shrug off blows. Break it and the ring
     * breaks with it.
     */
    static void choir(ServerPlayer player, ServerLevel level) {
        BlockPos spot = openFloor(level, player.blockPosition(), 10, 18);
        if (spot == null) return;
        Story.award(player, "choir_started");
        level.setBlockAndUpdate(spot, StoryItems.VIGILITE_HEART.get().defaultBlockState());
        StoryEvents.data(player).putLong(CHOIR_HEART, spot.asLong());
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
        Thoughts.think(player, "choir");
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
            var d = StoryEvents.data(p);
            if (d.contains(CHOIR_HEART) && d.getLong(CHOIR_HEART) == heart.asLong() && Story.award(p, "choir_broken")) {
                Thoughts.think(p, "choir_broken");
            }
        }
    }

    /** A heart that's gone however it went (while offline, an explosion, a drill): the Choir counts as broken. */
    static void heartGone(ServerPlayer player, ServerLevel level) {
        var d = StoryEvents.data(player);
        if (!d.contains(CHOIR_HEART) || Story.has(player, "choir_broken")) return;
        BlockPos heart = BlockPos.of(d.getLong(CHOIR_HEART));
        if (!level.isLoaded(heart) || level.getBlockState(heart).is(StoryItems.VIGILITE_HEART.get())) return;
        if (Story.award(player, "choir_broken")) Thoughts.think(player, "choir_broken");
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
