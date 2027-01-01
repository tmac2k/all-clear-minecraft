package com.tmac2k.allclear.cradle.rooms;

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
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * T3, Storage Hall. Its card is in docs/cradle/rooms.md; Wendell labelled it, Gudrun runs it. A high shed: four long
 * racks of cases under an orange gantry, the loading dock and the clerk's cage by the door, packing at the back.
 */
public final class StorageHall {
    public static final CradleSpec SPEC = new CradleSpec().hero(136, 110, 137)
            .target("roller door lever", 132, 101, 125).target("rack drawers", 131, 101, 129).target("rack drawers east", 141, 101, 129)
            .target("clerk's desk", 145, 100, 123).target("packing table", 144, 100, 142).target("nap spot", 130, 100, 138)
            .clear(133, 99, 123, 139, 102, 140, "the way from the door to the lift, and the forklift's run")
            .allow("allclear:hull_plate_orange", "allclear:hull_plate_dark", "create:cardboard_block", "allclear:supply_case", "create:item_vault", "create:industrial_iron_block", "create:metal_girder")
            .view("outside-front", 112, 100, 108, 136, 106, 134).view("outside-back", 160, 100, 160, 136, 106, 134)
            .view("aisle", 128, 100, 141, 129, 101, 130).view("dock", 134, 100, 127, 126, 101, 122)
            .view("cage", 138, 100, 127, 146, 100, 123).view("packing", 139, 100, 140, 146, 100, 143)
            .view("gantry", 136, 100, 126, 136, 110, 138);

    private static final String IRON = "create:industrial_iron_block|minecraft:iron_block", PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", GLASS = "create:framed_glass|minecraft:glass",
            SLAB = "allclear:hull_plate_slab", DARKSLAB = "allclear:hull_plate_dark_slab", BARS = "minecraft:iron_bars",
            YELLOW = "minecraft:yellow_concrete", AIR = "minecraft:air",
            SHUTTER = "createdeco:industrial_iron_sheet_metal|minecraft:iron_block",
            GIRDER = "create:metal_girder[axis=x,x=true]|minecraft:iron_bars", CHAIN = "minecraft:chain[axis=y]",
            CARTON = "create:cardboard_block|minecraft:brown_wool", BOUND = "create:bound_cardboard_block|minecraft:brown_wool",
            CASE = "allclear:supply_case", PANEL = "allclear:hull_panel", SACK = "supplementaries:sack|minecraft:brown_wool";

    private StorageHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        shell(b, c);
        rack(b, c, 131, 130, Direction.EAST, "B", 0);
        rack(b, c, 127, 126, Direction.EAST, "A", 1);
        rack(b, c, 141, 142, Direction.WEST, "C", 2);
        rack(b, c, 145, 146, Direction.WEST, "D", 3);
        gantry(c);
        dock(b, c);
        cage(b, c);
        packing(b, c);
        edges(b, c);
        napSpot(b, c);
        outside(b, c);
    }

    // ---------------------------------------------------------------- the shed

    /** One wall of the shed, seen from outside: orange ribs, low windows and tall high ones between them. */
    private static void wall(Kit p, int length) {
        p.fill(0, 0, 0, length - 1, 11, 0, PLATE).fill(0, 0, 0, length - 1, 0, 0, STEEL).fill(0, 12, 0, length - 1, 12, 0, ORANGE);
        int bays = (length - 1) / 5, rest = length - 1 - bays * 5;
        for (int i = 0, u = 0; i <= bays; i++) {
            p.fill(u, 0, 0, u, 12, 0, ORANGE);
            if (i == bays) break;
            int wide = 5 + (i < rest ? 1 : 0), w0 = u + 1 + (wide - 4) / 2;
            p.fill(w0, 2, 0, w0 + 1 + (wide - 5), 3, 0, GLASS).fill(w0, 6, 0, w0 + 1 + (wide - 5), 10, 0, GLASS);
            p.fill(u + 1, 5, 0, u + wide - 1, 5, 0, STEEL);
            u += wide;
        }
    }

    private static void shell(Builder b, Kit c) {
        c.air(124, 100, 123, 148, 112, 144);
        // The floor: dark under the racks, a pale way down the middle with the orange line, yellow along the racks.
        c.fill(123, 99, 122, 149, 99, 145, STEEL).fill(124, 99, 123, 148, 99, 144, "minecraft:polished_deepslate");
        c.fill(133, 99, 123, 139, 99, 140, "minecraft:smooth_stone").fill(136, 99, 123, 136, 99, 140, ORANGE);
        c.fill(132, 99, 127, 132, 99, 140, YELLOW).fill(140, 99, 127, 140, 99, 140, YELLOW).fill(124, 99, 141, 148, 99, 144, "minecraft:smooth_stone");
        wall(Kit.at(b, 123, 100, 145, Direction.SOUTH), 27);
        wall(Kit.at(b, 149, 100, 122, Direction.NORTH), 27);
        wall(Kit.at(b, 123, 100, 122, Direction.WEST), 24);
        wall(Kit.at(b, 149, 100, 145, Direction.EAST), 24);
        // The lift's machine house goes through the back wall: nothing of ours in it.
        c.air(133, 106, 145, 138, 110, 145).air(133, 106, 141, 141, 110, 144);
        ControlTower.flatRoof(c, 123, 122, 149, 145, 113);
        // Beams under the roof and the lamps between them.
        for (int z : new int[]{125, 129, 133, 141}) c.fill(124, 112, z, 148, 112, z, PLATE);
        for (int z : new int[]{123, 127, 131, 135, 139, 143})
            for (int x : new int[]{125, 129, 136, 143, 147}) c.set(x, 113, z, "minecraft:ochre_froglight");
        // Lamps on the walls, at head height and above the racks.
        for (int z = 127; z <= 143; z += 4) for (int y : new int[]{104, 111}) c.set(124, y, z, "allclear:light_strip_warm_white[facing=east,across=false]").set(148, y, z, "allclear:light_strip_warm_white[facing=west,across=false]");
        for (int x : new int[]{126, 130, 142, 146}) c.set(x, 104, 144, "allclear:light_strip_warm_white[facing=north,across=true]").set(x, 111, 144, "allclear:light_strip_warm_white[facing=north,across=true]");
        for (int x : new int[]{133, 139, 144}) c.set(x, 104, 123, "allclear:light_strip_warm_white[facing=south,across=true]").set(x, 111, 123, "allclear:light_strip_warm_white[facing=south,across=true]");
    }

    // ---------------------------------------------------------------- the racks

    private static final String[] LABELS = {"BOLTS", "SEALS", "FUSES", "FILTERS", "BEARINGS", "GASKETS", "LAMP GLASS", "CABLE ENDS",
            "VALVES", "SPRINGS", "BRUSHES", "GLOVES", "RIVETS", "WASHERS", "MISC", "MISC 2", "NOT MISC", "HOSE CLIPS"};

    private static final String[][] STOCK = {{"minecraft:iron_ingot*32"}, {"minecraft:copper_ingot*32"}, {"create:shaft*24"}, {"create:cogwheel*16"},
            {"minecraft:redstone*32"}, {"minecraft:coal*24"}, {"minecraft:string*16"}, {"minecraft:paper*32"}, {"minecraft:glass*24"},
            {"minecraft:torch*32"}, {"create:andesite_alloy*24"}, {"minecraft:iron_nugget*48"}};
    private static final String[] NAMES = {"IRON", "COPPER", "SHAFTS", "COGWHEELS", "REDSTONE", "COAL", "STRING", "PAPER", "GLASS", "TORCHES", "ALLOY", "NUGGETS"};

    /** A long rack two deep, z 128..140: its front column faces {@code face}. */
    private static void rack(Builder b, Kit c, int front, int back, Direction face, String letter, int n) {
        int out = front + face.getStepX();
        for (int y : new int[]{102, 105, 108}) c.fill(front, y, 128, back, y, 140, ORANGE);
        for (int z : new int[]{128, 132, 136, 140}) {
            c.fill(front, 100, z, front, 109, z, IRON).fill(back, 100, z, back, 109, z, z == 128 || z == 140 ? IRON : "create:metal_girder[axis=y]|minecraft:iron_bars");
            for (int y : new int[]{104, 107}) c.set(front, y, z, "allclear:light_strip_warm_white[facing=" + face.getName() + ",across=false]");
        }
        for (int bay = 0; bay < 3; bay++) {
            int z = 129 + bay * 4;
            for (int level = 0; level < 3; level++) {
                int y = 100 + level * 3, kind = Math.floorMod(bay * 2 + level * 3 + n, 5);
                if (level == 0) {
                    // Reach height: two drawers, their names under them, and cartons between and behind.
                    for (int i = 0; i < 2; i++) {
                        int dz = z + i * 2, what = Math.floorMod(n * 6 + bay * 2 + i, STOCK.length);
                        c.set(front, 100, dz, PLATE);
                        Works.drawer(Kit.at(b, front, 101, dz, face), 1, true, STOCK[what]);
                        Lights.sign(Kit.at(b, out, 100, dz, face), NAMES[what]);
                    }
                    c.fill(front, 100, z + 1, front, 101, z + 1, n % 2 == 0 ? CARTON : BOUND);
                    c.fill(back, 100, z, back, 100, z + 2, CARTON).set(back, 101, z + (bay + n) % 3, CASE);
                    continue;
                }
                cases(c, front, y, z, kind);
                cases(c, back, y, z, (kind + 2) % 5);
                if ((bay + level + n) % 2 == 0 || level == 1) Lights.sign(Kit.at(b, out, y, z + 1, face), LABELS[Math.floorMod(n * 5 + bay * 2 + level, LABELS.length)]);
            }
            for (int x : new int[]{front, back}) {
                int k = Math.floorMod(bay + n + x, 3);
                c.set(x, 109, z + k, k == 1 ? PANEL : CARTON);
                if (k != 2) c.set(x, 109, z + k + 1, k == 1 ? PANEL : CASE);
            }
        }
        // The letter at both ends.
        Lights.sign(Kit.at(b, front, 101, 127, Direction.NORTH), "RACK " + letter);
        Lights.sign(Kit.at(b, front, 101, 141, Direction.SOUTH), "RACK " + letter);
    }

    /** One bay's worth on one shelf: three long, two high. The middle bottom cell is always filled, for the label. */
    private static void cases(Kit c, int x, int y, int z, int kind) {
        switch (kind) {
            case 0 -> c.fill(x, y, z, x, y, z + 2, "create:item_vault[axis=z]|minecraft:iron_block").set(x, y + 1, z, CASE);
            case 1 -> c.fill(x, y, z, x, y + 1, z + 1, CARTON).set(x, y, z + 2, CASE);
            case 2 -> c.fill(x, y, z + 1, x, y, z + 2, PANEL).set(x, y + 1, z + 2, BOUND).set(x, y, z, Math.floorMod(y + z, 4) == 0 ? SACK : CASE);
            case 3 -> c.fill(x, y, z, x, y, z + 2, CARTON).set(x, y + 1, z, CASE).set(x, y + 1, z + 1, CASE);
            default -> c.fill(x, y, z + 1, x, y + 1, z + 2, BOUND).set(x, y, z, CARTON);
        }
    }

    // ---------------------------------------------------------------- the gantry

    private static void gantry(Kit c) {
        for (int x : new int[]{132, 140}) {
            c.fill(x, 112, 123, x, 112, 144, ORANGE);
            c.set(x, 111, 137, STEEL);
        }
        c.fill(132, 112, 137, 140, 112, 138, ORANGE);
        c.set(136, 111, 137, STEEL);
        for (int x : new int[]{135, 137}) c.set(x, 111, 137, CHAIN);
        c.fill(135, 109, 137, 137, 110, 137, CARTON);
    }

    // ---------------------------------------------------------------- the loading dock

    private static void dock(Builder b, Kit c) {
        // The roller door: frame, drum, and the shutter that the lever winds up.
        for (int x : new int[]{124, 131}) c.fill(x, 100, 122, x, 105, 122, ORANGE);
        c.fill(132, 100, 122, 132, 104, 122, PLATE);
        c.fill(124, 105, 122, 131, 105, 122, ORANGE).fill(125, 105, 123, 130, 105, 123, STEEL);
        for (int x = 125; x <= 130; x++) for (int y = 100; y <= 104; y++) c.shows(x, y, 122, "T3:roller", SHUTTER, AIR);
        c.fill(124, 99, 123, 131, 99, 126, "minecraft:smooth_stone").fill(124, 99, 127, 131, 99, 127, YELLOW).fill(131, 99, 123, 131, 99, 127, YELLOW);
        // Wendell's forklift, nose to the door, one fork a little bent.
        c.fill(126, 100, 125, 127, 100, 126, ORANGE).fill(126, 101, 126, 127, 102, 126, BARS);
        c.set(126, 101, 125, "bits_n_bobs:orange_chair[facing=south]|allclear:hull_plate_dark_slab").set(127, 101, 125, "minecraft:lightning_rod[facing=up]");
        c.fill(126, 100, 124, 127, 102, 124, "create:metal_girder[axis=y]|minecraft:iron_bars");
        c.fill(126, 100, 123, 127, 100, 123, "createdeco:industrial_iron_trapdoor[half=bottom,open=false,facing=north]|minecraft:iron_trapdoor[half=bottom]");
        for (int z : new int[]{125, 126}) c.set(125, 100, z, "createdeco:industrial_iron_trapdoor[half=bottom,open=true,facing=west]|minecraft:iron_trapdoor[half=bottom,open=true,facing=west]")
                .set(128, 100, z, "createdeco:industrial_iron_trapdoor[half=bottom,open=true,facing=east]|minecraft:iron_trapdoor[half=bottom,open=true,facing=east]");
        // A cage over the driver, with a lamp on it.
        c.fill(126, 103, 125, 127, 103, 126, DARKSLAB + "[type=top]").set(126, 104, 126, "minecraft:lantern");

        // Deliveries nobody has unpacked.
        c.fill(130, 100, 123, 130, 101, 123, CARTON).set(129, 100, 123, BOUND).set(124, 100, 123, CASE).set(124, 101, 123, CASE).set(124, 100, 124, SACK);
        // The lever, on its own post by the way in.
        c.fill(132, 99, 124, 134, 99, 126, YELLOW);
        c.set(132, 100, 125, ORANGE).set(132, 101, 125, "minecraft:lever[face=floor,facing=south]").works(132, 101, 125, "T3:roller", How.FLIP);
        Lights.sign(c.to(132, 101, 123), "ROLLER DOOR/PULL THE LEVER");
        Lights.sign(c.to(132, 102, 123), "LOAD SLOWLY/THE WALL HAS/HAD ENOUGH/G.A.");
        Lights.sign(c.to(127, 106, 123), "LOADING DOCK");
    }

    // ---------------------------------------------------------------- the clerk's cage

    private static void cage(Builder b, Kit c) {
        c.fill(142, 99, 123, 148, 99, 126, "minecraft:smooth_stone");
        c.fill(142, 100, 123, 142, 101, 126, BARS).fill(142, 100, 126, 148, 101, 126, BARS);
        c.air(144, 100, 126, 144, 101, 126);
        c.fill(142, 100, 126, 142, 102, 126, STEEL);
        Lights.sign(c.to(142, 102, 127), "STORES CLERK/G. AND W.");
        // The desk against the north wall: ledger, label box, the pencil tin.
        c.fill(144, 100, 123, 147, 100, 123, DARKSLAB + "[type=top]");
        c.set(145, 100, 124, "bits_n_bobs:white_chair[facing=south]|allclear:hull_plate_dark_slab");
        c.set(144, 101, 123, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        thing(c, 145, 101, 123, "minecraft:writable_book", 0, "Stores ledger");
        c.set(146, 101, 123, "minecraft:flower_pot");
        thing(c, 147, 101, 123, "minecraft:quartz", 1, "White bishop (from her pencil tin)");
        // Labels, printed in advance.
        c.fill(147, 100, 124, 147, 100, 125, SLAB + "[type=bottom]");
        thing(c, 143, 100, 123, "minecraft:paper", 0, "MISC");
        thing(c, 143, 100, 124, "minecraft:paper", 1, "MISC 2");
        thing(c, 143, 100, 125, "minecraft:name_tag", 2, "NOT MISC");
        Lights.sign(c.to(143, 101, 123), "LABEL BOX");
        // The licence on its stand.
        c.lectern(148, 100, 125, Direction.WEST, book("Forklift licence", "Examiner",
                "W. Ofori. Forklift test one: FAILED (wall). Test two: FAILED (same wall). The examiner wishes him well on Mars."));
        Works.drawer(Kit.at(b, 148, 100, 123, Direction.WEST), 2, false);
        Works.drawer(Kit.at(b, 148, 101, 123, Direction.WEST), 4, false);
        c.set(148, 100, 124, PLATE).set(148, 101, 124, "supplementaries:globe_sepia[facing=west]|minecraft:flower_pot");
        c.fill(141, 100, 123, 141, 101, 123, STEEL).set(141, 102, 123, "create:cuckoo_clock[facing=south]|minecraft:stripped_oak_log");
        c.set(147, 102, 123, "minecraft:air");
        Lights.note(c.to(147, 102, 123), "WHITE BISHOP/IN THE PENCIL/TIN. WHY?");
        Lights.sign(c.to(146, 102, 123), "COUNT TWICE/SIGN ONCE");
    }

    // ---------------------------------------------------------------- packing, at the back by the lift

    private static void packing(Builder b, Kit c) {
        c.fill(142, 99, 141, 148, 99, 141, YELLOW);
        c.fill(143, 100, 143, 147, 100, 143, DARKSLAB + "[type=top]").set(143, 100, 143, STEEL).set(147, 100, 143, STEEL);
        c.set(143, 101, 143, "minecraft:lantern");
        thing(c, 144, 101, 143, "minecraft:paper", 1, "Packing paper");
        thing(c, 145, 101, 143, "minecraft:string", 0, "String");
        c.set(146, 101, 143, "minecraft:light_weighted_pressure_plate");
        thing(c, 147, 101, 143, "minecraft:white_dye", 0, "Bubble wrap: every bubble popped, in rows");
        // The sheet of it, on its roll, hanging down.
        c.set(146, 102, 144, "minecraft:end_rod[facing=east]").set(145, 102, 144, "minecraft:end_rod[facing=east]");
        c.fill(145, 100, 144, 146, 101, 144, "minecraft:white_stained_glass_pane[east=true,west=true]");
        Lights.sign(c.to(144, 103, 144).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "PACKING");
        Lights.note(c.to(147, 102, 144).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "BUBBLE WRAP/ALL POPPED/IN ROWS");
        c.fill(148, 100, 143, 148, 101, 144, CARTON).set(148, 100, 142, BOUND);
        Props.draw("scales", Kit.at(b, 141, 100, 144, Direction.NORTH), 0);
    }

    // ---------------------------------------------------------------- the walls' foot and the back

    private static void edges(Builder b, Kit c) {
        Props.draw("pallet", Kit.at(b, 124, 100, 132, Direction.EAST), 1);
        Props.draw("hose-reel", Kit.at(b, 124, 100, 137, Direction.EAST), 0);
        Props.draw("sweeping", Kit.at(b, 124, 100, 141, Direction.EAST), 1);
        Props.draw("first-aid", Kit.at(b, 148, 100, 128, Direction.WEST), 0);
        Props.draw("cable-drum", Kit.at(b, 147, 100, 133, Direction.WEST), 2);
        Props.draw("fire-point", Kit.at(b, 148, 100, 137, Direction.WEST), 1);
        Props.draw("pallet", Kit.at(b, 129, 100, 144, Direction.NORTH), 2);
        Props.draw("hard-hats", Kit.at(b, 133, 100, 144, Direction.NORTH), 0);
        c.fill(124, 100, 128, 124, 102, 128, CARTON).set(148, 100, 140, BOUND).set(148, 101, 140, CASE);
        // Lamps in the floor of the aisles.
        for (int x : new int[]{128, 144}) for (int z : new int[]{130, 134, 138}) c.set(x, 99, z, "minecraft:ochre_froglight");
        // At the lift: a post with the hall's name.
        c.fill(139, 100, 141, 139, 103, 141, ORANGE);
        Lights.sign(c.to(139, 102, 140).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "STORAGE HALL/RACKS A TO D/DOOR AHEAD");
        // Orange rails along the back wall.
        c.fill(124, 103, 144, 125, 103, 144, ORANGE).fill(131, 103, 144, 132, 103, 144, ORANGE);
    }

    private static void napSpot(Builder b, Kit c) {
        // Bay three of rack B, bottom shelf: the case marked HEAVY is empty, and behind it somebody sleeps.
        c.set(131, 100, 138, PANEL);
        Lights.sign(Kit.at(b, 132, 100, 138, Direction.EAST), "HEAVY");
        c.set(130, 100, 137, "minecraft:white_carpet").set(130, 100, 138, "minecraft:orange_carpet").set(130, 100, 139, "minecraft:orange_carpet");
        c.set(130, 101, 137, AIR).set(130, 101, 138, AIR).set(130, 101, 139, AIR);
    }

    // ---------------------------------------------------------------- outside

    private static void outside(Builder b, Kit c) {
        ControlTower.frontDoor(Kit.at(b, 137, 100, 122, Direction.NORTH), "STORAGE HALL");
        Lights.sign(c.to(136, 104, 123), "THE STORES");
        ControlTower.roofVent(c.to(126, 114, 128));
        ControlTower.roofVent(c.to(144, 114, 128));
        ControlTower.roofVent(c.to(126, 114, 138));
        ControlTower.roofVent(c.to(144, 114, 138));
        ControlTower.roofPipes(c.to(130, 114, 133), 6);
        ControlTower.roofPipes(c.to(138, 114, 133), 5);
        ControlTower.roofHatch(c.to(135, 114, 126));
        ControlTower.roofHatch(c.to(135, 114, 142));
        ControlTower.roofLamp(c.to(124, 114, 123));
        ControlTower.roofLamp(c.to(148, 114, 144));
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
