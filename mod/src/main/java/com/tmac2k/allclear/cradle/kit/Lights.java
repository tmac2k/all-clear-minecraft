package com.tmac2k.allclear.cradle.kit;

import net.minecraft.world.item.DyeColor;

/**
 * Every light and sign in the lab (K4). Two colours only: warm white to see by, orange to be led by. Cyan and green
 * belong to others. One lettering: warm letters that glow on a black board. Handwriting is black on plain canvas.
 */
public final class Lights {
    private Lights() {}

    public enum Lamp {
        /** A strip let into a wall. */ STRIP,
        /** The same in orange: a line to follow. */ GUIDE,
        /** A caged bulb on a wall: work places. */ BULKHEAD,
        /** A wall lamp with a warm shade: rooms people lived in. */ SCONCE,
        /** A lantern on a bracket: old corners. */ LANTERN,
        /** A lamp hung on a chain, for a pool of light on a desk. */ PENDANT,
        /** A broad ceiling light: general light in a work room. */ CEILING,
        /** Two lamps on a stand, for a dark cavern. */ STAND,
        /** A small amber lamp that says "running". */ PILOT,
        /** A candle holder or desk lamp. */ DESK
    }

    /**
     * A lamp at the hand's spot: on the wall behind it, under the block over it, or on the floor, as its kind has it.
     * {@code drop} is the length of a pendant's chain.
     */
    public static void lamp(Kit p, Lamp k, int drop) {
        switch (k) {
            case STRIP -> p.set(0, 0, 0, "allclear:light_strip_warm_white[facing=south,across=true]");
            case GUIDE -> p.set(0, 0, 0, "allclear:light_strip_orange[facing=south,across=true]");
            case BULKHEAD -> p.set(0, 0, 0, "createdeco:yellow_industrial_iron_lamp[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
            case SCONCE -> p.set(0, 0, 0, "mcwlights:square_wall_lamp[facing=south,lit=true,dye_color=orange]|minecraft:wall_torch[facing=south]");
            case LANTERN -> p.set(0, 0, 0, "amendments:wall_lantern[facing=south,attachment=wall,lit=true,light_level=15]|minecraft:lantern");
            case PENDANT -> {
                for (int i = 0; i < drop; i++) p.set(0, -i, 0, "minecraft:chain");
                p.set(0, -drop, 0, "minecraft:lantern[hanging=true]");
            }
            case CEILING -> p.set(0, 0, 0, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
            case STAND -> {
                p.set(0, 0, 0, "minecraft:iron_trapdoor[half=bottom]").set(0, 1, 0, "minecraft:iron_bars").set(0, 2, 0, "create:industrial_iron_block|minecraft:gray_concrete");
                p.set(-1, 2, 0, "createdeco:yellow_industrial_iron_lamp[facing=west,lit=true,inverted=true]|minecraft:lantern").set(1, 2, 0, "createdeco:yellow_industrial_iron_lamp[facing=east,lit=true,inverted=true]|minecraft:lantern");
                p.set(0, 3, 0, "minecraft:lightning_rod[facing=up]");
            }
            case PILOT -> p.set(0, 0, 0, "simplylight:lightbulb_orange[facing=south]|minecraft:redstone_wall_torch[facing=south]");
            case DESK -> p.set(0, 0, 0, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        }
    }

    /** The lab's own sign on a wall: up to four lines split by /, 15 letters each. */
    public static void sign(Kit p, String text) {
        p.set(0, 0, 0, "farmersdelight:black_canvas_wall_sign[facing=south]|minecraft:dark_oak_wall_sign[facing=south]").write(0, 0, 0, text, DyeColor.ORANGE, true);
    }

    /** Something a person wrote: black on plain canvas, never glowing. */
    public static void note(Kit p, String text) {
        p.set(0, 0, 0, "farmersdelight:canvas_wall_sign[facing=south]|minecraft:birch_wall_sign[facing=south]").write(0, 0, 0, text, DyeColor.BLACK, false);
    }

    private static final String[][] FIGURE = {
            {"###", "#.#", "#.#", "#.#", "###"}, {".#.", "##.", ".#.", ".#.", "###"}, {"###", "..#", "###", "#..", "###"}, {"###", "..#", ".##", "..#", "###"}, {"#.#", "#.#", "###", "..#", "..#"},
            {"###", "#..", "###", "..#", "###"}, {"###", "#..", "###", "#.#", "###"}, {"###", "..#", "..#", "..#", "..#"}, {"###", "#.#", "###", "#.#", "###"}, {"###", "#.#", "###", "..#", "###"}};

    /** A number in figures five blocks high, let into the wall face in one block. The hand is at its bottom left; each figure is four wide with its gap. */
    public static void number(Kit p, int number, String block) {
        String all = Integer.toString(number);
        for (int i = 0; i < all.length(); i++) {
            String[] f = FIGURE[all.charAt(i) - '0'];
            for (int r = 0; r < 5; r++) for (int c = 0; c < 3; c++) if (f[r].charAt(c) == '#') p.set(i * 4 + c, 4 - r, 0, block);
        }
    }

    /** An arrow strip to follow along a wall, every third block lit. {@code length} blocks. */
    public static void guide(Kit p, int length) {
        for (int u = 0; u < length; u++) if (u % 3 == 1) lamp(p.to(u, 0, 0), Lamp.GUIDE, 0);
    }

    /** A lamp any switch can turn: dark until {@code id} is on. */
    public static void switched(Kit p, String id) {
        p.shows(0, 0, 0, id, "createdeco:yellow_industrial_iron_lamp[facing=south,lit=false,inverted=false]|minecraft:redstone_lamp[lit=false]", "createdeco:yellow_industrial_iron_lamp[facing=south,lit=true,inverted=true]|minecraft:ochre_froglight");
    }
}
