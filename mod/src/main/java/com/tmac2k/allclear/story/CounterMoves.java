package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * C12: STEWARD answers two Keystone parts, once per world each, against the maker, while it stands. The first tuned
 * Marian Uplink raises a <b>jamming mast</b> near your relay: reports and shipments fail until you find it and break
 * its core. It waits for you: nothing runs out and nothing gets worse. The card points to it. The Mandate Seal brings a <b>raid</b>: the next
 * dusk, your own Likeness and three of STEWARD's figures walk up to your base. Neither can lock progress.
 */
public final class CounterMoves {
    private CounterMoves() {}

    static final String JAM_POS = "JamPos", RAID_DAY = "RaidDay", RAID_WAITED = "RaidWaited";
    public static final int JAM_MIN = 120, JAM_MAX = 200, MAST = 12;
    static final String RAID_TAG = "allclear_raid";

    public static void register(IEventBus bus) {
        bus.addListener(CounterMoves::onBreak);
        bus.addListener(CounterMoves::onDeath);
    }

    static boolean active(ServerPlayer p) {
        AllClearState st = AllClearState.get(p.level());
        return !st.isStewardDestroyed() && !Endings.ended(p);
    }

    // ---------------------------------------------------------------- the jamming mast

    /** The first Uplink tuned in this world: a mast goes up 120-200 blocks from the maker's relay. */
    public static boolean jam(ServerPlayer p) {
        if (!active(p) || !AllClearState.get(p.level()).firstTime("counter_jam")) return false;
        BlockPos pylon = com.tmac2k.allclear.sky.CanopyStory.relightForJam(p);   // slice E: a pylon of CANOPY relit, not a mast on the ground
        if (pylon != null) {
            CompoundTag jam = StoryEvents.data(p);
            jam.putLong(JAM_POS, pylon.asLong());
            Story.award(p, "counter_jam");
            return true;
        }
        BlockPos from = home(p);
        if (from == null) from = p.blockPosition();
        ServerLevel level = p.serverLevel();
        double a = p.getRandom().nextDouble() * Math.PI * 2;
        int r = JAM_MIN + p.getRandom().nextInt(JAM_MAX - JAM_MIN + 1);
        int x = from.getX() + (int) Math.round(Math.cos(a) * r), z = from.getZ() + (int) Math.round(Math.sin(a) * r);
        level.getChunk(x >> 4, z >> 4);   // load it to find the ground
        BlockPos base = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        BlockPos core = raiseMast(level, base);
        CompoundTag d = StoryEvents.data(p);
        d.putLong(JAM_POS, core.asLong());
        for (int i = 0; i < 2; i++) {
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, base.offset(i == 0 ? 3 : -3, 0, 2), MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            FacsimileScaling.apply(f, RestlessScaling.milestone(level));
            f.setPersistenceRequired();
        }
        Thoughts.say(p, "steward_jam", Thoughts.STEWARD);
        Scenes.afterThoughts(p, 40, () -> Thoughts.think(p, "jam"));
        p.sendSystemMessage(Component.translatable("message.allclear.jam.bearing", bearing(p.blockPosition(), core), (int) Math.sqrt(p.blockPosition().distSqr(core)))
                .withStyle(ChatFormatting.AQUA));
        Story.award(p, "counter_jam");
        return true;
    }

    /** A 3x3 cyan footing, the core at its heart, and a twelve-block mast above. Returns the core. */
    public static BlockPos raiseMast(ServerLevel level, BlockPos base) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setBlockAndUpdate(base.offset(dx, 0, dz), ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState());
        BlockPos core = base.above();
        level.setBlockAndUpdate(core, ModBlocks.JAMMER_CORE.get().defaultBlockState());
        for (int y = 2; y <= MAST; y++) level.setBlockAndUpdate(base.above(y), Blocks.IRON_BARS.defaultBlockState());
        level.setBlockAndUpdate(base.above(MAST + 1), Blocks.LIGHTNING_ROD.defaultBlockState());
        return core;
    }

    /** Whether this player's relay is jammed right now. */
    public static boolean jammed(ServerPlayer p) {
        return StoryEvents.data(p).contains(JAM_POS);
    }

    /** The core to break, while this player's relay is jammed. */
    @Nullable
    static GlobalPos jamSpot(ServerPlayer p) {
        return jammed(p) ? GlobalPos.of(Level.OVERWORLD, BlockPos.of(StoryEvents.data(p).getLong(JAM_POS))) : null;
    }

    /** From the relay: true (and a message) when the jam stops a report or a shipment. */
    public static boolean refuse(ServerPlayer p) {
        if (!jammed(p)) return false;
        p.displayClientMessage(Component.translatable("message.allclear.relay.jammed").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.getState().is(ModBlocks.JAMMER_CORE.get()) || !(event.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            CompoundTag d = StoryEvents.data(p);
            if (d.contains(JAM_POS) && d.getLong(JAM_POS) == event.getPos().asLong()) unjam(p, true);
        }
    }

    /** Somebody else broke this player's core while they were away: the ring has none lit, or there is nothing on the mast's footing. */
    private static boolean gone(ServerPlayer p) {
        BlockPos core = BlockPos.of(StoryEvents.data(p).getLong(JAM_POS));
        if (core.getY() > com.tmac2k.allclear.sky.Canopy.THIN_AIR_Y) return com.tmac2k.allclear.sky.CanopyStory.noneRelit(p.server);
        ServerLevel level = p.server.overworld();
        return level.isLoaded(core) && !level.getBlockState(core).is(ModBlocks.JAMMER_CORE.get());
    }

    static void unjam(ServerPlayer p, boolean broken) {
        CompoundTag d = StoryEvents.data(p);
        d.remove(JAM_POS);
        if (!broken) com.tmac2k.allclear.sky.CanopyStory.jamOver(p.server);   // slice E: the pylon relit for it goes dark again
        if (broken) {
            Story.award(p, "counter_unjam");
            Thoughts.say(p, com.tmac2k.allclear.sky.CanopyStory.accepted(p.server) ? "marian_unjam_accept" : "marian_unjam", Thoughts.MARIAN);
        }
    }

    // ---------------------------------------------------------------- the raid

    /** The Mandate Seal crafted: the raid comes to the maker's base the next dusk. */
    public static boolean raidAfter(ServerPlayer p) {
        if (!active(p) || !AllClearState.get(p.level()).firstTime("counter_raid")) return false;
        StoryEvents.data(p).putLong(RAID_DAY, p.level().getDayTime() / 24000L + 1);
        Thoughts.say(p, "steward_raid", Thoughts.STEWARD);
        return true;
    }

    /** Your base: the survey beacon, else your bed. */
    @Nullable
    static BlockPos home(ServerPlayer p) {
        GlobalPos g = Guidance.beacon(p);
        if (g != null && g.dimension() == Level.OVERWORLD) return g.pos();
        if (p.getRespawnPosition() != null && p.getRespawnDimension() == Level.OVERWORLD) return p.getRespawnPosition();
        return null;
    }

    /** At dusk on the raid's night, at the base: the Likeness and three figures walk in. Away, it waits a night, then lapses. */
    public static int raid(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        CompoundTag d = StoryEvents.data(p);
        BlockPos base = home(p);
        if (base == null || p.blockPosition().distSqr(base) > 48 * 48) {
            if (d.getBoolean(RAID_WAITED)) { d.remove(RAID_DAY); d.remove(RAID_WAITED); }
            else { d.putLong(RAID_DAY, d.getLong(RAID_DAY) + 1); d.putBoolean(RAID_WAITED, true); }
            return 0;
        }
        d.remove(RAID_DAY);
        d.remove(RAID_WAITED);
        int n = 0;
        BlockPos at = QuietEarth.openFloor(level, base, 18, 28);
        if (at == null) at = base.offset(20, 0, 0);
        FacsimileEntity like = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
        if (like != null) {
            like.setRole(FacsimileEntity.Role.SQUAD);
            like.setCustomName(p.getName().copy());
            like.setCustomNameVisible(true);
            like.getPersistentData().putBoolean(RAID_TAG, true);
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                like.setItemSlot(slot, p.getItemBySlot(slot).copy());
                like.setDropChance(slot, 0F);
            }
            like.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            like.setDropChance(EquipmentSlot.MAINHAND, 0F);
            var hp = like.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(Facility.LIKENESS_HEALTH * MissionProfile.of(level).bossHealth());
            like.setHealth(like.getMaxHealth());
            like.setPersistenceRequired();
            like.setTarget(p);
            n++;
        }
        for (int i = 0; i < 3; i++) {
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, at.offset(i - 1, 0, 2), MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            FacsimileScaling.apply(f, RestlessScaling.milestone(level));
            f.setPersistenceRequired();
            f.setTarget(p);
            n++;
        }
        Thoughts.think(p, "raid");
        Story.award(p, "counter_raid");
        return n;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof FacsimileEntity f && f.getPersistentData().getBoolean(RAID_TAG))
            f.spawnAtLocation(new ItemStack(com.tmac2k.allclear.registry.StoryItems.HEXIUM_SHARD.get(), 3));
    }

    // ---------------------------------------------------------------- the clock

    /** Once a second from the player tick: the raid at dusk, and a jam that has nobody behind it any more. */
    static void tick(ServerPlayer p) {
        CompoundTag d = StoryEvents.data(p);
        long t = p.level().getDayTime(), day = t / 24000L, tod = t % 24000L;
        if (d.contains(RAID_DAY) && day >= d.getLong(RAID_DAY) && tod >= StoryEvents.SUNSET && tod < StoryEvents.SUNSET + 400) {
            if (active(p)) raid(p);
            else d.remove(RAID_DAY);
        }
        if (d.contains(JAM_POS) && (!active(p) || gone(p))) unjam(p, false);
    }

    static String bearing(BlockPos from, BlockPos to) {
        double deg = (Math.toDegrees(Math.atan2(to.getX() - from.getX(), from.getZ() - to.getZ())) + 360) % 360;
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return names[(int) Math.round(deg / 45) % 8];
    }
}
