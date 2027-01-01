package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/**
 * H1, Suit-Up and Airlock. Its card is in docs/cradle/rooms.md. Seven suit bays west, a bench, a wash-down stall, and the
 * airlock east: two rows of steel doors (z 127 and z 132) with a lit chamber between. One switch, three levers (before,
 * inside, beyond): off, the yellow-hall door stands open and the reactor door shut; on, the other way round. Every block of
 * both doors shows that one switch, so they can never both be open.
 */
public final class Airlock {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", TOP = "allclear:hull_plate_slab[type=top]",
            LOW = "allclear:hull_plate_slab[type=bottom]", DTOP = "allclear:hull_plate_dark_slab[type=top]", DLOW = "allclear:hull_plate_dark_slab[type=bottom]",
            VENT = "allclear:hull_vent", GLASS = "connectedglass:borderless_glass|minecraft:glass", YELLOW = "minecraft:yellow_concrete", BLACK = "minecraft:black_concrete",
            WHITE = "minecraft:white_concrete", RED = "minecraft:red_concrete", TILE = "minecraft:smooth_quartz", BRICK = "minecraft:quartz_bricks",
            FROG = "minecraft:ochre_froglight", DULL = "minecraft:redstone_lamp[lit=false]";
    /** The one switch: off = the north door is open, on = the reactor door is open. */
    private static final String SWAP = "H1:airlock";
    /** The two doors' rows. */
    private static final int NORTH_DOOR = 127, SOUTH_DOOR = 132;

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(22, 21, NORTH_DOOR)
            .clear(14, 20, 121, 18, 25, 126, "the walk in from the north door")
            .clear(19, 20, 123, 25, 25, 126, "the painted line and the way to the airlock")
            .clear(20, 20, 128, 25, 25, 131, "the airlock chamber")
            .clear(21, 20, 133, 24, 23, 133, "the open doorway into the Reactor Hall, kept free")
            .target("suit bays", 10, 20, 127).target("chamber", 22, 20, 129).target("reactor side", 22, 20, 133).target("wash stall", 13, 20, 131)
            .view("bays", 16, 20, 123, 8, 21, 129).view("chamber", 21, 20, 128, 25, 21, 133);

    private Airlock() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 1, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(PALE));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        floor(h);
        skin(h);
        ceiling(h);
        airlock(b, h);
        bays(b, h);
        bench(h);
        stall(b, h);
        laundry(b, h);
        vestibule(b, h);
    }

    // ---------------------------------------------------------------- shell

    private static void floor(Kit h) {
        for (int x = 8; x <= 26; x++) for (int z = 121; z <= 133; z++) {
            boolean way = x >= 14 && x <= 18 && z <= 126 || x >= 19 && x <= 25 && z >= 123 && z <= 126;
            boolean line = (x == 14 || x == 18) && z <= 123 || x == 10;
            h.set(x, 19, z, line ? YELLOW : way ? TILE : x <= 9 ? "minecraft:polished_andesite" : ((x / 2 + z / 2) % 2 == 0 ? BRICK : TILE));
        }
        // The line nobody crosses without a suit, and hazard paint at both doors.
        for (int x = 19; x <= 26; x++) h.set(x, 19, 125, x % 2 == 0 ? RED : WHITE);
        for (int x = 20; x <= 25; x++) for (int z : new int[]{128, 131}) h.set(x, 19, z, x % 2 == 0 ? YELLOW : BLACK);
        for (int x = 20; x <= 25; x++) h.set(x, 19, 126, TILE).set(x, 19, 133, TILE);
        for (int[] d : new int[][]{{16, 128}, {22, 129}, {23, 130}, {17, 123}}) h.set(d[0], 19, d[1], "minecraft:iron_trapdoor[half=top]").set(d[0], 18, d[1], BLACK);
    }

    /** Dark foot, orange ribs and a warm band round the walls. */
    private static void skin(Kit h) {
        for (int x = 8; x <= 26; x++) for (int z : new int[]{120, 134}) {
            h.set(x, 20, z, DARK).set(x, 25, z, DARK);
            if (x % 4 == 1) h.fill(x, 20, z, x, 25, z, ORANGE);
            else if (x % 4 == 3) h.set(x, 23, z, "allclear:light_strip_warm_white[facing=" + (z == 120 ? "south" : "north") + ",across=true]");
        }
        for (int z = 121; z <= 133; z++) {
            h.set(27, 20, z, DARK).set(27, 25, z, DARK);
            if (z % 4 == 0) h.fill(27, 20, z, 27, 25, z, ORANGE);
            else if (z % 4 == 2) h.set(27, 23, z, "allclear:light_strip_warm_white[facing=west,across=true]");
        }
    }

    private static void ceiling(Kit h) {
        for (int x : new int[]{12, 17, 22, 25}) for (int z : new int[]{122, 126, 129, 133}) h.set(x, 26, z, FROG);
        for (int z : new int[]{124, 130}) h.fill(10, 25, z, 18, 25, z, ORANGE).fill(20, 25, z, 25, 25, z, ORANGE);
        // One duct down the middle, with its grilles.
        for (int z = 121; z <= 133; z++) h.set(15, 25, z, z % 4 == 3 ? VENT + "[facing=down]" : "createdeco:iron_sheet_metal|minecraft:iron_block");
        h.fill(19, 25, 121, 19, 25, 126, DTOP);
        for (int z : new int[]{122, 127, 132}) h.set(11, 25, z, "minecraft:chain").set(11, 24, z, "minecraft:lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- the airlock

    private static void airlock(Builder b, Kit h) {
        // The chamber's two side walls, with windows on the room side.
        for (int x : new int[]{19, 26}) {
            h.fill(x, 20, NORTH_DOOR, x, 25, 133, PALE).fill(x, 20, NORTH_DOOR, x, 20, 133, DARK).fill(x, 23, 128, x, 23, 133, ORANGE);
            for (int z : new int[]{NORTH_DOOR, SOUTH_DOOR}) h.fill(x, 20, z, x, 25, z, ORANGE);
        }
        h.fill(19, 21, 128, 19, 22, 129, GLASS);
        h.fill(19, 24, 128, 19, 24, 131, VENT + "[facing=west]");
        h.fill(26, 21, 128, 26, 22, 128, VENT + "[facing=west]");
        for (int z : new int[]{129, 131}) h.set(26, 22, z, "allclear:light_strip_warm_white[facing=west,across=false]");
        for (int x : new int[]{21, 24}) h.set(x, 26, 129, FROG).set(x, 26, 131, FROG);
        door(h, NORTH_DOOR, false);
        door(h, SOUTH_DOOR, true);
        // Before: a post beside the door. Inside: on the east wall. Beyond: high on the east wall of the landing.
        h.set(18, 19, 126, YELLOW).set(18, 19, 125, YELLOW);
        h.set(26, 20, 130, BLACK).set(26, 21, 130, YELLOW).set(26, 22, 130, BLACK);
        h.set(18, 20, 126, DARK).set(18, 21, 126, "minecraft:lever[face=floor,facing=north]").works(18, 21, 126, SWAP, How.FLIP);
        h.set(25, 21, 130, "minecraft:lever[face=wall,facing=west]").works(25, 21, 130, SWAP, How.FLIP);
        h.set(25, 22, 133, "minecraft:lever[face=wall,facing=west]").works(25, 22, 133, SWAP, How.FLIP);
        sign(b, 18, 20, 125, Direction.NORTH, "PULL LEVER/TO SWAP/DOORS");
        sign(b, 25, 22, 130, Direction.WEST, "SWAP DOORS");
        sign(b, 25, 23, 133, Direction.WEST, "SWAP DOORS");
        h.fill(21, 23, 133, 24, 23, 133, DTOP);                  // the hood over the reactor door
        sign(b, 24, 23, 126, Direction.NORTH, "AIRLOCK/ONE DOOR/AT A TIME");
        sign(b, 21, 23, 126, Direction.NORTH, "LAMP ON/= OPEN");
        sign(b, 20, 23, 126, Direction.NORTH, "NO SUIT?/STOP HERE/YES, YOU/LUPE");
        sign(b, 22, 23, 128, Direction.SOUTH, "WAIT HERE/THEN SWAP");
        sign(b, 22, 23, 131, Direction.NORTH, "PULL LEVER/ON YOUR LEFT");
    }

    /** Six steel doors two high in a heavy frame: hazard stripes over them and a big lamp, lit while they stand open. */
    private static void door(Kit h, int z, boolean openWhenOn) {
        for (int x = 20; x <= 25; x++) {
            String hinge = x % 2 == 0 ? "left" : "right";
            for (String half : new String[]{"lower", "upper"}) {
                int y = half.equals("lower") ? 20 : 21;
                String base = "minecraft:iron_door[facing=south,half=" + half + ",hinge=" + hinge + ",powered=false,open=";
                String off = base + !openWhenOn + "]", on = base + openWhenOn + "]";
                h.set(x, y, z, off).shows(x, y, z, SWAP, off, on);
            }
            h.set(x, 22, z, x % 2 == 0 ? YELLOW : BLACK).set(x, 23, z, IRON).set(x, 24, z, ORANGE).set(x, 25, z, DARK);
        }
        for (int x = 22; x <= 23; x++) {
            String off = openWhenOn ? DULL : FROG, on = openWhenOn ? FROG : DULL;
            h.set(x, 24, z, off).shows(x, 24, z, SWAP, off, on);
        }
    }

    // ---------------------------------------------------------------- the suit bays

    private static void bays(Builder b, Kit h) {
        for (int z = 121; z <= 133; z++) {
            h.set(9, 22, z, ORANGE).set(9, 23, z, DARK).fill(9, 24, z, 9, 25, z, PALE);
            if (z % 4 == 2) h.set(9, 24, z, VENT + "[facing=east]");
        }
        for (int z = 122; z <= 132; z += 2) h.fill(8, 22, z, 8, 23, z, DARK).fill(8, 20, z, 9, 21, z, "createdeco:industrial_iron_bars[north=false,south=false,east=true,west=true]|minecraft:iron_bars[east=true,west=true]");
        for (int i = 0; i < 7; i++) {
            int z = 121 + 2 * i;
            h.set(7, 21, z, "allclear:light_strip_warm_white[facing=east,across=false]").set(7, 20, z, i % 3 == 0 ? IRON : PALE);
            h.fill(8, 24, z, 8, 25, z + (z < 133 ? 1 : 0), PALE);
            boolean take = i == 2 || i == 4;
            suit(h, 8, 20, z, take);
            sign(b, 10, 22, z, Direction.EAST, take ? (i + 1) + "/TAKE ONE" : Integer.toString(i + 1));
            if (take) h.set(8, 19, z, FROG);
        }
        for (int z : new int[]{122, 124, 128, 130, 132}) h.fill(10, 24, z, 10, 25, z, DARK);
        sign(b, 10, 24, 127, Direction.EAST, "CLEAN SUITS/FOR WHOEVER/COMES NEXT/LUPE");
        // Geiger counters on their hooks, and what else each owner left: no two bays the same.
        h.hang(9, 21, 121, "mekanism:geiger_counter", 0);
        h.hang(9, 21, 125, "mekanism:dosimeter", 0);
        h.hang(9, 21, 131, "mekanism:geiger_counter", 0);
        h.lay(9, 20, 127, "minecraft:white_dye", 2);
        h.lay(9, 20, 131, "minecraft:paper", 1);
        named(h, 9, 20, 123, "minecraft:iron_nugget", 3, "Lucky charm, out of a boot");
        Lights.note(Kit.at(b, 8, 21, 127, Direction.SOUTH), "You checked/your seals./Good.");
        Lights.note(Kit.at(b, 8, 20, 127, Direction.SOUTH), "Now breathe/normally./Lupe");
        Lights.note(Kit.at(b, 8, 21, 133, Direction.SOUTH), "THIS IS NOT/A LARGE");
    }

    /** An armour stand in the lab's suit. Its slots are locked unless the player may take it. */
    private static void suit(Kit h, int x, int y, int z, boolean take) {
        var s = h.spot(x, y, z);
        if (!h.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        var w = h.b.world(s.getX(), s.getY(), s.getZ());
        Direction way = h.b.face(Direction.EAST);
        var stand = new net.minecraft.world.entity.decoration.ArmorStand(h.b.level().getLevel(), w.getX() + 0.5, w.getY(), w.getZ() + 0.5);
        var tag = new CompoundTag();
        stand.addAdditionalSaveData(tag);
        tag.putBoolean("ShowArms", true);
        tag.putInt("DisabledSlots", take ? 0 : 0x3F3F3F);
        stand.readAdditionalSaveData(tag);
        stand.setInvulnerable(true);
        stand.moveTo(stand.getX(), stand.getY(), stand.getZ(), way.toYRot(), 0);
        stand.setYBodyRot(way.toYRot());
        stand.setYHeadRot(way.toYRot());
        for (String id : new String[]{"mekanism:hazmat_mask", "mekanism:hazmat_gown", "mekanism:hazmat_pants", "mekanism:hazmat_boots"}) {
            var item = Kit.item(id);
            if (!item.isEmpty()) stand.setItemSlot(stand.getEquipmentSlotForItem(item), item);
        }
        h.b.level().addFreshEntity(stand);
    }

    // ---------------------------------------------------------------- bench, stall, laundry, vestibule

    private static void bench(Kit h) {
        for (int z = 124; z <= 129; z++) {
            h.set(11, 20, z, z % 2 == 0 ? "create:yellow_seat" : DLOW).set(13, 20, z, z % 2 == 1 ? "create:white_seat" : LOW);
            h.set(12, 20, z, z == 124 || z == 129 ? ORANGE : IRON);
        }
        h.set(12, 21, 124, "allclear:supply_case[facing=south]").put(12, 21, 124, "mekanism:hazmat_mask", "mekanism:hazmat_gown", "mekanism:hazmat_pants", "mekanism:hazmat_boots", "mekanism:geiger_counter");
        h.set(12, 21, 125, "minecraft:white_carpet").set(12, 21, 127, "minecraft:yellow_carpet").set(12, 21, 129, "minecraft:lantern");
        h.lay(12, 21, 126, "mekanism:geiger_counter", 1);
        named(h, 12, 21, 128, "minecraft:string", 1, "Spare lace, 1 of 2");
    }

    private static void stall(Builder b, Kit h) {
        for (int x = 11; x <= 13; x++) for (int z = 131; z <= 133; z++) h.set(x, 19, z, (x + z) % 2 == 0 ? TILE : YELLOW);
        h.set(12, 19, 132, "minecraft:iron_trapdoor[half=top]").set(12, 18, 132, BLACK);
        h.fill(14, 20, 131, 14, 22, 133, BRICK).fill(14, 21, 131, 14, 21, 133, YELLOW).fill(14, 23, 131, 14, 23, 133, DLOW);
        h.fill(12, 20, 134, 12, 23, 134, "create:copper_casing");
        h.set(12, 23, 133, "create:fluid_pipe|minecraft:lightning_rod[facing=north]").set(12, 23, 132, "minecraft:hopper[facing=down]").set(12, 24, 132, "minecraft:chain").set(12, 25, 132, "minecraft:chain");
        h.set(11, 20, 133, "minecraft:water_cauldron[level=3]").set(13, 21, 133, TOP).set(13, 22, 133, "supplementaries:jar[facing=north]");
        // The strip curtain, half drawn back.
        h.fill(11, 22, 130, 13, 22, 130, DTOP);
        h.fill(11, 20, 130, 12, 21, 130, "minecraft:white_stained_glass_pane[east=true,west=true]");
        sign(b, 13, 22, 129, Direction.NORTH, "WASH DOWN");
    }

    /** The washed suits, folded and labelled, between the stall and the airlock; and the mirror. */
    private static void laundry(Builder b, Kit h) {
        h.fill(15, 20, 133, 18, 20, 133, IRON);
        for (int x = 15; x <= 18; x++) h.set(x, 21, 133, x % 2 == 0 ? "minecraft:white_wool" : "minecraft:white_carpet").set(x, 22, 133, TOP);
        h.set(15, 23, 133, "minecraft:white_wool").set(16, 23, 133, "minecraft:yellow_carpet").set(17, 23, 133, "minecraft:white_wool").set(18, 23, 133, "supplementaries:sack");
        sign(b, 17, 20, 132, Direction.NORTH, "WASHED 24 MAY/FOR THE NEXT/SHIFT");
        // The folding table.
        h.set(16, 20, 130, DTOP).set(17, 20, 130, DTOP).set(16, 21, 130, "minecraft:white_carpet").lay(17, 21, 130, "mekanism:hazmat_gown", 1);
        h.set(15, 20, 130, "create:white_seat");
        h.set(18, 20, 131, "minecraft:cauldron").set(18, 20, 129, "create:cardboard_block").set(18, 21, 129, "minecraft:lantern");
        h.set(18, 20, 132, "minecraft:potted_fern");
        // The scratched mirror.
        h.set(19, 22, 131, "minecraft:iron_block");
        Lights.note(Kit.at(b, 18, 21, 131, Direction.WEST), "STILL HANDSOME");
        sign(b, 18, 22, 130, Direction.WEST, "MIRROR");
    }

    private static void vestibule(Builder b, Kit h) {
        Props.draw("hose-reel", Kit.at(b, 11, 20, 121, Direction.SOUTH), 1);
        Props.draw("boot-rack", Kit.at(b, 20, 20, 121, Direction.SOUTH), 0);
        Props.draw("safety-shower", Kit.at(b, 24, 20, 121, Direction.SOUTH), 2);
        Props.draw("first-aid", Kit.at(b, 26, 20, 123, Direction.WEST), 0);
        h.set(26, 20, 125, "chipped:metal_barrel[facing=west]|minecraft:cauldron").set(26, 21, 125, "minecraft:potted_dead_bush").set(26, 20, 126, "factory_blocks:metalbox|minecraft:iron_block");
        h.set(26, 22, 126, "createdeco:decal_electrical[face=wall,facing=west]").fill(20, 24, 121, 25, 24, 121, DTOP);
        h.set(13, 24, 121, DTOP).set(13, 22, 121, "create:clipboard[face=wall,facing=south]");
        sign(b, 12, 23, 121, Direction.SOUTH, "SUIT UP FIRST");
    }

    private static void sign(Builder b, int x, int y, int z, Direction out, String text) { Lights.sign(Kit.at(b, x, y, z, out), text); }

    /** A find lying on something, with its name on it. */
    private static void named(Kit p, int x, int y, int z, String item, int spin, String name) {
        var s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name));
        var f = new net.minecraft.world.entity.decoration.ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), Direction.UP);
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }

    // ---------------------------------------------------------------- the interlock's check

    /** {@code H1-doors}: as drawn and after every one of the three levers, twice, exactly one door is open. */
    public static void checks(java.util.Map<String, java.util.function.Supplier<com.tmac2k.allclear.cradle.CradleLab.Check>> to) {
        to.put("H1-doors", () -> new com.tmac2k.allclear.cradle.CradleLab.Check() {
            private final int[][] levers = {{18, 21, 126}, {25, 21, 130}, {25, 22, 133}};
            private final StringBuilder seen = new StringBuilder();
            private boolean bad;
            private net.minecraft.core.BlockPos o;

            @Override
            public void start(com.tmac2k.allclear.cradle.CradleLab lab) {
                o = lab.at.atY(0).offset(-16, 0, -112);
                var a = o.offset(6, 0, 118).subtract(lab.at);
                var z = o.offset(29, 0, 136).subtract(lab.at);
                lab.hold(a.getX(), a.getZ(), z.getX(), z.getZ());
            }

            /** 1 open, 0 shut, -1 for a door row that is half one thing and half another. */
            private int open(com.tmac2k.allclear.cradle.CradleLab lab, int z) {
                int n = 0;
                for (int x = 20; x <= 25; x++) for (int y = 20; y <= 21; y++) {
                    var s = lab.level.getBlockState(o.offset(x, y, z));
                    if (!s.is(net.minecraft.world.level.block.Blocks.IRON_DOOR)) return -1;
                    if (s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) n++;
                }
                return n == 12 ? 1 : n == 0 ? 0 : -1;
            }

            @Override
            public String tick(com.tmac2k.allclear.cradle.CradleLab lab, int t) {
                if (t == 1) {
                    for (String s : com.tmac2k.allclear.cradle.CradleControls.allOn(lab.level, "H1:")) com.tmac2k.allclear.cradle.CradleControls.turn(lab.level, s, false, net.minecraft.core.BlockPos.ZERO, null);
                    for (int cx = o.getX() + 6 >> 4; cx <= o.getX() + 29 >> 4; cx++) for (int cz = o.getZ() + 118 >> 4; cz <= o.getZ() + 136 >> 4; cz++)
                        CradleRooms.room(Builder.live(lab.level, new net.minecraft.world.level.levelgen.structure.BoundingBox(cx << 4, lab.level.getMinBuildHeight(), cz << 4, (cx << 4) + 15, lab.level.getMaxBuildHeight() - 1, (cz << 4) + 15), o, net.minecraft.world.level.block.Rotation.NONE), "H1");
                }
                if (t < 80 || t % 40 != 0) return null;
                int step = t / 40 - 2, n = open(lab, NORTH_DOOR), s = open(lab, SOUTH_DOOR);
                seen.append(' ').append(n).append('/').append(s);
                bad |= n < 0 || s < 0 || n + s != 1;
                if (step < 6) {
                    var p = o.offset(levers[step / 2][0], levers[step / 2][1], levers[step / 2][2]).subtract(lab.at);
                    lab.use(p.getX(), p.getY(), p.getZ(), Direction.UP);
                    return null;
                }
                return (bad || !seen.toString().startsWith(" 1/0 0/1") ? "FAIL" : "PASS") + " doors open north/south:" + seen;
            }
        });
    }
}
