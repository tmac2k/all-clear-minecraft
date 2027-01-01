package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;

/**
 * T9, Freight yard and grounds, open air. The ground is a height for every column: the pad and the road at 99 (the floor
 * block), gardens stepping up behind white retaining walls, rock where the mountain comes through. Lab coordinates.
 */
public final class Grounds {
    private static final String INTERCOM = "T9:intercom";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(76, 100, 99)
            .clear(65, 99, 88, 87, 104, 110, "the landing pad for the second ship: swept, and nothing may stand on it")
            .clear(29, 99, 113, 110, 103, 119, "the freight road")
            .clear(35, 99, 94, 52, 102, 104, "the crane's working floor")
            .target("landing pad", 76, 100, 99).target("sun deck path", 73, 100, 88).target("top terrace", 58, 104, 89)
            .target("east garden", 95, 101, 101).target("open container", 31, 100, 101).target("time capsule", 93, 100, 108)
            .allow("minecraft:grass_block", "minecraft:short_grass", "minecraft:fern", "minecraft:oak_leaves", "minecraft:birch_leaves", "minecraft:spruce_leaves",
                    "minecraft:azalea_leaves", "allclear:hull_plate", "allclear:hull_plate_orange", "allclear:hull_plate_dark", "minecraft:smooth_stone", "minecraft:moss_block", "minecraft:stone")
            .then(INTERCOM, (level, at, on, player) -> {
                if (!on) return;
                level.playSound(null, at, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 2.0F, 1.8F);
                level.playSound(null, at, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
                level.playSound(null, at, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.6F, 1.2F);
            })
            // The two narrow strips lie beyond what the room check draws a chunk at a time: drawn again whole (blocks only).
            .whole("T9:west", new CradlePlan.Box(-4, 99, 111, 28, 115, 121), b -> strip(b, -4, 28))
            .whole("T9:east", new CradlePlan.Box(111, 99, 111, 148, 115, 121), b -> strip(b, 111, 148))
            .view("gate-outside", -7, 100, 116, 20, 103, 116).view("bank", 47, 100, 110, 60, 102, 96)
            .view("gate-road", 5, 100, 116, 60, 101, 112).view("pad-from-garden", 90, 102, 100, 75, 99, 100)
            .view("crane", 49, 100, 115, 41, 105, 95).view("air", 44, 121, 128, 76, 99, 98).view("air-near", 98, 119, 122, 74, 99, 98);

    private static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", DARKSLAB = "allclear:hull_plate_dark_slab", SLAB = "allclear:hull_plate_slab",
            PALE = "minecraft:smooth_stone", GRAVEL = "minecraft:gravel", GRASS = "minecraft:grass_block", MOSS = "minecraft:moss_block",
            COARSE = "minecraft:coarse_dirt", BARS = "minecraft:iron_bars", LANTERN = "minecraft:lantern", GLOW = "minecraft:ochre_froglight",
            GIRDER = "create:metal_girder[axis=x,x=true]|minecraft:iron_bars", GIRDERZ = "create:metal_girder[axis=z,z=true]|minecraft:iron_bars",
            CHAIN = "minecraft:chain[axis=y]", CASE = "allclear:lab_case", WALL = "minecraft:andesite_wall";

    /** North doors open on z 110, south doors on z 122: their middles. */
    private static final int[] NORTH = {18, 130}, SOUTH = {19, 40, 63, 86, 109, 136};
    private static final double PX = 76, PZ = 99;

    private Grounds() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        ground(b, c, 29, 88, 110, 121);
        strip(b, -4, 28);
        strip(b, 111, 148);
        pad(b, c);
        walls(c);
        containers(c);
        crane(c);
        yardThings(b, c);
        finds(c);
        lamps(c, 29, 110);
        signposts(c, 29, 110);
        gardens(b, c);
        trees(c, 29, 110);
        growth(c, 29, 88, 110, 121);
    }

    /** One of the narrow stretches of road west and east of the yard: nothing here that may not be drawn twice. */
    private static void strip(Builder b, int x0, int x1) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        ground(b, c, x0, 111, x1, 121);
        if (x0 < 0) gate(c);
        lamps(c, x0, x1);
        signposts(c, x0, x1);
        if (x0 > 0) ends(c);
        trees(c, x0, x1);
        growth(c, x0, 111, x1, 121);
    }

    // ---------------------------------------------------------------- the shape of the land

    private static double padR(int x, int z) { return Math.hypot(x - PX, z - PZ); }

    private static boolean rocky(int x, int z) {
        if (x >= 98 && x <= 110 && z <= 100) return Math.hypot(x - 111, (z - 87) * 1.1) + 1.2 * Geode.wave(x, z, 0.7) < 13;
        if (x >= 54 && x <= 57 && z <= 101) return Geode.wave(x * 2, z * 1.6, 1.5) > 0.35;       // the bank's rock
        return x >= 139 && (z <= 112 || z >= 120) || x >= 29 && x <= 31 && z <= 93;
    }

    /** The y of the highest ground block in a column. */
    private static int top(int x, int z) {
        if (x < -4 || x > 148 || z < 88 || z > 121) return 99;
        if (rocky(x, z)) {
            if (x >= 139) return 99 + Math.max(0, Math.min(z == 111 || z == 121 ? 6 : 2, (x - 139) * 2 / 3 + (Geode.wave(x * 2, z, 2.0) > 0.4 ? 1 : 0)));
            if (x <= 31) return 100 + (z < 91 ? 2 : 0) + (x == 29 ? 1 : 0);
            if (x <= 57) return Math.min(103, garden(x, z) + 1);
            double d = Math.hypot(x - 111, (z - 87) * 1.1) + 1.2 * Geode.wave(x, z, 0.7);
            return Math.max(garden(x, z), 99 + (int) Math.max(1, Math.min(7, (13 - d) * 0.8)));
        }
        return garden(x, z);
    }

    private static int garden(int x, int z) {
        // The bank between the crane and the pad: a grassy slope up from the yard, a white wall facing the pad.
        if (x >= 54 && x <= 63) {
            if (x >= 58 && x <= 59) return z <= 90 ? 103 : z <= 94 ? 102 : z <= 100 ? 101 : z <= 105 ? 100 : 99;     // its steps
            int h = z <= 99 ? 103 : z <= 101 ? 102 : z <= 103 ? 101 : z <= 104 ? 100 : 99;
            return Math.min(h, 100 + Math.max(0, x - 54));
        }
        // One long bed on the south edge, between two doors' paths.
        if (x >= 68 && x <= 81 && z >= 120) return z == 121 ? 101 : 100;
        // The east garden.
        if (x >= 89 && x <= 110 && z <= 110) {
            int h = z <= 92 ? 102 : z <= 98 ? 101 : z <= 106 ? 100 : 99;
            if (x <= 90) h = Math.min(h, 101);
            if (x >= 94 && x <= 96 && z >= 103) h = 99;                        // the way in
            return h;
        }
        // Planters south of the crane, clear of the truck's way.
        if (x >= 40 && x <= 51 && z >= 107 && z <= 110) return 100;
        // Low beds along the road's outer edge.
        if (z == 111 && (x >= 8 && x <= 13 || x >= 115 && x <= 124)) return 100;
        return 99;
    }

    private static boolean doorway(int x, int z, int wide) {
        if (z >= 120) for (int m : SOUTH) if (Math.abs(x - m) <= wide) return true;
        if (z <= 112) for (int m : NORTH) if (Math.abs(x - m) <= wide) return true;
        return false;
    }

    /** Where the other buildings hang their canopies and lamps, and the core's pillar: never touched. */
    private static boolean theirs(int x, int y, int z) {
        return x == 83 && z == 121 && y >= 100 || y >= 101 && y <= 104 && (z >= 120 || z <= 112) && doorway(x, z, 2);
    }

    private static boolean road(int x, int z) { return z >= 113 && z <= 119; }

    private static boolean track(int x, int z) { return (x == 34 || x == 37) && z >= 101 && z <= 112; }

    private static boolean yard(int x, int z) { return x >= 29 && x <= 52 && z <= 105; }

    private static boolean drain(int x, int z) { return z == 111 && x >= 54 && x <= 104; }

    private static boolean bridge(int x) { return x >= 58 && x <= 59 || x >= 75 && x <= 77 || x >= 85 && x <= 86 || x >= 94 && x <= 96; }

    /** How far a spot is from the middle of the side path it is on. */
    private static int sidePath(int x, int z) {
        int best = 99;
        if (z >= 119) for (int m : SOUTH) best = Math.min(best, Math.abs(x - m));
        if (z <= 113) for (int m : NORTH) best = Math.min(best, Math.abs(x - m));
        return best;
    }

    /** What the ground is covered with, on level 99 and on the tops of the terraces. */
    private static String surface(int x, int z, int y) {
        double w = Geode.wave(x * 1.3, z * 1.7, 1.3), v = Geode.wave(x * 2.1, z * 1.1, 4.4);
        if (rocky(x, z)) return v > 0.8 ? MOSS : w > 0.5 ? "minecraft:andesite" : w < -0.8 ? "minecraft:tuff" : "minecraft:stone";
        if (y == 99) {
            if (track(x, z)) return "minecraft:mud";
            // The side paths, from the road's middle rows to each door, edged in yellow.
            int side = sidePath(x, z);
            if (side <= 2) return side == 2 ? "minecraft:yellow_terracotta" : PALE;
            if (road(x, z)) {
                if (z == 113 || z == 119) return w > 0.7 ? COARSE : GRAVEL;
                if (w > 0.85) return v > 0.3 ? GRASS : v > -0.5 ? GRAVEL : COARSE;
                if (z == 116 && Math.floorMod(x, 7) < 3 && w < 0.5) return "minecraft:orange_terracotta";
                return w < -0.55 ? v > 0.2 ? "minecraft:mossy_stone_bricks" : "minecraft:cracked_stone_bricks" : v > 0.5 ? "minecraft:polished_andesite" : PALE;
            }
            if (x >= 94 && x <= 96 && z >= 103 && z <= 110 || x >= 58 && x <= 59 && z <= 110) return w > 0.8 ? GRAVEL : "minecraft:polished_andesite";
            if (yard(x, z)) return w > 0.75 ? MOSS : v > 0.7 ? v > 1.1 ? COARSE : GRAVEL : x == 35 || x == 52 ? "minecraft:yellow_terracotta" : "minecraft:light_gray_concrete";
            if (x >= 64 && x <= 88 && z <= 110) return padR(x, z) < 12.2 ? GRAVEL : w > 0.6 ? MOSS : v > 0.2 ? "minecraft:polished_andesite" : PALE;
            if (z == 112 || z == 120) return w > 0.4 ? COARSE : GRAVEL;
        }
        return v > 0.9 ? MOSS : v < -1.0 ? "minecraft:podzol" : w > 0.9 ? COARSE : w < -1.1 ? "minecraft:rooted_dirt" : GRASS;
    }

    private static String face(int x, int y, int z) {
        double w = Geode.wave(x * 1.5 + z, y * 2.2, 5.0);
        return w > 1.0 ? "minecraft:mossy_stone_bricks" : w < -1.25 ? "minecraft:cracked_stone_bricks" : PLATE;
    }

    private static void ground(Builder b, Kit c, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (!b.columnInChunk(x, z) || x == 83 && z == 121) continue;   // the core's pillar
            // Only a room check fills the open air with stone: take that away, and leave what the neighbours hung here.
            for (int y = 100; y <= 116; y++)
                if (b.inChunk(x, y, z) && b.level().getBlockState(b.world(x, y, z)).is(Blocks.INFESTED_DEEPSLATE)) c.set(x, y, z, "minecraft:air");
            int h = top(x, z);
            boolean rock = rocky(x, z);
            c.set(x, 97, z, "minecraft:stone").set(x, 98, z, "minecraft:dirt");
            if (drain(x, z)) {
                // An open stone channel; bridge plates where people cross, and a way out in every stretch of it.
                c.set(x, 97, z, "minecraft:stone_bricks").set(x, 98, z, "minecraft:water").set(x, 99, z, bridge(x) ? "minecraft:smooth_stone_slab[type=top]" : "minecraft:air");
                String out = x == 104 ? "east" : x == 54 || x == 60 || x == 78 || x == 87 || x == 97 ? "west" : null;
                if (out != null) c.set(x, 98, z, "minecraft:stone_brick_stairs[half=bottom,facing=" + out + "]");
                continue;
            }
            if (z == 111 && (x == 53 || x == 105)) {                               // the channel's gentle ends
                c.set(x, 99, z, "minecraft:stone_brick_stairs[half=bottom,facing=" + (x == 53 ? "west" : "east") + "]");
                continue;
            }
            if ((z == 110 || z == 112) && x >= 54 && x <= 104) c.set(x, 98, z, "minecraft:stone_bricks");
            int low = Math.min(Math.min(top(x - 1, z), top(x + 1, z)), Math.min(top(x, z - 1), top(x, z + 1)));
            for (int y = 99; y <= h; y++) {
                if (rock) c.set(x, y, z, y == h ? surface(x, z, y) : Geode.wave(x, y * 2 + z, 3.0) > 0.5 ? "minecraft:andesite" : "minecraft:stone");
                else if (y == h) c.set(x, y, z, h > 99 && low < h ? (Geode.wave(x * 2, z * 2, 0.2) > 0.9 ? MOSS : PALE) : surface(x, z, y));
                else c.set(x, y, z, y > low ? face(x, y, z) : "minecraft:dirt");
            }
            // A drop of more than two gets a rail.
            if (!rock && h - low > 2) c.set(x, h + 1, z, BARS);
        }
    }

    // ---------------------------------------------------------------- the landing pad

    private static void pad(Builder b, Kit c) {
        for (int x = 65; x <= 87; x++) for (int z = 88; z <= 110; z++) {
            double r = padR(x, z);
            if (r > 10.8) continue;
            String s = PLATE;
            if (r > 9.6) s = STEEL;
            else if (r > 7.2 && r <= 8.3) s = ORANGE;
            // The figure 2, north up for whoever walks in from the road.
            boolean two = x >= 74 && x <= 78 && (z == 95 || z == 99 || z == 103) || x == 78 && z > 95 && z < 99 || x == 74 && z > 99 && z < 103;
            boolean lamp = Math.abs(x - 76) == 4 && Math.abs(z - 99) == 4;
            // Four marks pointing in.
            boolean mark = r > 8.3 && r <= 9.6 && (x == 76 || z == 99);
            c.set(x, 99, z, lamp ? GLOW : two || mark ? ORANGE : s);
        }
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * (i + 0.5) / 6;
            c.set((int) Math.round(PX + 10.2 * Math.cos(a)), 99, (int) Math.round(PZ + 10.2 * Math.sin(a)), GLOW);
        }
        // Its sign, at the road's edge of it.
        c.set(70, 100, 110, PLATE).set(70, 101, 110, SLAB + "[type=bottom]");
        Lights.sign(c.to(70, 100, 111), "SHIP TWO/PARK HERE/MIND THE/FLOWERS. G.A.");
        c.fill(89, 100, 103, 89, 102, 104, PLATE);
        Props.draw("sweeping", Kit.at(b, 88, 100, 103, Direction.WEST), 1);
        // The paved path to the sun deck's stair, which starts just past it.
        for (int x = 72; x <= 75; x++) for (int z = 86; z <= 88; z++) {
            if (!b.columnInChunk(x, z)) continue;
            for (int y = 100; y <= 103; y++)
                if (b.inChunk(x, y, z) && b.level().getBlockState(b.world(x, y, z)).is(Blocks.INFESTED_DEEPSLATE)) c.set(x, y, z, "minecraft:air");
            c.set(x, 98, z, "minecraft:dirt").set(x, 99, z, x == 72 || x == 75 ? "minecraft:yellow_terracotta" : PALE);
        }
        for (int x : new int[]{71, 76}) c.fill(x, 99, 88, x, 101, 88, PLATE).set(x, 102, 88, ORANGE).set(x, 103, 88, LANTERN);
        Lights.sign(c.to(71, 101, 89), "SUN DECK/UP THE STEPS");
    }

    // ---------------------------------------------------------------- the retaining walls' steps and their vines

    private static void walls(Kit c) {
        String stairs = "minecraft:stone_brick_stairs[facing=north,half=bottom]";
        for (int x = 58; x <= 59; x++) c.set(x, 100, 106, stairs).set(x, 101, 101, stairs).set(x, 102, 95, stairs).set(x, 103, 91, stairs);
        for (int x = 94; x <= 96; x++) c.set(x, 100, 102, stairs).set(x, 101, 98, stairs).set(x, 102, 92, stairs);
        // Creepers down the faces that look south.
        for (int x = 54; x <= 110; x++) for (int z = 89; z <= 110; z++) {
            int h = top(x, z - 1), low = top(x, z);
            if (h <= low || rocky(x, z - 1) || x >= 58 && x <= 59 || x >= 94 && x <= 96 || x >= 64 && x <= 88) continue;
            if (Geode.wave(x * 2.3, z, 2.2) > 0.55) for (int y = Geode.wave(x * 5, z, 1.0) > 0 ? low + 1 : h; y <= h; y++) c.set(x, y, z, "minecraft:vine[north=true]");
        }
    }

    // ---------------------------------------------------------------- the gate

    private static void gate(Kit c) {
        for (int z : new int[]{111, 120}) {
            c.fill(1, 100, z, 2, 106, z + 1, PLATE);
            c.fill(1, 100, z, 2, 100, z + 1, STEEL).fill(1, 107, z, 2, 107, z + 1, ORANGE).fill(1, 104, z, 2, 104, z + 1, ORANGE);
            c.set(2, 108, z + 1, LANTERN);
        }
        // Lit while the reactor runs, and seen from the road.
        for (int z : new int[]{111, 114, 116, 118, 121}) c.shows(1, 108, z, com.tmac2k.allclear.cradle.CradlePlant.START, "minecraft:orange_stained_glass", "minecraft:shroomlight");
        c.fill(1, 106, 113, 2, 106, 119, ORANGE).fill(1, 107, 114, 2, 107, 118, PLATE);
        for (int z : new int[]{114, 118}) c.set(1, 105, z, "minecraft:lantern[hanging=true]");
        Lights.sign(c.to(0, 106, 116).turned(Rotation.CLOCKWISE_90), "CRADLE-01");
        Lights.sign(c.to(3, 106, 116).turned(Rotation.COUNTERCLOCKWISE_90), "CRADLE-01");
        // The barrier, left up.
        c.set(3, 100, 119, ORANGE).fill(3, 101, 119, 3, 104, 119, "minecraft:end_rod[facing=up]");
        // The intercom: its post, its button, its card and its lamp.
        c.fill(4, 100, 112, 6, 102, 112, PLATE).fill(4, 103, 112, 6, 103, 112, DARKSLAB + "[type=bottom]");
        c.shows(4, 103, 112, INTERCOM, "minecraft:redstone_lamp[lit=false]", "minecraft:redstone_lamp[lit=true]");
        c.set(4, 101, 113, "minecraft:polished_blackstone_button[face=wall,facing=south]").works(4, 101, 113, INTERCOM, How.PRESS);
        Lights.sign(c.to(4, 102, 113), "INTERCOM/ONE CLICK/PRESS BUTTON");
        Lights.sign(c.to(5, 102, 113), "EVERY BUILDING/HAS A LIFT TO/THE MAIN HALL");
        Lights.sign(c.to(6, 102, 113), "FROM THE HALL:/WEST: REACTOR/EAST:/TUNNELER");
        Lights.note(c.to(5, 101, 113), "Press once./Someone will/come.");
        Lights.note(c.to(6, 101, 113), "Press twice/and it will/be Sefa.");
        // Left open for the crew of the ship that did not come: the first page of the seven's story.
        c.lectern(0, 100, 112, Direction.WEST, Builder.book("Gate notice", "G.A.", "3 April. For the crew of ship two.\n\nForty-one of us left today. Seven have stayed to fill your hold. Drive straight through. The kettle is on.\n\nG.A."));
    }

    // ---------------------------------------------------------------- crane and containers

    /** A freight box, three high: dark corner posts, one colour, its doors at the far end of x or z. */
    private static void container(Kit c, int x0, int z0, int x1, int z1, int y, String colour) {
        c.fill(x0, y, z0, x1, y + 2, z1, colour);
        for (int x : new int[]{x0, x1}) for (int z : new int[]{z0, z1}) c.fill(x, y, z, x, y + 2, z, STEEL);
        boolean alongX = x1 - x0 > z1 - z0;
        for (int u = (alongX ? x0 : z0) + 2; u < (alongX ? x1 : z1); u += 2)
            for (int side : new int[]{alongX ? z0 : x0, alongX ? z1 : x1})
                c.set(alongX ? u : side, y + 1, alongX ? side : u, "createdeco:industrial_iron_sheet_metal|minecraft:iron_block");
        if (alongX) c.fill(x1, y, z0 + 1, x1, y + 1, z1 - 1, BARS);
        else c.fill(x0 + 1, y, z1, x1 - 1, y + 1, z1, BARS);
    }

    private static void containers(Kit c) {
        container(c, 32, 88, 39, 90, 100, PLATE);
        container(c, 33, 88, 40, 90, 103, ORANGE);
        container(c, 42, 88, 49, 90, 100, "minecraft:light_gray_concrete");
        container(c, 50, 93, 52, 101, 100, ORANGE);
        container(c, 50, 92, 52, 99, 103, PLATE);
        // The open one: bunks for a crew that slept where the freight was.
        c.fill(29, 100, 95, 33, 103, 102, PLATE);
        c.fill(29, 103, 95, 33, 103, 102, STEEL).fill(30, 103, 96, 32, 103, 102, PLATE);
        for (int x : new int[]{29, 33}) for (int z : new int[]{95, 102}) c.fill(x, 100, z, x, 103, z, STEEL);
        c.air(30, 100, 96, 32, 102, 102);
        c.fill(30, 99, 96, 32, 99, 103, "minecraft:polished_andesite");
        for (int z : new int[]{96, 99}) {
            c.fill(30, 100, z, 30, 100, z + 1, SLAB + "[type=bottom]").set(30, 101, z, "minecraft:white_carpet");
            c.fill(30, 102, z, 30, 102, z + 1, DARKSLAB + "[type=bottom]");
        }
        c.set(30, 101, 99, "minecraft:orange_carpet").set(30, 101, 100, "minecraft:orange_carpet").set(30, 101, 97, "minecraft:white_carpet");
        c.set(32, 100, 96, "create:cardboard_block|minecraft:brown_wool").set(32, 101, 96, LANTERN).set(32, 100, 97, CASE).set(32, 100, 99, "create:cardboard_block|minecraft:brown_wool");
        c.set(31, 102, 99, "minecraft:lantern[hanging=true]");
        // Its doors, swung back.
        c.fill(29, 100, 103, 29, 102, 103, ORANGE).fill(33, 100, 103, 33, 102, 103, ORANGE);
        Lights.sign(c.to(33, 102, 104), "NIGHT SHIFT/BUNKS");
        Lights.sign(c.to(44, 101, 91), "PARTS FOR/SHIP TWO");
    }

    private static void crane(Kit c) {
        for (int x : new int[]{37, 47}) {
            for (int z : new int[]{93, 99}) {
                c.set(x, 99, z, STEEL).fill(x, 100, z, x, 111, z, ORANGE).set(x, 100, z, STEEL);
            }
            c.fill(x, 111, 94, x, 111, 98, ORANGE).fill(x, 104, 94, x, 104, 98, GIRDERZ);
        }
        for (int z : new int[]{93, 99}) {
            c.fill(38, 111, z, 46, 111, z, ORANGE);
            for (int x : new int[]{38, 46}) c.set(x, 110, z, ORANGE);
        }
        c.fill(42, 111, 94, 42, 111, 98, STEEL).set(42, 112, 96, STEEL);
        c.set(42, 110, 96, STEEL).fill(40, 109, 96, 44, 109, 96, GIRDER).set(42, 109, 96, STEEL);
        for (int x : new int[]{40, 44}) c.fill(x, 106, 96, x, 108, 96, CHAIN);
        container(c, 39, 95, 45, 97, 103, ORANGE);
        // Floodlights under the top beam, and the beacon on top.
        for (int x : new int[]{39, 45}) for (int z : new int[]{93, 99}) c.set(x, 110, z, "minecraft:lantern[hanging=true]");
        c.set(37, 112, 93, LANTERN).set(47, 112, 99, LANTERN);
        // The driver's box, low on the near leg.
        c.set(48, 100, 99, DARKSLAB + "[type=top]").set(48, 101, 99, "minecraft:lightning_rod[facing=up]");
        Lights.sign(c.to(47, 102, 100), "GANTRY CRANE/PARKED LOADED");
    }

    private static void yardThings(Builder b, Kit c) {
        Props.draw("pallet", Kit.at(b, 42, 100, 91, Direction.SOUTH), 0);
        Props.draw("cable-drum", Kit.at(b, 33, 100, 91, Direction.SOUTH), 1);
        Props.draw("crate-stack", Kit.at(b, 46, 100, 91, Direction.SOUTH), 2);
        Props.draw("barrels", Kit.at(b, 49, 100, 103, Direction.NORTH), 1);
        // Something for the taps and the brooms to hang on.
        c.fill(47, 100, 104, 49, 101, 104, PLATE);
        Props.draw("pipe-rack", Kit.at(b, 43, 100, 105, Direction.NORTH), 0);
        c.set(38, 100, 101, "create:cardboard_block|minecraft:brown_wool").set(38, 101, 101, CASE).set(39, 100, 101, "create:cardboard_block|minecraft:brown_wool").set(38, 100, 102, "supplementaries:sack|minecraft:brown_wool");
        c.set(47, 100, 102, "chipped:metal_barrel[facing=up]|minecraft:cauldron").set(47, 101, 102, LANTERN);
    }

    // ---------------------------------------------------------------- the five finds

    private static void finds(Kit c) {
        // Lupe's banner, still folded, in its box.
        c.fill(63, 99, 105, 65, 99, 108, PALE);
        c.fill(63, 100, 105, 63, 100, 108, PLATE).set(63, 101, 105, LANTERN);
        c.set(64, 100, 105, STEEL).set(64, 100, 108, STEEL);
        c.set(64, 100, 107, "minecraft:orange_carpet");
        thing(c, 64, 100, 106, "minecraft:white_banner", 2, "WELCOME SHIP TWO");
        Lights.sign(c.to(64, 100, 109), "WELCOME/SHIP TWO");

        // Sefa's scarf, where the snowman stood.
        // Wound round the post, its long end hanging down the front.
        c.set(104, 101, 103, WALL).set(104, 102, 103, "minecraft:orange_wool").set(104, 103, 103, "minecraft:white_carpet");
        c.set(104, 102, 104, "minecraft:orange_wall_banner[facing=south]");
        thing(c, 105, 101, 103, "minecraft:coal", 1, "Two eyes, from January");
        thing(c, 103, 101, 104, "minecraft:stick", 1, "An arm");
        c.set(106, 101, 103, PLATE);
        Lights.sign(c.to(106, 101, 104), "SEFA'S SCARF/TOO GOOD FOR/A SNOWMAN");

        // Jun's bike, with the second seat.
        // Seen from the side: two round black wheels, the frame between them, two seats and the handlebar.
        c.fill(99, 99, 109, 104, 99, 109, PALE);
        for (int x : new int[]{99, 102}) {
            wheel(c, x, 100, "top", "east");
            wheel(c, x + 1, 100, "top", "west");
            wheel(c, x, 101, "bottom", "east");
            wheel(c, x + 1, 101, "bottom", "west");
        }
        c.set(101, 101, 109, "minecraft:end_rod[facing=east]");
        c.set(101, 102, 109, "minecraft:black_carpet").set(100, 102, 109, "minecraft:orange_carpet");
        c.set(102, 102, 109, "minecraft:lightning_rod[facing=up]");
        c.set(104, 100, 109, PLATE);
        Lights.sign(c.to(104, 100, 110), "BIKE, TWO SEATS/jun");

        // Cadi's capsule, its lid above the soil.
        c.set(92, 100, 107, "create:copper_casing|minecraft:copper_block").set(92, 101, 107, "minecraft:lightning_rod[facing=up]");
        c.set(91, 100, 107, PLATE);
        Lights.sign(c.to(91, 100, 108), "OPEN IN/FIFTY YEARS/NO PEEKING/CADI");
        c.set(90, 100, 108, "minecraft:potted_orange_tulip").set(93, 100, 107, "minecraft:potted_oxeye_daisy");

        // Wendell's tracks: they stop where the road's gravel starts.
        c.set(36, 100, 106, PLATE).set(36, 101, 106, LANTERN);
        Lights.sign(c.to(36, 100, 107), "TYRE TRACKS/THE TRUCKS/3 APRIL");
    }

    /** A quarter of a bike's wheel: a stair whose missing corner rounds it off. */
    private static void wheel(Kit c, int x, int y, String half, String facing) {
        c.set(x, y, 109, "minecraft:polished_blackstone_stairs[half=" + half + ",facing=" + facing + ",shape=straight]");
    }

    /** Something lying there with a name to be read when looked at. */
    private static void thing(Kit c, int x, int y, int z, String item, int spin, String name) {
        var p = c.spot(x, y, z);
        ItemStack stack = Kit.item(item);
        if (stack.isEmpty() || !c.b.inChunk(p.getX(), p.getY(), p.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(c.b.level().getLevel(), c.b.world(p.getX(), p.getY(), p.getZ()), Direction.UP);
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        c.b.level().addFreshEntity(f);
    }

    // ---------------------------------------------------------------- lamps and signposts

    /** {x, z, which kind}. No two sides of the road keep the same step. */
    private static final int[][] POSTS = {{8, 112, 0}, {13, 120, 1}, {32, 112, 2}, {28, 120, 0}, {49, 120, 2}, {53, 112, 0}, {74, 120, 1},
            {80, 112, 2}, {97, 120, 0}, {99, 112, 1}, {122, 120, 2}, {121, 112, 0}, {143, 120, 1}, {138, 112, 2}};

    private static void lamps(Kit c, int x0, int x1) {
        for (int[] p : POSTS) {
            int x = p[0], z = p[1];
            if (x < x0 || x > x1) continue;
            int y = top(x, z) + 1;
            c.set(x, y - 1, z, STEEL);
            switch (p[2]) {
                case 0 -> c.fill(x, y, z, x, y + 2, z, WALL).set(x, y + 3, z, LANTERN);
                case 1 -> c.set(x, y, z, STEEL).fill(x, y + 1, z, x, y + 3, z, ORANGE).set(x, y + 4, z, GLOW).set(x, y + 5, z, DARKSLAB + "[type=bottom]");
                default -> c.fill(x, y, z, x, y + 3, z, BARS).set(x, y + 4, z, STEEL).set(x + 1, y + 4, z, STEEL).set(x + 1, y + 3, z, "minecraft:lantern[hanging=true]");
            }
        }
        // Low lamps in the gardens.
        for (int[] p : new int[][]{{56, 108}, {62, 99}, {55, 92}, {93, 100}, {99, 95}, {106, 108}, {90, 91}, {103, 98}, {45, 108}})
            if (p[0] >= x0 && p[0] <= x1) {
                int y = top(p[0], p[1]) + 1;
                c.set(p[0], y, p[1], WALL).set(p[0], y + 1, p[1], LANTERN);
            }
    }

    /** A small post at each branch, beside the side path: the building's name, facing the road. {x, z of the post}. */
    private static final int[][] BRANCH = {{21, 111}, {127, 111}, {22, 121}, {43, 121}, {66, 121}, {89, 121}, {112, 121}, {139, 121}};
    private static final String[] BUILDING = {"CONTROL TOWER", "ORE WORKS", "POWER HOUSE", "LIVING QUARTERS", "GREENHOUSE", "CORE LIBRARY", "TEST BAY", "STORAGE HALL"};

    private static void signposts(Kit c, int x0, int x1) {
        for (int i = 0; i < BRANCH.length; i++) {
            int x = BRANCH[i][0], z = BRANCH[i][1];
            if (x < x0 || x > x1) continue;
            c.fill(x, 100, z, x, 101, z, PLATE).set(x, 102, z, ORANGE);
            if (z == 111) Lights.sign(c.to(x, 101, 112), BUILDING[i]);
            else Lights.sign(c.to(x, 101, 120).turned(Rotation.CLOCKWISE_180), BUILDING[i]);
        }
    }

    /** The road's east end, under the mountain, and the goods left at the ends: blocks only, these are drawn twice. */
    private static void ends(Kit c) {
        for (int z : new int[]{112, 120}) {
            int y = top(147, z) + 1;
            c.fill(147, y, z, 147, 103, z, ORANGE).set(147, 104, z, LANTERN);
        }
        Lights.sign(c.to(146, 102, 112).turned(Rotation.CLOCKWISE_90), "TO THE/MOUNTAIN");
        String carton = "create:cardboard_block|minecraft:brown_wool", barrel = "chipped:metal_barrel[facing=up]|minecraft:cauldron";
        c.fill(124, 100, 120, 126, 100, 120, DARKSLAB + "[type=top]").fill(124, 101, 120, 125, 101, 120, carton).set(124, 102, 120, carton);
        c.set(134, 100, 111, barrel).set(134, 100, 112, barrel).set(134, 101, 111, barrel).set(135, 100, 111, carton);
    }

    // ---------------------------------------------------------------- benches, beds

    private static void gardens(Builder b, Kit c) {
        String chair = "bits_n_bobs:%s_chair[facing=%s]|allclear:hull_plate_dark_slab";
        // Seats facing the pad.
        for (int z : new int[]{101, 102, 103}) c.set(91, 101, z, chair.formatted(z == 102 ? "orange" : "white", "east"));
        // Two on the bank, looking over its rail at the pad.
        for (int z : new int[]{96, 97}) c.set(62, top(62, z) + 1, z, chair.formatted("white", "east"));
        c.set(87, 100, 96, chair.formatted("orange", "east"));
        c.set(44, 101, 107, chair.formatted("orange", "north")).set(47, 101, 107, chair.formatted("white", "north"));
        // A case somebody left on top of the bank.
        c.set(60, top(60, 90) + 1, 90, CASE);
        // Fallen stones under the rock.
        for (int[] p : new int[][]{{98, 99}, {100, 93}, {97, 90}, {104, 101}, {145, 112}, {142, 120}}) {
            int y = top(p[0], p[1]) + 1;
            c.set(p[0], y, p[1], "minecraft:mossy_cobblestone");
        }
    }

    // ---------------------------------------------------------------- trees

    /** {x, z, kind (0 oak, 1 birch, 2 spruce), trunk}. */
    private static final int[][] TREES = {{100, 105, 0, 6}, {56, 97, 0, 5}, {107, 92, 2, 5}, {92, 94, 0, 5}, {61, 91, 2, 8}, {62, 101, 1, 5},
            {108, 103, 1, 6}, {99, 90, 2, 7}, {55, 109, 1, 4}, {89, 90, 1, 5}, {29, 110, 1, 5}, {31, 108, 2, 6},
            {10, 111, 1, 4}, {-2, 121, 2, 6}, {26, 121, 0, 4}, {117, 111, 0, 4}, {123, 121, 1, 5}, {146, 111, 2, 4},
            {52, 121, 1, 4}, {71, 121, 0, 4}, {94, 121, 1, 5}, {128, 121, 0, 4}, {141, 111, 1, 4}};

    private static void leaf(Kit c, int x, int y, int z, String kind) {
        if (y > 115 || y < 101 || z < 88 || z > 121 || x < -4 || x > 148 || (x < 29 || x > 110) && z < 111) return;
        if (theirs(x, y, z) || padR(x, z) < 11.5 || x >= 29 && x <= 52 && z <= 104 || y <= top(x, z) || road(x, z) && y < 104) return;
        c.set(x, y, z, "minecraft:" + kind + "_leaves[persistent=true]");
    }

    /** A rough round of leaves. */
    private static void puff(Kit c, int x, int y, int z, int r, String kind) {
        for (int i = -r; i <= r; i++) for (int k = -r; k <= r; k++) {
            if (Math.abs(i) == r && Math.abs(k) == r) continue;
            if (r > 1 && Math.abs(i) + Math.abs(k) == 2 * r - 1 && Math.floorMod(x + i * 3 + z + k * 5 + y, 3) == 0) continue;
            leaf(c, x + i, y, z + k, kind);
        }
    }

    private static void trees(Kit c, int x0, int x1) {
        for (int[] t : TREES) {
            int x = t[0], z = t[1], h = t[3];
            if (x < x0 || x > x1) continue;
            int y = top(x, z) + 1, up = y + h;
            String kind = t[2] == 0 ? "oak" : t[2] == 1 ? "birch" : "spruce";
            if (t[2] == 0) {
                // Broad, with a limb on the big ones.
                int r = h > 4 ? 3 : 2;
                puff(c, x, up - 2, z, r - 1, kind);
                puff(c, x, up - 1, z, r, kind);
                puff(c, x, up, z, r, kind);
                puff(c, x + 1, up + 1, z, r - 1, kind);
                leaf(c, x, up + 2, z, kind);
                if (h > 4) {
                    puff(c, x - 3, up - 2, z + 1, 1, kind);
                    c.set(x - 1, up - 3, z, "minecraft:oak_log[axis=x]").set(x - 2, up - 2, z, "minecraft:oak_log[axis=x]");
                }
            } else if (t[2] == 1) {
                puff(c, x, up - 2, z, 2, kind);
                puff(c, x, up - 1, z, 2, kind);
                puff(c, x, up, z, 1, kind);
                puff(c, x, up + 1, z, 1, kind);
                leaf(c, x, up + 2, z, kind);
            } else {
                for (int v = 2; y + v < up; v++) puff(c, x, y + v, z, v % 2 == 0 ? (h > 6 && v < 5 ? 3 : 2) : 1, kind);
                puff(c, x, up, z, 1, kind);
                leaf(c, x, up + 1, z, kind);
                leaf(c, x, up + 2, z, kind);
            }
            c.set(x, y - 1, z, "minecraft:rooted_dirt").fill(x, y, z, x, Math.min(up, 115) - (t[2] == 2 ? 1 : 0), z, "minecraft:" + kind + "_log[axis=y]");
        }
        // Bushes: low clumps of leaves where nobody walks.
        for (int[] p : new int[][]{{54, 100}, {57, 105}, {62, 109}, {91, 97}, {98, 108}, {110, 109}, {92, 89}, {104, 95}, {53, 110}, {6, 121}, {33, 121}, {56, 120}, {104, 121}, {116, 121}}) {
            int x = p[0], z = p[1];
            if (x < x0 || x > x1 || doorway(x, z, 3)) continue;
            int y = top(x, z) + 1;
            String kind = (x + z) % 2 == 0 ? "azalea" : "oak";
            c.set(x, y - 1, z, MOSS).set(x, y, z, "minecraft:" + kind + "_leaves[persistent=true]");
            if ((x + z) % 3 != 0) c.set(x + 1, y - 1, z, MOSS).set(x + 1, y, z, "minecraft:" + kind + "_leaves[persistent=true]");
        }
    }

    // ---------------------------------------------------------------- long grass, ferns and flowers

    private static final String[] FLOWERS = {"oxeye_daisy", "dandelion", "cornflower", "orange_tulip", "azure_bluet", "white_tulip"};

    /** On whatever soil is there, wherever nothing stands yet. */
    private static void growth(Kit c, int x0, int z0, int x1, int z1) {
        Builder b = c.b;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (!b.columnInChunk(x, z) || doorway(x, z, 2) || padR(x, z) < 12.2 || drain(x, z)) continue;
            // Room to see the scarf and the bike.
            if (x >= 103 && x <= 106 && z >= 102 && z <= 105 || x >= 99 && x <= 104 && z >= 108 && z <= 110) continue;
            int y = top(x, z) + 1;
            if (!b.inChunk(x, y, z)) continue;
            var soil = b.level().getBlockState(b.world(x, y - 1, z));
            if (!b.level().getBlockState(b.world(x, y, z)).isAir()) continue;
            int n = c.roll(x, y, z, 11, 100);
            if (soil.is(Blocks.SMOOTH_STONE) || soil.is(Blocks.STONE_BRICKS) || soil.is(Blocks.LIGHT_GRAY_CONCRETE)) {
                // Moss creeping over old concrete.
                if (Geode.wave(x * 2.6, z * 2.9, 0.9) > 0.7 && n < 55 && !road(x, z)) c.set(x, y, z, "minecraft:moss_carpet");
                continue;
            }
            if (!(soil.is(Blocks.GRASS_BLOCK) || soil.is(Blocks.MOSS_BLOCK) || soil.is(Blocks.PODZOL) || soil.is(Blocks.COARSE_DIRT) || soil.is(Blocks.ROOTED_DIRT))) continue;
            if (road(x, z)) {
                if (n < 60) c.set(x, y, z, "minecraft:short_grass");
                continue;
            }
            if (x >= 88 && x <= 91 && z >= 95 && z <= 106) {
                if (n < 12) c.set(x, y, z, "minecraft:short_grass");
                continue;   // the seats look over this edge at the pad
            }
            if (n < 30) c.set(x, y, z, "minecraft:short_grass");
            else if (n < 42) c.set(x, y, z, "minecraft:fern");
            else if (n < 54 && !theirs(x, y + 1, z) && b.level().getBlockState(b.world(x, y + 1, z)).isAir()) {
                String tall = n < 50 ? "minecraft:tall_grass" : "minecraft:large_fern";
                c.set(x, y, z, tall + "[half=lower]").set(x, y + 1, z, tall + "[half=upper]");
            } else if (n < 62) c.set(x, y, z, "minecraft:" + FLOWERS[Math.floorMod((x / 4) + (z / 3), FLOWERS.length)]);
            else if (n < 67) c.set(x, y, z, "minecraft:azalea");
            else if (n < 74) c.set(x, y, z, "minecraft:moss_carpet");
        }
    }
}
