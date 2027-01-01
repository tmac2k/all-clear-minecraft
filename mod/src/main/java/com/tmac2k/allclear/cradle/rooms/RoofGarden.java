package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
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
 * T12, Roof Garden, on top of the greenhouse, open to the sky. Six square beds in white rims with forty years of growth in
 * them, the table under the vine where the seven had their last supper, the water butt, and a bench that looks north.
 */
public final class RoofGarden {
    public static final CradleSpec SPEC = new CradleSpec().hero(61, 116, 128)
            .target("hatch", 72, 114, 143).target("table", 62, 114, 136).target("lantern lever", 64, 114, 134)
            .target("note", 64, 114, 139).target("bench", 63, 114, 125).target("water butt", 74, 114, 125)
            .allow("minecraft:oak_leaves", "minecraft:smooth_quartz_slab", "minecraft:short_grass", "minecraft:azalea_leaves", "minecraft:flowering_azalea_leaves")
            .view("hatch", 72, 114, 143, 60, 114, 132).view("table", 64, 114, 136, 58, 114, 136)
            .view("bench", 65, 114, 127, 62, 114, 118).view("air", 50, 126, 150, 63, 113, 133);

    private static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", SLAB = "allclear:hull_plate_slab|minecraft:smooth_quartz_slab",
            TOP = "allclear:hull_plate_slab[type=top]|minecraft:smooth_quartz_slab[type=top]",
            FLOOR = "minecraft:smooth_stone", GRASS = "minecraft:grass_block", MOSS = "minecraft:moss_block",
            FARM = "minecraft:farmland[moisture=7]", LEAF = "minecraft:oak_leaves[persistent=true]",
            BLOSSOM = "minecraft:flowering_azalea_leaves[persistent=true]", LANTERN = "minecraft:lantern",
            LADDER = "createdeco:industrial_iron_ladder[facing=north]|create:andesite_ladder[facing=north]", DRUM = "chipped:metal_barrel|minecraft:cauldron",
            CHAIR = "bits_n_bobs:white_chair", RIM = "minecraft:smooth_quartz_slab[type=bottom]", SWITCH = "T12:lanterns";

    private RoofGarden() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);          // the lab's own coordinates
        c.air(51, 114, 122, 75, 121, 145);
        deck(c);
        rim(c);
        beds(c);
        appleTree(c);
        pergola(b, c);
        table(c);
        lever(b, c);
        note(b, c);
        water(c);
        bees(c);
        kite(c);
        view(c);
        hatch(c);
    }

    // ---------------------------------------------------------------- the deck: pale plates, grass in the joints

    private static boolean hole(int x, int z) { return x >= 67 && x <= 72 && z >= 129 && z <= 135; }

    private static void deck(Kit c) {
        for (int x = 51; x <= 75; x++) for (int z = 122; z <= 145; z++) {
            if (hole(x, z)) {
                c.air(x, 112, z, x, 113, z);
                continue;
            }
            boolean joint = ((x - 52) % 4 == 2 || (z - 122) % 4 == 1) && x > 51 && x < 75 && z > 122 && z < 145;
            boolean walk = x == 64 || z == 143 || z == 124;
            c.set(x, 112, z, STEEL).set(x, 113, z, joint ? GRASS : FLOOR);
            boolean built = x >= 55 && x <= 62 && z >= 133 && z <= 140 || x >= 66 && x <= 73 && z >= 128 && z <= 136 || x >= 73;
            if (!joint || walk || built ) continue;
            int k = c.roll(x, 114, z, 3, 16);
            if (k < 9) c.set(x, 114, z, "minecraft:short_grass");
            else if (k <= 10) c.set(x, 114, z, "minecraft:tall_grass[half=lower]").set(x, 115, z, "minecraft:tall_grass[half=upper]");
            else if (k == 11) c.set(x, 114, z, "minecraft:moss_carpet");
        }
        // The low rail round the hole where the old tree comes up.
        for (int x = 67; x <= 72; x++) {
            ring(c, x, 114, 128, false, true, false, true);
            ring(c, x, 114, 136, false, true, false, true);
        }
        for (int z = 129; z <= 135; z++) {
            ring(c, 66, 114, z, true, false, true, false);
            ring(c, 73, 114, z, true, false, true, false);
        }
        ring(c, 66, 114, 128, false, true, true, false);
        ring(c, 73, 114, 128, false, false, true, true);
        ring(c, 66, 114, 136, true, true, false, false);
        ring(c, 73, 114, 136, true, false, false, true);
    }

    private static void ring(Kit c, int x, int y, int z, boolean n, boolean e, boolean s, boolean w) {
        String sides = "[north=" + n + ",east=" + e + ",south=" + s + ",west=" + w + "]";
        c.set(x, y, z, "createdeco:iron_mesh_fence" + sides + "|minecraft:nether_brick_fence" + sides);
    }

    private static void bars(Kit c, int x, int y, int z, boolean n, boolean e, boolean s, boolean w) {
        c.set(x, y, z, "minecraft:iron_bars[north=" + n + ",east=" + e + ",south=" + s + ",west=" + w + "]");
    }

    // ---------------------------------------------------------------- the edge: a solid rim and a rail, lanterns on it

    private static void rim(Kit c) {
        for (int x = 51; x <= 75; x++) for (int z : new int[]{122, 145}) {
            c.set(x, 114, z, PLATE);
            fence(c, x, 115, z, false, x < 75, false, x > 51);
        }
        for (int z = 123; z <= 144; z++) for (int x : new int[]{51, 75}) {
            c.set(x, 114, z, PLATE);
            fence(c, x, 115, z, true, false, true, false);
        }
        fence(c, 51, 115, 122, false, true, true, false);
        fence(c, 75, 115, 122, false, false, true, true);
        fence(c, 51, 115, 145, true, true, false, false);
        fence(c, 75, 115, 145, true, false, false, true);
        // The lanterns stand on top of the rail: nothing on the rim to climb by.
        for (int[] p : new int[][]{{51, 122}, {75, 122}, {51, 145}, {75, 145}, {51, 134}, {75, 134}, {57, 122}, {70, 122}, {63, 145}, {51, 128}}) {
            c.set(p[0], 114, p[1], ORANGE).set(p[0], 116, p[1], LANTERN);
        }
        // Glass where the bench looks out, over the valley.
        c.fill(60, 114, 122, 66, 115, 122, "create:framed_glass|minecraft:glass");
    }

    private static void fence(Kit c, int x, int y, int z, boolean n, boolean e, boolean s, boolean w) {
        String sides = "[north=" + n + ",east=" + e + ",south=" + s + ",west=" + w + "]";
        c.set(x, y, z, "createdeco:industrial_iron_mesh_fence" + sides + "|minecraft:nether_brick_fence" + sides);
    }

    // ---------------------------------------------------------------- the beds: square, in white rims

    /** A bed five by five: soil sunk in the deck, a white rim round it. */
    private static void frame(Kit c, int x0, int z0, String soil) {
        for (int x = x0; x < x0 + 5; x++) for (int z = z0; z < z0 + 5; z++) {
            boolean edge = x == x0 || x == x0 + 4 || z == z0 || z == z0 + 4;
            c.set(x, 113, z, edge ? FLOOR : soil).air(x, 114, z, x, 115, z);
            if (edge) c.set(x, 114, z, RIM);
        }
    }

    private static void tall(Kit c, int x, int z, String plant) {
        c.set(x, 114, z, plant + "[half=lower]").set(x, 115, z, plant + "[half=upper]");
    }

    private static void beds(Kit c) {
        // 1: vegetables gone to seed.
        frame(c, 53, 126, FARM);
        String[] veg = {"minecraft:wheat[age=7]", "minecraft:carrots[age=7]", "minecraft:potatoes[age=7]", "minecraft:beetroots[age=3]", "farmersdelight:cabbages[age=7]|minecraft:wheat[age=7]", "farmersdelight:onions[age=7]|minecraft:carrots[age=7]"};
        for (int x = 54; x <= 56; x++) for (int z = 127; z <= 129; z++) c.set(x, 114, z, veg[c.roll(x, 114, z, 5, veg.length)]);
        c.set(54, 113, 127, MOSS).set(56, 113, 129, MOSS);
        c.set(56, 113, 127, MOSS).set(56, 114, 127, "minecraft:fern");
        tall(c, 54, 127, "minecraft:large_fern");
        tall(c, 56, 129, "minecraft:large_fern");

        // 3: flowers.
        frame(c, 53, 140, MOSS);
        tall(c, 54, 141, "minecraft:peony");
        tall(c, 56, 141, "minecraft:lilac");
        tall(c, 55, 142, "minecraft:sunflower");
        tall(c, 54, 143, "minecraft:rose_bush");
        tall(c, 56, 143, "minecraft:sunflower");
        c.set(55, 114, 141, "minecraft:allium").set(54, 114, 142, "minecraft:oxeye_daisy").set(56, 114, 142, "minecraft:poppy").set(55, 114, 143, "minecraft:cornflower");

        // 4: berries.
        frame(c, 59, 140, MOSS);
        for (int[] p : new int[][]{{60, 141}, {62, 141}, {61, 142}, {60, 143}}) c.set(p[0], 114, p[1], "minecraft:sweet_berry_bush[age=3]");
        c.set(61, 114, 141, "farmersdelight:wild_tomatoes|minecraft:fern").set(62, 114, 143, "farmersdelight:wild_tomatoes|minecraft:fern")
                .set(60, 114, 142, "minecraft:flowering_azalea").set(62, 114, 142, "farmersdelight:wild_beetroots|minecraft:fern");
        c.set(61, 114, 143, BLOSSOM);

        // 5: by the hatch, a pumpkin run wild and the flowers the bees like.
        frame(c, 66, 138, MOSS);
        c.set(67, 114, 139, "minecraft:dandelion").set(69, 114, 141, "minecraft:poppy").set(68, 114, 141, "minecraft:azure_bluet");
        c.set(69, 114, 139, "minecraft:pumpkin");
        c.set(67, 114, 141, "minecraft:allium");
        c.set(68, 114, 139, "minecraft:orange_tulip").set(67, 114, 140, "minecraft:azure_bluet").set(68, 114, 140, "minecraft:fern")
                .set(69, 114, 140, "minecraft:poppy");

        // 6: the beans, on their poles. "Water the beans."
        frame(c, 69, 123, FARM);
        for (int x = 70; x <= 72; x += 2) for (int z = 124; z <= 126; z += 2) {
            c.set(x, 113, z, MOSS).set(x, 114, z, LEAF).set(x, 116, z, LEAF).set(x, 117, z, BLOSSOM);
            ring(c, x, 115, z, false, false, false, false);
        }
        for (int[] p : new int[][]{{71, 124}, {70, 125}, {72, 125}, {71, 126}, {71, 125}}) c.set(p[0], 114, p[1], "minecraft:beetroots[age=3]");
        // The string the beans have climbed, pole to pole.
        for (int x : new int[]{70, 72}) c.set(x, 116, 125, "minecraft:chain[axis=z]");
        c.set(71, 116, 124, "minecraft:chain[axis=x]").set(71, 116, 126, "minecraft:chain[axis=x]");
        c.air(69, 114, 127, 73, 114, 127);                   // no step up beside the tree's rail
    }

    private static void appleTree(Kit c) {
        // 2: the small apple tree.
        frame(c, 59, 126, MOSS);
        for (int x = 59; x <= 63; x++) for (int z = 126; z <= 130; z++) for (int y = 116; y <= 119; y++) {
            int far = Math.abs(x - 61) + Math.abs(z - 128) + (y == 119 ? 2 : y == 118 ? 1 : 0);
            if (far <= 3 && c.roll(x, y, z, 9, 10) < (far == 3 ? 6 : 10)) c.set(x, y, z, c.roll(x, y, z, 10, 8) == 0 ? BLOSSOM : LEAF);
        }
        c.fill(61, 113, 128, 61, 117, 128, "minecraft:oak_log[axis=y]");
        int[][] fruit = {{60, 127}, {62, 129}, {60, 129}};
        for (int[] f : fruit) {
            c.set(f[0], 116, f[1], LEAF);
            thing(c, f[0], 115, f[1], Direction.DOWN, "minecraft:apple", 0, "Ripe fruit");
        }
        c.set(60, 114, 127, "minecraft:short_grass").set(62, 114, 127, "minecraft:fern").set(60, 114, 129, "minecraft:poppy").set(62, 114, 129, "minecraft:short_grass")
                .set(61, 114, 129, "minecraft:azalea");
        thing(c, 61, 114, 127, Direction.UP, "minecraft:apple", 2, "A windfall");
    }

    // ---------------------------------------------------------------- the vine, on orange posts

    private static void pergola(Builder b, Kit c) {
        for (int x : new int[]{55, 62}) for (int z : new int[]{133, 139}) {
            c.set(x, 113, z, STEEL).fill(x, 114, z, x, 117, z, ORANGE);
        }
        for (int x : new int[]{55, 57, 60, 62}) c.fill(x, 118, 133, x, 118, 139, ORANGE);
        c.fill(55, 118, 133, 62, 118, 133, ORANGE).fill(55, 118, 139, 62, 118, 139, ORANGE);
        for (int x = 55; x <= 62; x++) for (int z = 133; z <= 139; z++) {
            // Thin: on the beams, and a spray off them here and there, so the sky shows through.
            if (vine(c, x, z) && (beam(x, z) || beam(x - 1, z) && vine(c, x - 1, z) || beam(x + 1, z) && vine(c, x + 1, z))) {
                c.set(x, 119, z, c.roll(x, 119, z, 14, 3) == 0 ? BLOSSOM : "minecraft:azalea_leaves[persistent=true]");
            }
        }
        // The vine's own stems, down from the beams at the back and the west, and up the west posts.
        for (int z = 134; z <= 138; z++) hang(c, 54, z, "east", c.roll(54, 0, z, 15, 2));
        for (int x = 56; x <= 61; x++) hang(c, x, 140, "north", c.roll(x, 0, 140, 16, 2));
        for (int y = 114; y <= 115; y++) c.set(54, y, 133, "minecraft:vine[east=true]").set(55, y, 140, "minecraft:vine[north=true]");
        // The initials, in the vine post.
        Lights.note(Kit.at(b, 63, 115, 139, Direction.EAST), "L + J/yes");
    }

    private static boolean vine(Kit c, int x, int z) { return c.roll(x, 119, z, 13, 10) < 4; }

    private static boolean beam(int x, int z) { return x == 55 || x == 57 || x == 60 || x == 62 || z == 133 || z == 139; }

    /** {@code n} lengths of vine down from the beam on their {@code side}. */
    private static void hang(Kit c, int x, int z, String side, int n) {
        for (int i = 0; i <= n; i++) c.set(x, 118 - i, z, "minecraft:vine[" + side + "=true]");
    }

    // ---------------------------------------------------------------- the table: seven seats, seven cups

    private static void table(Kit c) {
        c.fill(56, 113, 134, 61, 113, 139, "minecraft:orange_concrete");
        c.fill(56, 114, 136, 61, 114, 137, TOP);
        for (int x = 57; x <= 60; x++) c.set(x, 114, 135, CHAIR + "[facing=south]|" + SLAB);
        for (int x = 57; x <= 59; x++) c.set(x, 114, 138, CHAIR + "[facing=north]|" + SLAB);
        // Seven cups, one at each seat.
        int[][] at = {{57, 136}, {58, 136}, {59, 136}, {60, 136}, {57, 137}, {58, 137}, {59, 137}};
        for (int[] p : at) c.set(p[0], 115, p[1], "supplementaries:goblet|minecraft:flower_pot");
        // Candles at the ends, and what was left of the meal.
        c.set(56, 115, 136, "minecraft:white_candle[candles=3,lit=true]").set(61, 115, 136, "minecraft:orange_candle[candles=2,lit=true]");
        c.set(56, 115, 137, "farmersdelight:apple_pie[facing=north,bites=2]|minecraft:cake[bites=3]");
        thing(c, 61, 115, 137, Direction.UP, "minecraft:bread", 1, "Bread");
        c.set(60, 115, 137, "minecraft:heavy_weighted_pressure_plate");
        thing(c, 60, 115, 137, Direction.UP, "minecraft:wheat_seeds", 1, "A plate of crumbs");
    }

    // ---------------------------------------------------------------- the one click: the lanterns

    private static void lever(Builder b, Kit c) {
        c.fill(63, 113, 133, 63, 113, 135, "minecraft:yellow_concrete").set(64, 113, 134, "minecraft:yellow_concrete");
        c.air(63, 114, 133, 63, 115, 135);
        c.set(63, 114, 134, ORANGE).set(63, 115, 134, "minecraft:lever[face=floor,facing=west]").works(63, 115, 134, SWITCH, How.FLIP);
        Lights.sign(Kit.at(b, 64, 114, 134, Direction.EAST), "LANTERNS/PULL THE LEVER");
        Lights.sign(Kit.at(b, 63, 115, 133, Direction.EAST), "LIGHT THEM/AT SUPPER/NOT BEFORE/T.");
        String off = "supplementaries:candle_holder_orange[face=ceiling,facing=north,candles=4,lit=false]|minecraft:orange_candle[lit=false]",
                on = "supplementaries:candle_holder_orange[face=ceiling,facing=north,candles=4,lit=true]|minecraft:ochre_froglight";
        for (int x : new int[]{57, 60}) for (int z : new int[]{134, 136, 138}) c.shows(x, 117, z, SWITCH, off, on);
    }

    // ---------------------------------------------------------------- the note

    private static void note(Builder b, Kit c) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("To whoever finds it"), "Everyone", 0,
                List.of(Filterable.passThrough((Component) Component.literal(
                        "Eat what is ripe. Water the beans. The cups are clean. There were seven of us at this table and there is room for you.\n\nEveryone, 24 May"))), true));
        c.air(65, 114, 139, 65, 115, 140);
        c.lectern(65, 114, 139, Direction.WEST, book);
        c.set(65, 114, 140, ORANGE).set(65, 115, 140, LANTERN);
    }

    // ---------------------------------------------------------------- the water butt

    private static void water(Kit c) {
        c.fill(74, 114, 123, 74, 115, 123, DRUM);
        c.set(74, 115, 124, "supplementaries:faucet[facing=south]|minecraft:tripwire_hook[facing=south]");
        c.lay(74, 114, 124, "minecraft:water_bucket", 0);

    }

    // ---------------------------------------------------------------- the bee box

    private static void bees(Kit c) {
        c.set(74, 114, 140, "create:metal_girder[axis=y]|minecraft:iron_bars");
        c.set(74, 115, 140, "minecraft:beehive[facing=west,honey_level=5]").set(74, 116, 140, SLAB + "[type=bottom]");
        thing(c, 73, 115, 140, Direction.WEST, "minecraft:honeycomb", 0, "A bee box");
        c.set(74, 114, 141, "minecraft:potted_dandelion");
    }

    // ---------------------------------------------------------------- the kite, caught on its post

    private static void kite(Kit c) {
        c.fill(52, 114, 127, 52, 115, 127, "create:metal_girder[axis=y]|minecraft:iron_bars");
        int[] half = {0, 1, 2, 1, 0};
        for (int i = 0; i < half.length; i++) for (int d = -half[i]; d <= half[i]; d++) {
            c.set(52, 116 + i, 127 + d, d == 0 && i == 2 ? "minecraft:white_wool" : "minecraft:red_wool");
        }
        c.fill(52, 114, 129, 52, 117, 129, "minecraft:chain[axis=y]");
        thing(c, 52, 114, 128, Direction.UP, "minecraft:string", 0, "A kite, with string for whoever is taller");
    }

    // ---------------------------------------------------------------- the view north

    private static void view(Kit c) {
        c.air(59, 114, 123, 67, 116, 124);
        for (int x = 62; x <= 64; x++) c.set(x, 114, 124, CHAIR + "[facing=north]|" + SLAB);
        c.set(61, 114, 124, SLAB).set(65, 114, 124, SLAB);

        // Pots somebody meant to fill, along the west walk.
        c.set(52, 114, 131, "minecraft:decorated_pot").set(52, 114, 132, "minecraft:potted_fern")
                .set(52, 114, 141, "minecraft:flower_pot").set(52, 114, 142, "minecraft:potted_bamboo");
    }

    // ---------------------------------------------------------------- the hatch

    private static void hatch(Kit c) {
        c.fill(72, 112, 144, 74, 113, 144, PLATE);
        c.fill(72, 114, 144, 74, 114, 144, ORANGE);
        // One rung above the deck, so the last step is a step down, onto yellow.
        c.fill(73, 112, 143, 73, 114, 143, LADDER);
        c.set(72, 113, 143, "minecraft:yellow_concrete").set(73, 113, 142, "minecraft:yellow_concrete");
        c.air(72, 114, 142, 72, 116, 143).air(73, 114, 142, 73, 116, 142);
        bars(c, 74, 114, 143, true, false, true, false);
        bars(c, 74, 114, 142, false, false, true, false);
    }

    // ---------------------------------------------------------------- things

    /** Something lying or hanging there with a name to be read when looked at. */
    private static void thing(Kit c, int x, int y, int z, Direction side, String item, int spin, String name) {
        var p = c.spot(x, y, z);
        ItemStack stack = Kit.item(item);
        if (stack.isEmpty() || !c.b.inChunk(p.getX(), p.getY(), p.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(c.b.level().getLevel(), c.b.world(p.getX(), p.getY(), p.getZ()), side.getAxis() == Direction.Axis.Y ? side : c.b.face(side));
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        c.b.level().addFreshEntity(f);
    }
}
