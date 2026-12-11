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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The Pilgrim's dress: the detail her refit puts on the outside of the hull so she stops reading as a long box
 * (docs/pilgrim-detail-plan.md). On every car, worked out from the hull's own shape ({@link CrashSite#roofTop},
 * {@link CrashSite#hwAt}):
 * <ul>
 *   <li>a clean 45-degree shoulder bevel (two slopes) in place of the stepped stairs, and a keel bevel under the
 *       bottom lip, its upper row light so the lip catches the light over the dark below;</li>
 *   <li>a new dark lower band on the rear cars, so the whole ship is light over dark like the painting;</li>
 *   <li>one shadow ledge, a plate three pixels thick hung under the stripe (an eyebrow over the windows; on the nose a
 *       brow over the lit strip);</li>
 *   <li>dark ribs mid-car, every five or six blocks, stopping under the stripe, some with an amber slot; no ribs at the
 *       car ends, where the dark couplings already make the joint;</li>
 *   <li>recessed vents, a different count and row on every car; amber lights under the belly;</li>
 *   <li>the grime speckle off the upper flanks (the tail's engine soot stays), and the old port breach made good:
 *       its hanging plates, chains, vines and rods cleared and the flank plated through.</li>
 * </ul>
 *
 * <p>Everything is in the refit's straight frame (sx along the ship, sy up from the cabin keel, lz across, port
 * negative). {@link #plan()} needs no level, so the refit can weigh the dress before it builds anything; {@link
 * #dress} puts each piece down only where the hull leaves room for it, so players' own fittings and the refit's
 * machines (placed after) win.
 */
public final class PilgrimDress {
    /**
     * One car of the dress: its columns, its ribs, its amber-slotted ribs, its vents (first column starboard and
     * port, how many, which row: different on every car), its belly lights, how far forward its keel bevel runs, and
     * whether it gets a dark lower band (the nose
     * has its own).
     */
    record Car(String name, int x0, int x1, int[] ribs, int[] slots, int ventStbd, int ventPort, int vents, int ventY, int[] belly, int keel1, boolean band) {}

    static final Car NOSE = new Car("nose", 12, 27, new int[]{15, 21}, new int[]{21}, 23, 17, 3, 4, new int[]{14, 22}, 24, false);
    static final Car CABIN = new Car("cabin", -6, 10, new int[]{-2, 4}, new int[]{4}, 1, 6, 3, 3, new int[]{-3, 9}, 10, true);
    static final Car CARGO = new Car("cargo", -18, -8, new int[]{-16, -11}, new int[]{-11}, -14, -9, 2, 2, new int[]{-13}, -8, true);
    static final Car TAIL = new Car("tail", -28, -20, new int[]{-21}, new int[]{}, -27, -27, 4, 3, new int[]{-24}, -20, true);
    static final List<Car> CARS = List.of(NOSE, CABIN, CARGO, TAIL);

    /** The stripe rows on the rear cars, and the dark lower band under them. */
    static final int STRIPE = 7, BAND_TOP = 4, LIP = 2;
    /** The port breach the crash tore (see {@link CrashSite#breach}): its flank is plated through and its hanging wreckage cleared. */
    static final int BREACH_X0 = -8, BREACH_X1 = 7;

    /**
     * Where a piece may go: OUTSIDE into air, the old chamfers or wreckage; WALL over hull plate (light or dark); CLEAN only
     * over grime and soot; MEND over hull plate or wreckage (the breach); CLEAR takes wreckage away.
     */
    enum Kind { OUTSIDE, WALL, CLEAN, MEND, CLEAR }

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

    /** The side thrusters' nozzles and the cell they fire into stay clear (sx 30-31 at sy 8 forward, -25/-26 at sy 6 aft). */
    static boolean nozzle(int sx, int sy) {
        return (sx == -25 || sx == -26) && Math.abs(sy - 6) <= 1 || (sx == 30 || sx == 31) && Math.abs(sy - 8) <= 1;
    }

    /** Every piece of the dress, last-wins per cell. */
    public static List<Piece> plan() {
        Map<BlockPos, Piece> m = new LinkedHashMap<>();
        for (Car car : CARS) car(m, car);
        breach(m);
        return new ArrayList<>(m.values());
    }

    private static void car(Map<BlockPos, Piece> m, Car car) {
        BlockState slope = s(ModBlocks.HULL_PLATE_SLOPE.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get());
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), white = s(ModBlocks.HULL_PLATE.get());
        BlockState ledge = s(ModBlocks.HULL_PANEL.get()).setValue(HullPanelBlock.FACING, Direction.DOWN);
        BlockState amber = s(ModBlocks.LIGHT_STRIPS.get("orange").get());
        for (int side : new int[]{-1, 1}) {
            Direction o = out(side), i = in(side);
            BlockState rib = s(ModBlocks.HULL_PANEL_DARK.get()).setValue(HullPanelBlock.FACING, o);
            for (int sx = car.x0(); sx <= car.x1(); sx++) {
                int top = CrashSite.roofTop(sx), hw = CrashSite.hwAt(sx, 5), wall = hw * side, skin = (hw + 1) * side;
                // The shoulder: two slopes make one 45-degree bevel from the flank's top edge to the roof.
                put(m, sx, top - 1, hw * side, slope.setValue(HullSlopeBlock.FACING, i), Kind.OUTSIDE);
                put(m, sx, top, (hw - 1) * side, slope.setValue(HullSlopeBlock.FACING, i), Kind.OUTSIDE);
                // The keel: the stepped tuck under the bottom lip filled out to one bevel, its upper row light.
                if (sx <= car.keel1()) {
                    put(m, sx, LIP - 1, hw * side, slope.setValue(HullSlopeBlock.FACING, i).setValue(HullSlopeBlock.HALF, Half.TOP), Kind.OUTSIDE);
                    if (hw - 1 > CrashSite.hwAt(sx, 1)) put(m, sx, LIP - 1, (hw - 1) * side, dark, Kind.OUTSIDE);
                    put(m, sx, LIP - 2, (hw - 1) * side, darkSlope.setValue(HullSlopeBlock.FACING, i).setValue(HullSlopeBlock.HALF, Half.TOP), Kind.OUTSIDE);
                    if (hw - 2 > CrashSite.hwAt(sx, 0)) put(m, sx, LIP - 2, (hw - 2) * side, dark, Kind.OUTSIDE);
                }
                // The rear cars' dark lower band, so the whole ship has the painting's light-over-dark body.
                if (car.band())
                    for (int sy = LIP; sy <= BAND_TOP; sy++) put(m, sx, sy, wall, dark, Kind.WALL);
                // Clean the grime and soot speckle off the upper flank: damage reads from shapes, not colour noise. The tail keeps its engine soot.
                if (sx > -24)
                    for (int sy = car.band() ? BAND_TOP + 1 : STRIPE - 1; sy <= top - 2; sy++)
                        if (sy != STRIPE && sy != STRIPE + 1)
                            m.putIfAbsent(new BlockPos(sx, sy, wall), new Piece(sx, sy, wall, white, Kind.CLEAN));
            }
            // Ribs mid-car, dark against the light flank, stopping under the stripe so it runs unbroken.
            for (int sx : car.ribs()) {
                int top = CrashSite.roofTop(sx), skin = (CrashSite.hwAt(sx, 5) + 1) * side;
                for (int sy = LIP; sy <= STRIPE - 2; sy++) if (!nozzle(sx, sy)) put(m, sx, sy, skin, rib, Kind.OUTSIDE);
            }
            for (int sx : car.slots()) {
                int skin = (CrashSite.hwAt(sx, 5) + 1) * side;
                for (int sy = LIP; sy <= LIP + 1; sy++)
                    put(m, sx, sy, skin, amber.setValue(LightStripBlock.FACING, o).setValue(LightStripBlock.ACROSS, false), Kind.OUTSIDE);
            }
            // One shadow ledge, full length of the car, under the stripe (an eyebrow over the windows; on the nose, the brow
            // over its lit strip). Three at near-equal spacing read as the floors of a building (review, Dec 10).
            for (int sx = car.x0(); sx <= car.x1(); sx++) {
                int top = CrashSite.roofTop(sx), skin = (CrashSite.hwAt(sx, 5) + 1) * side;
                for (int sy : new int[]{STRIPE - 1})
                    if (!nozzle(sx, sy)) put(m, sx, sy, skin, ledge, Kind.OUTSIDE);
            }
            // A row of recessed vents in the lower flank.
            BlockState vent = s(ModBlocks.HULL_VENT.get()).setValue(HullVentBlock.FACING, o);
            int v0 = side > 0 ? car.ventStbd() : car.ventPort();
            for (int sx = v0; sx < v0 + car.vents(); sx++) put(m, sx, car.ventY(), CrashSite.hwAt(sx, 5) * side, vent, Kind.WALL);
            // Amber lights under the belly, either side of the keel.
            for (int sx : car.belly())
                put(m, sx, -1, 3 * side, amber.setValue(LightStripBlock.FACING, Direction.DOWN).setValue(LightStripBlock.ACROSS, true), Kind.OUTSIDE);
        }
    }

    /**
     * The old port breach made good: what the crash left hanging off the flank (torn plates, chains, vines, rods,
     * strips) goes, and the flank's own cells there become plain plate, or orange on the stripe rows.
     */
    private static void breach(Map<BlockPos, Piece> m) {
        BlockState white = s(ModBlocks.HULL_PLATE.get()), orange = s(ModBlocks.HULL_PLATE_ORANGE.get()), air = s(Blocks.AIR);
        for (int sx = BREACH_X0; sx <= BREACH_X1; sx++) {
            int hw = CrashSite.hwAt(sx, 5);
            for (int sy = LIP; sy <= CrashSite.roofTop(sx) - 2; sy++) {
                for (int lz = hw + 1; lz <= hw + 2; lz++) m.putIfAbsent(new BlockPos(sx, sy, -lz), new Piece(sx, sy, -lz, air, Kind.CLEAR));
                boolean stripe = sy == STRIPE || sy == STRIPE + 1;
                m.putIfAbsent(new BlockPos(sx, sy, -hw), new Piece(sx, sy, -hw, stripe ? orange : white, Kind.MEND));
            }
        }
    }

    private static void put(Map<BlockPos, Piece> m, int sx, int sy, int lz, BlockState state, Kind kind) {
        m.put(new BlockPos(sx, sy, lz), new Piece(sx, sy, lz, state, kind));
    }

    /** What the dress adds to her weight, on the refit's own estimate ({@link PilgrimRefit#mass}). */
    public static double mass() {
        double m = 0;
        for (Piece p : plan()) if (p.kind() == Kind.OUTSIDE) m += PilgrimRefit.mass(p.state());   // the rest replace hull cells
        return m;
    }

    /** Puts the dress on: clears first, then each piece only where the hull leaves room for it. Returns how many went down. */
    public static int dress(Builder b) {
        int n = 0;
        List<Piece> plan = plan();
        for (Kind pass : new Kind[]{Kind.CLEAR, Kind.MEND, Kind.CLEAN, Kind.WALL, Kind.OUTSIDE})
            for (Piece p : plan) {
                if (p.kind() != pass) continue;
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
        return switch (kind) {
            case WALL -> plate(b) || b == ModBlocks.HULL_PLATE_DARK.get();
            case CLEAN -> b == ModBlocks.HULL_PLATE_GRIMY.get() || b == ModBlocks.HULL_PLATE_SCORCHED.get();
            case MEND -> plate(b) || wreckage(here);
            case CLEAR -> !here.isAir() && wreckage(here);
            case OUTSIDE -> here.isAir() || here.canBeReplaced() || isHull(b) || wreckage(here);
        };
    }

    /** Light hull plate, clean or worn, and the crash's heat-tinted terracotta round the wound. */
    static boolean plate(Block b) {
        return b == ModBlocks.HULL_PLATE.get() || b == ModBlocks.HULL_PLATE_GRIMY.get() || b == ModBlocks.HULL_PLATE_SCORCHED.get()
                || b == ModBlocks.TORN_HULL_PLATE.get() || b == ModBlocks.TORN_HULL_PLATE_ORANGE.get()
                || b == Blocks.TERRACOTTA || b == Blocks.ORANGE_TERRACOTTA || b == Blocks.BROWN_TERRACOTTA;
    }

    /** What the crash hung off the breach: torn and sooty plates, their stair lips, chains, vines, rods, bars, strips. */
    static boolean wreckage(BlockState s) {
        Block b = s.getBlock();
        return b == ModBlocks.TORN_HULL_PLATE.get() || b == ModBlocks.TORN_HULL_PLATE_ORANGE.get() || b == ModBlocks.HULL_PLATE_SCORCHED.get()
                || b == ModBlocks.HULL_PLATE.get() || b == ModBlocks.HULL_PLATE_DARK_STAIRS.get() || b == ModBlocks.HULL_PLATE_STAIRS.get()
                || b instanceof LightStripBlock || s.is(Blocks.CHAIN) || s.is(Blocks.IRON_BARS) || s.is(Blocks.LIGHTNING_ROD)
                || s.is(Blocks.WEEPING_VINES) || s.is(Blocks.WEEPING_VINES_PLANT) || s.is(Blocks.POLISHED_DEEPSLATE_WALL)
                || s.is(Blocks.OCHRE_FROGLIGHT);
    }

    static boolean isHull(Block b) {
        return b == ModBlocks.HULL_PLATE_STAIRS.get() || b == ModBlocks.HULL_PLATE_DARK_STAIRS.get() || b == ModBlocks.HULL_PLATE_SLAB.get()
                || b == ModBlocks.HULL_PLATE_DARK_SLAB.get() || b == ModBlocks.HULL_PLATE_GRIMY_SLAB.get() || b == ModBlocks.HULL_PLATE_SCORCHED_SLAB.get();
    }
}
