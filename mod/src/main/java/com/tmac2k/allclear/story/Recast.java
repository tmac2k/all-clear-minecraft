package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Game plan 4.2 and 4.5: there are no living humans on Earth and no undead in this story. Every
 * illager, witch and vex When Dungeons Arise (or anything else) would put in the world arrives as a
 * Restless instead, and its leaders (evokers, illusioners, ravagers) as Packleaders: the holds are the
 * Restless's. Zombies from spawners and structures become Restless too; zombies spawning naturally in
 * the dark simply don't, so the night belongs to the Restless's own packs.
 */
public final class Recast {
    private Recast() {}

    // Skeletons and spiders too: dungeon, mineshaft and hold spawners make Restless, never vanilla hunters.
    private static final Set<EntityType<?>> TO_RESTLESS = Set.of(EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.WITCH,
            EntityType.VEX, EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER,
            EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED, EntityType.SPIDER, EntityType.CAVE_SPIDER);
    private static final Set<EntityType<?>> SHELLS = Set.of(EntityType.SKELETON, EntityType.STRAY);
    private static final Set<MobSpawnType> SHELL_SPAWNS = Set.of(MobSpawnType.NATURAL, MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND);
    /** Marks a skeleton or stray that stays a Shell instead of being recast. */
    static final String SHELL_TAG = "allclear_shell";
    private static final Set<EntityType<?>> TO_LEADER = Set.of(EntityType.EVOKER, EntityType.ILLUSIONER, EntityType.RAVAGER);
    /** Restless allowed near a hold spawner before it stops. */
    static final int SPAWNER_CAP = 6;
    /** Share of natural Restless spawns that are Listeners, from chapter 3. */
    static final float LISTENER_CHANCE = 0.12F;
    // Phantoms too: sleeping is rationed here, and a sleepless night shouldn't send a flock.
    private static final Set<EntityType<?>> NO_NATURAL = Set.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER,
            EntityType.PHANTOM);

    public static void register(IEventBus bus) {
        bus.addListener(Recast::onFinalizeSpawn);
        bus.addListener(Recast::onJoin);
    }

    private static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        // Skeletons and strays that walk out of the dark (or an egg, or /summon) are Shells, the war's robots, and stay
        // themselves. Only those a spawner or a structure puts down are still recast as Restless (see No Dead Here).
        if (SHELLS.contains(event.getEntity().getType()) && SHELL_SPAWNS.contains(event.getSpawnType())) {
            event.getEntity().getPersistentData().putBoolean(SHELL_TAG, true);
        }
        if (event.getSpawnType() == MobSpawnType.NATURAL && NO_NATURAL.contains(event.getEntity().getType())) {
            event.setSpawnCancelled(true);
        }
        // From chapter 3, some of the Restless that come out of the dark are Listeners: blind, and all ears.
        if (event.getSpawnType() == MobSpawnType.NATURAL && event.getEntity().getType() == ModEntities.RESTLESS.get()
                && event.getLevel() instanceof ServerLevel sl && AllClearState.get(sl).getChapter() >= 3
                && sl.getRandom().nextFloat() < LISTENER_CHANCE) {
            event.setSpawnCancelled(true);
            double x = event.getX(), y = event.getY(), z = event.getZ();
            sl.getServer().execute(() -> {
                var l = StoryItems.LISTENER.get().create(sl);
                if (l == null) return;
                l.moveTo(x, y, z, sl.getRandom().nextFloat() * 360F, 0);
                l.finalizeSpawn(sl, sl.getCurrentDifficultyAt(l.blockPosition()), MobSpawnType.NATURAL, null);
                sl.addFreshEntity(l);
            });
            return;
        }
        // Fun review P1-11: now and then a Thrower, Caller or Burrower, never two of a kind in one pack.
        if (event.getSpawnType() == MobSpawnType.NATURAL && event.getEntity().getType() == ModEntities.RESTLESS.get()
                && event.getLevel() instanceof ServerLevel sl) {
            double x = event.getX(), y = event.getY(), z = event.getZ();
            var kind = RestlessKinds.naturalSwap(sl, new net.minecraft.world.phys.Vec3(x, y, z), sl.getRandom());
            if (kind != null) {
                event.setSpawnCancelled(true);
                sl.getServer().execute(() -> {
                    var k = kind.create(sl);
                    if (k == null) return;
                    k.moveTo(x, y, z, sl.getRandom().nextFloat() * 360F, 0);
                    k.finalizeSpawn(sl, sl.getCurrentDifficultyAt(k.blockPosition()), MobSpawnType.NATURAL, null);
                    sl.addFreshEntity(k);
                });
                return;
            }
        }
        // Hold spawners: a vanilla spawner counts its own mob type, never the Restless it turns into, so it would
        // fill a hold without end. Cap it: no new spawn while six Restless are already close by.
        if (event.getSpawnType() == MobSpawnType.SPAWNER && TO_RESTLESS.contains(event.getEntity().getType())
                && event.getLevel().getEntitiesOfClass(RestlessEntity.class, event.getEntity().getBoundingBox().inflate(9, 4, 9)).size() >= SPAWNER_CAP) {
            event.setSpawnCancelled(true);
        }
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity e = event.getEntity();
        boolean leader = TO_LEADER.contains(e.getType());
        if (!leader && !TO_RESTLESS.contains(e.getType())) return;
        if (e.getPersistentData().getBoolean(SHELL_TAG)) return;
        event.setCanceled(true);
        double x = e.getX(), y = e.getY(), z = e.getZ();
        float yaw = e.getYRot();
        boolean persistent = !(e instanceof net.minecraft.world.entity.Mob m) || m.isPersistenceRequired() || event.loadedFromDisk();
        // Not during the join itself: add the replacement on the next tick.
        level.getServer().execute(() -> {
            RestlessEntity r = (leader ? StoryItems.PACKLEADER.get() : ModEntities.RESTLESS.get()).create(level);
            if (r == null) return;
            r.moveTo(x, y, z, yaw, 0);
            r.finalizeSpawn(level, level.getCurrentDifficultyAt(r.blockPosition()), MobSpawnType.CONVERSION, null);
            if (persistent) r.setPersistenceRequired();
            // Hold leaders are Elders: as tough as a Packleader, but no boss bar (that's for the Packleader of the story).
            if (leader) {
                r.getPersistentData().putBoolean("allclear_elder", true);
                r.setCustomName(net.minecraft.network.chat.Component.translatable("entity.allclear.elder"));
            }
            level.addFreshEntity(r);
        });
        if (AllClear.LOGGER.isDebugEnabled()) AllClear.LOGGER.debug("[STORY] recast {} as {}", e.getType(), leader ? "packleader" : "restless");
    }
}
