package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * W4, Smeltery. Its card is in docs/cradle/rooms.md. Four blast furnaces on the north wall under one hood. Each takes raw iron from
 * the bin over it and coal from the one behind, through hoppers; the ingots run east along a row of hoppers under the furnaces into
 * one drawer. The lever unlocks the hoppers.
 */
public final class Smeltery {
    private static final String ON = "W4:line", VENTS = "W4:vents", IRON = "create:industrial_iron_block", ORANGE = "allclear:hull_plate_orange",
            DARK = "allclear:hull_plate_dark", PALE = "allclear:hull_plate", SCORCH = "allclear:hull_plate_scorched", GRIMY = "allclear:hull_plate_grimy",
            SLAB = "allclear:hull_plate_dark_slab", STAIR = "allclear:hull_plate_dark_stairs", GIRDER = "create:metal_girder",
            SHEET = "createdeco:iron_sheet_metal", BARS = "createdeco:industrial_iron_bars", BRICK = "minecraft:bricks",
            DUSK = "createdeco:dusk_bricks|minecraft:deepslate_bricks", PIPE = "create:glass_fluid_pipe", GLASS = "create:framed_glass|minecraft:glass",
            GLOW = "minecraft:ochre_froglight";
    private static final int[] FURNACES = {87, 91, 95, 99};

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(95, 71, 91)
            .clear(86, 70, 92, 104, 72, 95, "the furnace men's aisle, hot and kept bare")
            .clear(87, 70, 97, 102, 72, 99, "the lane between the channel and the casting tables")
            .clear(93, 70, 103, 97, 72, 108, "the way in")
            .clear(83, 70, 97, 86, 72, 108, "three marked squares, empty for the player")
            .clear(103, 70, 99, 106, 72, 102, "one marked square, empty for the player")
            .target("lever", 100, 70, 106).target("furnaces", 95, 70, 92).target("ingot store", 103, 70, 92)
            .target("mixer", 85, 70, 98).target("smelter", 85, 70, 102).target("infuser", 85, 70, 106).target("foundry", 104, 70, 100)
            .target("wash", 106, 70, 106).target("valve", 102, 70, 94)
            .allow("minecraft:hopper", "functionalstorage:framed_1", "minecraft:blast_furnace")
            .whole("W4_line", new Box(85, 70, 89, 104, 73, 92), Smeltery::line)
            .view("furnaces", 91, 71, 99, 97, 74, 91).view("wash", 102, 72, 103, 108, 71, 108).view("tables", 103, 73, 106, 93, 70, 99)
            .line(new BlockPos(100, 71, 105), feeds(), Map.of(new BlockPos(103, 70, 91), "minecraft:iron_ingot"));

    private Smeltery() {}

    private static Map<BlockPos, String> feeds() {
        var m = new LinkedHashMap<BlockPos, String>();
        for (int x : FURNACES) {
            m.put(new BlockPos(x, 73, 91), "minecraft:raw_iron");
            m.put(new BlockPos(x, 72, 90), "minecraft:coal");
        }
        return m;
    }

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = lab(b);
        floor(h);
        channel(h);
        walls(b, r, h);
        ceiling(h);
        furnaces(h);
        hood(h);
        casting(h);
        alloy(b, r);
        front(b, r, h);
        wash(b, r, h);
        corners(b, r, h);
        finds(h);
    }

    /** A hand whose u, v, d are the lab's own x, y, z. */
    private static Kit lab(Builder b) { return Kit.at(b, 0, 0, 0, Direction.SOUTH); }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        h.fill(82, 69, 88, 108, 69, 109, "minecraft:polished_andesite");
        for (int x = 82; x <= 108; x++) for (int z = 88; z <= 97; z++) h.set(x, 69, z, h.roll(x, 69, z, 1, 11) == 0 ? "minecraft:granite" : BRICK);
        h.fill(82, 69, 98, 108, 69, 98, ORANGE);
        h.fill(82, 69, 88, 82, 69, 109, DARK).fill(108, 69, 88, 108, 69, 109, DARK);
        // Soot in front of the fire doors, and the worn way in.
        for (int x : FURNACES) h.fill(x - 1, 69, 92, x + 1, 69, 92, DUSK).set(x, 69, 93, DUSK);
        h.fill(92, 69, 103, 92, 69, 109, ORANGE).fill(98, 69, 103, 98, 69, 109, ORANGE);
        h.fill(93, 69, 103, 97, 69, 109, IRON);
    }

    /** Lava under glass: a brick trough one wide, closed all round, sources only. */
    private static void channel(Kit h) {
        h.fill(85, 67, 95, 105, 67, 97, DUSK).fill(85, 68, 95, 105, 68, 97, DUSK);
        h.fill(86, 68, 96, 104, 68, 96, "minecraft:lava");
        for (int x = 86; x <= 104; x++) h.set(x, 69, 96, (x - 86) % 6 == 0 ? IRON : GLASS);
        h.fill(85, 69, 95, 105, 69, 95, IRON).fill(85, 69, 97, 105, 69, 97, IRON).set(85, 69, 96, IRON).set(105, 69, 96, IRON);
    }

    private static void walls(Builder b, Box r, Kit h) {
        // North: brick and plate that the heat has darkened, orange ribs only at the two ends.
        for (int x = 82; x <= 108; x++) for (int y = 70; y <= 80; y++) {
            int roll = h.roll(x, y, 88, 2, 7);
            String s = y <= 70 ? DARK : y <= 76 ? (x < 85 || x > 101 ? (roll == 0 ? GRIMY : PALE) : roll < 2 ? SCORCH : roll == 2 ? GRIMY : DUSK) : y == 77 ? DARK : (roll < 2 ? GRIMY : PALE);
            h.set(x, y, 88, s);
        }
        for (int x : new int[]{82, 85, 103, 107}) {
            h.fill(x, 70, 88, x, 80, 88, ORANGE).fill(x, 78, 89, x, 80, 89, ORANGE).set(x, 80, 90, ORANGE);
            Lights.lamp(h.to(x, 75, 89), Lamp.GUIDE, 0);
        }
        for (int x : new int[]{89, 93, 97, 101}) h.fill(x, 70, 89, x, 75, 89, PIPE + "[axis=y]").set(x, 73, 89, "create:copper_casing");
        for (int x : new int[]{83, 105}) {
            h.fill(x, 74, 89, x + 1, 74, 89, SLAB + "[type=top]").fill(x, 77, 89, x + 1, 77, 89, "allclear:hull_vent[facing=south]");
            Lights.lamp(h.to(x, 76, 89), Lamp.STRIP, 0);
        }
        Kit east = Shells.wallOf(b, r, Direction.EAST), west = Shells.wallOf(b, r, Direction.WEST), south = Shells.wallOf(b, r, Direction.SOUTH);
        Shells.wall(west, 22, 11, Style.WORKS, Bay.PIPES, Bay.PANEL, Bay.TANKS, Bay.FAN);
        Shells.wall(east, 22, 11, Style.WORKS, Bay.TOOLS, Bay.CABLES, Bay.PANEL, Bay.SHELVES);
        Shells.wall(south, 12, 11, Style.WORKS, Bay.PANEL, Bay.BOARD);
        Shells.wall(south.to(15, 0, 0), 12, 11, Style.WORKS, Bay.GIRDERS, Bay.PANEL);
        south.fill(11, 5, 0, 15, 10, 0, PALE).fill(11, 7, 0, 15, 7, 0, "allclear:hull_vent[facing=south]").fill(11, 9, 0, 15, 9, 0, ORANGE);
        Shells.door(south.to(11, 0, 0), 5, 4, 5, Style.WORKS, "minecraft:orange_concrete", "SMELTERY");
        south.air(11, 0, -1, 15, 3, -1);
        // A band of pale plate lamps along both long sides.
        for (Kit side : new Kit[]{east, west}) for (int u = 3; u <= 19; u += 4) Lights.lamp(side.to(u, 6, 1), Lamp.STRIP, 0);
        Works.portFrame(south.to(108 - 91, 0, 0), true, DARK);
        Works.portFrame(south.to(108 - 99, 0, 0), false, DARK);
    }

    private static void ceiling(Kit h) {
        h.fill(82, 81, 88, 108, 81, 109, PALE);
        for (int x : new int[]{84, 90, 102, 106}) {
            h.fill(x, 80, 89, x, 80, 109, ORANGE);
            h.set(x, 79, 109, ORANGE);
        }
        for (int z : new int[]{94, 100, 106}) h.fill(82, 80, z, 108, 80, z, GIRDER + "[axis=x,x=true]");
        h.fill(96, 80, 94, 96, 80, 109, DARK);
        for (int z = 95; z <= 107; z += 3) h.set(96, 79, z, "oritech:ceiling_light[face=ceiling,facing=south]|" + GLOW);
        for (int x : new int[]{87, 99, 104}) for (int z : new int[]{97, 103}) h.set(x, 80, z, GLOW);
        h.fill(87, 80, 95, 87, 80, 109, SHEET + "[axis=z]").fill(99, 80, 95, 99, 80, 99, PIPE + "[axis=z]");
        for (int x : new int[]{86, 104}) for (int z : new int[]{92, 103}) Lights.lamp(h.to(x, 80, z), Lamp.PENDANT, 5);
        for (int x : new int[]{92, 100}) Lights.lamp(h.to(x, 80, 106), Lamp.PENDANT, 4);
    }

    // ---------------------------------------------------------------- the hero

    /** The four bodies: brick and steel three wide round each furnace, a glowing window each side. */
    private static void furnaces(Kit h) {
        for (int x : FURNACES) {
            for (int s : new int[]{-1, 1}) {
                h.fill(x + s, 70, 89, x + s, 73, 90, DUSK);
                h.set(x + s, 70, 90, BRICK).set(x + s, 71, 90, GLOW).set(x + s, 71, 91, GLASS);
                h.set(x + s, 73, 91, IRON);
            }
            h.fill(x, 70, 89, x, 73, 89, DUSK);
            h.set(x, 73, 90, IRON);
        }
        // The charging gantry: what was waiting to go in, lit from the hood over it.
        h.fill(85, 74, 89, 101, 74, 91, "allclear:hull_plate_scorched_slab[type=top]").fill(85, 74, 92, 101, 74, 92, ORANGE);
        String[] ore = {"minecraft:raw_iron", "minecraft:raw_copper", "minecraft:raw_gold", "minecraft:coal"};
        for (int x = 86; x <= 100; x++) {
            h.lay(x, 75, 91, ore[h.roll(x, 75, 91, 5, 4)], h.roll(x, 75, 91, 6, 8));
            h.set(x, 75, 92, BARS);
        }
        for (int x : FURNACES) h.set(x, 75, 89, SHEET + "[axis=y]").set(x, 75, 90, STAIR + "[facing=north,half=top]");
        for (int x : new int[]{85, 89, 93, 97, 101}) h.set(x, 75, 92, IRON);
    }

    private static void hood(Kit h) {
        h.fill(85, 76, 89, 101, 76, 91, SHEET + "[axis=x]").fill(85, 76, 92, 101, 76, 92, DARK).fill(85, 77, 89, 101, 77, 92, DARK);
        h.fill(85, 77, 92, 101, 77, 92, ORANGE);
        h.fill(86, 78, 89, 100, 78, 91, "allclear:hull_plate_grimy_slab[type=bottom]");
        for (int x : FURNACES) {
            h.fill(x, 78, 89, x, 80, 90, IRON).fill(x - 1, 79, 89, x + 1, 79, 89, SHEET + "[axis=x]");
            h.set(x, 80, 91, SLAB + "[type=top]");
        }
        // Its vents: shut flaps, and the fire's light behind when the wheel opens them.
        for (int x = 86; x <= 100; x++) {
            if (x >= 91 && x <= 95) continue;
            h.set(x, 76, 92, GLOW);
            h.shows(x, 76, 93, VENTS, "minecraft:iron_trapdoor[facing=south,open=true,half=bottom]", "minecraft:iron_trapdoor[facing=south,open=false,half=top]");
        }
        // The name of the room's work, on the hood's own front.
        h.fill(91, 76, 92, 95, 76, 92, ORANGE);
        Lights.sign(h.to(93, 76, 93), "THE SMELTERY");
        Lights.sign(h.to(94, 76, 93), "IRON INGOTS/FROM RAW IRON");
        Lights.sign(h.to(92, 76, 93), "2 FURNACES/BLAST 4");
        for (int x : new int[]{91, 95}) Lights.lamp(h.to(x, 76, 93), Lamp.BULKHEAD, 0);
        // The wheel on its post, and the pipe from it up to the hood.
        h.fill(102, 70, 92, 102, 75, 92, PIPE + "[axis=y]").set(102, 70, 92, IRON).set(102, 71, 92, "create:copper_casing");
        h.set(102, 76, 92, "create:copper_casing");
        h.set(102, 71, 93, "create:copper_valve_handle[facing=south]|minecraft:lever[face=wall,facing=south]").works(102, 71, 93, VENTS, How.FLIP);
        Lights.sign(h.to(102, 70, 93), "OPEN THE HOOD/BEFORE LUNCH/NOT DURING/T.");
        // Numbers on the works.
        Lights.sign(h.to(86, 73, 92), "1 FEED");
        Lights.sign(h.to(103, 71, 92), "3 INGOTS");
        h.fill(103, 70, 90, 103, 71, 90, IRON).set(103, 71, 91, IRON).set(104, 70, 91, IRON);
    }

    // ---------------------------------------------------------------- casting

    private static void casting(Kit h) {
        String[][] pour = {{"minecraft:iron_ingot", "minecraft:iron_ingot"}, {"minecraft:copper_ingot", "minecraft:copper_ingot"}, {"minecraft:gold_ingot", "minecraft:gold_ingot"}};
        for (int i = 0; i < 3; i++) {
            int x = 90 + 4 * i;
            h.fill(x, 70, 100, x + 2, 70, 102, "minecraft:polished_blackstone_slab[type=top]").set(x, 70, 100, IRON).set(x + 2, 70, 100, IRON).set(x, 70, 102, IRON).set(x + 2, 70, 102, IRON);
            for (int u = 0; u < 3; u++) for (int d = 0; d < 3; d++) {
                if ((u + d + i) % 2 == 0) h.lay(x + u, 71, 100 + d, pour[i][u % 2], (d + i) % 4 * 2);
                else h.set(x + u, 71, 100 + d, "minecraft:heavy_weighted_pressure_plate");
            }
        }
        // The rail over them, its chains and ladles, all above a head.
        h.fill(88, 76, 101, 102, 76, 101, GIRDER + "[axis=x,x=true]");
        for (int x : new int[]{88, 102}) h.fill(x, 77, 101, x, 80, 101, "minecraft:chain");
        for (int x : new int[]{90, 100, 101}) h.set(x, 75, 101, "minecraft:chain").set(x, 74, 101, x == 100 ? "minecraft:lava_cauldron" : "minecraft:cauldron");
        h.set(89, 75, 101, "minecraft:chain").set(89, 74, 101, "minecraft:grindstone[face=ceiling]");
    }

    // ---------------------------------------------------------------- places for the player

    private static void alloy(Builder b, Box r) {
        Kit west = Shells.wallOf(b, r, Direction.WEST), east = Shells.wallOf(b, r, Direction.EAST);
        String[] names = {"MIXER", "SMELTER", "INFUSER"};
        for (int i = 0; i < 3; i++) {
            int u = 109 - 100 - 4 * i;
            Works.square(west.to(u, 0, 1), 4, 4, names[i]);
            Works.hookups(west.to(u + 1, 0, 0));
        }
        Works.square(east.to(11, 0, 2), 4, 4, "FOUNDRY");
        Works.hookups(east.to(12, 0, 0));
    }

    // ---------------------------------------------------------------- at the door

    private static void front(Builder b, Box r, Kit h) {
        Works.sample(h.to(92, 70, 104), "minecraft:raw_iron", true, false);
        Works.sample(h.to(98, 70, 104), "minecraft:iron_ingot", false, false);
        h.set(91, 70, 104, IRON);
        Lights.sign(h.to(91, 70, 105), "IN/RAW IRON");
        h.set(99, 70, 104, IRON);
        Lights.sign(h.to(99, 70, 105), "OUT/IRON INGOTS");
        // The one lever, on its post.
        h.fill(100, 70, 104, 100, 71, 104, ORANGE);
        h.set(100, 71, 105, "minecraft:lever[face=wall,facing=south]").works(100, 71, 105, ON, How.FLIP);
        Lights.sign(h.to(100, 70, 105), "SMELTERY/START/STOP");
        h.shows(100, 72, 104, ON, "createdeco:yellow_industrial_iron_lamp[facing=up,lit=false,inverted=false]", "createdeco:yellow_industrial_iron_lamp[facing=up,lit=true,inverted=true]");
        // Along the south wall.
        Kit south = Shells.wallOf(b, r, Direction.SOUTH);
        south.fill(19, 1, 0, 21, 4, 0, DARK).fill(5, 1, 0, 7, 4, 0, DARK);
        h.set(99, 71, 108, "minecraft:air");
        Props.draw("fire-point", south.to(19, 0, 1), 0);
        Props.draw("hard-hats", south.to(5, 0, 1), 1);
    }

    private static void wash(Builder b, Box r, Kit h) {
        Kit east = Shells.wallOf(b, r, Direction.EAST);
        h.fill(104, 69, 104, 108, 69, 109, "minecraft:white_concrete");
        for (int x = 104; x <= 108; x++) for (int z = 104; z <= 109; z++) if ((x + z) % 2 == 0) h.set(x, 69, z, "minecraft:light_gray_concrete");
        Works.drain(h.to(105, 70, 107));
        h.fill(108, 70, 104, 108, 73, 109, PALE).fill(108, 74, 104, 108, 74, 109, ORANGE);
        // The sink, its tap and the looking glass.
        h.set(107, 70, 106, "minecraft:water_cauldron[level=3]").set(107, 70, 107, "minecraft:water_cauldron[level=2]");
        h.set(107, 71, 106, "minecraft:tripwire_hook[facing=west]").set(108, 72, 106, GLASS).set(108, 72, 107, GLASS);
        // The towel, and the gloves on their nail with the note over them.
        h.set(107, 72, 108, "minecraft:white_wall_banner[facing=west]");
        h.set(107, 71, 105, "minecraft:tripwire_hook[facing=west]");
        Kit w = east.to(105 - 88, 0, 1);
        w.lay(0, 1, 0, Direction.SOUTH, "aether:leather_gloves", 0);
        Lights.note(east.to(105 - 88, 2, 1), "Still good./- T.");
        Lights.lamp(east.to(107 - 88, 3, 1), Lamp.BULKHEAD, 0);
        h.set(107, 70, 104, SLAB + "[type=top]").set(107, 71, 104, "supplementaries:jar[facing=south]").set(106, 70, 109, "create:orange_seat").set(107, 70, 109, "minecraft:flower_pot");
        h.set(105, 70, 109, "minecraft:cauldron").set(108, 70, 108, IRON).set(107, 70, 108, IRON);
    }

    private static void corners(Builder b, Box r, Kit h) {
        Kit west = Shells.wallOf(b, r, Direction.WEST), east = Shells.wallOf(b, r, Direction.EAST);
        // The wall behind each set is solid, for its hooks.
        west.fill(13, 1, 0, 20, 4, 0, DARK);
        east.fill(5, 1, 0, 14, 4, 0, DARK);
        // West of the furnaces: Tibor's anvil and the tools (u runs north from z 109).
        Props.draw("anvil", west.to(13, 0, 1), 0);
        Props.draw("tool-wall", west.to(17, 0, 1), 1);
        // East: pipes, and the shelves by the foundry.
        Props.draw("pipe-rack", east.to(5, 0, 1), 1);
        Props.draw("gauge-stand", east.to(9, 0, 1), 0);
        Props.draw("shelf-unit", east.to(12, 0, 1), 2);
        // Three piles against the walls: coal, ore and slag.
        pile(h, 83, 89, "minecraft:coal_block", "minecraft:blackstone_slab[type=bottom]");
        pile(h, 105, 89, "minecraft:raw_iron_block", "minecraft:granite_slab[type=bottom]");
        pile(h, 105, 93, "minecraft:tuff", "minecraft:cobbled_deepslate_slab[type=bottom]");
        // A barrow and a lamp.
        h.set(106, 70, 97, "create:brown_toolbox[facing=west]|minecraft:barrel").set(107, 70, 97, IRON).set(107, 71, 97, "minecraft:lantern");
    }

    private static void pile(Kit h, int x, int z, String block, String slab) {
        h.set(x, 70, z, block).set(x + 1, 70, z, block).set(x, 70, z + 1, block).set(x, 71, z, block);
        h.set(x + 2, 70, z, slab).set(x + 1, 70, z + 1, slab).set(x, 70, z + 2, slab).set(x + 1, 71, z, slab).set(x, 71, z + 1, slab);
    }

    private static void finds(Kit h) {
        // A spoon he cast himself, by the anvil.
        h.set(84, 70, 92, IRON).lay(84, 71, 92, "minecraft:iron_shovel", 1);
        // Jun's sandwich, black, on top of the hood.
        h.set(101, 78, 92, SLAB + "[type=bottom]").lay(101, 78, 91, "farmersdelight:bacon_sandwich", 0);
        // The last pour, on the third table's corner.
        h.lay(100, 71, 102, "minecraft:iron_ingot", 2);
        h.set(101, 70, 102, "farmersdelight:canvas_wall_sign[facing=east]|minecraft:birch_wall_sign[facing=east]")
                .write(101, 70, 102, "G T I L S P J", net.minecraft.world.item.DyeColor.BLACK, false);
        // A fan from sheet scrap, on a case by the door.
        h.set(101, 70, 108, IRON).set(101, 71, 108, "minecraft:lightning_rod[facing=up]").lay(101, 72, 108, "create:propeller", 1);
        // Farida's colour tiles, orange last.
        String[] tile = {"blue", "green", "red", "yellow", "orange"};
        for (int i = 0; i < 5; i++) {
            h.set(85 + i, 70, 109, SLAB + "[type=top]");
            h.lay(85 + i, 71, 109, "minecraft:" + tile[i] + "_glazed_terracotta", 0);
        }
    }

    // ---------------------------------------------------------------- the line

    private static void upgrade(Kit h, int x, int y, int z) {
        h.data(x, y, z, t -> {
            var slot = new net.minecraft.nbt.CompoundTag();
            slot.putInt("Slot", 0);
            slot.putString("id", "functionalstorage:netherite_upgrade");
            slot.putInt("count", 1);
            var items = new net.minecraft.nbt.ListTag();
            items.add(slot);
            t.getCompound("storageUpgrades").put("Items", items);
        });
    }

    private static void store(Kit h, int x, int y, int z, String items) {
        Works.drawer(h.to(x, y, z), 1, true, items);
        upgrade(h, x, y, z);
    }

    /** Furnaces, hoppers, bins and the switch's blocks: drawn once, after the room. */
    private static void line(Builder b) {
        Kit h = lab(b);
        for (int x = 87; x <= 102; x++) h.set(x, 70, 91, "minecraft:hopper[facing=east,enabled=false]");
        store(h, 103, 70, 91, "minecraft:iron_ingot*1");
        for (int x : FURNACES) {
            h.set(x, 71, 91, "minecraft:blast_furnace[facing=south]");
            h.set(x, 72, 91, "minecraft:hopper[facing=down,enabled=false]");
            h.set(x, 71, 90, "minecraft:hopper[facing=south,enabled=false]");
            store(h, x, 73, 91, "minecraft:raw_iron*3000");
            store(h, x, 72, 90, "minecraft:coal*500");
            // Stopped, these lock the hoppers; running, they are plain plate.
            h.shows(x, 70, 90, ON, "minecraft:redstone_block", IRON);
            h.shows(x + 1, 72, 91, ON, "minecraft:redstone_block", ORANGE);
            h.set(x + 1, 72, 92, "createdeco:decal_fire[face=wall,facing=south]");
        }
    }
}
