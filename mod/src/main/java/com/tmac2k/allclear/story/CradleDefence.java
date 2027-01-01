package com.tmac2k.allclear.story;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSite;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * CRADLE-01 against the living world: nothing claws or digs through the lab (doors, trapdoors and gates aside), and no
 * hostile mob spawns by itself in its rooms. The two wild caves (C1, C2) and the open ground keep their spawns. A world
 * without a sited lab is not touched.
 */
public final class CradleDefence {
    private CradleDefence() {}

    /** Natural caves: things may still live there. */
    private static final java.util.Set<String> WILD = java.util.Set.of("C1", "C2");

    public static void register(IEventBus bus) {
        bus.addListener(CradleDefence::onSpawnCheck);
        bus.addListener(CradleDefence::onLiftDoor);
    }

    /** A lift's landing doors open for the cabin and for nobody's hand: behind them may be a hundred blocks of nothing. */
    private static void onLiftDoor(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getBlockState(event.getPos()).is(BlockTags.DOORS)) return;
        BlockPos l = local(level, event.getPos());
        if (l == null || !com.tmac2k.allclear.cradle.rooms.Lifts.landingDoor(l)) return;
        event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
        event.getEntity().displayClientMessage(net.minecraft.network.chat.Component.translatable("allclear.cradle.lift_door"), true);
    }

    private static void onSpawnCheck(MobSpawnEvent.PositionCheck event) {
        var how = event.getSpawnType();
        if (how != MobSpawnType.NATURAL && how != MobSpawnType.CHUNK_GENERATION && how != MobSpawnType.REINFORCEMENT && how != MobSpawnType.PATROL) return;
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        if (room(event.getLevel().getLevel(), BlockPos.containing(event.getX(), event.getY(), event.getZ())))
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    /** For a machine inside the lab, the spot before the Ore Hall's front door (W5, in the Spine); else null. */
    public static BlockPos frontDoor(ServerLevel level, BlockPos machine) {
        BlockPos l = local(level, machine);
        if (l == null || !keepsAt(l)) return null;
        var data = CradleSite.Data.get(level.getServer());
        return CradleStory.world(data.origin(), data.rotation(), new BlockPos(130, 100, 112));
    }

    /** Whether a claw or a dig must leave this block alone. */
    public static boolean keeps(Level level, BlockPos pos, BlockState state) {
        if (state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.FENCE_GATES)) return false;
        BlockPos l = local(level, pos);
        return l != null && keepsAt(l);
    }

    /** Whether a spot is in one of the lab's own rooms. */
    public static boolean room(Level level, BlockPos pos) {
        BlockPos l = local(level, pos);
        return l != null && roomAt(l);
    }

    /** In lab coordinates: any card's box with its skin and the four blocks under its floor, and the lift shafts. */
    public static boolean keepsAt(BlockPos p) {
        for (var c : CradlePlan.CARDS.values()) for (var b : c.boxes()) if (in(b, p, 1, 4)) return true;
        for (var lift : CradlePlan.LIFTS) if (in(lift.box(), p, 1, 1)) return true;
        return false;
    }

    public static boolean roomAt(BlockPos p) {
        for (var c : CradlePlan.CARDS.values()) {
            if (c.open() || WILD.contains(c.id())) continue;
            for (var b : c.boxes()) if (in(b, p, 0, 0)) return true;
        }
        return false;
    }

    private static boolean in(CradlePlan.Box b, BlockPos p, int skin, int under) {
        return p.getX() >= b.x0() - skin && p.getX() <= b.x1() + skin && p.getZ() >= b.z0() - skin && p.getZ() <= b.z1() + skin
                && p.getY() >= b.y0() - under && p.getY() <= b.y1() + skin;
    }

    /** The spot in lab coordinates, or null where there is no lab. */
    private static BlockPos local(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || server.dimension() != Level.OVERWORLD) return null;
        var data = CradleSite.Data.get(server.getServer());
        if (data.origin() == null) return null;
        Rotation r = data.rotation();
        BlockPos l = CradleStory.lab(data.origin(), r, pos);
        // Far from the lab: answered without going through the rooms.
        return l.getX() < CradlePlan.X0 - 8 || l.getX() > CradlePlan.X1 + 8 || l.getZ() < CradlePlan.Z0 - 8 || l.getZ() > CradlePlan.Z1 + 8 ? null : l;
    }
}
