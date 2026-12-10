package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.block.HullPanelBlock;
import com.tmac2k.allclear.block.HullSlopeBlock;
import com.tmac2k.allclear.block.HullVentBlock;
import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The Pilgrim's dress: the detail her refit puts on the outside of the hull so she stops reading as a long box
 * (docs/pilgrim-detail-plan.md). Phase 0 dresses the cabin car only, as a sample: a clean 45-degree shoulder and
 * keel bevel instead of stepped stairs, trapdoor-thin shadow ledges under the stripe and under the shoulder, ribs
 * at the car's ends and middle with an amber slot, raised plates, a row of recessed vents, a hood over the hatch,
 * and half the grime speckle cleaned off the flanks.
 *
 * <p>Everything is in the refit's straight frame (sx along the ship, sy up from the cabin keel, lz across, port
 * negative). {@link #plan()} needs no level, so the refit can weigh the dress before it builds anything; {@link
 * #dress} puts each piece down only where the hull leaves room for it, so players' own fittings and the refit's
 * machines (placed after) win.
 */
public final class PilgrimDress {
    /** The sample car: the cabin, between the couplings at sx -7 and 11. */
    static final int CAR0 = -6, CAR1 = 10;
    /** Rows of the cabin car's section (see {@link CrashSite#hwAt}): the stripe, the shoulder, the bottom lip. */
    static final int STRIPE = 7, SHOULDER = 10, LIP = 2;

    /** Where a piece may go: OUTSIDE only into air or the old stair/slab chamfers; WALL only over plain hull plate. */
    enum Kind { OUTSIDE, WALL }

    public record Piece(int sx, int sy, int lz, BlockState state, Kind kind) {}

    private PilgrimDress() {}

    static BlockState s(Block b) {
        return b.defaultBlockState();
    }

    /** The way out of the hull on a side (-1 port, +1 starboard), and the way back in. */
    static Direction out(int side) {
        return side < 0 ? Direction.NORTH : Direction.SOUTH;
    }

    static Direction in(int side) {
        return out(side).getOpposite();
    }

    /** Every piece of the dress, last-wins per cell. */
    public static List<Piece> plan() {
        Map<BlockPos, Piece> m = new LinkedHashMap<>();
        BlockState slope = s(ModBlocks.HULL_PLATE_SLOPE.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get());
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), white = s(ModBlocks.HULL_PLATE.get());
        for (int side : new int[]{-1, 1}) {
            Direction o = out(side), i = in(side);
            BlockState panel = s(ModBlocks.HULL_PANEL.get()).setValue(HullPanelBlock.FACING, o);
            BlockState ledge = s(ModBlocks.HULL_PANEL.get()).setValue(HullPanelBlock.FACING, Direction.DOWN);
            int wall = 7 * side, skin = 8 * side;
            for (int sx = CAR0; sx <= CAR1; sx++) {
                // The shoulder: two slopes make one 45-degree bevel from the flank's top edge to the roof.
                put(m, sx, SHOULDER, 7 * side, slope.setValue(HullSlopeBlock.FACING, i), Kind.OUTSIDE);
                put(m, sx, SHOULDER + 1, 6 * side, slope.setValue(HullSlopeBlock.FACING, i), Kind.OUTSIDE);
                // The keel: the stepped tuck under the bottom lip (7 -> 5 -> 4) filled out to one dark bevel.
                put(m, sx, LIP - 1, 7 * side, darkSlope.setValue(HullSlopeBlock.FACING, i).setValue(HullSlopeBlock.HALF, Half.TOP), Kind.OUTSIDE);
                put(m, sx, LIP - 1, 6 * side, dark, Kind.OUTSIDE);
                put(m, sx, LIP - 2, 6 * side, darkSlope.setValue(HullSlopeBlock.FACING, i).setValue(HullSlopeBlock.HALF, Half.TOP), Kind.OUTSIDE);
                put(m, sx, LIP - 2, 5 * side, dark, Kind.OUTSIDE);
                // Shadow ledges: a plate under the stripe (an eyebrow over the windows) and a lip under the shoulder.
                put(m, sx, STRIPE - 1, skin, ledge, Kind.OUTSIDE);
                put(m, sx, SHOULDER - 1, skin, ledge, Kind.OUTSIDE);
            }
            // Ribs: the car's two ends and its middle, the ledges stopping against them. The middle rib carries an amber slot.
            for (int sx : new int[]{CAR0, 4, CAR1})
                for (int sy = LIP; sy <= SHOULDER - 1; sy++) put(m, sx, sy, skin, panel, Kind.OUTSIDE);
            BlockState slot = s(ModBlocks.LIGHT_STRIPS.get("orange").get()).setValue(LightStripBlock.FACING, o).setValue(LightStripBlock.ACROSS, false);
            put(m, 4, 3, skin, slot, Kind.OUTSIDE);
            put(m, 4, 4, skin, slot, Kind.OUTSIDE);
            // Raised plates and vents, different on each side: the port side has the hatch at sx 0..2.
            int[][] plates = side > 0 ? new int[][]{{-4, -1}, {6, 8}} : new int[][]{{-4, -2}};
            for (int[] p : plates)
                for (int sx = p[0]; sx <= p[1]; sx++)
                    for (int sy = 3; sy <= 4; sy++) put(m, sx, sy, skin, panel, Kind.OUTSIDE);
            BlockState vent = s(ModBlocks.HULL_VENT.get()).setValue(HullVentBlock.FACING, o);
            int v0 = side > 0 ? 1 : 6;
            for (int sx = v0; sx <= v0 + 2; sx++) put(m, sx, 3, wall, vent, Kind.WALL);
            // Clean half the grime and soot speckle off the flank: damage reads from shapes, not colour noise.
            for (int sx = CAR0; sx <= CAR1; sx++)
                for (int sy = LIP; sy <= SHOULDER - 1; sy++)
                    if (sy != STRIPE && sy != STRIPE + 1 && Math.floorMod(sx * 7 + sy * 3 + side, 5) < 3)
                        m.putIfAbsent(new BlockPos(sx, sy, wall), new Piece(sx, sy, wall, white, Kind.WALL));
        }
        // A hood over the port hatch.
        BlockState hood = s(ModBlocks.HULL_PANEL_DARK.get()).setValue(HullPanelBlock.FACING, Direction.DOWN);
        for (int sx = PilgrimRefit.HATCH_X - 1; sx <= PilgrimRefit.HATCH_X + 1; sx++) put(m, sx, 4, PilgrimRefit.HATCH_LZ - 1, hood, Kind.OUTSIDE);
        return new ArrayList<>(m.values());
    }

    private static void put(Map<BlockPos, Piece> m, int sx, int sy, int lz, BlockState state, Kind kind) {
        m.put(new BlockPos(sx, sy, lz), new Piece(sx, sy, lz, state, kind));
    }

    /** What the dress adds to her weight, on the refit's own estimate ({@link PilgrimRefit#mass}). */
    public static double mass() {
        double m = 0;
        for (Piece p : plan()) m += PilgrimRefit.mass(p.state());
        return m;
    }

    /** Puts the dress on: each piece only where the hull leaves room for it. Returns how many went down. */
    public static int dress(Builder b) {
        int n = 0;
        for (Piece p : plan()) {
            int y = CrashSite.BASE + p.sy();
            if (!fits(b.get(p.sx(), y, p.lz()), p.kind())) continue;
            b.set(p.sx(), y, p.lz(), p.state());
            n++;
        }
        return n;
    }

    /** Whether a piece of this kind may replace what is there now. */
    static boolean fits(BlockState here, Kind kind) {
        Block b = here.getBlock();
        if (kind == Kind.WALL)
            return b == ModBlocks.HULL_PLATE.get() || b == ModBlocks.HULL_PLATE_GRIMY.get() || b == ModBlocks.HULL_PLATE_SCORCHED.get();
        return here.isAir() || here.canBeReplaced() || b instanceof StairBlock && isHull(b) || b instanceof SlabBlock && isHull(b);
    }

    static boolean isHull(Block b) {
        return b == ModBlocks.HULL_PLATE_STAIRS.get() || b == ModBlocks.HULL_PLATE_DARK_STAIRS.get() || b == ModBlocks.HULL_PLATE_SLAB.get()
                || b == ModBlocks.HULL_PLATE_DARK_SLAB.get() || b == ModBlocks.HULL_PLATE_GRIMY_SLAB.get() || b == ModBlocks.HULL_PLATE_SCORCHED_SLAB.get();
    }
}
