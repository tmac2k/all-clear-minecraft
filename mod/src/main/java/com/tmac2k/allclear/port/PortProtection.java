package com.tmac2k.allclear.port;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Story;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

/**
 * The port can't be griefed and can't be claimed by building on it: inside its bounds nothing is broken,
 * placed, poured, burned, pushed or blown up, and nothing hostile spawns. Two exceptions:
 * <ul>
 *   <li>the <b>build lot</b> east of the wing is outside the bounds: that is the player's;</li>
 *   <li>the <b>garden dome</b> takes plants (saplings, crops, flowers, seeds), tilling and bone meal, and
 *       what grows there can be harvested. Nothing else.</li>
 * </ul>
 * Creative operators are exempt. The rooms' air and warmth (Ad Astra's saved oxygen and temperature) are
 * set here too, and set again every few seconds while anyone is at the port, so a player's own oxygen
 * machine switching off nearby can't take the port's air with it.
 */
public final class PortProtection {
    private PortProtection() {}

    static void register(IEventBus bus) {
        bus.addListener(PortProtection::onBreak);
        bus.addListener(PortProtection::onPlace);
        bus.addListener(PortProtection::onMultiPlace);
        bus.addListener(PortProtection::onFluidPlace);
        bus.addListener(PortProtection::onTrample);
        bus.addListener(PortProtection::onTool);
        bus.addListener(PortProtection::onDetonate);
        bus.addListener(PortProtection::onPiston);
        bus.addListener(PortProtection::onRightClick);
        bus.addListener(PortProtection::onBucket);
        bus.addListener(PortProtection::onGriefing);
        bus.addListener(PortProtection::onSpawn);
        bus.addListener(PortProtection::onFalling);
        bus.addListener(PortProtection::onFallingTick);
    }

    // ---------------------------------------------------------------- the rules

    public static boolean exempt(Entity who) {
        return who instanceof Player p && p.isCreative() && p.hasPermissions(2);
    }

    /** The port-local position of {@code pos} when it is inside the protected bounds, else null. */
    private static BlockPos localIn(Level level, BlockPos pos) {
        if (level.isClientSide() || level.getServer() == null) return null;
        PortData d = PortData.get(level.getServer());
        if (!d.isHere(level)) return null;
        BlockPos l = Port.local(d, pos);
        return PortSite.inBounds(l.getX(), l.getY(), l.getZ()) ? l : null;
    }

    private static boolean inGarden(BlockPos local) {
        return PortSite.inGarden(local.getX(), local.getY(), local.getZ());
    }

    /** Something that grows: what the garden lets you put down and take up. */
    public static boolean isPlant(BlockState state) {
        return state.getBlock() instanceof BushBlock || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)
                || state.is(BlockTags.FLOWERS) || state.is(BlockTags.LEAVES)
                || state.getBlock() instanceof BonemealableBlock && !state.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                || state.is(net.minecraft.world.level.block.Blocks.SUGAR_CANE) || state.is(net.minecraft.world.level.block.Blocks.BAMBOO)
                || state.is(net.minecraft.world.level.block.Blocks.MELON) || state.is(net.minecraft.world.level.block.Blocks.PUMPKIN)
                || state.is(net.minecraft.world.level.block.Blocks.CACTUS);
    }

    /** What a plant leaves behind when it grows: wood, roots, mushroom caps. It can be cleared from the garden, not put there. */
    public static boolean isGrowth(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(net.minecraft.world.level.block.Blocks.MANGROVE_ROOTS) || state.is(net.minecraft.world.level.block.Blocks.MUDDY_MANGROVE_ROOTS)
                || state.is(net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM_BLOCK) || state.is(net.minecraft.world.level.block.Blocks.RED_MUSHROOM_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.MUSHROOM_STEM) || state.is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT)
                || state.is(BlockTags.WART_BLOCKS) || state.is(net.minecraft.world.level.block.Blocks.BEE_NEST) || state.is(net.minecraft.world.level.block.Blocks.VINE)
                || state.is(net.minecraft.world.level.block.Blocks.MOSS_CARPET) || state.is(net.minecraft.world.level.block.Blocks.AZALEA) || state.is(net.minecraft.world.level.block.Blocks.FLOWERING_AZALEA);
    }

    /** May this block be broken here? (Pure rule; the events below call it.) */
    public static boolean mayBreak(Level level, BlockPos pos, BlockState state, Entity who) {
        BlockPos l = localIn(level, pos);
        if (l == null || exempt(who)) return true;
        return inGarden(l) && l.getY() >= 0 && (isPlant(state) || isGrowth(state));
    }

    /** May this block be placed here? */
    public static boolean mayPlace(Level level, BlockPos pos, BlockState placed, Entity who) {
        BlockPos l = localIn(level, pos);
        if (l == null || exempt(who)) return true;
        return inGarden(l) && (isPlant(placed) || placed.getBlock() instanceof FarmBlock && l.getY() == PortSite.FLOOR_Y);
    }

    // ---------------------------------------------------------------- events

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        if (!mayBreak(level, event.getPos(), event.getState(), event.getPlayer())) {
            event.setCanceled(true);
            if (event.getPlayer() instanceof ServerPlayer sp) sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.port.protected"), true);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        if (!mayPlace(level, event.getPos(), event.getPlacedBlock(), event.getEntity())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer sp) sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.port.protected"), true);
            return;
        }
        if (event.getEntity() instanceof ServerPlayer sp) {
            BlockPos l = localIn(level, event.getPos());
            if (l != null && inGarden(l) && isPlant(event.getPlacedBlock())) Story.award(sp, "garden_planted");
        }
    }

    private static void onMultiPlace(BlockEvent.EntityMultiPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        for (var snap : event.getReplacedBlockSnapshots())
            if (!mayPlace(level, snap.getPos(), event.getPlacedBlock(), event.getEntity())) {
                event.setCanceled(true);
                return;
            }
    }

    /** Lava and water meeting can't make stone inside the port. */
    private static void onFluidPlace(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof Level level && localIn(level, event.getPos()) != null) {
            event.setNewState(event.getOriginalState());
            event.setCanceled(true);
        }
    }

    private static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getLevel() instanceof Level level && localIn(level, event.getPos()) != null) event.setCanceled(true);
    }

    /** Tilling, stripping, path-making: only tilling, only in the garden. */
    private static void onTool(BlockEvent.BlockToolModificationEvent event) {
        if (!(event.getLevel() instanceof Level level) || event.isSimulated()) return;
        BlockPos l = localIn(level, event.getPos());
        if (l == null || exempt(event.getPlayer())) return;
        boolean tilling = event.getItemAbility() == net.neoforged.neoforge.common.ItemAbilities.HOE_TILL;
        if (!(tilling && inGarden(l))) event.setCanceled(true);
    }

    /** Explosions happen (a badly flown lander still hurts), but they take no port blocks with them. */
    private static void onDetonate(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        if (level.isClientSide() || level.getServer() == null) return;
        PortData d = PortData.get(level.getServer());
        if (!d.isHere(level)) return;
        event.getAffectedBlocks().removeIf(p -> {
            BlockPos l = Port.local(d, p);
            return PortSite.inBounds(l.getX(), l.getY(), l.getZ());
        });
    }

    private static void onPiston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof Level level)) return;
        if (localIn(level, event.getPos()) != null || localIn(level, event.getFaceOffsetPos()) != null) {
            event.setCanceled(true);
            return;
        }
        net.minecraft.core.Direction dir = event.getDirection();
        if (event.getPistonMoveType().isExtend) {
            // Every block the piston would move (slime and honey carry blocks sideways), and where it would go.
            var helper = event.getStructureHelper();
            if (helper == null || !helper.resolve()) return;
            for (BlockPos p : helper.getToPush())
                if (localIn(level, p) != null || localIn(level, p.relative(dir)) != null) {
                    event.setCanceled(true);
                    return;
                }
            for (BlockPos p : helper.getToDestroy())
                if (localIn(level, p) != null) {
                    event.setCanceled(true);
                    return;
                }
            return;
        }
        // Pulling back: the head is still out, so the game can't say yet what will come. Walk it here: the
        // block in front of the head, and whatever slime or honey hangs on to, up to a piston's twelve.
        java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        open.add(event.getPos().relative(dir, 2));
        int moved = 0;
        while (!open.isEmpty() && moved <= 12) {
            BlockPos p = open.poll();
            if (!seen.add(p)) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            moved++;
            if (localIn(level, p) != null || localIn(level, p.relative(dir.getOpposite())) != null) {
                event.setCanceled(true);
                return;
            }
            // A moved block shoves the line in front of it along (towards the piston), sticky or not.
            BlockPos ahead = p.relative(dir.getOpposite());
            if (!ahead.equals(event.getPos()) && !ahead.equals(event.getFaceOffsetPos())) open.add(ahead);
            if (s.isStickyBlock()) for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) open.add(p.relative(d));
        }
    }

    /** Sand and gravel don't start to fall inside the port: the block stays where it was. */
    private static void onFalling(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.item.FallingBlockEntity f && event.getLevel() instanceof ServerLevel level
                && localIn(level, f.blockPosition()) != null) {
            event.setCanceled(true);
            // The game has already taken the block out to make the falling one: put it back.
            if (level.getBlockState(f.blockPosition()).isAir()) level.setBlock(f.blockPosition(), f.getBlockState(), 3);
        }
    }

    /** One thrown in from outside (a cannon in the lot) breaks up over the port instead of landing on it. */
    private static void onFallingTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.item.FallingBlockEntity f) || f.level().isClientSide()) return;
        // Where it is, and where this tick will take it: a flat, fast one can cross the edge and land in one step.
        if (localIn(f.level(), f.blockPosition()) == null
                && localIn(f.level(), BlockPos.containing(f.position().add(f.getDeltaMovement()))) == null) return;
        if (f.dropItem) f.spawnAtLocation(f.getBlockState().getBlock());
        f.discard();
    }

    /** Called from the bucket mixin: nothing is poured onto the port, by hand from outside it or by a dispenser. */
    public static boolean blocksPour(Level level, BlockPos pos, @org.jetbrains.annotations.Nullable Player who) {
        return (who == null || !exempt(who)) && localIn(level, pos) != null;
    }

    /** Called from the dispenser mixin: a dispenser never fires into the port (powder snow, shulker boxes, anything). */
    public static boolean blocksDispense(Level level, BlockPos target) {
        return localIn(level, target) != null;
    }

    /** Called from the fluid mixin: no liquid spreads into the port (from the lot, the land around, or the sky). */
    public static boolean blocksFluid(net.minecraft.world.level.LevelAccessor level, BlockPos pos) {
        return level instanceof Level l && localIn(l, pos) != null;
    }

    /** Items that change the world without placing a block the place event sees: buckets, fire, bone meal. */
    private static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (exempt(event.getEntity())) return;
        ItemStack held = event.getItemStack();
        BlockPos target = event.getPos(), beside = target.relative(event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace());
        BlockPos l = localIn(level, target), lb = localIn(level, beside);
        if (l == null && lb == null) return;
        boolean garden = l != null && inGarden(l);
        if (held.getItem() instanceof BucketItem || held.getItem() instanceof FlintAndSteelItem || held.getItem() instanceof FireChargeItem
                || held.is(ItemTags.CREEPER_IGNITERS)) {
            event.setUseItem(TriState.FALSE);
        } else if (held.getItem() instanceof BoneMealItem && !garden) {
            event.setUseItem(TriState.FALSE);
        }
    }

    /** Buckets work on whatever the player is looking at, block or not: none are used by anyone standing in the port. */
    private static void onBucket(PlayerInteractEvent.RightClickItem event) {
        if (exempt(event.getEntity()) || !(event.getItemStack().getItem() instanceof BucketItem)) return;
        if (localIn(event.getLevel(), event.getEntity().blockPosition()) != null) event.setCanceled(true);
    }

    private static void onGriefing(EntityMobGriefingEvent event) {
        Entity e = event.getEntity();
        if (e != null && localIn(e.level(), e.blockPosition()) != null) event.setCanGrief(false);
    }

    /** Nothing hostile spawns inside the port, whatever Mars sends. */
    private static void onSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Enemy) || event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.COMMAND
                || event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG) return;
        if (localIn(event.getLevel().getLevel(), BlockPos.containing(event.getX(), event.getY(), event.getZ())) != null) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- air and warmth (Ad Astra)

    private static boolean airTried;
    private static Object oxygenApi, temperatureApi;
    private static Method setOxygen, setTemperature;
    /** Room temperature, in Ad Astra's degrees. */
    private static final short WARM = 20;

    private static void findApi() {
        if (airTried) return;
        airTried = true;
        try {
            Class<?> oxygen = Class.forName("earth.terrarium.adastra.api.systems.OxygenApi");
            oxygenApi = oxygen.getField("API").get(null);
            setOxygen = oxygen.getMethod("setOxygen", Level.class, Collection.class, boolean.class);
            Class<?> temperature = Class.forName("earth.terrarium.adastra.api.systems.TemperatureApi");
            temperatureApi = temperature.getField("API").get(null);
            setTemperature = temperature.getMethod("setTemperature", Level.class, Collection.class, short.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            if (net.neoforged.fml.ModList.get().isLoaded("ad_astra")) AllClear.LOGGER.warn("[PORT] Ad Astra's oxygen API was not found; the port's rooms won't hold air", e);
            setOxygen = null;
        }
    }

    /** Gives every air cell of the port oxygen and room temperature. Nothing happens without Ad Astra. */
    public static void air(ServerLevel level, PortData d) {
        findApi();
        if (setOxygen == null) return;
        List<BlockPos> cells = new ArrayList<>(PortSite.airCells().size());
        for (BlockPos l : PortSite.airCells()) cells.add(d.origin().offset(l));
        try {
            setOxygen.invoke(oxygenApi, level, cells, true);
            setTemperature.invoke(temperatureApi, level, cells, WARM);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("[PORT] could not set the port's air", e);
            setOxygen = null;
        }
    }

    /** Every five seconds while a player is within 160 blocks of the port. */
    static void airTick(ServerLevel level, PortData d) {
        BlockPos o = d.origin();
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - (o.getX() + PortSite.CENTRE_X), dz = p.getZ() - o.getZ();
            if (dx * dx + dz * dz < 160 * 160 && p.getY() < o.getY() + 120) {
                air(level, d);
                return;
            }
        }
    }
}
