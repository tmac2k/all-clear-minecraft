package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * W9, Accord Workshop: Ioan's quiet room. Its card is in docs/cradle/rooms.md, its finds in story.md.
 *
 * <p>From the door, looking south: the rock wall on the left, turned into the view with the depth scale and the lever; the
 * player's bare ring under the skylight; the strata mural on the right with the desk before it and the core racks beyond.
 * Behind the rock wall's return, the reading nook.
 */
public final class AccordWorkshop {
    public static final CradleSpec SPEC = new CradleSpec().hero(93, 73, 134)
            .clear(82, 70, 129, 88, 73, 135, "the ring, for the player's apparatus")
            .clear(83, 70, 123, 89, 73, 128, "the way from the door to the ring")
            .clear(83, 70, 136, 89, 73, 138, "the way round the ring to the lift")
            .target("rock wall lever", 89, 70, 136).target("desk", 82, 70, 126).target("core racks", 80, 70, 141).target("reading nook", 90, 70, 141).target("your circle", 85, 70, 132)
            .view("desk", 84, 70, 128, 79, 71, 125).view("nook", 89, 70, 140, 93, 71, 143).view("racks", 83, 70, 137, 78, 72, 142).view("rocks", 84, 70, 130, 93, 73, 132)
            .then("W9:cases", (level, at, on, player) -> Bands.light(level, at, on));

    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            RIB = "allclear:hull_plate_orange|minecraft:orange_concrete", TOP = "allclear:hull_plate_slab[type=top]", SHELF = "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=",
            WARM = "allclear:light_strip_warm_white", DARK = "allclear:light_strip_dark", GLOW = "allclear:light_strip_orange",
            PAD = "chipped:knitted_white_wool|minecraft:white_wool", PADB = "chipped:knitted_light_gray_wool|minecraft:light_gray_wool",
            PILE = "supplementaries:book_pile[books=4]|minecraft:candle", PILE2 = "supplementaries:book_pile[books=2]|minecraft:candle", ROW = "supplementaries:book_pile_horizontal[books=3]|minecraft:candle";

    /** The names that come up on the rock wall's posts when the lever is pulled. */
    private static final Set<String> ROCKS = Set.of("GRASS", "DIRT", "STONE", "GRANITE", "DEEPSLATE", "TUFF");

    private AccordWorkshop() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        shell(c);
        floor(c);
        ceiling(c);
        north(b, c);
        rocks(b, c);
        mural(c);
        desk(b, c);
        racks(b, c);
        nook(b, c);
    }

    // ---------------------------------------------------------------- shell

    private static void shell(Kit c) {
        c.fill(77, 69, 122, 95, 79, 145, STEEL).air(78, 70, 123, 94, 78, 144);
        // Padded walls: a dark kick plate, quilted panels in two pale cloths to eye height and above, plate over an orange line.
        for (int x = 78; x <= 94; x++) for (int z = 123; z <= 144; z++) {
            if (x != 78 && x != 94 && z != 123 && z != 144) continue;
            if (z == 144 && x >= 83 && x <= 89) continue;        // the lift's
            boolean post = (x == 78 || x == 94) ? z == 123 || z == 128 || z == 137 || z == 144 : x == 78 || x == 94 || x == 80 || x == 92;
            if (post) { c.fill(x, 70, z, x, 78, z, RIB); continue; }
            c.set(x, 70, z, STEEL);
            for (int y = 71; y <= 74; y++) c.set(x, y, z, y == 71 ? PADB : PAD);
            c.set(x, 75, z, RIB).fill(x, 76, z, x, 78, z, PALE);
        }
    }

    private static void floor(Kit c) {
        for (int x = 78; x <= 94; x++) for (int z = 123; z <= 144; z++) {
            String s = "minecraft:polished_andesite";
            if (x == 78 || x == 94 || z == 123 || z == 144) s = "minecraft:polished_deepslate";
            else if ((x == 83 || x == 89) && z >= 124 && z <= 138) s = RIB;                  // two lines round the ring, door to lift
            if (x >= 82 && x <= 88 && z >= 129 && z <= 135) {                                // the ring: rings of light and dark, one orange
                int r = Math.max(Math.abs(x - 85), Math.abs(z - 132));
                s = r == 3 ? RIB : r > 0 ? "minecraft:smooth_quartz" : "minecraft:chiseled_quartz_block";
            }
            c.set(x, 69, z, s);
        }
        c.set(85, 69, 127, "bits_n_bobs:industrial_grating|minecraft:gray_concrete").set(85, 69, 124, "minecraft:orange_concrete");
        c.set(89, 70, 129, "create:industrial_iron_block|minecraft:gray_concrete");
        sign(c.b, 89, 70, 128, Direction.NORTH, "YOUR CIRCLE/SET YOUR TABLE/HERE");
    }

    private static void ceiling(Kit c) {
        for (int x = 78; x <= 94; x++) for (int z = 123; z <= 144; z++)
            c.set(x, 78, z, x % 4 == 1 ? "allclear:hull_plate_bevel|minecraft:smooth_quartz" : z % 4 == 2 ? "chipped:pegged_white_concrete|minecraft:white_concrete" : PALE);
        // Orange portals with a haunch in each elbow; none over the ring, where the skylight is.
        for (int z : new int[]{125, 141}) {
            c.fill(79, 77, z, 93, 77, z, RIB);
            for (int x : new int[]{79, 93}) c.set(x, 76, z, RIB);
            c.set(80, 76, z, GLOW + "[facing=down,across=true]").set(92, 76, z, GLOW + "[facing=down,across=true]");
        }
        for (int z : new int[]{123, 127, 139, 143}) for (int x : new int[]{80, 84, 88, 92}) c.set(x, 78, z, WARM + "[facing=down,across=true]");
        for (int z : new int[]{130, 134}) c.set(79, 78, z, WARM + "[facing=down,across=true]").set(91, 78, z, WARM + "[facing=down,across=true]");
        // A run of lamps close along the rock wall, its own pool of light.
        for (int z = 129; z <= 137; z += 2) c.set(92, 78, z, WARM + "[facing=down,across=true]");
        for (int x = 90; x <= 92; x += 2) c.set(x, 78, 137, WARM + "[facing=down,across=true]");
        for (int z : new int[]{126, 132, 138}) c.set(82, 78, z, WARM + "[facing=down,across=true]").set(88, 78, z, WARM + "[facing=down,across=true]");
        // The skylight: a deep orange-lipped well over the ring, lit from its top.
        for (int x = 81; x <= 89; x++) for (int z = 128; z <= 136; z++) {
            boolean lip = x == 81 || x == 89 || z == 128 || z == 136;
            if (lip) c.set(x, 77, z, RIB);
            else c.set(x, 78, z, (x == 83 || x == 87) && z % 2 == 0 || x == 85 && z % 2 == 1 ? WARM + "[facing=down,across=true]" : "minecraft:white_concrete");
        }
        for (int x = 82; x <= 88; x++) c.set(x, 78, 132, WARM + "[facing=down,across=true]");
        // A cable tray down each side and a duct over the desk.
        for (int z = 126; z <= 140; z++) if (z != 131 && z != 135) c.set(80, 77, z, "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]");
        for (int z = 129; z <= 135; z += 2) c.set(91, 77, z, "createdeco:industrial_iron_catwalk[bottom=false]|minecraft:iron_trapdoor[half=top]");
        for (int z : new int[]{142, 124}) for (int x : new int[]{82, 90}) c.set(x, 77, z, "minecraft:chain[axis=y]").set(x, 76, z, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- the north wall: door, ports, the small store

    private static void north(Builder b, Kit c) {
        c.air(84, 70, 122, 88, 73, 123);
        Works.portFrame(Kit.at(b, 82, 70, 123, Direction.SOUTH), true, PALE);
        Works.portFrame(Kit.at(b, 90, 70, 123, Direction.SOUTH), false, PALE);
        // The door's portal, over the ports' inner posts.
        c.fill(84, 74, 123, 88, 74, 123, RIB).fill(84, 74, 124, 88, 74, 124, TOP);
        for (int x : new int[]{84, 88}) c.set(x, 73, 123, "allclear:hull_plate_dark_slope[facing=" + (x == 84 ? "west" : "east") + ",half=top]");
        for (int x = 85; x <= 87; x++) c.set(x, 73, 123, GLOW + "[facing=down,across=true]");
        // What comes through the hall ends in the room's own fittings.
        c.set(82, 74, 123, "create:shaft[axis=z]|minecraft:lightning_rod[facing=south]").set(82, 76, 123, "factory_blocks:metalbox|minecraft:gray_concrete");
        c.set(90, 74, 123, "create:copper_casing|minecraft:cut_copper").set(90, 74, 124, "create:copper_valve_handle[facing=south]|minecraft:lever[facing=south]");
        c.set(82, 76, 124, "createdeco:decal_electrical[face=wall,facing=south]|minecraft:stone_button[facing=south]");
        // The small store, beyond the out port: drawers a player can reach.
        Works.drawer(Kit.at(b, 92, 70, 123, Direction.SOUTH).to(0, 0, 1), 2, false, "minecraft:flint*12", "minecraft:paper*9");
        Works.drawer(Kit.at(b, 93, 70, 123, Direction.SOUTH).to(0, 0, 1), 4, false, "minecraft:amethyst_shard*4", "minecraft:raw_copper*6", "minecraft:clay_ball*7", "minecraft:string*3");
        c.set(92, 71, 124, "supplementaries:jar[facing=south]|minecraft:decorated_pot").put(92, 71, 124, "minecraft:gravel*6");
        c.set(93, 71, 124, "minecraft:potted_fern");
        // Two sample cases on the east wall, under Ioan's card.
        sample(c, 93, 126, "minecraft:raw_copper", "Copper, second level");
        sample(c, 93, 127, "minecraft:amethyst_shard", "From the geode");
        sign(b, 93, 72, 126, Direction.WEST, "PLEASE TOUCH/IT HAS WAITED/LONG ENOUGH/I. PRYS");
        c.set(94, 72, 126, PALE);
    }

    private static void sample(Kit c, int x, int z, String item, String name) {
        c.set(x, 70, z, "create:industrial_iron_block|minecraft:gray_concrete").set(x, 71, z, "create:framed_glass|minecraft:glass");
        thing(c, x, 71, z, Direction.UP, item, 0, name);
    }

    // ---------------------------------------------------------------- the hero: the rock wall

    /** The rock that lies at a height, picked the same every time. */
    private static String rock(Kit c, int x, int y, int z) {
        String[] of = switch (y) {
            case 77 -> new String[]{"minecraft:grass_block", "minecraft:grass_block", "minecraft:moss_block"};
            case 76 -> new String[]{"minecraft:dirt", "minecraft:coarse_dirt", "minecraft:rooted_dirt"};
            case 74 -> new String[]{"minecraft:stone", "minecraft:coal_ore", "minecraft:andesite", "minecraft:iron_ore"};
            case 73 -> new String[]{"minecraft:granite", "minecraft:copper_ore", "minecraft:granite", "minecraft:diorite", "minecraft:gold_ore"};
            case 71 -> new String[]{"minecraft:deepslate", "allclear:cradlite_ore|minecraft:deepslate_redstone_ore", "minecraft:deepslate_iron_ore", "minecraft:deepslate", "minecraft:deepslate_gold_ore"};
            default -> new String[]{"minecraft:tuff", "minecraft:blackstone", "minecraft:smooth_basalt"};
        };
        return of[c.roll(x, y, z, 9, of.length)];
    }

    /** One column of the wall: rock behind, glass in front, an orange or a lit rail between the bands. */
    private static void column(Kit c, int x, int z, int bx, int bz, String pane, String way) {
        for (int y = 70; y <= 78; y++) {
            if (y == 72 || y == 75) {
                c.set(bx, y, bz, STEEL);
                if (y == 75 && z >= 137) continue;                         // a lamp or the name beam sits here: no rail to switch
                c.shows(x, y, z, y == 75 ? "W9:band1" : "W9:band2", GLOW + "[facing=" + way + ",across=true]", WARM + "[facing=" + way + ",across=true]");
            } else if (y == 78) {
                c.set(bx, y, bz, STEEL).set(x, y, z, WARM + "[facing=" + way + ",across=true]");
            } else {
                c.set(bx, y, bz, rock(c, bx, y, bz)).set(x, y, z, y == 70 ? "minecraft:air" : pane);     // the lowest rock stands open, to be touched
            }
        }
    }

    private static void rocks(Builder b, Kit c) {
        String east = "minecraft:glass_pane[north=true,south=true]", north = "minecraft:glass_pane[east=true,west=true]";
        for (int z = 129; z <= 138; z++) {
            if (z % 4 == 0 || z == 138) c.fill(93, 70, z, 94, 78, z, RIB);           // posts at 132, 136 and the corner
            else column(c, 93, z, 94, z, east, "west");
        }
        c.fill(93, 70, 128, 94, 78, 128, RIB);
        for (int z : new int[]{132, 136}) c.set(92, 75, z, "createdeco:yellow_industrial_iron_lamp[facing=west,lit=true,inverted=true]|minecraft:ochre_froglight");
        // The return, turned to face the door, with the corner post and the scale's own post.
        column(c, 92, 138, 92, 139, north, "north");
        c.fill(90, 76, 138, 91, 78, 138, RIB);                                    // the way through to the nook, under a lintel
        c.fill(93, 70, 139, 94, 78, 139, RIB);
        c.fill(89, 70, 138, 89, 78, 138, RIB).fill(89, 70, 139, 89, 78, 139, "minecraft:air");
        c.fill(89, 75, 138, 93, 75, 138, RIB);                                    // a solid beam to carry the name
        // Uplights along the foot: the third band.
        for (int z = 129; z <= 137; z++) if (z % 4 != 0) c.shows(92, 69, z, "W9:band3", STEEL, "minecraft:ochre_froglight");
        c.shows(92, 69, 137, "W9:band3", STEEL, "minecraft:ochre_froglight");
        for (int x : new int[]{89, 93}) c.set(x, 75, 137, "createdeco:yellow_industrial_iron_lamp[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight");
        // The name, big, and the depth scale beside the return.
        sign(b, 90, 75, 137, Direction.NORTH, "THE");
        sign(b, 91, 75, 137, Direction.NORTH, "ROCK WALL");
        sign(b, 92, 75, 137, Direction.NORTH, "GRASS DOWN/TO BEDROCK");
        sign(b, 89, 77, 137, Direction.NORTH, "0 M/GRASS");
        sign(b, 89, 76, 137, Direction.NORTH, "3 M/DIRT");
        sign(b, 89, 74, 137, Direction.NORTH, "40 M/STONE");
        sign(b, 89, 73, 137, Direction.NORTH, "90 M GRANITE/220 M DEEPSLATE/300 M TUFF");
        // The back of the return, as the nook sees it: padded like the walls.
        c.set(92, 70, 140, PADB).fill(92, 71, 140, 92, 74, 140, PAD);
        c.set(89, 72, 137, "createdeco:yellow_industrial_iron_lamp[facing=north,lit=true,inverted=true]|minecraft:ochre_froglight");
        c.set(89, 71, 137, "minecraft:lever[face=wall,facing=north]").works(89, 71, 137, "W9:cases", How.FLIP);
        sign(b, 89, 70, 137, Direction.NORTH, "LIGHT THE ROCKS");
        // Names on the posts, black on black until the lever is pulled.
        name(b, 92, 77, 132, "GRASS");
        name(b, 92, 76, 136, "DIRT");
        name(b, 92, 74, 132, "STONE");
        name(b, 92, 73, 136, "GRANITE");
        name(b, 92, 71, 132, "DEEPSLATE");
        name(b, 92, 70, 136, "TUFF");
        // Specimens waiting for a case.
        c.set(92, 70, 128, "minecraft:cobbled_deepslate");
    }

    private static void name(Builder b, int x, int y, int z, String text) {
        Kit p = Kit.at(b, x, y, z, Direction.WEST);
        p.set(0, 0, 0, "farmersdelight:black_canvas_wall_sign[facing=south]|minecraft:dark_oak_wall_sign[facing=south]").write(0, 0, 0, text, DyeColor.BLACK, false);
    }

    private static void sign(Builder b, int x, int y, int z, Direction face, String text) { Lights.sign(Kit.at(b, x, y, z, face), text); }

    // ---------------------------------------------------------------- the strata mural

    private static void mural(Kit c) {
        String[] layer = {"minecraft:gray_concrete", "minecraft:gray_concrete", "minecraft:gray_terracotta", "minecraft:brown_terracotta", "minecraft:terracotta", "minecraft:terracotta",
                "minecraft:white_terracotta", "minecraft:brown_concrete", "minecraft:green_concrete"};
        for (int z = 127; z <= 137; z++) for (int y = 70; y <= 77; y++) c.set(78, y, z, layer[y - 70 + (z - 130 > y - 71 ? 1 : 0)]);      // one fault
        // An orange fault line through it, and the frame.
        for (int i = 0; i < 6; i++) c.set(78, 71 + i, 130 + i, "minecraft:orange_terracotta");
        c.fill(78, 70, 126, 78, 78, 126, RIB).fill(78, 70, 138, 78, 78, 138, RIB).fill(78, 78, 127, 78, 78, 137, RIB);
        c.set(79, 76, 129, GLOW + "[facing=east,across=true]").set(79, 76, 135, GLOW + "[facing=east,across=true]");
        sign(c.b, 79, 73, 126, Direction.EAST, "THE MOUNTAIN/CUT THROUGH");
        // Two specimen ledges pinned to it, each at the depth its stone came from.
        for (int z = 130; z <= 132; z++) c.set(79, 73, z, SHELF + "east]");
        for (int z = 134; z <= 136; z++) c.set(79, 75, z, SHELF + "east]");
        c.set(79, 74, 130, "minecraft:potted_azalea_bush").set(79, 74, 132, "minecraft:small_amethyst_bud[facing=up]").set(79, 76, 134, "supplementaries:jar|minecraft:decorated_pot").set(79, 76, 136, "minecraft:potted_cactus");
        // A low ledge of pebbles along its foot.
        for (int z = 130; z <= 136; z++) c.set(79, 70, z, "createdeco:industrial_iron_trapdoor[half=top,open=false,facing=east]|minecraft:iron_trapdoor[half=top]");
        c.set(79, 71, 130, "minecraft:stone_button[face=floor,facing=east]").set(79, 71, 132, "minecraft:potted_dead_bush").set(79, 71, 134, "minecraft:polished_blackstone_button[face=floor,facing=south]").set(79, 71, 136, "minecraft:pointed_dripstone[vertical_direction=up]");
        c.lay(79, 71, 131, "minecraft:flint", 1).lay(79, 71, 135, "minecraft:raw_iron", 3);
    }

    // ---------------------------------------------------------------- the geologist's desk

    private static void desk(Builder b, Kit c) {
        // Bethan's shelves behind him: steel, open, full of books.
        for (int z = 124; z <= 125; z++) {
            c.air(78, 70, z, 78, 73, z).fill(77, 70, z, 77, 73, z, STEEL);
            c.set(78, 70, z, "chipped:metal_barrel[facing=east]|minecraft:barrel[facing=east]").set(78, 72, z, SHELF + "east]");
        }
        c.put(78, 70, 124, "minecraft:paper*11", "minecraft:feather*2").put(78, 70, 125, "minecraft:book*3", "minecraft:ink_sac*2");
        c.set(78, 71, 124, PILE).set(78, 71, 125, ROW).set(78, 73, 124, ROW).set(78, 73, 125, PILE2);
        c.fill(79, 70, 123, 80, 70, 123, "chipped:metal_barrel[facing=south]|minecraft:barrel[facing=south]").set(79, 71, 123, PILE2).set(80, 71, 123, "supplementaries:globe|minecraft:flower_pot");
        c.fill(79, 72, 123, 80, 72, 123, SHELF + "south]").set(79, 73, 123, PILE).set(80, 73, 123, "minecraft:potted_azure_bluet");
        // A leaf between the pages.
        thing(c, 79, 71, 123, Direction.UP, "minecraft:fern", 3, "A pressed leaf, in a book");
        // The mat, the desk, its chair, its lamp.
        for (int x = 79; x <= 82; x++) for (int z = 124; z <= 128; z++) c.set(x, 70, z, x == 79 || x == 82 || z == 124 || z == 128 ? "minecraft:brown_carpet" : "minecraft:orange_carpet");
        c.fill(80, 70, 126, 81, 70, 126, TOP).set(79, 70, 126, "create:industrial_iron_block|minecraft:gray_concrete");
        c.set(79, 71, 126, "supplementaries:candle_holder_orange[candles=3,face=floor,lit=true]|minecraft:orange_candle[candles=3,lit=true]");
        c.set(80, 70, 125, "bits_n_bobs:brown_chair[facing=south]|allclear:hull_plate_dark_slab");
        ItemStack letter = new ItemStack(Items.WRITTEN_BOOK);
        letter.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(net.minecraft.server.network.Filterable.passThrough("Dear Cadi"), "I. Prys", 0,
                List.of(net.minecraft.server.network.Filterable.passThrough(Component.literal("Dear Cadi, the rock by the lake looks like your uncle. Mot is well and has eaten a glove. I have been asked when I am coming, and I have written that part four times. I"))), true));
        c.lectern(80, 71, 126, Direction.NORTH, letter);
        thing(c, 81, 71, 126, Direction.UP, "minecraft:spyglass", 1, "A hand lens on a brown cord");
        // The basket, with four drafts in it.
        c.set(81, 70, 125, "supplementaries:sack|minecraft:brown_wool").put(81, 70, 125, "minecraft:paper", "minecraft:paper", "minecraft:paper", "minecraft:paper");
        thing(c, 81, 71, 125, Direction.UP, "minecraft:paper", 1, "Draft: '... four times. I'");
        sign(b, 79, 72, 127, Direction.EAST, "I. PRYS/GEOLOGY");
        c.set(78, 72, 127, PADB);
        // Cadi's rock.
        c.set(79, 70, 128, "supplementaries:pedestal|minecraft:quartz_pillar").set(79, 71, 128, "create:framed_glass|minecraft:glass");
        thing(c, 79, 71, 128, Direction.UP, "minecraft:potato", 1, "NOT A ROCK");
        sign(b, 80, 70, 128, Direction.EAST, "NOT A ROCK");
        c.set(79, 70, 127, "create:industrial_iron_block|minecraft:gray_concrete").set(79, 71, 127, "minecraft:potted_oxeye_daisy");
    }

    // ---------------------------------------------------------------- the core racks

    private static void racks(Builder b, Kit c) {
        String[] core = {"minecraft:polished_basalt[axis=z]", "minecraft:quartz_pillar[axis=z]", "minecraft:deepslate[axis=z]", "minecraft:bone_block[axis=z]", "minecraft:basalt[axis=z]", "create:granite_pillar[axis=z]|minecraft:polished_granite"};
        for (int z = 139; z <= 143; z++) {
            for (int y : new int[]{70, 72, 74}) c.set(78, y, z, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars").set(79, y, z, SHELF + "east]");
            for (int y : new int[]{71, 73, 75}) {
                c.set(78, y, z, core[c.roll(78, y, z, 3, core.length)]);
                if (c.roll(79, y, z, 5, 3) != 0) c.set(79, y, z, core[c.roll(78, y, z, 3, core.length)]);
            }
        }
        for (int z : new int[]{138, 144}) c.fill(79, 70, z, 79, 75, z, "createdeco:industrial_iron_support|minecraft:iron_bars");
        c.fill(78, 76, 139, 78, 76, 143, STEEL).fill(79, 76, 139, 79, 76, 143, TOP);
        for (int z = 140; z <= 142; z += 2) c.set(79, 75, z, GLOW + "[facing=east,across=true]");
        sign(b, 80, 72, 138, Direction.EAST, "CORE SAMPLES/TOP OF HOLE/AT THE LEFT");
        c.set(79, 72, 138, STEEL);
        // Drawers of chips under the far end, and the splitting table.
        for (int x = 80; x <= 81; x++) Works.drawer(Kit.at(b, x, 70, 144, Direction.NORTH), 2, false, "minecraft:flint*" + (x - 76), "minecraft:clay_ball*3");
        c.set(80, 71, 144, "minecraft:stonecutter[facing=north]").set(81, 71, 144, "minecraft:potted_brown_mushroom");
        c.set(80, 73, 144, SHELF + "north]").set(81, 73, 144, SHELF + "north]").set(80, 74, 144, "supplementaries:jar|minecraft:decorated_pot").set(81, 74, 144, "minecraft:decorated_pot");
        c.put(80, 74, 144, "minecraft:red_sand*5");
    }

    // ---------------------------------------------------------------- the reading nook

    private static void nook(Builder b, Kit c) {
        for (int x = 90; x <= 93; x++) for (int z = 140; z <= 143; z++) c.set(x, 70, z, x == 90 || x == 93 || z == 140 || z == 143 ? "minecraft:white_carpet" : "minecraft:red_carpet");
        c.set(91, 70, 143, "bits_n_bobs:orange_chair[facing=north,left_arm=true,right_arm=true]|allclear:hull_plate_dark_slab");
        c.set(93, 70, 141, "bits_n_bobs:brown_chair[facing=west,left_arm=true,right_arm=true]|allclear:hull_plate_dark_slab");
        c.set(93, 70, 143, TOP).set(93, 71, 143, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        // A low lamp over the two seats.
        c.fill(92, 75, 142, 92, 77, 142, "minecraft:chain[axis=y]").set(92, 74, 142, "minecraft:lantern[hanging=true]");
        // The shelf along the east wall.
        c.fill(94, 72, 140, 94, 72, 143, PALE);
        c.fill(93, 72, 140, 93, 72, 143, SHELF + "west]");
        c.set(93, 73, 140, ROW).set(93, 73, 141, "minecraft:potted_fern").set(93, 73, 142, PILE).set(93, 73, 143, "supplementaries:jar|minecraft:decorated_pot").put(93, 73, 143, "minecraft:cookie*4");
        c.set(93, 70, 140, "chipped:metal_barrel[facing=west]|minecraft:barrel[facing=west]").put(93, 70, 140, "minecraft:book*2", "minecraft:string").set(93, 71, 140, PILE2);
        // Mot's cushion, and the hook with no lead.
        c.set(92, 70, 143, "chipped:knitted_brown_wool|minecraft:brown_wool").set(92, 71, 143, "minecraft:brown_carpet");
        thing(c, 92, 71, 143, Direction.UP, "minecraft:bone", 1, "Mot's cushion");
        c.set(90, 72, 143, "minecraft:tripwire_hook[facing=north]").set(91, 73, 143, "supplementaries:sconce_wall[facing=north,lit=true]|minecraft:wall_torch[facing=north]");
        sign(b, 92, 72, 143, Direction.NORTH, "MOT");
        c.fill(90, 73, 143, 90, 73, 143, SHELF + "north]").set(90, 74, 143, PILE);
    }

    // ---------------------------------------------------------------- things

    /** Something lying there with a name to be read when looked at. */
    private static void thing(Kit p, int x, int y, int z, Direction side, String item, int spin, String name) {
        BlockPos s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), side);
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }

    /** One pull lights the cases band by band, top first, and brings up the rocks' names on the posts. */
    private static final class Bands {
        private record Step(ServerLevel level, BlockPos at, long when, String id, boolean on) {}

        private static final List<Step> TODO = new ArrayList<>();
        private static boolean listening;

        static void light(ServerLevel level, BlockPos at, boolean on) {
            if (!listening) NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick());
            listening = true;
            TODO.removeIf(s -> s.at.equals(at) && s.level == level);
            long t = level.getGameTime();
            for (int i = 0; i < 3; i++) TODO.add(new Step(level, at.immutable(), t + i * 10, "W9:band" + (i + 1), on));
            names(level, at, on);
        }

        /** The signs round the lever that carry a rock's name: found by what they say, so a turned site works too. */
        private static void names(ServerLevel level, BlockPos at, boolean on) {
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, -2, -8), at.offset(8, 7, 8))) {
                if (!(level.getBlockEntity(p) instanceof SignBlockEntity sign)) continue;
                var text = sign.getText(true);
                if (!ROCKS.contains(text.getMessage(1, false).getString())) continue;
                sign.setText(text.setColor(on ? DyeColor.ORANGE : DyeColor.BLACK).setHasGlowingText(on), true);
                sign.setChanged();
                level.sendBlockUpdated(p, sign.getBlockState(), sign.getBlockState(), 2);
            }
        }

        private static void tick() {
            if (TODO.isEmpty()) return;
            var due = TODO.stream().filter(s -> s.level.getGameTime() >= s.when).toList();
            TODO.removeAll(due);
            for (Step s : due) CradleControls.turn(s.level, s.id, s.on, s.at, null);
        }
    }
}
