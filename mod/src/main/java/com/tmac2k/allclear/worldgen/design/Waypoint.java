package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Fun review backlog 18: a STEWARD survey pylon, toppled, on the line from the crash site to the
 * facility (placed by {@link com.tmac2k.allclear.world.Waypoints}). A broken black stump on a chipped
 * footing, capped with a cyan hex light, and the rest of the mast lying on the ground, its lit head
 * pointing at the facility. Drawn unrotated: the piece's variant is the bearing (degrees clockwise from
 * north) the mast falls along. The origin is the first free block above the ground at the stump.
 */
public final class Waypoint implements Design {
    /** How far from the stump the mast's head lies. */
    public static final int LENGTH = 11;
    /** Every block the design writes is within this many blocks of the origin, sideways. */
    public static final int RADIUS = LENGTH + 2;

    /** Local (x, z) of the mast block {@code i} blocks from the stump along {@code bearing}. */
    public static int[] along(int bearing, int i) {
        double a = Math.toRadians(bearing);
        return new int[]{(int) Math.round(Math.sin(a) * i), (int) Math.round(-Math.cos(a) * i)};
    }

    @Override
    public void build(Builder b) {
        BlockState panel = ModBlocks.BLACK_GLOSSY_PANEL.get().defaultBlockState();
        BlockState light = ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState();
        BlockState rubble = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        // The footing: 3x3, flush with the ground, two corners broken off.
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) {
                if (x != 0 && z != 0 && b.chance(x, -1, z, 0.5)) continue;
                b.set(x, -1, z, panel);
                b.foundation(x, -1, z, panel);
            }
        // The stump, snapped two blocks up, and its light still burning.
        clearSoft(b, 0, 0, 0, 4);
        b.soft(0, 0, 0, panel);
        b.soft(0, 1, 0, panel);
        b.soft(0, 2, 0, light);
        // The mast where it fell, following the ground; a light every fourth block and at the head. It never lands
        // on a tree: a column whose ground is a log is skipped.
        int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
        for (int i = 2; i <= LENGTH; i++) {
            int[] at = along(b.variant, i);
            if (at[0] == lastX && at[1] == lastZ) continue;
            lastX = at[0];
            lastZ = at[1];
            if (!b.columnInChunk(at[0], at[1])) continue;
            int y = ground(b, at[0], at[1]);
            if (y == Integer.MIN_VALUE) continue;
            clearSoft(b, at[0], y, at[1], 3);
            b.soft(at[0], y, at[1], i == LENGTH || i % 4 == 0 ? light : panel);
        }
        // Broken pieces scattered round the stump.
        for (int k = 0; k < 5; k++) {
            int x = b.layout.nextInt(7) - 3, z = b.layout.nextInt(7) - 3;
            if (Math.abs(x) <= 1 && Math.abs(z) <= 1) continue;
            if (!b.columnInChunk(x, z)) continue;
            int y = ground(b, x, z);
            if (y != Integer.MIN_VALUE) b.soft(x, y, z, k % 2 == 0 ? rubble : panel);
        }
    }

    /** Clears plants, snow and leaves from {@code y} up {@code height} blocks; never a log, a stone or anything built. */
    static void clearSoft(Builder b, int x, int y, int z, int height) {
        for (int yy = y; yy < y + height; yy++) {
            BlockState s = b.get(x, yy, z);
            if (!s.isAir() && (s.canBeReplaced() || s.is(BlockTags.LEAVES)) && s.getFluidState().isEmpty())
                b.set(x, yy, z, Blocks.AIR.defaultBlockState());
        }
    }

    /**
     * Local y of the first free block over the ground at a column, looking down through plants and leaves but not
     * logs; {@link Integer#MIN_VALUE} when that ground is a log (a tree) or the column is outside the chunk drawn.
     */
    static int ground(Builder b, int x, int z) {
        if (!b.columnInChunk(x, z)) return Integer.MIN_VALUE;
        BlockPos p = b.world(x, 0, z);
        var level = b.level();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(p.getX(), level.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ()), p.getZ());
        while (m.getY() > level.getMinBuildHeight()) {
            BlockState below = level.getBlockState(m.below());
            if (below.isAir() || below.canBeReplaced() || below.is(BlockTags.LEAVES)) m.move(0, -1, 0);
            else break;
        }
        if (level.getBlockState(m.below()).is(BlockTags.LOGS)) return Integer.MIN_VALUE;
        return m.getY() - b.world(0, 0, 0).getY();
    }
}
