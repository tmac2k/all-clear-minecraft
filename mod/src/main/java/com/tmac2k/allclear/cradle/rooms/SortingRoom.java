package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Rotation;

/**
 * C3, Sorting Room. Its card is in docs/cradle/rooms.md. The sorting line runs east to west along z 99: the ore bin at its
 * east end lays ore on a belt, three filtered funnels take iron, copper and gold back into drawers behind it, two more
 * places wait for a player's own filters, and what is left ends in the reject drawer. There is no trunk power here: a
 * water wheel under the floor behind the bin turns the belt, and the lever by the walk works a clutch beside it.
 */
public final class SortingRoom {
    private static final String RUN = "C3:belt", GATE = "C3:reject", ORANGE = "allclear:hull_plate_orange", DARK = "allclear:hull_plate_dark",
            PALE = "allclear:hull_plate|minecraft:white_concrete", IRON = "create:industrial_iron_block", BRICK = "createdeco:dusk_bricks|minecraft:deepslate_bricks",
            WARM = "allclear:light_strip_warm_white", LAMP = "createdeco:yellow_industrial_iron_lamp", SEAT = "create:orange_seat|allclear:hull_plate_dark_slab",
            PANE = "minecraft:light_gray_stained_glass_pane", SHEET = "createdeco:iron_sheet_metal";

    private static final BlockPos BIN = new BlockPos(263, 71, 99), IRON_STORE = new BlockPos(260, 71, 98), LEVER = new BlockPos(261, 71, 104);

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(256, 71, 99)
            .clear(253, 70, 101, 259, 74, 108, "the way in from the tunnel").clear(249, 70, 95, 261, 72, 97, "the walk along the stores")
            .clear(250, 70, 101, 250, 71, 108, "the lane kept for the belt to the Ore Hall")
            .target("ore bin", 263, 70, 101).target("line lever", 261, 70, 105).target("iron store", 260, 70, 97).target("gold store", 256, 70, 97)
            .target("reject drawer", 249, 70, 100).target("reject gate", 248, 70, 108).target("booth seat", 247, 70, 93).target("finds shelf", 266, 70, 103)
            .allow("create:belt", "functionalstorage:framed_1", "create:brass_belt_funnel")
            .whole("C3_line", new Box(248, 68, 94, 266, 72, 100), SortingRoom::line)
            .view("line", 262, 70, 106, 252, 71, 98).view("stores", 250, 70, 95, 262, 70, 98).view("finds", 262, 70, 104, 268, 71, 103)
            .view("booth", 252, 70, 92, 244, 71, 94).view("reject", 254, 70, 106, 245, 71, 103)
            .line(LEVER, Map.of(BIN, "minecraft:raw_iron"), Map.of(IRON_STORE, "minecraft:raw_iron"));

    private SortingRoom() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state("minecraft:deepslate_bricks"));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        floor(h);
        walls(h);
        ceiling(h);
        door(h);
        gantry(h);
        signs(h);
        booth(b, h);
        reject(h);
        incoming(h);
        finds(h);
        around(b, h);
    }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        for (int x = 244; x <= 268; x++) for (int z = 88; z <= 108; z++) {
            boolean walk = z >= 101 && z <= 107 && x >= 251 && x <= 262 || z >= 95 && z <= 97;
            String s = walk ? "minecraft:polished_andesite" : x % 4 == 1 || z % 5 == 1 ? "minecraft:polished_deepslate" : "minecraft:smooth_basalt";
            if ((x == 252 || x == 260) && z >= 101) s = "minecraft:orange_concrete";
            if (z == 101 && x >= 252 && x <= 260) s = "minecraft:orange_concrete";
            // The outgoing lane, marked and waiting.
            if (x == 250 && z >= 101) s = IRON;
            if ((x == 249 || x == 251) && z >= 101) s = z % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete";
            h.set(x, 69, z, s);
        }
        for (int z : new int[]{103, 106}) h.set(256, 69, z, WARM + "[facing=up,across=true]");
        for (int x = 250; x <= 262; x += 2) h.set(x, 69, 100, WARM + "[facing=up,across=false]");
        for (int x = 248; x <= 260; x += 6) h.set(x, 69, 96, WARM + "[facing=up,across=false]");
        for (int z : new int[]{91, 103}) h.set(265, 69, z, "allclear:light_strip_orange[facing=up,across=false]");
        h.set(250, 69, 104, "allclear:light_strip_orange[facing=up,across=false]");
        h.set(252, 69, 92, WARM + "[facing=up,across=true]").set(258, 69, 91, WARM + "[facing=up,across=true]");
    }

    /** One stretch of wall: dark brick foot, a pale band with a dark rail, plate above. */
    private static void face(Kit h, int x, int z) {
        h.set(x, 70, z, BRICK).fill(x, 71, z, x, 73, z, PALE).set(x, 74, z, DARK).set(x, 75, z, PALE);
        h.fill(x, 76, z, x, 80, z, "minecraft:deepslate_tiles");
        h.set(x, 78, z, "minecraft:polished_deepslate");
    }

    private static void walls(Kit h) {
        for (int x = 244; x <= 268; x++) { face(h, x, 87); face(h, x, 109); }
        for (int z = 88; z <= 108; z++) { face(h, 243, z); face(h, 269, z); }
        // Ribs: dark behind the line, orange at the sides.
        for (int x : new int[]{244, 250, 255, 261, 268}) h.fill(x, 70, 88, x, 79, 88, DARK);
        for (int x : new int[]{244, 249, 261, 268}) h.fill(x, 70, 108, x, 79, 108, ORANGE);
        for (int z : new int[]{89, 97, 100, 107}) h.fill(244, 70, z, 244, 79, z, z == 97 || z == 100 ? DARK : ORANGE);
        for (int z : new int[]{93, 99, 108}) h.fill(268, 70, z, 268, 79, z, ORANGE);
        // Lamps in cages.
        for (int x : new int[]{247, 253, 258, 265}) caged(h, x, 74, 88, "south");
        for (int x : new int[]{246, 252, 260, 266}) caged(h, x, 74, 108, "north");
        for (int z : new int[]{91, 99, 105}) caged(h, 244, 74, z, "east");
        for (int z : new int[]{90, 96, 102, 106}) caged(h, 268, 74, z, "west");
        // Pipes, cables and vents high on the walls.
        for (int x = 245; x <= 267; x++) {
            if (x != 250 && x != 255 && x != 261) h.set(x, 76, 88, "create:glass_fluid_pipe[axis=x]");
            if (x != 249 && x != 261) h.set(x, 76, 108, x % 2 == 0 ? "minecraft:chain[axis=x]" : "allclear:hull_plate_dark_slab[type=top]");
        }
        for (int z = 90; z <= 106; z++) {
            if (z != 97 && z != 100) h.set(244, 76, z, SHEET + "[axis=z]");
            if (z != 93 && z != 99) h.set(268, 76, z, "create:glass_fluid_pipe[axis=z]");
        }
        // Over the door: a duct on its brackets, with vents.
        for (int x = 250; x <= 260; x++) h.set(x, 78, 108, x % 3 == 0 ? "allclear:hull_vent[facing=north]" : SHEET + "[axis=x]");
        for (int z = 100; z <= 107; z++) h.set(268, 78, z, z % 3 == 0 ? "allclear:hull_vent[facing=west]" : SHEET + "[axis=z]");
        for (int z = 88; z <= 99; z++) h.set(244, 78, z, z % 3 == 0 ? "allclear:hull_vent[facing=east]" : SHEET + "[axis=z]");
        for (int x : new int[]{247, 258}) h.set(x, 72, 88, "allclear:hull_vent[facing=south]");
        h.set(244, 72, 99, "createdeco:decal_warning[face=wall,facing=east]").set(262, 72, 108, "createdeco:decal_electrical[face=wall,facing=north]");
    }

    private static void caged(Kit h, int x, int y, int z, String facing) {
        h.set(x, y, z, LAMP + "[facing=" + facing + ",lit=true,inverted=true]|minecraft:ochre_froglight");
    }

    private static void ceiling(Kit h) {
        for (int x = 244; x <= 268; x++) for (int z = 88; z <= 108; z++) {
            if (z % 6 == 3) h.set(x, 81, z, SHEET + "[axis=x]");
            else if (z % 3 == 0) h.set(x, 81, z, DARK);
            else if ((x + z) % 5 == 0) h.set(x, 81, z, "allclear:hull_vent[facing=down]");
        }
        for (int x = 246; x <= 266; x += 5) h.fill(x, 80, 88, x, 80, 108, DARK);
        for (int x : new int[]{248, 254, 259, 264}) for (int z : new int[]{92, 104})
            h.set(x, 80, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
    }

    private static void door(Kit h) {
        h.fill(253, 70, 109, 259, 75, 109, "minecraft:air").fill(253, 76, 109, 259, 76, 109, ORANGE);
        for (int x : new int[]{252, 260}) h.fill(x, 70, 109, x, 76, 109, ORANGE);
    }

    // ---------------------------------------------------------------- the gantry and what is written on the line

    private static void gantry(Kit h) {
        for (int x : new int[]{248, 265}) for (int z : new int[]{98, 100}) h.fill(x, 70, z, x, 75, z, x == 265 ? DARK : ORANGE);
        h.fill(248, 76, 98, 265, 76, 98, ORANGE).fill(248, 76, 100, 265, 76, 100, ORANGE);
        for (int x : new int[]{248, 257, 265}) h.set(x, 76, 99, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
        for (int x = 249; x <= 264; x += 3) h.set(x, 75, 100, "minecraft:lantern[hanging=true]");
        for (int x : new int[]{250, 254, 258, 262}) h.fill(x, 77, 98, x, 79, 98, "minecraft:chain");
        // What each place takes, hung over it in the colour of the ore.
        String[] ore = {"minecraft:raw_iron_block", "minecraft:raw_copper_block", "minecraft:raw_gold_block"};
        for (int i = 0; i < 3; i++) h.set(260 - 2 * i, 75, 98, "minecraft:chain").set(260 - 2 * i, 74, 98, ore[i]);
        Lights.sign(h.to(256, 76, 101), "SORTING LINE");
    }

    private static void top(Kit h, int x, int z, String text) {
        h.set(x, 72, z, "farmersdelight:black_canvas_sign[rotation=0]|minecraft:dark_oak_sign[rotation=0]").write(x, 72, z, text, DyeColor.ORANGE, true);
    }

    private static void signs(Kit h) {
        top(h, 260, 98, "IRON");
        top(h, 258, 98, "COPPER");
        top(h, 256, 98, "GOLD");
        top(h, 254, 98, "YOUR FILTER/BRASS FUNNEL/ON THE BELT/IN FRONT");
        top(h, 252, 98, "YOUR FILTER/BRASS FUNNEL/ON THE BELT/IN FRONT");
        top(h, 249, 99, "REJECT/WHAT NO/FILTER TAKES");
        // Where ore goes in: a marked floor in front of the only orange stack.
        h.fill(262, 69, 100, 264, 69, 102, "minecraft:yellow_concrete");
        h.set(263, 70, 100, ORANGE);
        Lights.sign(h.to(263, 70, 101), "ORE IN HERE/THEN PULL/THE LEVER");
        // The lever on its own low post with a yellow mark.
        h.set(261, 70, 104, IRON).set(261, 69, 104, "minecraft:yellow_concrete").set(261, 69, 105, "minecraft:yellow_concrete");
        h.set(LEVER.getX(), LEVER.getY(), LEVER.getZ(), "minecraft:lever[face=floor,facing=north]").works(LEVER.getX(), LEVER.getY(), LEVER.getZ(), RUN, How.FLIP);
        Lights.sign(h.to(261, 70, 105), "SORTING LINE/START / STOP");
        // The shut hatch where the outgoing lane will go through.
        h.fill(251, 70, 108, 251, 72, 108, DARK);
        h.fill(250, 72, 109, 250, 73, 109, DARK).fill(250, 70, 109, 250, 71, 109, "minecraft:iron_bars");
        Lights.sign(h.to(250, 72, 108).turned(Rotation.CLOCKWISE_180), "TO ORE HALL");
        Lights.sign(h.to(250, 73, 108).turned(Rotation.CLOCKWISE_180), "NOT JOINED YET");
    }

    // ---------------------------------------------------------------- the control booth

    private static void booth(Builder b, Kit h) {
        String post = "create:metal_girder[axis=y]|minecraft:iron_bars";
        for (int x = 244; x <= 248; x++) for (int z : new int[]{96}) h.set(x, 70, z, DARK).fill(x, 71, z, x, 72, z, PANE);
        for (int z = 88; z <= 95; z++) if (z != 93 && z != 94) h.set(248, 70, z, DARK).fill(248, 71, z, 248, 72, z, PANE);
        for (int[] p : new int[][]{{248, 88}, {248, 92}, {248, 95}, {248, 96}}) h.fill(p[0], 70, p[1], p[0], 72, p[1], post);
        h.fill(244, 73, 88, 248, 73, 88, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars").fill(244, 73, 96, 248, 73, 96, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
        h.fill(248, 73, 89, 248, 73, 95, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
        h.fill(244, 74, 88, 248, 74, 96, "allclear:hull_plate_dark_slab[type=bottom]");
        h.set(246, 73, 93, "minecraft:lantern[hanging=true]");
        Props.draw("console", Kit.at(b, 244, 70, 94, Direction.EAST), 0);
        h.set(246, 70, 93, SEAT);
        h.set(244, 70, 95, "allclear:hull_plate_slab[type=top]").set(244, 71, 95, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.set(245, 70, 91, "allclear:hull_plate_slab[type=top]").lectern(244, 70, 91, Direction.EAST, shiftBook());
        h.lay(245, 71, 91, "minecraft:paper", 2);
        h.set(248, 73, 93, DARK);
        Lights.sign(h.to(249, 73, 93).turned(Rotation.COUNTERCLOCKWISE_90), "CONTROL BOOTH");
    }

    private static ItemStack shiftBook() {
        ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
        s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Label, item 31"), "I. Prys", 0,
                List.of(Filterable.passThrough(Component.literal("Item 31. Button, brown, age uncertain. Possibly ceremonial. I. Prys\n\nIOAN. LOOK AT YOUR COAT. SEFA"))), true));
        return s;
    }

    // ---------------------------------------------------------------- the reject pile

    private static void reject(Kit h) {
        // The old heap behind its gate.
        String[] rock = {"minecraft:cobblestone", "minecraft:tuff", "minecraft:cobbled_deepslate", "minecraft:gravel", "minecraft:andesite"};
        for (int x = 244; x <= 246; x++) for (int z = 101; z <= 105; z++) {
            int high = 3 - (x - 244) - (z == 101 || z == 105 ? 1 : 0);
            for (int y = 0; y < high; y++) h.set(x, 70 + y, z, rock[h.roll(x, y, z, 5, rock.length)]);
        }
        h.set(247, 70, 102, "minecraft:cobblestone_slab[type=bottom]").set(247, 70, 104, "minecraft:cobbled_deepslate_slab[type=bottom]");
        for (int z : new int[]{101, 105}) h.fill(248, 70, z, 248, 72, z, DARK);
        h.fill(248, 72, 102, 248, 72, 104, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
        String bars = "minecraft:iron_bars[north=true,south=true]";
        for (int z = 102; z <= 104; z++) {
            h.set(248, 70, z, bars).shows(248, 70, z, GATE, bars, "minecraft:gravel");
            h.set(248, 71, z, bars).shows(248, 71, z, GATE, bars, "minecraft:air");
        }
        h.shows(247, 70, 103, GATE, "minecraft:air", "minecraft:cobblestone");
        h.set(248, 70, 107, IRON).set(248, 69, 107, "minecraft:yellow_concrete").set(247, 69, 107, "minecraft:yellow_concrete");
        h.set(248, 71, 107, "minecraft:lever[face=floor,facing=north]").works(248, 71, 107, GATE, How.FLIP);
        Lights.sign(h.to(248, 70, 108), "REJECT GATE/OLD HEAP");
    }

    // ---------------------------------------------------------------- the incoming chute

    private static void incoming(Kit h) {
        // The chute from the pit, shut until the pit is joined.
        h.fill(264, 74, 88, 264, 80, 89, SHEET + "[axis=y]");
        h.fill(263, 74, 88, 263, 75, 89, ORANGE).fill(265, 74, 88, 265, 75, 89, ORANGE);
        h.set(264, 73, 89, "minecraft:iron_trapdoor[half=top,facing=south]");
        Lights.sign(h.to(264, 74, 90), "INCOMING CHUTE/SHUT");
        h.set(264, 70, 88, "minecraft:raw_iron_block").set(265, 70, 88, "minecraft:raw_copper_block").set(264, 71, 88, "minecraft:cobblestone_slab[type=bottom]");
        h.set(263, 70, 88, "minecraft:cobblestone").set(264, 70, 89, "allclear:cradlite_ore").set(266, 70, 88, "minecraft:tuff_slab[type=bottom]");
        h.set(265, 70, 89, "minecraft:cobbled_deepslate_slab[type=bottom]").set(263, 70, 89, "minecraft:cobblestone_slab[type=bottom]");
    }

    // ---------------------------------------------------------------- the finds

    private static void finds(Kit h) {
        h.fill(268, 70, 100, 268, 70, 107, SHEET + "[axis=z]");
        h.fill(268, 73, 100, 268, 73, 107, "allclear:hull_plate_dark_slab[type=top]");
        h.fill(268, 71, 100, 268, 72, 100, DARK).fill(268, 71, 107, 268, 72, 107, DARK);
        for (int z : new int[]{102, 105}) h.set(268, 72, z, "minecraft:lantern[hanging=true]");
        h.lay(268, 71, 101, "minecraft:clay_ball", 1);
        h.lay(268, 71, 102, "minecraft:bone_meal", 0);
        h.lay(268, 71, 103, "minecraft:dark_oak_button", 0);
        h.lay(268, 71, 104, "minecraft:minecart", 0);
        h.set(268, 71, 106, "minecraft:chiseled_stone_bricks");
        h.fill(268, 74, 101, 268, 75, 106, PALE);
        Lights.sign(h.to(267, 75, 103).turned(Rotation.CLOCKWISE_90), "THE STRANGEST/THINGS WE/EVER DUG UP");
        Lights.sign(h.to(267, 74, 103).turned(Rotation.CLOCKWISE_90), "FINDS/PLEASE DO NOT/CLAIM THEM/I. PRYS");
        Lights.note(h.to(267, 73, 101).turned(Rotation.CLOCKWISE_90), "clay pipe/tooth");
        Lights.note(h.to(267, 73, 104).turned(Rotation.CLOCKWISE_90), "ITEM 31/button/toy digger");
        Lights.note(h.to(267, 73, 106).turned(Rotation.CLOCKWISE_90), "COUSIN");
    }

    // ---------------------------------------------------------------- everything around

    private static void around(Builder b, Kit h) {
        // North wall, beside the booth and behind the stores walk.
        Props.draw("radio-rack", Kit.at(b, 245, 70, 88, Direction.SOUTH), 0);
        Props.draw("rock-shelf", Kit.at(b, 250, 70, 88, Direction.SOUTH), 0);
        Props.draw("core-samples", Kit.at(b, 253, 70, 88, Direction.SOUTH), 1);
        Props.draw("parts-bins", Kit.at(b, 258, 70, 88, Direction.SOUTH), 0);
        // East wall, north of the finds.
        Props.draw("spares-rack", Kit.at(b, 268, 70, 91, Direction.WEST), 0);
        Props.draw("sweeping", Kit.at(b, 268, 70, 96, Direction.WEST), 1);
        // Standing on the floor between the north wall and the stores.
        Props.draw("pallet", Kit.at(b, 251, 70, 93, Direction.SOUTH), 2);
        Props.draw("tool-cart", Kit.at(b, 256, 70, 92, Direction.SOUTH), 0);
        Props.draw("pump", Kit.at(b, 258, 70, 93, Direction.SOUTH), 1);
        // South wall, west of the lane and east of the door.
        Props.draw("bins", Kit.at(b, 247, 70, 108, Direction.NORTH), 0);
        Props.draw("hard-hats", Kit.at(b, 267, 70, 108, Direction.NORTH), 0);
        Props.draw("notices", Kit.at(b, 264, 70, 108, Direction.NORTH), 1);
        // West wall, between the booth and the heap.
        Props.draw("gauge-stand", Kit.at(b, 244, 70, 99, Direction.EAST), 0);
        // Lamp poles and spilled ore.
        for (int[] p : new int[][]{{265, 93}, {265, 106}}) {
            h.set(p[0], 70, p[1], IRON).fill(p[0], 71, p[1], p[0], 72, p[1], "minecraft:iron_bars").set(p[0], 73, p[1], "minecraft:lantern");
        }
        pile(h, 244, 108, 1, -1);
        pile(h, 268, 88, -1, 1);
        for (int[] d : new int[][]{{247, 99}, {262, 92}, {254, 91}, {263, 106}, {249, 93}, {266, 100}}) h.set(d[0], 70, d[1], "minecraft:light_gray_carpet");
    }

    private static void pile(Kit h, int x, int z, int dx, int dz) {
        h.set(x, 70, z, "minecraft:raw_iron_block").set(x, 71, z, "minecraft:cobbled_deepslate_slab[type=bottom]");
        h.set(x + dx, 70, z, "allclear:cradlite_ore").set(x, 70, z + dz, "minecraft:cobbled_deepslate_stairs[facing=north]");
        h.set(x + dx, 70, z + dz, "minecraft:tuff_slab[type=bottom]");
    }

    // ---------------------------------------------------------------- the line

    private static void filter(Builder b, Kit h, int x, String item) {
        h.set(x, 71, 99, "create:brass_belt_funnel[facing=south,shape=pulling]").data(x, 71, 99, t -> t.put("Filter", Kit.item(item).save(b.level().registryAccess())));
        Works.drawer(h.to(x, 71, 98).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), 1, true, item + "*1");
    }

    /** The water, the wheel, the clutch, the cogs, the belt and all that stands on it: drawn once, in one piece. */
    private static void line(Builder b) {
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        String glass = "create:framed_glass|minecraft:glass";
        // The wheel pit under the floor: water falls past the wheel and stays where it is.
        h.set(263, 68, 96, IRON).set(264, 68, 96, IRON);
        h.fill(264, 69, 95, 264, 70, 95, IRON).fill(265, 69, 96, 265, 70, 96, IRON).fill(264, 69, 97, 264, 70, 97, glass).set(263, 70, 96, glass);
        h.set(264, 69, 96, "minecraft:water[level=8]").set(264, 70, 96, "minecraft:water[level=0]");
        h.set(263, 69, 96, "create:water_wheel[facing=south]");
        h.set(263, 69, 97, "create:clutch[axis=z,powered=true]").shows(262, 69, 97, RUN, "minecraft:redstone_block", DARK);
        h.set(263, 69, 98, "create:large_cogwheel[axis=z]").set(262, 70, 98, "create:cogwheel[axis=z]");
        for (int x = 250; x <= 262; x++)
            h.set(x, 70, 99, "create:belt[facing=west,slope=horizontal,casing=false,part=" + (x == 262 ? "start" : x == 250 ? "end" : "middle") + "]");
        // The bin: a player's ore goes in here, and a funnel lays it on the belt. Some is waiting already.
        h.set(263, 70, 99, ORANGE);
        Works.drawer(h.to(BIN.getX(), BIN.getY(), BIN.getZ()), 4, false, "minecraft:raw_copper*48", "minecraft:raw_gold*48", "minecraft:cobblestone*32");
        // A chute over it, to be seen from the door.
        h.fill(263, 74, 99, 263, 79, 99, "createdeco:iron_sheet_metal[axis=y]|minecraft:iron_block").set(263, 73, 99, ORANGE).set(263, 72, 99, "minecraft:iron_trapdoor[half=top]");
        Lights.sign(h.to(263, 73, 100), "ORE GOES IN/HERE");
        Lights.sign(h.to(265, 72, 101), "SORTED ORE/COLLECT BEHIND/GO ROUND HERE >");
        h.fill(266, 69, 95, 267, 69, 101, "minecraft:polished_andesite");
        // A pale kerb and warm light set the dark belt off from what stands behind it.
        h.fill(251, 70, 100, 261, 70, 100, "allclear:hull_plate_slab[type=bottom]");
        for (int x : new int[]{252, 255, 258}) h.set(x, 75, 100, "minecraft:ochre_froglight");
        // Two places still waiting for their ore, like the three that have it.
        for (int x : new int[]{252, 254}) h.set(x, 75, 98, "minecraft:chain").set(x, 74, 98, glass);
        h.set(262, 71, 99, "create:andesite_belt_funnel[facing=west,shape=pushing]");
        // The three stores, each behind its filter, and two more for a player's own.
        for (int x = 252; x <= 260; x += 2) h.set(x, 70, 98, DARK);
        filter(b, h, 260, "minecraft:raw_iron");
        filter(b, h, 258, "minecraft:raw_copper");
        filter(b, h, 256, "minecraft:raw_gold");
        Works.drawer(h.to(254, 71, 98).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), 1, false);
        Works.drawer(h.to(252, 71, 98).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), 1, false);
        // The end of the belt: everything no filter took.
        h.set(249, 70, 99, DARK);
        Works.drawer(h.to(249, 71, 99), 4, false);
        h.set(250, 71, 99, "create:andesite_belt_funnel[facing=east,shape=retracted]");
    }
}
