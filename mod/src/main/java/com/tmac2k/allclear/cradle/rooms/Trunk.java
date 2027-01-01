package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradlePlan.Kind;
import com.tmac2k.allclear.cradle.CradleSpec.Whole;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Works;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;

/**
 * X1: the trunk under the Spine's floor, and the line shafts that turn it and every Works room.
 *
 * <p>The belts are one loop, clockwise from above: east along z 114 past the north rooms, south at x 148, back west along
 * z 118 past the south rooms, north at x 10. Storage takes everything off it, and what Storage puts on comes round to
 * every other room once.
 *
 * <p>All turning comes in at one place, the Fluids Plant's shaft port (x 15, z 121), at +64 about z. A shaft that goes
 * straight through a gearbox comes out turning the other way, so behind each port's gearbox stands a second one: that way
 * all rooms of a side turn alike. From the south line over the west end to the north line, and from that corner down to
 * the first belt at -64, which is east.
 */
public final class Trunk {
    private Trunk() {}

    /** What each room asks for until a player sets something else. */
    public static final Map<String, String> ASKS = new LinkedHashMap<>();

    static {
        ASKS.put("W1", "minecraft:paper");
        ASKS.put("W2", "minecraft:andesite");
        ASKS.put("W3", "minecraft:iron_ingot");
        ASKS.put("W4", "minecraft:raw_iron");
        ASKS.put("W5", "minecraft:cobblestone");
        ASKS.put("W6", "minecraft:bucket");
        ASKS.put("W7", "minecraft:bread");
        ASKS.put("W8", "minecraft:bone_meal");
        ASKS.put("W9", "minecraft:amethyst_shard");
        ASKS.put("W10", "minecraft:redstone");
    }

    public static final int Y = 68, NORTH = 114, SOUTH = 118, SHAFT_Y = 74;
    /** Where the two lanes are geared to each other (east), and where the west end's cross belt gets its turning. */
    private static final int EAST_GEAR = 146, WEST_GEAR = 12;
    private static final int[][] NORTH_BELTS = {{10, 29}, {30, 49}, {50, 69}, {70, 89}, {90, 109}, {110, 129}, {130, 147}},
            SOUTH_BELTS = {{11, 28}, {29, 48}, {49, 68}, {69, 88}, {89, 108}, {109, 128}, {129, 148}};

    /** A room's side of the hall: its first cell inside, at the port's column, looking into the room. */
    public static Kit hand(com.tmac2k.allclear.worldgen.Builder b, CradlePlan.Port p) {
        Box room = CradlePlan.CARDS.get(p.room()).box();
        boolean north = room.z0() < 112;
        return Kit.at(b, p.gap().x0(), room.y0(), north ? room.z1() : room.z0(), north ? Direction.NORTH : Direction.SOUTH);
    }

    public static List<Whole> wholes() {
        List<Whole> all = new ArrayList<>();
        var pulleys = new TreeSet<>(List.of(NORTH * 1000 + EAST_GEAR, SOUTH * 1000 + EAST_GEAR, NORTH * 1000 + WEST_GEAR));
        for (var p : CradlePlan.PORTS) if (p.kind() == Kind.ITEMS_IN || p.kind() == Kind.ITEMS_OUT) {
            boolean north = p.gap().z0() < 116, in = p.kind() == Kind.ITEMS_IN;
            pulleys.add((north ? NORTH : SOUTH) * 1000 + p.gap().x0() + (north == in ? 1 : -1));
        }
        for (boolean north : new boolean[]{true, false}) for (int[] s : north ? NORTH_BELTS : SOUTH_BELTS) {
            int z = north ? NORTH : SOUTH, side = north ? z + 1 : z - 1;      // the chain drives keep to the middle, the ports' gears to the walls
            all.add(new Whole("lane" + z + "_" + s[0], new Box(s[0], 67, Math.min(z, side), s[1], 69, Math.max(z, side)), b -> {
                Kit k = Kit.at(b, 0, Y, 0, Direction.SOUTH);
                for (int x = s[0]; x <= s[1]; x++)
                    k.set(x, 0, z, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (x == s[0] ? "start" : x == s[1] ? "end" : pulleys.contains(z * 1000 + x) ? "pulley" : "middle") + "]");
                String chain = "create:encased_chain_drive[axis=z,axis_along_first=true,part=";
                if (s[1] < (north ? 147 : 148)) k.set(s[1], 0, side, chain + "start]");
                if (s[0] > (north ? 10 : 11)) k.set(s[0], 0, side, chain + "end]");
            }));
        }
        // The two ends: a belt across, from one lane onto the other.
        all.add(new Whole("turn_east", new Box(146, 67, 114, 148, 69, 117), b -> {
            Kit k = Kit.at(b, 0, Y, 0, Direction.SOUTH);
            k.air(148, 0, 114, 148, 0, 117);
            across(k, 148, 114);
            k.set(EAST_GEAR, 0, 115, "create:shaft[axis=z]").set(EAST_GEAR, 0, 117, "create:shaft[axis=z]");
            k.set(EAST_GEAR, 0, 116, "create:gearbox[axis=y]").set(147, 0, 116, "create:gearbox[axis=y]");
        }));
        all.add(new Whole("turn_west", new Box(10, 67, 115, 12, 69, 118), b -> {
            Kit k = Kit.at(b, 0, Y, 0, Direction.SOUTH);
            across(k, 10, 115);
            // Only the north lane turns this one: joined to both, the gears would close a ring.
            k.set(WEST_GEAR, 0, 115, "create:shaft[axis=z]").set(WEST_GEAR, 0, 116, "create:gearbox[axis=y]").set(11, 0, 116, "create:gearbox[axis=y]");
        }));
        for (var p : CradlePlan.PORTS) if (p.kind() == Kind.ITEMS_IN || p.kind() == Kind.ITEMS_OUT) {
            boolean in = p.kind() == Kind.ITEMS_IN, north = p.gap().z0() < 116;
            int x = p.gap().x0();
            all.add(new Whole("port_" + p.room() + (in ? "_in" : "_out"), new Box(x - 1, 67, north ? 107 : SOUTH, x + 1, 74, north ? NORTH : 125), b -> {
                Kit h = hand(b, p);
                // What is left of the opening: glass, to see things rise and dive.
                h.set(0, 1, -1, "create:framed_glass").set(0, 0, -2, "create:framed_glass").set(0, 1, -2, "create:framed_glass");
                if (in) Works.bringsIn(h, false);
                else Works.takesOut(h, false);
            }));
        }
        for (boolean north : new boolean[]{true, false}) all.add(new Whole(north ? "line_north" : "line_south", new Box(11, SHAFT_Y, north ? 112 : 120, 147, SHAFT_Y, north ? 112 : 120), b -> {
            int z = north ? 112 : 120;
            Kit k = Kit.at(b, 0, SHAFT_Y, 0, Direction.SOUTH);
            var boxes = new TreeSet<Integer>();
            for (var p : CradlePlan.PORTS) if (p.kind() == Kind.SHAFT && p.gap().z0() < 116 == north) {
                boxes.add(p.gap().x0());
                boxes.add(p.gap().x0() + 1);
            }
            for (int x = 11; x <= 147; x++) k.set(x, 0, z, boxes.contains(x) ? "create:gearbox[axis=y]" : "create:shaft[axis=x]");
        }));
        all.add(new Whole("line_west", new Box(10, 68, 112, 10, SHAFT_Y, 120), b -> {
            Kit k = Kit.at(b, 10, 0, 0, Direction.SOUTH);
            k.set(0, SHAFT_Y, 112, "create:gearbox[axis=y]").set(0, SHAFT_Y, 113, "create:gearbox[axis=x]").set(0, SHAFT_Y, 120, "create:gearbox[axis=y]");
            for (int z = 114; z <= 119; z++) k.set(0, SHAFT_Y, z, "create:shaft[axis=z]");
            for (int y = Y + 1; y < SHAFT_Y; y++) k.set(0, y, 113, "create:shaft[axis=y]");
            k.set(0, Y, 113, "create:gearbox[axis=x]");
        }));
        return all;
    }

    private static void across(Kit k, int x, int z0) {
        for (int i = 0; i < 4; i++) k.set(x, 0, z0 + i, "create:belt[facing=south,slope=horizontal,casing=false,part=" + (i == 0 ? "start" : i == 3 ? "end" : z0 + i == 116 ? "pulley" : "middle") + "]");
    }

    /** The tunnel that takes things off the belt for a room, in lab coordinates. */
    public static BlockPos tunnel(CradlePlan.Port p) { return hand(null, p).spot(0, Works.LANE_V + 1, Works.LANE_D); }

    /** Tells a room's tunnel what to take, once it has come to life. Storage takes all there is. False: not yet. */
    public static boolean ask(ServerLevel level, BlockPos origin, Rotation site, CradlePlan.Port p) {
        var be = level.getBlockEntity(origin.offset(tunnel(p).rotate(site)));
        if (be == null) return false;
        ItemStack what = ItemStack.EMPTY;
        if (ASKS.containsKey(p.room())) what = Kit.item(ASKS.get(p.room()));
        else try {
            // "Everything but a barrier": a filter with nothing in it counts as no filter, and lets half go by.
            var tag = net.minecraft.nbt.TagParser.parseTag("{id:\"create:filter\",count:1,components:{\"create:filter_items_blacklist\":1b,\"create:filter_items\":[{slot:0,item:{id:\"minecraft:barrier\",count:1}}]}}");
            what = ItemStack.parse(level.registryAccess(), tag).orElse(ItemStack.EMPTY);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        if (what.isEmpty()) return true;                        // no Create here
        try {
            var type = Class.forName("com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour").getField("TYPE");
            var get = java.util.Arrays.stream(be.getClass().getMethods()).filter(m -> m.getName().equals("getBehaviour")).findFirst().orElseThrow();
            Object all = get.invoke(be, type.get(null));
            return all != null && (boolean) all.getClass().getMethod("setFilter", Direction.class, ItemStack.class).invoke(all, site.rotate(hand(null, p).out), what);
        } catch (ReflectiveOperationException e) {
            com.tmac2k.allclear.AllClear.LOGGER.warn("CRADLE-01: {}'s port can't be told what to take", p.room(), e);
            return true;
        }
    }
}
