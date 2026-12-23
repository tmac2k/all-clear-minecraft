package com.tmac2k.allclear.worldgen;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import com.tmac2k.allclear.worldgen.design.Ruins;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.jetbrains.annotations.Nullable;

/**
 * How each structure lays out its pieces. A layout picks the structure's origin (usually the middle of
 * the chosen chunk at ground level) and adds {@link BuildPiece}s, each drawn by a {@link Design}.
 */
public final class Layouts {
    @FunctionalInterface
    public interface Layout {
        Optional<Structure.GenerationStub> place(Structure.GenerationContext ctx);
    }

    private static final Map<String, Layout> LAYOUTS = new HashMap<>();

    static {
        // L1: the Pilgrim crash site. One piece, 81x81 (clearing and thinned forest), ravine 20 blocks down.
        // The lander sits at the average ground height under it, in its own impact crater.
        LAYOUTS.put("crash_site", Layouts::crashSite);
        // A2: a cluster of 2-5 ruined buildings joined by broken roads.
        LAYOUTS.put("ruins", Layouts::ruins);
        // S1-S4: the Facsimile settlement. Shared frame for every piece: centered, gate to local +z.
        LAYOUTS.put("settlement", Layouts::settlement);
        // T1-T6: STEWARD's facility. Shared frame for every piece: centered, entrance in the -z face.
        LAYOUTS.put("facility", Layouts::facility);
        // P1: a Keystone Protocol bunker, half-buried; the entrance at the chunk middle faces local -z.
        // Never in a river, swamp pool or sea: the rooms run 50 blocks back under the ground.
        LAYOUTS.put("bunker", ctx -> dryFootprint(ctx, -15, -8, 15, 42) ? single(ctx, "bunker", -15, -12, -16, 15, 26, 42) : Optional.empty());
        // Lifeboat Field, Marian's surface port on Mars: one piece at the site the port picked when Mars loaded, never rotated.
        LAYOUTS.put("mars_port", ctx -> {
            BlockPos origin = com.tmac2k.allclear.port.Port.siteFor(ctx.seed());
            if (origin == null) return Optional.empty();
            return Optional.of(new Structure.GenerationStub(origin, (StructurePiecesBuilder b) -> b.addPiece(new BuildPiece("lifeboat_field", origin,
                    Rotation.NONE, com.tmac2k.allclear.port.PortSite.SEED, 0, -66, -12, -60, 108, 60, 60))));
        });
    }

    /** Ruin kinds and how often each turns up in a cluster. */
    private static final Ruins.Type[] RUIN_POOL;

    static {
        java.util.List<Ruins.Type> pool = new java.util.ArrayList<>();
        int[] weights = {3, 4, 1, 3, 2, 1, 2, 1, 3, 1, 2};   // in Ruins.Type order
        for (Ruins.Type t : Ruins.Type.values())
            for (int i = 0; i < weights[t.ordinal()]; i++) pool.add(t);
        RUIN_POOL = pool.toArray(new Ruins.Type[0]);
    }

    /** Where the survey skiff's landing deck stands, in the crash site's frame: off the port bow, clear of the reveal and the clearing (moved out for the bigger deck, Dec 4). */
    public static final int SCOUT_X = 64, SCOUT_Z = -38;

    /**
     * The crash site piece, plus the edge of a dead city. From the reveal on the port meadow (local
     * (11, -38), looking up the drag track toward +z) the skyline stays clear of the hull: one tall office
     * stands small and hazy beyond the tail with a water tower off to the right, and the rest of
     * the city lies behind the camera, which is what a player sees on walking out of the breach. So the first views
     * say "Earth, long abandoned" without a tower block standing over the wreck.
     */
    private static Optional<Structure.GenerationStub> crashSite(Structure.GenerationContext ctx) {
        int x0 = ctx.chunkPos().getMiddleBlockX(), z0 = ctx.chunkPos().getMiddleBlockZ();
        BlockPos origin = new BlockPos(x0, meanAround(ctx, 10), z0);
        Rotation rot = Rotation.getRandom(ctx.random());   // must stay the first draw: crashRotation() repeats it
        long seed = ctx.random().nextLong();
        // {local x, local z, ruin type}
        int[][] skyline = {
                {-90, 14, Ruins.Type.OFFICE.ordinal()},
                {-62, -92, Ruins.Type.APARTMENT.ordinal()},
                {-76, -8, Ruins.Type.WATER_TOWER.ordinal()},
                {-40, -82, Ruins.Type.OFFICE.ordinal()},
                {40, -86, Ruins.Type.PYLON.ordinal()},
                {-2, -96, Ruins.Type.APARTMENT.ordinal()},
        };
        java.util.List<BuildPiece> pieces = new java.util.ArrayList<>();
        pieces.add(new BuildPiece("crash_site", origin, rot, seed, 0, -70, -22, -56, 60, 34, 46));
        // L1b: the survey skiff on its landing deck off the port bow, turned a quarter so the wreck sees it
        // side on. The deck stands on the meadow as the clearing leaves it there (eased about 60% of the way
        // back from the wreck's level to the natural ground).
        BlockPos pad = origin.offset(new BlockPos(SCOUT_X, 0, SCOUT_Z).rotate(rot));
        int padY = origin.getY() + Math.round((groundY(ctx, pad.getX(), pad.getZ()) - origin.getY()) * 0.6f);
        pieces.add(new BuildPiece("scout_lander", new BlockPos(pad.getX(), padY, pad.getZ()), rot.getRotated(Rotation.COUNTERCLOCKWISE_90),
                seed ^ 0x5C007L, 0, com.tmac2k.allclear.worldgen.design.ScoutLander.MIN_X, com.tmac2k.allclear.worldgen.design.ScoutLander.MIN_Y,
                com.tmac2k.allclear.worldgen.design.ScoutLander.MIN_Z, com.tmac2k.allclear.worldgen.design.ScoutLander.MAX_X,
                com.tmac2k.allclear.worldgen.design.ScoutLander.MAX_Y, com.tmac2k.allclear.worldgen.design.ScoutLander.MAX_Z));
        java.util.Random r = new java.util.Random(seed);
        for (int[] s : skyline) {
            BlockPos at = origin.offset(new BlockPos(s[0], 0, s[1]).rotate(rot));
            Ruins.Type type = Ruins.Type.values()[s[2]];
            boolean tower = type == Ruins.Type.OFFICE;   // landmark offices build up to 19 wide and 48 high
            int bw = tower ? 20 : type.w, bh = tower ? 50 : type.h, bd = tower ? 20 : type.d;
            pieces.add(new BuildPiece("ruin", new BlockPos(at.getX(), groundY(ctx, at.getX(), at.getZ()), at.getZ()),
                    Rotation.getRandom(ctx.random()), r.nextLong(), type.ordinal() + Ruins.Type.values().length, -5, -2, -5, bw + 4, bh + 12, bd + 4));
        }
        return Optional.of(new Structure.GenerationStub(origin, (StructurePiecesBuilder b) -> pieces.forEach(b::addPiece)));
    }

    /**
     * Neighborhood themes: the first entry is the cluster's anchor, always built as a landmark 40-50
     * blocks high that rises over the canopy (residential: a 10-12 floor apartment slab; commercial and
     * municipal: a 10-12 floor office tower; roadside: a gas station with a motel block and a 34-38 high
     * sign pole; infrastructure: OVERPASS as a landmark is a 40-45 high cooling tower with its control
     * building and gantry; there is never more than one per cluster). The rest are the side streets' pool,
     * weighted to street infill (SHOP_ROW); the primary streets are all shop rows, sized by the layout into
     * continuous street walls. Wrecked cars come with the street pieces.
     */
    private static final Ruins.Type[][] THEMES = {
            {Ruins.Type.APARTMENT, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.HOUSE, Ruins.Type.HOUSE,
                    Ruins.Type.APARTMENT},                                                                                   // residential
            {Ruins.Type.OFFICE, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.OFFICE, Ruins.Type.APARTMENT,
                    Ruins.Type.BILLBOARD},                                                                                   // commercial
            {Ruins.Type.GAS_STATION, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.HOUSE, Ruins.Type.HOUSE,
                    Ruins.Type.BILLBOARD},                                                                                   // roadside
            {Ruins.Type.OVERPASS, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.PYLON, Ruins.Type.WATER_TOWER,
                    Ruins.Type.OVERPASS, Ruins.Type.RUBBLE},                                                                 // infrastructure
            {Ruins.Type.OFFICE, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.SHOP_ROW, Ruins.Type.APARTMENT, Ruins.Type.OFFICE,
                    Ruins.Type.WATER_TOWER},                                                                                 // municipal
    };

    /** Whether no water lies over a 4x4 grid of samples across a footprint centered on the chunk (any rotation). */
    static boolean dryFootprint(Structure.GenerationContext ctx, int minX, int minZ, int maxX, int maxZ) {
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ();
        int r = Math.max(Math.max(Math.abs(minX), Math.abs(maxX)), Math.max(Math.abs(minZ), Math.abs(maxZ)));
        for (int i = 0; i <= 3; i++)
            for (int j = 0; j <= 3; j++) {
                int x = cx - r + 2 * r * i / 3, z = cz - r + 2 * r * j / 3;
                int surface = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
                if (surface > groundY(ctx, x, z)) return false;
            }
        return true;
    }

    /**
     * Average ground height over a footprint, or MIN_VALUE if it is under water or varies by more than
     * 4 (plus 1 per 16 blocks of the footprint's longer side). Big footprints are sampled on a 4x4 grid.
     */
    static int plotHeight(Structure.GenerationContext ctx, BlockPos corner, Rotation rot, int w, int d) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        int g = w > 20 || d > 20 ? 3 : 2, tol = 4 + Math.max(w, d) / 16;
        for (int i = 0; i <= g; i++)
            for (int j = 0; j <= g; j++) {
                BlockPos p = corner.offset(new BlockPos((w - 1) * i / g, 0, (d - 1) * j / g).rotate(rot));
                int floor = groundY(ctx, p.getX(), p.getZ());
                int surface = ctx.chunkGenerator().getFirstOccupiedHeight(p.getX(), p.getZ(), Heightmap.Types.WORLD_SURFACE_WG,
                        ctx.heightAccessor(), ctx.randomState());
                if (surface > floor) return Integer.MIN_VALUE;   // water over it
                min = Math.min(min, floor); max = Math.max(max, floor); sum += floor; n++;
            }
        return max - min > tol ? Integer.MIN_VALUE : Math.round(sum / (float) n);
    }

    private static Optional<Structure.GenerationStub> ruins(Structure.GenerationContext ctx) {
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ();
        if (nearSetPiece(ctx.seed(), cx, cz)) return Optional.empty();
        int gy = groundY(ctx, cx, cz);
        // No towns in mushroom fields, dark forest or snow: the biome at the crossing decides.
        var biome = ctx.biomeSource().getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(cx), net.minecraft.core.QuartPos.fromBlock(gy),
                net.minecraft.core.QuartPos.fromBlock(cz), ctx.randomState().sampler());
        if (biome.is(net.minecraft.world.level.biome.Biomes.MUSHROOM_FIELDS) || biome.is(net.minecraft.world.level.biome.Biomes.DARK_FOREST)
                || biome.value().getBaseTemperature() < 0.1f) return Optional.empty();
        // A street's target level in half blocks: just over the ground, or a block over standing water.
        java.util.function.IntBinaryOperator level = (x, z) -> {
            int g = groundY(ctx, x, z), s = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                    ctx.heightAccessor(), ctx.randomState());
            return 2 * (s > g ? s + 2 : g + 1);
        };
        if (level.applyAsInt(cx, cz) != 2 * (gy + 1)) return Optional.empty();   // the crossing would be in water
        var r = ctx.random();
        int cy = gy + 1;                                                          // the crossing's surface: first free block
        BlockPos center = new BlockPos(cx, cy, cz);
        // A2: a recognizable kind of place, not a random mix. The first building is the one that names it.
        int themeIndex = r.nextInt(THEMES.length);
        Ruins.Type[] theme = THEMES[themeIndex];
        int seg = com.tmac2k.allclear.worldgen.design.Road.SEGMENT, half = com.tmac2k.allclear.worldgen.design.Road.HALF;
        int plazaEnd = com.tmac2k.allclear.worldgen.design.Road.PLAZA_END;
        // P2: the street plan, one of three by the cluster's random. Arm k runs out from the crossing to +x,
        // -x, +z, -z (Ruins.lot); arms k and k ^ 1 are one street through it.
        //  0 grid: two streets crossing, the landmark closing one arm's vista 34-42 out.
        //  1 high street: one long street through the crossing whose far arm bends 20-30 degrees, in
        //    sideways steps of 2-3 per piece; one side street; the landmark closes the bent arm.
        //  2 T-junction: a stem street meets a cross street; across from the stem, a small plaza, and the
        //    landmark behind it facing down the stem.
        int template = r.nextInt(3), main = r.nextInt(4), opp = main ^ 1;
        int[][] dir = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int[] arm = new int[4];
        for (int k = 0; k < 4; k++) arm[k] = 48 + r.nextInt(13);
        if (template == 0) arm[main] = 34 + r.nextInt(9);
        if (template == 1) {
            arm[main] = 54 + r.nextInt(7);
            int sideArm = main ^ (r.nextBoolean() ? 2 : 3);
            arm[sideArm] = 24 + r.nextInt(13);
            arm[sideArm ^ 1] = 0;
        }
        // Sideways offset of each piece of each arm (only the high street's far arm bends).
        int[][] lat = new int[4][];
        for (int k = 0; k < 4; k++) lat[k] = new int[arm[k] / seg + 3];
        if (template == 1) {
            int bend = 3 + r.nextInt(2), sgn = r.nextBoolean() ? 1 : -1;
            boolean alt = r.nextBoolean();                                       // 2, 3, 2, 3: 22.6 degrees; 3s: 26.6
            for (int i = bend + 1; i < lat[main].length; i++) lat[main][i] = lat[main][i - 1] + sgn * (alt && i % 2 == 0 ? 2 : 3);
        }
        java.util.function.IntBinaryOperator latAt = (k, a) -> lat[k][Math.max(0, Math.min(a / seg, lat[k].length - 1))];
        // Each arm is graded in half blocks at control points every Road.SEGMENT: flat through the crossing,
        // then following the ground at no more than half a block in three; where the ground runs away from
        // it by over 6 blocks the arm ends.
        int[][] hh = new int[4][];
        for (int k = 0; k < 4; k++) {
            int n = arm[k] / seg + 2;
            hh[k] = new int[n];
            for (int i = 0; i < n; i++) {
                if (i < 2) { hh[k][i] = 2 * cy; continue; }
                int prev = hh[k][i - 1];
                if (seg * (i - 1) >= arm[k]) { hh[k][i] = prev; continue; }
                int lt = lat[k][Math.min(i, lat[k].length - 1)];
                int t = level.applyAsInt(cx + dir[k][0] * seg * i + (k < 2 ? 0 : lt), cz + dir[k][1] * seg * i + (k < 2 ? lt : 0));
                int h = Math.max(prev - 2, Math.min(prev + 2, t));
                if (Math.abs(t - h) > 16) { arm[k] = Math.min(arm[k], seg * (i - 1)); hh[k][i] = prev; continue; }
                hh[k][i] = h;
            }
        }
        // The street's surface (half blocks) a distance along arm k: the same sum the street pieces draw.
        java.util.function.IntBinaryOperator roadAt = (k, a) -> {
            int i = Math.max(0, Math.min(a / seg, hh[k].length - 2));
            return com.tmac2k.allclear.worldgen.design.Road.grade(hh[k][i], hh[k][i + 1], a - seg * i);
        };
        // Lots front the streets: front wall 8 from the center line, right behind the 3-wide sidewalk (5-7);
        // a building is seated at the street's level when the ground under it is within 3 of that.
        record Plot(BlockPos corner, Rotation rot, Ruins.Type type, boolean landmark, int[] size, int front, long seed,
                    int floors, int spans, int pitch) {}
        java.util.List<Plot> plots = new java.util.ArrayList<>();
        java.util.List<net.minecraft.world.level.levelgen.structure.BoundingBox> taken = new java.util.ArrayList<>();
        java.util.function.BiFunction<Ruins.Lot, int[], net.minecraft.world.level.levelgen.structure.BoundingBox> foot = (lot, sz) ->
                net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(lot.corner(),
                        lot.corner().offset(new BlockPos(sz[0] - 1, 0, sz[2] - 1).rotate(lot.rot())));
        // A lot on arm k's side, `along` out and w wide; on a bent street it steps back to clear the street's
        // widest sideways jog over the lot, so no building stands in the sidewalk.
        interface LotOn { Ruins.Lot at(int k, int side, int along, int front, int w); }
        LotOn lotOn = (k, side, along, front, w) -> {
            int lt = latAt.applyAsInt(k, along);
            for (int a = along; a < along + w; a++) lt = side > 0 ? Math.max(lt, latAt.applyAsInt(k, a)) : Math.min(lt, latAt.applyAsInt(k, a));
            return Ruins.lot(k < 2 ? cx : cx + lt, k < 2 ? cz + lt : cz, k, side, along, front, w);
        };
        java.util.function.IntBinaryOperator seat = (py, ry) -> Math.abs(py + 1 - ry) <= 3 ? ry : py;
        // P0: the anchor landmark, guaranteed, and it closes a street's vista: centered on the street's axis
        // past its end (or past the plaza), facing back down it. Plots must be dry and near level
        // (plotHeight). No anchor, no cluster.
        Ruins.Type anchorType = theme[0];
        int[] as = Ruins.size(anchorType, true);
        int landArm = -1;
        BlockPos landAt = null;                                                   // the middle of its front wall
        if (template == 2) {
            int ex = cx + dir[opp][0] * plazaEnd, ez = cz + dir[opp][1] * plazaEnd;
            Ruins.Lot lot = Ruins.terminus(ex, ez, dir[opp][0], dir[opp][1], as[0]);
            int py = plotHeight(ctx, lot.corner(), lot.rot(), as[0], as[2]);
            if (py != Integer.MIN_VALUE) {
                plots.add(new Plot(lot.corner().atY(seat.applyAsInt(py, cy)), lot.rot(), anchorType, true, as, 8, r.nextLong(), 0, 0, 4));
                taken.add(foot.apply(lot, as));
                landAt = new BlockPos(ex, cy, ez);
                arm[opp] = 0;
            } else template = 0;                                                  // no room for the square: a plain crossing
        }
        if (plots.isEmpty())
            search:
            // (On the high street the straight arm first, so the avenue's axis runs true to the landmark.)
            for (int k : template == 1 ? new int[]{opp, main, main ^ 2, main ^ 3} : new int[]{main, opp, main ^ 2, main ^ 3})
                for (int back = 0; back < 3; back++) {
                    int end = arm[k] - seg * back;
                    if (end < 24) break;
                    int lt = latAt.applyAsInt(k, end - 1);
                    int ex = cx + dir[k][0] * end + (k < 2 ? 0 : lt), ez = cz + dir[k][1] * end + (k < 2 ? lt : 0);
                    Ruins.Lot lot = Ruins.terminus(ex, ez, dir[k][0], dir[k][1], as[0]);
                    int py = plotHeight(ctx, lot.corner(), lot.rot(), as[0], as[2]);
                    if (py == Integer.MIN_VALUE) continue;
                    int ry = (roadAt.applyAsInt(k, end - 1) + 1) >> 1;
                    plots.add(new Plot(lot.corner().atY(seat.applyAsInt(py, ry)), lot.rot(), anchorType, true, as, 8, r.nextLong(), 0, 0, 4));
                    taken.add(foot.apply(lot, as));
                    arm[k] = end;                                                 // the street runs up to its door
                    landArm = k;
                    landAt = new BlockPos(ex, ry, ez);
                    break search;
                }
        if (plots.isEmpty()) return Optional.empty();
        // The primary streets, built up as continuous street walls: the axis to the landmark (or the
        // whole T), and the high street.
        boolean[] primary = new boolean[4];
        if (landArm >= 0) primary[landArm] = primary[landArm ^ 1] = true;
        else primary[main] = primary[main ^ 2] = primary[main ^ 3] = true;
        if (template == 1) primary[main] = primary[opp] = true;
        // The T's plaza is taken ground.
        if (landArm < 0) taken.add(foot.apply(Ruins.lot(cx, cz, opp, 1, 11, -half, plazaEnd - 11), new int[]{plazaEnd - 11, 0, 2 * half + 1}));
        // The avenue: the straight street whose axis runs into the landmark (on the T, the stem).
        int ave = landArm >= 0 ? landArm : main;
        boolean infra = themeIndex == 3;
        // One collapsed block, a rubble field 16 x 16, on the approach right before the landmark (on the
        // T, on the stem by the junction); if there's no room there, on any other street.
        int[] fs = Ruins.size(Ruins.Type.RUBBLE, true);
        int firstSide = r.nextBoolean() ? 1 : -1;
        fieldSearch:
        for (int fieldArm : new int[]{ave, ave ^ 1, ave ^ 2, ave ^ 3})
        for (int t = 0; t < 6; t++) {
            int side = (t & 1) == 0 ? firstSide : -firstSide;
            int along = fieldArm == landArm ? arm[fieldArm] - 2 - fs[0] - seg * (t >> 1) : 11 + seg * (t >> 1);
            if (along < 11 || along + fs[0] > arm[fieldArm]) continue;
            Ruins.Lot lot = lotOn.at(fieldArm, side, along, 8, fs[0]);
            var box = foot.apply(lot, fs);
            if (taken.stream().anyMatch(o -> o.inflatedBy(1).intersects(box))) continue;
            int py = plotHeight(ctx, lot.corner(), lot.rot(), fs[0], fs[2]);
            if (py == Integer.MIN_VALUE) continue;
            int ry = (roadAt.applyAsInt(fieldArm, along + fs[0] / 2) + 1) >> 1;
            plots.add(new Plot(lot.corner().atY(seat.applyAsInt(py, ry)), lot.rot(), Ruins.Type.RUBBLE, true, fs, 8, r.nextLong(), 0, 0, 4));
            taken.add(box);
            break fieldSearch;
        }
        // P2: one parking forecourt behind a sidewalk of a side street, in any lived-in cluster.
        java.util.List<BuildPiece> courts = new java.util.ArrayList<>();
        if (themeIndex != 3)
            for (int t = 0; t < 8; t++) {
                int f = r.nextInt(8), k = f >> 1, span = arm[k] - 11 - 12;
                if (span < 1 || primary[k]) continue;
                int along = 11 + r.nextInt(span);
                Ruins.Lot lot = lotOn.at(k, (f & 1) == 0 ? 1 : -1, along, 8, 12);
                var box = foot.apply(lot, new int[]{12, 0, 8});
                if (taken.stream().anyMatch(o -> o.inflatedBy(1).intersects(box))) continue;
                int py = plotHeight(ctx, lot.corner(), lot.rot(), 12, 8);
                if (py == Integer.MIN_VALUE) continue;
                int ry = (roadAt.applyAsInt(k, along + 6) + 1) >> 1;
                courts.add(new BuildPiece("road", lot.corner().atY(seat.applyAsInt(py, ry)), lot.rot(), r.nextLong(),
                        com.tmac2k.allclear.worldgen.design.Road.FORECOURT, -1, -3, -1, 12, 12, 8));
                taken.add(box);
                break;
            }
        // Frontages fill in order from the crossing out. On a primary street: shop rows sized to the room
        // left, 1-2 apart, so the street wall runs unbroken where the ground allows, rising from 2 storeys
        // far off to 6 by the landmark. On a side street: the theme's mix, 1-3 apart, 10-12 of them.
        int[] order = {0, 1, 2, 3, 4, 5, 6, 7};
        for (int i = 7; i > 0; i--) { int j = r.nextInt(i + 1), tmp = order[i]; order[i] = order[j]; order[j] = tmp; }
        int cap = 10 + r.nextInt(3), placed = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int f : order) {
                int k = f >> 1, side = (f & 1) == 0 ? 1 : -1, a = 11;
                if (primary[k] != (pass == 0) || arm[k] <= 0) continue;
                while (primary[k] || placed < cap) {
                    Ruins.Type type = primary[k] ? Ruins.Type.SHOP_ROW : theme[1 + r.nextInt(theme.length - 1)];
                    int[] sz;
                    int spans = 0, pitch = 4;
                    if (type == Ruins.Type.SHOP_ROW) {
                        pitch = 4 + r.nextInt(2);
                        spans = 2 + r.nextInt(3);
                        while (spans > 2 && Ruins.rowWidth(spans, pitch) > arm[k] - 1 - a) spans--;
                        if (Ruins.rowWidth(spans, pitch) > arm[k] - 1 - a) pitch = 4;
                        sz = new int[]{Ruins.rowWidth(spans, pitch), Ruins.Type.SHOP_ROW.h, Ruins.Type.SHOP_ROW.d};
                    } else sz = Ruins.size(type, false);
                    if (a + sz[0] > arm[k] - 1) break;
                    int front = switch (type) {
                        case PYLON, WATER_TOWER -> 10 + r.nextInt(3);
                        case HOUSE -> 8 + r.nextInt(3);
                        default -> 8;
                    };
                    Ruins.Lot lot = lotOn.at(k, side, a, front, sz[0]);
                    var box = foot.apply(lot, sz);
                    if (taken.stream().anyMatch(o -> o.inflatedBy(1).intersects(box))) { a += 2; continue; }
                    int py = plotHeight(ctx, lot.corner(), lot.rot(), sz[0], sz[2]);
                    if (py == Integer.MIN_VALUE) { a += 3; continue; }
                    int ry = (roadAt.applyAsInt(k, a + sz[0] / 2) + 1) >> 1;
                    int y = front <= 10 ? seat.applyAsInt(py, ry) : py;
                    int floors = 0;
                    if (type == Ruins.Type.SHOP_ROW && primary[k]) {
                        double dist = Math.hypot((box.minX() + box.maxX()) / 2.0 - landAt.getX(), (box.minZ() + box.maxZ()) / 2.0 - landAt.getZ());
                        floors = Math.max(2, Math.min(6, 6 - (int) (dist / 14)));
                        if (k == ave) floors = Math.max(4, floors);                      // the avenue: 4-6 storeys all the way
                    }
                    // Round the cooling tower everything stays low, so it stands three times the tallest:
                    // 4 storeys on the avenue, 3 elsewhere.
                    if (infra && type == Ruins.Type.SHOP_ROW) floors = k == ave ? 4 : Math.max(1, Math.min(3, floors == 0 ? 3 : floors));
                    plots.add(new Plot(lot.corner().atY(y), lot.rot(), type, false, sz, front, r.nextLong(), floors, spans, pitch));
                    taken.add(box);
                    if (!primary[k]) placed++;
                    a += sz[0] + 1 + r.nextInt(primary[k] ? 2 : 3);
                }
            }
        // Story: 2-4 trees growing out of broken buildings, 2-3 more Truce posters facing the street.
        int[] flags = new int[plots.size()];
        java.util.List<Integer> treeable = new java.util.ArrayList<>(), postable = new java.util.ArrayList<>();
        for (int i = 0; i < plots.size(); i++) {
            Plot q = plots.get(i);
            boolean frame = q.type() == Ruins.Type.APARTMENT || q.type() == Ruins.Type.OFFICE || q.type() == Ruins.Type.SHOP_ROW;
            if (frame) treeable.add(i);
            if (!q.landmark() && q.front() == 8 && (frame || q.type() == Ruins.Type.HOUSE)) postable.add(i);
        }
        java.util.Random shuffle = new java.util.Random(r.nextLong());
        java.util.Collections.shuffle(treeable, shuffle);
        java.util.Collections.shuffle(postable, shuffle);
        for (int i = 0, n = Math.min(treeable.size(), 2 + r.nextInt(3)); i < n; i++) flags[treeable.get(i)] |= Ruins.TREE;
        for (int i = 0, n = Math.min(postable.size(), 2 + r.nextInt(2)); i < n; i++) flags[postable.get(i)] |= Ruins.POSTER;
        // Roofs: four sets dealt round the flat-roofed frame buildings in turn, so no set tops more than a
        // third of them (with nine or more; fewer is a street, not a skyline).
        int[] roofs = new int[plots.size()];
        for (int i = 0, deal = r.nextInt(4); i < plots.size(); i++) {
            Ruins.Type t = plots.get(i).type();
            if (t == Ruins.Type.APARTMENT || t == Ruins.Type.OFFICE || t == Ruins.Type.SHOP_ROW) roofs[i] = deal++ & 3;
        }
        // Street furniture by piece: a bus shelter halfway out one arm, a barricade across another, a
        // sinkhole in each arm of 30 or more (about one per 60 blocks), and 3-4 wrecked cars in their lanes.
        int[][] extra = new int[4][];
        for (int k = 0; k < 4; k++) extra[k] = new int[(arm[k] + seg - 1) / seg];
        int busArm = r.nextInt(4), barArm = (busArm + 1 + r.nextInt(3)) % 4;
        if (extra[busArm].length > 3) extra[busArm][extra[busArm].length / 2] |= com.tmac2k.allclear.worldgen.design.Road.BUS_STOP;
        if (extra[barArm].length > 4) extra[barArm][3 + r.nextInt(extra[barArm].length - 4)] |= com.tmac2k.allclear.worldgen.design.Road.BARRICADE;
        for (int k = 0; k < 4; k++) {
            int n = extra[k].length;
            if (n < 5) continue;
            for (int t = 0; t < 4; t++) {
                int i = 2 + r.nextInt(n - 3);
                if ((extra[k][i] & com.tmac2k.allclear.worldgen.design.Road.BARRICADE) != 0 || seg * (i + 1) > arm[k]) continue;
                extra[k][i] |= com.tmac2k.allclear.worldgen.design.Road.SINKHOLE;
                break;
            }
        }
        for (int t = 0, cars = 3 + r.nextInt(2); t < 32 && cars > 0; t++) {
            int k = r.nextInt(4), n = extra[k].length;
            if (n < 4) continue;
            int i = 2 + r.nextInt(n - 3);
            if (extra[k][i] != 0) continue;
            extra[k][i] |= r.nextBoolean() ? com.tmac2k.allclear.worldgen.design.Road.CAR_LEFT : com.tmac2k.allclear.worldgen.design.Road.CAR_RIGHT;
            cars--;
        }
        // The town ground first (the forest inside the cluster becomes paving and lots), then the streets,
        // the crossing over them, the plaza, then the lots and the buildings on top. The first piece is the
        // ground toward the landmark, centered on the crossing with local +x running up the avenue to the
        // landmark: the frame the street cameras use (ShotDirector "find allclear:ruins road").
        java.util.List<BuildPiece> all = new java.util.ArrayList<>();
        int toLand = landArm >= 0 ? landArm : opp, landReach = (landArm >= 0 ? arm[landArm] : plazaEnd) + as[2] + 6;
        int[] groundOrder = {toLand, toLand ^ 1, toLand ^ 2, toLand ^ 3};
        for (int k : groundOrder) {
            int maxLat = 0;
            for (int l : lat[k]) maxLat = Math.max(maxLat, Math.abs(l));
            int len = k == toLand ? landReach : arm[k] + 10, hw = Math.min(63, 26 + maxLat + (k == toLand ? Math.max(0, as[0] / 2 - 20) : 0));
            if (k != toLand && arm[k] <= 0) continue;
            all.add(new BuildPiece("road", center, armRot(k), r.nextLong(), com.tmac2k.allclear.worldgen.design.Road.ground(len, hw, true),
                    0, -16, -hw, Math.min(255, len) - 1, 40, hw));
        }
        java.util.List<Integer> roadOrder = new java.util.ArrayList<>(java.util.List.of(ave, ave ^ 1, ave ^ 2, ave ^ 3));
        for (int k : roadOrder) all.addAll(roadTo(center, k, arm[k], hh[k], lat[k], r.nextLong(), extra[k], k != landArm));
        all.add(new BuildPiece("road", center, Rotation.NONE, r.nextLong(), com.tmac2k.allclear.worldgen.design.Road.INTERSECTION,
                -half, -12, -half, half, 24, half));
        if (landArm < 0) {
            Rotation pr = switch (opp) {
                case 0 -> Rotation.NONE;
                case 1 -> Rotation.CLOCKWISE_180;
                case 2 -> Rotation.CLOCKWISE_90;
                default -> Rotation.COUNTERCLOCKWISE_90;
            };
            all.add(new BuildPiece("road", center, pr, r.nextLong(), com.tmac2k.allclear.worldgen.design.Road.PLAZA,
                    half, -12, -half, plazaEnd - 1, 24, half));
        }
        all.addAll(courts);
        for (int i = 0; i < plots.size(); i++) {
            Plot q = plots.get(i);
            // The box takes in the 5-block margin where trees are cleared and rubble falls (Ruins.clearTrees).
            all.add(new BuildPiece("ruin", q.corner(), q.rot(), q.seed(),
                    Ruins.withRoof(Ruins.variant(q.type(), q.landmark(), flags[i], q.floors(), q.spans(), q.type() == Ruins.Type.SHOP_ROW ? q.pitch() : 4)
                            | (infra && !q.landmark() ? Ruins.LOW : 0), roofs[i]),
                    -5, -2, -5, q.size()[0] + 4, q.size()[1] + 12, q.size()[2] + 4));
        }
        return Optional.of(new Structure.GenerationStub(center, (StructurePiecesBuilder b) -> all.forEach(b::addPiece)));
    }


    private static Optional<Structure.GenerationStub> settlement(Structure.GenerationContext ctx) {
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ();
        BlockPos origin = new BlockPos(cx, meanAround(ctx, 32), cz);
        Rotation rot = Rotation.getRandom(ctx.random());
        long seed = ctx.random().nextLong();
        int r = com.tmac2k.allclear.worldgen.design.Settlement.R;
        java.util.List<BuildPiece> pieces = new java.util.ArrayList<>();
        // The ground reaches r + 70 south: the approach road runs on downhill to the old ruins below the gate.
        pieces.add(new BuildPiece("settlement_ground", origin, rot, seed, 0, -r - 3, -40, -r - 3, r + 3, 34, r + 70));
        pieces.add(new BuildPiece("settlement_wall", origin, rot, seed, 0, -r - 4, -20, -r - 4, r + 5, 18, r + 5));
        // S2: the hall, the boulevard's market and gardens, and sixteen houses facing the streets.
        pieces.add(new BuildPiece("settlement_hall", origin, rot, seed ^ 2, 0, -12, -2, -35, 12, 27, -18));   // up to the tower's finial
        pieces.add(new BuildPiece("settlement_gardens", origin, rot, seed ^ 3, 0, -13, -2, -21, 13, 9, 35));
        // House slots: footprint corner (settlement-local) and the way its door faces.
        int[][] slots = {
                {-31, -30, 2}, {-20, -30, 2}, {12, -30, 2}, {23, -30, 2},     // north row, doors south to the plaza
                {-30, -6, 2}, {-19, -6, 2}, {11, -6, 2}, {22, -6, 2},         // doors south onto the first street
                {-30, 6, 0}, {-19, 6, 0}, {11, 6, 0}, {22, 6, 0},             // doors north onto it
                {-30, 20, 0}, {-19, 20, 0}, {11, 20, 0}, {22, 20, 0}};        // doors north onto the second street
        int n = 0;
        for (int[] s : slots) {
            // facing 0: door to -z (house rotation none); 2: door to +z (house turned 180).
            Rotation houseRot = s[2] == 0 ? Rotation.NONE : Rotation.CLOCKWISE_180;
            int w = com.tmac2k.allclear.worldgen.design.Settlement.House.W - 1;
            BlockPos local = s[2] == 0 ? new BlockPos(s[0], 0, s[1]) : new BlockPos(s[0] + w, 0, s[1] + w);
            BlockPos at = origin.offset(local.rotate(rot));
            pieces.add(new BuildPiece("settlement_house", at, rot.getRotated(houseRot), seed + 17L * ++n, n,
                    -1, -2, -2, w + 1, 12, w + 2));
        }
        return Optional.of(new Structure.GenerationStub(origin, (StructurePiecesBuilder b) -> pieces.forEach(b::addPiece)));
    }

    private static Optional<Structure.GenerationStub> facility(Structure.GenerationContext ctx) {
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ();
        BlockPos origin = new BlockPos(cx, meanAround(ctx, 40), cz);
        Rotation rot = Rotation.getRandom(ctx.random());
        long seed = ctx.random().nextLong();
        int p = com.tmac2k.allclear.worldgen.design.Facility.PLAZA, top = com.tmac2k.allclear.worldgen.design.Facility.EXTERIOR_TOP;
        java.util.List<BuildPiece> pieces = new java.util.ArrayList<>();
        pieces.add(new BuildPiece("facility_exterior", origin, rot, seed, 0, -p - 14, -30, -p - 14, p + 14, top, p + 14));
        int c = com.tmac2k.allclear.worldgen.design.Facility.CORE, t1 = com.tmac2k.allclear.worldgen.design.Facility.TIER1;
        pieces.add(new BuildPiece("facility_corridors", origin, rot, seed ^ 5, 0, -c, -2, -c, c, t1, c));
        pieces.add(new BuildPiece("facility_vaults", origin, rot, seed ^ 6, 0, -31, -51, -31, 31, 3, 31));
        pieces.add(new BuildPiece("facility_wing", origin, rot, seed ^ 7, 0, 7, -1, -25, 36, 13, 35));
        pieces.add(new BuildPiece("facility_halls", origin, rot, seed ^ 8, 0, -35, -1, -15, 6, 29, 36));
        return Optional.of(new Structure.GenerationStub(origin, (StructurePiecesBuilder b) -> pieces.forEach(b::addPiece)));
    }

    /** Ruins keep clear of the story set pieces: the crash site, the settlement, the facility and the nearby bunker. */
    static boolean nearSetPiece(long seed, int x, int z) {
        int[][] keepOut = {{0, 90}, {1, 110}, {2, 140}, {3, 80}, {4, 200}};
        String[] names = {com.tmac2k.allclear.worldgen.Anchors.CRASH_SITE, com.tmac2k.allclear.worldgen.Anchors.SETTLEMENT,
                com.tmac2k.allclear.worldgen.Anchors.FACILITY, com.tmac2k.allclear.worldgen.Anchors.NEAR_BUNKER, com.tmac2k.allclear.story.Horizon.ANCHOR};
        for (int[] k : keepOut) {
            var p = com.tmac2k.allclear.worldgen.Anchors.block(seed, names[k[0]]);
            if (p.isPresent() && Math.hypot(p.get().getX() - x, p.get().getZ() - z) < k[1]) return true;
        }
        return nearDeck(seed, x, z) || com.tmac2k.allclear.world.Net.near(seed, x, z, 40);
    }

    /** How far a ruin cluster's crossing must stay from the skiff's deck (and the Kestrel on it): its streets and buildings reach about this far. */
    static final int DECK_KEEP_OUT = 80;

    /**
     * Whether (x, z) lies within {@link #DECK_KEEP_OUT} of the skiff's deck, which reaches out past the crash site's
     * own keep-out. The deck sits at a fixed offset in the crash site's frame, which turns with the site; its rotation
     * is the first draw from the structure's random ({@link #crashSite}), and that random is vanilla's per-chunk
     * large-feature seed, so it can be worked out again here from the world seed and the crash chunk.
     */
    static boolean nearDeck(long seed, int x, int z) {
        var chunk = com.tmac2k.allclear.worldgen.Anchors.get(seed, com.tmac2k.allclear.worldgen.Anchors.CRASH_SITE);
        if (chunk.isEmpty()) return false;
        Rotation rot = crashRotation(seed, chunk.get());
        BlockPos local = new BlockPos(x - chunk.get().getMiddleBlockX(), 0, z - chunk.get().getMiddleBlockZ())
                .rotate(Rotation.values()[(4 - rot.ordinal()) % 4]);
        int reach = com.tmac2k.allclear.worldgen.design.ScoutLander.MAX_X + DECK_KEEP_OUT;
        return Math.hypot(local.getX() - SCOUT_X, local.getZ() - SCOUT_Z) < reach;
    }

    /**
     * Whether world (x, z) lies over the skiff's deck rectangle grown by {@code margin} blocks each way: the skiff, the
     * survey flyer's pad and the Kestrel all stand on it. Worked out from the seed alone, like {@link #nearDeck}, so
     * features that generate before or after the deck (trees, the crew trail) can keep off it.
     */
    public static boolean overDeck(long seed, int x, int z, int margin) {
        var chunk = com.tmac2k.allclear.worldgen.Anchors.get(seed, com.tmac2k.allclear.worldgen.Anchors.CRASH_SITE);
        if (chunk.isEmpty()) return false;
        Rotation rot = crashRotation(seed, chunk.get());
        BlockPos pad = new BlockPos(chunk.get().getMiddleBlockX(), 0, chunk.get().getMiddleBlockZ()).offset(new BlockPos(SCOUT_X, 0, SCOUT_Z).rotate(rot));
        Rotation deckRot = rot.getRotated(Rotation.COUNTERCLOCKWISE_90);
        BlockPos local = new BlockPos(x - pad.getX(), 0, z - pad.getZ()).rotate(Rotation.values()[(4 - deckRot.ordinal()) % 4]);
        return Math.abs(local.getX()) <= com.tmac2k.allclear.worldgen.design.ScoutLander.HX + margin
                && Math.abs(local.getZ()) <= com.tmac2k.allclear.worldgen.design.ScoutLander.HZ + margin;
    }

    /** The crash site's rotation for this world: the same draw {@link #crashSite} makes. */
    public static Rotation crashRotation(long seed, net.minecraft.world.level.ChunkPos chunk) {
        var random = new net.minecraft.world.level.levelgen.WorldgenRandom(new net.minecraft.world.level.levelgen.LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, chunk.x, chunk.z);
        return Rotation.getRandom(random);
    }
    /**
     * The street from the crossing at {@code a} out along arm {@code arm} (+x, -x, +z, -z) for {@code len}
     * blocks, as Road.SEGMENT-long pieces each seated on its grade control point {@code hh[i]} (half blocks)
     * and climbing to the next, and shifted {@code lat[i]} across the street (+z for the x arms, +x for the
     * z arms), so a bent street steps sideways piece by piece; {@code extra[i]} (Road flags) go on piece
     * i. The box reaches 12 down and 24 up and 10 to each side (verge and tree cut).
     */
    private static java.util.List<BuildPiece> roadTo(BlockPos a, int arm, int len, int[] hh, int[] lat, long seed, int[] extra, boolean frayEnd) {
        java.util.List<BuildPiece> out = new java.util.ArrayList<>();
        int[][] dir = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        Rotation rot = armRot(arm);
        int seg = com.tmac2k.allclear.worldgen.design.Road.SEGMENT, half = com.tmac2k.allclear.worldgen.design.Road.HALF;
        for (int i = 0; seg * i < len; i++) {
            int x = seg * i, l = Math.min(seg, len - x);
            int l2 = lat[Math.min(i, lat.length - 1)];
            BlockPos o = new BlockPos(a.getX() + dir[arm][0] * x + (arm < 2 ? 0 : l2), hh[i] >> 1, a.getZ() + dir[arm][1] * x + (arm < 2 ? l2 : 0));
            int variant = com.tmac2k.allclear.worldgen.design.Road.street(l, x, hh[i + 1] - hh[i], (hh[i] & 1) != 0) | extra[i];
            if (frayEnd && seg * (i + 1) >= len && i >= 2) variant |= com.tmac2k.allclear.worldgen.design.Road.END;
            out.add(new BuildPiece("road", o, rot, seed + 31L * i, variant, 0, -12, -half, l - 1, 24, half));
        }
        return out;
    }

    /** The turn that points a piece's local +x along arm k (+x, -x, +z, -z). */
    private static Rotation armRot(int k) {
        return switch (k) {
            case 0 -> Rotation.NONE;
            case 1 -> Rotation.CLOCKWISE_180;
            case 2 -> Rotation.CLOCKWISE_90;
            default -> Rotation.COUNTERCLOCKWISE_90;
        };
    }

    private Layouts() {}

    @Nullable
    public static Layout get(String name) {
        return LAYOUTS.get(name);
    }

    public static void register(String name, Layout layout) {
        LAYOUTS.put(name, layout);
    }

    /** The ground height (first free block, ignoring trees and water) at a block column. */
    public static int groundY(Structure.GenerationContext ctx, int x, int z) {
        return ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                ctx.heightAccessor(), ctx.randomState());
    }

    /** The average ground height on a 5x5 grid of samples within {@code r} of the chunk middle. */
    static int meanAround(Structure.GenerationContext ctx, int r) {
        int x0 = ctx.chunkPos().getMiddleBlockX(), z0 = ctx.chunkPos().getMiddleBlockZ(), sum = 0, n = 0;
        for (int dx = -r; dx <= r; dx += r / 2)
            for (int dz = -r; dz <= r; dz += r / 2) { sum += groundY(ctx, x0 + dx, z0 + dz); n++; }
        return Math.round(sum / (float) n);
    }

    /** One piece centered on the chunk, at ground level, turned a random quarter. */
    static Optional<Structure.GenerationStub> single(Structure.GenerationContext ctx, String design,
                                                    int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
        return single(ctx, design, groundY(ctx, x, z), minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** One piece centered on the chunk at height {@code y}, turned a random quarter. */
    static Optional<Structure.GenerationStub> single(Structure.GenerationContext ctx, String design, int y,
                                                    int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
        BlockPos origin = new BlockPos(x, y, z);
        Rotation rot = Rotation.getRandom(ctx.random());
        long seed = ctx.random().nextLong();
        return Optional.of(new Structure.GenerationStub(origin, (StructurePiecesBuilder b) ->
                b.addPiece(new BuildPiece(design, origin, rot, seed, 0, minX, minY, minZ, maxX, maxY, maxZ))));
    }
}
