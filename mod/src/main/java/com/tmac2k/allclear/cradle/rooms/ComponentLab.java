package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * W10, Component Lab: Jun's. Its card is in docs/cradle/rooms.md, its finds in story.md.
 *
 * <p>From the door, looking south: the lit glass clean booth on the left with its air shower; the marked squares and the
 * solder bench on the right; Nazari's old corner at the far right; the workbenches under the cat circuit behind the booth.
 */
public final class ComponentLab {
    public static final CradleSpec SPEC = new CradleSpec().hero(115, 71, 132)
            .clear(105, 70, 123, 109, 73, 143, "the way from the door to the lift and the air shower")
            .clear(101, 70, 125, 104, 73, 136, "marked squares for the player's machines, and their line")
            .target("clean booth", 114, 70, 132).target("solder bench", 100, 70, 130).target("processor line", 102, 70, 132)
            .target("Nazari's corner", 101, 70, 140).target("workbenches", 116, 70, 141).target("store", 117, 70, 126)
            .view("booth", 108, 70, 127, 115, 71, 133).view("bench", 105, 70, 134, 98, 72, 128).view("corner", 104, 70, 138, 99, 71, 143)
            .view("cat", 114, 70, 139, 117, 73, 144).view("inside", 113, 70, 132, 118, 71, 132)
            .then("W10:puff", (level, at, on, player) -> { if (on) Shower.near(level, at); });

    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            RIB = "allclear:hull_plate_orange|minecraft:orange_concrete", TOP = "allclear:hull_plate_slab[type=top]", SHELF = "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=",
            WARM = "allclear:light_strip_warm_white", GLOW = "allclear:light_strip_orange", BEVEL = "allclear:hull_plate_bevel|minecraft:smooth_quartz",
            GLASS = "create:framed_glass|minecraft:glass", BLOCKI = "create:industrial_iron_block|minecraft:gray_concrete",
            TRAY = "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]", CABLE = "factory_blocks:cables|minecraft:iron_bars",
            PLATE = "minecraft:light_weighted_pressure_plate", NOZZLE = "factory_blocks:old_vents|minecraft:iron_block", ROD = "minecraft:lightning_rod[facing=up]";

    static {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> { if (e.getEntity() instanceof ServerPlayer p) Shower.walked(p); });
    }

    private ComponentLab() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        shell(c);
        floor(c);
        ceiling(c);
        north(b, c);
        booth(b, c);
        shower(b, c);
        solder(b, c);
        line(b);
        corner(b, c);
        benches(b, c);
        trays(c);
    }

    // ---------------------------------------------------------------- shell

    private static void shell(Kit c) {
        c.fill(97, 69, 122, 121, 79, 145, STEEL).air(98, 70, 123, 120, 78, 144);
        for (int x = 98; x <= 120; x++) for (int z = 123; z <= 144; z++) {
            boolean side = x == 98 || x == 120, end = z == 123 || z == 144;
            if (!side && !end) continue;
            if (z == 144 && x >= 106 && x <= 112) continue;      // the lift's
            boolean post = side ? z == 123 || z == 127 || z == 131 || z == 135 || z == 139 || z == 144 : x == 98 || x == 102 || x == 106 || x == 112 || x == 116 || x == 120;
            if (post) { c.fill(x, 70, z, x, 78, z, RIB).set(x, 74, z, WARM + "[facing=" + (side ? (x == 98 ? "east" : "west") : z == 123 ? "south" : "north") + ",across=false]"); continue; }
            c.set(x, 70, z, STEEL).fill(x, 71, z, x, 73, z, PALE).set(x, 74, z, STEEL).fill(x, 75, z, x, 76, z, PALE).set(x, 77, z, RIB).set(x, 78, z, BEVEL);
        }
    }

    private static void floor(Kit c) {
        for (int x = 98; x <= 120; x++) for (int z = 123; z <= 144; z++) {
            String s = "minecraft:polished_andesite";
            if (x == 98 || x == 120 || z == 123 || z == 144) s = "minecraft:polished_deepslate";
            else if (x == 106 || x == 110 && (z < 128 || z > 137)) s = RIB;                   // the way through
            else if (x == 104 && z >= 125 && z <= 136) s = "minecraft:yellow_concrete";       // the line's painted line
            c.set(x, 69, z, s);
        }
    }

    private static void ceiling(Kit c) {
        for (int x = 98; x <= 120; x++) for (int z = 123; z <= 144; z++)
            c.set(x, 78, z, x % 8 == 2 ? BEVEL : x % 8 == 6 ? "minecraft:smooth_quartz" : z % 4 == 1 ? "chipped:pegged_white_concrete|minecraft:white_concrete" : PALE);
        for (int z : new int[]{127, 131, 135, 139}) {
            c.fill(99, 77, z, 119, 77, z, RIB);
            for (int x : new int[]{99, 119}) c.set(x, 76, z, RIB);
            c.set(100, 76, z, GLOW + "[facing=down,across=true]").set(118, 76, z, GLOW + "[facing=down,across=true]");
        }
        c.fill(108, 77, 123, 109, 77, 144, "minecraft:smooth_quartz");
        for (int z = 125; z <= 143; z += 3) c.set(108, 77, z, WARM + "[facing=down,across=true]").set(109, 77, z, WARM + "[facing=down,across=true]");
        for (int x : new int[]{100, 104, 113, 117}) for (int z : new int[]{125, 129, 133, 137, 141}) c.set(x, 78, z, WARM + "[facing=down,across=true]");
    }

    // ---------------------------------------------------------------- the north wall: door, ports, the small store

    private static void north(Builder b, Kit c) {
        c.air(107, 70, 122, 111, 73, 123);
        Works.portFrame(Kit.at(b, 105, 70, 123, Direction.SOUTH), true, PALE);
        Works.portFrame(Kit.at(b, 113, 70, 123, Direction.SOUTH), false, PALE);
        c.fill(107, 74, 123, 111, 74, 123, RIB).fill(107, 74, 124, 111, 74, 124, TOP);
        for (int x = 108; x <= 110; x++) c.set(x, 75, 123, GLOW + "[facing=south,across=true]");
        sign(b, 109, 74, 125, Direction.SOUTH, "COMPONENT LAB");
        for (int x : new int[]{108, 110}) c.set(x, 76, 123, "allclear:hull_vent|minecraft:iron_bars");
        c.set(109, 75, 124, "createdeco:yellow_industrial_iron_lamp[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight").set(109, 76, 123, STEEL).set(109, 75, 123, STEEL);
        for (int x : new int[]{107, 111}) c.fill(x, 75, 123, x, 76, 123, RIB).set(x, 76, 124, "allclear:hull_plate_dark_slab[type=top]");
        c.set(105, 74, 123, "create:shaft[axis=z]|minecraft:lightning_rod[facing=south]").set(105, 76, 123, "factory_blocks:metalbox|minecraft:gray_concrete");
        c.set(113, 74, 123, "create:copper_casing|minecraft:cut_copper").set(113, 74, 124, "create:copper_valve_handle[facing=south]|minecraft:lever[facing=south]");
        c.set(105, 76, 124, "createdeco:decal_electrical[face=wall,facing=south]|minecraft:stone_button[facing=south]");
        // The small store beside the out port: drawers at hand, shelves over them.
        String[][] kept = {{"ae2:silicon*32", "ae2:certus_quartz_crystal*12"}, {"minecraft:redstone*40", "minecraft:gold_ingot*8"}, {"minecraft:copper_ingot*24", "minecraft:quartz*16"}};
        for (int i = 0; i < 3; i++) Works.drawer(Kit.at(b, 116 + i, 70, 123, Direction.SOUTH).to(0, 0, 1), 2, false, kept[i]);
        c.fill(116, 71, 124, 118, 71, 124, SHELF + "south]").fill(116, 73, 124, 118, 73, 124, SHELF + "south]");
        c.set(116, 72, 124, "supplementaries:jar|minecraft:decorated_pot").put(116, 72, 124, "minecraft:redstone*30");
        c.set(118, 72, 124, "minecraft:potted_fern").set(117, 74, 124, "supplementaries:jar|minecraft:decorated_pot").put(117, 74, 124, "minecraft:flint*20");
        sign(b, 117, 72, 124, Direction.SOUTH, "SMALL STORE");
        c.set(117, 72, 123, PALE);
        Props.draw("shelf-unit", Kit.at(b, 119, 70, 125, Direction.WEST), 1);
        Props.draw("spares-rack", Kit.at(b, 99, 70, 124, Direction.SOUTH), 0);
    }

    // ---------------------------------------------------------------- the hero: the clean booth

    private static void booth(Builder b, Kit c) {
        for (int x = 112; x <= 119; x++) for (int z = 128; z <= 137; z++) {
            boolean edge = x == 112 || x == 119 || z == 128 || z == 137;
            c.set(x, 69, z, edge ? RIB : "minecraft:smooth_quartz");
            c.set(x, 75, z, edge ? RIB : PALE);
            if (!edge) continue;
            boolean post = (x == 112 || x == 119) && (z == 128 || z == 137);
            if (x == 112 && (z == 131 || z == 133)) { c.fill(x, 70, z, x, 74, z, PALE); continue; }
            if (post) c.fill(x, 70, z, x, 74, z, RIB);
            else if (x == 119) c.fill(x, 70, z, x, 74, z, PALE).set(x, 73, z, WARM + "[facing=west,across=true]");
            else c.set(x, 70, z, BEVEL).fill(x, 71, z, x, 73, z, GLASS).set(x, 74, z, x == 112 ? WARM + "[facing=west,across=true]" : z == 128 && (x == 113 || x == 118) ? WARM + "[facing=north,across=true]" : "minecraft:smooth_quartz");
        }
        for (int x : new int[]{113, 115, 117}) for (int z : new int[]{130, 132, 134, 136}) c.set(x, 75, z, WARM + "[facing=down,across=true]");
        c.air(112, 70, 132, 112, 71, 132);
        sign(b, 114, 74, 127, Direction.NORTH, "THE");
        sign(b, 115, 74, 127, Direction.NORTH, "CLEAN BOOTH");
        sign(b, 117, 74, 127, Direction.NORTH, "SMALL PARTS/BUILT HERE");
        // Benches round three sides.
        for (int z = 129; z <= 136; z++) c.set(118, 70, z, z % 3 == 0 ? BLOCKI : TOP);
        for (int x = 113; x <= 117; x++) { c.set(x, 70, 136, x == 113 ? BLOCKI : TOP); if (x <= 115) c.set(x, 70, 129, x == 113 ? BLOCKI : TOP); }
        c.set(118, 71, 129, "allclear:monitor[facing=west]|minecraft:observer[facing=west]");
        c.set(118, 71, 131, "ae2:charger|minecraft:cauldron");
        c.set(118, 71, 132, "minecraft:brewing_stand");
        thing(c, 118, 71, 133, Direction.UP, "ae2:logic_processor", 0, "Logic processor");
        thing(c, 118, 71, 134, Direction.UP, "ae2:calculation_processor", 1, "Calculation processor");
        c.set(118, 71, 135, "create:nixie_tube|minecraft:lantern");
        thing(c, 117, 71, 136, Direction.UP, "ae2:printed_silicon", 1, "Printed silicon");
        c.set(116, 71, 136, ROD);
        thing(c, 115, 71, 136, Direction.UP, "ae2:engineering_processor", 7, "Engineering processor");
        c.set(113, 71, 136, "supplementaries:jar|minecraft:decorated_pot").put(113, 71, 136, "ae2:silicon*24");
        c.set(113, 71, 129, "minecraft:brewing_stand");
        thing(c, 114, 71, 129, Direction.UP, "minecraft:spyglass", 2, "Microscope eyepiece");
        thing(c, 115, 71, 129, Direction.UP, "minecraft:comparator", 0, "Half a board");
        // The work island under glass: what the booth is making.
        c.fill(115, 70, 132, 115, 70, 133, "create:brass_casing|minecraft:cut_copper").fill(115, 71, 132, 115, 71, 133, GLASS);
        thing(c, 115, 72, 132, Direction.UP, "ae2:engineering_processor", 0, "Today's batch");
        thing(c, 115, 72, 133, Direction.UP, "ae2:logic_processor", 2, "Today's batch");
        c.set(117, 70, 134, "bits_n_bobs:orange_chair[facing=east]|allclear:hull_plate_dark_slab");
    }

    // ---------------------------------------------------------------- the air shower

    private static void shower(Builder b, Kit c) {
        for (int z : new int[]{131, 133}) {
            c.fill(110, 70, z, 111, 72, z, PALE);
            c.fill(110, 70, z, 110, 72, z, RIB).set(111, 71, z, "factory_blocks:vent|minecraft:iron_bars");
        }
        c.fill(110, 73, 131, 111, 73, 133, STEEL);
        c.set(111, 73, 132, NOZZLE).set(110, 73, 132, WARM + "[facing=down,across=true]");
        c.set(111, 72, 132, "minecraft:end_rod[facing=down]");
        for (int z : new int[]{131, 133}) c.shows(110, 73, z, "W10:puff", GLOW + "[facing=west,across=true]", WARM + "[facing=west,across=true]");
        c.set(111, 69, 132, RIB).set(111, 70, 132, PLATE).set(110, 69, 132, "bits_n_bobs:industrial_grating|minecraft:gray_concrete");
        c.set(109, 71, 131, "minecraft:polished_blackstone_button[face=wall,facing=west]").works(109, 71, 131, "W10:puff", How.PRESS);
        sign(b, 109, 72, 131, Direction.WEST, "AIR SHOWER/walk through,/or press");
    }

    // ---------------------------------------------------------------- the solder bench and the parts drawers

    private static void solder(Builder b, Kit c) {
        String[][] parts = {{"minecraft:copper_ingot*20", "minecraft:iron_nugget*30"}, {"minecraft:redstone*18", "minecraft:gold_nugget*25"}, {"ae2:silicon*10", "minecraft:string*6"},
                {"minecraft:glass_pane*8", "minecraft:quartz*9"}, {"minecraft:flint*11", "minecraft:paper*7"}, {"ae2:fluix_crystal*5", "ae2:certus_quartz_crystal*9"}};
        String[] label = {"WIRE", "SOLDER", "CHIPS", "LENSES", "SCREWS", "CRYSTALS"};
        int n = 0;
        for (int z = 126; z <= 134; z++) {
            boolean arm = z % 3 == 2;                                          // 128, 131, 134: a lamp on an arm
            c.set(99, 70, z, arm ? BLOCKI : TOP).set(99, 73, z, PALE).set(99, 74, z, SHELF + "east]");
            if (arm) {
                c.set(99, 72, z, "minecraft:lantern[hanging=true]");
                continue;
            }
            Works.drawer(Kit.at(b, 99, 72, z, Direction.EAST), 2, false, parts[n]);
            sign(b, 100, 73, z, Direction.EAST, "PARTS/" + label[n]);
            n++;
        }
        c.set(99, 75, 127, "supplementaries:jar|minecraft:decorated_pot").set(99, 75, 130, "minecraft:potted_cactus").set(99, 75, 133, "supplementaries:jar|minecraft:decorated_pot");
        thing(c, 99, 71, 126, Direction.UP, "minecraft:shears", 1, "Snips");
        thing(c, 99, 71, 127, Direction.UP, "createaddition:copper_spool|minecraft:string", 0, "A reel of wire");
        c.set(99, 71, 129, "supplementaries:candle_holder_orange[candles=1,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        thing(c, 99, 71, 130, Direction.UP, "create:electron_tube|minecraft:iron_nugget", 0, "A tube to be tested");
        c.set(99, 71, 132, ROD);
        thing(c, 99, 71, 133, Direction.UP, "createaddition:gold_spool|minecraft:string", 0, "A reel of fine wire");
        c.set(99, 71, 134, "minecraft:stone_button[face=floor,facing=east]");
        c.set(100, 70, 128, "bits_n_bobs:brown_chair[facing=west]|allclear:hull_plate_dark_slab");
        sign(b, 100, 75, 130, Direction.EAST, "SOLDER BENCH");
        c.set(99, 75, 130, PALE);
    }

    // ---------------------------------------------------------------- the processor line

    private static void line(Builder b) {
        String[] names = {"INSCRIBER", "ASSEMBLER", "ORB", "SIM CHAMBER"};
        for (int i = 0; i < 4; i++) Works.square(Kit.at(b, 101, 70, 127 + 3 * i, Direction.EAST), 3, 3, names[i]);
    }

    // ---------------------------------------------------------------- Nazari's corner, which Jun dusts

    private static void corner(Builder b, Kit c) {
        for (int x = 99; x <= 103; x++) for (int z = 139; z <= 142; z++) c.set(x, 70, z, x == 99 || x == 103 || z == 139 || z == 142 ? "minecraft:brown_carpet" : "minecraft:orange_carpet");
        // The desk along the south wall.
        c.set(99, 70, 143, BLOCKI).set(100, 70, 143, TOP).set(101, 70, 143, TOP).set(102, 70, 143, BLOCKI);
        c.set(100, 70, 142, "bits_n_bobs:brown_chair[facing=north]|allclear:hull_plate_dark_slab");
        c.set(99, 71, 143, "minecraft:lantern");
        thing(c, 99, 72, 143, Direction.UP, "minecraft:amethyst_shard", 0, "A tiny lamp. It runs on one of her crystals");
        c.set(100, 71, 143, "minecraft:blue_carpet");
        thing(c, 100, 71, 143, Direction.UP, "minecraft:bowl", 0, "A tea ring. The handle mark points left");
        thing(c, 101, 71, 143, Direction.UP, "create:goggles|minecraft:iron_nugget", 0, "Spectacles, mended three times");
        c.set(102, 71, 143, ROD);
        thing(c, 102, 72, 143, Direction.UP, "minecraft:spyglass", 1, "A magnifying glass");
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("For Pranab"), "Jun", 0,
                List.of(Filterable.passThrough(Component.literal("pranab, these are done. please stop sitting on them. jun"))), true));
        c.lectern(103, 70, 143, Direction.NORTH, book);
        Lights.note(Kit.at(b, 100, 72, 143, Direction.NORTH), "pranab, these/are done./please stop");
        Lights.note(Kit.at(b, 101, 72, 143, Direction.NORTH), "sitting on/them. jun");
        sign(b, 101, 73, 143, Direction.NORTH, "F. NAZARI/STILL HERS/DUST ONLY/JUN");
        c.set(100, 74, 143, SHELF + "north]").set(101, 74, 143, SHELF + "north]").set(102, 74, 143, SHELF + "north]");
        c.set(100, 75, 143, "minecraft:small_amethyst_bud[facing=up]").set(101, 75, 143, "supplementaries:jar|minecraft:decorated_pot").set(102, 75, 143, "minecraft:potted_azure_bluet");
        // Her crystals, in their drawers, and her books.
        for (int z = 137; z <= 138; z++) {
            Works.drawer(Kit.at(b, 99, 70, z, Direction.EAST), 2, false, "minecraft:amethyst_shard*" + (z - 130), "minecraft:quartz*3");
            c.set(99, 71, z, TOP);
        }
        c.set(99, 72, 137, "minecraft:small_amethyst_bud[facing=up]").set(99, 72, 138, "minecraft:potted_allium");
        Props.draw("bookcase", Kit.at(b, 99, 70, 142, Direction.EAST), 2);
        c.set(103, 76, 141, "minecraft:chain[axis=y]").fill(103, 77, 141, 103, 77, 141, "minecraft:chain[axis=y]").set(103, 75, 141, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- workbenches under the cat circuit

    private static void benches(Builder b, Kit c) {
        // The circuit, on a dark board: copper traces for a cat, its tail run out to earth.
        String[] cat = {"o...o..", "oo.oo..", "o.o.o.o", "ooooo.o", "..o...o", "..ooooo"};
        for (int r = 0; r < cat.length; r++) for (int i = 0; i < 7; i++) {
            int x = 119 - i, y = 77 - r;
            c.set(x, y, 144, cat[r].charAt(i) == 'o' ? "minecraft:orange_terracotta" : "minecraft:black_concrete");
        }
        for (int x : new int[]{118, 116}) c.set(x, 75, 144, "minecraft:ochre_froglight");
        sign(b, 115, 71, 143, Direction.NORTH, "IT WORKS/the tail is the/ground wire");
        thing(c, 117, 71, 144, Direction.NORTH, "minecraft:redstone", 0, "A circuit drawn like a cat. Jun's");
        // Two workbenches and the steel between them.
        for (int x = 113; x <= 119; x++) c.set(x, 70, 143, x == 115 || x == 117 ? "minecraft:crafting_table" : TOP);
        c.set(113, 71, 143, "supplementaries:jar|minecraft:decorated_pot").put(113, 71, 143, "minecraft:charcoal*12", "minecraft:iron_nugget*9", "minecraft:redstone*5");
        Lights.note(Kit.at(b, 113, 72, 143, Direction.NORTH), "lessons");
        c.set(119, 71, 143, "supplementaries:jar|minecraft:decorated_pot").put(119, 71, 143, "minecraft:gold_nugget*64", "minecraft:gold_nugget*64", "minecraft:iron_nugget*50");
        Lights.note(Kit.at(b, 119, 72, 143, Direction.NORTH), "SWEAR JAR");
        thing(c, 114, 71, 143, Direction.UP, "create:wrench|minecraft:iron_pickaxe", 1, "Jun's spanner");
        thing(c, 116, 71, 143, Direction.UP, "minecraft:repeater", 0, "One that didn't work");
        c.set(118, 71, 143, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        c.set(115, 70, 142, "bits_n_bobs:orange_chair[facing=south]|allclear:hull_plate_dark_slab");
        Props.draw("tool-wall", Kit.at(b, 119, 70, 138, Direction.WEST), 1);
        Props.draw("cable-drum", Kit.at(b, 113, 70, 138, Direction.SOUTH), 0);
    }

    // ---------------------------------------------------------------- cable trays from the power port to booth and bench

    private static void trays(Kit c) {
        for (int z = 124; z <= 132; z++) c.set(105, 76, z, z % 3 == 0 ? STEEL : TRAY);
        for (int x = 106; x <= 113; x++) c.set(x, 76, 132, x % 3 == 0 ? STEEL : TRAY);
        for (int x = 100; x <= 104; x++) c.set(x, 76, 130, x % 3 == 0 ? STEEL : TRAY);
        for (int z : new int[]{125, 129}) c.set(105, 77, z, CABLE);
        c.set(102, 77, 130, CABLE).set(107, 77, 132, CABLE).set(111, 77, 132, CABLE);
    }

    // ---------------------------------------------------------------- things

    private static void sign(Builder b, int x, int y, int z, Direction face, String text) { Lights.sign(Kit.at(b, x, y, z, face), text); }

    /** Something lying there with a name to be read when looked at. */
    private static void thing(Kit p, int x, int y, int z, Direction side, String item, int spin, String name) {
        BlockPos s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        Direction way = side.getAxis() == Direction.Axis.Y ? side : p.b.face(side);
        var f = new ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), way);
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }

    /** The air shower: it puffs once as somebody steps on its plate, from either side, and at its button. */
    private static final class Shower {
        private static final Set<UUID> ON = new HashSet<>();

        static void walked(ServerPlayer p) {
            BlockPos at = p.blockPosition();
            ServerLevel level = p.serverLevel();
            // Known by its own stack, so a turned site works too: the plate, and the nozzle head three over it.
            boolean in = level.getBlockState(at).is(Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE) && level.getBlockState(at.above(3)).equals(Kit.state(NOZZLE));
            if (!in) ON.remove(p.getUUID());
            else if (ON.add(p.getUUID())) puff(level, at);
        }

        static void near(ServerLevel level, BlockPos button) {
            for (BlockPos p : BlockPos.betweenClosed(button.offset(-3, -2, -3), button.offset(3, 1, 3)))
                if (level.getBlockState(p).is(Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE)) { puff(level, p); return; }
        }

        private static void puff(ServerLevel level, BlockPos at) {
            level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 1.4, at.getZ() + 0.5, 40, 0.45, 0.5, 0.45, 0.02);
            level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.7F);
        }
    }
}
