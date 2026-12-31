package com.tmac2k.allclear.cradle.kit;

import static com.tmac2k.allclear.cradle.kit.Lights.Lamp;

import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.function.BiPredicate;
import net.minecraft.core.Direction;

/**
 * Walls, ceilings, floors and door frames (K1). A wall stands one block inside the room's box, so its recesses never meet
 * the room next door's: the skin is the back of a recess (d = -1), the lining is the wall (0), and ribs, pipes and
 * shelves stand out of it (1). Every bay has all three.
 *
 * <p>No two neighbouring bays should be the same, and no bay should be there without a reason: the room card says what
 * a wall is for.
 */
public final class Shells {
    private Shells() {}

    /** What fills a bay between two ribs. Best three to six wide. */
    public enum Bay {
        /** Plate with a lit niche. The quiet one, between two busy ones. */ PANEL,
        /** Three pipes from floor to ceiling, one with a valve. */ PIPES,
        /** A board of tools over a narrow shelf. */ TOOLS,
        /** Cables in a tray, down into a junction box. */ CABLES,
        /** A big fan behind bars. */ FAN,
        /** A window on to the mountain behind the wall. */ ROCK,
        /** Deep shelves with boxes and jars. */ SHELVES,
        /** Tall lockers with a bench rail. */ LOCKERS,
        /** Breakers, a lever and a lamp for each. */ SWITCHES,
        /** A lit notice board with a ledge. */ BOARD,
        /** Bare steel: a truss over dark plate. */ GIRDERS,
        /** Two slim tanks in a niche, with a gauge. */ TANKS,
        /** Slats that swallow sound. */ BAFFLE,
        /** A seat in the wall, a lamp over it. */ SEAT,
        /** Plants in a lit niche. */ GREEN,
        /** A screen with its keys. */ SCREEN
    }

    public enum Ceiling { BEAMS, DUCT, TRAYS, CRANE, PIPES, COFFERS, RIBS, ROCK, GRATING }

    public enum Floor { PLATE, TILES, GRATE, DECK, SLAB, RAILS, STONE }

    // ---------------------------------------------------------------- walls

    /**
     * A wall of the given bays between ribs, {@code length} long and {@code high} high, from the hand's spot to the right.
     * The bays share the length evenly.
     */
    public static void wall(Kit p, int length, int high, Style s, Bay... bays) {
        int n = bays.length;
        for (int i = 0; i < n; i++) {
            int from = 1 + i * (length - 3) / n, to = 1 + (i + 1) * (length - 3) / n;
            rib(p.to(from, 0, 0), high, s, i % 2 == 0);
            bay(p.to(from + 1, 0, 0), to - from - 1, high, s, bays[i]);
        }
        rib(p.to(length - 2, 0, 0), high, s, n % 2 == 0);
        // The very ends are plain posts: in a corner the next wall's own things stand there.
        for (int u : new int[]{0, length - 1}) p.fill(u, 0, -1, u, high - 1, 0, s.rib());
    }

    /** A post in the wall with a foot and a bracket standing out of it. */
    static void rib(Kit p, int high, Style s, boolean lit) {
        p.fill(0, 0, -1, 0, high - 1, 0, s.rib());
        p.set(0, 0, 1, s.stairs() + "[facing=north,half=bottom]").set(0, high - 1, 1, s.stairs() + "[facing=north,half=top]");
        int top = Math.min(high - 2, 4);
        if (high > 5) p.set(0, top + 1, 1, s.slab() + "[type=bottom]");
        if (lit) Lights.lamp(p.to(0, Math.min(3, high - 2), 1), Lamp.STRIP, 0);
    }

    /** One bay {@code w} wide: the hand is at its bottom left, inside the ribs. */
    public static void bay(Kit p, int w, int high, Style s, Bay bay) {
        if (w < 1) return;
        int H = Math.min(high, 6), r = w - 1, m = w / 2;
        p.fill(0, 0, -1, r, high - 1, -1, s.back()).fill(0, 1, 0, r, high - 1, 0, s.face()).fill(0, 0, 0, r, 0, 0, s.base());
        p.fill(0, H - 1, 0, r, H - 1, 0, s.colour());            // the line all bays share
        int t = H - 2;                                           // the top row of the bay's own part
        switch (bay) {
            case PANEL -> {
                p.fill(0, 1, 0, r, t, 0, s.alt()).air(Math.min(1, r), 2, 0, Math.max(r - 1, 0), Math.min(3, t), 0);
                for (int u = Math.min(1, r); u <= Math.max(r - 1, 0); u++) Lights.lamp(p.to(u, Math.min(3, t), 0), Lamp.STRIP, 0);
                p.fill(Math.min(1, r), 1, 1, Math.max(r - 1, 0), 1, 1, s.slab() + "[type=top]");
            }
            case PIPES -> {
                p.air(0, 1, 0, r, t, 0);
                for (int u = 0; u <= r; u++) {
                    if (u % 2 == 1 && w < 6 || u % 3 == 2) {
                        p.set(u, 1, 0, s.slab() + "[type=bottom]").set(u, t, 0, s.slab() + "[type=top]");
                        continue;
                    }
                    p.fill(u, 1, 0, u, t, 0, "create:glass_fluid_pipe[axis=y]|minecraft:lightning_rod[facing=up]");
                    p.set(u, u == 0 ? 2 : 3, 0, "create:copper_casing|minecraft:cut_copper").set(u, u == 0 ? 2 : 3, 1, u == 0 ? "create:orange_valve_handle[facing=south]|minecraft:lever[facing=south]" : "create:metal_bracket[facing=south]|minecraft:stone_button[facing=south]");
                }
                p.fill(0, 0, 1, r, 0, 1, s.slab() + "[type=bottom]");
            }
            case TOOLS -> {
                p.air(0, 2, 0, r, t, 0).fill(0, 2, -1, r, t, -1, "chipped:pegged_gray_concrete|minecraft:gray_concrete").fill(0, 1, 1, r, 1, 1, "allclear:hull_plate_dark_slab[type=top]");
                String[] tools = {"minecraft:iron_pickaxe", "create:wrench", "minecraft:shears", "minecraft:iron_axe", "minecraft:iron_shovel", "minecraft:brush"};
                for (int u = 0; u <= r; u++) for (int v = 2; v <= t; v++) if ((u + v) % 2 == 0) p.hang(u, v, 0, tools[(u * 2 + v) % 6], (u + v) % 4 == 0 ? 1 : 7);
                    else p.set(u, v, 0, "minecraft:tripwire_hook[facing=south]");
                p.set(0, 2, 1, "create:orange_toolbox[facing=south]|minecraft:orange_shulker_box");
                if (r > 1) p.set(r, 2, 1, "supplementaries:jar[facing=south]|minecraft:flower_pot").put(r, 2, 1, "minecraft:iron_nugget*12");
            }
            case CABLES -> {
                p.air(m, 1, 0, m, t, 0).fill(m, 1, -1, m, t, -1, s.colour());
                p.fill(m, 1, 0, m, t, 0, "minecraft:chain[axis=y]").fill(0, t, 1, r, t, 1, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
                p.set(m, 1, 1, "factory_blocks:metalbox|minecraft:gray_concrete").set(m, 2, 1, "createaddition:connector[facing=down]|minecraft:lightning_rod[facing=up]");
                if (m > 0) p.set(m - 1, 2, 1, "createdeco:decal_electrical[face=wall,facing=south]|minecraft:stone_button[facing=south]");
                if (r > m) p.air(r, 2, 0, r, 3, 0).fill(r, 2, 0, r, 3, 0, s.bars() + "");
            }
            case FAN -> {
                p.air(0, 1, 0, r, t, 0).fill(0, 1, -1, r, t, -1, s.base());
                for (int u = 0; u <= r; u++) for (int v = 1; v <= t; v++) p.set(u, v, -1, "factory_blocks:fan_four_on[facing=south]|minecraft:observer[facing=north]");
                p.fill(0, 1, 0, r, t, 0, s.bars()).fill(0, 0, 1, r, 0, 1, s.slab() + "[type=top]");
                if (r > 1) p.set(m, H - 1, 1, "createdeco:decal_warning[face=wall,facing=south]|minecraft:stone_button[facing=south]");
            }
            case ROCK -> {
                p.air(0, 1, 0, r, t, 0);
                for (int u = 0; u <= r; u++) for (int v = 1; v <= t; v++) p.set(u, v, -1, p.roll(u, v, 0, 31, 7) == 0 ? "allclear:cradlite_ore" : p.roll(u, v, 0, 32, 3) == 0 ? "minecraft:tuff" : p.roll(u, v, 0, 33, 4) == 0 ? "minecraft:cobbled_deepslate" : "minecraft:stone");
                p.fill(0, 1, 0, r, t, 0, "minecraft:glass_pane").set(m, 1, 0, "minecraft:ochre_froglight");
                p.fill(0, 1, 1, r, 1, 1, s.slab() + "[type=top]");
                p.set(r, 2, 0, s.face()).set(r, 2, 1, "farmersdelight:canvas_wall_sign[facing=south]|minecraft:birch_wall_sign[facing=south]").write(r, 2, 1, "GRANITE, SAYS/IOAN. MOSTLY.", net.minecraft.world.item.DyeColor.BLACK, false);
            }
            case SHELVES -> {
                p.air(0, 1, 0, r, t, 0);
                for (int v = 1; v <= t; v += 2) for (int u = 0; u <= r; u++) {
                    int k = p.roll(u, v, 0, 41, 6);
                    p.set(u, v, 0, k == 0 ? "chipped:metal_barrel[facing=south]" : k == 1 ? "farmersdelight:wooden_basket[facing=up]|minecraft:composter" : k == 2 ? "supplementaries:book_pile_horizontal[books=4,facing=south]|minecraft:bookshelf"
                            : k == 3 ? "supplementaries:jar[facing=south]|minecraft:decorated_pot" : k == 4 ? "allclear:supply_case[facing=south]" : "supplementaries:sack|minecraft:brown_wool");
                    if (k == 3) p.put(u, v, 0, "minecraft:glowstone_dust*6");
                    if (v + 1 <= t) p.set(u, v + 1, 0, "allclear:hull_plate_dark_slab[type=top]");
                }
                for (int u = 0; u <= r; u += 2) p.set(u, 0, 1, s.slab() + "[type=bottom]");
                if (r > 0) p.fill(0, 1, 0, 0, t, 0, s.rib()).fill(0, 0, 1, 0, t, 1, "createdeco:industrial_iron_ladder[facing=south]|minecraft:ladder[facing=south]");
            }
            case LOCKERS -> {
                p.air(0, 1, 0, r, t, 0);
                for (int u = 0; u <= r; u++) {
                    p.fill(u, 1, 0, u, t - 1, 0, "minecraft:iron_trapdoor[facing=south,open=true,half=bottom]").set(u, t, 0, s.slab() + "[type=top]");
                }
                p.set(m, 1, 0, "chipped:metal_barrel[facing=south]").fill(0, 0, 1, r, 0, 1, s.slab() + "[type=top]");
            }
            case SWITCHES -> {
                p.fill(0, 1, 0, r, t, 0, "factory_blocks:metalbox|minecraft:gray_concrete");
                p.air(m, 2, 0, m, Math.min(3, t), 0).set(m, 2, 0, "minecraft:iron_trapdoor[facing=south,open=true]");
                for (int u = 0; u <= r; u++) if (u != m) {
                    p.set(u, 2, 1, "minecraft:lever[face=wall,facing=south]");
                    Lights.lamp(p.to(u, 3, 1), Lamp.PILOT, 0);
                }
                if (t > 3) p.set(m, t, 1, "createdeco:decal_electrical[face=wall,facing=south]|minecraft:stone_button[facing=south]");
                p.fill(0, 0, 1, r, 0, 1, "minecraft:gray_carpet");
            }
            case BOARD -> {
                p.air(0, 2, 0, r, Math.min(3, t), 0).fill(0, 2, -1, r, 3, -1, s.back());
                p.set(m, 2, 0, "supplementaries:notice_board[facing=south]|minecraft:oak_planks").set(0, 3, 0, "create:clipboard[face=wall,facing=south]|minecraft:tripwire_hook[facing=south]");
                if (r > 1) p.hang(r, 2, 0, "minecraft:map", 0).hang(r, 3, 0, "minecraft:paper", 1).hang(0, 2, 0, "minecraft:paper", 7);
                for (int u = 0; u <= r; u++) p.set(u, Math.min(4, t), 1, s.slab() + "[type=bottom]");
                Lights.lamp(p.to(m, 3, 0), Lamp.STRIP, 0);
                p.fill(0, 1, 1, r, 1, 1, s.slab() + "[type=top]");
            }
            case GIRDERS -> {
                p.air(0, 1, 0, r, t, 0).fill(0, 1, -1, r, t, -1, s.base());
                for (int u : new int[]{0, r}) p.fill(u, 1, 0, u, t, 0, "create:metal_girder[axis=y]|minecraft:iron_bars");
                for (int v = 2; v <= t; v += 2) for (int u = 1; u < r; u++) p.set(u, v, 0, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
                if (r >= 2) p.fill(m, 1, 0, m, r > 2 ? 1 : t, 0, "create:metal_girder[axis=y]|minecraft:iron_bars");
                p.fill(0, 0, 1, r, 0, 1, s.slab() + "[type=bottom]");
            }
            case TANKS -> {
                p.air(0, 1, 0, r, t, 0);
                for (int u = 0; u <= r; u++) {
                    if (u % 2 == 0) for (int v = 1; v <= t; v++) p.set(u, v, 0, "create:fluid_tank[shape=window,bottom=" + (v == 1) + ",top=" + (v == t) + "]|minecraft:glass");
                    else p.fill(u, 1, 0, u, t, 0, "create:glass_fluid_pipe[axis=y]|minecraft:lightning_rod").set(u, 2, 0, "create:copper_casing|minecraft:copper_block").set(u, 2, 1, "create:copper_valve_handle[facing=south]|minecraft:lever[facing=south]");
                }
                p.fill(0, 0, 1, r, 0, 1, s.slab() + "[type=bottom]");
                p.set(0, H - 1, 1, "createdeco:decal_fluid[face=wall,facing=south]|minecraft:stone_button[facing=south]");
            }
            case BAFFLE -> {
                for (int u = 0; u <= r; u++) {
                    if (u % 2 == 0) p.air(u, 1, 0, u, t, 0).fill(u, 1, -1, u, t, -1, "allclear:cradlium_baffle|minecraft:gray_wool");
                    else p.fill(u, 1, 0, u, t, 0, "allclear:cradlium_baffle|minecraft:gray_wool").set(u, 1, 1, s.stairs() + "[facing=north,half=bottom]").set(u, t, 1, s.stairs() + "[facing=north,half=top]");
                }
            }
            case SEAT -> {
                p.air(0, 1, 0, r, t, 0).fill(0, 0, 0, r, 0, 0, "create:orange_seat|allclear:hull_plate_dark_slab").fill(0, 1, -1, r, t, -1, s.alt());
                p.fill(0, t, 0, r, t, 0, s.slab() + "[type=top]");
                Lights.lamp(p.to(m, t - 1, 0), Lamp.SCONCE, 0);
                p.set(0, 0, 0, "chipped:metal_barrel[facing=up]").set(0, 1, 0, "supplementaries:book_pile[books=2]|minecraft:candle").set(r, t - 1, 0, "minecraft:tripwire_hook[facing=south]");
            }
            case GREEN -> {
                p.air(0, 1, 0, r, t, 0).fill(0, 1, 0, r, 1, 0, "supplementaries:planter|minecraft:rooted_dirt").fill(0, 1, 1, r, 1, 1, "createdeco:industrial_iron_trapdoor[facing=south,open=true,half=bottom]");
                String[] plants = {"minecraft:fern", "minecraft:azalea", "minecraft:sweet_berry_bush[age=3]", "minecraft:oxeye_daisy", "minecraft:flowering_azalea"};
                for (int u = 0; u <= r; u++) p.set(u, 2, 0, plants[p.roll(u, 2, 0, 51, 5)]);
                p.fill(0, t, 0, r, t, 0, "minecraft:ochre_froglight").fill(0, t, 1, r, t, 1, "createdeco:industrial_iron_trapdoor[facing=south,open=true,half=top]");
            }
            case SCREEN -> {
                p.air(0, 2, 0, r, Math.min(3, t), 0).fill(0, 2, -1, r, 3, -1, "allclear:black_glossy_panel");
                p.set(m, 2, 0, "allclear:monitor[facing=south]").fill(0, 1, 1, r, 1, 1, s.stairs() + "[facing=south,half=top]");
                if (m > 0) Lights.lamp(p.to(0, 2, 0), Lamp.PILOT, 0);
                if (r > m) p.set(r, 2, 0, "bits_n_bobs:headlamp[facing=south,power=0]|minecraft:stone_button[facing=south]");
                p.fill(0, Math.min(3, t), 0, r, Math.min(3, t), 0, s.slab() + "[type=top]");
            }
        }
        if (high > H) upper(p, w, H, high, s);
    }

    /** What is over a bay in a high room: bands every five blocks, and between them a niche with bars or a duct. */
    private static void upper(Kit p, int w, int from, int high, Style s) {
        int r = w - 1;
        for (int v = from; v < high; v += 5) {
            int top = Math.min(high - 1, v + 4), k = p.roll(0, v, 0, 61, 3);
            p.fill(0, v, 1, r, v, 1, s.slab() + "[type=top]");
            if (top - v < 2) break;
            p.fill(0, top, 0, r, top, 0, s.rib());
            if (k == 0) p.air(0, v + 1, 0, r, top - 1, 0).fill(0, v + 1, 0, r, top - 1, 0, s.bars()).fill(0, v + 1, -1, r, top - 1, -1, s.base());
            else if (k == 1) {
                p.fill(0, v + 1, 0, r, top - 1, 0, s.alt()).air(w / 2, v + 1, 0, w / 2, top - 1, 0).fill(w / 2, v + 1, 0, w / 2, top - 1, 0, "create:metal_girder[axis=y]|minecraft:iron_bars");
                if (w > 3) p.set(1, v + 2, 1, "allclear:hull_vent[facing=south]");
            } else {
                p.air(0, v + 2, 0, r, v + 2, 0).fill(0, v + 2, 0, r, v + 2, 0, "minecraft:lightning_rod[facing=east]");
                if (w > 2) Lights.lamp(p.to(w / 2, v + 1, 1), Lamp.STRIP, 0);
            }
        }
    }

    // ---------------------------------------------------------------- doors

    /**
     * The frame round a doorway {@code w} wide and {@code h} high, drawn from the room: the hand is at the gap's bottom left, on
     * the lining, in a wall {@code high} high. Posts in the door's own colour, a hood with a lamp, the room's name, and a threshold.
     */
    public static void door(Kit p, int w, int h, int high, Style s, String colour, String name) {
        if (high > h + 1) p.fill(0, h + 1, 0, w - 1, high - 1, 0, s.face()).fill(0, 5, 0, w - 1, 5, 0, s.colour());
        if (high > 6) upper(p, w, 6, high, s);
        p.air(0, 0, 0, w - 1, h - 1, 0).fill(0, -1, 0, w - 1, -1, 0, colour);
        for (int u : new int[]{-1, w}) {
            p.fill(u, 0, 0, u, h, 0, s.rib()).fill(u, 1, 1, u, h - 1, 1, "create:metal_girder[axis=y]|minecraft:iron_bars").set(u, 0, 1, s.stairs() + "[facing=north,half=bottom]");
            p.set(u, h, 1, s.stairs() + "[facing=north,half=top]");
        }
        p.fill(0, h, 0, w - 1, h, 0, colour).fill(0, h, 1, w - 1, h, 1, s.slab() + "[type=top]");
        // The gap's own corners are taken off, so it is not just a hole.
        p.set(0, h - 1, 0, s.stairs() + "[facing=west,half=top]").set(w - 1, h - 1, 0, s.stairs() + "[facing=east,half=top]");
        if (w > 3) Lights.lamp(p.to(w / 2, h - 1, 0).to(0, 0, 0), Lamp.CEILING, 0);
        if (!name.isEmpty()) Lights.sign(p.to(w / 2, h + 1, 1), name);
    }

    // ---------------------------------------------------------------- ceilings

    /**
     * A ceiling. The hand is at a top corner of the open space ({@code v} = 0 the highest cell, 1 the skin); it covers {@code w}
     * along the wall and {@code l} out of it. Runs go along {@code u}, beams across. Nothing hangs lower than two blocks,
     * but for the crane's hook and the lamps.
     */
    public static void ceiling(Kit p, int w, int l, Style s, Ceiling kind) {
        int e = w - 1, f = l - 1;
        switch (kind) {
            case BEAMS -> {
                p.fill(0, 1, 0, e, 1, f, s.face());
                for (int u = 2; u <= e; u += 5) {
                    p.fill(u, 0, 0, u, 0, f, s.rib()).fill(u, -1, 0, u, -1, f, s.slab() + "[type=top]");
                    for (int d = 3; d < f; d += 6) Lights.lamp(p.to(u, -2, d), Lamp.PENDANT, 0);
                }
                for (int d = 2; d < f; d += 5) for (int u = 0; u <= e; u++) if (u % 5 != 2) p.set(u, 0, d, "minecraft:lightning_rod[facing=east]");
            }
            case DUCT -> {
                p.fill(0, 1, 0, e, 1, f, s.face());
                for (int d0 = l / 2 - 1; d0 >= 0; d0 = -1) for (int u = 0; u <= e; u++) {
                    p.fill(u, 0, d0, u, 0, d0 + 1, u % 4 == 0 ? s.rib() : "createdeco:iron_sheet_metal[axis=x]|minecraft:light_gray_concrete");
                    if (u % 4 == 2) p.set(u, -1, d0, "allclear:hull_vent[facing=down]");
                    if (u % 4 == 0) p.set(u, -1, d0, "minecraft:iron_trapdoor[half=top]").set(u, -1, d0 + 1, "minecraft:iron_trapdoor[half=top]");
                }
                for (int d = 1; d < f; d += 4) if (Math.abs(d - l / 2) > 1) for (int u = 0; u <= e; u++) {
                    if (u % 5 == 2) p.set(u, 0, d, "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight");
                    else p.set(u, 0, d, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
                }
            }
            case TRAYS -> {
                p.fill(0, 1, 0, e, 1, f, s.face());
                for (int d = 1; d <= f; d += 3) for (int u = 0; u <= e; u++) {
                    p.set(u, -1, d, "bits_n_bobs:industrial_grating_panel[facing=up]|minecraft:iron_trapdoor[half=bottom]");
                    int k = p.roll(u / 6, 0, d, 71, 3);
                    p.set(u, 0, d, u % 6 == 0 || u == e ? "factory_blocks:metalbox|minecraft:gray_concrete" : k == 0 ? "minecraft:lightning_rod[facing=east]" : k == 1 ? "create:shaft[axis=x]|minecraft:chain[axis=x]" : "minecraft:chain[axis=x]");
                }
                for (int d = 2; d < f; d += 3) for (int u = 3; u < e; u += 6) Lights.lamp(p.to(u, 0, d), Lamp.CEILING, 0);
            }
            case CRANE -> {
                p.fill(0, 1, 0, e, 1, f, s.face());
                for (int u = 0; u <= e; u += 5) p.fill(u, 0, 0, u, 0, f, "create:metal_girder[axis=z,z=true]|minecraft:iron_bars");
                for (int d : new int[]{2, f - 2}) p.fill(0, -1, d, e, -1, d, s.rib());
                int at = w / 3;
                p.fill(at, -1, 3, at, -1, f - 3, "minecraft:orange_concrete").fill(at + 1, -1, 3, at + 1, -1, f - 3, s.slab() + "[type=top]");
                p.set(at, -2, l / 2, "create:rope_pulley[axis=x]|minecraft:piston").fill(at, -3, l / 2, at, -4, l / 2, "minecraft:chain").set(at, -5, l / 2, "minecraft:grindstone[face=ceiling]");
                for (int u = 2; u < e; u += 5) for (int d = 4; d < f; d += 5) Lights.lamp(p.to(u, 0, d), Lamp.CEILING, 0);
            }
            case PIPES -> {
                p.fill(0, 1, 0, e, 1, f, s.face());
                for (int d = 1; d <= f; d += 2) for (int u = 0; u <= e; u++) {
                    int k = (d / 2) % 4;
                    if (u % 7 == 3) p.set(u, 0, d, s.rib());
                    else if (k == 0) p.set(u, 0, d, "create:glass_fluid_pipe[axis=x]|minecraft:lightning_rod[facing=east]");
                    else if (k == 1) p.set(u, 0, d, "create:metal_girder[axis=x,x=true]|minecraft:iron_bars");
                    else if (k == 2) p.set(u, 0, d, "minecraft:lightning_rod[facing=east]");
                    else p.set(u, 0, d, "minecraft:waxed_copper_block");
                }
                for (int u = 3; u <= e; u += 7) p.fill(u, 0, 0, u, 0, f, s.rib());
                for (int u = 6; u < e; u += 7) for (int d = 2; d < f; d += 4) Lights.lamp(p.to(u, 0, d), Lamp.CEILING, 0);
            }
            case COFFERS -> {
                p.fill(0, 1, 0, e, 1, f, s.alt());
                for (int u = 0; u <= e; u++) for (int d = 0; d <= f; d++) {
                    if (u % 4 == 0 || d % 4 == 0) p.set(u, 0, d, s.rib());
                    else if (u % 4 == 2 && d % 4 == 2) p.set(u, 1, d, "minecraft:ochre_froglight");
                    else if (u % 4 == 2 || d % 4 == 2) p.set(u, 0, d, s.slab() + "[type=top]");
                }
            }
            case RIBS -> {
                p.fill(0, 1, 0, e, 1, f, s.face());
                for (int u = 1; u <= e; u += 3) {
                    p.fill(u, 0, 0, u, 0, f, "allclear:hull_plate_orange").set(u, -1, 0, "allclear:hull_plate_dark_stairs[facing=north,half=top]").set(u, -1, f, "allclear:hull_plate_dark_stairs[facing=south,half=top]");
                    for (int d = 4; d < f - 1; d += 5) if ((u + d) % 2 == 0) Lights.lamp(p.to(u, -1, d), Lamp.PENDANT, 0);
                }
                for (int d = 2; d < f; d += 6) for (int u = 0; u <= e; u++) if (u % 3 != 1) p.set(u, 0, d, "allclear:hull_plate_dark_slab[type=top]");
            }
            case ROCK -> {
                for (int u = 0; u <= e; u++) for (int d = 0; d <= f; d++) {
                    double n = p.roll(u / 2, 0, d / 2, 81, 100) + p.roll(u, 0, d, 82, 40);
                    String rock = p.roll(u, 0, d, 83, 5) == 0 ? "minecraft:tuff" : p.roll(u, 1, d, 84, 4) == 0 ? "minecraft:cobbled_deepslate" : "minecraft:deepslate";
                    p.set(u, 1, d, rock);
                    if (n > 75) p.set(u, 0, d, rock);
                    if (n > 118) p.set(u, -1, d, rock);
                    else if (n > 75 && u > 1 && u < e - 1 && d > 1 && d < f - 1 && p.roll(u, 0, d, 85, 6) == 0) p.set(u, -1, d, "minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]");
                }
                for (int u = 3; u <= e; u += 6) {
                    p.fill(u, 0, 0, u, 0, f, s.rib()).set(u, -1, 0, s.stairs() + "[facing=north,half=top]").set(u, -1, f, s.stairs() + "[facing=south,half=top]");
                    for (int d = 3; d < f; d += 5) Lights.lamp(p.to(u, -1, d), Lamp.PENDANT, 1);
                }
            }
            case GRATING -> {
                p.fill(0, 1, 0, e, 1, f, s.back());
                for (int u = 0; u <= e; u++) for (int d = 0; d <= f; d++) {
                    if (u % 5 == 0) p.set(u, 0, d, s.rib());
                    else p.set(u, 0, d, "bits_n_bobs:industrial_grating_panel[facing=down]|minecraft:iron_trapdoor[half=top]");
                    if (u % 5 == 2 && d % 4 == 2) p.set(u, 1, d, "minecraft:ochre_froglight");
                    if (u % 5 == 3 && d % 4 == 0) p.set(u, 1, d, "factory_blocks:fan_on[facing=south]|minecraft:observer");
                }
            }
        }
    }

    // ---------------------------------------------------------------- floors

    /**
     * A floor {@code w} along the wall and {@code l} out of it; the hand is on the first cell over it. {@code walk} says which
     * spots (u, d) are the way through: it, the place to work and the edge are always three different blocks, with a
     * line between them.
     */
    public static void floor(Kit p, int w, int l, Style s, Floor kind, BiPredicate<Integer, Integer> walk) {
        for (int u = 0; u < w; u++) for (int d = 0; d < l; d++) {
            boolean way = walk.test(u, d), edge = u < 1 || d < 1 || u >= w - 1 || d >= l - 1;
            boolean line = !way && !edge && (walk.test(u - 1, d) || walk.test(u + 1, d) || walk.test(u, d - 1) || walk.test(u, d + 1));
            int k = p.roll(u, 0, d, 91, 12);
            String block = switch (kind) {
                case PLATE -> way ? (k == 0 ? "allclear:hull_plate_grimy|minecraft:light_gray_concrete" : s.walk()) : line ? s.colour() : edge ? s.edge() : (u + d) % 4 == 0 ? "create:industrial_iron_block|minecraft:andesite" : s.work();
                case TILES -> way ? s.walk() : line ? s.colour() : edge ? s.edge() : (u + d) % 2 == 0 ? "minecraft:quartz_bricks" : s.work();
                case GRATE -> way ? s.walk() : line || edge ? s.edge() : "GRATE";
                case DECK -> line ? "allclear:hull_plate_orange" : edge ? "allclear:hull_plate_dark" : way ? (k < 2 ? "minecraft:light_gray_concrete" : "minecraft:polished_andesite") : u % 5 == 0 ? "createdeco:industrial_iron_sheet_metal|minecraft:gray_concrete" : "minecraft:gray_concrete";
                case SLAB -> way ? s.walk() : line ? ((u + d) % 2 == 0 ? "minecraft:yellow_concrete" : "minecraft:black_concrete") : edge ? s.edge() : k < 2 ? "minecraft:andesite" : "minecraft:smooth_stone";
                case RAILS -> way ? (d % 2 == 0 ? "createdeco:industrial_iron_sheet_metal|minecraft:polished_deepslate" : "minecraft:gravel") : line ? s.colour() : edge ? "minecraft:cobbled_deepslate" : k < 4 ? "minecraft:tuff" : s.work();
                case STONE -> way ? (k < 3 ? "minecraft:coarse_dirt" : "minecraft:gravel") : edge ? "minecraft:cobbled_deepslate" : k < 4 ? "minecraft:tuff" : k < 6 ? "minecraft:andesite" : "minecraft:stone";
            };
            if (block.equals("GRATE")) {                         // a lit sump under a grating you can walk on
                p.set(u, -1, d, "create:framed_glass|minecraft:glass").set(u, -2, d, u % 4 == 2 && d % 4 == 2 ? "minecraft:ochre_froglight" : k < 5 ? "factory_blocks:small_pipes|minecraft:waxed_copper_block" : s.base());
                p.set(u, -1, d, "createdeco:iron_catwalk[bottom=false]|minecraft:glass");
            } else p.set(u, -1, d, block);
        }
    }

    // ---------------------------------------------------------------- a whole room

    /** The four hands of a box's walls, each at its bottom left as seen from inside: north, east, south, west. */
    public static Kit wallOf(Builder b, Box r, Direction side) {
        return switch (side) {
            case NORTH -> Kit.at(b, r.x0(), r.y0(), r.z0(), Direction.SOUTH);
            case EAST -> Kit.at(b, r.x1(), r.y0(), r.z0(), Direction.WEST);
            case SOUTH -> Kit.at(b, r.x1(), r.y0(), r.z1(), Direction.NORTH);
            default -> Kit.at(b, r.x0(), r.y0(), r.z1(), Direction.EAST);
        };
    }
}
