package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * C2, Lake Cavern. Its card is in docs/cradle/rooms.md. A natural cave round a still lake: the door and steps north, the
 * jetty with its rope and boat, the ledge and rope bridge west, the pump house north-east, the waterfall east and the
 * one lamp with its bench on the far shore. Ground stands at y 66 (walked at 67), water fills 63 to 66. Lab coordinates.
 */
public final class LakeCavern {
    private static final String FERRY = "C2:ferry";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(225, 70, 153)
            .allow("minecraft:water")
            .clear(221, 70, 124, 231, 70, 127, "the landing by the door")
            .clear(224, 67, 128, 228, 70, 135, "the steps and the jetty")
            .clear(213, 67, 128, 235, 67, 132, "the north beach")
            .clear(209, 67, 128, 212, 67, 155, "the ledge path and the rope bridge")
            .clear(213, 67, 151, 238, 67, 155, "the path on the far shore")
            .clear(233, 67, 128, 235, 67, 132, "the way into the pump house")
            .clear(223, 70, 124, 229, 75, 126, "the doorway, cut after the room is drawn")
            .target("rope wheel", 227, 67, 134).target("pump house", 238, 67, 129).target("bench", 227, 67, 153)
            .target("far west end", 211, 67, 152).target("bottle", 215, 67, 129)
            .then(FERRY, (level, at, on, player) -> level.playSound(null, at, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 2.0F, 0.6F))
            .view("far-shore-back", 222, 67, 154, 226, 71, 126).view("pump", 232, 67, 132, 240, 69, 128)
            .view("waterfall", 231, 67, 153, 245, 72, 142).view("bench", 222, 67, 151, 228, 68, 155);

    private LakeCavern() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        rock(h);
        waterfall(h);
        drips(h);
        glow(h);
        landing(h);
        jetty(h);
        bridge(h);
        farShore(h);
        pumpHouse(h);
        lamps(h);
        finds(h);
        boat(h);
    }

    // ---------------------------------------------------------------- the shape of the cave and the lake

    private static double wave(double a, double c, double phase) { return Geode.wave(a, c, phase); }

    /** Where the lake is. The open middle, an inlet under the rope bridge, an arm to the waterfall. */
    private static boolean wet(int x, int z) {
        if (x >= 224 && x <= 232 && z >= 131 && z <= 150) return true;          // under the jetty and the boat
        if (x >= 207 && x <= 214 && z >= 141 && z <= 144) return !(x == 207 && (z == 141 || z == 144));
        if (x >= 237 && x <= 245 && z >= 140 && z <= 143) return x < 244 || z == 141 || z == 142;
        double west = x - 213 - 0.9 * (1 + wave(z, x * 0.3, 1.2)), east = 240 - x - 0.9 * (1 + wave(z, x * 0.2, 3.9));
        double north = z - 131 - 0.9 * Math.max(0, wave(x, z * 0.2, 0.7)), south = 150 - z - 0.8 * Math.max(0, wave(x, z * 0.2, 5.0));
        if (west < 0 || east < 0 || north < 0 || south < 0) return false;
        return Geode.round(west, north, 6) && Geode.round(east, north, 5) && Geode.round(west, south, 5) && Geode.round(east, south, 7);
    }

    /** The lowest water at a spot: shallow at the rim, four deep in the middle. */
    private static int bed(int x, int z) {
        for (int r = 1; r <= 2; r++)
            for (int i = -r; i <= r; i++) if (!wet(x + i, z - r) || !wet(x + i, z + r) || !wet(x - r, z + i) || !wet(x + r, z + i)) return r == 1 ? 65 : 64;
        return 63;
    }

    private static boolean walk(int x, int z) {
        return (x >= 213 && x <= 236 && z >= 124 && z <= 133) || (x >= 209 && x <= 212 && z >= 128 && z <= 155)
                || (x >= 213 && x <= 238 && z >= 151 && z <= 155) || (x >= 233 && x <= 244 && z >= 125 && z <= 134);
    }

    /** How many blocks the ground stands above the shore: none on the way, more towards the walls. */
    private static int ground(int x, int z) {
        if (walk(x, z) || wet(x, z)) return 0;
        int edge = Math.min(Math.min(x - 206, 246 - x), Math.min(z - 124, 158 - z));
        int f = (edge <= 3 ? 2 : edge <= 5 ? 1 : 0) + (wave(x * 1.4, z * 1.4, 4.1) > 0.6 ? 1 : 0);
        for (int r = 1; r <= f; r++)
            for (int i = -r; i <= r; i++) if (walk(x + i, z - r) || walk(x + i, z + r) || walk(x - r, z + i) || walk(x + r, z + i)) return r - 1;
        return f;
    }

    private static double depth(int along, int y, double phase) {
        return Math.max(0.5, Math.min(4.4, 2.1 + 1.4 * wave(along, y, phase) + 0.5 * wave(along * 2.3, y * 2.1, phase + 2)));
    }

    /** Whether a cell of the cave above the water and the ground is open. */
    private static boolean open(int x, int y, int z) {
        if (x < 206 || x > 246 || z < 124 || z > 158 || y > 89 || y < 67 + ground(x, z)) return false;
        if (x >= 223 && x <= 229 && z <= 128 && y >= 70 && y <= 76) return true;                    // the doorway
        if (x >= 240 && x <= 244 && z >= 140 && z <= 143 && y <= 81 - (244 - x) / 3) return true;   // the cleft's mouth
        int jag = wave(z * 1.9, y * 1.7, 4.4) > 0.1 ? 1 : 0;
        if (x < 209 + jag && z >= 127 && z <= 139) return false;
        if (walk(x, z) && y <= 70 && x < 244 && z < 156 && z >= 126 + (wave(x * 1.9, y * 1.9, 2.0) > 0.2 ? 1 : 0)) return true;
        double west = x - 206 - depth(z, y, 0.4), east = 246 - x - depth(z, y, 2.9);
        double north = z - 124 - depth(x, y, 1.7), south = 158 - z - depth(x, y, 5.2);
        double top = 89 - y - Math.max(0.5, 3.0 + 1.6 * wave(x, z, 3.3) + wave(x * 2.2, z * 2.2, 1.0));
        if (west < 0 || east < 0 || north < 0 || south < 0 || top < 0) return false;
        boolean pump = x >= 233 && z <= 134 && y <= 73;
        return (pump || Geode.round(west, north, 9) && Geode.round(east, north, 9) && Geode.round(west, south, 9) && Geode.round(east, south, 9))
                && Geode.round(west, top, 8) && Geode.round(east, top, 8) && Geode.round(north, top, 8) && Geode.round(south, top, 8);
    }

    private static void rock(Kit h) {
        for (int x = 205; x <= 247; x++) for (int z = 123; z <= 159; z++) for (int y = 62; y <= 90; y++) {
            String s;
            if (y <= 66 && wet(x, z) && y >= bed(x, z)) s = "minecraft:water";
            else if (open(x, y, z)) s = "minecraft:air";
            else if (wet(x, z) && y == bed(x, z) - 1) s = wave(x * 1.5, z * 1.5, 2.2) > 0.3 ? "minecraft:gravel" : "minecraft:deepslate";
            else s = Geode.shade(x, y, z);
            h.set(x, y, z, s);
        }
        // Where a path meets the ground it is trodden to gravel, in patches.
        for (int x = 209; x <= 238; x++) for (int z = 128; z <= 155; z++)
            if (walk(x, z) && !wet(x, z) && wave(x * 1.3, z * 1.3, 0.2) > -0.3) h.set(x, 66, z, "minecraft:gravel");
        // Wet ledges: low shelves of rock standing out of the walls.
        for (int x = 206; x <= 246; x++) for (int z = 124; z <= 158; z++) for (int y : new int[]{70, 74, 78}) {
            if (walk(x, z) && y < 72 || !open(x, y, z) || wave(x * 1.1, z * 1.1, y) < 0.2) continue;
            if (x >= 236 && z <= 134 && y <= 72 || x >= 240 && z >= 139 && z <= 144 || x >= 221 && x <= 231 && z <= 130 && y <= 76) continue;
            if (open(x + 1, y, z) && open(x - 1, y, z) && open(x, y, z + 1) && open(x, y, z - 1)) continue;
            String rock = Geode.shade(x, y, z);
            h.set(x, y, z, rock.endsWith("tuff") ? "minecraft:tuff_slab[type=top]" : rock.endsWith("basalt") ? "minecraft:blackstone_slab[type=top]" : "minecraft:cobbled_deepslate_slab[type=top]");
        }
    }

    /** The cleft in the east wall: a source shut into the rock at the top, falling water down to the lake. */
    private static void waterfall(Kit h) {
        for (int z = 141; z <= 142; z++) {
            h.fill(245, 67, z, 245, 81, z, "minecraft:water[level=8]").set(245, 82, z, "minecraft:water");
            h.fill(244, 82, z, 244, 84, z, "minecraft:deepslate").fill(246, 66, z, 246, 83, z, "minecraft:deepslate").set(245, 83, z, "minecraft:deepslate");
        }
        for (int z : new int[]{140, 143}) h.fill(245, 66, z, 245, 83, z, "minecraft:deepslate");
        // Nothing hangs before it, pale rock frames it, and light stands in the cleft, so that it is seen from the door.
        h.fill(241, 68, 141, 244, 81, 142, "minecraft:air");
        for (int z : new int[]{140, 143}) for (int y = 67; y <= 81; y++) if (wave(y * 2.0, z * 5.0, 3) > 0.1 || y < 69) h.set(244, y, z, "minecraft:tuff");
        h.set(244, 82, 141, "minecraft:tuff").set(243, 67, 143, "minecraft:calcite").set(243, 67, 140, "minecraft:calcite").set(244, 68, 143, "minecraft:calcite");
        for (int y = 69; y <= 81; y += 4) h.set(243, y, 141, "minecraft:light[level=14]");
    }

    /** Dripstone of several lengths from the roof, on stubs of rock where it is longest. */
    private static void drips(Kit h) {
        for (int x = 208; x <= 244; x++) for (int z = 127; z <= 155; z++) {
            if (x >= 219 && x <= 231 && z <= 132 || h.roll(x, 0, z, 11, 17) != 0) continue;
            int y = 72;
            while (y < 89 && open(x, y + 1, z)) y++;
            if (!open(x, y, z) || y < 76) continue;
            int len = 1 + h.roll(x, 1, z, 12, 3), stub = h.roll(x, 2, z, 13, 4);
            for (int i = 0; i < stub; i++) h.set(x, y - i, z, Geode.shade(x, y, z));
            y -= stub;
            String[] parts = len == 1 ? new String[]{"tip"} : len == 2 ? new String[]{"frustum", "tip"} : new String[]{"base", "frustum", "tip"};
            for (int i = 0; i < parts.length; i++) h.set(x, y - i, z, "minecraft:pointed_dripstone[vertical_direction=down,thickness=" + parts[i] + "]");
        }
    }

    // ---------------------------------------------------------------- landing, jetty, bridge

    private static void landing(Kit h) {
        h.fill(221, 67, 124, 231, 69, 127, "minecraft:polished_deepslate").fill(223, 69, 124, 229, 69, 124, "minecraft:orange_concrete");
        for (int x = 224; x <= 228; x++) {
            h.fill(x, 67, 128, x, 68, 128, "minecraft:polished_deepslate").set(x, 69, 128, "minecraft:polished_deepslate_stairs[facing=north]");
            h.set(x, 67, 129, "minecraft:polished_deepslate").set(x, 68, 129, "minecraft:polished_deepslate_stairs[facing=north]");
            h.set(x, 67, 130, "minecraft:polished_deepslate_stairs[facing=north]");
        }
        // Rails on the landing's open edges, a small lamp at the head of the steps.
        for (int x : new int[]{221, 223, 229, 231}) h.set(x, 70, 127, "minecraft:polished_blackstone_wall");
        for (int x : new int[]{221, 231}) h.set(x, 70, 124, "minecraft:polished_blackstone_wall").set(x, 70, 126, "minecraft:polished_blackstone_wall");
        h.set(223, 71, 127, "minecraft:lantern");
        Lights.sign(h.to(231, 72, 124), "LAKE CAVERN");
    }

    private static void jetty(Kit h) {
        String grate = "minecraft:iron_trapdoor[half=top,waterlogged=true]";
        h.fill(224, 66, 131, 228, 66, 135, grate).set(228, 66, 135, "minecraft:water").set(229, 66, 131, grate);
        // Mooring posts, not in pairs.
        for (int[] p : new int[][]{{223, 131}, {223, 135}, {229, 135}}) {
            h.fill(p[0], 63, p[1], p[0], 66, p[1], "minecraft:polished_blackstone_wall[waterlogged=true]").fill(p[0], 67, p[1], p[0], 68, p[1], "minecraft:polished_blackstone_wall");
        }
        // The ferry rope to the far shore, and its far post.
        h.fill(229, 68, 136, 229, 68, 150, "minecraft:chain[axis=z]");
        h.fill(229, 63, 151, 229, 66, 151, Geode.shade(229, 66, 151)).fill(229, 67, 151, 229, 68, 151, "minecraft:polished_blackstone_wall");
        // The rope wheel, beside the way on a marked plate, and its sign.
        h.fill(227, 66, 133, 228, 66, 134, "minecraft:orange_concrete");
        h.set(228, 67, 134, "create:industrial_iron_block|minecraft:gray_concrete").set(228, 68, 134, "create:orange_valve_handle[facing=up]|minecraft:lever[face=floor]")
                .works(228, 68, 134, FERRY, CradleControls.How.FLIP);
        h.fill(228, 67, 133, 228, 68, 133, "create:industrial_iron_block|minecraft:gray_concrete");
        h.set(228, 68, 133, "allclear:hull_plate_orange");
        Lights.sign(Kit.at(h.b, 228, 68, 132, Direction.NORTH), "FERRY/TURN THE/WHEEL");
        Kit west = Kit.at(h.b, 227, 68, 133, Direction.WEST);
        Lights.sign(west, "PULL AND WAIT/IT IS A BOAT/NOT A DOG/SEFA");
        // What was left on the jetty: bait, a coil of rope, a lamp, Tibor's rod.
        h.set(224, 67, 135, "minecraft:lantern").set(224, 67, 133, "minecraft:cauldron").set(224, 67, 132, "minecraft:barrel[facing=up]")
                .put(224, 67, 132, "minecraft:string", "minecraft:bread", "minecraft:cod").set(225, 67, 135, "minecraft:chain[axis=y]");
        h.lay(224, 68, 132, "minecraft:fishing_rod", 1);
    }

    /** The west way crosses the inlet on a grating, a rope at each side. */
    private static void bridge(Kit h) {
        h.fill(209, 66, 141, 212, 66, 144, "minecraft:iron_trapdoor[half=top,waterlogged=true]");
        for (int x : new int[]{209, 212}) {
            for (int z : new int[]{140, 145}) h.fill(x, 67, z, x, 68, z, "minecraft:polished_blackstone_wall");
            h.fill(x, 68, 141, x, 68, 144, "minecraft:chain[axis=z]");
        }
        h.set(209, 69, 140, "minecraft:lantern").set(212, 69, 145, "minecraft:lantern");
    }

    // ---------------------------------------------------------------- the far shore

    private static void farShore(Kit h) {
        // Pale sand round the lamp, in an uneven patch.
        for (int x = 219; x <= 232; x++) for (int z = 150; z <= 156; z++) {
            double d = (x - 226) * (x - 226) / 30.0 + (z - 153) * (z - 153) / 9.0 + 0.2 * wave(x * 2.0, z * 2.0, 1);
            if (d < 1 && !wet(x, z)) h.set(x, 66, z, "minecraft:sand").set(x, 65, z, "minecraft:sandstone");
        }
        // The lamp: a dark post, a tall warm head, a cap.
        h.fill(225, 67, 153, 225, 68, 153, "minecraft:polished_blackstone_wall");
        h.fill(225, 69, 153, 225, 70, 153, "minecraft:ochre_froglight").set(225, 71, 153, "minecraft:polished_blackstone_slab");
        h.set(224, 70, 153, "minecraft:lantern[hanging=false]").set(224, 69, 153, "minecraft:polished_blackstone_slab[type=top]");
        h.set(226, 70, 153, "minecraft:lantern").set(226, 69, 153, "minecraft:polished_blackstone_slab[type=top]");
        // Bethan's bench, facing the lab.
        for (int x = 227; x <= 228; x++) h.set(x, 67, 154, "create:orange_seat").set(x, 67, 155, "minecraft:iron_trapdoor[open=true,facing=south,half=bottom]");
        h.fill(230, 67, 154, 230, 68, 154, "minecraft:polished_andesite");
        Kit north = Kit.at(h.b, 230, 68, 153, Direction.NORTH);
        Lights.sign(north, "FOR BETHAN/WHO SAID IT/NEEDED ONE/I. PRYS");
        // The dog's bowl and a blanket.
        h.set(226, 67, 155, "minecraft:flower_pot").set(229, 67, 155, "minecraft:brown_carpet").set(222, 67, 154, "minecraft:lantern");
        // Seven towels, folded, on a low steel rack.
        for (int x = 217; x <= 220; x++) for (int z = 154; z <= 155; z++) {
            h.set(x, 67, z, "minecraft:iron_trapdoor[half=top]");
            if (x != 220 || z != 155) h.set(x, 68, z, "minecraft:light_gray_carpet");
        }
        // Stones at the water's edge, and an oar.
        for (int[] p : new int[][]{{214, 152}, {221, 151}, {233, 151}, {236, 153}, {212, 150}, {235, 154}, {215, 155}})
            h.set(p[0], 67, p[1], p[0] % 2 == 0 ? "minecraft:cobbled_deepslate_slab" : "minecraft:tuff_slab");
        h.lay(232, 67, 153, "minecraft:stick", 1);
    }

    // ---------------------------------------------------------------- the pump house

    private static void pumpHouse(Kit h) {
        String wall = "allclear:hull_plate", dark = "allclear:hull_plate_dark";
        h.fill(236, 66, 126, 244, 66, 132, dark);
        h.fill(237, 67, 126, 243, 69, 132, wall).air(238, 67, 127, 242, 69, 131);
        h.fill(237, 70, 126, 243, 70, 132, "allclear:hull_plate_dark_slab").fill(237, 69, 126, 237, 69, 132, "allclear:hull_plate_orange");
        h.fill(237, 67, 128, 237, 68, 129, "minecraft:air").fill(239, 68, 132, 241, 68, 132, "minecraft:glass_pane[east=true,west=true]");
        h.fill(237, 66, 128, 237, 66, 129, "minecraft:orange_concrete");
        Lights.sign(Kit.at(h.b, 236, 69, 129, Direction.WEST), "PUMP HOUSE");
        Lights.sign(Kit.at(h.b, 236, 68, 131, Direction.WEST), "LAKE WATER/UP THE PIPE/TO THE LAB");
        // Tank, pump and pipes: in from the lake, out through the roof.
        h.fill(241, 67, 127, 241, 69, 127, "create:fluid_tank|minecraft:glass");
        h.set(240, 67, 127, "create:mechanical_pump[facing=east]|minecraft:iron_block");
        h.fill(239, 67, 127, 239, 67, 127, "create:fluid_pipe[west=true,east=true]|minecraft:iron_bars").set(238, 67, 127, "create:fluid_pipe[east=true,south=true]|minecraft:iron_bars");
        h.fill(242, 67, 127, 242, 69, 127, "create:fluid_pipe[up=true,down=true]|minecraft:iron_bars");
        h.set(242, 67, 130, "create:fluid_pipe[south=true,up=true]|minecraft:iron_bars").set(242, 67, 131, "create:mechanical_pump[facing=north]|minecraft:iron_block");
        int roof = 71;
        while (roof < 89 && open(242, roof + 1, 130)) roof++;            // the riser goes on up into the rock
        h.fill(242, 68, 130, 242, roof, 130, "create:fluid_pipe[up=true,down=true]|minecraft:iron_bars");
        h.fill(240, 67, 133, 240, 67, 135, "create:fluid_pipe[north=true,south=true]|minecraft:iron_bars").set(240, 66, 136, "create:fluid_pipe[up=true,north=true]|minecraft:iron_bars");
        h.set(238, 67, 131, "minecraft:barrel[facing=up]").put(238, 67, 131, "create:copper_sheet|minecraft:copper_ingot", "minecraft:paper", "minecraft:bread");
        h.set(239, 67, 131, "create:orange_seat").set(240, 67, 131, "minecraft:stonecutter[facing=north]").set(238, 68, 131, "minecraft:flower_pot");
        h.set(239, 69, 129, "minecraft:lantern[hanging=true]").hang(238, 68, 127, "minecraft:clock", 0).hang(239, 68, 127, "create:wrench|minecraft:shears", 1);
    }

    // ---------------------------------------------------------------- lamps, finds, light

    /** Three lamps under the water, leading the eye to the far shore. */
    private static void lamps(Kit h) {
        for (int[] p : new int[][]{{226, 64, 139}, {225, 64, 144}, {226, 65, 149}}) {
            h.fill(p[0], 62, p[2], p[0], p[1] - 1, p[2], "minecraft:calcite").set(p[0], p[1], p[2], "minecraft:ochre_froglight");
        }
    }

    private static void finds(Kit h) {
        // Cadi's bottle on a flat stone, north-west beach.
        h.set(215, 67, 128, "minecraft:calcite").lay(215, 68, 128, "minecraft:glass_bottle", 2);
        h.set(214, 67, 128, "minecraft:calcite").set(214, 68, 128, "minecraft:calcite");
        Lights.note(h.to(214, 68, 129), "Hello. I am/Cadi and I am/8. Who are you?/Write back.");
        // Wendell's cart in the shallows.
        h.set(219, 65, 134, "minecraft:hopper[facing=east]").set(219, 66, 134, "minecraft:iron_trapdoor[half=bottom,waterlogged=true]");
        h.set(218, 65, 134, "minecraft:iron_trapdoor[open=true,facing=west,waterlogged=true]").set(220, 65, 134, "minecraft:iron_trapdoor[open=true,facing=east,waterlogged=true]");
        h.fill(218, 63, 134, 220, 64, 134, "minecraft:deepslate").set(219, 66, 135, "minecraft:lightning_rod[facing=south,waterlogged=true]");
        // The record, on a board by the west path.
        h.fill(213, 67, 153, 213, 68, 154, Geode.shade(213, 68, 153)).set(214, 67, 153, "minecraft:cobbled_deepslate_stairs[facing=west]").set(213, 69, 154, "minecraft:cobbled_deepslate_slab").set(213, 67, 155, "minecraft:cobbled_deepslate_wall");
        Lights.note(Kit.at(h.b, 213, 68, 152, Direction.NORTH), "SEFA 41 CM/TIBOR 0/TIBOR 0/TIBOR BOOT");
        h.set(214, 67, 152, "minecraft:cobbled_deepslate_slab");
        // The blind fish, with glasses, on a pale rock.
        h.fill(209, 67, 156, 211, 68, 156, "minecraft:calcite").set(212, 67, 156, "minecraft:calcite").set(210, 69, 156, "minecraft:calcite").set(209, 69, 156, "minecraft:diorite_slab");
        Lights.note(Kit.at(h.b, 210, 68, 155, Direction.NORTH), "/><(((( o-o >");
        // Survey of the shore: stakes, and three falls of stone.
        for (int[] p : new int[][]{{216, 127}, {243, 147}, {208, 134}}) {
            int y = 67 + ground(p[0], p[1]);
            h.fill(p[0], 66, p[1], p[0] + 1, y - 1, p[1], "minecraft:cobbled_deepslate").set(p[0], y, p[1], "minecraft:cobbled_deepslate_wall");
            h.set(p[0] + 1, y, p[1], "minecraft:tuff_stairs[facing=west]").set(p[0], y, p[1] + 1, "minecraft:tuff_slab");
        }
        // Small lamps along the ways, dim ones.
        for (int[] p : new int[][]{{213, 130}, {209, 149}, {212, 137}, {212, 150}, {234, 127}, {218, 151}}) h.set(p[0], 67, p[1], "minecraft:lantern");
        // Glow lichen, a few small patches on the walls.
        for (int[] p : new int[][]{{209, 74, 137}, {243, 72, 148}, {218, 76, 156}}) lichen(h, p[0], p[1], p[2]);
    }

    private static void lichen(Kit h, int x, int y, int z) {
        int dx = x < 215 ? -1 : x > 238 ? 1 : 0, dz = dx == 0 ? 1 : 0;
        for (int a = 0; a < 3; a++) for (int c = 0; c < 2; c++) {
            if (a == 2 && c == 1) continue;
            int px = x + (dz != 0 ? a : 0), pz = z + (dx != 0 ? a : 0), py = y + c;
            if (!open(px, py, pz)) continue;
            for (int i = 0; i < 6 && open(px + dx, py, pz + dz); i++) {
                px += dx;
                pz += dz;
            }
            if (open(px + dx, py, pz + dz)) continue;
            h.set(px, py, pz, "minecraft:glow_lichen[" + (dx < 0 ? "west" : dx > 0 ? "east" : "south") + "=true]");
        }
    }

    /** Unseen light: soft on the ways, high up under the roof for depth, strong only at the far shore's lamp. */
    private static void glow(Kit h) {
        for (int x = 207; x <= 245; x += 3) for (int z = 125; z <= 157; z += 3) {
            int y = 67 + ground(x, z) + (walk(x, z) ? 2 : 0);
            if ((walk(x, z) || !wet(x, z)) && open(x, y, z)) h.set(x, y, z, walk(x, z) ? "minecraft:light[level=11]" : "minecraft:light[level=8]");
            // and up the walls, where a ledge can be climbed to
            if (x < 213 || x > 238 || z < 130 || z > 153) for (int up = 75; up <= 80; up += 5) if (open(x, up, z)) h.set(x, up, z, "minecraft:light[level=8]");
        }
        for (int x = 210; x <= 244; x += 8) for (int z = 128; z <= 156; z += 7) {
            int y = 86;
            while (y > 75 && !open(x, y, z)) y--;
            if (open(x, y - 1, z)) h.set(x, y - 1, z, "minecraft:light[level=10]");
        }
        for (int[] p : new int[][]{{225, 72, 153}, {224, 69, 152}, {227, 69, 152}, {225, 70, 155}}) h.set(p[0], p[1], p[2], "minecraft:light[level=15]");
        h.set(239, 68, 129, "minecraft:light[level=11]").set(244, 67, 125, "minecraft:light[level=8]").set(244, 73, 141, "minecraft:light[level=9]").set(226, 72, 126, "minecraft:light[level=9]");
        h.set(212, 69, 153, "minecraft:light[level=10]").set(210, 69, 142, "minecraft:light[level=10]").set(226, 68, 133, "minecraft:light[level=9]");
    }

    // ---------------------------------------------------------------- the boat

    /** The ferry boat, drawn once at each end of its run: at the far shore until the wheel pulls it back. */
    private static void boat(Kit h) {
        hull(h, 146, false);
        hull(h, 132, true);
        // Tied to the ferry rope, wherever it lies.
        h.shows(229, 67, 148, FERRY, "minecraft:chain[axis=x]", "minecraft:air");
        h.shows(229, 67, 136, FERRY, "minecraft:air", "minecraft:chain[axis=x]");
    }

    private static void hull(Kit h, int z, boolean near) {
        String slab = "minecraft:waxed_exposed_cut_copper_slab", stair = "minecraft:waxed_exposed_cut_copper_stairs[facing=";
        String[][] cells = {
                {"0", "0", stair + "north,shape=inner_left]"}, {"1", "0", stair + "north,shape=inner_right]"},
                {"0", "1", stair + "west]"}, {"1", "1", stair + "east]"},
                {"0", "2", stair + "west]"}, {"1", "2", stair + "east]"},
                {"0", "3", stair + "south,shape=inner_right]"}, {"1", "3", stair + "south,shape=inner_left]"}, {"0", "4", slab}, {"1", "4", slab}};
        for (String[] c : cells) {
            int x = 230 + Integer.parseInt(c[0]), at = z + Integer.parseInt(c[1]);
            h.shows(x, 67, at, FERRY, near ? "minecraft:air" : c[2], near ? c[2] : "minecraft:air");
        }
    }
}
