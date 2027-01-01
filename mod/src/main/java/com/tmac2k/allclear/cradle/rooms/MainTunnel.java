package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Rotation;

/**
 * P4, Main Tunnel. Its card is in docs/cradle/rooms.md. One walk east from finished lab to raw rock: lined to x 228,
 * half lined to x 266, then bare rock on steel props to the breakthrough. The way is z 115..117 from end to end; the ore
 * belt runs under grates along z 112 from the Sorting Room door to the west end, the rail along z 119 and the drain beside
 * it. The outer cells z 110 and z 122 are the wall's lining; z 111 and z 121 hold the rings, props and what stands out.
 */
public final class MainTunnel {
    private static final String PUMP = "P4:pump", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", PLATE = "allclear:hull_plate|minecraft:white_concrete",
            IRON = "create:industrial_iron_block", GIRDER = "create:metal_girder[axis=y]|minecraft:iron_bars", DARK_SLAB = "allclear:hull_plate_dark_slab",
            SHEET = "createdeco:industrial_iron_sheet_metal[axis=x]|minecraft:gray_concrete", WARM = "allclear:light_strip_warm_white",
            LAMP = "createdeco:yellow_industrial_iron_lamp", SEAT = "create:orange_seat|allclear:hull_plate_dark_slab",
            DRUM = "chipped:metal_barrel[facing=up]", PIPE = "create:glass_fluid_pipe[axis=y]", DUCT = "minecraft:polished_basalt[axis=x]",
            GRATE = "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(303, 74, 116)
            .clear(190, 70, 115, 306, 72, 117, "the way through, three wide from end to end")
            .clear(192, 70, 111, 192, 80, 121, "the open west end: a doorway, not a wall").clear(304, 70, 111, 304, 80, 121, "the open east end")
            .clear(211, 70, 111, 217, 75, 113, "the Geode door and the floor before it").clear(253, 70, 111, 259, 75, 113, "the Sorting Room door and the floor before it")
            .clear(223, 70, 119, 229, 75, 121, "the Lake door and the floor before it")
            .target("pump lever", 268, 70, 117).target("passing bay", 241, 70, 120).target("lunch ledge", 261, 70, 120).target("north bay", 283, 70, 113).target("east end", 304, 70, 116)
            .whole("P4_belt", new Box(192, 68, 111, 256, 68, 112), MainTunnel::belt)
            .then(PUMP, (level, at, on, player) -> level.playSound(null, at, on ? SoundEvents.BUCKET_FILL : SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 0.6F))
            .view("west-end", 193, 70, 116, 304, 73, 116).view("middle", 245, 70, 116, 304, 73, 116).view("east-end", 303, 70, 116, 192, 73, 116)
            .view("pump", 266, 70, 115, 272, 71, 121).view("half-lined", 230, 70, 117, 248, 73, 111);

    private MainTunnel() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0(), r.y0() - 4, r.z0() - 1, r.x1(), r.y1() + 1, r.z1() + 1, Kit.state("minecraft:stone"));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        floor(h);
        walls(h);
        ceiling(h);
        frames(b, h);
        runs(h);
        bays(b, h);
        pump(h);
        stores(b, h);
        finds(b, h);
        marks(h);
        eastEnd(h);
    }

    // ---------------------------------------------------------------- rock

    /** Four close shades in patches a few blocks across. */
    private static String rock(Kit h, int x, int y, int z) {
        int k = h.roll((x + y + h.roll(x, y, z, 41, 2)) / 4, (y + h.roll(x, 0, z, 42, 2)) / 3, z / 3, 43, 20);
        return k < 8 ? "minecraft:stone" : k < 14 ? "minecraft:andesite" : k < 17 ? "minecraft:cobblestone" : "minecraft:tuff";
    }

    /** How far the lining has been left off at this x: 0 finished, 1 bare. */
    private static double raw(int x) { return Math.max(0, Math.min(1, (x - 229) / 38.0)); }

    private static boolean unlined(Kit h, int x, int y, int z) {
        if (x >= 267) return true;
        if (x < 231) return false;
        int k = h.roll((x + h.roll(0, y / 2, z, 44, 3)) / 3, y / 2, z, 45, 100);
        return k < raw(x) * 105 - 8;
    }

    private static boolean door(int x, boolean north) { return north ? x >= 210 && x <= 218 || x >= 252 && x <= 260 : x >= 222 && x <= 230; }

    private static boolean bay(int x, boolean north) { return north ? x >= 279 && x <= 287 : x >= 235 && x <= 243 || x >= 268 && x <= 274; }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        for (int x = 192; x <= 304; x++) for (int z = 111; z <= 121; z++) {
            boolean rough = x >= 267 || x > 244 && h.roll(x / 2, 0, z / 2, 46, 100) < (x - 244) * 4;
            String s;
            if (rough) s = z >= 115 && z <= 117 && h.roll(x / 3, 1, 0, 47, 3) > 0 ? "minecraft:andesite" : rock(h, x, 60, z);
            else if (z >= 114 && z <= 118) s = x % 6 == 1 ? "minecraft:smooth_stone" : "minecraft:polished_andesite";
            else s = x % 6 == 1 ? DARK : "minecraft:light_gray_concrete";
            h.set(x, 69, z, s);
        }
        // The hall's two floor rails run on into the tunnel and stop at a painted line.
        for (int x = 192; x <= 204; x++) h.set(x, 69, 114, IRON).set(x, 69, 118, IRON);
        for (int x = 192; x <= 203; x += 2) h.fill(x, 69, 115, x, 69, 117, "minecraft:polished_deepslate");
        for (int z = 114; z <= 118; z++) h.set(205, 69, z, z % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        h.fill(192, 69, 113, 228, 69, 113, DARK);
        for (int x = 192; x <= 228; x += 4) h.set(x, 69, 113, "minecraft:yellow_concrete");
        // Lamps let into the floor: fewer as the walk goes east, and warmer.
        for (int x = 194, n = 0; x <= 303; n++) {
            int z = n % 2 == 0 ? 114 : 118;
            h.set(x, 69, z, x < 229 ? WARM + "[facing=up,across=false]" : x < 262 ? "allclear:light_strip_orange[facing=up,across=false]" : "minecraft:ochre_froglight");
            x += x < 229 ? 8 : 9;
        }
        // The drain beside the rail: an open gutter with a grate now and then, ending where the floor turns rough.
        for (int x = 192; x <= 278; x++) h.set(x, 69, 120, x % 7 == 3 ? "minecraft:iron_trapdoor[half=top]" : "minecraft:polished_blackstone_slab[type=bottom]");
        // The grates over the ore belt.
        for (int x = 192; x <= 256; x++) h.set(x, 69, 112, x % 9 == 5 ? "minecraft:iron_trapdoor[half=top]" : GRATE);
    }

    private static void walls(Kit h) {
        for (int side = 0; side < 2; side++) {
            boolean north = side == 0;
            int skin = north ? 110 : 122, in = north ? 111 : 121, two = north ? 112 : 120;
            for (int x = 192; x <= 304; x++) for (int y = 70; y <= 80; y++) {
                String plate = y == 70 || y == 74 || y == 80 ? DARK : y == 77 ? SHEET : PLATE;
                h.set(x, y, skin, unlined(h, x, y, skin) ? rock(h, x, y, skin) : plate);
                // Rough rock standing out: a little in the half lined part, much in the bare one.
                if (x < 250 || door(x, north) || bay(x, north)) continue;
                int chance = x >= 267 ? (y <= 71 ? 65 : y >= 78 ? 75 : 35) : (x - 250) * 2;
                if (unlined(h, x, y, skin) && h.roll(x / 2, y / 2, in, 48, 100) < chance && !(x < 267 && y >= 77)) h.set(x, y, in, rock(h, x, y, in));
                if (x >= 267 && y >= 78 && h.roll(x / 3, y, two, 49, 100) < (y - 77) * 25) h.set(x, y, two, rock(h, x, y, two));
            }
        }
    }

    private static void ceiling(Kit h) {
        for (int x = 192; x <= 304; x++) for (int z = 111; z <= 121; z++) {
            if (x >= 263 || x > 244 && h.roll(x / 2, 2, z / 2, 50, 100) < (x - 244) * 5) {
                h.set(x, 81, z, rock(h, x, 81, z)).set(x, 80, z, rock(h, x, 80, z));
                if (x >= 269 && h.roll(x / 2, 3, z / 2, 51, 100) < (Math.abs(z - 116) - 1) * 18) h.set(x, 79, z, rock(h, x, 79, z));
                continue;
            }
            boolean middle = z >= 115 && z <= 117;
            String s = middle ? SHEET : z == 114 || z == 118 ? DARK : x % 10 == 4 ? "allclear:hull_vent[facing=down]" : PLATE;
            if (unlined(h, x, 81, z / 2)) s = rock(h, x, 81, z);
            if (z == 116 && x % 10 == 9 && x < 245) s = WARM + "[facing=down,across=false]";
            h.set(x, 81, z, s);
        }
    }

    // ---------------------------------------------------------------- rings, props and what hangs between them

    private static void frames(Builder b, Kit h) {
        int n = 0;
        for (int x = 192; x <= 262; x += 5, n++) {
            for (int side = 0; side < 2; side++) {
                boolean north = side == 0;
                int z = north ? 111 : 121, in = north ? 1 : -1;
                if (door(x, north) || bay(x, north)) continue;
                h.fill(x, 70, z, x, 79, z, ORANGE).set(x, 79, z + in, ORANGE).set(x, 70, z, DARK);
                // Three kinds by turns, and no two of a kind alike: a dark leg in orange shoes, a collared one, a plain one with a mended plate.
                if (n % 3 == 1) h.fill(x, 72, z, x, 77, z, DARK).set(x, 73 + n % 4, z, ORANGE);
                else h.set(x, 71 + n * 3 % 5, z, n % 2 == 0 ? DARK : IRON);
                if (n % 3 == 2) h.set(x, 77, z, IRON).set(x, 78, z, DARK);
            }
            h.fill(x, 80, 111, x, 80, 121, ORANGE);
            // Each ring has its own mark on the beam.
            h.set(x, 80, 114 + n % 5, n % 3 == 0 ? DARK : n % 3 == 1 ? "minecraft:yellow_concrete" : "allclear:hull_vent[facing=down]");
        }
        // Between the rings: a different thing at every place.
        int[] north = {0, 1, 2, -1, -1, 3, 4, 5, 6, 7, 8, -1, -1, 9}, south = {4, 7, 1, 8, 3, 0, -1, -1, 5, 2, 9, 6, 7, 8};
        for (int i = 0; i < 14; i++) {
            int x = 194 + 5 * i;
            if (!door(x, true) && !door(x + 1, true) && north[i] >= 0) nook(b, x, 111, Direction.SOUTH, north[i], i);
            if (!door(x, false) && !bay(x, false) && !bay(x + 1, false) && south[i] >= 0) nook(b, x, 121, Direction.NORTH, south[i], i + 3);
        }
        // Wall lamps in the finished part, never two at one height running.
        for (int[] o : new int[][]{{195, 111, 75}, {200, 121, 76}, {205, 111, 76}, {215, 121, 75}, {220, 111, 75}, {233, 121, 75}, {240, 111, 76}, {250, 121, 76}, {265, 111, 74}})
            h.set(o[0], o[2], o[1], LAMP + "[facing=" + (o[1] == 111 ? "south" : "north") + ",lit=true,inverted=true]|minecraft:ochre_froglight");
        // Side doors: a lit frame, and a coloured blade standing out over the walk with the room's name.
        doorway(h, 211, 217, true, "minecraft:magenta_concrete", "CRYSTAL/GEODE");
        doorway(h, 223, 229, false, "minecraft:light_blue_concrete", "LAKE/CAVERN");
        doorway(h, 253, 259, true, "minecraft:yellow_concrete", "SORTING/ROOM");
        // Steel props in the raw part.
        int k = 0;
        for (int x = 267; x <= 302; x += 5, k++) {
            String post = k % 3 == 0 ? GIRDER : k % 3 == 1 ? "createdeco:industrial_iron_bars|minecraft:iron_bars" : "minecraft:polished_blackstone_wall";
            for (int side = 0; side < 2; side++) {
                boolean n2 = side == 0;
                int z = n2 ? 111 : 121;
                if (bay(x, n2)) continue;
                h.set(x, 70, z, IRON).fill(x, 71, z, x, 77, z, post).set(x, 78, z, IRON);
                h.set(x, 76 - k % 2, z, ORANGE);
            }
            h.fill(x, 78, 112, x, 78, 120, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars").set(x, 78, 111, IRON).set(x, 78, 121, IRON);
            h.fill(x, 79, 113 + k % 3, x, 79, 113 + k % 3, DARK_SLAB + "[type=top]").set(x, 79, 118 + k % 2, IRON);
            // No two frames alike here either: knee braces on two, and one beam that has given way.
            if (x == 277 || x == 297) for (int z : new int[]{112, 120}) h.set(x, 78, z, IRON).set(x, 77, z, "allclear:hull_plate_dark_stairs[half=top,facing=" + (z == 112 ? "north" : "south") + "]");
            if (x == 287) h.air(x, 78, 115, x, 78, 117);
            int lz = k % 2 == 0 ? 113 : 119;
            h.set(x, 78, lz, IRON).set(x, 77, lz, "minecraft:chain");
            if (k % 3 == 1) h.set(x, 76, lz, "minecraft:chain").set(x, 75, lz, "minecraft:lantern[hanging=true]");
            else h.set(x, 76, lz, "minecraft:lantern[hanging=true]");
        }
    }

    /** One panel's worth, against a wall. The hand's d comes out into the tunnel. */
    private static void nook(Builder b, int x, int z, Direction out, int kind, int seed) {
        Kit w = Kit.at(b, x, 70, z, out);
        switch (kind) {
            case 0 -> w.set(0, 2, 0, "create:brass_casing|minecraft:gold_block").fill(0, 3, 0, 0, 6, 0, "minecraft:chain").set(1, 2, 0, "createdeco:decal_electrical[face=wall,facing=south]");
            case 1 -> w.set(0, 2, 0, "create:hose_pulley[facing=south]|minecraft:iron_block").set(0, 1, 0, PIPE).set(0, 0, 0, "minecraft:cauldron").set(1, 2, 0, "createdeco:decal_warning[face=wall,facing=south]");
            case 2 -> w.set(0, 3, 0, "allclear:hull_vent[facing=south]").set(1, 3, 0, "allclear:hull_vent[facing=south]").set(0, 0, 0, DRUM).set(1, 0, 0, DRUM).set(1, 1, 0, DRUM);
            case 3 -> w.set(0, 2, 0, "create:speedometer[facing=south]|create:brass_casing").fill(0, 3, 0, 0, 7, 0, PIPE).fill(0, 0, 0, 0, 1, 0, PIPE);
            case 4 -> w.set(0, 0, 0, "allclear:supply_case[facing=south]").set(1, 0, 0, "create:orange_toolbox[facing=south]").set(0, 2, 0, "createdeco:decal_warning[face=wall,facing=south]");
            case 5 -> {
                w.set(0, 1, 0, DARK_SLAB + "[type=top]").set(1, 1, 0, DARK_SLAB + "[type=top]").set(0, 2, 0, "allclear:crew_helmet[facing=south]|minecraft:gold_block");
                w.set(1, 2, 0, "supplementaries:candle_holder_orange[candles=1,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
            }
            case 6 -> w.hang(0, 2, 0, "create:wrench", seed % 3).hang(1, 2, 0, "minecraft:iron_pickaxe", 1).hang(1, 3, 0, "minecraft:iron_shovel", 3).set(0, 0, 0, DARK_SLAB + "[type=bottom]");
            case 7 -> w.set(0, 0, 0, SEAT).set(1, 0, 0, SEAT).hang(0, 2, 0, "minecraft:clock", 0).coat(1, 3, 0, 0xD9762B);
            case 8 -> w.set(0, 2, 0, IRON).set(0, 3, 0, "minecraft:lightning_rod[facing=up]").set(0, 1, 0, "minecraft:grindstone[face=wall,facing=south]").set(1, 0, 0, "minecraft:anvil[facing=east]");
            default -> w.set(0, 0, 0, "create:item_vault[axis=x]|minecraft:iron_block").set(1, 0, 0, "create:item_vault[axis=x]|minecraft:iron_block").set(0, 1, 0, "create:cardboard_block|minecraft:brown_wool").set(1, 2, 0, "createdeco:decal_electrical[face=wall,facing=south]");
        }
    }

    private static void doorway(Kit h, int x0, int x1, boolean north, String colour, String name) {
        int z = north ? 111 : 121, in = north ? 1 : -1;
        for (int x : new int[]{x0 - 1, x1 + 1}) h.fill(x, 70, z, x, 76, z, ORANGE);
        h.fill(x0, 76, z, x1, 76, z, colour);
        for (int x = x0 + 1; x < x1; x += 2) h.set(x, 77, z, WARM + "[facing=" + (north ? "south" : "north") + ",across=true]");
        Lights.sign(h.to(x0 + 3, 76, z + in).turned(north ? Rotation.NONE : Rotation.CLOCKWISE_180), name.replace('/', ' '));
        // The blade: at the west post, out over the walk's edge.
        h.fill(x0 - 1, 75, z + in, x0 - 1, 76, z + 3 * in, colour);
        h.set(x0 - 1, 75, z + 4 * in, LAMP + "[facing=" + (north ? "south" : "north") + ",lit=true,inverted=true]|minecraft:ochre_froglight");
        Lights.sign(h.to(x0 - 2, 76, z + 2 * in).turned(Rotation.CLOCKWISE_90), name);
        Lights.sign(h.to(x0, 76, z + 2 * in).turned(Rotation.COUNTERCLOCKWISE_90), name);
        h.fill(x0, 69, z + 2 * in, x1, 69, z + 2 * in, colour);
        for (int x = x0; x <= x1; x++) if (x != 212) h.set(x, 69, z + 3 * in, colour);      // (212, 114) is a floor lamp
    }

    // ---------------------------------------------------------------- the runs

    private static void runs(Kit h) {
        // The rail.
        for (int x = 192; x <= 295; x++) h.set(x, 70, 119, "minecraft:rail[shape=east_west]");
        h.set(296, 70, 119, IRON).set(296, 71, 119, DARK_SLAB + "[type=bottom]");
        // The air duct, with an orange collar now and then; it ends open at 286.
        for (int x = 192; x <= 286; x++) h.set(x, 78, 112, x % 11 == 6 ? ORANGE : DUCT);
        h.set(287, 78, 112, "minecraft:iron_trapdoor[facing=east,open=true,half=bottom]").set(286, 79, 112, IRON).set(286, 80, 112, IRON);
        // The cable bundle ends sooner, its tail hanging.
        for (int x = 192; x <= 274; x++) h.set(x, 79, 111, x % 13 == 7 ? IRON : "minecraft:chain[axis=x]");
        h.set(275, 79, 111, IRON).fill(275, 76, 111, 275, 78, 111, "minecraft:chain");
        // The water pipe on the south side gives out first.
        for (int x = 192; x <= 258; x++) h.set(x, 77, 121, x % 12 == 8 ? "create:copper_casing|minecraft:cut_copper" : "create:glass_fluid_pipe[axis=x]");
    }

    private static void belt(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        for (int x = 192; x <= 256; x++) h.set(x, 68, 112, "create:belt[facing=west,slope=horizontal,casing=false,part=" + (x == 256 ? "start" : x == 192 ? "end" : "middle") + "]");
        // The west pulley's free end waits for its shaft.
        h.set(192, 68, 111, "create:shaft[axis=z]");
    }

    // ---------------------------------------------------------------- passing bays

    private static void bays(Builder b, Kit h) {
        // South: a lined bay, a cart and a bench.
        for (int x : new int[]{235, 243}) h.fill(x, 70, 121, x, 76, 121, ORANGE);
        h.fill(236, 76, 121, 242, 76, 121, DARK).fill(236, 70, 122, 242, 75, 122, DARK).fill(236, 73, 122, 242, 73, 122, SHEET);
        for (int x = 236; x <= 242; x++) h.set(x, 69, 121, x % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        h.set(236, 70, 121, "create:cogwheel[axis=z]").set(237, 70, 121, IRON).set(238, 70, 121, "create:cogwheel[axis=z]");
        h.fill(236, 71, 121, 238, 71, 121, "create:item_vault[axis=x]|minecraft:iron_block").set(237, 72, 121, "minecraft:raw_iron_block");
        h.set(240, 70, 121, SEAT).set(241, 70, 121, SEAT).set(242, 70, 121, DRUM);
        h.set(240, 74, 121, LAMP + "[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight");
        Lights.sign(h.to(239, 72, 121).turned(Rotation.CLOCKWISE_180), "PASSING BAY");
        // North: hewn from the rock, a steel lintel, the other cart.
        for (int x : new int[]{279, 287}) h.fill(x, 70, 111, x, 75, 111, GIRDER).set(x, 76, 111, IRON);
        h.fill(280, 76, 111, 286, 76, 111, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
        h.set(280, 70, 111, "create:cogwheel[axis=z]").set(281, 70, 111, "minecraft:polished_blackstone_wall").set(282, 70, 111, "create:cogwheel[axis=z]");
        h.fill(280, 71, 111, 282, 71, 111, "create:item_vault[axis=x]|minecraft:iron_block").set(280, 72, 111, "minecraft:cobblestone_slab[type=bottom]").set(281, 72, 111, "minecraft:cobblestone");
        h.set(284, 70, 111, "create:white_seat|" + DARK_SLAB).set(285, 70, 111, "create:white_seat|" + DARK_SLAB);
        h.set(286, 70, 111, "allclear:supply_case").lay(286, 71, 111, "minecraft:bread", 1);
        h.set(283, 73, 111, "createdeco:yellow_industrial_iron_lamp[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
        h.set(283, 73, 110, DARK);
        for (int x = 280; x <= 286; x += 2) h.set(x, 69, 112, "minecraft:yellow_concrete");
    }

    // ---------------------------------------------------------------- the pump station

    private static void pump(Kit h) {
        // A lined back wall, so it reads as a station in the rock.
        h.fill(268, 70, 122, 274, 76, 122, DARK).fill(269, 72, 122, 273, 74, 122, PLATE);
        for (int x : new int[]{267, 275}) h.fill(x, 70, 121, x, 76, 121, ORANGE);
        h.fill(268, 76, 121, 274, 76, 121, ORANGE);
        h.set(269, 70, 121, IRON).set(269, 71, 121, "create:mechanical_pump[facing=east]").set(270, 71, 121, "create:fluid_pipe|minecraft:iron_bars");
        h.set(270, 70, 121, PIPE).set(271, 71, 121, "create:flywheel[axis=z]|create:brass_casing").set(271, 70, 121, IRON);
        h.set(272, 71, 121, "create:fluid_pipe|minecraft:iron_bars").set(272, 70, 121, "create:copper_casing|minecraft:cut_copper").set(273, 71, 121, "create:fluid_pipe|minecraft:iron_bars").set(273, 70, 121, DRUM);
        h.fill(269, 74, 121, 272, 74, 121, "create:glass_fluid_pipe[axis=x]").set(269, 73, 121, PIPE);
        h.fill(273, 72, 121, 273, 75, 121, PIPE).set(269, 72, 121, "create:speedometer[facing=north]|create:brass_casing");
        for (int x : new int[]{270, 272}) Lights.switched(Kit.at(h.b, x, 73, 121, Direction.NORTH), PUMP);
        Lights.sign(h.to(271, 75, 121).turned(Rotation.CLOCKWISE_180), "PUMP STATION");
        // The puddle, standing until the pump is started.
        for (int x = 269; x <= 274; x++) for (int z = 117; z <= 120; z++) {
            if (z == 119 || x == 274 && z != 118 || x == 269 && z == 117 || x == 270 && z == 118) continue;     // (270, 118) is a floor lamp
            h.set(x, 68, z, "minecraft:stone").set(x, 69, z, "minecraft:water").shows(x, 69, z, PUMP, "minecraft:water", "minecraft:mud");
        }
        // Its one lever, on a low post of its own beside the walk.
        for (int x = 267; x <= 268; x++) for (int z = 117; z <= 118; z++) h.set(x, 69, z, "minecraft:yellow_concrete");
        h.set(268, 70, 118, IRON).set(268, 71, 118, "minecraft:lever[face=floor,facing=east]").works(268, 71, 118, PUMP, How.FLIP);
        Lights.sign(h.to(267, 70, 118).turned(Rotation.CLOCKWISE_90), "PUMP/PULL TO/DRAIN THE/PUDDLE");
    }

    // ---------------------------------------------------------------- waiting stores and fallen stone

    private static void stores(Builder b, Kit h) {
        String slab = "allclear:hull_plate_slab|minecraft:smooth_quartz_slab";
        // Plates stacked and waiting, three stacks, none alike.
        h.set(232, 70, 121, PLATE).set(233, 70, 121, PLATE).set(232, 71, 121, slab + "[type=bottom]").set(234, 70, 121, slab + "[type=bottom]");
        h.set(247, 70, 111, PLATE).set(248, 70, 111, PLATE).set(248, 71, 111, PLATE).set(249, 70, 111, PLATE).set(249, 71, 111, slab + "[type=bottom]").set(247, 71, 111, slab + "[type=bottom]");
        h.set(254, 70, 121, slab + "[type=double]").set(255, 70, 121, slab + "[type=bottom]").set(256, 70, 121, ORANGE).set(256, 71, 121, DARK_SLAB + "[type=bottom]");
        h.set(257, 70, 121, "create:orange_toolbox[facing=north]");
        // Rubble at the walls.
        int[][] piles = {{276, 121, -1}, {277, 111, 1}, {289, 111, 1}, {294, 121, -1}, {299, 121, -1}};
        for (int i = 0; i < piles.length; i++) {
            int x = piles[i][0], z = piles[i][1], in = piles[i][2];
            h.set(x, 70, z, "minecraft:cobblestone").set(x + 1, 70, z, rock(h, x, 70, z)).set(x, 71, z, "minecraft:cobblestone_slab[type=bottom]");
            h.set(x - 1, 70, z, "minecraft:cobblestone_stairs[facing=east,half=bottom]").set(x + 2, 70, z, "minecraft:andesite_slab[type=bottom]");
            if (z == 111) h.set(x, 70, z + in, "minecraft:cobblestone_slab[type=bottom]").set(x + 1, 70, z + in, "minecraft:andesite_stairs[facing=north,half=bottom]");
            if (i % 2 == 0) h.set(x + 1, 71, z, "minecraft:tuff_slab[type=bottom]");
        }
        // The hand drill that cut the last metres, left on its stand.
        h.set(300, 70, 111, IRON).set(300, 71, 111, "create:mechanical_drill[facing=east]").set(299, 70, 111, DRUM);
        h.set(263, 70, 111, "create:cardboard_block|minecraft:brown_wool").set(264, 70, 111, DRUM).set(264, 71, 111, "minecraft:lantern");
        // Small puddles in the raw floor.
        for (int[] p : new int[][]{{283, 118}, {284, 118}, {284, 117}, {296, 113}, {297, 113}, {296, 114}, {263, 120}}) h.set(p[0], 68, p[1], "minecraft:stone").set(p[0], 69, p[1], "minecraft:water");
    }

    // ---------------------------------------------------------------- the five finds

    private static void finds(Builder b, Kit h) {
        // The fossil, left where it is; a second cable goes round it.
        String bone = "minecraft:bone_block";
        h.fill(243, 71, 110, 246, 75, 110, "minecraft:tuff");
        for (int[] o : new int[][]{{243, 72}, {243, 73}, {244, 74}, {245, 74}, {246, 73}, {246, 72}, {245, 72}}) h.set(o[0], o[1], 110, bone + "[axis=" + (o[1] == 74 ? "x" : "y") + "]");
        h.set(244, 72, 110, "minecraft:calcite");
        h.fill(232, 73, 111, 241, 73, 111, "minecraft:chain[axis=x]").fill(242, 73, 111, 242, 75, 111, "minecraft:chain").fill(243, 76, 111, 246, 76, 111, "minecraft:chain[axis=x]")
                .fill(247, 73, 111, 247, 75, 111, "minecraft:chain").fill(248, 73, 111, 251, 73, 111, "minecraft:chain[axis=x]");
        h.set(242, 76, 111, IRON).set(247, 76, 111, IRON);
        // The lunch ledge: two places worn pale.
        for (int x = 259; x <= 263; x++) h.set(x, 70, 121, x == 260 || x == 262 ? "minecraft:smooth_stone_slab[type=bottom]" : "minecraft:cobblestone_slab[type=bottom]");
        h.lay(260, 71, 121, "minecraft:bread", 2).lay(262, 71, 121, "minecraft:apple", 0);
        h.fill(259, 70, 122, 263, 72, 122, "minecraft:andesite");
        h.set(261, 73, 121, LAMP + "[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight").set(261, 73, 122, "minecraft:stone");
        // The canary cage, its door open, on a prop's arm.
        h.set(292, 74, 112, IRON).set(292, 73, 112, "minecraft:chain");
        h.set(292, 72, 112, "supplementaries:cage[facing=south]|minecraft:iron_bars").set(293, 72, 112, "minecraft:iron_trapdoor[facing=east,open=true,half=bottom]");
        h.set(292, 74, 111, IRON).lay(292, 70, 112, "minecraft:feather", 3);
        // A boot print in concrete that set: he walked back to look, so there are two.
        h.fill(231, 69, 113, 235, 69, 114, "minecraft:light_gray_concrete");
        h.lay(232, 70, 113, "minecraft:black_dye", 1).lay(234, 70, 114, "minecraft:black_dye", 5);
        // The vein somebody was saving.
        h.fill(295, 70, 110, 300, 75, 111, "minecraft:andesite");
        for (int[] o : new int[][]{{296, 71}, {297, 72}, {298, 72}, {298, 73}, {299, 73}, {297, 71}}) h.set(o[0], o[1], 111, "allclear:cradlite_ore");
        h.set(298, 71, 111, "minecraft:stone");
        Lights.note(h.to(298, 71, 112), "SAVE/FOR MARS");
        h.set(295, 74, 112, LAMP + "[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
    }

    // ---------------------------------------------------------------- the distance marks

    private static void marks(Kit h) {
        mark(h, 212, 73, false, "20 M/4 JAN/I. PRYS");
        mark(h, 252, 73, false, "60 M/30 JAN");
        mark(h, 272, 73, true, "80 M/21 FEB");
        mark(h, 292, 73, false, "100 M/2 APR");
        mark(h, 302, 73, false, "110 M/18 APR/THROUGH!/I. PRYS");
    }

    private static void mark(Kit h, int x, int y, boolean north, String text) {
        int z = north ? 111 : 121, in = north ? 1 : -1;
        h.set(x, y, z, "minecraft:yellow_concrete").set(x, y + 1, z, DARK);
        Lights.sign(h.to(x - 1, y, z).turned(Rotation.CLOCKWISE_90), text);      // read on the way in
    }

    // ---------------------------------------------------------------- the breakthrough

    private static void eastEnd(Kit h) {
        for (int z : new int[]{111, 112, 120, 121}) h.fill(304, 70, z, 304, 78, z, z == 111 || z == 121 ? rock(h, 304, 74, z) : ORANGE);
        h.fill(304, 78, 113, 304, 78, 119, ORANGE);
        for (int y = 71; y <= 77; y += 2) h.set(303, y, 112, LAMP + "[facing=west,lit=true,inverted=true]|minecraft:ochre_froglight").set(303, y, 120, LAMP + "[facing=west,lit=true,inverted=true]|minecraft:ochre_froglight");
        for (int z = 113; z <= 119; z += 2) h.set(303, 78, z, LAMP + "[facing=west,lit=true,inverted=true]|minecraft:ochre_froglight");
        h.fill(304, 69, 112, 304, 69, 120, "minecraft:orange_concrete");
        // The lit mouth: the one thing to walk towards from the far end.
        for (int y = 70; y <= 77; y++) for (int z : new int[]{113, 119}) h.set(304, y, z, y % 3 == 0 ? ORANGE : "minecraft:ochre_froglight");
        for (int z = 114; z <= 118; z++) h.set(304, 77, z, z == 116 ? ORANGE : "minecraft:ochre_froglight");
    }
}
