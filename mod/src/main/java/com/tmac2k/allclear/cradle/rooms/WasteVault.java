package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

/**
 * H7, Waste Vault. Its card is in docs/cradle/rooms.md. From the door, looking north: the great round door standing open,
 * its leaf swung aside to the west, and behind it three rows of eight empty numbered bays under the barrel hoist.
 */
public final class WasteVault {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", GIRDER = "create:metal_girder", PIPE = "create:glass_fluid_pipe", QUARTZ = "minecraft:smooth_quartz",
            TOP = "allclear:hull_plate_dark_slab[type=top]", FROG = "minecraft:ochre_froglight", DRUM = "chipped:metal_barrel[facing=up]",
            LAMP = "allclear:light_strip_orange[facing=south,across=true]", WARM = "allclear:light_strip_warm_white";
    /** The one lever. */
    private static final String BOLTS = "H7:bolts";
    /** The eight bays of a row: four either side of the middle way. */
    private static final int[] BAY = {81, 83, 85, 87, 93, 95, 97, 99};
    /** The back panel of each row, the row nearest the door first. */
    private static final int[] ROW = {98, 95, 92};

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(90, 22, 102)
            .clear(89, 20, 93, 91, 22, 100, "the hoist's way")
            .clear(88, 20, 101, 92, 22, 109, "the way in, through the round door")
            .clear(81, 20, 100, 99, 22, 100, "the walk along the first bays")
            .target("first bay", 81, 20, 100).target("bay thirteen", 93, 20, 97).target("last bay", 99, 20, 94)
            .target("lever", 94, 20, 105).target("desk", 98, 20, 107).target("round door leaf", 83, 20, 104)
            .view("bays", 99, 20, 100, 84, 21, 94).view("leaf", 84, 20, 107, 83, 22, 102).view("desk", 94, 21, 105, 99, 20, 109);

    private WasteVault() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        floor(h);
        ceiling(h);
        walls(b, r, h);
        bays(h);
        door(h);
        leaf(h);
        lever(h);
        hoist(h);
        desk(b, h);
        finds(h);
        sides(b, r, h);
    }

    // ---------------------------------------------------------------- floor and roof

    private static void floor(Kit h) {
        h.fill(80, 19, 92, 100, 19, 109, "minecraft:polished_andesite");
        h.fill(89, 19, 92, 91, 19, 109, "minecraft:smooth_stone");
        // Hazard floor: yellow where a barrel stands, black between.
        for (int z : ROW) for (int x = 81; x <= 99; x++) {
            if (x >= 89 && x <= 91) continue;
            h.set(x, 19, z + 1, bay(x) ? "minecraft:yellow_concrete" : "minecraft:black_concrete");
        }
        // Lamps in the floor by the middle way, so the bays read from the round door.
        for (int z : ROW) h.set(87, 19, z + 1, FROG).set(93, 19, z + 1, FROG);
        // The line in front of the first bays: the paint ran out, and was finished in another yellow.
        for (int x = 81; x <= 99; x++) {
            if (x >= 89 && x <= 91 || x == 96) continue;
            h.set(x, 19, 100, x % 2 == 0 ? "minecraft:black_concrete" : x > 96 ? "minecraft:yellow_terracotta" : "minecraft:yellow_concrete");
        }
        // The sill of the round door.
        h.fill(88, 19, 101, 92, 19, 102, DARK);
        // Yellow leads from the door to the one lever.
        h.fill(91, 19, 108, 94, 19, 108, "minecraft:yellow_concrete").fill(94, 19, 104, 94, 19, 108, "minecraft:yellow_concrete");
    }

    private static boolean bay(int x) {
        for (int i : BAY) if (i == x) return true;
        return false;
    }

    /** Calm and pale, with low ribs and a few flush lamps. */
    private static void ceiling(Kit h) {
        h.fill(79, 27, 91, 101, 27, 110, QUARTZ);
        for (int z : new int[]{94, 97, 100, 104}) h.fill(80, 26, z, 100, 26, z, z == 97 ? "minecraft:quartz_slab[type=top]" : "minecraft:smooth_quartz_slab[type=top]");
        for (int x : new int[]{84, 96}) for (int z : new int[]{93, 99, 102}) h.set(x, 27, z, FROG);
        for (int x : new int[]{81, 87, 93, 99}) h.set(x, 27, 108, FROG);
        for (int x : new int[]{87, 93}) h.set(x, 27, 107, FROG);
        h.set(90, 27, 96, FROG).set(82, 27, 106, FROG).set(98, 27, 105, FROG);
    }

    // ---------------------------------------------------------------- walls

    private static void walls(Builder b, Box r, Kit h) {
        // North, west and east: the skin is the face, pale at eye height, with ribs standing out of it.
        String[] band = {DARK, PALE, PALE, "minecraft:yellow_concrete", PALE, PALE, DARK};
        for (int i = 0; i < 7; i++) {
            h.fill(79, 20 + i, 91, 101, 20 + i, 91, band[i]);
            h.fill(79, 20 + i, 92, 79, 20 + i, 109, band[i]).fill(101, 20 + i, 92, 101, 20 + i, 109, band[i]);
        }
        for (int z : new int[]{94, 98, 102}) for (int x : new int[]{80, 100}) {
            h.fill(x, 20, z, x, 26, z, GIRDER + "[axis=y]").set(x, 20, z, ORANGE);
            h.set(x, 22, z + 1, WARM + (x == 80 ? "[facing=east,across=true]" : "[facing=west,across=true]"));
        }
        // The north wall stands out in piers over the last row.
        for (int x : new int[]{80, 84, 88, 92, 96, 100}) h.fill(x, 23, 92, x, 26, 92, DARK).set(x, 23, 92, ORANGE);
        // Dead pipes between the ribs: the vault's air, long shut.
        for (int z = 95; z <= 97; z++) h.set(80, 24, z, PIPE + "[axis=z]").set(100, 24, z, PIPE + "[axis=z]");
        for (int z = 99; z <= 101; z++) h.set(80, 25, z, "minecraft:lightning_rod[facing=south]").set(100, 25, z, "minecraft:lightning_rod[facing=south]");
        h.set(80, 23, 96, "create:copper_casing").set(100, 23, 96, "createdeco:decal_electrical[face=wall,facing=west]");
        // South: the door in its frame, plate and a fan either side.
        Kit south = Shells.wallOf(b, r, Direction.SOUTH);                       // u = 100 - x
        Shells.wall(south, 8, 7, Style.HOT, Shells.Bay.PANEL);
        Shells.wall(south.to(13, 0, 0), 8, 7, Style.HOT, Shells.Bay.PIPES);
        Shells.door(south.to(8, 0, 0), 5, 4, 7, Style.HOT, "minecraft:yellow_concrete", "WASTE VAULT");
        south.air(8, 0, -1, 12, 3, -1);
    }

    // ---------------------------------------------------------------- the twenty-four bays

    private static void bays(Kit h) {
        int n = 1;
        for (int z : ROW) {
            for (int side : new int[]{80, 92}) {
                // Posts, a dark back and the lintel over it.
                h.fill(side, 20, z, side + 8, 22, z, DARK);
                for (int x = side; x <= side + 8; x += 2) h.fill(x, 20, z + 1, x, 21, z + 1, "createdeco:industrial_iron_bars|minecraft:iron_bars");
                h.fill(side, 22, z + 1, side + 8, 22, z + 1, DARK);
            }
            // Orange posts mark the middle way.
            for (int x : new int[]{88, 92}) h.fill(x, 20, z + 1, x, 22, z + 1, ORANGE);
            for (int x : BAY) {
                h.set(x, 21, z + 1, LAMP);
                Lights.sign(h.to(x, 22, z + 2), "/" + n++);
            }
        }
        // Two hold an empty drum, for the look of it. The rest wait.
        h.set(85, 20, 96, DRUM).set(95, 20, 93, DRUM);
        Lights.sign(h.to(88, 21, 103), "PUT THE WASTE/BARREL HERE/ANY OF THE/24 BAYS");
        Lights.sign(h.to(92, 21, 103), "NEVER BREAK/A FULL BARREL/IT ALL COMES/OUT. P.G.");
    }

    // ---------------------------------------------------------------- the round door

    /** Seven wide, six high, one unbroken dark rim; an orange one behind it. */
    private static void door(Kit h) {
        String[] ring = {".#####.", "##...##", "#.....#", "#.....#", "##...##", ".#...#."};
        for (int row = 0; row < 6; row++) for (int i = 0; i < 7; i++) {
            if (ring[row].charAt(i) != '#') continue;
            h.set(87 + i, 25 - row, 102, DARK).set(87 + i, 25 - row, 101, ORANGE);
        }
        h.set(87, 20, 102, DARK).set(93, 20, 102, DARK).set(87, 20, 101, ORANGE).set(93, 20, 101, ORANGE);
        h.set(87, 25, 102, FROG).set(93, 25, 102, FROG);
        h.set(89, 26, 102, FROG).set(91, 26, 102, FROG).set(90, 26, 102, IRON);
        // Warm strips down the face of the ring, so it is the brightest thing in the dark.
        for (int y : new int[]{22, 23}) h.set(87, y, 103, WARM + "[facing=south,across=false]").set(93, y, 103, WARM + "[facing=south,across=false]");
        Lights.sign(h.to(90, 25, 103), "24 BAYS/ONE WASTE/BARREL EACH");
    }

    /** The leaf, swung aside to the west: two deep, orange round the edge, a wheel in the middle. */
    private static void leaf(Kit h) {
        String[] disc = {".ooo.", "oiiio", "oiiio", "oiiio", "oiiio", ".ooo."};
        for (int row = 0; row < 6; row++) for (int i = 0; i < 5; i++) {
            char c = disc[row].charAt(i);
            if (c == '.') continue;
            h.fill(81 + i, 25 - row, 101, 81 + i, 25 - row, 102, c == 'o' ? ORANGE : IRON);
        }
        // Bolt heads round the rim.
        for (int[] p : new int[][]{{82, 25}, {84, 25}, {81, 23}, {85, 23}, {81, 21}, {85, 21}, {82, 20}, {84, 20}})
            h.set(p[0], p[1], 103, "minecraft:polished_blackstone_button[face=wall,facing=south]");
        h.set(83, 23, 103, "create:orange_valve_handle[facing=south]|minecraft:iron_trapdoor[facing=south,half=bottom,open=true]");
        // The hinge arms.
        h.set(86, 21, 101, IRON).set(86, 24, 101, IRON);
        // The bolts themselves, which the lever shoots out.
        for (int y : new int[]{22, 23}) {
            h.shows(80, y, 102, BOLTS, "minecraft:air", "minecraft:lightning_rod[facing=west]");
            h.shows(86, y, 102, BOLTS, "minecraft:air", "minecraft:lightning_rod[facing=east]");
        }
        for (int x : new int[]{82, 84}) h.shows(x, 26, 102, BOLTS, "minecraft:air", "minecraft:lightning_rod[facing=up]");
    }

    private static void lever(Kit h) {
        h.fill(94, 20, 103, 94, 22, 103, DARK).set(94, 20, 104, DARK);
        h.set(94, 21, 104, "minecraft:lever[face=floor,facing=north]").works(94, 21, 104, BOLTS, How.FLIP);
        Lights.sign(h.to(94, 22, 104), "DOOR BOLTS/OUT AND IN");
    }

    // ---------------------------------------------------------------- the hoist

    private static void hoist(Kit h) {
        h.fill(90, 26, 92, 90, 26, 100, GIRDER + "[axis=z,z=true]");
        h.set(90, 25, 98, "minecraft:chain").set(90, 24, 98, "minecraft:hopper[facing=down]").set(90, 23, 98, DRUM);
    }

    // ---------------------------------------------------------------- the inspection desk

    private static void desk(Builder b, Kit h) {
        h.fill(96, 19, 107, 100, 19, 109, "minecraft:gray_concrete");
        for (int x = 96; x <= 99; x++) h.set(x, 20, 109, TOP);
        h.set(100, 20, 109, IRON).set(100, 21, 109, "minecraft:lantern");
        h.set(98, 20, 108, "bits_n_bobs:orange_chair[facing=south]|create:orange_seat");
        h.set(96, 21, 109, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        h.set(97, 21, 109, "create:clipboard[face=floor,facing=north]");
        named(h, 98, 21, 109, "minecraft:light_blue_dye", "Whale sticker, from Cadi");
        h.set(99, 21, 109, "supplementaries:jar[facing=north]").put(99, 21, 109, "minecraft:paper*3");
        // The card on the wall, its last lines.
        Kit west = h.to(100, 22, 107).turned(Rotation.CLOCKWISE_90);
        Lights.note(west, "23 May: empty./24 May: empty./25 May, 05:40:");
        Lights.note(west.to(0, -1, 0), "empty, clean,/lamp 9/replaced. P.G.");
        h.set(96, 20, 107, "minecraft:cauldron");
    }

    private static void finds(Kit h) {
        // Bay 13: in the middle row, just east of the way.
        h.set(92, 21, 96, DARK);
        Lights.note(h.to(92, 21, 97), "BAY 13/NO BARREL WILL/STAY HERE/WE ASKED");
        // Where the paint ran out: the tin and the brush, left there.
        h.set(100, 20, 104, "minecraft:cauldron");
        named(h, 99, 20, 104, "minecraft:brush", "Brush, yellow (the other yellow)");
        // A spare key with no lock, on its own stand.
        h.set(81, 20, 104, IRON);
        named(h, 81, 21, 104, "supplementaries:key|minecraft:tripwire_hook", "Spare key (no lock). Inspected weekly.");
        // Pranab's stool, one leg packed.
        h.set(96, 20, 105, "create:orange_seat");
        named(h, 96, 20, 106, "minecraft:paper", "Card, for the stool's short leg");
    }

    /** The anteroom: the rail that sends you through the ring, the suit hooks and the bench. */
    private static void sides(Builder b, Box r, Kit h) {
        String bars = "createdeco:industrial_iron_bars|minecraft:iron_bars";
        h.fill(94, 20, 102, 100, 21, 102, bars).fill(80, 20, 102, 80, 21, 102, bars).fill(86, 20, 102, 86, 21, 102, bars);
        h.set(100, 20, 105, "create:fluid_tank|minecraft:cauldron");
        Props.draw("gauge-stand", Kit.at(b, 98, 20, 106, Direction.SOUTH), 1);
        // Suits come off here: hooks on the west wall, a bench to pull the boots off.
        Props.draw("coat-rail", Shells.wallOf(b, r, Direction.WEST).to(2, 0, 0), 1);
        h.fill(83, 19, 105, 85, 19, 107, "minecraft:gray_concrete");
        h.set(83, 20, 106, "create:orange_seat").set(84, 20, 106, "create:orange_seat").set(85, 20, 106, "create:orange_seat");
        h.set(82, 20, 106, "factory_blocks:metalbox").set(82, 21, 106, "minecraft:flower_pot");
        h.set(80, 20, 108, "factory_blocks:metalbox").set(80, 21, 108, "minecraft:lantern");
        h.set(86, 20, 108, "supplementaries:sack").set(87, 20, 108, "minecraft:grindstone[face=floor,facing=east]");
    }

    /** A thing lying on something, with its name on it. */
    private static void named(Kit p, int x, int y, int z, String item, String name) {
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
        p.b.level().addFreshEntity(f);
    }
}
