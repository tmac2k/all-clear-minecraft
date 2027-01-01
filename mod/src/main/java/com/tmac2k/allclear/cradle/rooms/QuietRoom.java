package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * D4, Quiet Room: where the last shift slept. Its card is in docs/cradle/rooms.md, its people in story.md.
 *
 * <p>From the door, looking south: the radio on its round table under one lamp, two worn seats turned to it. Six bunks
 * along the west wall, the stove and the food shelf on the east wall, then the drying line and the six names.
 */
public final class QuietRoom {
    public static final CradleSpec SPEC = new CradleSpec().hero(132, -39, 136)
            .target("radio", 132, -40, 134).target("red and brown bunks", 124, -40, 130).target("purple and yellow bunks", 124, -40, 133).target("blue and pink bunks", 124, -40, 136)
            .target("stove", 137, -40, 129).target("log", 134, -40, 137)
            .view("bunks", 129, -40, 130, 121, -39, 135).view("stove", 133, -40, 132, 139, -39, 131).view("names", 134, -40, 134, 139, -39, 136)
            .clear(130, -40, 125, 134, -37, 126, "the doorway from the deep passage, kept free").clear(130, -40, 127, 134, -37, 133, "the walk from the door to the radio")
            .then("D4:radio", (level, at, on, player) -> radio(level, at, on));

    private static final String RIB = "allclear:hull_plate_orange|minecraft:orange_concrete", PLATE = "allclear:hull_plate|minecraft:white_concrete", STEEL = "allclear:hull_plate_dark|minecraft:gray_concrete",
            TOP = "allclear:hull_plate_slab[type=top]", DARKTOP = "allclear:hull_plate_dark_slab[type=top]",
            PAD = "chipped:harsh_quilted_white_wool|minecraft:white_wool", HUSH = "chipped:harsh_quilted_gray_wool|minecraft:gray_wool",
            CABINET = "chipped:metal_barrel[facing=west]|minecraft:barrel[facing=west]", LOCKER = "chipped:metal_barrel[facing=east]|minecraft:barrel[facing=east]",
            SHELF = "createdeco:industrial_iron_trapdoor[facing=west,half=top,open=false]", JAR = "supplementaries:jar[facing=west]|minecraft:decorated_pot",
            POST = "createdeco:industrial_iron_bars|minecraft:iron_bars", WARM = "allclear:light_strip_warm_white[facing=down,across=true]", BOOKS = "supplementaries:book_pile[books=3]|minecraft:candle";

    private QuietRoom() {}

    /** A real record, heard from the table; the second click takes the needle off for everyone near. */
    private static void radio(ServerLevel level, BlockPos at, boolean on) {
        var song = SoundEvents.MUSIC_DISC_CAT.value();
        if (on) level.playSound(null, at, song, SoundSource.RECORDS, 1.5F, 1.0F);
        else for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(at, 96)) p.connection.send(new ClientboundStopSoundPacket(song.getLocation(), SoundSource.RECORDS));
    }

    public static void build(Builder b, CradlePlan.Card card) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);             // the lab's own coordinates
        shell(c);
        door(c);
        table(c);
        Kit east = Kit.at(b, 139, -40, 127, Direction.WEST);      // u runs south from the door wall
        bunk(c, 130, 129, "red", "brown", "TIBOR", "IOAN", "minecraft:wooden_shovel", "One of Tibor's spoons", "minecraft:flint", "A pebble");
        bunk(c, 133, 134, "purple", "yellow", "LUPE", "SEFA", "minecraft:paper", "A paper bird", "minecraft:lead", "A knot in yellow cord");
        bunk(c, 136, 137, "light_blue", "pink", "PRANAB", "JUN", "minecraft:map", "The last jigsaw piece", "create:cogwheel", "One tiny gear");
        bunkside(c);
        kitchen(c);
        names(c, east);
        corner(c);
    }

    // ---------------------------------------------------------------- shell

    private static void shell(Kit c) {
        c.fill(120, -41, 126, 140, -35, 140, STEEL).air(121, -40, 127, 139, -37, 139);
        // Padding in quilted panels, a pale seam between them, over a dark kick plate.
        for (int z = 127; z <= 139; z++) for (int x : new int[]{120, 140}) pad(c, x, z, z % 4 == 2, PAD);
        for (int x = 121; x <= 139; x++) {
            pad(c, x, 126, x % 4 == 0, PAD);
            boolean behind = x >= 128 && x <= 136;                          // behind the radio, dark and quiet
            pad(c, x, 140, behind ? x == 128 || x == 136 : x % 4 == 0, behind ? HUSH : PAD);
            if (behind) c.set(x, -37, 140, STEEL);
        }
        // The low ceiling, quilted too, in squares.
        for (int x = 121; x <= 139; x++) for (int z = 127; z <= 139; z++)
            c.set(x, -36, z, x % 4 == 0 || z % 4 == 2 ? PLATE : x >= 128 && x <= 136 && z >= 134 ? HUSH : PAD);
        for (int x : new int[]{126, 134, 138}) for (int z : new int[]{128, 132, 137}) c.set(x, -36, z, WARM);
        for (int z : new int[]{130, 133, 136}) c.set(122, -36, z, WARM);          // one over each pair of bunks
        // One low rib across.
        for (int x = 123; x <= 138; x++) c.set(x, -37, 130, x >= 128 && x <= 136 ? DARKTOP : RIB);
        // The floor: dark edge, knitted mats with seams between them, a worn line from the door to the table.
        for (int x = 121; x <= 139; x++) for (int z = 127; z <= 139; z++)
            c.set(x, -41, z, x == 121 || x == 139 || z == 127 || z == 139 ? STEEL : x == 132 && z < 134 ? "chipped:knitted_gray_wool|minecraft:gray_wool"
                    : x % 4 == 0 || z % 4 == 2 ? "minecraft:polished_andesite" : "chipped:knitted_light_gray_wool|minecraft:light_gray_wool");
    }

    private static void pad(Kit c, int x, int z, boolean seam, String cloth) {
        c.set(x, -40, z, STEEL).fill(x, -39, z, x, -37, z, seam ? PLATE : cloth);
    }

    private static void door(Kit c) {
        // Rubber strips round the way in, and the flood strips over their heads.
        for (int x : new int[]{129, 135}) {
            c.fill(x, -40, 127, x, -38, 127, "chipped:knitted_gray_wool|minecraft:gray_wool");
            c.set(x, -37, 127, "allclear:flood_strip");
        }
        for (int x = 130; x <= 134; x++) c.set(x, -41, 127, "bits_n_bobs:industrial_grating|minecraft:gray_concrete");
        Lights.sign(Kit.at(c.b, 128, -39, 127, Direction.SOUTH), "QUIET ROOM/SIX ASLEEP/SOFTLY PLEASE");
        c.set(136, -40, 127, "minecraft:cauldron").set(137, -40, 127, LOCKER.replace("east", "south")).put(137, -40, 127, "minecraft:leather_boots", "minecraft:string*4");
        c.lay(137, -39, 127, "minecraft:leather_boots", 0).set(138, -40, 127, "supplementaries:sack|minecraft:brown_wool").set(125, -40, 127, LOCKER.replace("east", "south")).set(126, -40, 127, LOCKER.replace("east", "south"))
                .set(125, -39, 127, "minecraft:potted_fern").set(126, -39, 127, BOOKS).put(126, -40, 127, "minecraft:white_wool*3", "minecraft:paper*4");
    }

    // ---------------------------------------------------------------- the radio

    private static void table(Kit c) {
        // A warm panel behind the radio.
        c.fill(131, -39, 140, 133, -38, 140, "minecraft:orange_wool");
        // A round rug, then the table: four corners drawn in, cloth on top.
        for (int x = 129; x <= 135; x++) for (int z = 133; z <= 139; z++) {
            int dx = Math.abs(x - 132), dz = Math.abs(z - 136);
            if (dx + dz > 5) continue;
            c.set(x, -40, z, dx == 3 || dz == 3 || dx + dz == 5 ? "minecraft:orange_carpet" : "minecraft:brown_carpet");
        }
        for (int x = 131; x <= 133; x++) for (int z = 135; z <= 137; z++) {
            String s = TOP;
            if (x != 132 && z != 136) s = "allclear:hull_plate_stairs[half=top,facing=" + (x == 131 ? "east" : "west") + ",shape=" + ((x == 131) == (z == 135) ? "outer_right" : "outer_left") + "]";
            c.set(x, -40, z, s);
        }
        c.set(132, -40, 136, "create:industrial_iron_block|minecraft:gray_concrete");
        c.set(132, -39, 136, "allclear:short_range_radio[facing=north]").works(132, -39, 136, "D4:radio", How.FLIP);
        // Its dial: the strips round it come up orange while it plays. (One spot can't both switch and change.)
        for (int[] l : new int[][]{{131, 136}, {133, 136}, {132, 137}}) c.shows(l[0], -39, l[1], "D4:radio", "allclear:light_strip_dark[facing=up,across=true]", "allclear:light_strip_orange[facing=up,across=true]");
        c.set(133, -39, 137, "supplementaries:candle_holder_orange[candles=1,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        c.set(131, -39, 137, "minecraft:white_carpet");
        thing(c, 131, -39, 135, "farmersdelight:hot_cocoa", 2, "A mug, gone cold");
        thing(c, 133, -39, 135, "minecraft:paper", 1, "Last shift's log: on the stand");
        // The one round lamp, low.
        c.set(132, -37, 136, "minecraft:ochre_froglight").set(132, -38, 136, "minecraft:lantern[hanging=true]");
        // Two worn seats turned to it.
        c.set(130, -40, 136, "bits_n_bobs:brown_chair[facing=east,left_arm=true,right_arm=true]|allclear:hull_plate_dark_slab");
        c.set(134, -40, 136, "bits_n_bobs:orange_chair[facing=west,left_arm=true,right_arm=true]|allclear:hull_plate_dark_slab");
        Lights.sign(Kit.at(c.b, 130, -39, 139, Direction.NORTH), "THE RADIO/CLICK: IT PLAYS/CLICK: IT STOPS");
        // The log, on its stand.
        String[] pages = {
                "18 May. Six of us down. One bunk each and Ioan's dog. Pranab goes up at six for his round. Nobody is to ask why. T.",
                "19 May. Radio still has no date for the ship. New voice on the line. Very polite. Jun asked if it is coming at all. It thanked him for his patience. Lupe",
                "20 May. So it may not come. We talked about that for as long as it took to boil the kettle. Then we went and got the rest. I. Prys"};
        ItemStack log = new ItemStack(Items.WRITTEN_BOOK);
        log.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("The last shift"), "T., Lupe, Prys", 0,
                List.of(page(pages[0]), page(pages[1]), page(pages[2])), true));
        c.lectern(134, -40, 138, Direction.NORTH, log);
        Lights.sign(Kit.at(c.b, 134, -39, 139, Direction.NORTH), "THE LAST LOG/18-20 MAY/CLICK TO READ");
    }

    private static Filterable<Component> page(String s) { return Filterable.passThrough(Component.literal(s)); }

    // ---------------------------------------------------------------- bunks

    /** One over the other, heads to the west wall: steel at the foot, a locker and a shelf beside, one thing each. */
    private static void bunk(Kit c, int z, int by, String low, String high, String lowName, String highName, String lowThing, String lowCalled, String highThing, String highCalled) {
        c.set(121, -40, z, "minecraft:" + low + "_bed[facing=west,part=head]").set(122, -40, z, "minecraft:" + low + "_bed[facing=west,part=foot]");
        c.fill(121, -39, z, 122, -39, z, DARKTOP);
        c.set(121, -38, z, "minecraft:" + high + "_bed[facing=west,part=head]").set(122, -38, z, "minecraft:" + high + "_bed[facing=west,part=foot]");
        c.fill(123, -40, z, 123, -37, z, POST);
        // Lower sleeper's locker, upper sleeper's shelf.
        c.set(121, -40, by, LOCKER).put(121, -40, by, "minecraft:paper*2", "minecraft:string*3");
        thing(c, 121, -39, by, lowThing, 1, lowCalled);
        c.set(121, -38, by, SHELF.replace("west", "east"));
        thing(c, 121, -37, by, highThing, 3, highCalled);
        c.set(123, -40, by, "minecraft:" + low + "_carpet");
        Lights.note(Kit.at(c.b, z == 133 ? 122 : 121, -39, z == 130 ? 131 : z == 133 ? 132 : 138, Direction.EAST), "UP: " + highName + "/LOW: " + lowName);
    }

    /** Screens between the bunks, the cards, the dog's basket. */
    private static void bunkside(Kit c) {
        // Curtains between the bays, and one runner along them all.
        for (int z : new int[]{128, 132}) c.fill(121, -40, z, 121, -37, z, "chipped:knitted_brown_wool|minecraft:brown_wool").set(122, -37, z, "chipped:knitted_brown_wool|minecraft:brown_wool");      // drawn back, a strip of it still over the gap
        for (int z = 129; z <= 137; z++) c.set(124, -40, z, "minecraft:gray_carpet");
        for (int z : new int[]{135}) {
            c.fill(121, -40, z, 121, -37, z, "chipped:knitted_brown_wool|minecraft:brown_wool").set(122, -37, z, "chipped:knitted_brown_wool|minecraft:brown_wool");
            // A reading lamp on the curtain at the foot of the beds.
            for (int at : new int[]{131, 134}) c.set(122, -37, at, "allclear:light_strip_warm_white[facing=north,across=true]");
            c.set(122, -40, z, LOCKER).put(122, -40, z, "minecraft:leather_boots", "minecraft:paper*3").set(122, -39, z, BOOKS);
        }
        // Cards, dealt and left: fifty-one of them.
        c.set(127, -40, 130, TOP).set(127, -40, 129, "bits_n_bobs:white_chair[facing=south]|allclear:hull_plate_dark_slab");
        c.set(127, -40, 131, "bits_n_bobs:brown_chair[facing=north]|allclear:hull_plate_dark_slab");
        thing(c, 127, -39, 130, "minecraft:paper", 2, "Cards: 51. No queen of hearts");
        // Ioan's dog sleeps here.
        c.set(126, -40, 135, "minecraft:brown_carpet").set(127, -40, 135, "minecraft:brown_carpet").set(126, -40, 136, "minecraft:brown_carpet").set(127, -40, 136, "minecraft:brown_carpet");
        thing(c, 127, -40, 136, "minecraft:bone", 1, "Mot's");
        c.set(125, -40, 139, LOCKER.replace("east", "north")).set(126, -40, 139, LOCKER.replace("east", "north")).set(125, -39, 139, "supplementaries:candle_holder[candles=2,face=floor,lit=true]|minecraft:candle[lit=true]")
                .set(126, -39, 139, "minecraft:potted_cornflower").put(125, -40, 139, "minecraft:white_wool*2", "minecraft:stick*2");
    }

    // ---------------------------------------------------------------- stove and food

    private static void kitchen(Kit c) {
        // The stove, its pot and a flue up to the ceiling.
        c.set(139, -40, 128, "farmersdelight:stove[facing=west,lit=true]|minecraft:smoker[facing=west,lit=true]").set(139, -39, 128, "farmersdelight:cooking_pot[facing=west]|minecraft:cauldron");
        c.fill(139, -37, 128, 139, -37, 128, "create:industrial_iron_block|minecraft:gray_concrete");
        c.set(139, -40, 129, CABINET).put(139, -40, 129, "minecraft:bowl*6", "minecraft:charcoal*8").set(139, -39, 129, "farmersdelight:cutting_board[facing=west]|minecraft:heavy_weighted_pressure_plate").put(139, -39, 129, "minecraft:bread");
        c.set(139, -38, 129, SHELF);
        thing(c, 139, -37, 129, "farmersdelight:hot_cocoa", 0, "Mugs");
        // The food shelf: tins and jars, labels to the front.
        c.set(139, -40, 130, CABINET).put(139, -40, 130, "minecraft:potato*9", "minecraft:carrot*7", "minecraft:dried_kelp*6");
        c.set(139, -40, 131, "farmersdelight:carrot_crate|minecraft:barrel").set(138, -40, 128, "minecraft:water_cauldron[level=2]");
        c.set(139, -39, 130, JAR).put(139, -39, 130, "minecraft:cookie*8").set(139, -39, 131, "supplementaries:sack|minecraft:brown_wool");
        c.set(139, -38, 130, SHELF).set(139, -38, 131, SHELF);
        c.set(139, -37, 130, JAR).put(139, -37, 130, "minecraft:sugar*5").set(139, -37, 131, "minecraft:flower_pot");
        thing(c, 139, -39, 129, "minecraft:bowl", 2, "Tibor's bowl");
        Lights.note(Kit.at(c.b, 139, -39, 127, Direction.WEST), "KETTLE LAST/ONE IN/FILLS IT");
    }

    // ---------------------------------------------------------------- the drying line and the names

    private static void names(Kit c, Kit e) {
        // The drying line, three things on it, and the bench under it.
        c.fill(138, -37, 133, 138, -37, 139, "minecraft:chain[axis=z]");
        e.coat(7, 2, 0, 0xB03A2E).coat(8, 2, 0, 0xE8E4DA).coat(11, 2, 0, 0xF1C40F);
        c.fill(139, -40, 133, 139, -40, 134, TOP);
        thing(c, 139, -39, 133, "minecraft:leather_boots", 0, "Socks, nearly dry");
        // Six names under one shelf; a seventh later.
        c.set(139, -38, 136, SHELF).set(139, -38, 137, SHELF);
        thing(c, 139, -37, 136, "minecraft:cod", 2, "A whale, carved in pale wood");
        c.set(139, -37, 137, "minecraft:white_candle[candles=1]");
        Lights.note(e.to(9, 1, 0), "TIBOR IOAN/LUPE SEFA/PRANAB JUN/18 MAY");
        Lights.note(e.to(10, 1, 0), "§7GUDRUN/§720 May");
        c.set(139, -40, 136, CABINET).put(139, -40, 136, "minecraft:paper*6", "minecraft:white_candle*2").set(139, -40, 137, CABINET).put(139, -40, 137, "minecraft:leather*2", "minecraft:string*6");
    }

    /** The far corner by the names: books, and Lupe's plant. */
    private static void corner(Kit c) {
        c.set(139, -40, 139, "supplementaries:planter|minecraft:rooted_dirt").set(139, -39, 139, "minecraft:flowering_azalea");
        c.set(138, -40, 139, LOCKER.replace("east", "north")).set(138, -39, 139, BOOKS).set(137, -40, 139, LOCKER.replace("east", "north")).set(137, -39, 139, "supplementaries:globe_sepia[facing=north]|minecraft:flower_pot");
    }

    /** One named thing lying there, in a frame nobody sees. */
    private static void thing(Kit c, int x, int y, int z, String item, int spin, String name) {
        BlockPos s = c.spot(x, y, z);
        ItemStack stack = Kit.item(item);
        if (stack.isEmpty() || !c.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(c.b.level().getLevel(), c.b.world(s.getX(), s.getY(), s.getZ()), Direction.UP);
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
