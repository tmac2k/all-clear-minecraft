package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * T10, Sun Deck. Its card is in docs/cradle/rooms.md; Pranab came up here to write down clouds. A steel deck one step
 * over the yard: the flower of the pipe head over the Sun Riser, a raised horseshoe round it with four marked squares
 * for the player's solar neutron activators, Radek's sunbathing spot west, Ioan's sundial east, panels along the north.
 *
 * <p>The deck's blocks are at y 100 (feet 101), the horseshoe's at y 101 (feet 102). The plan cuts the riser's lining
 * after this is drawn: x 77..81, z 82..86 at y 100 is its lid, so nothing of ours is drawn there below y 101.
 */
public final class SunDeck {
    public static final CradleSpec SPEC = new CradleSpec().hero(79, 105, 84)
            .target("the shutter lever", 74, 101, 83)
            .target("sun machine west", 73, 102, 81).target("sun machine north-west", 75, 102, 77)
            .target("sun machine north-east", 83, 102, 77).target("sun machine east", 85, 102, 81)
            .target("the lounger", 69, 101, 83).target("the sundial", 89, 101, 79).target("cloud watching", 89, 101, 75)
            .clear(72, 101, 84, 75, 103, 84, "the way in from the steps")
            .clear(72, 101, 74, 86, 104, 75, "behind the machines: room to lay the waste tube")
            .clear(75, 101, 79, 83, 103, 81, "the court under the pipe head, where the tube stubs lie")
            .clear(87, 101, 72, 91, 103, 85, "Ioan's side: the sundial wants nothing near it")
            .clear(66, 101, 72, 71, 103, 79, "Radek's tan line, painted on the deck")
            .allow("allclear:hull_plate", "allclear:hull_plate_dark", "allclear:hull_plate_orange", "create:industrial_iron_block", "allclear:black_glossy_panel", "minecraft:iron_bars")
            .view("front", 79, 100, 100, 79, 105, 84)
            .view("steps", 73, 100, 96, 79, 104, 84)
            .view("from-the-air", 70, 111, 95, 79, 101, 80)
            .view("sunbathing", 72, 102, 85, 69, 101, 81)
            .view("court", 79, 102, 75, 79, 102, 84)
            .view("east", 90, 101, 85, 78, 103, 80);

    private static final String PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            ORANGE = "allclear:hull_plate_orange|minecraft:orange_concrete", DECK = "create:industrial_iron_block|minecraft:gray_concrete",
            PANEL = "allclear:black_glossy_panel|minecraft:black_concrete", SHEET = "createdeco:iron_sheet_metal|minecraft:iron_block",
            SLAB = "allclear:hull_plate_slab|minecraft:smooth_quartz_slab", YELLOW = "minecraft:yellow_concrete", AIR = "minecraft:air",
            GLOW = "minecraft:shroomlight", WHITE = "minecraft:white_concrete", ORANGE_SLAB = "minecraft:waxed_cut_copper_slab", LAMP = "minecraft:ochre_froglight", PIPE = "allclear:hull_plate_slab[type=bottom]|minecraft:smooth_quartz_slab[type=bottom]",
            ROD = "minecraft:lightning_rod[facing=up]", EW = "minecraft:iron_bars[east=true,west=true]", NS = "minecraft:iron_bars[north=true,south=true]",
            POST = "minecraft:polished_blackstone_wall|minecraft:andesite_wall", LANTERN = "minecraft:lantern",
            UP_NORTH = "minecraft:smooth_quartz_stairs[facing=north,half=bottom]",
            DARK_STEP = "allclear:hull_plate_dark_stairs[facing=north,half=bottom]|minecraft:deepslate_tile_stairs[facing=north,half=bottom]";
    /** The one click. */
    private static final String SHUT = "T10:shutter";

    private SunDeck() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        deck(c);
        fence(c);
        horseshoe(b, c);
        head(b, c);
        lever(b, c);
        panels(c);
        sunbathing(b, c);
        tanLine(b, c);
        sundial(b, c);
        clouds(b, c);
    }

    // ---------------------------------------------------------------- the deck

    private static void deck(Kit c) {
        c.air(66, 101, 72, 92, 107, 85);
        c.fill(66, 99, 72, 92, 99, 85, STEEL);
        c.fill(66, 100, 72, 92, 100, 85, ORANGE).fill(67, 100, 73, 91, 100, 84, DECK);
        // White walking panels in from the steps.
        c.fill(72, 100, 83, 75, 100, 84, PLATE);
        // Where the tube would go, painted behind the squares.
        for (int x = 72; x <= 86; x += 2) c.set(x, 100, 74, YELLOW);
        // Lamps let into the deck.
        for (int x : new int[]{67, 71, 87, 91}) for (int z : new int[]{73, 79, 84}) c.set(x, 100, z, LAMP);
        for (int x : new int[]{76, 82}) c.set(x, 100, 80, LAMP);
        // The steps up from the yard's path.
        c.fill(72, 100, 85, 75, 100, 85, UP_NORTH);
    }

    private static void fence(Kit c) {
        for (int x = 66; x <= 92; x++) {
            rail(c, x, 72, x % 4 == 2 || x == 92, EW);
            if (x < 72 || x > 75) if (x < 77 || x > 81) rail(c, x, 85, x == 66 || x == 71 || x == 76 || x == 82 || x == 87 || x == 92, EW);
        }
        for (int z = 73; z <= 84; z++) {
            rail(c, 66, z, z == 76 || z == 81, NS);
            rail(c, 92, z, z == 76 || z == 81, NS);
        }
        for (int x : new int[]{66, 92}) for (int z : new int[]{72, 85}) c.set(x, 101, z, PLATE).set(x, 102, z, ORANGE).set(x, 103, z, LANTERN);
        for (int x : new int[]{71, 76}) c.set(x, 101, 85, PLATE).set(x, 102, 85, LANTERN);
        // Its name, on a white post beside the steps, on the deck side.
        c.set(70, 101, 85, PLATE);
        Lights.sign(c.to(70, 101, 84).turned(net.minecraft.world.level.block.Rotation.CLOCKWISE_180), "SAFETY FENCE/LEAN, DO NOT/CLIMB");
    }

    private static void rail(Kit c, int x, int z, boolean post, String bars) { c.set(x, 101, z, post ? POST : bars); }

    // ---------------------------------------------------------------- the four squares

    /** A low horseshoe round the head, open to the south, a step at the end of each arm. */
    private static void horseshoe(Builder b, Kit c) {
        c.fill(72, 101, 76, 86, 101, 78, STEEL);
        for (int x : new int[]{72, 84}) {
            c.fill(x, 101, 79, x + 2, 101, 82, STEEL);
            c.fill(x, 101, 83, x + 2, 101, 83, DARK_STEP);
        }
        for (int x : new int[]{77, 79, 81}) c.set(x, 101, 77, x == 79 ? LAMP : STEEL);
        // Each square's middle is where the activator stands; its sky stays open.
        pad(c, 73, 81);
        pad(c, 75, 77);
        pad(c, 83, 77);
        pad(c, 85, 81);
        // A stub of pipe from the head towards each. For show: nothing runs in them, and the signs say so.
        for (int x : new int[]{75, 76, 77}) c.set(x, 101, 82, PIPE);
        for (int x : new int[]{81, 82, 83}) c.set(x, 101, 82, PIPE);
        for (int x : new int[]{76, 82}) for (int z = 79; z <= 81; z++) c.set(x, 101, z, PIPE);
        c.set(77, 101, 81, PIPE).set(81, 101, 81, PIPE);
        Lights.sign(Kit.at(b, 75, 101, 79, Direction.SOUTH), "SUN MACHINE/HERE");
        Lights.sign(Kit.at(b, 83, 101, 79, Direction.SOUTH), "SUN MACHINE/HERE");
        Lights.sign(Kit.at(b, 75, 101, 81, Direction.EAST), "SUN MACHINE/HERE");
        Lights.sign(Kit.at(b, 83, 101, 81, Direction.WEST), "SUN MACHINE/HERE");
        // What the squares are for, what joins and what is still to add: on the back of the middle, facing the court.
        Lights.sign(Kit.at(b, 77, 101, 79, Direction.SOUTH), "YOU ADD: SOLAR/NEUTRON/ACTIVATOR, ONE/ON EACH SQUARE");
        Lights.sign(Kit.at(b, 78, 101, 79, Direction.SOUTH), "WASTE IN: SIDE/OR BACK./POLONIUM OUT:/THE FRONT.");
        Lights.sign(Kit.at(b, 80, 101, 79, Direction.SOUTH), "THE RISER JOINS/NOTHING. STUBS/ARE FOR SHOW.");
        Lights.sign(Kit.at(b, 81, 101, 79, Direction.SOUTH), "YOU LAY THE/PRESSURIZED/TUBE: WASTE TO/EACH MACHINE.");
        // A look at what comes out.
        Works.sample(Kit.at(b, 86, 102, 76, Direction.SOUTH), "mekanism:pellet_polonium", false);
        c.set(72, 102, 76, "allclear:supply_case[facing=south]").put(72, 102, 76, "mekanism:basic_pressurized_tube*8");
    }

    /** One white square on the dark horseshoe, its orange middle where the machine goes. */
    private static void pad(Kit c, int x, int z) {
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++)
            c.set(x + i, 101, z + k, i == 0 && k == 0 ? ORANGE : PLATE);
    }

    // ---------------------------------------------------------------- the hero

    /**
     * The pipe head: a trumpet flower five metres and more across, upright like a sunflower and facing the yard. Three
     * depths: the lit throat at the back (z 83), the shutter and the petals' roots (z 84), the petals' ends (z 85), on a white
     * stem that curves up out of the riser. Its round base covers the riser's lid.
     */
    private static void head(Builder b, Kit c) {
        // The base over the lid: an orange rim and a white middle, low enough to step on.
        for (int x = 77; x <= 81; x++) for (int z = 82; z <= 86; z++)
            c.set(x, 101, z, (x == 77 || x == 81 || z == 86 ? ORANGE_SLAB : SLAB) + "[type=bottom]");
        // The stem: up, back and forward again to the middle of the flower, with one orange collar.
        c.fill(78, 101, 82, 80, 101, 82, WHITE).fill(78, 102, 81, 80, 102, 82, WHITE).fill(78, 103, 80, 80, 103, 81, ORANGE);
        c.fill(78, 104, 80, 80, 104, 81, WHITE).fill(78, 105, 81, 80, 105, 81, WHITE).fill(78, 104, 82, 80, 106, 82, WHITE);
        // Four white petals, three wide and pointed: the root set back (z 84), the outer part forward, so the flower cups.
        for (int[] d : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) for (int r = 2; r <= 4; r++) for (int s = -1; s <= 1; s++) {
            if (r == 4 && s != 0) continue;
            int x = 79 + r * d[0] + s * d[1], y = 105 + r * d[1] + s * d[0];
            if (r < 4) c.set(x, y, 84, WHITE);
            if (r > 2) c.set(x, y, 85, WHITE);
        }
        // Four orange ones between them, set back so the white ones stand out, with no corner so the flower is round.
        for (int i : new int[]{-1, 1}) for (int k : new int[]{-1, 1}) {
            c.set(79 + 2 * i, 105 + 2 * k, 84, ORANGE).set(79 + 3 * i, 105 + 2 * k, 84, ORANGE).set(79 + 2 * i, 105 + 3 * k, 84, ORANGE);
        }
        // The throat, and before it the shutter: open shows the light, shut is a lid of steel.
        for (int x = 78; x <= 80; x++) for (int y = 104; y <= 106; y++) {
            c.set(x, y, 83, GLOW);
            c.set(x, y, 84, AIR).shows(x, y, 84, SHUT, AIR, SHEET);
        }
        // A bud still closed, beside it.
        c.set(86, 101, 84, ROD).set(86, 102, 84, ROD).set(86, 103, 84, ORANGE).set(86, 104, 84, ROD);
        // Pranab's notice, on the post beside the flower.
        Lights.sign(Kit.at(b, 76, 101, 86, Direction.SOUTH), "SUN IN/WASTE UP/NO PICNICS ON/THE PIPE. P.G.");
    }

    private static void lever(Builder b, Kit c) {
        c.fill(74, 100, 84, 75, 100, 84, YELLOW).set(75, 100, 83, YELLOW);
        c.set(75, 101, 83, ORANGE).set(75, 102, 83, "minecraft:lever[face=floor,facing=north]");
        c.works(75, 102, 83, SHUT, How.FLIP).works(75, 101, 83, SHUT, How.FLIP);
        Lights.sign(Kit.at(b, 75, 101, 84, Direction.SOUTH), "PULL THE LEVER/SHUTTER OVER/THE PIPE HEAD");
    }

    // ---------------------------------------------------------------- the north edge

    /** Three banks of dark panels leaning to the south, each in its own white frame. Scenery: they power nothing. */
    private static void panels(Kit c) {
        for (int x0 : new int[]{68, 76, 84}) {
            c.fill(x0, 101, 72, x0 + 6, 101, 72, STEEL).fill(x0, 102, 72, x0 + 6, 102, 72, PANEL);
            c.fill(x0 + 1, 101, 73, x0 + 5, 101, 73, PANEL);
            for (int x : new int[]{x0, x0 + 6}) c.set(x, 101, 73, PLATE).set(x, 102, 72, PLATE).set(x, 103, 72, "minecraft:white_carpet");
            c.set(x0 + 3, 102, 72, PLATE);
        }
    }

    // ---------------------------------------------------------------- the people

    private static void sunbathing(Builder b, Kit c) {
        // A pale mat to keep the feet off the hot steel.
        c.fill(67, 100, 80, 71, 100, 84, PLATE).set(67, 100, 84, LAMP).set(71, 100, 84, LAMP);
        // The lounger: head to the north, feet to the steps' side.
        c.set(69, 101, 80, "minecraft:smooth_quartz_stairs[facing=north,half=bottom]");
        c.set(69, 101, 81, "minecraft:smooth_quartz_slab").set(69, 101, 82, "minecraft:smooth_quartz_slab");
        c.fill(68, 100, 80, 69, 100, 83, ORANGE);
        c.set(70, 101, 84, PLATE);
        Lights.sign(Kit.at(b, 70, 101, 83, Direction.NORTH), "SUN LOUNGER:/THE DECK CHAIRS/BETTER BROTHER/RADEK");
        // His towel.
        c.fill(70, 101, 80, 70, 101, 82, "minecraft:orange_carpet").set(70, 101, 81, "minecraft:white_carpet");
        // The parasol.
        c.set(68, 101, 80, POST).set(68, 102, 80, "minecraft:iron_bars").set(68, 103, 80, "minecraft:iron_bars").set(68, 104, 80, ORANGE);
        for (int[] p : new int[][]{{67, 80}, {69, 80}, {68, 79}, {68, 81}}) c.set(p[0], 104, p[1], "minecraft:orange_wool");
        for (int[] p : new int[][]{{67, 79}, {69, 79}, {67, 81}, {69, 81}}) c.set(p[0], 104, p[1], "minecraft:white_wool");
        // Within reach: a case with the goggles on it, and a cool drink.
        c.set(67, 101, 82, PLATE).set(67, 101, 81, "allclear:supply_case[facing=east]").put(67, 101, 81, "create:goggles", "minecraft:honey_bottle*2", "minecraft:paper*3");
        c.lay(67, 102, 81, "create:goggles", 2);
        Lights.sign(Kit.at(b, 68, 101, 82, Direction.EAST), "JUNS GOGGLES:/FOR THE PIPE,/OR FOR LOOKS");
        c.set(67, 101, 83, "minecraft:potted_dead_bush");
    }

    /** The outline of a wrench, in white, where one lay all summer. */
    private static void tanLine(Builder b, Kit c) {
        String paint = "minecraft:white_concrete";
        for (int[] p : new int[][]{{67, 73}, {67, 74}, {69, 73}, {69, 74}, {67, 75}, {69, 75}, {68, 76}, {68, 77}, {68, 78}}) c.set(p[0], 100, p[1], paint);
        c.set(70, 101, 77, PLATE);
        Lights.note(Kit.at(b, 70, 101, 78, Direction.SOUTH), "LEFT IT THERE/ALL OF JULY/R.");
    }

    private static void sundial(Builder b, Kit c) {
        int x = 89, z = 81;
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) if (i * i + k * k <= 5) {
            boolean rim = i * i + k * k >= 4;
            c.set(x + i, 100, z + k, rim ? "minecraft:chiseled_quartz_block" : "minecraft:smooth_quartz");
        }
        for (int[] p : new int[][]{{0, -2}, {2, 0}, {-2, 0}, {0, 2}}) c.set(x + p[0], 100, z + p[1], ORANGE);
        c.set(x, 101, z, "minecraft:smooth_quartz_stairs[facing=north,half=bottom]");
        for (int i : new int[]{-2, 2}) for (int k : new int[]{-2, 2}) c.set(x + i, 100, z + k, ORANGE);
        // The hand of the shadow, painted at a quarter to something.
        c.set(x + 1, 100, z - 1, "minecraft:black_concrete");
        c.set(89, 101, 84, PLATE);
        Lights.sign(Kit.at(b, 89, 101, 83, Direction.NORTH), "SUNDIAL: IOAN./RIGHT TO THE/HOUR. SORRY RE/THE MINUTES.");
    }

    /** Pranab's seat, his diary on its stand and the glass for the far ones. */
    private static void clouds(Builder b, Kit c) {
        c.set(90, 101, 75, "minecraft:smooth_quartz_stairs[facing=east,half=bottom]");
        c.set(90, 101, 76, "allclear:supply_case[facing=west]").put(90, 101, 76, "minecraft:spyglass", "minecraft:paper*5", "minecraft:feather", "minecraft:ink_sac");
        c.lay(90, 102, 76, "minecraft:spyglass", 1);
        c.set(90, 101, 74, "supplementaries:globe|minecraft:potted_fern");
        ItemStack diary = book("Cloud diary", "Pranab",
                "1. A sheep.\n2. The same sheep.\n3. Gudrun, from the side. I did not tell her.\n\nP.G.");
        diary.set(DataComponents.CUSTOM_NAME, Component.literal("Cloud diary"));
        c.lectern(88, 101, 76, Direction.EAST, diary);
        c.set(88, 101, 74, PLATE);
        Lights.note(Kit.at(b, 88, 101, 75, Direction.SOUTH), "CLOUD DIARY/24 MAY: NONE./VERY GOOD./P.G.");
    }

    private static ItemStack book(String title, String author, String page) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0,
                java.util.List.of(Filterable.passThrough((Component) Component.literal(page))), true));
        return book;
    }
}
