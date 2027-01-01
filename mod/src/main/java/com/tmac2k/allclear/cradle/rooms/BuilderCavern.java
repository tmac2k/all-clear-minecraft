package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Rotation;

/**
 * C4, Builder Cavern and pit. Its card is in docs/cradle/rooms.md. A rock dome under four orange arches, and in it a
 * straight pit 32 across down to y -63 for the player's own Builder. The way in is from the west, into a viewing bay two
 * under the hall floor, so that one looks over the rail and down into the pit. Deck north-west, chest wall north, old
 * hand diggings south, lookout east. Everything is in the lab's own coordinates.
 */
public final class BuilderCavern {
    private static final String ON = "C4:rings";
    private static final String ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark", IRON = "create:industrial_iron_block", PLATE = "allclear:hull_plate|minecraft:white_concrete",
            AIR = "minecraft:air", POST = "minecraft:polished_blackstone_wall",
            GIRDER = "create:metal_girder[axis=y]|minecraft:iron_bars", GLOW = "minecraft:ochre_froglight", DEEPGLOW = "minecraft:shroomlight", SOCKET = "minecraft:smooth_basalt",
            YELLOW = "minecraft:yellow_concrete", SEAT = "bits_n_bobs:orange_chair[facing=west]|allclear:hull_plate_dark_slab",
            LAMP = "createdeco:yellow_industrial_iron_lamp", STRIP = "allclear:light_strip_orange", WARM = "allclear:light_strip_warm_white",
            STEP = "minecraft:polished_deepslate_stairs[half=bottom,facing=";
    private static final String BARS_X = "minecraft:iron_bars[east=true,west=true]", BARS_Z = "minecraft:iron_bars[north=true,south=true]",
            FAR_X = "createdeco:industrial_iron_bars[east=true,west=true]|minecraft:iron_bars[east=true,west=true]", FAR_Z = "createdeco:industrial_iron_bars[north=true,south=true]|minecraft:iron_bars[north=true,south=true]",
            POST_X = "minecraft:polished_blackstone_wall[east=low,west=low]", POST_Z = "minecraft:polished_blackstone_wall[north=low,south=low]";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(337, 64, 116)
            .clear(315, -63, 100, 346, 69, 131, "the pit the Builder digs")
            .clear(307, 70, 111, 307, 80, 121, "the tunnel mouth: a doorway, not a wall")
            .clear(310, 68, 111, 313, 68, 121, "the viewing bay at the head of the pit")
            .clear(315, 70, 95, 346, 70, 97, "the north walk along the rim").clear(348, 70, 95, 351, 70, 109, "the east walk, north of the lookout")
            .clear(348, 70, 123, 351, 70, 135, "the east walk, south of the lookout").clear(315, 70, 133, 346, 70, 133, "the south walk")
            .target("viewing bay", 312, 68, 116).target("deck", 312, 72, 105).target("chest wall", 325, 70, 95).target("lookout", 350, 71, 116)
            .target("diggings", 330, 70, 134).target("south walk", 340, 70, 133).target("bottom of the pit", 317, -63, 116)
            .allow("functionalstorage:framed_1")
            .view("rim", 313, 68, 116, 338, 52, 116).view("deck", 311, 72, 106, 309, 71, 101).view("lookout", 350, 71, 113, 318, 69, 118)
            .view("chests", 329, 70, 98, 325, 71, 92).view("pit", 316, 70, 101, 338, 20, 124);

    private BuilderCavern() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        mass(b, h);
        walks(h);
        pit(h);
        bay(h);
        arches(h);
        deck(b, h);
        chests(h);
        diggings(b, h);
        lookout(b, h);
        corners(b, h);
        finds(h);
        air(h);
    }

    // ---------------------------------------------------------------- the rock

    private static boolean pitColumn(int x, int z) { return x >= 315 && x <= 346 && z >= 100 && z <= 131; }

    /** Whether the rock of the walls and the dome comes this far in. */
    private static boolean isRock(Kit h, int x, int y, int z) {
        int e = Math.min(Math.min(x - 307, 354 - x), Math.min(z - 92, 139 - z));
        // The bumps go by the place along the nearest wall, so that no lump of rock hangs by itself.
        boolean ew = Math.min(x - 307, 354 - x) < Math.min(z - 92, 139 - z);
        int along = ew ? z : x, side = ew ? (x < 330 ? 0 : 1) : (z < 115 ? 2 : 3);
        double up = y < 82 ? 0 : Math.pow((y - 81) / 18.0, 1.7) * 19;
        int hump = h.roll(Math.floorDiv(along + y / 3, 3), y / 3, side, 41, 3) + (h.roll(along / 2, y / 2, side, 42, 4) == 0 ? 1 : 0);
        int d = 1 + hump + (y <= 71 ? 1 : 0);
        // The way in stays open; the deck, the chest wall and what stands on the walls have a flat back.
        if (x <= 312 && z >= 108 && z <= 124 && y <= 80) d = 0;
        else if (x <= 313 && z >= 98 && z <= 110 && y <= 78) d = Math.min(d, 1);
        else if (z <= 99 && x >= 312 && x <= 346 && y <= 77) d = Math.min(d, 1);
        else if (x == 354 && y <= 76 || y <= 74 && x > 350) d = Math.min(d, 1);
        else if (y <= 74) d = Math.min(d, 2);
        // Behind the feet of the arches, three corners are filled with rock; the fourth holds the switchboard.
        int a = Math.min(x - 307, 354 - x), c = Math.min(z - 92, 139 - z);
        if (y <= 90 && a + c <= 5 && !(x < 330 && z < 115)) return true;
        return e < d + (int) up;
    }

    private static String rock(Kit h, int x, int y, int z) {
        int k = h.roll(Math.floorDiv(x + z + y / 2, 4), y / 3, Math.floorDiv(x - z, 5), 43, 10);
        return k < 4 ? "minecraft:deepslate" : k < 7 ? "minecraft:tuff" : k < 9 ? "minecraft:andesite" : "minecraft:smooth_basalt";
    }

    /** The layers of the pit's walls, the same all round so that they read as beds of rock. */
    private static String strata(Kit h, int x, int y, int z) {
        int v = y + h.roll((x + z) / 6, 0, 0, 44, 2);
        if (v > 50) return new String[]{"minecraft:stone", "minecraft:stone", "minecraft:andesite", "minecraft:stone", "minecraft:tuff"}[Math.floorMod(v / 3, 5)];
        if (v > 8) return new String[]{"minecraft:andesite", "minecraft:tuff", "minecraft:stone", "minecraft:tuff"}[Math.floorMod(v / 4, 4)];
        return new String[]{"minecraft:deepslate", "minecraft:deepslate", "minecraft:tuff", "minecraft:deepslate", "minecraft:smooth_basalt"}[Math.floorMod(v / 4, 5)];
    }

    /** Hall and pit in one pass, each column once. */
    private static void mass(Builder b, Kit h) {
        for (int x = 306; x <= 355; x++) for (int z = 91; z <= 140; z++) {
            if (!b.columnInChunk(x, z)) continue;
            boolean pit = pitColumn(x, z), hall = x >= 307 && x <= 354 && z >= 92 && z <= 139;
            if (x >= 314 && x <= 347 && z >= 99 && z <= 132) {
                for (int y = -64; y <= 65; y++) h.set(x, y, z, !pit ? strata(h, x, y, z) : y == -64 ? "minecraft:tuff" : AIR);
            }
            for (int y = 66; y <= 100; y++) {
                if (y <= 69) h.set(x, y, z, pit ? AIR : strata(h, x, y, z));
                else h.set(x, y, z, !hall || y == 100 || isRock(h, x, y, z) ? rock(h, x, y, z) : AIR);
            }
        }
    }

    /** Plate near the tunnel, bare rock floor towards the back. */
    private static void walks(Kit h) {
        for (int x = 307; x <= 354; x++) for (int z = 92; z <= 139; z++) {
            if (pitColumn(x, z)) continue;
            int reach = x + h.roll(x / 2, 0, z / 2, 45, 4);
            String s = reach < 325 ? (x % 5 == 0 || z % 5 == 0 ? DARK : IRON) : reach < 337 ? "minecraft:polished_andesite" : h.roll(x / 3, 1, z / 3, 46, 3) == 0 ? "minecraft:tuff" : "minecraft:smooth_basalt";
            h.set(x, 69, z, s);
        }
        // Lamps let into the walks.
        for (int x = 318; x <= 344; x += 6) h.set(x, 69, 96, WARM + "[facing=up,across=true]").set(x, 69, 133, WARM + "[facing=up,across=true]");
        for (int z = 96; z <= 136; z += 6) h.set(350, 69, z, WARM + "[facing=up,across=false]");
    }

    // ---------------------------------------------------------------- the pit

    private static void pit(Kit h) {
        // The lit orange lip: two courses of orange, a strip in every third block.
        for (int i = 0; i < 34; i++) {
            lip(h, 314 + i, 99, "south", i);
            lip(h, 314 + i, 132, "north", i);
            lip(h, 347, 99 + i, "west", i);
            if (99 + i < 110 || 99 + i > 122) lip(h, 314, 99 + i, "east", i);
        }
        // The rail round it, thin, with a post every fourth.
        for (int x = 314; x <= 347; x++) {
            h.set(x, 70, 99, x % 4 == 2 ? POST_X : FAR_X);
            h.set(x, 70, 132, x % 4 == 2 ? POST_X : FAR_X);
        }
        for (int z = 100; z <= 131; z++) {
            h.set(347, 70, z, z % 4 == 3 ? POST_Z : FAR_Z);
            if (z < 110 || z > 122) h.set(314, 70, z, z % 4 == 3 ? POST_Z : BARS_Z);
        }
        // Rings of lamps every ten down: fewer burn by themselves the deeper one looks; the lever lights the rest.
        for (int k = 0; k < 13; k++) {
            int y = 65 - 10 * k, step = k < 4 ? 8 : 16;
            String glow = k < 5 ? GLOW : DEEPGLOW;
            for (int i = 0; i < 32; i++) for (int[] p : new int[][]{{315 + i, 99}, {315 + i, 132}, {314, 100 + i}, {347, 100 + i}}) {
                if (i % 4 != 2) h.set(p[0], y - 1, p[1], "minecraft:polished_deepslate").set(p[0], y, p[1], "minecraft:polished_deepslate");
                else if (i % step == 2) h.set(p[0], y, p[1], glow);
                else h.shows(p[0], y, p[1], ON, SOCKET, glow);
            }
        }
        // The ladder, the whole depth, under the gap in the rail; ledges to rest on every ten.
        h.fill(314, -63, 116, 314, 67, 116, IRON);
        h.fill(315, -63, 116, 315, 67, 116, "createdeco:industrial_iron_ladder[facing=east]|minecraft:ladder[facing=east]");
        for (int y = 57; y >= -53; y -= 10) {
            h.fill(315, y, 117, 316, y, 118, "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]");
            h.set(315, y, 117, DARK);
            h.set(316, y + 1, 117, BARS_Z).set(316, y + 1, 118, "minecraft:iron_bars[north=true,west=true]").set(315, y + 1, 118, BARS_X);
            h.set(314, y + 2, 117, GLOW);
        }
        h.set(314, 64, 117, GLOW);
        // Lamps set in the bottom, a small warm field seen from above.
        for (int x : new int[]{320, 330, 341}) for (int z : new int[]{105, 115, 126}) h.set(x, -64, z, DEEPGLOW);
    }

    private static void lip(Kit h, int x, int z, String face, int i) {
        h.set(x, 69, z, ORANGE).set(x, 68, z, i % 3 == 1 ? STRIP + "[facing=" + face + ",across=" + (face.equals("north") || face.equals("south")) + "]" : ORANGE);
    }

    // ---------------------------------------------------------------- the way in

    /** Two steps down from the door to a bay at the pit's head, so that one looks over the edge. */
    private static void bay(Kit h) {
        for (int z = 111; z <= 121; z++) {
            h.set(309, 69, z, STEP + "west]");
            h.set(310, 69, z, AIR).set(310, 68, z, STEP + "west]");
        }
        h.fill(310, 70, 111, 310, 70, 121, AIR);
        for (int z = 110; z <= 122; z++) {
            h.fill(311, 68, z, 314, 69, z, AIR).fill(311, 67, z, 314, 67, z, z % 5 == 1 ? DARK : IRON);
            h.set(314, 67, z, ORANGE).set(314, 66, z, z % 3 == 1 ? STRIP + "[facing=east,across=false]" : ORANGE);
        }
        h.fill(309, 67, 110, 313, 69, 110, DARK).fill(309, 67, 122, 314, 69, 122, DARK);
        // Stairs back up to the south walk.
        for (int x = 312; x <= 313; x++) {
            h.set(x, 68, 122, STEP + "south]").set(x, 69, 122, AIR);
            h.set(x, 69, 123, STEP + "south]");
        }
        // The rail: open for the ladder, one wide.
        for (int z = 111; z <= 121; z++) if (z != 116) h.set(314, 68, z, BARS_Z);
        h.set(314, 68, 122, BARS_Z);
        for (int x = 309; x <= 314; x++) h.set(x, 70, 110, BARS_X);
        for (int x = 309; x <= 311; x++) h.set(x, 70, 122, BARS_X);
        h.set(314, 70, 122, POST_Z).set(314, 70, 123, POST_Z);
        h.fill(311, 67, 116, 313, 67, 116, YELLOW);
        h.set(313, 67, 114, WARM + "[facing=up,across=false]").set(313, 67, 119, WARM + "[facing=up,across=false]");
        // The room's name, beside the way in.
        h.fill(308, 70, 123, 308, 72, 123, DARK);
        Lights.sign(h.to(308, 71, 122).turned(Rotation.CLOCKWISE_180), "BUILDER PIT/MIND THE EDGE");
        standing(h, 308, 70, 111, 4, "MACHINE DECK/LEFT, UP/THE STEPS");
        h.set(308, 73, 123, LAMP + "[facing=up,lit=true,inverted=true]|minecraft:lantern");
        standing(h, 313, 68, 112, 12, "LADDER DOWN/AT THE GAP");
        standing(h, 313, 68, 120, 12, "SHOUT HELLO/IF IT ANSWERS/FIRST, RUN");
    }

    private static void standing(Kit h, int x, int y, int z, int rot, String text) {
        h.set(x, y, z, "farmersdelight:black_canvas_sign[rotation=" + rot + "]|minecraft:dark_oak_sign[rotation=" + rot + "]").write(x, y, z, text, DyeColor.ORANGE, true);
    }

    // ---------------------------------------------------------------- the arches

    private static void arches(Kit h) {
        double cx = 330.5, cz = 115.5;
        for (int[] c : new int[][]{{309, 94}, {351, 94}, {309, 136}, {351, 136}}) {
            double dx = c[0] + 0.5 - cx, dz = c[1] + 0.5 - cz, len = Math.hypot(dx, dz), ux = dx / len, uz = dz / len;
            for (int i = 0; i <= 90; i++) {
                double a = i / 90.0 * Math.PI / 2, r = 7 + (len - 7) * Math.cos(a);
                int x = (int) Math.floor(cx + ux * r), z = (int) Math.floor(cz + uz * r), y = 70 + (int) Math.round(26 * Math.sin(a));
                h.fill(x, y, z, x + 1, y + 1, z + 1, ORANGE);
                if (i % 18 == 9) h.set(x, y - 1, z, DARK).set(x, y - 2, z, "minecraft:lantern[hanging=true]");
            }
            h.fill(c[0] - 1, 70, c[1] - 1, c[0] + 2, 70, c[1] + 2, DARK);
        }
        for (int x = 321; x <= 340; x++) for (int z = 106; z <= 125; z++) {
            double r = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
            if (r < 6 || r > 8.2) continue;
            h.set(x, 96, z, ORANGE).set(x, 97, z, ORANGE);
            if ((x + z) % 5 == 0) h.set(x, 95, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
        }
        for (int[] o : new int[][]{{323, 115}, {337, 115}, {330, 108}, {330, 122}}) h.fill(o[0], 98, o[1], o[0], 99, o[1], "minecraft:chain[axis=y]");
    }

    // ---------------------------------------------------------------- the control deck

    private static void deck(Builder b, Kit h) {
        for (int x = 308; x <= 313; x++) for (int z = 100; z <= 108; z++) {
            h.set(x, 71, z, x == 313 || z == 108 ? ORANGE : IRON);
            h.set(x, 70, z, (x == 313 || x == 308) && z % 4 == 0 ? GIRDER : DARK);
        }
        // Steps up from the door's side, and down to the north walk.
        for (int x = 308; x <= 309; x++) {
            h.set(x, 70, 110, STEP + "north]");
            h.set(x, 70, 109, DARK).set(x, 71, 109, STEP + "north]");
            h.set(x, 70, 98, STEP + "south]");
            h.set(x, 70, 99, DARK).set(x, 71, 99, STEP + "south]");
        }
        // Glass rail on the sides that look over the hall and the pit.
        for (int z = 100; z <= 108; z++) h.set(313, 72, z, z % 4 == 0 ? POST : "create:framed_glass_pane|minecraft:glass_pane");
        for (int x = 310; x <= 312; x++) h.set(x, 72, 108, "create:framed_glass_pane|minecraft:glass_pane");
        // The one square, framed in yellow: the Builder on it, its chest on top (it gives to a chest above or below it, never beside it).
        for (int x = 309; x <= 311; x++) for (int z = 100; z <= 102; z++) h.set(x, 71, z, x == 310 && z == 101 ? PLATE : YELLOW);
        standing(h, 308, 72, 101, 12, "1. BUILDER/ON THE WHITE/SQUARE. ANY/DAY NOW. G.A.");
        standing(h, 308, 72, 102, 12, "2. A CHEST/ON TOP OF IT,/NOT BESIDE IT");
        standing(h, 308, 72, 103, 12, "3. QUARRY CARD/INTO THE/BUILDER. IT/SETS THE AREA");
        // Power corner: an empty cell against the builder's spot, and the cable's end running to it from the wall.
        h.set(311, 72, 101, "powah:energy_cell_basic|minecraft:redstone_block");
        h.set(312, 72, 101, "minecraft:chain[axis=x]");
        standing(h, 312, 72, 100, 0, "POWER PORT/EMPTY CELL:/FEED IT FROM/YOUR PLANT");
        // The switch on its own post, yellow under it.
        h.fill(311, 71, 106, 312, 71, 107, YELLOW);
        h.set(312, 72, 107, IRON).set(312, 73, 107, "minecraft:lever[face=floor,facing=east]").works(312, 73, 107, ON, How.FLIP);
        standing(h, 311, 72, 107, 4, "RING LAMPS/ONE LEVER/LIGHTS THEM/ALL");
        // What to craft, shown.
        Works.sample(h.to(312, 72, 105), "rftoolsbuilder:builder", true);
        Works.sample(h.to(312, 72, 103), "rftoolsbuilder:shape_card_quarry", true, false);
        // The west wall of the deck: plate, a console, the plans.
        h.fill(307, 70, 100, 307, 75, 108, DARK).fill(307, 73, 100, 307, 73, 108, ORANGE).fill(307, 74, 101, 307, 74, 107, PLATE);
        for (int z : new int[]{101, 104, 107}) h.set(308, 74, z, LAMP + "[facing=east,lit=true,inverted=true]|minecraft:lantern");
        for (int z : new int[]{99, 102, 105}) h.fill(308, 75, z, 308, 79, z, GIRDER);
        h.set(308, 72, 104, "create:display_board|minecraft:observer[facing=east]").set(308, 72, 107, "create:nixie_tube|minecraft:redstone_lamp").set(308, 72, 106, "bits_n_bobs:orange_chair[facing=east]|allclear:hull_plate_dark_slab");
        h.lectern(308, 72, 108, Direction.EAST, book("Pit works", "G.A.", "Pit works, stage one. Approved 1 March, G.A. Checked, T. Start date: when ship two brings the Builder."));
        Lights.note(Kit.at(b, 308, 73, 100, Direction.EAST), "START DATE:");
    }

    private static ItemStack book(String title, String by, String text) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), by, 0, List.of(Filterable.passThrough(Component.literal(text))), true));
        return book;
    }

    // ---------------------------------------------------------------- the chest wall

    private static void chests(Kit h) {
        h.fill(316, 70, 92, 340, 75, 92, DARK).fill(316, 74, 92, 340, 74, 92, PLATE).fill(316, 75, 92, 340, 75, 92, ORANGE);
        String[] names = {"COBBLE", "ORE", "DEEP ORE", "KEEP"};
        for (int i = 0; i < 4; i++) {
            int x = 318 + 6 * i;
            for (int u = 0; u < 3; u++) for (int v = 0; v < 3; v++) Works.drawer(h.to(x + u, 70 + v, 93), 1, false);
            Lights.sign(h.to(x + 1, 73, 93), names[i]);
            h.fill(x - 1, 70, 93, x - 1, 74, 93, GIRDER);
            h.set(x + 1, 75, 93, LAMP + "[facing=south,lit=true,inverted=true]|minecraft:lantern");
            h.fill(x, 69, 94, x + 2, 69, 94, YELLOW);
        }
        h.fill(341, 70, 93, 341, 74, 93, GIRDER);
    }

    // ---------------------------------------------------------------- the hand diggings

    private static void diggings(Builder b, Kit h) {
        // Three low cuts into the south rock, joined at the back.
        for (int x = 320; x <= 340; x++) for (int z = 134; z <= 139; z++) for (int y = 70; y <= 74; y++) {
            boolean cut = y <= 72 && z <= 138 && (x >= 321 && x <= 324 || x >= 329 && x <= 332 || x >= 336 && x <= 339) || y <= 71 && (z == 137 || z == 138) && x >= 321 && x <= 339;
            h.set(x, y, z, cut ? AIR : y == 74 ? "minecraft:tuff" : "minecraft:stone");
        }
        for (int x : new int[]{321, 329, 336}) {
            // Steel props and a cap over each mouth.
            h.fill(x, 70, 134, x, 72, 134, "createdeco:industrial_iron_support|minecraft:iron_bars").fill(x + 3, 70, 134, x + 3, 72, 134, GIRDER);
            h.fill(x, 73, 134, x + 3, 73, 134, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
            h.set(x + 1, 72, 136, "minecraft:lantern[hanging=true]");
        }
        // Rails out of the middle cut, and the cart on them.
        h.fill(331, 70, 133, 331, 70, 138, "minecraft:rail[shape=north_south]");
        BlockPos s = h.spot(331, 70, 135);
        if (b.inChunk(s.getX(), s.getY(), s.getZ())) {
            BlockPos w = b.world(s.getX(), s.getY(), s.getZ());
            b.level().addFreshEntity(new Minecart(b.level().getLevel(), w.getX() + 0.5, w.getY() + 0.0625, w.getZ() + 0.5));
        }
        // Ore still in the face, picks where they were put down.
        for (int[] o : new int[][]{{322, 71}, {323, 70}, {337, 71}, {338, 72}, {330, 72}}) h.set(o[0], o[1], 139, "minecraft:raw_copper_block");
        h.lay(322, 70, 136, "minecraft:iron_pickaxe", 1).lay(338, 70, 135, "minecraft:iron_pickaxe", 5).lay(326, 70, 137, "minecraft:iron_shovel", 3);
        h.set(324, 70, 137, "minecraft:cobblestone_slab[type=bottom]").set(327, 70, 138, "minecraft:gravel").set(328, 70, 138, "minecraft:cobblestone_wall").set(339, 70, 137, "create:orange_toolbox[facing=north]|minecraft:gold_block");
        h.set(325, 70, 137, "minecraft:cauldron");
        Lights.sign(h.to(327, 72, 133).turned(Rotation.CLOCKWISE_180), "HAND DIGGINGS/MIND YOUR HEAD");
    }

    // ---------------------------------------------------------------- the lookout

    private static void lookout(Builder b, Kit h) {
        h.fill(347, 70, 111, 353, 70, 121, IRON).fill(347, 70, 111, 347, 70, 121, ORANGE);
        for (int x = 348; x <= 353; x++) {
            h.set(x, 70, 110, STEP + "south]");
            h.set(x, 70, 122, STEP + "north]");
        }
        h.set(347, 70, 110, ORANGE).set(347, 70, 122, ORANGE).set(347, 71, 110, BARS_Z).set(347, 71, 122, BARS_Z);
        for (int z = 111; z <= 121; z++) h.set(347, 71, z, z % 5 == 1 ? POST_Z : BARS_Z);
        h.set(349, 71, 114, SEAT).set(349, 71, 118, SEAT);
        h.set(349, 71, 116, POST).set(349, 72, 116, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.lay(348, 71, 118, "minecraft:spyglass", 2);
        // Two lamp posts and a bell.
        for (int z : new int[]{111, 121}) h.fill(353, 71, z, 353, 73, z, GIRDER).set(353, 74, z, LAMP + "[facing=up,lit=true,inverted=true]|minecraft:lantern");
        h.set(353, 71, 116, "minecraft:bell[attachment=floor,facing=west]");
        Props.draw("bench-seat", Kit.at(b, 354, 71, 117, Direction.WEST), 1);
    }

    // ---------------------------------------------------------------- the walks' work and stores

    private static void corners(Builder b, Kit h) {
        // Against the north and east rock, clear of the walk.
        Props.draw("drafting-table", Kit.at(b, 342, 70, 93, Direction.SOUTH), 0);
        Props.draw("survey-gear", Kit.at(b, 354, 70, 96, Direction.WEST), 0);
        Props.draw("core-samples", Kit.at(b, 354, 70, 102, Direction.WEST), 2);
        Props.draw("cable-drum", Kit.at(b, 354, 70, 126, Direction.WEST), 0);
        Props.draw("pipe-rack", Kit.at(b, 354, 70, 130, Direction.WEST), 1);
        Props.draw("tool-cart", Kit.at(b, 347, 70, 137, Direction.NORTH), 0);
        Props.draw("pallet", Kit.at(b, 319, 70, 139, Direction.NORTH), 2);
        Props.draw("hard-hats", Kit.at(b, 315, 70, 138, Direction.NORTH), 0);
        Props.draw("switchboard", Kit.at(b, 309, 70, 93, Direction.SOUTH), 1);
        // Work lamps.
        for (int[] s : new int[][]{{316, 97}, {345, 96}, {352, 108}, {352, 124}, {342, 136}, {312, 132}}) Lights.lamp(h.to(s[0], 70, s[1]), Lamp.STAND, 0);
        // Survey stakes round the back of the pit.
        for (int x = 319; x <= 343; x += 8) h.set(x, 70, 98, "minecraft:lightning_rod");
        for (int z = 101; z <= 131; z += 6) h.set(348, 70, z, "minecraft:lightning_rod");
        // The cables to the deck, along the foot of the rails.
        h.fill(315, 70, 98, 318, 70, 98, "minecraft:chain[axis=x]").fill(320, 70, 98, 326, 70, 98, "minecraft:chain[axis=x]");
        h.fill(348, 70, 102, 348, 70, 106, "minecraft:chain[axis=z]").set(314, 70, 98, "create:copper_casing|minecraft:copper_block");
        // Lamps spiked into the rock.
        for (int x = 314; x <= 346; x += 8) {
            wallLamp(h, x, 77, 93, "south");
            wallLamp(h, x, 76, 138, "north");
        }
        for (int z = 98; z <= 134; z += 9) {
            wallLamp(h, 353, 76, z, "west");
            if (z < 108 || z > 124) wallLamp(h, 308, 77, z, "east");
        }
        // A pipe along the east rock, a cable tray over the chests and along the diggings.
        h.fill(353, 74, 96, 353, 74, 136, "create:glass_fluid_pipe[axis=z]");
        for (int z = 98; z <= 134; z += 6) h.set(353, 73, z, "create:copper_valve_handle[facing=west]|minecraft:lever[facing=west]");
        h.fill(317, 75, 93, 339, 75, 93, "createdeco:industrial_iron_catwalk[bottom=true]|minecraft:iron_trapdoor[half=bottom]");
        for (int x = 320; x <= 340; x++) h.set(x, 74, 133, x % 5 == 0 ? "create:copper_casing|minecraft:copper_block" : "createdeco:industrial_iron_sheet_metal[axis=x]|minecraft:gray_concrete");
        for (int x = 322; x <= 338; x += 4) h.set(x, 73, 133, "minecraft:chain[axis=y]");
        // Lamps on long chains out of the dome.
        for (int[] o : new int[][]{{318, 103}, {343, 103}, {318, 128}, {343, 128}, {330, 101}, {330, 130}}) {
            h.fill(o[0], 87, o[1], o[0], 99, o[1], "minecraft:chain[axis=y]").set(o[0], 86, o[1], "minecraft:lantern[hanging=true]");
        }
        wallLamp(h, 352, 78, 101, "west");
        h.fill(314, 70, 93, 314, 76, 93, GIRDER).fill(348, 70, 137, 348, 75, 137, GIRDER);
        h.fill(308, 70, 96, 308, 80, 96, GIRDER).set(309, 79, 96, "minecraft:light[level=9]");
        for (int x : new int[]{320, 330, 341}) for (int z : new int[]{104, 115, 127}) h.set(x, 94, z, "minecraft:light[level=10]");
        // Stores in the south-west corner.
        String card = "create:cardboard_block|minecraft:brown_wool";
        h.fill(308, 70, 130, 309, 71, 131, "allclear:supply_case[facing=east]|minecraft:gold_block").set(308, 70, 132, card).set(309, 70, 132, "chipped:metal_barrel[facing=up]|minecraft:iron_block").set(308, 72, 130, card);
    }

    /** A lamp on a spur of rock that reaches it from the wall. */
    private static void wallLamp(Kit h, int x, int y, int z, String face) {
        int dx = face.equals("east") ? -1 : face.equals("west") ? 1 : 0, dz = face.equals("south") ? -1 : face.equals("north") ? 1 : 0;
        for (int i = 1; i <= 3; i++) {
            int bx = x + dx * i, bz = z + dz * i;
            if (bx < 307 || bx > 354 || bz < 92 || bz > 139) break;
            h.set(bx, y, bz, "minecraft:deepslate");
        }
        h.set(x, y, z, LAMP + "[facing=" + face + ",lit=true,inverted=true]|minecraft:ochre_froglight");
    }

    // ---------------------------------------------------------------- the five finds

    private static void finds(Kit h) {
        // Jun's paper plane, at the bottom.
        h.lay(327, -63, 112, "minecraft:paper", 1);
        // Ioan's stake, Lupe's purple ribbon on it.
        h.set(331, 70, 97, "minecraft:lightning_rod").lay(331, 71, 97, Direction.SOUTH, "minecraft:purple_dye", 2);
        // Tibor's cooler.
        h.set(345, 70, 135, "minecraft:white_shulker_box").put(345, 70, 135, "minecraft:bread*6", "minecraft:bowl*3");
        // Sefa's guess at the depth.
        standing(h, 313, 70, 125, 4, "DEEP/OR DEEPER/PRANAB SAYS/BRING STRING");
    }

    // ---------------------------------------------------------------- air

    /** Unseen light high up, so that the rock is never black. */
    private static void air(Kit h) {
        for (int x = 311; x <= 351; x += 8) for (int z = 96; z <= 136; z += 8) {
            h.set(x, 78, z, "minecraft:light[level=9]");
            if (x > 318 && x < 344 && z > 103 && z < 128) h.set(x, 90, z, "minecraft:light[level=10]");
        }
        for (int x : new int[]{310, 318, 342, 351}) for (int z : new int[]{95, 103, 128, 136}) h.set(x, 85, z, "minecraft:light[level=8]");
        h.set(352, 82, 115, "minecraft:light[level=9]").set(330, 82, 94, "minecraft:light[level=9]").set(330, 82, 137, "minecraft:light[level=9]").set(309, 84, 115, "minecraft:light[level=9]");
        for (int x : new int[]{323, 338}) h.set(x, 71, 137, "minecraft:light[level=7]");
    }
}
