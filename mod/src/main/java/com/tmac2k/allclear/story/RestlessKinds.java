package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.BurrowerEntity;
import com.tmac2k.allclear.entity.CallerEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.entity.ThrowerEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.world.HuntNight;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fun review P1-11: where the Thrower, Caller and Burrower come from. From chapter {@link #FROM_CHAPTER}
 * they join the packs sent at a player (night packs, heat packs, hunt-night probes): a Thrower in about
 * one pack in three, a Caller in one in four, a Burrower in one in three, never two of a kind. From
 * chapter {@link #HUNT_ALL_FROM} a hunt night's packs bring one of each on top. Natural spawns swap in
 * now and then too ({@link #naturalSwap}), never two of a kind close together, and no pack brings a kind
 * already within {@link #SAME_KIND_RANGE} of its player.
 */
@EventBusSubscriber(modid = com.tmac2k.allclear.AllClear.MODID)
public final class RestlessKinds {
    private RestlessKinds() {}

    public static final int FROM_CHAPTER = 3, HUNT_ALL_FROM = 4;
    static final float THROWER_PACK = 0.35F, CALLER_PACK = 0.25F, BURROWER_PACK = 1F / 3F;
    /** Per natural Restless spawn (packs are 3-8): roughly a Thrower or Burrower in one pack in four, a Caller in one in five. */
    static final float THROWER_NATURAL = 0.06F, CALLER_NATURAL = 0.045F, BURROWER_NATURAL = 0.06F;
    /** "One per pack": no second of a kind this close. */
    static final double SAME_KIND_RANGE = 32;

    /** The kinds of a pack of {@code count} (its leader not counted). */
    public static List<EntityType<? extends RestlessEntity>> packKinds(ServerLevel level, int count, RandomSource rnd) {
        return packKinds(level, count, rnd, null);
    }

    /**
     * As {@link #packKinds(ServerLevel, int, RandomSource)}, for a pack sent at {@code near}: a kind already within
     * {@link #SAME_KIND_RANGE} of it (last night's pack, a teammate's) isn't sent again, so hunt nights don't stack them.
     */
    public static List<EntityType<? extends RestlessEntity>> packKinds(ServerLevel level, int count, RandomSource rnd, @Nullable Vec3 near) {
        List<EntityType<? extends RestlessEntity>> kinds = new ArrayList<>();
        for (int i = 0; i < count; i++) kinds.add(ModEntities.RESTLESS.get());
        int chapter = AllClearState.get(level).getChapter();
        if (chapter < FROM_CHAPTER) return kinds;
        boolean thrower = !near(level, ThrowerEntity.class, near), caller = !near(level, CallerEntity.class, near),
                burrower = !near(level, BurrowerEntity.class, near);
        if (chapter >= HUNT_ALL_FROM && HuntNight.isActive(level)) {
            if (thrower) kinds.add(StoryItems.THROWER.get());
            if (caller) kinds.add(StoryItems.CALLER.get());
            if (burrower) kinds.add(StoryItems.BURROWER.get());
            return kinds;
        }
        int slot = 0;
        if (slot < count && rnd.nextFloat() < THROWER_PACK && thrower) kinds.set(slot++, StoryItems.THROWER.get());
        if (slot < count && rnd.nextFloat() < CALLER_PACK && caller) kinds.set(slot++, StoryItems.CALLER.get());
        if (slot < count && rnd.nextFloat() < BURROWER_PACK && burrower) kinds.set(slot++, StoryItems.BURROWER.get());
        return kinds;
    }

    private static boolean near(ServerLevel level, Class<? extends RestlessEntity> kind, @Nullable Vec3 at) {
        return at != null && !level.getEntitiesOfClass(kind, new AABB(at, at).inflate(SAME_KIND_RANGE),
                e -> e.isAlive() && e.position().distanceToSqr(at) < SAME_KIND_RANGE * SAME_KIND_RANGE).isEmpty();
    }

    /** What a natural Restless spawn turns into, if anything. */
    @Nullable
    static EntityType<? extends RestlessEntity> naturalSwap(ServerLevel level, Vec3 at, RandomSource rnd) {
        if (AllClearState.get(level).getChapter() < FROM_CHAPTER) return null;
        float r = rnd.nextFloat();
        EntityType<? extends RestlessEntity> type;
        Class<? extends RestlessEntity> kind;
        if (r < THROWER_NATURAL) { type = StoryItems.THROWER.get(); kind = ThrowerEntity.class; }
        else if (r < THROWER_NATURAL + CALLER_NATURAL) { type = StoryItems.CALLER.get(); kind = CallerEntity.class; }
        else if (r < THROWER_NATURAL + CALLER_NATURAL + BURROWER_NATURAL) { type = StoryItems.BURROWER.get(); kind = BurrowerEntity.class; }
        else return null;
        if (!level.getEntitiesOfClass(kind, new AABB(at, at).inflate(SAME_KIND_RANGE)).isEmpty()) return null;
        // The swapped mob joins next tick, so a pack spawning all at once can't see it yet: remember it a moment.
        long now = level.getGameTime();
        List<Swap> recent = RECENT.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
        recent.removeIf(s -> now - s.time() > 20 || s.time() > now);
        for (Swap s : recent) if (s.type() == type && s.at().distanceToSqr(at) < SAME_KIND_RANGE * SAME_KIND_RANGE) return null;
        recent.add(new Swap(type, at, now));
        return type;
    }

    private record Swap(EntityType<?> type, Vec3 at, long time) {}

    /** Swaps of the last second, per dimension (positions in one mean nothing in another). */
    private static final Map<ResourceKey<Level>, List<Swap>> RECENT = new HashMap<>();

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RECENT.clear();
    }

    /** A line the first time a player sees each kind. */
    static void firstSightings(ServerPlayer player, ServerLevel level) {
        sight(player, level, ThrowerEntity.class, "thrower");
        sight(player, level, CallerEntity.class, "caller");
        sight(player, level, BurrowerEntity.class, "burrower");
    }

    private static void sight(ServerPlayer player, ServerLevel level, Class<? extends RestlessEntity> kind, String thought) {
        if (Thoughts.had(player, thought)) return;
        for (var e : level.getEntitiesOfClass(kind, player.getBoundingBox().inflate(20))) {
            if (player.hasLineOfSight(e)) { Thoughts.think(player, thought); return; }
        }
    }
}
