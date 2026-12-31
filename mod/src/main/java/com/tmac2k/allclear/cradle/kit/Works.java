package com.tmac2k.allclear.cradle.kit;

import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.kit.Lights.Lamp;

/** What makes a room work (K2): the trunk port, the marked square, the sample case, the glass floor, railings and stops. */
public final class Works {
    private Works() {}

    // ---------------------------------------------------------------- the trunk port

    /** How far behind the room's first cell the trunk's nearest lane runs, and how far under it. */
    public static final int LANE_D = -5, LANE_V = -2;

    /**
     * What brings one thing in from the trunk. The hand is on the room's first cell inside, over the floor, at the port's
     * column, facing into the room; the lane runs along {@code u}, five behind and two under. A brass tunnel on the lane
     * takes off what its filter names, a short belt carries it under the hall's glass, and a sloped one brings it up through
     * the wall to a depot at a table's height. The lane itself turns it all, one column beside it, where it needs a pulley:
     * at u = 1 if it runs to the {@code right} as seen from the room, else at -1. For {@link #takesOut} the other way round.
     *
     * <p>Belts must be put in whole: this is for {@code CradleSite.WHOLE}, not for a room's own drawing.
     */
    public static void bringsIn(Kit p, boolean right) {
        // Left and right of a tunnel are fixed by the compass, not by the way it is turned.
        var out = p.b.face(p.out);
        boolean left = out == net.minecraft.core.Direction.SOUTH || out == net.minecraft.core.Direction.WEST;
        p.set(0, LANE_V + 1, LANE_D, "create:brass_tunnel[axis=x,shape=" + (left ? "t_left]" : "t_right]"));
        gear(p, right ? 1 : -1);
        belt(p, 0, LANE_V, -4, "south", "horizontal", "start").set(0, LANE_V, -3, "create:belt[facing=south,slope=horizontal,part=end]");
        p.air(0, -1, -4, 0, -1, -3);
        for (int i = 0; i < 4; i++) belt(p, 0, LANE_V + i, -2 + i, "south", "upward", i == 0 ? "start" : i == 3 ? "end" : "middle").set(0, LANE_V + i + 1, -2 + i, "minecraft:air");
        p.set(0, 1, 2, "create:depot").set(0, 0, 2, "create:industrial_iron_block");
        flap(p);
    }

    /** What takes things out to the trunk: whatever is in the barrel drops on a belt that dives under the wall and joins the lane. */
    public static void takesOut(Kit p, boolean right) {
        gear(p, right ? -1 : 1);
        for (int i = 0; i < 4; i++) belt(p, 0, 1 - i, 1 - i, "north", "downward", i == 0 ? "start" : i == 3 ? "end" : "middle").set(0, 2 - i, 1 - i, "minecraft:air");
        belt(p, 0, LANE_V, -3, "north", "horizontal", "start").set(0, LANE_V, -4, "create:belt[facing=north,slope=horizontal,part=end]");
        p.air(0, -1, -4, 0, -1, -3);
        p.set(0, 2, 1, "create:chute[facing=down]").set(0, 3, 1, "minecraft:barrel[facing=south]");
        flap(p);
    }

    private static Kit belt(Kit p, int u, int v, int d, String way, String slope, String part) {
        return p.set(u, v, d, "create:belt[facing=" + way + ",slope=" + slope + ",part=" + part + "]");
    }

    /** From the lane's own turning to the two belts of a port: a shaft, a gearbox, and a chain drive on the far side. */
    private static void gear(Kit p, int u) {
        p.set(u, LANE_V, -4, "create:shaft[axis=z]").set(u, LANE_V, -3, "create:gearbox[axis=y]");
        String chain = "create:encased_chain_drive[axis=x,axis_along_first=false,part=";
        p.set(-u, LANE_V, -3, chain + "start]").set(-u, LANE_V, -2, chain + "end]");
    }

    /** Glass flaps in the hall's floor over the short belt: lift one to reach the tunnel's filter. */
    private static void flap(Kit p) {
        for (int d = -4; d <= -3; d++) p.set(0, -1, d, "create:framed_glass_trapdoor[facing=south,half=top,open=false]");
    }

    /** The room's side of a port, drawn with the room: a frame for the belt to come through, side glass, a line to follow and a sign. */
    public static void portFrame(Kit p, boolean in) { portFrame(p, in, "minecraft:yellow_concrete"); }

    /** The same with its posts in one of the room's own blocks: only the lintel and the line on the floor are yellow. */
    public static void portFrame(Kit p, boolean in, String post) {
        p.air(0, 0, -1, 0, 1, 0);
        for (int u : new int[]{-1, 1}) {
            p.fill(u, 0, 0, u, 2, 0, post).set(u, 0, 1, "minecraft:glass_pane").set(u, 1, 1, "minecraft:glass_pane");
        }
        p.set(0, 2, 0, "minecraft:yellow_concrete").fill(-1, 3, 0, 1, 3, 0, "allclear:hull_plate_dark");
        p.fill(-1, -1, 1, 1, -1, 2, "minecraft:yellow_concrete");
        Lights.sign(p.to(in ? 0 : 1, 3, 1), in ? "FROM STORE/set the filter/in the hall" : "TO STORE/put it in/the barrel");
        Lights.lamp(p.to(in ? 1 : -1, 3, 1), Lamp.PILOT, 0);
    }

    // ---------------------------------------------------------------- places for machines

    /**
     * A marked square: "a machine goes here". {@code w} by {@code l} of plate in a white line with orange corners; the hand is on
     * its corner nearest the wall. The name on the sign is the machine's.
     */
    public static void square(Kit p, int w, int l, String name) {
        for (int u = 0; u < w; u++) for (int d = 0; d < l; d++) {
            boolean side = u == 0 || u == w - 1, end = d == 0 || d == l - 1;
            p.set(u, -1, d, side && end ? "minecraft:orange_concrete" : side || end ? "minecraft:white_concrete" : "create:industrial_iron_block|minecraft:gray_concrete");
        }
        if (!name.isEmpty()) p.set(0, 0, l - 1, "farmersdelight:black_canvas_sign[rotation=0]|minecraft:dark_oak_sign[rotation=0]").write(0, 0, l - 1, name, net.minecraft.world.item.DyeColor.ORANGE, true);
    }

    /** The ends of the room's power, water and turning, in the wall behind a square: orange, blue and grey. Two wide. */
    public static void hookups(Kit p) {
        p.fill(0, 1, 0, 1, 2, 0, "allclear:hull_plate_dark").set(0, 1, 1, "createaddition:connector[facing=north]|minecraft:lightning_rod[facing=south]");
        p.set(1, 1, 0, "create:copper_casing|minecraft:copper_block").set(1, 1, 1, "create:copper_valve_handle[facing=south]|minecraft:lever[facing=south]");
        p.set(0, 2, 0, "create:andesite_encased_shaft[axis=z]|minecraft:andesite").set(0, 2, 1, "create:shaft[axis=z]|minecraft:lightning_rod[facing=south]");
        p.set(1, 2, 0, "minecraft:orange_concrete").set(1, 2, 1, "createdeco:decal_electrical[face=wall,facing=south]|minecraft:stone_button[facing=south]");
    }

    /** A small glass case on a foot that shows a thing: what goes in, or what comes out. */
    public static void sample(Kit p, String item, boolean goesIn) { sample(p, item, goesIn, true); }

    /** The same; without its lid it can be looked into from above, and past. */
    public static void sample(Kit p, String item, boolean goesIn, boolean lid) {
        p.set(0, 0, 0, goesIn ? "create:industrial_iron_block|minecraft:gray_concrete" : "create:brass_casing|minecraft:cut_copper").set(0, 1, 0, "create:framed_glass|minecraft:glass").lay(0, 1, 0, item, 0);
        if (lid) p.set(0, 2, 0, "minecraft:iron_trapdoor[half=bottom]");
        p.set(0, 0, 1, "createdeco:decal_" + (goesIn ? "right" : "up") + "[face=wall,facing=south]|minecraft:stone_button[facing=south]");
    }

    // ---------------------------------------------------------------- floors and edges

    /** A glass floor in a steel grid, with light under it. The hand is on the first cell over it. */
    public static void glassFloor(Kit p, int w, int l) {
        for (int u = 0; u < w; u++) for (int d = 0; d < l; d++) {
            boolean grid = u % 4 == 0 || d == 0 || d == l - 1;
            p.set(u, -1, d, grid ? "create:industrial_iron_block|minecraft:gray_concrete" : "create:framed_glass|minecraft:glass");
            if (!grid && u % 4 == 2 && d % 3 == 1) p.set(u, -3, d, "minecraft:ochre_froglight");
        }
    }

    /** A railing {@code length} long on the near edge of the cells it stands in, posts every third. */
    public static void railing(Kit p, int length) {
        for (int u = 0; u < length; u++) p.set(u, 0, 0, u % 3 == 0 || u == length - 1 ? "minecraft:polished_blackstone_wall|minecraft:andesite_wall" : "minecraft:iron_bars");
    }

    /** A catwalk {@code length} by {@code wide} on brackets from the wall, with a rail along its open side. The hand is on the deck's height. */
    public static void catwalk(Kit p, int length, int wide) {
        p.fill(0, 0, 0, length - 1, 0, wide - 1, "createdeco:iron_catwalk[bottom=true]|minecraft:iron_trapdoor[half=bottom]");
        for (int u = 0; u < length; u += 4) p.set(u, -1, 0, "minecraft:polished_deepslate_stairs[facing=north,half=top]");
        for (int u = 0; u < length; u++) p.set(u, 1, wide - 1, u % 4 == 0 || u == length - 1 ? "minecraft:iron_bars" : "minecraft:chain[axis=x]");
    }

    /** A drain in a wet floor: a grate over dark, with a stain round it. */
    public static void drain(Kit p) {
        p.set(0, -1, 0, "minecraft:iron_trapdoor[half=top]").set(0, -2, 0, "minecraft:black_concrete");
        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) p.set(o[0], -1, o[1], "minecraft:mossy_cobblestone");
    }

    /** Steps {@code wide} across, up {@code high} blocks towards the wall, with cheeks. The top step is at the hand. */
    public static void steps(Kit p, int wide, int high, Style s) {
        for (int i = 0; i < high; i++) for (int u = 0; u < wide; u++) {
            p.fill(u, 0, i, u, high - 2 - i, i, s.rib()).set(u, high - 1 - i, i, s.stairs() + "[facing=north,half=bottom]");
        }
        for (int i = 0; i < high; i++) p.fill(-1, 0, i, -1, high - 1 - i, i, "minecraft:iron_bars").fill(wide, 0, i, wide, high - 1 - i, i, "minecraft:iron_bars");
    }

    // ---------------------------------------------------------------- switches

    /**
     * A switch with its lamp and its name, on a plate in the wall. One click turns {@code id}; {@code shows} whatever else hangs on it.
     * Red for the room's stop, orange for all others.
     */
    public static void lever(Kit p, String id, String name, boolean stop, How how) {
        p.fill(0, 1, 0, 0, 2, 0, stop ? "minecraft:red_concrete" : "minecraft:orange_concrete").set(0, 1, 1, "minecraft:lever[face=wall,facing=south]").works(0, 1, 1, id, how);
        Lights.switched(p.to(0, 2, 1), id);
        if (!name.isEmpty()) Lights.sign(p.to(1, 1, 1), name);
    }

    /** A signal for a machine: power in that block while the switch is on. Put it beside a clutch, a lamp or a door. */
    public static void signal(Kit p, String id, String plain) { p.shows(0, 0, 0, id, plain, "minecraft:redstone_block"); }

    // ---------------------------------------------------------------- stores

    /**
     * A drawer clad in the lab's plate, its front into the room, for 1, 2 or 4 kinds of thing. The mod draws one only with facing=down and
     * its front in subfacing, and leaves an unclad framed one full of holes: always use this. A locked one keeps to its kinds when emptied.
     */
    public static void drawer(Kit p, int kinds, boolean locked, String... items) {
        // Locked from the start: the mod reads that once. A locked empty one takes nothing, so what it holds is written straight in.
        p.set(0, 0, 0, "functionalstorage:framed_" + kinds + "[facing=down,subfacing=south,locked=" + locked + "]|minecraft:barrel[facing=south]").data(0, 0, 0, t -> {
            var clad = new net.minecraft.nbt.CompoundTag();
            clad.putString("particle", "allclear:hull_plate_dark");
            clad.putString("side", "allclear:hull_plate_dark");
            clad.putString("front", "allclear:hull_plate");
            clad.putString("front_divider", "allclear:hull_plate_dark");
            t.put("framedDrawerModelData", clad);
            var all = new net.minecraft.nbt.CompoundTag();
            for (int i = 0; i < Math.min(kinds, items.length); i++) {
                var what = Kit.item(items[i]);
                if (what.isEmpty()) continue;
                var one = new net.minecraft.nbt.CompoundTag();
                one.putInt("Amount", what.getCount());
                one.put("Stack", what.copyWithCount(1).save(net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY)));
                all.put(Integer.toString(i), one);
            }
            if (!t.contains("handler")) t.put("handler", new net.minecraft.nbt.CompoundTag());
            t.getCompound("handler").put("BigItems", all);
        });
    }
}
