package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradleLab;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.item.DyeColor;

/**
 * H3, Reactor Hall. Its card is in docs/cradle/rooms.md. A still pool with a round island and the cold reactor shell on it; a
 * bridge from the west walk; an inspection gallery round all four walls; a bridge crane overhead. The shell never forms: its
 * west side is open as a doorway and it has no ports.
 */
public final class ReactorHall {
    private static final String ON = "H3:crane", PLATE = "allclear:hull_plate", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            WHITE = "minecraft:quartz_bricks", PEG = "chipped:pegged_white_concrete|minecraft:white_concrete", DSLAB = "allclear:hull_plate_dark_slab",
            CASING = "mekanismgenerators:fission_reactor_casing", GLASS = "mekanismgenerators:reactor_glass", PIPE = "create:glass_fluid_pipe",
            IRON = "create:industrial_iron_block", LAMP = "createdeco:yellow_industrial_iron_lamp", PANE = "chipped:tiled_yellow_stained_glass_pane",
            WARM = "allclear:light_strip_warm_white", FROG = "minecraft:ochre_froglight", YELLOW = "minecraft:yellow_concrete";
    private static final int X0 = 20, X1 = 62, Z0 = 136, Z1 = 178, Y = 14, LONG = 43;

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(41, 19, 157)
            .clear(25, 11, 141, 57, 22, 173, "the reactor's safety gap: still water is the picture")
            .allow("minecraft:water", GLASS, CASING)
            .clear(21, 20, 136, 24, 23, 136, "the doorway from the airlock")
            .target("bridge", 29, 15, 157).target("island", 35, 15, 157).target("inside the shell", 41, 16, 157).target("crane switch", 24, 15, 155)
            .target("gallery north-west", 22, 24, 142).target("gallery north", 45, 24, 137).target("gallery south-east", 60, 24, 176).target("crane cabin", 59, 24, 138)
            .target("pumps", 59, 14, 169).target("fuel hoist", 59, 14, 149)
            .view("bridge", 23, 14, 157, 41, 19, 157).view("gallery", 22, 24, 176, 45, 22, 152).view("pumps", 55, 14, 172, 61, 16, 169).view("shell", 35, 15, 157, 41, 17, 157);

    private ReactorHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, X0 - 1, r.y0() - 1, Z0 - 1, X1 + 1, r.y1() + 1, Z1 + 1, Kit.state(WHITE));
        CradleRooms.box(b, X0, r.y0(), Z0, X1, r.y1(), Z1, Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        floor(h);
        pool(h);
        Kit[] walls = new Kit[4];
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int s = 0; s < 4; s++) walls[s] = Shells.wallOf(b, r, sides[s]);
        for (int s = 0; s < 4; s++) wall(walls[s], s);
        for (int s = 0; s < 4; s++) gallery(walls[s], s);
        ceiling(h);
        door(walls[0], h);
        island(h);
        reactor(h);
        bridge(b, h);
        stairs(h);
        ladder(h);
        cabin(h);
        pumps(h);
        hoist(h);
        life(walls);
        crane(h);
        finds(b, h);
    }

    // ---------------------------------------------------------------- floor and water

    private static void floor(Kit h) {
        for (int x = X0; x <= X1; x++) for (int z = Z0; z <= Z1; z++) {
            boolean line = (x == 24 || x == 58) && z >= 140 && z <= 174 || (z == 140 || z == 174) && x >= 24 && x <= 58;
            String s = line ? ORANGE : (x - 20) % 4 == 0 || (z - 136) % 4 == 0 ? "minecraft:light_gray_concrete" : h.roll(x, 13, z, 3, 12) == 0 ? "minecraft:andesite" : "minecraft:polished_andesite";
            h.set(x, 13, z, s);
        }
    }

    private static void pool(Kit h) {
        h.fill(24, 10, 140, 58, 12, 174, DARK);
        for (int x = 25; x <= 57; x++) for (int z = 141; z <= 173; z++) {
            boolean lamp = (x - 26) % 6 == 0 && (z - 142) % 6 == 0;
            h.set(x, 10, z, lamp ? FROG : (x + z) % 2 == 0 ? "minecraft:light_gray_concrete" : PLATE);
            h.fill(x, 11, z, x, 13, z, "minecraft:water");
        }
        for (int i = 3; i < 33; i += 6) {
            h.set(24, 11, 141 + i, FROG).set(58, 11, 141 + i, FROG).set(25 + i, 11, 140, FROG).set(25 + i, 11, 174, FROG);
        }
        // The low rail on the orange line: a copper bar between dark posts. Open at the bridge, the stair foot and one spot to climb out.
        String post = "minecraft:polished_blackstone_wall";
        for (int z = 141; z <= 173; z++) {
            if (z > 144 && (z < 155 || z > 159) && z < 163) h.set(24, 14, z, z % 5 == 0 ? post : "minecraft:lightning_rod[facing=south]");
            h.set(58, 14, z, z % 5 == 0 ? post : "minecraft:lightning_rod[facing=south]");
        }
        for (int x = 25; x <= 57; x++) {
            String rail = x == 29 || x == 34 || x == 39 || x == 43 || x == 48 || x == 53 ? post : "minecraft:lightning_rod[facing=east]";
            if (x != 54) h.set(x, 14, 140, rail);
            if (x < 40 || x > 42) h.set(x, 14, 174, rail);
        }
        for (int x : new int[]{24, 58}) for (int z : new int[]{140, 174}) h.set(x, 14, z, post);
    }

    // ---------------------------------------------------------------- walls

    /** One wall, 43 long: u along it, v up from the floor, d into the room. Six bays between orange ribs every seven. */
    private static void wall(Kit w, int s) {
        w.fill(0, 0, -1, 42, 27, -1, WHITE).fill(0, 0, 0, 42, 27, 0, PLATE).fill(0, 0, 0, 42, 0, 0, DARK).fill(0, 9, 0, 42, 9, 0, DARK);
        w.fill(0, 0, -1, 0, 27, 0, ORANGE).fill(42, 0, -1, 42, 27, 0, ORANGE);
        int[] rows = {1, 5, 11, 15, 19, 23};
        for (int k = 0; k < 6; k++) {
            int a = 7 * k + 1;
            for (int i = 0; i < rows.length; i++) {
                int v = rows[i], t = (k * 5 + i * 3 + s * 2) % 7;
                w.fill(a, v, 0, a, v + 2, 0, PEG).fill(a + 5, v, 0, a + 5, v + 2, 0, PEG);
                if (i == 0) {                                        // behind the things on the floor: solid, with a vent
                    w.fill(a + 2, 3, 0, a + 3, 3, 0, "allclear:hull_vent[facing=south]");
                    continue;
                }
                w.air(a + 1, v, 0, a + 4, v + 2, 0).fill(a + 1, v, -1, a + 4, v + 2, -1, t == 4 ? PEG : WHITE);
                switch (t) {
                    case 1 -> w.fill(a + 2, v + 1, -1, a + 3, v + 1, -1, "allclear:hull_vent[facing=south]");
                    case 2 -> w.fill(a + 2, v, 0, a + 2, v + 2, 0, PIPE + "[axis=y]").set(a + 2, v + 1, 0, "create:copper_casing");
                    case 3 -> w.fill(a + 1, v, 0, a + 4, v, 0, DSLAB + "[type=bottom]");
                    case 5 -> w.fill(a + 1, v, 0, a + 1, v + 2, 0, "createdeco:industrial_iron_bars").fill(a + 4, v, 0, a + 4, v + 2, 0, "createdeco:industrial_iron_bars");
                    case 6 -> w.set(a + 2, v + 1, -1, "factory_blocks:metalbox").set(a + 3, v + 1, -1, "factory_blocks:metalbox");
                    default -> { if (i > 1) w.fill(a + 2, v + 2, 0, a + 3, v + 2, 0, WARM + "[facing=south,across=true]"); }
                }
            }
            // Pipes in brackets under the gallery, and a cable ledge high up in every other bay.
            if ((k + s) % 2 == 0 && !(s == 0 && k == 0) && !(s == 3 && k == 5)) {
                w.fill(a, 6, 1, a + 5, 6, 1, PIPE + "[axis=x]").set(a, 6, 1, "create:copper_casing").set(a + 5, 6, 1, "create:copper_casing");
            } else if ((k + s) % 2 != 0) w.fill(a, 18, 1, a + 5, 18, 1, DSLAB + "[type=top]");
        }
        for (int k = 1; k <= 5; k++) {
            int u = 7 * k;
            w.fill(u, 0, -1, u, 27, 0, ORANGE).fill(u, 0, 1, u, 23, 1, ORANGE).fill(u, 0, 1, u, 0, 1, DARK);
            // The knee: the rib leans out into the beam.
            w.fill(u, 24, 1, u, 24, 2, ORANGE).fill(u, 25, 1, u, 25, 3, ORANGE).fill(u, 26, 2, u, 26, 4, ORANGE).fill(u, 27, 1, u, 27, 5, ORANGE);
            w.set(u, 23, 2, LAMP + "[facing=south,lit=true,inverted=true]");
            w.set(u, 2, 2, WARM + "[facing=south,across=false]");
            w.set(u, 12, 2, WARM + "[facing=south,across=false]");
        }
    }

    /** The inspection walk: three wide at y 24, a yellow edge and rail. Over the door it steps out, so the way in stays clear. */
    private static void gallery(Kit w, int s) {
        for (int u = 1; u <= 41; u++) {
            if (u % 7 != 0) w.set(u, 9, 1, "createdeco:industrial_iron_sheet_metal").set(u, 9, 2, DSLAB + "[type=top]");
            if (u >= 3 && u <= 39) w.set(u, 9, 3, YELLOW).set(u, 10, 3, u % 7 == 0 ? IRON : PANE + "[east=true,west=true]");
            else w.set(u, 9, 3, DSLAB + "[type=top]");
        }
        for (int k = 1; k <= 5; k++) w.set(7 * k, 8, 2, "allclear:hull_plate_dark_stairs[facing=north,half=top]");
        for (int k = 0; k < 6; k++) {
            if (!(s == 0 && k == 0) && !(s == 3 && k == 5)) w.set(7 * k + 3, 8, 1, "oritech:ceiling_light[face=ceiling,facing=south]");
            if (k < 5 && k > 0) w.set(7 * k + 3, 8, 3, WARM + "[facing=down,across=true]");
        }
    }

    // ---------------------------------------------------------------- ceiling

    private static void ceiling(Kit h) {
        h.fill(X0, 42, Z0, X1, 42, Z1, PLATE);
        for (int z = 143; z <= 171; z += 7) h.fill(X0, 41, z, X1, 41, z, ORANGE);
        for (int x : new int[]{27, 55}) h.fill(x, 41, Z0, x, 41, Z1, ORANGE);
        for (int z = 139; z <= 175; z += 7) h.fill(21, 41, z, 61, 41, z, "allclear:hull_plate_slab[type=top]");
        // The two light channels.
        for (int x : new int[]{34, 48}) {
            h.fill(x, 41, Z0, x, 41, Z1, DARK);
            for (int z = 138; z <= 177; z += 3) h.set(x, 40, z, "oritech:ceiling_light[face=ceiling,facing=south]");
        }
        for (int x : new int[]{41}) h.fill(x, 41, Z0, x, 41, Z1, "create:metal_girder[axis=z,z=true]");
        for (int z = 139; z <= 175; z += 7) for (int x : new int[]{30, 38, 44, 52}) h.set(x, 41, z, "allclear:hull_vent[facing=down]");
    }

    /** The airlock's door is six over the floor: a landing inside it, and steps down to the west walk. */
    private static void door(Kit north, Kit h) {
        north.air(1, 6, -1, 4, 8, 2).fill(1, 5, 0, 4, 5, 0, "minecraft:orange_concrete");
        // Open two blocks past the door, so the reactor is not behind a post.
        north.air(5, 6, 0, 6, 8, 1).fill(5, 5, 0, 6, 5, 0, ORANGE);
        north.fill(0, 6, 0, 0, 9, 0, ORANGE).fill(1, 9, 0, 6, 9, 0, ORANGE).set(5, 8, 0, ORANGE);
        Lights.sign(north.to(5, 8, 1), "REACTOR HALL");
        h.fill(21, 19, 136, 24, 19, 138, "minecraft:polished_andesite").fill(21, 19, 137, 24, 19, 137, "minecraft:light_gray_concrete");
        h.fill(21, 18, 136, 24, 18, 136, "allclear:hull_plate_dark_stairs[facing=north,half=top]");
        h.fill(25, 19, 136, 26, 19, 138, "minecraft:polished_andesite").fill(27, 19, 138, 27, 19, 139, IRON).fill(27, 20, 138, 27, 20, 139, "connectedglass:borderless_glass_pane[north=true,south=true]|minecraft:glass_pane[north=true,south=true]");
        h.fill(24, 19, 139, 26, 19, 139, IRON).fill(24, 20, 139, 26, 20, 139, "connectedglass:borderless_glass_pane[east=true,west=true]|minecraft:glass_pane[east=true,west=true]");
        for (int i = 0; i < 5; i++) {
            h.fill(21, 18 - i, 139 + i, 23, 18 - i, 139 + i, "allclear:hull_plate_dark_stairs[facing=north,half=bottom]");
        }
                h.fill(24, 14, 136, 24, 18, 136, "create:metal_girder[axis=y]");
        // See-through over the door: the first look is at the reactor, not at the underside of the walk.
        h.fill(21, 23, 137, 26, 23, 139, "connectedglass:borderless_glass").fill(21, 23, 140, 23, 23, 142, "connectedglass:borderless_glass");
    }

    // ---------------------------------------------------------------- island and shell

    private static void island(Kit h) {
        for (int x = 34; x <= 48; x++) for (int z = 150; z <= 164; z++) {
            int q = (x - 41) * (x - 41) + (z - 157) * (z - 157);
            if (q > 56) continue;
            boolean rim = q > 40;
            h.fill(x, 11, z, x, 12, z, DARK).set(x, 13, z, rim ? ORANGE : DARK);
            h.set(x, 14, z, rim ? DARK : q > 30 ? YELLOW : "minecraft:polished_andesite");
        }
        for (int[] p : new int[][]{{34, 154}, {34, 160}, {38, 150}, {44, 150}, {48, 154}, {48, 160}, {38, 164}, {44, 164}, {41, 150}, {41, 164}, {48, 157}})
            h.set(p[0], 14, p[1], FROG);
    }

    private static void reactor(Kit h) {
        for (int x = 0; x < 9; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 9; z++) {
            int edges = (x % 8 == 0 ? 1 : 0) + (y % 8 == 0 ? 1 : 0) + (z % 8 == 0 ? 1 : 0);
            if (edges > 0) h.set(37 + x, 15 + y, 153 + z, edges > 1 || y == 0 ? CASING : GLASS);
        }
        h.air(37, 16, 157, 37, 17, 157);
        h.set(36, 15, 157, DSLAB + "[type=bottom]");
        // The marked floor, and nothing else inside: a formed reactor allows only fuel and rods in here.
        for (int x = 39; x <= 43; x += 2) for (int z = 155; z <= 159; z += 2) h.set(x, 15, z, GLASS).set(x, 14, z, FROG);   // lit glass in the floor: nothing in the way of a rod
        // It glows through the glass: lamps let into the island all round, and strips on the lid.
        for (int i = 38; i <= 44; i += 2) h.set(i, 14, 152, FROG).set(i, 14, 162, FROG).set(36, 14, i + 116, FROG).set(46, 14, i + 116, FROG);
        for (int x = 38; x <= 44; x++) h.set(x, 24, 157, "allclear:light_strip_orange[facing=up,across=false]");
        // Glowing bars on the outside of three faces read as rods from the door; the inside stays empty.
        for (int i = 39; i <= 43; i += 2) h.fill(i, 18, 152, i, 21, 152, "allclear:light_strip_orange[facing=north,across=false]").fill(i, 18, 162, i, 21, 162, "allclear:light_strip_orange[facing=south,across=false]")
                .fill(46, 18, i + 116, 46, 21, i + 116, "allclear:light_strip_orange[facing=east,across=false]");
        // 2: what to do, at the opening.
        Lights.sign(Kit.at(h.b, 36, 17, 156, Direction.WEST), "FUEL ROD STACKS/ON LIT GLASS/CONTROL ROD/ON TOP");
        // Short rod drives on the lid.
        for (int x = 39; x <= 43; x += 2) for (int z = 155; z <= 159; z += 4) h.set(x, 24, z, IRON).set(x, 25, z, "minecraft:lightning_rod[facing=up]");
    }

    // ---------------------------------------------------------------- bridge

    private static void bridge(Builder b, Kit h) {
        for (int x = 25; x <= 33; x++) {
            h.set(x, 14, 156, "factory_blocks:hazard|" + YELLOW).set(x, 14, 157, DARK).set(x, 14, 158, "factory_blocks:hazard|" + YELLOW);
            for (int z : new int[]{156, 158}) h.set(x, 15, z, x > 25 && (x - 25) % 4 == 0 ? "minecraft:polished_blackstone_wall" : "minecraft:lightning_rod[facing=east]");
            // Pipes in brackets under the deck.
            boolean pier = x == 27 || x == 31;
            h.set(x, 13, 156, pier ? IRON : PIPE + "[axis=x]").set(x, 13, 157, pier ? IRON : "minecraft:orange_concrete").set(x, 13, 158, pier ? IRON : PIPE + "[axis=x]");
            if (pier) h.fill(x, 11, 156, x, 12, 156, IRON).fill(x, 11, 158, x, 12, 158, IRON);
        }
        for (int z = 156; z <= 158; z++) h.set(24, 14, z, "allclear:hull_plate_dark_stairs[facing=east,half=bottom]");
        // The island gate and its sign.
        for (int z : new int[]{155, 159}) h.fill(34, 15, z, 34, 17, z, ORANGE);
        h.fill(34, 18, 155, 34, 18, 159, ORANGE).set(34, 18, 157, DARK);
        h.set(34, 17, 157, LAMP + "[facing=down,lit=true,inverted=true]");
        Lights.sign(Kit.at(b, 33, 18, 157, Direction.WEST), "REACTOR");
        Lights.sign(Kit.at(b, 41, 23, 152, Direction.NORTH), "REACTOR");
        for (int x : new int[]{37, 45}) for (int z : new int[]{153, 161}) h.set(x, 24, z, "simplylight:lightbulb_orange[facing=up]");     // warning lamps on the lid
        Lights.sign(Kit.at(b, 33, 16, 155, Direction.WEST), "FUEL AND RODS/GONE TO MARS/SHELL STAYS/P.G.");
        // Pranab's checklist at the walk end of the rail.
        ItemStack list = new ItemStack(Items.WRITTEN_BOOK);
        list.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Shutdown"), "P.G.", 0, List.of(Filterable.passThrough(Component.literal(
                "1. Rods in: P.G.\n2. Fuel out: P.G.\n3. Pumps off: T.\n4. Power off: jun.\n5. Doses read: Lupe.\n6. Hall clear: G.A.\n7. Said thank you to it: P.G.")), Filterable.passThrough(Component.literal(
                "Round, 24 May.\n\n1. Pool clear.\n2. Shell sound.\n3. Fuel still on Mars, where it is needed.\n4. Nothing here is broken.\n5. Checked it all again, in case.\n\nP.G."))), true));
        h.lectern(24, 14, 159, Direction.WEST, list);
        // The one click: the crane's lamp.
        h.set(24, 14, 155, IRON).set(24, 15, 155, "minecraft:lever[face=floor,facing=east]").works(24, 15, 155, ON, How.FLIP);
    }

    // ---------------------------------------------------------------- the ways up

    private static void stairs(Kit h) {
        for (int i = 0; i < 10; i++) {
            int z = 164 + i, y = 14 + i;
            h.set(24, y, z, "allclear:hull_plate_dark_stairs[facing=south,half=bottom]");
            if (i > 0) h.set(24, y - 1, z, "allclear:hull_plate_dark_stairs[facing=north,half=top]");
            if (i % 3 == 2) h.fill(24, 14, z, 24, y - 2, z, "create:metal_girder[axis=y]");
        }
        h.air(23, 24, 173, 23, 24, 173);
    }

    private static void ladder(Kit h) {
        h.fill(54, 14, 139, 54, 22, 139, IRON);
        h.fill(54, 14, 140, 54, 23, 140, "createdeco:industrial_iron_ladder[facing=south]");
        h.air(54, 24, 139, 54, 24, 139).set(54, 23, 139, YELLOW);
    }

    /** The crane's parking bay at the north-east of the gallery, and its cabin. */
    private static void cabin(Kit h) {
        for (int x = 56; x <= 61; x++) for (int z = 140; z <= 142; z++) h.set(x, 23, z, (x + z) % 2 == 0 ? "minecraft:black_concrete" : YELLOW);
        h.air(56, 24, 139, 61, 24, 142);
        for (int x = 56; x <= 59; x++) h.set(x, 24, 142, PANE + "[east=true,west=true]");
        h.fill(56, 22, 142, 61, 22, 142, DSLAB + "[type=top]");
        h.fill(58, 23, 137, 61, 23, 139, DARK);
        for (int x : new int[]{58, 61}) for (int z : new int[]{137, 139}) h.fill(x, 24, z, x, 26, z, ORANGE);
        h.fill(59, 24, 139, 60, 24, 139, DARK).fill(59, 25, 139, 60, 25, 139, "connectedglass:borderless_glass").fill(59, 26, 139, 60, 26, 139, DARK);
        h.set(58, 26, 138, DARK).fill(58, 27, 137, 61, 27, 139, DSLAB + "[type=bottom]");
        h.set(60, 24, 138, "create:orange_seat").set(61, 24, 138, "chipped:metal_barrel[facing=west]").put(61, 24, 138, "create:wrench", "minecraft:paper*3");
        h.set(61, 25, 138, "allclear:monitor[facing=west]");
        h.set(60, 26, 138, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- the pump corner and the fuel hoist

    private static void pumps(Kit h) {
        for (int z0 : new int[]{165, 170}) {
            h.fill(60, 14, z0, 61, 14, z0 + 2, DSLAB + "[type=top]");
            for (int z : new int[]{z0, z0 + 2}) for (int y = 15; y <= 18; y++)
                h.set(61, y, z, "create:fluid_tank[shape=window,bottom=" + (y == 15) + ",top=" + (y == 18) + "]");
            h.set(61, 15, z0 + 1, "create:copper_casing").set(60, 15, z0 + 1, "create:mechanical_pump[facing=up]").fill(60, 16, z0 + 1, 60, 20, z0 + 1, PIPE + "[axis=y]");
            h.set(60, 17, z0 + 1, "create:copper_casing").set(60, 21, z0 + 1, "create:copper_casing").set(61, 21, z0 + 1, PIPE + "[axis=x]").set(59, 17, z0 + 1, "create:copper_valve_handle[facing=west]");
            h.set(60, 15, z0, "create:speedometer[facing=west]").set(60, 15, z0 + 2, "create:stressometer[facing=west]");
            h.set(61, 19, z0, "createdeco:decal_fluid[face=floor,facing=west]");
        }
        // A pipe run along the south wall out of the corner.
        h.fill(54, 14, 177, 57, 14, 177, "create:copper_casing").fill(54, 15, 177, 57, 15, 177, PIPE + "[axis=x]");
        h.fill(56, 16, 177, 56, 20, 177, PIPE + "[axis=y]").set(55, 16, 177, "create:copper_valve_handle[facing=up]").set(57, 16, 177, "create:fluid_valve[facing=up]");
    }

    private static void hoist(Kit h) {
        // The rack, empty: four posts and two shelves with slots.
        for (int z : new int[]{150, 153}) h.fill(61, 14, z, 61, 17, z, "createdeco:industrial_iron_bars").fill(60, 14, z, 60, 17, z, "createdeco:industrial_iron_bars");
        h.fill(60, 18, 150, 61, 18, 153, DSLAB + "[type=bottom]").fill(61, 15, 151, 61, 15, 152, "createdeco:industrial_iron_trapdoor[facing=west,half=bottom,open=false]");
        h.fill(59, 13, 149, 61, 13, 156, "chipped:hazard_yellow_concrete|" + YELLOW);
        // The lead-lined box.
        h.fill(60, 14, 155, 61, 14, 156, "mekanism:block_lead").set(60, 15, 155, "chipped:metal_barrel[facing=west]").set(61, 15, 155, "mekanism:block_lead").set(61, 15, 156, "mekanism:block_lead");
        h.set(60, 15, 156, "createdeco:decal_radioactive[face=floor,facing=west]");
    }

    // ---------------------------------------------------------------- what people left

    private static void life(Kit[] w) {
        Props.draw("coat-rail", w[0].to(9, 0, 1), 1);
        Props.draw("battery-bank", w[0].to(16, 0, 1), 0);
        Props.draw("lockers", w[0].to(23, 0, 1), 2);
        Props.draw("hard-hats", w[0].to(30, 0, 1), 0);
        Props.draw("first-aid", w[0].to(37, 0, 1), 1);
        Props.draw("hoist", w[1].to(9, 0, 1), 1);
        w[1].to(9, 0, 1).set(1, 0, 0, "minecraft:air");
        Props.draw("spares-rack", w[1].to(2, 0, 1), 2);
        Props.draw("gas-bottles", w[1].to(23, 0, 1), 0);
        Props.draw("hose-reel", w[1].to(39, 0, 1), 0);
        Props.draw("gauge-stand", w[2].to(9, 0, 1), 1);
        Props.draw("sweeping", w[2].to(16, 0, 1), 1);
        Props.draw("bench-seat", w[2].to(23, 0, 1), 2);
        Props.draw("tool-cart", w[2].to(30, 0, 1), 1);
        Props.draw("fire-point", w[2].to(36, 0, 1), 0);
        Props.draw("pipe-rack", w[3].to(2, 0, 1), 0);
        Props.draw("radio", w[3].to(16, 0, 1), 1);
        Props.draw("bins", w[3].to(23, 0, 1), 0);
        Props.draw("boot-rack", w[3].to(30, 0, 1), 2);
        Props.draw("notices", w[3].to(9, 0, 1), 0);
    }

    // ---------------------------------------------------------------- the crane

    private static void crane(Kit h) {
        for (int x : new int[]{22, 60}) {
            h.fill(x, 35, 137, x, 35, 177, "create:metal_girder[axis=z,z=true]");
            for (int z = 143; z <= 171; z += 7) h.set(x, 34, z, IRON);
            h.fill(x, 36, 155, x, 36, 159, DARK);
        }
        for (int z = 143; z <= 171; z += 7) h.set(21, 34, z, IRON).set(61, 34, z, IRON);
        h.fill(23, 36, 157, 59, 36, 157, YELLOW).fill(23, 37, 157, 59, 37, 157, DSLAB + "[type=bottom]");
        for (int x = 25; x <= 57; x += 4) h.set(x, 36, 157, "chipped:hazard_yellow_concrete|" + YELLOW);
        h.fill(40, 35, 156, 42, 35, 158, DARK).fill(40, 36, 156, 42, 36, 156, YELLOW).fill(40, 36, 158, 42, 36, 158, YELLOW);
        h.set(41, 34, 157, "create:rope_pulley[axis=x]").fill(41, 31, 157, 41, 33, 157, "minecraft:chain[axis=y]").set(41, 30, 157, IRON).set(41, 29, 157, "minecraft:grindstone[face=ceiling,facing=south]");
        String[][] lamps = {{"40", "157", "west"}, {"42", "157", "east"}, {"41", "156", "north"}, {"41", "158", "south"}};
        for (String[] l : lamps) h.shows(Integer.parseInt(l[0]), 30, Integer.parseInt(l[1]), ON, LAMP + "[facing=" + l[2] + ",lit=false,inverted=false]", LAMP + "[facing=" + l[2] + ",lit=true,inverted=true]");
    }

    // ---------------------------------------------------------------- five finds

    private static void finds(Builder b, Kit h) {
        h.lay(25, 11, 151, "minecraft:gold_nugget", 1);                    // the coin in the pool
        h.set(25, 12, 150, "farmersdelight:canvas_wall_sign[facing=east,waterlogged=true]").write(25, 12, 150, "LOGGED AS/DEBRIS", DyeColor.BLACK, false);
        h.lay(22, 36, 150, "minecraft:paper", 3);                          // the paper bird, on the crane rail
        Lights.note(Kit.at(b, 46, 15, 157, Direction.EAST), "T.");         // the last weld
        h.set(28, 26, 177, "allclear:light_strip_white[facing=north,across=false]");   // the only spare he had
    }

    // ---------------------------------------------------------------- the reactor check

    public static void checks(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("reactor-hall", Finish::new);
    }

    /** Draws the hall, then does only what a player would to the shell, and sees the reactor form. */
    private static final class Finish implements CradleLab.Check {
        private BlockPos origin;
        private String added = "";

        /** A lab spot as the lab's hands take it. */
        private BlockPos rel(CradleLab lab, int x, int y, int z) { return origin.offset(x, y, z).subtract(lab.at); }

        private String id(CradleLab lab, int x, int y, int z) {
            BlockPos p = rel(lab, x, y, z);
            return lab.id(p.getX(), p.getY(), p.getZ());
        }

        private void put(CradleLab lab, int x, int y, int z, String what) {
            BlockPos p = rel(lab, x, y, z);
            lab.put(p.getX(), p.getY(), p.getZ(), what);
        }

        private boolean formed(CradleLab lab) throws ReflectiveOperationException {
            BlockPos p = rel(lab, 37, 15, 153);
            var be = lab.be(p.getX(), p.getY(), p.getZ());
            Object m = be.getClass().getMethod("getMultiblock").invoke(be);
            return (boolean) m.getClass().getMethod("isFormed").invoke(m);
        }

        @Override
        public void start(CradleLab lab) {
            origin = lab.at.atY(0).offset(-(X0 & ~15), 0, -(Z0 & ~15));
            BlockPos a = rel(lab, X0 - 4, 0, Z0 - 4), b = rel(lab, X1 + 4, 0, Z1 + 4);
            lab.hold(a.getX(), a.getZ(), b.getX(), b.getZ());
        }

        @Override
        public String tick(CradleLab lab, int t) throws ReflectiveOperationException {
            if (t == 1) for (int cx = origin.getX() + X0 - 3 >> 4; cx <= origin.getX() + X1 + 3 >> 4; cx++)
                for (int cz = origin.getZ() + Z0 - 3 >> 4; cz <= origin.getZ() + Z1 + 3 >> 4; cz++) {
                    ChunkPos c = new ChunkPos(cx, cz);
                    CradleRooms.room(Builder.live(lab.level, new BoundingBox(c.getMinBlockX(), lab.level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), lab.level.getMaxBuildHeight() - 1, c.getMaxBlockZ()), origin, Rotation.NONE), "H3");
                }
            if (t == 100) {
                if (formed(lab)) return "FAIL it formed before anybody touched it";
                int missing = 0, strange = 0;
                for (int x = 0; x < 9; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 9; z++) {
                    boolean shell = x % 8 == 0 || y % 8 == 0 || z % 8 == 0, mark = x % 2 == 0 && z % 2 == 0 && y == 1;
                    String is = id(lab, 37 + x, 15 + y, 153 + z);
                    if (shell && is.equals("minecraft:air")) {
                        missing++;
                        put(lab, 37 + x, 15 + y, 153 + z, GLASS);
                    } else if (!shell && !mark && !is.equals("minecraft:air")) strange++;
                }
                for (int x = 39; x <= 43; x += 2) for (int z = 155; z <= 159; z += 2) {
                    for (int y = 16; y <= 21; y++) put(lab, x, y, z, "mekanismgenerators:fission_fuel_assembly");
                    put(lab, x, 22, z, "mekanismgenerators:control_rod_assembly");
                }
                for (int x : new int[]{39, 43}) for (int y : new int[]{16, 17}) put(lab, x, y, 153, "mekanismgenerators:fission_reactor_port");
                added = missing + " reactor glass for the shell, 54 fuel assemblies, 9 control rods, 4 ports; " + strange + " other things inside";
            }
            if (t < 500) return null;
            return (formed(lab) ? "PASS formed with " : "FAIL did not form with ") + added;
        }
    }
}
