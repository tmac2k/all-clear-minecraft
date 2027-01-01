package com.tmac2k.allclear.cradle.rooms;

import static com.tmac2k.allclear.cradle.rooms.ControlTower.*;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * T2, Ore Works, over the Ore Hall: an orange headframe with its wheel over the lift, a low dust house to the west, the
 * changing room to the east, and the sample yard open to the sky between the gate and the dust house. Story: Sefa.
 */
public final class OreWorks {
    private static final String WHISTLE = "T2:whistle";

    public static final CradleSpec SPEC = new CradleSpec().hero(130, 116, 91)
            .target("shift whistle", 133, 100, 104).target("changing room", 143, 100, 100).target("dust house", 117, 100, 95).target("sample yard", 119, 100, 104)
            .clear(128, 99, 92, 132, 102, 109, "the way from the gate to the lift")
            .view("outside-front", 112, 100, 120, 130, 109, 94).view("outside-back", 150, 100, 76, 128, 108, 94)
            .view("yard", 127, 100, 108, 114, 100, 100).view("dust", 120, 100, 97, 113, 102, 89)
            .view("changing", 140, 100, 108, 146, 101, 90).view("from-lift", 130, 100, 93, 130, 101, 110)
            .then(WHISTLE, (level, at, on, player) -> {
                if (!on) return;
                level.playSound(null, at, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 3F, 0.7F);
                level.playSound(null, at, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 3F, 0.9F);
                level.playSound(null, at, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.BLOCKS, 2F, 1.4F);
            });

    private static final String FLOOR = "minecraft:polished_deepslate", PALEFLOOR = "minecraft:smooth_stone",
            DRUM = "create:fluid_tank|minecraft:iron_block", COPPER = "create:copper_casing|minecraft:cut_copper",
            DUCT = "allclear:hull_plate_dark|minecraft:gray_concrete", LAMPDOWN = WARM + "[facing=down,across=true]";

    private OreWorks() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);          // the lab's own coordinates
        c.air(112, 100, 88, 148, 119, 109);          // the card's box may arrive full of rock
        ground(c);
        dustShell(b, c);
        changingShell(b, c);
        backAndGate(b, c);
        headframe(b, c);
        dustHouse(b, c);
        changing(b, c);
        yard(b, c);
        whistle(c);
        roofs(c);
    }

    // ---------------------------------------------------------------- ground and shells

    private static void ground(Kit c) {
        c.fill(112, 99, 88, 148, 99, 109, DUCT);
        // The yard: one pale field. The walk: a lighter strip between two orange lines from the gate to the lift.
        c.fill(112, 99, 100, 137, 99, 109, "minecraft:polished_andesite");
        c.fill(128, 99, 92, 132, 99, 110, PALEFLOOR).fill(127, 99, 100, 127, 99, 109, ORANGE).fill(133, 99, 100, 133, 99, 109, ORANGE);
        c.fill(125, 99, 88, 135, 99, 91, DUCT);
    }

    private static void dustShell(Builder b, Kit c) {
        c.air(112, 100, 88, 121, 105, 98);
        c.fill(112, 99, 88, 121, 99, 98, FLOOR).fill(116, 99, 91, 118, 99, 98, PALEFLOOR);
        outerWall(Kit.at(b, 111, 100, 99, Direction.SOUTH), 12, 6);
        outerWall(Kit.at(b, 122, 100, 87, Direction.NORTH), 12, 6);
        outerWall(Kit.at(b, 111, 100, 87, Direction.WEST), 13, 6);
        outerWall(Kit.at(b, 122, 100, 99, Direction.EAST), 13, 6);
        flatRoof(c, 111, 87, 122, 99, 106);
        // Two doors: to the yard and to the headframe.
        c.fill(115, 100, 99, 119, 103, 99, ORANGE).air(116, 100, 99, 118, 102, 99);
        c.fill(122, 100, 92, 122, 103, 96, ORANGE).air(122, 100, 93, 122, 102, 95);
        for (int z : new int[]{91, 96}) c.fill(112, 105, z, 121, 105, z, ORANGE);
        for (int x : new int[]{114, 119}) for (int z : new int[]{89, 93, 97}) c.set(x, 106, z, LAMPDOWN);
    }

    private static void changingShell(Builder b, Kit c) {
        c.air(139, 100, 88, 148, 105, 109);
        c.fill(139, 99, 88, 148, 99, 109, PALEFLOOR).fill(139, 99, 88, 148, 99, 93, "minecraft:polished_andesite");
        c.fill(142, 99, 95, 144, 99, 108, FLOOR);
        outerWall(Kit.at(b, 138, 100, 110, Direction.SOUTH), 12, 6);
        outerWall(Kit.at(b, 149, 100, 87, Direction.NORTH), 12, 6);
        outerWall(Kit.at(b, 149, 100, 110, Direction.EAST), 24, 6);
        outerWall(Kit.at(b, 138, 100, 87, Direction.WEST), 24, 6);
        flatRoof(c, 138, 87, 149, 110, 106);
        c.fill(138, 100, 100, 138, 103, 104, ORANGE).air(138, 100, 101, 138, 102, 103);
        for (int z : new int[]{92, 97, 102, 106}) c.fill(139, 105, z, 148, 105, z, ORANGE);
        for (int x : new int[]{141, 146}) for (int z : new int[]{89, 94, 99, 104, 108}) c.set(x, 106, z, LAMPDOWN);
        Lights.sign(Kit.at(b, 137, 102, 104, Direction.WEST), "CHANGING/ROOM");
        Lights.sign(c.to(120, 102, 100), "DUST HOUSE");
    }

    /** The wall behind the headframe, the low walls of the yard and the gate. */
    private static void backAndGate(Builder b, Kit c) {
        outerWall(Kit.at(b, 137, 100, 87, Direction.NORTH), 15, 4);
        for (int x : new int[]{125, 135}) c.set(x, 102, 88, WARM + "[facing=south,across=false]");
        for (int x : new int[]{126, 134}) c.set(x, 102, 86, GLOW + "[facing=north,across=false]");
        // The yard's low wall: posts, a plate course and a dark cap.
        for (int x = 111; x <= 127; x++) {
            boolean post = (x - 111) % 4 == 0;
            c.set(x, 100, 110, post ? ORANGE : PLATE).set(x, 101, 110, post ? ORANGE : DARKSLAB);
        }
        for (int z = 100; z <= 109; z++) {
            boolean post = (z - 102) % 4 == 0;
            c.set(111, 100, z, post ? ORANGE : PLATE).set(111, 101, z, post ? ORANGE : DARKSLAB);
        }
        for (int x = 133; x <= 137; x++) c.set(x, 100, 110, x == 137 ? ORANGE : PLATE).set(x, 101, 110, x == 137 ? ORANGE : DARKSLAB);
        for (int x : new int[]{111, 119}) c.set(x, 102, 110, "minecraft:lantern");
        c.set(111, 102, 102, "minecraft:lantern");
        frontDoor(Kit.at(b, 129, 100, 110, Direction.SOUTH), "ORE WORKS");
    }

    // ---------------------------------------------------------------- the headframe

    private static void headframe(Builder b, Kit c) {
        // Legs: two wide in front, one behind.
        for (int x : new int[]{123, 124, 136, 137}) {
            c.set(x, 99, 97, DUCT).fill(x, 100, 97, x, 117, 97, ORANGE);
        }
        for (int x : new int[]{123, 137}) c.set(x, 99, 89, DUCT).fill(x, 100, 89, x, 117, 89, ORANGE);
        // Ties along the sides only: nothing crosses in front of the wheel.
        for (int x : new int[]{123, 137}) for (int y : new int[]{109, 117}) c.fill(x, y, 90, x, y, 96, ORANGE);
        for (int x : new int[]{123, 137}) for (int z : new int[]{89, 97}) c.set(x, 118, z, "minecraft:lantern");
        for (int x : new int[]{124, 136}) for (int y = 101; y <= 113; y += 4) c.set(x, y, 98, WARM + "[facing=south,across=false]");
        // The beam that carries the axle, behind the wheel.
        c.fill(124, 116, 89, 136, 116, 89, DARKSLAB + "[type=top]").set(130, 116, 89, DUCT).set(130, 116, 90, DUCT);
        // The wheel: seven across, one orange rim, four dark spokes, a lit hub.
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++) {
            double r = Math.sqrt(dx * dx + dy * dy);
            if (r >= 2.5 && r < 3.5) c.set(130 + dx, 116 + dy, 91, ORANGE);
            else if (r >= 2.2 && r < 2.5) c.set(130 + dx, 116 + dy, 91, ORANGE);          // joins the rim's corners
            else if (r < 2.5 && (dx == 0 || dy == 0)) c.set(130 + dx, 116 + dy, 91, DUCT);
        }
        c.set(130, 116, 92, WARM + "[facing=south,across=false]");
        // The ropes, off the wheel's two sides down into the machine house.
        for (int x : new int[]{127, 133}) c.fill(x, 111, 91, x, 114, 91, "minecraft:chain[axis=y]");
        Lights.sign(c.to(124, 102, 98), "ORE WORKS/SAMPLES AND/THE SHIFT");
        // Spare rope on its drum, beside the shaft.
        Props.draw("cable-drum", Kit.at(b, 125, 100, 93, Direction.SOUTH), 1);
        Props.draw("pipe-rack", Kit.at(b, 135, 100, 90, Direction.WEST), 0);
    }

    // ---------------------------------------------------------------- the dust house, x 112..121, z 88..98

    private static void dustHouse(Builder b, Kit c) {
        // The hopper: a square funnel on four legs, a chute, and the fines drawer under it.
        for (int x : new int[]{112, 116}) for (int z : new int[]{88, 92}) c.fill(x, 100, z, x, 102, z, BARS);
        c.fill(112, 104, 88, 116, 104, 92, COPPER).air(113, 104, 89, 115, 104, 91);
        c.fill(113, 103, 89, 115, 103, 91, COPPER).set(114, 102, 90, "minecraft:hopper[facing=down]");
        c.fill(114, 101, 90, 114, 101, 90, "minecraft:hopper[facing=down]");
        Works.drawer(c.to(114, 100, 90), 2, false, "minecraft:gravel*32", "minecraft:sand*16");
        Lights.sign(c.to(114, 103, 92), "FINES HOPPER");
        // Three filter drums on dark feet, copper capped, into one duct.
        for (int x : new int[]{118, 120}) {
            c.set(x, 100, 89, DUCT).fill(x, 101, 89, x, 103, 89, DRUM).set(x, 104, 89, COPPER);
        }
        c.fill(118, 105, 89, 121, 105, 89, DUCT);
        Lights.sign(c.to(119, 102, 88), "FILTERS");
        // The big duct: out of the roof and across to the head of the shaft.
        c.fill(120, 106, 89, 121, 108, 90, DUCT).fill(122, 107, 89, 126, 108, 90, DUCT);
        c.fill(123, 107, 89, 123, 108, 90, COPPER);
        // Along the west wall: the bench, where the sieves are mended.
        c.fill(111, 101, 94, 111, 103, 96, DUCT);          // the peg board, where a window would leave tools on glass
        Props.draw("tool-wall", Kit.at(b, 112, 100, 96, Direction.EAST), 0);
        Props.draw("parts-bins", Kit.at(b, 114, 100, 98, Direction.NORTH), 1);
        // East wall: masks, first aid, sweeping.
        Props.draw("sweeping", Kit.at(b, 121, 100, 97, Direction.WEST), 0);
        Props.draw("first-aid", Kit.at(b, 121, 100, 90, Direction.WEST), 0);
        // A hand riddle that really turns: a wheel with a crank on its axle.
        c.set(119, 100, 93, DUCT).set(119, 101, 93, "create:flywheel[axis=x]|minecraft:iron_block").set(120, 101, 93, "create:hand_crank[facing=east]|minecraft:lever[face=wall,facing=east]").set(120, 100, 93, DUCT);
        Lights.sign(c.to(119, 100, 94), "RIDDLE WHEEL/TURN BY HAND");
        c.set(112, 102, 90, WARM + "[facing=east,across=false]");
        // The sorting table in the middle of the floor, samples still on it.
        c.fill(114, 100, 95, 114, 100, 96, DARKSLAB + "[type=top]").set(114, 101, 95, "minecraft:lantern");
        c.lay(114, 101, 96, "minecraft:raw_iron", 1);
        Works.drawer(c.to(121, 100, 92).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), 4, false, "minecraft:string*12", "minecraft:paper*8", "minecraft:iron_nugget*20", "minecraft:flint*6");
        c.set(117, 100, 88, "bits_n_bobs:white_chair[facing=south]|allclear:hull_plate_dark_slab");
    }

    // ---------------------------------------------------------------- the changing room, x 139..148, z 88..109

    private static void changing(Builder b, Kit c) {
        // Lockers down the east wall, fronts to the room, orange number boards over them.
        for (int z = 94; z <= 106; z++) {
            String door = "createdeco:industrial_iron_door[facing=east,hinge=left,open=" + (z == 97) + ",half=";
            boolean side = z % 4 == 1;
            c.set(148, 100, z, side ? PLATE : door + "lower]|minecraft:iron_door[facing=east,half=lower]").set(148, 101, z, side ? PLATE : door + "upper]|minecraft:iron_door[facing=east,half=upper]");
            c.set(148, 102, z, ORANGE).set(148, 103, z, DARKSLAB + "[type=top]");
        }
        c.set(148, 104, 96, "minecraft:potted_fern").set(148, 104, 101, "supplementaries:sack|minecraft:brown_wool").set(148, 104, 104, "minecraft:lantern");
        Works.drawer(c.to(148, 100, 107).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_90), 4, false, "minecraft:white_wool*6", "minecraft:string*3", "minecraft:leather*4", "minecraft:paper*9");
        for (int z : new int[]{97, 103}) c.set(143, 100, z, "bits_n_bobs:orange_chair[facing=east]|allclear:hull_plate_dark_slab");
        // Two benches down the middle.
        for (int z : new int[]{95, 101}) {
            c.fill(145, 100, z, 145, 100, z + 3, DARKSLAB + "[type=bottom]");
        }
        c.lay(145, 100, 96, "minecraft:leather_chestplate", 1).lay(145, 100, 102, "minecraft:white_wool", 0).lay(145, 100, 104, "minecraft:bread", 1);
        // A boot bench by the door, brush left on it.
        c.fill(142, 100, 99, 142, 100, 100, DARKSLAB + "[type=bottom]").lay(142, 100, 99, "minecraft:brush", 1);
        c.fill(142, 100, 105, 142, 100, 106, DARKSLAB + "[type=bottom]").lay(142, 100, 106, "minecraft:leather_helmet", 3);
        // Solid behind the lockers: no sky through the doors.
        c.fill(149, 101, 94, 149, 101, 106, PLATE);
        // Sefa's boots: a low rack along the south wall, pair by pair, smallest first, and one gap.
        c.fill(140, 100, 109, 147, 100, 109, DARKSLAB + "[type=top]");
        String[] boots = {"minecraft:leather_boots", "minecraft:leather_boots", "minecraft:chainmail_boots", "minecraft:chainmail_boots", "minecraft:iron_boots", "minecraft:iron_boots", null, "minecraft:diamond_boots"};
        for (int i = 0; i < boots.length; i++) if (boots[i] != null) c.lay(140 + i, 101, 109, boots[i], 0);
        Lights.sign(c.to(143, 103, 109).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "BOOTS/CLEANED. S.");
        // Coats on hooks beside the door.
        int[] dye = {0xE07A1F, 0xE8E4DA, 0x566573, 0xB03A2E};
        for (int i = 0; i < 4; i++) {
            Kit wall = Kit.at(b, 139, 100, 106 + i, Direction.EAST);
            wall.set(0, 2, 0, "minecraft:tripwire_hook[facing=south]").coat(0, 2, 0, dye[i]);
        }
        // Showers and basins at the north end, behind a half screen.
        for (int x : new int[]{139, 142}) Props.draw("shower", Kit.at(b, x, 100, 88, Direction.SOUTH), x == 139 ? 0 : 1);
        Props.draw("washstand", Kit.at(b, 145, 100, 88, Direction.SOUTH), 0);
        Props.draw("laundry", Kit.at(b, 139, 100, 98, Direction.EAST), 0);
        c.fill(139, 100, 92, 141, 102, 92, "minecraft:white_stained_glass_pane[east=true,west=true]").fill(139, 103, 92, 141, 103, 92, ORANGE);
        Lights.sign(c.to(142, 104, 88), "SHOWERS/90 SECONDS");
        // The towel bench in front of the showers.
        c.fill(143, 100, 92, 144, 100, 92, SLAB + "[type=bottom]").set(145, 100, 92, "supplementaries:sack|minecraft:white_wool").lay(143, 100, 92, "minecraft:white_wool", 0);
        // The soup counter by the door: the menu is pinned up, the full week in the book.
        c.fill(139, 100, 93, 139, 100, 95, DUCT).set(139, 101, 93, "minecraft:lantern").set(139, 101, 95, "minecraft:potted_fern");
        c.lectern(139, 101, 94, Direction.EAST, book("Lunch menu", "T.", "Monday soup. Tuesday soup. Wednesday soup with something in it. Thursday ask politely. Friday soup. - T."));
        Lights.sign(Kit.at(b, 139, 102, 94, Direction.EAST), "LUNCH MENU/LAST WEEK");
        Props.draw("clock", Kit.at(b, 139, 100, 105, Direction.EAST), 0);
    }

    // ---------------------------------------------------------------- the sample yard, x 112..127, z 100..109

    private static void yard(Builder b, Kit c) {
        // Three rock bays along the west wall, labelled, each its own rock.
        String[] rock = {"minecraft:raw_iron_block", "minecraft:raw_copper_block", "allclear:cradlite_ore|minecraft:amethyst_block"},
                name = {"BAY 1/IRON", "BAY 2/COPPER", "BAY 3/CRADLITE"};
        for (int i = 0; i < 4; i++) c.fill(112, 100, 100 + i * 3, 114, 100, 100 + i * 3, DUCT);
        for (int i = 0; i < 3; i++) {
            int z = 101 + i * 3;
            c.fill(112, 100, z, 112, 100, z + 1, rock[i]).set(113, 100, z + i % 2, rock[i]).set(112, 101, z + (i + 1) % 2, rock[i]);
            c.set(115, 100, z - 1, DUCT);
            Lights.sign(c.to(115, 100, z), name[i]);
        }
        // Core boxes against the dust house wall.
        Props.draw("core-samples", Kit.at(b, 137, 100, 105, Direction.WEST), 0);
        Props.draw("rock-shelf", Kit.at(b, 120, 100, 100, Direction.SOUTH), 1);
        // The weighing plate, with its post.
        c.fill(119, 99, 103, 121, 99, 105, YELLOW).set(120, 100, 104, "minecraft:heavy_weighted_pressure_plate");
        c.set(122, 100, 104, DUCT).set(122, 101, 104, DUCT).set(122, 102, 104, "minecraft:lantern");
        Lights.sign(c.to(122, 101, 105), "SCALE/IOAN. MOT/MONTHLY");
        // Sacks waiting to be weighed, by the changing room.
        c.set(135, 100, 99, "supplementaries:sack|minecraft:brown_wool").set(136, 100, 99, "supplementaries:sack|minecraft:brown_wool").set(135, 101, 99, "minecraft:lantern").set(135, 100, 100, DARKSLAB + "[type=bottom]").lay(135, 100, 100, "minecraft:raw_copper", 2);
        // A barrow of cores, and the helmet that grows thyme.
        Props.draw("pallet", Kit.at(b, 118, 100, 107, Direction.SOUTH), 1);
        c.set(124, 100, 101, DUCT).set(125, 100, 101, DUCT).set(125, 101, 101, "minecraft:potted_fern");
        thing(c, 124, 101, 101, "minecraft:iron_helmet", 1, "A cracked helmet full of thyme. Lupe");
        Lights.sign(c.to(125, 100, 102), "LUPE'S THYME");
        thing(c, 119, 101, 100, "minecraft:red_dye", 0, "Painted rock: a ladybird. Cadi");
        c.set(119, 100, 100, "minecraft:polished_andesite");
        Lights.sign(c.to(119, 100, 101), "PAINTED ROCK/BY CADI");
        Props.draw("core-samples", Kit.at(b, 134, 100, 109, Direction.EAST), 1);
        c.fill(121, 101, 110, 123, 102, 110, PLATE);       // what the survey gear hangs on
        Props.draw("survey-gear", Kit.at(b, 123, 100, 109, Direction.NORTH), 2);
        c.fill(125, 100, 106, 126, 100, 106, DUCT).set(125, 101, 106, "minecraft:lantern");
        Works.drawer(c.to(126, 101, 106), 2, false, "minecraft:raw_iron*6", "minecraft:raw_copper*9");
    }

    /** The shift whistle: its own post beside the walk, the pipe and its lamp next to it. */
    private static void whistle(Kit c) {
        c.fill(134, 99, 103, 136, 99, 105, YELLOW);
        c.set(134, 100, 104, ORANGE).set(134, 101, 104, "minecraft:lever[face=floor,facing=south]").works(134, 101, 104, WHISTLE, How.FLIP);
        c.fill(136, 100, 104, 136, 102, 104, COPPER).shows(136, 103, 104, WHISTLE, "minecraft:redstone_lamp[lit=false]", "minecraft:redstone_lamp[lit=true]");
        c.set(136, 104, 104, "minecraft:lightning_rod[facing=up]");
        Lights.sign(c.to(134, 100, 105), "SHIFT WHISTLE/PULL THE LEVER/1 LONG: SHIFT/2 LONG: SOUP");
    }

    private static void roofs(Kit c) {
        roofVent(c.to(113, 107, 95));
        roofPipes(c.to(113, 107, 97), 5);
        roofHatch(c.to(116, 107, 93));
        roofLamp(c.to(112, 107, 98));
        roofLamp(c.to(121, 107, 98));
        roofLamp(c.to(112, 107, 88));
        for (int z : new int[]{91, 99}) roofVent(c.to(142, 107, z));
        roofPipes(c.to(145, 107, 95), 3);
        roofPipes(c.to(140, 107, 105), 5);
        roofHatch(c.to(145, 107, 102));
        for (int x : new int[]{139, 148}) for (int z : new int[]{88, 109}) roofLamp(c.to(x, 107, z));
    }

    // ---------------------------------------------------------------- things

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

    private static ItemStack book(String title, String author, String page) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0,
                java.util.List.of(Filterable.passThrough((Component) Component.literal(page))), true));
        return book;
    }
}
