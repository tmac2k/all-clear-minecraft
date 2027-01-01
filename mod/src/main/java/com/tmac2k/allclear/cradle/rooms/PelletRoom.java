package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;

/**
 * H6, Pellet Room. Its card is in docs/cradle/rooms.md. From the door, looking north: the two lit cabinets with their empty
 * pellet stands and the shutter lever before them. Plutonium west (waste, centrifuges, reaction chamber), polonium east,
 * finished (waste up the riser to the Sun Deck's activators, polonium back down to the reaction chamber), Lupe's desk by the door.
 */
public final class PelletRoom {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", SHEET = "createdeco:iron_sheet_metal|minecraft:iron_block", VENT = "allclear:hull_vent",
            TOP = "allclear:hull_plate_slab[type=top]", DTOP = "allclear:hull_plate_dark_slab[type=top]", DLOW = "allclear:hull_plate_dark_slab[type=bottom]",
            WARM = "allclear:light_strip_warm_white", GUIDE = "allclear:light_strip_orange", GLASS = "connectedglass:borderless_glass|minecraft:glass",
            PANE = "minecraft:glass_pane", FROG = "minecraft:ochre_froglight", PO = "minecraft:yellow_terracotta", GIRDER = "create:metal_girder",
            CEIL = "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight", BARS = "createdeco:industrial_iron_bars|minecraft:iron_bars",
            CASING = "mekanismgenerators:fission_reactor_casing|minecraft:iron_block",
            LAMP = "createdeco:yellow_industrial_iron_lamp[facing=up,lit=true,inverted=true]|minecraft:ochre_froglight";
    /** The one click. */
    private static final String SHUT = "H6:shutters";

    public static final CradleSpec SPEC = new CradleSpec()
            .then(SHUT, com.tmac2k.allclear.cradle.CradleControls.answers(net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN, 0.8F, null, null))
            .hero(61, 23, 93)
            .clear(61, 20, 95, 67, 24, 109, "the walk from the door to the cabinets, so that nothing stands before them")
            .target("the shutter lever", 64, 20, 98).target("plutonium cabinet", 61, 20, 96).target("polonium cabinet", 67, 20, 96)
            .target("centrifuge 1", 54, 21, 99).target("centrifuge 2", 54, 21, 102).target("centrifuge 3", 54, 21, 105)
            .target("plutonium chamber", 54, 21, 96).target("polonium chamber", 74, 21, 102).target("the desk", 57, 20, 106).target("riser", 74, 21, 96)
            .view("desk", 60, 20, 104, 55, 20, 109).view("plutonium", 60, 20, 95, 54, 21, 104).view("riser", 68, 20, 101, 75, 23, 93);

    private PelletRoom() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        floor(h);
        walls(h);
        ceiling(h);
        cabinet(b, h, 59, "PLUTONIUM");
        cabinet(b, h, 65, "POLONIUM");
        riser(b, h);
        lever(b, h);
        plutonium(b, h);
        polonium(b, h);
        pipes(h);
        north(b, h);
        south(b, h);
        desk(b, h);
        aisles(h);
    }

    // ---------------------------------------------------------------- floor, roof, walls

    private static void floor(Kit h) {
        for (int x = 52; x <= 76; x++) for (int z = 92; z <= 109; z++) {
            String s = "minecraft:polished_andesite";
            if (x == 52 || x == 76 || z == 92 || z == 109) s = "minecraft:polished_blackstone";
            else if (x >= 61 && x <= 67) s = x == 61 || x == 67 ? "minecraft:orange_concrete" : "minecraft:light_gray_concrete";
            if ((x == 58 || x == 70) && z >= 94 && z <= 107) s = z % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete";
            if (x == 64 && z >= 97 && z <= 108) s = "minecraft:yellow_concrete";
            if (z == 97 && x >= 63 && x <= 65) s = "minecraft:yellow_concrete";
            h.set(x, 19, z, s);
        }
    }

    private static void walls(Kit h) {
        for (int x = 52; x <= 76; x++) { column(h, x, 92, x, Direction.SOUTH); column(h, x, 109, x, Direction.NORTH); }
        for (int z = 93; z <= 108; z++) { column(h, 52, z, z, Direction.EAST); column(h, 76, z, z, Direction.WEST); }
    }

    /** One column of wall lining: ribs every fourth, and between them plate at three depths. */
    private static void column(Kit h, int x, int z, int i, Direction in) {
        int dx = in.getStepX(), dz = in.getStepZ(), m = Math.floorMod(i, 4);
        h.fill(x, 20, z, x, 28, z, PALE).set(x, 20, z, DARK).set(x, 26, z, SHEET);
        if (m == 0 && !(x == 64 && z == 92)) {
            h.fill(x, 20, z, x, 28, z, ORANGE).set(x, 23, z, GUIDE + "[facing=" + in.getName() + "]");
            h.set(x + dx, 28, z + dz, GIRDER + "[axis=y]");
            return;
        }
        if (m == 2) {
            h.set(x, 24, z, WARM + "[facing=" + in.getName() + ",across=true]").set(x, 21, z, VENT + "[facing=" + in.getName() + "]");
        } else {
            h.set(x, 22, z, PALE);
        }
        // The duct high on every wall.
        h.set(x + dx, 27, z + dz, m == 2 ? VENT + "[facing=" + in.getName() + "]" : SHEET);
    }

    private static void ceiling(Kit h) {
        h.fill(52, 29, 92, 76, 29, 109, "minecraft:white_concrete");
        for (int x : new int[]{58, 70}) h.fill(x, 28, 92, x, 28, 109, ORANGE);
        for (int z : new int[]{96, 100, 104, 108}) for (int x = 53; x <= 75; x++) if (x != 58 && x != 70) h.set(x, 28, z, z % 8 == 0 ? TOP : "minecraft:smooth_quartz_slab[type=top]");
        for (int x : new int[]{55, 61, 67, 73}) for (int z : new int[]{98, 102, 106}) h.set(x, 28, z, CEIL);
        for (int z : new int[]{98, 106}) h.set(64, 28, z, CEIL);
    }

    // ---------------------------------------------------------------- the hero

    /** A thick dark frame with an orange edge, five wide, lit from inside; one empty stand on a pale cushion. */
    private static void cabinet(Builder b, Kit h, int x, String name) {
        h.fill(x, 20, 93, x + 4, 25, 94, DARK);
        h.set(x, 22, 94, GUIDE + "[facing=south]").set(x + 4, 22, 94, GUIDE + "[facing=south]").fill(x, 26, 94, x + 4, 26, 94, ORANGE).fill(x, 26, 93, x + 4, 26, 93, DARK);
        h.fill(x + 1, 21, 93, x + 3, 24, 93, "minecraft:air").fill(x + 1, 21, 92, x + 3, 23, 92, DARK).fill(x + 1, 24, 92, x + 3, 25, 92, FROG);
        h.fill(x + 1, 25, 93, x + 3, 25, 93, FROG);
        h.fill(x + 1, 21, 93, x + 3, 21, 93, "minecraft:smooth_quartz_slab[type=bottom]");
        h.set(x + 2, 21, 93, "minecraft:orange_wool").set(x + 2, 22, 93, "minecraft:quartz_pillar[axis=y]").set(x + 2, 23, 93, "minecraft:light_weighted_pressure_plate");
        for (int u = 1; u <= 3; u++) for (int y = 21; y <= 24; y++) {
            h.set(x + u, y, 94, SHEET).shows(x + u, y, 94, SHUT, SHEET, GLASS);
        }
        h.set(x + 1, 20, 94, GUIDE + "[facing=south]").set(x + 3, 20, 94, GUIDE + "[facing=south]");
        Lights.sign(Kit.at(b, x + 2, 25, 95, Direction.SOUTH), name);
    }

    private static void lever(Builder b, Kit h) {
        h.set(64, 20, 97, "minecraft:orange_concrete").set(64, 21, 97, "minecraft:lever[face=floor,facing=north]").works(64, 21, 97, SHUT, How.FLIP);
        h.works(64, 20, 97, SHUT, How.FLIP);
        Lights.sign(Kit.at(b, 64, 20, 98, Direction.SOUTH), "CABINETS/PULL TO OPEN");
        Lights.sign(Kit.at(b, 64, 23, 93, Direction.SOUTH), "EMPTY STAND/FULL PRIDE/HANDS OFF/LUPE");
    }

    /** The glass shaft in the corner, floor to roof, with the two pipes in it. */
    private static void riser(Builder b, Kit h) {
        h.fill(74, 20, 94, 76, 28, 94, GLASS).fill(74, 20, 92, 74, 28, 93, GLASS);
        h.fill(74, 27, 94, 74, 28, 94, DARK).fill(74, 20, 94, 76, 20, 94, DARK).fill(74, 20, 92, 74, 20, 93, DARK);
        h.fill(74, 28, 94, 76, 28, 94, ORANGE).fill(74, 28, 92, 74, 28, 93, ORANGE);
        h.fill(75, 20, 92, 76, 20, 93, FROG).fill(76, 21, 93, 76, 28, 93, WARM + "[facing=west]");
        h.fill(75, 21, 92, 75, 28, 92, ORANGE).fill(75, 21, 93, 75, 28, 93, "minecraft:air").fill(76, 21, 92, 76, 28, 92, PO);
        for (int y : new int[]{23, 26}) h.set(75, y, 92, IRON).set(76, y, 92, IRON);
        h.set(75, 22, 94, DARK);
        Lights.sign(Kit.at(b, 75, 22, 95, Direction.SOUTH), "1 SUN DECK");
    }

    // ---------------------------------------------------------------- the two lines

    /** A low steel bench along a side wall, with a glass guard open in front of each square, and posts with lamps. */
    private static void bench(Kit h, int wall, int step) {
        for (int z = 95; z <= 106; z++) {
            for (int i = 1; i <= 4; i++) h.set(wall + i * step, 20, z, i == 4 ? (z % 3 == 1 ? ORANGE : DARK) : IRON);
            int g = wall + 5 * step;
            if (z % 3 != 0) h.set(g, 20, z, PANE + "[north=true,south=true]");
        }
        for (int z : new int[]{94, 107}) h.set(wall + 5 * step, 20, z, SHEET).set(wall + 5 * step, 21, z, LAMP);
    }

    /** One pad of its own: a dark ring round the iron, and one orange mark at the middle of its front. */
    private static void pad(Kit h, int x0, int front, int zc) {
        for (int x = x0; x <= x0 + 2; x++) for (int z = zc - 1; z <= zc + 1; z++) if (x != x0 + 1 || z != zc) h.set(x, 20, z, DARK);
        h.set(front, 20, zc, "minecraft:orange_concrete");
    }

    private static void putHere(Kit p, String text) {
        p.set(0, 0, 0, "farmersdelight:black_canvas_sign[rotation=0]|minecraft:dark_oak_sign[rotation=0]").write(0, 0, 0, text, net.minecraft.world.item.DyeColor.ORANGE, true);
    }

    private static void plutonium(Builder b, Kit h) {
        bench(h, 52, 1);
        for (int i = 0; i < 4; i++) {
            int z = 97 + 3 * i;
            Works.square(Kit.at(b, 53, 21, z, Direction.EAST), 3, 3, "");
            pad(h, 53, 55, z - 1);
            putHere(Kit.at(b, 55, 21, z - 1, Direction.EAST), i == 0 ? "3 PUT THE/REACTION/CHAMBER HERE" : "2 PUT THE/ISOTOPIC/CENTRIFUGE/HERE");
            Works.hookups(Kit.at(b, 52, 20, z, Direction.EAST));
        }
        putHere(Kit.at(b, 55, 21, 97, Direction.EAST), "1 PLUTONIUM:/RUN A TUBE/FROM THE WASTE/AND POWER");
    }

    private static void polonium(Builder b, Kit h) {
        bench(h, 76, -1);
        pad(h, 73, 73, 102);
        // The chamber itself is put in with its pipes: see {@link Plant}.
        Lights.sign(Kit.at(b, 71, 20, 102, Direction.WEST), "CHAMBER: POLO-/NIUM PELLETS/COME OUT HERE");
        Works.hookups(Kit.at(b, 76, 20, 101, Direction.WEST));
        // Water for the chamber.
        h.set(75, 21, 97, "create:fluid_tank|minecraft:cauldron").set(75, 22, 97, "create:fluid_tank|minecraft:cauldron");
        h.set(75, 21, 98, "create:copper_casing|minecraft:copper_block").set(75, 21, 96, "minecraft:cauldron");
        h.set(75, 22, 98, "create:nixie_tube|minecraft:lantern").set(75, 21, 95, "create:clipboard[face=floor,facing=west]|minecraft:paper");
        // Fluorite for the chamber, and a look at it.
        Works.drawer(Kit.at(b, 75, 21, 105, Direction.WEST), 1, true, "mekanism:dust_fluorite*64");
        Works.drawer(Kit.at(b, 75, 21, 106, Direction.WEST), 1, true, "mekanism:dust_fluorite*64");
        Works.sample(Kit.at(b, 75, 21, 99, Direction.WEST), "mekanism:dust_fluorite", true);
        h.set(75, 22, 105, "allclear:lab_case[facing=west]").put(75, 22, 105, "mekanism:dust_fluorite*8");
    }

    /** Overhead: orange to the plutonium cabinet; waste up the riser and yellow back down for polonium. */
    private static void pipes(Kit h) {
        h.fill(54, 27, 94, 54, 27, 105, ORANGE).fill(55, 27, 94, 61, 27, 94, ORANGE);
        h.fill(67, 27, 94, 73, 27, 94, PO);
        for (int x : new int[]{54, 58, 61, 67, 70}) h.set(x, 27, 94, IRON);
        for (int z = 96; z <= 105; z += 3) h.set(54, 27, z, IRON).set(54, 28, z, "minecraft:chain");
        // Down to each machine, stopping well over it.
        for (int z = 96; z <= 105; z += 3) h.set(54, 26, z, "create:fluid_pipe|minecraft:lightning_rod");
    }

    // ---------------------------------------------------------------- the walls' furniture

    private static void north(Builder b, Kit h) {
        sealed(b, 53, 93, Direction.SOUTH);
        sealed(b, 71, 93, Direction.SOUTH);
        // Between the west cabinet and its neighbour: fluorite and water for the chamber.
        Works.drawer(Kit.at(b, 56, 20, 93, Direction.SOUTH), 1, true, "mekanism:dust_fluorite*64");
        h.set(57, 20, 93, "create:fluid_tank|minecraft:cauldron").set(57, 21, 93, "create:fluid_tank|minecraft:cauldron");
        h.set(56, 21, 93, "allclear:lab_case[facing=south]").put(56, 21, 93, "mekanism:dust_fluorite*16");
        // Birds: on the two cabinets' tops, on the riser side and on the sealed cabinets.
        bird(h, 59, 27, 94, 1);
        bird(h, 69, 27, 94, 7);
        bird(h, 72, 25, 93, 3);
    }

    /** A sealed cabinet two wide: dark plinth, pale doors with a label, an orange head, a case on top. */
    private static void sealed(Builder b, int x, int z, Direction out) {
        Kit c = Kit.at(b, x, 20, z, out);
        c.fill(0, 0, 0, 1, 0, 0, DARK).fill(0, 1, 0, 1, 3, 0, SHEET).fill(0, 4, 0, 1, 4, 0, ORANGE);
        c.set(0, 2, 0, "allclear:lab_case[facing=south]").put(0, 2, 0, "minecraft:paper*3", "minecraft:glass_bottle*2");
        c.set(1, 2, 0, IRON).set(1, 3, 0, VENT + "[facing=south]");
    }

    private static void south(Builder b, Kit h) {
        // The way in: the skin is cut later, the lining is ours to open.
        h.fill(62, 20, 109, 66, 23, 109, "minecraft:air");
        // The thick inner frame of the door.
        for (int x : new int[]{61, 67}) h.fill(x, 20, 109, x, 25, 109, DARK).set(x, 23, 109, GUIDE + "[facing=north]");
        h.fill(61, 26, 108, 67, 26, 108, ORANGE).fill(62, 25, 108, 66, 25, 108, DTOP);
        sealed(b, 54, 108, Direction.NORTH);
        sealed(b, 73, 108, Direction.NORTH);
        sealed(b, 76, 108, Direction.NORTH);
        // Two yellow suits on their rail.
        h.fill(68, 23, 108, 70, 23, 108, BARS);
        Kit s = Kit.at(b, 70, 22, 108, Direction.NORTH);
        s.worn(0, 0, 0, 0.15, 0xF2C230, "minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots");
        s.worn(2, 0, 0, 0.15, 0xF2C230, "minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots");
        // Lupe's finds: the tin, the plant under its own lamp, the note.
        h.set(68, 20, 108, "allclear:lab_case[facing=north]").put(68, 20, 108, "minecraft:paper*3", "minecraft:string*2");
        named(h, 68, 21, 108, "minecraft:iron_ingot", 0, "First-aid tin");
        Lights.note(Kit.at(b, 69, 20, 108, Direction.NORTH), "WHO CRIED");
        h.set(70, 20, 108, DTOP).set(70, 21, 108, "minecraft:potted_poppy");
        h.set(70, 24, 108, "minecraft:lantern[hanging=true]").set(70, 25, 108, "minecraft:chain").set(70, 26, 108, SHEET);
        Lights.note(Kit.at(b, 71, 22, 108, Direction.NORTH), "good luck with/the doses. not/that you need/it. sorry. jun");
        h.set(71, 20, 108, "create:orange_seat").set(72, 20, 108, "minecraft:lantern");
        bird(h, 73, 25, 108, 2);
    }

    /** Lupe's desk, with the piece of casing set into its top and one folded bird on it. */
    private static void desk(Builder b, Kit h) {
        h.set(55, 20, 108, TOP).set(56, 20, 108, CASING).set(57, 20, 108, TOP).set(58, 20, 108, ORANGE).set(59, 20, 108, DTOP);
        h.set(58, 21, 108, "supplementaries:candle_holder_orange[candles=3,face=floor,lit=true]|minecraft:lantern");
        bird(h, 56, 21, 108, 0);
        h.set(55, 21, 108, "create:clipboard[face=floor,facing=north]|minecraft:paper").set(57, 21, 108, "minecraft:white_candle[candles=1,lit=true]");
        h.set(55, 20, 107, "bits_n_bobs:orange_chair[facing=south]|create:orange_seat");
        Lights.note(Kit.at(b, 56, 20, 107, Direction.NORTH), "it was wobbling/now it will not/wobble in an/earthquake. jun");
        Lights.note(Kit.at(b, 55, 23, 108, Direction.NORTH), "DOSES: ALL SAFE/Gudrun  Tibor/Ioan  Lupe");
        Lights.note(Kit.at(b, 56, 23, 108, Direction.NORTH), "Sefa  Pranab/Jun: very safe");
        h.set(57, 23, 108, WARM + "[facing=north,across=true]");
        h.set(59, 21, 108, "minecraft:potted_fern");
        // Castillo's place (CrewJobs): her metals go in the barrel, the casing in the desk is the station.
        h.set(59, 20, 108, "chipped:metal_barrel[facing=north]|minecraft:barrel[facing=north]");
        Lights.sign(Kit.at(b, 59, 20, 107, Direction.NORTH), "CASTILLO'S DESK/4 lead ingots/1 hexium shard/in the barrel");
    }

    /** What stands in the two narrow ways beside the benches: low, and never in front of the cabinets. */
    private static void aisles(Kit h) {
        h.set(59, 20, 100, "mekanism:radioactive_waste_barrel|minecraft:cauldron").set(69, 20, 103, "mekanism:radioactive_waste_barrel|minecraft:cauldron");
        h.set(69, 20, 99, "create:item_vault|minecraft:iron_block");
        bird(h, 59, 21, 100, 5);
        bird(h, 54, 25, 108, 6);
    }

    private static void bird(Kit h, int x, int y, int z, int spin) { named(h, x, y, z, "minecraft:paper", spin, "Paper bird"); }

    /** A find lying on something, with its name on it. */
    private static void named(Kit p, int x, int y, int z, String item, int spin, String name) {
        var s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name));
        var f = new net.minecraft.world.entity.decoration.ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), Direction.UP);
        var tag = new net.minecraft.nbt.CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }
}
