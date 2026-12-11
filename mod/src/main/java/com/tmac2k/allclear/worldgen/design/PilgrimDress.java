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

    static final Car NOSE = new Car("nose", 12, 27, new int[]{15, 21}, new int[]{21}, 23, 17, 0, 4, new int[]{14, 22}, 24, false);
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
     * over grime, soot, heat tint and the dark window frames; MEND over hull plate or wreckage (the breach); CLEAR takes
     * wreckage away.
     */
    enum Kind { OUTSIDE, WALL, CLEAN, PAINT, MEND, CLEAR }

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
        stern(m);
        roof(m);
        sponsons(m);
        nose(m);
        // collars(m): tried Dec 10 and dropped: evenly spaced frames at the joints read as a train's gangway bellows.
        hood(m);
        bow(m);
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
                    for (int sy = LIP; sy <= BAND_TOP; sy++) put(m, sx, sy, CrashSite.hwAt(sx, sy) * side, dark, Kind.WALL);   // the flank tucks in low: each row's own face
                // Clean the grime and soot speckle off the upper flank: damage reads from shapes, not colour noise.
                if (sx > -27)   // the cap keeps its engine soot
                    for (int sy = car.band() ? BAND_TOP + 1 : STRIPE - 1; sy <= top - 2; sy++) {
                        int lz = CrashSite.hwAt(sx, sy) * side;
                        // Between the band and the stripe, a flat repaint: the wreck's dark patches there made the band's top edge ragged (critique, Dec 10).
                        Kind k = car.band() && sy < STRIPE ? Kind.PAINT : Kind.CLEAN;
                        if (sy != STRIPE && sy != STRIPE + 1)
                            m.putIfAbsent(new BlockPos(sx, sy, lz), new Piece(sx, sy, lz, white, k));
                    }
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
            // The belly's skin plain dark: the wreck's basalt flecks read as patterned tiles from below (critique, Dec 10).
            for (int sx = car.x0(); sx <= car.x1(); sx++)
                for (int lz = 0; lz <= CrashSite.hwAt(sx, 0); lz++)
                    m.putIfAbsent(new BlockPos(sx, 0, lz * side), new Piece(sx, 0, lz * side, dark, Kind.PAINT));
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


    /** The stern bells' centres (lz) and row: see {@link CrashSite#engine} and {@link PilgrimRefit#bellCell}. */
    static final int[] BELLS = {-3, 3};
    static final int BELL_Y = 4;

    /** In the octagon of radius r round a bell: an r-by-r square with its corners cut. */
    static boolean oct(int dz, int dv, int r) {
        return dz <= r && dv <= r && !(dz == r && dv >= r - 1 && r > 2) && !(dv == r && dz >= r - 1 && r > 2) && !(r == 2 && dz == 2 && dv == 2);
    }

    /**
     * The stern (plan zone F): the bells were two dark boxes on a flat dark wall, so from astern the thruster grilles
     * read as barred windows on a caboose. Now:
     * <ul>
     *   <li>each bell stands in a cowl drum seven across, a collar flush with the cap whose outer ring tapers aft in
     *       slopes, the two drums joined by a web between them;</li>
     *   <li>the bells' rims ringed in amber;</li>
     *   <li>a shadow ledge over the engines, heat vents above it, the web between the drums solid;</li>
     *   <li>two swept dorsal fins on the tail's roof edges with nav lamps on their tips, red to port, green to
     *       starboard: the outline from every side now ends in something.</li>
     * </ul>
     * The bells' throats and the flame path behind them stay clear, as do the machines' cells (machines win anyway).
     */
    private static void stern(Map<BlockPos, Piece> m) {
        int cap = CrashSite.LEN0;
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get()), orange = s(ModBlocks.HULL_PLATE_ORANGE.get());
        for (int sy = BELL_Y - 4; sy <= BELL_Y + 4; sy++)
            for (int lz = -7; lz <= 7; lz++) {
                int dv = Math.abs(sy - BELL_Y);
                boolean collar = false, bell = false, throat = false;
                int near = 99;
                for (int c : BELLS) {
                    int dz = Math.abs(lz - c);
                    collar |= oct(dz, dv, 3);
                    bell |= oct(dz, dv, 2);
                    throat |= dz <= 1 && dv <= 1;
                    near = Math.min(near, dz);
                }
                // The collar, flush against the cap: everything in the drums but the throats.
                if (collar && !throat) put(m, cap - 1, sy, lz, dark, Kind.OUTSIDE);
                // Its outer ring a block further aft, tapering: slopes over and under, plate at the sides and the web.
                if (collar && !bell) {
                    BlockState ring = sy > BELL_Y && near <= 2 ? darkSlope.setValue(HullSlopeBlock.FACING, Direction.EAST)
                            : sy < BELL_Y && near <= 2 ? darkSlope.setValue(HullSlopeBlock.FACING, Direction.EAST).setValue(HullSlopeBlock.HALF, Half.TOP)
                            : dark;
                    put(m, cap - 2, sy, lz, ring, Kind.OUTSIDE);
                }
                // (Amber rims round the bells, tried Dec 10: partial rings read as a pair of eyes from astern. Critique.)
            }
        // The shadow ledge over the engines and the heat vents above it.
        BlockState ledge = s(ModBlocks.HULL_PANEL_DARK.get()).setValue(HullPanelBlock.FACING, Direction.DOWN);
        for (int lz = -6; lz <= 6; lz++) put(m, cap - 1, BELL_Y + 4, lz, ledge, Kind.OUTSIDE);
        BlockState vent = s(ModBlocks.HULL_VENT.get()).setValue(HullVentBlock.FACING, Direction.WEST);
        for (int lz : new int[]{-4, -3, -2, 2, 3, 4}) put(m, cap, BELL_Y + 5, lz, vent, Kind.WALL);
        // The web between the drums solid from sill to ledge: a lone chain or hatch down the middle read as a nose.
        for (int sy = BELL_Y - 3; sy <= BELL_Y + 3; sy++) put(m, cap - 1, sy, 0, dark, Kind.OUTSIDE);
        // The dorsal fins: three rows on the tail's roof edges, the leading edge raked at 45 degrees, the trailing
        // edge flush with the stern, the middle row in the livery orange.
        int roof = CrashSite.roofTop(cap);
        for (int side : new int[]{-1, 1}) {
            int base = CrashSite.hwAt(cap, roof) * side;
            for (int row = 1; row <= 2; row++) {   // two rows: three read as horns from astern (critique, Dec 10)
                int front = cap + 6 - row;
                int lz = row == 2 ? base + side : base;          // the top row a block outboard: a cant, not ears (a full 45-degree
                                                                 // cant read as a twisted tower from the quarters, Dec 10)
                for (int sx = cap; sx < front; sx++) put(m, sx, roof + row, lz, row == 1 ? orange : dark, Kind.OUTSIDE);
                put(m, front, roof + row, lz, darkSlope.setValue(HullSlopeBlock.FACING, Direction.WEST), Kind.OUTSIDE);
            }
            BlockState lamp = side < 0 ? s(Blocks.REDSTONE_TORCH)
                    : s(ModBlocks.LIGHT_STRIPS.get("green").get()).setValue(LightStripBlock.FACING, Direction.UP).setValue(LightStripBlock.ACROSS, false);
            put(m, cap + 1, roof + 3, base + side, lamp, Kind.OUTSIDE);
        }
    }

    /**
     * Equipment on the roof edges (plan zone E, the reviewer's "uneven clusters, two big, several small, never evenly
     * spaced"): the top edge was a ruler line from every side. Each is {first column, length, side, height}; they sit
     * on the outer two rows of the roof, clear of the keels' lanes (lz -2..2) and the trim crystals (lz 3).
     */
    static final int[][] CLUSTERS = {{-17, 6, -1, 2}, {14, 6, 1, 2}, {-4, 4, 1, 1}};   // three housings: six read as a checkerboard from above (critique, Dec 10)

    private static void roof(Map<BlockPos, Piece> m) {
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get());
        BlockState lid = s(ModBlocks.HULL_PANEL.get()).setValue(HullPanelBlock.FACING, Direction.UP);
        // Each cluster on a dark base plate a block longer at both ends, so the small ones read as fitted kit, not debris.
        BlockState plinth = s(ModBlocks.HULL_PANEL.get()).setValue(HullPanelBlock.FACING, Direction.UP);   // light: calm roof round the kit
        for (int[] c : CLUSTERS)
            for (int sx = c[0] - 1; sx <= c[0] + c[1]; sx++) {
                int top = CrashSite.roofTop(sx), edge = CrashSite.hwAt(sx, top);
                if (!CrashSite.seam(sx)) for (int lz = edge - 1; lz <= edge; lz++) put(m, sx, top + 1, lz * c[2], plinth, Kind.OUTSIDE);
            }
        for (int[] c : CLUSTERS) {
            int x0 = c[0], x1 = c[0] + c[1] - 1, side = c[2], h = c[3];
            Direction o = out(side);
            BlockState vent = s(ModBlocks.HULL_VENT.get()).setValue(HullVentBlock.FACING, o);
            for (int row = 1; row <= h; row++) {
                int a = x0 + row - 1, z = x1 - row + 1;           // each row a step shorter at both ends
                for (int sx = a; sx <= z; sx++) {
                    int top = CrashSite.roofTop(sx), edge = CrashSite.hwAt(sx, top);
                    for (int lz = edge - 1; lz <= edge; lz++) {
                        BlockState st = sx == a && c[1] > 2 ? darkSlope.setValue(HullSlopeBlock.FACING, Direction.EAST)
                                : sx == z && c[1] > 2 ? darkSlope.setValue(HullSlopeBlock.FACING, Direction.WEST)
                                : row == 1 && lz == edge && Math.floorMod(sx - a, 2) == 1 ? vent : dark;
                        put(m, sx, top + row, lz * side, st, Kind.OUTSIDE);
                    }
                }
            }
            // A light lid on the top row, and on the big ones an aerial and an amber lamp.
            for (int sx = x0 + h; sx <= x1 - h; sx++) {
                int top = CrashSite.roofTop(sx), edge = CrashSite.hwAt(sx, top);
                for (int lz = edge - 1; lz <= edge; lz++) put(m, sx, top + h + 1, lz * side, lid, Kind.OUTSIDE);
            }
            if (h >= 2) {
                int top = CrashSite.roofTop(x0 + h), edge = CrashSite.hwAt(x0 + h, top) - 1;
                put(m, x0 + h, top + h + 1, edge * side, s(Blocks.LIGHTNING_ROD), Kind.OUTSIDE);
                put(m, x1 - h, top + h + 1, edge * side, s(ModBlocks.LIGHT_STRIPS.get("orange").get())
                        .setValue(LightStripBlock.FACING, Direction.UP).setValue(LightStripBlock.ACROSS, false), Kind.OUTSIDE);
            }
        }
    }

    /**
     * The underside, which depends on where the refit hung her belly thrusters, so it goes on after the machines
     * and the legs, into air only: a shroud round every belly thruster (a dark collar at the nozzle, a thin skirt a
     * row below, the nozzle's own column left open for the flame), so the exhaust comes out of a housing, not a
     * flat floor; and brackets on the legs (wedges fore and aft at the hip, a brace outboard, a hydraulic line).
     */
    public static List<Piece> underside(List<PilgrimRefit.Machine> machines) {
        Map<BlockPos, Piece> m = new LinkedHashMap<>();
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get());
        for (PilgrimRefit.Machine t : machines) {
            if (t.kind() != PilgrimRefit.Kind.THRUSTER || t.facing() != Direction.UP) continue;
            int sx = t.sx(), sy = t.sy(), lz = t.lz();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                put(m, sx + d.getStepX(), sy, lz + d.getStepZ(), dark, Kind.OUTSIDE);
                put(m, sx + d.getStepX(), sy - 1, lz + d.getStepZ(), s(ModBlocks.HULL_PANEL_DARK.get()).setValue(HullPanelBlock.FACING, d), Kind.OUTSIDE);
            }
        }
        for (int[] leg : PilgrimRefit.LEGS) {
            int sx = leg[0], lz = leg[1], side = Integer.signum(lz);
            BlockState wedge = darkSlope.setValue(HullSlopeBlock.HALF, Half.TOP);
            put(m, sx - 1, -1, lz, wedge.setValue(HullSlopeBlock.FACING, Direction.EAST), Kind.OUTSIDE);
            put(m, sx + 1, -1, lz, wedge.setValue(HullSlopeBlock.FACING, Direction.WEST), Kind.OUTSIDE);
            put(m, sx, -1, lz + side, wedge.setValue(HullSlopeBlock.FACING, in(side)), Kind.OUTSIDE);
            put(m, sx, -2, lz - side, s(Blocks.CHAIN), Kind.OUTSIDE);
        }
        return new ArrayList<>(m.values());
    }

    /** Puts the underside on, into air only. */
    public static int underside(Builder b, List<PilgrimRefit.Machine> machines) {
        int n = 0;
        for (Piece p : underside(machines)) {
            int y = CrashSite.BASE + p.sy();
            if (!b.get(p.sx(), y, p.lz()).isAir()) continue;
            b.set(p.sx(), y, p.lz(), p.state());
            n++;
        }
        return n;
    }

    /**
     * Sponsons (plan zone C): equipment pods on the cabin and cargo flanks, the secondary masses that break the side
     * outline and the building read. Each is {first column, length, side, bottom row}, staggered car to car and side
     * to side, clear of the port hatch (sx 1) and its ladder. Two deep: a light pod over a dark keel-slope, its top
     * bevelled back to the hull, a vent in its face and an amber lamp at its after end.
     */
    static final int[][] SPONSONS = {{3, 5, 1, 3}, {-5, 4, -1, 3}, {-17, 4, 1, 3}, {-15, 5, -1, 3}};

    private static void sponsons(Map<BlockPos, Piece> m) {
        BlockState white = s(ModBlocks.HULL_PLATE.get()), dark = s(ModBlocks.HULL_PLATE_DARK.get());
        BlockState slope = s(ModBlocks.HULL_PLATE_SLOPE.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get());
        for (int[] p : SPONSONS) {
            int x0 = p[0], x1 = p[0] + p[1] - 1, side = p[2], y0 = p[3];
            Direction o = out(side), i = in(side);
            BlockState vent = s(ModBlocks.HULL_VENT.get()).setValue(HullVentBlock.FACING, o);
            for (int sx = x0; sx <= x1; sx++) {
                int hw = CrashSite.hwAt(sx, 5), inner = (hw + 1) * side, outer = (hw + 2) * side;
                boolean end = sx == x0 || sx == x1;
                // Under: a dark wedge tucking back to the hull.
                put(m, sx, y0 - 1, inner, darkSlope.setValue(HullSlopeBlock.FACING, i).setValue(HullSlopeBlock.HALF, Half.TOP), Kind.OUTSIDE);
                // The body, two rows, two deep; the vent mid-face.
                for (int sy = y0; sy <= y0 + 1; sy++) {
                    put(m, sx, sy, inner, white, Kind.OUTSIDE);
                    put(m, sx, sy, outer, sy == y0 && sx == (x0 + x1) / 2 ? vent : end ? dark : white, Kind.OUTSIDE);
                }
                // The top bevelled back to the hull.
                put(m, sx, y0 + 2, inner, slope.setValue(HullSlopeBlock.FACING, i), Kind.OUTSIDE);
            }
            put(m, x0 - 1, y0 + 1, (CrashSite.hwAt(x0, 5) + 2) * side, s(ModBlocks.LIGHT_STRIPS.get("orange").get())   // on its after face
                    .setValue(LightStripBlock.FACING, Direction.WEST).setValue(LightStripBlock.ACROSS, false), Kind.OUTSIDE);
        }
    }

    /**
     * The nose: the orange stripe carried forward from the cabin car onto it, so the ship reads as one hull, not three
     * cars and a cockpit (running out over the lit brow, its last columns one row); and the stepped rake smoothed,
     * a slope in every step of the roof where it comes down to the slit, clear of the canopy.
     */
    private static void nose(Map<BlockPos, Piece> m) {
        BlockState orange = s(ModBlocks.HULL_PLATE_ORANGE.get()), slope = s(ModBlocks.HULL_PLATE_SLOPE.get());
        for (int side : new int[]{-1, 1})
            for (int sx = NOSE.x0(); sx <= NOSE_STRIPE_END; sx++)
                for (int sy = STRIPE; sy <= STRIPE + 1; sy++) {
                    if (sx > NOSE_STRIPE_END - 2 && sy == STRIPE + 1) continue;
                    put(m, sx, sy, CrashSite.hwAt(sx, sy) * side, orange, Kind.WALL);
                }
        for (int sx = 28; sx <= CrashSite.LEN1; sx++) {
            int top = CrashSite.roofTop(sx);
            if (CrashSite.roofTop(sx - 1) <= top) continue;
            int hw = Math.min(CrashSite.hwAt(sx, top), CrashSite.hwAt(sx - 1, top + 1));
            for (int lz = -hw; lz <= hw; lz++) {
                if (CrashSite.canopyCell(sx, top + 1) && Math.abs(lz) <= CrashSite.canopyHw(sx, top + 1)) continue;
                put(m, sx, top + 1, lz, slope.setValue(HullSlopeBlock.FACING, Direction.WEST), Kind.OUTSIDE);
            }
        }
    }

    /** Where the stripe runs out on the nose, over the lit brow. */
    static final int NOSE_STRIPE_END = 25;

    /** The couplings between the cars. */
    static final int[] SEAMS = {11, -7, -19};

    /**
     * Structural collars over the couplings (the reviewer: "the dark gaps between the cars say four railway cars"):
     * each recessed neck becomes a dark frame standing a block proud of both cars' flanks and a block over the taller
     * roof, so the joints read as the hull's ribs, not gaps between wagons. The neck's own skin stays; the keels and
     * trim crystals never stand on a seam column.
     */
    private static void collars(Map<BlockPos, Piece> m) {
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get());
        for (int s : SEAMS) {
            int high = Math.max(CrashSite.roofTop(s - 1), CrashSite.roofTop(s + 1)) + 1;
            for (int sy = 0; sy <= high; sy++) {
                int a = CrashSite.hwAt(s - 1, Math.min(sy, CrashSite.roofTop(s - 1))), b = CrashSite.hwAt(s + 1, Math.min(sy, CrashSite.roofTop(s + 1)));
                int reach = Math.max(a, b) + 1;
                if (sy == high) reach = Math.max(CrashSite.hwAt(s - 1, CrashSite.roofTop(s - 1)), CrashSite.hwAt(s + 1, CrashSite.roofTop(s + 1)));
                int neck = CrashSite.hwAt(s, sy);
                for (int lz = neck + 1; lz <= reach; lz++)
                    for (int side : new int[]{-1, 1}) {
                        // Its outer corners bevelled, over the roof and under the keel, like the cars' own.
                        BlockState st = lz == reach && sy == high ? darkSlope.setValue(HullSlopeBlock.FACING, in(side))
                                : lz == reach && sy == 0 ? darkSlope.setValue(HullSlopeBlock.FACING, in(side)).setValue(HullSlopeBlock.HALF, Half.TOP)
                                : dark;
                        put(m, s, sy, lz * side, st, Kind.OUTSIDE);
                        if (lz == 0) break;
                    }
            }
        }
    }

    /**
     * The nose hood: the prow carried two blocks past the hull and the 45-degree rake a block past that, a lip that throws it into shadow like
     * the painting's heavy brow over its lit chin slot; and the stern's top edge cut back, so in profile she tapers
     * aft instead of ending square.
     */
    private static void hood(Map<BlockPos, Piece> m) {
        BlockState white = s(ModBlocks.HULL_PLATE.get()), slope = s(ModBlocks.HULL_PLATE_SLOPE.get()), lit = s(Blocks.OCHRE_FROGLIGHT);
        BlockState soffit = s(ModBlocks.HULL_PANEL_DARK.get()).setValue(HullPanelBlock.FACING, Direction.DOWN);
        int tip = CrashSite.LEN1, slit = CrashSite.roofTop(tip), hw = CrashSite.hwAt(tip, slit);
        // The prow: the lit slit run two blocks further out, narrowing, a dark soffit under it (clear of the retros'
        // flames at lz +-2), and the hood over it reaching a block past its tip, so the nose leans out over the chin.
        for (int k = 0; k <= 3; k++) {
            int sx = tip + k, w = Math.max(1, hw - k);
            for (int lz = -w; lz <= w; lz++) {
                if (k >= 1 && k <= 2) {
                    put(m, sx, slit, lz, lit, Kind.OUTSIDE);
                    if (Math.abs(lz) < 2) put(m, sx, slit - 1, lz, soffit, Kind.OUTSIDE);
                }
                put(m, sx, slit + 1, lz, k == 3 ? slope.setValue(HullSlopeBlock.FACING, Direction.WEST) : white, Kind.OUTSIDE);
            }
        }
        int cap = CrashSite.LEN0, roof = CrashSite.roofTop(cap), edge = CrashSite.hwAt(cap, roof);
        for (int lz = -edge + 1; lz <= edge - 1; lz++)
            put(m, cap, roof, lz, slope.setValue(HullSlopeBlock.FACING, Direction.EAST), Kind.WALL);   // over the roof's own plate
    }

    /** The chin under the bow: row -1 over these columns (lz -3..3), row -2 over CHIN2 (lz -2..2). */
    static final int CHIN_X0 = 15, CHIN_X1 = 28, CHIN2_X0 = 16, CHIN2_X1 = 27;

    /** The lowest row of her keel at a column once dressed: the chin under the bow, 0 elsewhere. */
    public static int keelRow(int sx) {
        return sx >= CHIN2_X0 && sx <= CHIN2_X1 ? -2 : sx >= CHIN_X0 && sx <= CHIN_X1 ? -1 : 0;
    }

    /**
     * The bow made the biggest mass, as in the painting (the reviewer: "the cross-section is the same extrusion nose to
     * tail, and that is the whole train problem"). The shell itself also lays out her interior and the story's places,
     * so the new bow is built on at the refit, outside it: the wreck lost it in the crash.
     * <ul>
     *   <li>a chin: the keel under the nose dropped two rows, ramped up to the belly aft, stepping back under the
     *       slit forward like the bands above it, its sides bevelled; the belly thrusters under it sit in its bottom
     *       row ({@link #keelRow});</li>
     *   <li>cheeks: the nose's dark lower flank a block proud, tapered at both ends, bevelled into the brow and the
     *       keel, with the nose's vents in their faces.</li>
     * </ul>
     */
    private static void bow(Map<BlockPos, Piece> m) {
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), darkSlope = s(ModBlocks.HULL_PLATE_DARK_SLOPE.get());
        BlockState under = darkSlope.setValue(HullSlopeBlock.HALF, Half.TOP);
        // A light lip along the chin's upper sides and under the cheeks, like the keel's: the chin reads as its own plate,
        // not one black slab with the flank (review, Dec 10).
        BlockState lip = s(ModBlocks.HULL_PLATE_SLOPE.get()).setValue(HullSlopeBlock.HALF, Half.TOP);
        for (int sy = -1; sy >= -2; sy--) {
            int x0 = sy == -1 ? CHIN_X0 : CHIN2_X0, x1 = sy == -1 ? CHIN_X1 : CHIN2_X1, w = sy == -1 ? 3 : 2;
            for (int sx = x0; sx <= x1; sx++)
                for (int lz = -w; lz <= w; lz++) {
                    BlockState st = sx == x0 ? under.setValue(HullSlopeBlock.FACING, Direction.EAST)
                            : sx == x1 ? under.setValue(HullSlopeBlock.FACING, Direction.WEST)
                            : Math.abs(lz) == w ? (sy == -1 ? lip : under).setValue(HullSlopeBlock.FACING, in(Integer.signum(lz)))
                            : dark;
                    put(m, sx, sy, lz, st, Kind.OUTSIDE);
                }
        }
        int c0 = 13, c1 = 27;
        for (int side : new int[]{-1, 1}) {
            Direction o = out(side), i = in(side);
            for (int sx = c0 - 1; sx <= c1 + 1; sx++) {
                int lz = (CrashSite.hwAt(sx, 5) + 1) * side;
                boolean aft = sx == c0 - 1, fore = sx == c1 + 1;
                for (int sy = 1; sy <= 4; sy++) {
                    BlockState st = aft ? darkSlope.setValue(HullSlopeBlock.FACING, Direction.EAST)
                            : fore ? darkSlope.setValue(HullSlopeBlock.FACING, Direction.WEST)
                            : sy == 3 && sx >= 21 && sx <= 23 ? s(ModBlocks.HULL_VENT.get()).setValue(HullVentBlock.FACING, o)
                            : dark;
                    put(m, sx, sy, lz, st, Kind.OUTSIDE);
                }
                if (aft || fore) continue;
                put(m, sx, 5, lz, darkSlope.setValue(HullSlopeBlock.FACING, i), Kind.OUTSIDE);           // into the brow
                put(m, sx, 0, lz, lip.setValue(HullSlopeBlock.FACING, i), Kind.OUTSIDE);                 // into the keel, lit
                put(m, sx, 0, lz - side, dark, Kind.OUTSIDE);
            }
        }
    }
    private static void put(Map<BlockPos, Piece> m, int sx, int sy, int lz, BlockState state, Kind kind) {
        m.put(new BlockPos(sx, sy, lz), new Piece(sx, sy, lz, state, kind));
    }

    /** The underside on the refit's estimate: sixteen belly shrouds of four plates and four panels, and the leg brackets. */
    static final double UNDERSIDE_MASS = 16 * 8 * 0.25 + 4 * 3 * 0.125;

    /** What the dress adds to her weight, on the refit's own estimate ({@link PilgrimRefit#mass}). */
    public static double mass() {
        double m = 0;
        for (Piece p : plan()) if (p.kind() == Kind.OUTSIDE) m += PilgrimRefit.mass(p.state());   // the rest replace hull cells
        return m + UNDERSIDE_MASS;
    }

    /**
     * Where along her length the dress's weight sits: the sum of mass times sx over the pieces {@link #mass} counts
     * (the underside's shrouds and brackets are spread fore and aft, so they're left at her centre). The bow's chin
     * and raked prow make it front-heavy, which the keels have to be placed for.
     */
    public static double momentX() {
        double mx = 0;
        for (Piece p : plan()) if (p.kind() == Kind.OUTSIDE) mx += PilgrimRefit.mass(p.state()) * p.sx();
        return mx;
    }

    /** Puts the dress on: clears first, then each piece only where the hull leaves room for it. Returns how many went down. */
    public static int dress(Builder b) {
        int n = 0;
        List<Piece> plan = plan();
        for (Kind pass : new Kind[]{Kind.CLEAR, Kind.MEND, Kind.CLEAN, Kind.PAINT, Kind.WALL, Kind.OUTSIDE})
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
            case PAINT -> fits(here, Kind.WALL) || fits(here, Kind.CLEAN);   // any plate, soot or frame: a flat repaint
            case CLEAN -> b == ModBlocks.HULL_PLATE_GRIMY.get() || b == ModBlocks.HULL_PLATE_SCORCHED.get() || b == Blocks.BROWN_TERRACOTTA || b == Blocks.POLISHED_BASALT
                    || b == Blocks.TERRACOTTA || b == Blocks.ORANGE_TERRACOTTA || b == Blocks.POLISHED_DEEPSLATE;   // window frames too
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
