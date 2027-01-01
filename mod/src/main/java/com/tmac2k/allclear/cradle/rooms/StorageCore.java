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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Rotation;

/**
 * W11, Storage Core. Its card is in docs/cradle/rooms.md. A drum with three vaults stands in the middle; drawer walls on three
 * floors stand west, south and east, with two galleries before them. Things come in from the east port and ride into the vaults;
 * a second belt takes what its funnel's filter names back out to the west port. All turned from under the floor.
 */
public final class StorageCore {
    private static final String DARK = "allclear:hull_plate_dark", PALE = "allclear:hull_plate", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", LIP = "allclear:hull_plate_orange", RAIL = "createdeco:copper_catwalk_railing",
            GIRDER = "create:metal_girder[axis=y]", LIFT = "W11:lift";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(136, 76, 130)
            .clear(132, 70, 123, 140, 72, 129, "the way in, and room to see the tower from")
            .target("west gallery", 126, 75, 130).target("east gallery", 146, 75, 130).target("top west", 126, 80, 130).target("top east", 146, 80, 130)
            .target("drives", 141, 75, 142).target("hammock", 130, 80, 142).target("returns", 144, 70, 140).target("low drawer", 127, 70, 125)
            .allow("functionalstorage:framed_1", "functionalstorage:framed_2", "functionalstorage:framed_4", "create:belt", DARK)
            .whole("W11_line", new Box(123, 67, 122, 149, 83, 140), StorageCore::line)
            .view("cadi", 129, 70, 128, 125, 70, 125).view("returns", 140, 70, 139, 145, 71, 142).view("drives", 133, 75, 139, 143, 76, 143)
            .view("gallery", 146, 80, 141, 132, 76, 130);

    private StorageCore() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, 123, 69, 122, 149, 85, 145, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = lab(b);
        floor(h);
        north(b, r, h);
        drawerWalls(b, h);
        ceiling(h);
        galleries(h);
        tower(h);
        goodsLift(b, h);
        drives(h);
        returns(h);
        cadi(h);
        finds(h);
        life(b);
    }

    private static Kit lab(Builder b) { return Kit.at(b, 0, 0, 0, Direction.SOUTH); }

    private static void floor(Kit h) {
        h.fill(124, 69, 123, 148, 69, 144, "minecraft:smooth_stone");
        // Edge under the galleries, dark; the way in, worn; an orange line round the tower.
        h.fill(124, 69, 123, 127, 69, 144, "minecraft:polished_andesite").fill(145, 69, 123, 148, 69, 144, "minecraft:polished_andesite")
                .fill(128, 69, 141, 144, 69, 144, "minecraft:polished_andesite");
        h.fill(134, 69, 123, 138, 69, 129, IRON);
        for (int z = 123; z <= 129; z++) for (int x = 134; x <= 138; x++) if (h.roll(x, 69, z, 3, 5) == 0) h.set(x, 69, z, "minecraft:andesite");
        h.fill(131, 69, 128, 141, 69, 128, ORANGE).fill(131, 69, 138, 141, 69, 138, ORANGE).fill(131, 69, 128, 131, 69, 138, ORANGE).fill(141, 69, 128, 141, 69, 138, ORANGE);
        h.fill(133, 69, 123, 133, 69, 127, ORANGE).fill(139, 69, 123, 139, 69, 127, ORANGE);
    }

    // ---------------------------------------------------------------- walls

    private static void north(Builder b, Box r, Kit h) {
        Kit n = Shells.wallOf(b, r, Direction.NORTH);
        n.fill(0, 0, -1, 24, 14, -1, DARK).fill(0, 0, 0, 24, 14, 0, PALE).fill(0, 0, 0, 24, 0, 0, DARK);
        Shells.wall(n.to(0, 4, 0), 25, 11, Style.WORKS, Bay.PANEL, Bay.PIPES, Bay.BAFFLE, Bay.FAN, Bay.CABLES);
        Shells.bay(n.to(1, 0, 0), 4, 4, Style.WORKS, Bay.SHELVES);
        Shells.bay(n.to(19, 0, 0), 5, 4, Style.WORKS, Bay.LOCKERS);
        Shells.door(n.to(8, 0, 0), 9, 4, 5, Style.WORKS, "minecraft:orange_concrete", "STORAGE CORE");
        h.air(132, 70, 122, 140, 73, 122);
        h.set(136, 75, 123, DARK);
        Works.portFrame(n.to(17, 0, 0), true, DARK);
        Works.portFrame(n.to(6, 0, 0), false, DARK);
        h.set(141, 70, 125, "create:industrial_iron_block").set(141, 71, 125, "create:depot");
    }

    private static final String[] STOCK = {"minecraft:cobblestone*64", "minecraft:clay_ball*48", "minecraft:string*24", "minecraft:iron_nugget*32", "minecraft:sand*40",
            "minecraft:gravel*12", "minecraft:flint*9", "minecraft:coal*20", "minecraft:bone_meal*56", "minecraft:paper*5"};

    /** One column of the drawer walls: three drawers, a light over them. The hand is on the wall's lining, on the floor it stands on. */
    private static void column(Kit p, int x, int z, int floor) {
        for (int v = 0; v < 3; v++) {
            int k = p.roll(0, v, 0, 7, 10);
            int kinds = k < 5 ? 4 : k < 8 ? 2 : 1;
            // About every other one holds something, a different thing in each of its parts.
            String[] in = new String[p.roll(0, v, 0, 9, 2) == 0 ? kinds : 0];
            int first = p.roll(0, v, 0, 8, STOCK.length);
            for (int i = 0; i < in.length; i++) in[i] = STOCK[(first + i * 3) % STOCK.length];
            Works.drawer(p.to(0, v, 0), kinds, false, in);
        }
        Lights.lamp(p.to(0, 3, 0), Lamp.STRIP, 0);
    }

    private static void post(Kit p, int shelf) {
        p.fill(0, 0, 0, 0, 3, 0, DARK).set(0, 3, 0, ORANGE);
        if (shelf > 0) Lights.sign(p.to(0, 2, 1), "SHELF " + shelf);
    }

    private static void drawerWalls(Builder b, Kit h) {
        int shelf = 1;
        for (int floor = 0; floor < 3; floor++) {
            int y = 70 + 5 * floor;
            for (int side = 0; side < 2; side++) {
                int x = side == 0 ? 124 : 148;
                Direction face = side == 0 ? Direction.EAST : Direction.WEST;
                for (int z = 123; z <= 144; z++) {
                    Kit p = Kit.at(b, x, y, z, face);
                    if ((z - 123) % 4 == 0 || z == 144) post(p, z > 123 && z < 143 ? shelf++ : 0);
                    else column(p, x, z, floor);
                    h.set(x, y + 4, z, floor == 2 ? PALE : ORANGE);
                }
            }
            for (int x = 125; x <= 147; x++) {
                if (x >= 134 && x <= 138) continue;
                Kit p = Kit.at(b, x, y, 144, Direction.NORTH);
                h.set(x, y + 4, 144, floor == 2 ? PALE : ORANGE);
                if (floor == 1 && x >= 139) continue;                      // the drive wall
                if (x == 128 || x == 133 || x == 139 || x == 143) post(p, 0);
                else column(p, x, 144, floor);
            }
        }
    }

    private static void ceiling(Kit h) {
        h.fill(124, 85, 123, 148, 85, 144, PALE);
        h.fill(134, 85, 131, 138, 85, 135, "minecraft:ochre_froglight");
        for (int z : new int[]{127, 133, 139}) {
            h.fill(124, 84, z, 148, 84, z, ORANGE).fill(124, 83, z, 125, 83, z, ORANGE).fill(147, 83, z, 148, 83, z, ORANGE);
            Lights.lamp(h.to(126, 83, z), Lamp.CEILING, 0);
            Lights.lamp(h.to(146, 83, z), Lamp.CEILING, 0);
        }
        for (int x : new int[]{129, 143}) h.fill(x, 84, 123, x, 84, 144, DARK);
        for (int z : new int[]{124, 130, 136, 142}) for (int x : new int[]{126, 132, 136, 140, 146}) {
            if (x == 136 && z > 128 && z < 138) continue;
            h.set(x, 84, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
        }
        // The ring of light over the tower.
        for (int x = 133; x <= 139; x++) for (int z = 130; z <= 136; z++) {
            boolean ex = x == 133 || x == 139, ez = z == 130 || z == 136;
            if ((ex || ez) && !(ex && ez)) h.set(x, 84, z, (x + z) % 2 == 0 ? "minecraft:ochre_froglight" : ORANGE);
        }
    }

    // ---------------------------------------------------------------- galleries

    private static void deck(Kit h, int x0, int z0, int x1, int z1, int y) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++)
            h.set(x, y, z, (x + z) % 5 == 0 ? IRON : "createdeco:industrial_iron_sheet_metal|minecraft:gray_concrete");
    }

    private static void rail(Kit h, int x, int y, int z, String side) {
        h.set(x, y, z, RAIL + "[" + side + "=true]");
    }

    private static void galleries(Kit h) {
        for (int y : new int[]{74, 79}) {
            deck(h, 125, 125, 127, 143, y);
            deck(h, 145, 125, 147, 143, y);
            deck(h, 128, 141, 133, 143, y);
            deck(h, 139, 141, 144, 143, y);
            deck(h, 133, 138, 139, 139, y);
            deck(h, 133, 140, 133, 140, y);
            deck(h, 139, 140, 139, 140, y);
            // Orange edge beams, and lamps under them.
            h.fill(127, y, 125, 127, y, 143, ORANGE).fill(145, y, 125, 145, y, 143, ORANGE).fill(128, y, 141, 132, y, 141, ORANGE).fill(140, y, 141, 144, y, 141, ORANGE).fill(133, y, 138, 139, y, 138, ORANGE);
            for (int z = 125; z <= 141; z += 5) for (int x : new int[]{126, 146}) h.set(x, y - 1, z, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
            for (int x : new int[]{130, 142}) h.set(x, y - 1, 142, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
        }
        // The landings of the stairs.
        for (int x : new int[]{128, 129, 143, 144}) for (int z = 134; z <= 140; z++) h.set(x, 74, z, IRON);
        for (int y : new int[]{75, 80}) {
            for (int z = 125; z <= 141; z++) {
                if (y == 75 && (z == 133 || z == 134 || z == 139) || y == 80 && z == 134) continue;
                rail(h, 127, y, z, "east");
                rail(h, 145, y, z, "west");
            }
            for (int x = 128; x <= 132; x++) if (y == 80 || x >= 130) rail(h, x, y, 141, "north");
            for (int x = 140; x <= 144; x++) if (y == 80 || x <= 142) rail(h, x, y, 141, "north");
            for (int x = 133; x <= 139; x++) rail(h, x, y, 138, "north");
        }
        // Two stairs a side: off the floor going south, then off the landing going back north.
        for (int x : new int[]{128, 129, 143, 144}) {
            for (int i = 0; i < 5; i++) {
                if (i > 0) h.fill(x, 70, 129 + i, x, 69 + i, 129 + i, "minecraft:iron_bars").set(x, 69 + i, 129 + i, DARK);
                h.set(x, 70 + i, 129 + i, "allclear:hull_plate_dark_stairs[facing=south,half=bottom]");
                // The flight on up takes only the lane by the tower; the other runs straight through to its foot.
                if (x == 128 || x == 144) continue;
                if (i > 0) h.fill(x, 75, 138 - i, x, 74 + i, 138 - i, "minecraft:iron_bars").set(x, 74 + i, 138 - i, DARK);
                if (i == 4) h.air(x, 75, 134, x, 76, 134);
                h.set(x, 75 + i, 138 - i, "allclear:hull_plate_dark_stairs[facing=north,half=bottom]");
            }
        }
        for (int x : new int[]{128, 144}) h.set(x, 79, 134, IRON).set(x, 80, 134, RAIL + "[north=true,south=true]");
        for (int x : new int[]{129, 143}) rail(h, x, 80, 134, "north");
        // One ladder, up the face of the lift shaft.
        h.fill(134, 70, 139, 134, 80, 139, "createdeco:industrial_iron_ladder[facing=north]|minecraft:ladder[facing=north]");
        // Posts under the gallery corners.
        for (int y : new int[]{70, 71, 72, 73, 75, 76, 77, 78}) for (int[] p : new int[][]{{127, 129}, {127, 142}, {145, 130}, {145, 142}, {133, 138}, {139, 138}})
            h.set(p[0], y, p[1], GIRDER);
    }

    // ---------------------------------------------------------------- the tower

    private static void tower(Kit h) {
        h.fill(134, 70, 131, 138, 70, 135, IRON);
        for (int x = 133; x <= 139; x++) for (int z = 130; z <= 136; z++) {
            boolean ex = x == 133 || x == 139, ez = z == 130 || z == 136;
            boolean cut = ex && ez, shoulder = (x == 134 || x == 138) && (z == 131 || z == 135);
            if (cut || !(ex || ez || shoulder)) continue;
            int along = ez ? x - 136 : z - 133;
            for (int y = 70; y <= 79; y++) {
                boolean ring = y == 73 || y == 76 || y == 79;
                String block = ring ? ORANGE : y == 70 ? IRON : along == 0 && !shoulder ? "createdeco:industrial_iron_sheet_metal|minecraft:gray_concrete" : DARK;
                if (ring && along == 0 && !shoulder) block = "minecraft:ochre_froglight";
                if (!ring && y != 70 && Math.abs(along) == 1 && !shoulder) block = "minecraft:air";
                h.set(x, y, z, block);
            }
        }
        // The lips of the rings stand out of the drum.
        for (int y : new int[]{73, 76, 79}) {
            for (int x = 134; x <= 138; x++) h.set(x, y, 129, LIP).set(x, y, 137, LIP);
            for (int z = 131; z <= 135; z++) h.set(132, y, z, LIP).set(140, y, z, LIP);
        }
        // The rings closed at the corners, and light behind the front slots so the vaults show.
        for (int y : new int[]{73, 76, 79}) for (int cx : new int[]{133, 139}) h.set(cx, y, 130, LIP).set(cx, y, 136, LIP);
        for (int y : new int[]{70, 73, 76, 79}) for (int sx : new int[]{135, 137}) h.set(sx, y, 131, "minecraft:ochre_froglight");
        // The tower's name, and a lamp each side of it.
        Lights.sign(Kit.at(h.b, 136, 72, 128, Direction.NORTH), "VAULT/EVERYTHING FROM/THE TRUNK/LANDS HERE");
        h.set(135, 72, 129, "minecraft:ochre_froglight").set(137, 72, 129, "minecraft:ochre_froglight");
        // The cap, stepped, and the fourth ring.
        for (int x = 133; x <= 139; x++) for (int z = 130; z <= 136; z++) if (!((x == 133 || x == 139) && (z == 130 || z == 136))) h.set(x, 80, z, DARK);
        h.fill(134, 81, 131, 138, 81, 135, DARK);
        h.fill(134, 82, 131, 138, 82, 135, ORANGE).fill(135, 82, 132, 137, 82, 134, IRON);
        for (int[] p : new int[][]{{136, 131}, {136, 135}, {134, 133}, {138, 133}}) h.set(p[0], 82, p[1], "minecraft:ochre_froglight");
        h.fill(135, 83, 132, 137, 83, 134, "allclear:hull_plate_dark_slab[type=bottom]");
        // The buttress on the front, as in the picture.
        h.fill(136, 70, 129, 136, 72, 129, IRON).set(136, 71, 129, "minecraft:ochre_froglight");
        // The arches the belts go through, and the feet beside them.
        h.air(139, 70, 133, 139, 72, 133).air(133, 70, 133, 133, 72, 133);
        for (int x : new int[]{133, 139}) {
            h.fill(x, 70, 132, x, 72, 132, ORANGE).fill(x, 70, 134, x, 72, 134, ORANGE).set(x, 73, 133, ORANGE);
        }
    }

    // ---------------------------------------------------------------- the goods lift, the click

    private static void goodsLift(Builder b, Kit h) {
        for (int z : new int[]{124, 126}) h.fill(144, 70, z, 144, 84, z, GIRDER);
        for (int y : new int[]{73, 78, 83}) h.set(144, y, 124, IRON);
        h.fill(144, 84, 125, 144, 84, 125, "create:rope_pulley[axis=x]|minecraft:piston");
        h.set(144, 70, 125, "minecraft:iron_trapdoor[half=top]");
        h.shows(144, 71, 125, LIFT, "create:cardboard_block|minecraft:brown_wool", "minecraft:air");
        h.shows(144, 75, 125, LIFT, "minecraft:air", "minecraft:iron_trapdoor[half=top]");
        h.shows(144, 76, 125, LIFT, "minecraft:air", "create:cardboard_block|minecraft:brown_wool");
        String lit = "createdeco:yellow_industrial_iron_lamp[facing=west,lit=true,inverted=true]", out = "createdeco:yellow_industrial_iron_lamp[facing=west,lit=false,inverted=false]";
        h.shows(143, 73, 124, LIFT, lit, out).shows(143, 78, 124, LIFT, out, lit).shows(143, 83, 124, LIFT, out, lit);
        h.set(143, 73, 124, lit).set(143, 78, 124, out).set(143, 83, 124, out);
        Works.lever(Kit.at(b, 144, 70, 127, Direction.WEST), LIFT, "", false, How.FLIP);
        h.set(144, 70, 127, IRON);
    }

    // ---------------------------------------------------------------- the drive wall and the returns counter

    private static void drives(Kit h) {
        for (int x = 139; x <= 147; x++) {
            for (int y = 75; y <= 77; y++)
                h.set(x, y, 144, x % 3 == 0 ? GIRDER : "minecraft:iron_trapdoor[facing=north,open=true,half=bottom]");
            h.set(x, 78, 144, "create:metal_girder[axis=x,x=true]");
        }
        for (int x = 139; x <= 146; x++) for (int z = 142; z <= 143; z++) {
            boolean side = x == 139 || x == 146;
            h.set(x, 74, z, side ? "minecraft:orange_concrete" : z == 142 ? "minecraft:white_concrete" : IRON);
        }
        h.set(142, 76, 143, "farmersdelight:black_canvas_wall_sign[facing=north]").write(142, 76, 143, "DRIVES/GO HERE", net.minecraft.world.item.DyeColor.ORANGE, true);
        h.set(142, 76, 144, DARK).set(144, 75, 144, DARK).set(144, 75, 143, "createaddition:connector[facing=south]").set(140, 75, 143, "factory_blocks:metalbox");
    }

    private static void returns(Kit h) {
        h.fill(143, 70, 141, 146, 70, 141, "allclear:hull_plate_dark_slab[type=top]");
        h.set(147, 70, 141, IRON).set(147, 71, 141, "supplementaries:jar[facing=west]|minecraft:decorated_pot").put(147, 71, 141, "minecraft:stone_button*5", "minecraft:crimson_button*4", "minecraft:warped_button*3", "minecraft:bamboo_button*3", "minecraft:polished_blackstone_button*6");
        h.set(143, 71, 141, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.lay(144, 71, 141, "minecraft:paper", 1);                       // the library card
        h.lay(145, 71, 141, "minecraft:ink_sac", 0);
        h.set(146, 71, 141, "minecraft:polished_blackstone_button[face=floor]");   // the stamp
        h.set(144, 70, 143, "create:orange_seat").set(146, 70, 142, "chipped:metal_barrel[facing=up]");
        // The gloves, all lefts.
        Works.drawer(h.turned(Rotation.CLOCKWISE_180).to(-142, 70, -143), 1, false, "aether:leather_gloves");
    }

    // ---------------------------------------------------------------- the low drawer

    private static void cadi(Kit h) {
        Kit p = Kit.at(h.b, 125, 70, 126, Direction.EAST);
        Works.drawer(p, 1, false);
        Works.drawer(p.to(1, 0, 0), 1, false);
        h.lay(125, 71, 126, "minecraft:painting", 0).lay(125, 71, 125, "minecraft:filled_map", 1);
        h.set(124, 72, 126, DARK);
        Lights.sign(p.to(0, 2, 0), "CADI'S DRAWER/KEEP OUT/EXEPT DAD");
        h.set(126, 70, 124, "minecraft:lectern[facing=east,has_book=true]");
        h.lectern(126, 70, 124, Direction.EAST, Builder.book("For Dad", "Cadi", "This is us. The orange one is the mountain. I left you Mam's good photo. Bring it when you come. Cadi"));
    }

    private static void finds(Kit h) {
        // The drawer everyone gave up fixing: it holds screws.
        Works.drawer(Kit.at(h.b, 124, 71, 138, Direction.EAST), 1, false, "minecraft:iron_nugget*40");
        h.set(125, 71, 138, "farmersdelight:canvas_wall_sign[facing=east]").write(125, 71, 138, "§mSCREWS/§mNOT SCREWS/STRING", net.minecraft.world.item.DyeColor.BLACK, false);
        // The hammock on the top floor.
        for (int x : new int[]{128, 133}) h.fill(x, 80, 143, x, 81, 143, DARK);
        h.set(129, 80, 143, "comforts:rope_and_nail[facing=east,waterlogged=false]").set(132, 80, 143, "comforts:rope_and_nail[facing=west,waterlogged=false]");
        h.set(130, 80, 143, "comforts:hammock_orange[facing=east,part=foot]").set(131, 80, 143, "comforts:hammock_orange[facing=east,part=head]");
        h.lay(129, 80, 142, "minecraft:string", 2);
    }

    private static void life(Builder b) {
        Kit h = lab(b);
        Props.draw("pallet", Kit.at(b, 132, 70, 143, Direction.NORTH), 1);
        Props.draw("crate-stack", Kit.at(b, 141, 70, 143, Direction.NORTH), 0);
        Props.draw("tool-cart", Kit.at(b, 125, 70, 131, Direction.EAST), 1);
        Props.draw("notices", Kit.at(b, 147, 70, 134, Direction.WEST), 2);
        Props.draw("hard-hats", Kit.at(b, 125, 80, 129, Direction.EAST), 0);
        // Label boxes and what was left on the galleries.
        h.set(126, 75, 124, "chipped:metal_barrel[facing=up]").set(126, 76, 124, "supplementaries:book_pile_horizontal[books=3,facing=east]");
        h.set(147, 75, 124, "supplementaries:sack").set(147, 75, 125, "create:cardboard_block").set(147, 80, 142, "supplementaries:globe|minecraft:lantern");
        h.set(125, 80, 142, "create:bound_cardboard_block[axis=x]").set(131, 70, 136, "create:cardboard_block").set(131, 70, 137, "supplementaries:sack");
        Props.draw("sweeping", Kit.at(b, 147, 70, 139, Direction.WEST), 1);
        h.set(127, 70, 134, "chipped:metal_barrel[facing=up]").set(126, 70, 136, "create:cardboard_block").set(126, 71, 136, "supplementaries:book_pile_horizontal[books=2,facing=east]").set(126, 70, 137, "create:bound_cardboard_block[axis=z]");
        // Waiting to be filed, on the floor by the east wall.
        h.set(143, 70, 136, "create:cardboard_block").set(143, 71, 136, "create:cardboard_block").set(143, 70, 137, "chipped:metal_barrel[facing=up]").set(142, 70, 136, "supplementaries:sack");
        h.set(140, 70, 139, "create:bound_cardboard_block[axis=z]").set(126, 70, 141, "farmersdelight:wooden_basket[facing=up]|minecraft:composter");
    }

    // ---------------------------------------------------------------- the belts and what turns them

    private static void belt(Kit h, int x, int y, int z, String way, int n, int pulley) {
        int dx = way.equals("east") ? 1 : way.equals("west") ? -1 : 0, dz = way.equals("south") ? 1 : way.equals("north") ? -1 : 0;
        for (int i = 0; i < n; i++)
            h.set(x + dx * i, y, z + dz * i, "create:belt[facing=" + way + ",slope=horizontal,casing=false,part=" + (i == 0 ? "start" : i == n - 1 ? "end" : i == pulley ? "pulley" : "middle") + "]");
    }

    /** A drive up from the shafts under the floor to a belt's pulley. */
    private static void chain(Kit h, int x, int z, int top, String axis) {
        for (int y = 68; y <= top; y++)
            h.set(x, y, z, "create:encased_chain_drive[axis=" + axis + ",axis_along_first=" + axis.equals("x") + ",part=" + (y == 68 ? "start" : y == top ? "end" : "middle") + "]");
    }

    private static void vault(Builder b, Kit h, int y) {
        h.fill(135, y, 132, 137, y + 2, 134, "create:item_vault[axis=z,large=false]|minecraft:barrel");
        BlockPos a = b.world(135, y, 132), c = b.world(137, y, 134);
        BlockPos head = new BlockPos(Math.min(a.getX(), c.getX()), a.getY(), Math.min(a.getZ(), c.getZ()));
        for (int x = 135; x <= 137; x++) for (int v = y; v <= y + 2; v++) for (int z = 132; z <= 134; z++) {
            boolean first = b.world(x, v, z).equals(head);
            h.data(x, v, z, t -> {
                if (first) {
                    t.remove("Controller");
                    t.putInt("Size", 3);
                    t.putInt("Length", 3);
                } else t.put("Controller", NbtUtils.writeBlockPos(head));
            });
        }
    }

    private static void line(Builder b) {
        Kit h = lab(b);
        for (int y : new int[]{71, 74, 77}) vault(b, h, y);
        // In: off the depot, south, then west into the lowest vault.
        belt(h, 141, 70, 126, "south", 7, 3);
        belt(h, 141, 70, 133, "west", 4, 1);
        h.set(141, 71, 126, "create:andesite_belt_funnel[facing=south,shape=pushing]");
        h.set(138, 71, 133, "create:andesite_belt_funnel[facing=east,shape=pulling]");
        // Out: only what the funnel's filter names, set by the player; west along the floor, north, and up into the port.
        belt(h, 134, 70, 133, "west", 4, 2);
        belt(h, 130, 70, 133, "north", 7, 5);
        h.set(130, 70, 126, "create:belt[facing=north,slope=upward,casing=false,part=start]").set(130, 71, 125, "create:belt[facing=north,slope=upward,casing=false,part=end]");
        h.set(134, 71, 133, "create:brass_belt_funnel[facing=west,shape=pushing]").data(134, 71, 133, t -> t.put("Filter", Kit.item("minecraft:paper").save(b.level().registryAccess())));
        h.set(130, 70, 125, "allclear:hull_plate_dark_slab[type=top]");
        // A step over the belt, with a rail on each side, so the west side is reached without jumping.
        h.set(131, 70, 127, "allclear:hull_plate_dark_stairs[facing=west,half=bottom]").set(129, 70, 127, "allclear:hull_plate_dark_stairs[facing=east,half=bottom]");
        h.set(130, 71, 127, "allclear:hull_plate_dark_slab[type=bottom]");
        h.set(130, 71, 128, RAIL + "[north=true]");
        h.set(140, 70, 127, "allclear:hull_plate_dark_stairs[facing=east,half=bottom]").set(142, 70, 127, "allclear:hull_plate_dark_stairs[facing=west,half=bottom]");
        h.set(141, 71, 127, "allclear:hull_plate_dark_slab[type=bottom]");
        h.set(141, 71, 128, RAIL + "[north=true]");
        // Drawers before the face of the lift shaft; the shaft's own lining is drawn after this room.
        for (int y : new int[]{75, 80}) for (int x = 135; x <= 137; x++) {
            column(Kit.at(b, x, y, 139, Direction.NORTH), x, 139, y / 80);
        }
        // The shaft: in over the west port, down in the corner, and about under the floor.
        String box = "create:gearbox[axis=";
        h.set(130, 74, 123, box + "y]").set(129, 74, 123, "create:brass_encased_shaft[axis=x]").set(128, 74, 123, box + "z]");
        h.fill(128, 69, 123, 128, 73, 123, "create:brass_encased_shaft[axis=y]").set(128, 68, 123, box + "x]");
        h.fill(128, 68, 124, 128, 68, 134, "create:shaft[axis=z]").set(128, 68, 125, box + "y]").set(128, 68, 126, box + "y]").set(128, 68, 127, box + "y]").set(128, 68, 128, box + "y]").set(128, 68, 132, box + "y]").set(128, 68, 135, box + "y]");
        h.fill(129, 68, 135, 142, 68, 135, "create:shaft[axis=x]");
        for (int x : new int[]{132, 136, 140, 142}) h.set(x, 68, 135, box + "y]");
        h.set(143, 68, 135, box + "y]").fill(143, 68, 130, 143, 68, 134, "create:shaft[axis=z]").set(143, 68, 129, box + "y]");
        chain(h, 129, 126, 70, "x");
        chain(h, 129, 128, 70, "x");
        chain(h, 132, 134, 70, "z");
        chain(h, 140, 134, 70, "z");
        chain(h, 142, 129, 70, "x");
    }
}
