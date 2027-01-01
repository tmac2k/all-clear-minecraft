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
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;

/**
 * H4, Turbine Hall. Its card is in docs/cradle/rooms.md. From the door, looking south: the turbine inside a tall
 * orange cage, the stair tower winding up round it, the crane over it. Pipes west, the Battery Room's glass east.
 */
public final class TurbineHall {
    private static final String PALE = "allclear:hull_plate|minecraft:white_concrete", DARK = "allclear:hull_plate_dark", ORANGE = "allclear:hull_plate_orange",
            IRON = "create:industrial_iron_block", GIRDER = "create:metal_girder", DTOP = "allclear:hull_plate_dark_slab[type=top]", DSTAIR = "allclear:hull_plate_dark_stairs",
            VENT = "allclear:hull_vent", WARM = "allclear:light_strip_warm_white", FROG = "minecraft:ochre_froglight", BARS = "createdeco:industrial_iron_bars|minecraft:iron_bars",
            GLASS = "connectedglass:borderless_glass|minecraft:glass", CEIL = "oritech:ceiling_light[face=ceiling,facing=south]|minecraft:ochre_froglight",
            GRATE = "bits_n_bobs:industrial_grating|minecraft:iron_block", COPPER = "create:copper_casing", LAG = "minecraft:quartz_pillar",
            HOT = "create:copper_shingles|minecraft:copper_block", VALVE = "create:copper_valve_handle[facing=up]|minecraft:lever[face=floor]";
    private static final String WHISTLE = "H4:whistle";

    public static final CradleSpec SPEC = new CradleSpec()
            .hero(79, 28, 140)
            .clear(76, 20, 121, 82, 23, 132, "the way from the door to the base")
            .clear(73, 20, 122, 86, 23, 131, "room to bring turbine parts in and lay them out")
            .clear(86, 20, 124, 89, 23, 141, "the walk along the Battery Room's glass")
            .clear(75, 20, 143, 86, 23, 147, "the walk behind the base")
            .clear(76, 20, 133, 82, 34, 139, "the turbine: it is put in whole, after the rooms")
            .target("turbine", 79, 20, 131).target("whistle lever", 73, 20, 123).target("west gallery", 68, 29, 130).target("south gallery", 84, 29, 149)
            .target("top landing", 84, 35, 131).target("front flight", 78, 29, 131).target("workshop", 70, 20, 124).target("warm pipe", 88, 20, 145).target("glass", 90, 20, 129)
            .then(WHISTLE, (level, at, on, player) -> { if (on) blow(level, at); })
            .view("tower", 89, 20, 123, 76, 27, 138).view("gallery", 68, 29, 147, 82, 28, 134);

    private TurbineHall() {}

    public static void build(Builder b, CradlePlan.Card card) {
        Box r = card.box();
        CradleRooms.box(b, r.x0() - 1, r.y0() - 2, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state(DARK));
        CradleRooms.box(b, r.x0(), r.y0(), r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
        Kit h = Kit.at(b, 0, 0, 0, Direction.SOUTH);                 // the lab's own coordinates
        floor(h);
        ceiling(h);
        walls(b, h);
        pipes(h);
        tower(b, h);
        gallery(h);
        front(b, h);
        crane(h);
        corners(b, h);
        finds(b, h);
    }

    /** The whistle is on the hot pipe, a long way from its lever: both puff, so it is heard and seen. */
    private static void blow(ServerLevel level, BlockPos lever) {
        // The lever stands at lab (73,21,122), the whistle at (68,24,142): turned with the site, found by looking.
        BlockPos at = lever;
        for (BlockPos p : BlockPos.betweenClosed(lever.offset(-22, 0, -22), lever.offset(22, 4, 22)))
            if (level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LIGHTNING_ROD)) { at = p.immutable(); break; }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 30, 0.2, 0.4, 0.2, 0.02);
        level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 60, 0.3, 0.6, 0.3, 0.05);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 3F, 1.6F);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, 3F, 1.2F);
        level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1F, 1.9F);
    }

    // ---------------------------------------------------------------- floor and roof

    private static void floor(Kit h) {
        for (int x = 66; x <= 92; x++) for (int z = 121; z <= 151; z++) {
            boolean edge = x == 66 || x == 92 || z == 121 || z == 151;
            String s = edge ? "minecraft:polished_blackstone" : "minecraft:polished_andesite";
            if (z <= 131 && x >= 77 && x <= 81) s = "minecraft:light_gray_concrete";
            if (z <= 131 && (x == 76 || x == 82)) s = "minecraft:orange_concrete";
            h.set(x, 19, z, s);
        }

        for (int z = 125; z <= 129; z += 4) h.set(79, 19, z, FROG);
        for (int x = 76; x <= 82; x += 3) h.set(x, 19, 146, FROG);
        // Two grating channels, lit from below.
        for (int x : new int[]{72, 87}) for (int z = 123; z <= 149; z++) {
            h.set(x, 19, z, GRATE).set(x, 18, z, z % 4 == 0 ? FROG : DARK);
        }
        // The base: gray inside an orange line, and a hazard border with lamps in it.
        h.fill(76, 19, 133, 82, 19, 139, "minecraft:orange_concrete").fill(77, 19, 134, 81, 19, 138, "minecraft:gray_concrete");
        for (int x = 75; x <= 83; x++) for (int z = 132; z <= 140; z++) {
            if (x != 75 && x != 83 && z != 132 && z != 140) continue;
            h.set(x, 19, z, (x + z) % 2 == 0 ? FROG : "minecraft:black_concrete");
        }
    }

    private static void ceiling(Kit h) {
        h.fill(66, 39, 121, 92, 39, 151, PALE);
        for (int x : new int[]{73, 79, 85}) h.fill(x, 38, 121, x, 38, 151, DARK);
        for (int z : new int[]{123, 129, 135, 141, 147}) h.fill(66, 38, z, 92, 38, z, ORANGE);
        for (int x : new int[]{70, 82, 88}) for (int z : new int[]{126, 138, 150}) h.set(x, 38, z, CEIL);
        for (int x : new int[]{76}) for (int z : new int[]{132, 144}) h.set(x, 38, z, CEIL);
    }

    // ---------------------------------------------------------------- walls, on three heights

    private static void walls(Builder b, Kit h) {
        // North: the door, the lever, the tallies.
        Kit n = Kit.at(b, 66, 20, 121, Direction.SOUTH);                       // u = x - 66
        plain(n, 27);
        Shells.bay(n.to(6, 0, 0), 4, 7, Style.HOT, Bay.PANEL);
        Shells.bay(n.to(17, 0, 0), 4, 7, Style.HOT, Bay.BOARD);
        upper(n, 2, 3, 0);
        upper(n, 6, 4, 1);
        upper(n, 17, 4, 2);
        upper(n, 22, 3, 0);
        for (int u : new int[]{1, 5, 10, 16, 21, 25}) rib(n, u);
        Shells.door(n.to(11, 0, 0), 5, 4, 12, Style.HOT, "minecraft:orange_concrete", "TURBINE HALL");
        upper(n, 11, 5, 1);
        // South, behind the base.
        Kit s = Kit.at(b, 92, 20, 151, Direction.NORTH);                       // u = 92 - x
        plain(s, 27);
        Bay[] low = {Bay.CABLES, Bay.GIRDERS, Bay.SHELVES, Bay.PIPES};
        for (int i = 0; i < 4; i++) {
            Shells.bay(s.to(2 + 6 * i, 0, 0), 5, 7, Style.HOT, low[i]);
            upper(s, 2 + 6 * i, 5, i % 3);
        }
        for (int u : new int[]{1, 7, 13, 19, 25}) rib(s, u);
        h.fill(73, 20, 151, 87, 23, 151, PALE).fill(73, 20, 151, 87, 20, 151, DARK).fill(73, 23, 151, 87, 23, 151, IRON);
        // West, the steam side.
        Kit w = Kit.at(b, 66, 20, 151, Direction.EAST);                        // u = 151 - z
        plain(w, 31);
        Bay[] west = {Bay.TANKS, Bay.FAN, Bay.PIPES, Bay.TOOLS};
        for (int i = 0; i < 4; i++) {
            Shells.bay(w.to(2 + 7 * i, 0, 0), 6, 7, Style.HOT, west[i]);
            upper(w, 2 + 7 * i, 6, (i + 1) % 3);
        }
        for (int u : new int[]{1, 8, 15, 22, 29}) rib(w, u);
        // East: the Battery Room's glass, then two bays.
        Kit e = Kit.at(b, 92, 20, 121, Direction.WEST);                        // u = z - 121
        plain(e, 31);
        Shells.bay(e.to(15, 0, 0), 7, 7, Style.HOT, Bay.SWITCHES);
        Shells.bay(e.to(23, 0, 0), 6, 7, Style.HOT, Bay.FAN);
        upper(e, 3, 11, 2);
        upper(e, 15, 7, 1);
        upper(e, 23, 6, 0);
        for (int u : new int[]{2, 14, 22, 29}) rib(e, u);
        // No gallery on this side or the door side: a cornice and a lagged main give the middle height its depth.
        h.fill(91, 29, 122, 91, 29, 150, DSTAIR + "[facing=east,half=top]").fill(91, 33, 122, 91, 33, 150, COPPER);
        h.fill(67, 29, 122, 91, 29, 122, DSTAIR + "[facing=north,half=top]").fill(67, 33, 122, 90, 33, 122, COPPER);
        for (int z = 125; z <= 145; z += 4) h.set(91, 30, z, "minecraft:lantern").set(91, 33, z, IRON);
        h.fill(92, 21, 123, 92, 28, 135, ORANGE);
        h.fill(92, 22, 124, 92, 27, 134, GLASS).fill(93, 22, 124, 93, 27, 134, GLASS).fill(92, 22, 127, 92, 27, 127, IRON).fill(92, 22, 131, 92, 27, 131, IRON).fill(92, 25, 124, 92, 25, 134, IRON);
        h.fill(92, 29, 127, 92, 29, 131, WARM + "[facing=west,across=false]");
    }

    private static void plain(Kit p, int length) {
        p.fill(0, 0, 0, length - 1, 18, 0, PALE).fill(0, 0, 0, length - 1, 0, 0, DARK);
        p.fill(0, 7, 0, length - 1, 7, 0, ORANGE).fill(0, 8, 0, length - 1, 8, 0, PALE).fill(0, 17, 0, length - 1, 17, 0, IRON);
        for (int u = 2; u < length - 1; u += 3) p.set(u, 18, 0, VENT + "[facing=south]");
        for (int u : new int[]{0, length - 1}) p.fill(u, 0, 0, u, 18, 0, ORANGE);
    }

    /** A pilaster the whole height, with a lamp at each of the three levels. */
    private static void rib(Kit p, int u) {
        p.fill(u, 0, 0, u, 18, 0, ORANGE).set(u, 0, 1, DSTAIR + "[facing=north,half=bottom]");
        for (int v : new int[]{3, 12, 16}) p.set(u, v, 1, WARM + "[facing=south,across=true]");
        p.set(u, 18, 1, DSTAIR + "[facing=north,half=top]").set(u, 7, 1, DSTAIR + "[facing=north,half=top]");
    }

    /** The top tier, flat on the wall: a vent field, a pale window of light, or a pair of risers. */
    private static void upper(Kit p, int u, int w, int kind) {
        int a = u, z = u + w - 1;
        p.fill(a, 10, 0, z, 10, 0, DARK).fill(a, 15, 0, z, 15, 0, DARK);
        if (kind == 0) {
            p.fill(a, 11, 0, z, 14, 0, PALE);
            for (int x = a; x <= z; x += 2) p.fill(x, 12, 0, x, 13, 0, VENT + "[facing=south]");
        } else if (kind == 1) {
            p.fill(a, 11, 0, z, 14, 0, PALE);
            p.fill(a + 1, 12, 0, z - 1, 13, 0, "create:industrial_iron_window|minecraft:iron_bars");
            p.fill(a + 1, 14, 0, z - 1, 14, 0, "allclear:light_strip_orange[facing=south,across=true]");
        } else {
            for (int x = a; x <= z; x += 3) p.fill(x, 9, 0, x, 16, 0, COPPER).set(x, 13, 0, IRON);
            for (int x = a + 1; x <= z; x += 3) p.fill(x, 11, 0, x, 14, 0, GIRDER + "[axis=y]");
        }
    }

    // ---------------------------------------------------------------- the pipes

    /** The beds the steam main and the water main lie on, from the west wall round to the turbine (the pipes themselves are {@link Plant}'s), and a third hung overhead. */
    private static void pipes(Kit h) {
        h.fill(67, 20, 135, 68, 20, 150, LAG + "[axis=z]").fill(69, 20, 135, 74, 20, 136, LAG + "[axis=x]");
        h.fill(69, 20, 138, 70, 20, 150, HOT).fill(71, 20, 138, 74, 20, 139, HOT);
        for (int z : new int[]{138, 143, 148}) h.fill(67, 20, z, 68, 20, z, IRON).set(67, 21, z, IRON);
        for (int z : new int[]{141, 145}) h.fill(69, 20, z, 70, 20, z, IRON);
        h.fill(67, 20, 135, 68, 20, 136, IRON).set(67, 21, 135, IRON).fill(69, 20, 138, 70, 20, 138, IRON).fill(74, 20, 135, 74, 20, 136, IRON);
        h.set(67, 22, 143, VALVE).set(73, 21, 135, VALVE).set(72, 21, 139, "create:stressometer[facing=up]|minecraft:lantern");
        sign(h.b, 69, 20, 134, Direction.NORTH, "STEAM IN");
        // The whistle, up off the steam main, and the lamp that shows it blowing.
        h.fill(67, 21, 142, 67, 22, 142, IRON).fill(68, 22, 142, 68, 23, 142, "create:fluid_pipe|minecraft:iron_bars").set(68, 24, 142, "minecraft:lightning_rod[facing=up]");
        h.shows(67, 22, 138, WHISTLE, "createdeco:yellow_industrial_iron_lamp[facing=up,lit=false,inverted=false]|minecraft:redstone_lamp[lit=false]",
                "createdeco:yellow_industrial_iron_lamp[facing=up,lit=true,inverted=true]|minecraft:ochre_froglight");
        // Overhead, two wide, on hangers from the gallery.
        h.fill(71, 25, 149, 91, 25, 150, LAG + "[axis=x]");
        for (int x = 74; x <= 91; x += 5) h.fill(x, 25, 149, x, 25, 150, COPPER).fill(x, 26, 149, x, 27, 149, "minecraft:chain");
    }

    // ---------------------------------------------------------------- the base and its stair tower

    private static void tower(Builder b, Kit h) {
        for (int x : new int[]{75, 83}) for (int z : new int[]{132, 140}) {
            h.fill(x, 20, z, x, 35, z, ORANGE);
            for (int y : new int[]{20, 23, 27, 31, 35}) h.set(x, y, z, y == 20 || y == 31 ? FROG : IRON);
        }
        for (int z : new int[]{132, 140}) h.fill(76, 31, z, 82, 31, z, ORANGE).fill(76, 32, z, 82, 32, z, VENT + "[facing=" + (z == 132 ? "north" : "south") + "]");
        // The crown: where the turbine's head will be.
        for (int y : new int[]{35, 36}) {
            String s = y == 35 ? ORANGE : VENT + "[facing=north]";
            h.fill(76, y, 132, 82, y, 132, s).fill(76, y, 140, 82, y, 140, y == 35 ? ORANGE : VENT + "[facing=south]");
            h.fill(75, y, 133, 75, y, 139, y == 35 ? ORANGE : VENT + "[facing=west]").fill(83, y, 133, 83, y, 139, y == 35 ? ORANGE : VENT + "[facing=east]");
        }
        for (int x : new int[]{77, 81}) h.set(x, 35, 132, FROG).set(x, 35, 140, FROG);
        for (int x : new int[]{75, 83}) for (int z : new int[]{132, 140}) h.set(x, 36, z, IRON).set(x, 37, z, "minecraft:lantern");
        // Its name, on the front post and under the crown.
        sign(b, 75, 21, 131, Direction.NORTH, "TURBINE");
        sign(b, 83, 21, 131, Direction.NORTH, "TURBINE");
        h.fill(77, 34, 132, 81, 34, 132, IRON);
        sign(b, 79, 34, 131, Direction.NORTH, "TURBINE");
        // Flight 1: west side, going south, up to the gallery's height.
        for (int i = 0; i < 9; i++) step(h, 74, 20 + i, 132 + i, -1, 0, "south");
        // Flight 2: south side, going east, three up and then level.
        for (int i = 0; i < 3; i++) step(h, 75 + i, 29 + i, 141, 0, 1, "east");
        for (int x = 78; x <= 83; x++) walk(h, x, 31, 141, 0, 1);
        // Flight 3: east side, going north.
        for (int i = 0; i < 3; i++) step(h, 84, 32 + i, 140 - i, 1, 0, "north");
        for (int z = 132; z <= 137; z++) walk(h, 84, 34, z, 1, 0);
        // The three landings, each with a rail, a gauge, a lamp and a leg.
        landing(h, 73, 28, 141);
        h.fill(73, 29, 141, 73, 29, 142, BARS).set(73, 30, 142, "minecraft:lantern");
        h.set(73, 29, 141, "create:stressometer[facing=up]|minecraft:iron_bars").fill(73, 20, 142, 73, 27, 142, GIRDER + "[axis=y]");
        landing(h, 84, 31, 141);
        h.fill(85, 32, 141, 85, 32, 142, BARS).set(84, 32, 142, BARS).set(85, 33, 142, "minecraft:lantern");
        h.set(85, 32, 141, "create:speedometer[facing=up]|minecraft:iron_bars").fill(85, 20, 142, 85, 30, 142, GIRDER + "[axis=y]");
        landing(h, 84, 34, 130);
        h.fill(85, 35, 130, 85, 35, 131, BARS).set(84, 35, 130, BARS).fill(85, 36, 130, 85, 37, 131, "minecraft:chain[axis=y]");
        h.set(85, 35, 131, "create:stressometer[facing=up]|minecraft:iron_bars");
    }

    /** One step, a block under it to hold the next, and outward of it the stringer and rail. */
    private static void step(Kit h, int x, int y, int z, int ox, int oz, String up) {
        h.set(x, y, z, DSTAIR + "[facing=" + up + ",half=bottom]");
        if (y > 20) h.set(x, y - 1, z, DARK);
        h.set(x + ox, y, z + oz, ORANGE);
        if (y > 20) h.set(x + ox, y - 1, z + oz, DARK);
        h.set(x + ox, y + 1, z + oz, BARS);
    }

    private static void walk(Kit h, int x, int y, int z, int ox, int oz) {
        h.set(x, y, z, DTOP).set(x + ox, y, z + oz, ORANGE).set(x + ox, y + 1, z + oz, BARS);
        if ((x + z) % 3 == 0) h.set(x + ox, y, z + oz, FROG);
    }

    private static void landing(Kit h, int x, int y, int z) {
        h.fill(x, y, z, x + 1, y, z + 1, DARK).set(x + (x < 79 ? 0 : 1), y, z + (z < 136 ? 0 : 1), FROG);
    }

    // ---------------------------------------------------------------- the steam gallery

    private static void gallery(Kit h) {
        h.fill(67, 28, 122, 69, 28, 150, DTOP).fill(67, 28, 148, 91, 28, 150, DTOP);
        h.fill(73, 28, 143, 74, 28, 147, DTOP).fill(72, 28, 143, 72, 28, 147, ORANGE).fill(75, 28, 143, 75, 28, 147, ORANGE);
        for (int z = 122; z <= 147; z++) h.set(69, 28, z, z % 5 == 0 ? FROG : ORANGE).set(69, 29, z, BARS);
        for (int x = 69; x <= 91; x++) {
            if (x == 73 || x == 74) continue;
            h.set(x, 28, 148, x % 5 == 0 ? FROG : ORANGE).set(x, 29, 148, BARS);
        }
        h.fill(72, 29, 143, 72, 29, 147, BARS).fill(75, 29, 143, 75, 29, 147, BARS);
        for (int z = 123; z <= 148; z += 5) h.set(67, 27, z, DSTAIR + "[facing=west,half=top]");
        for (int x = 72; x <= 88; x += 8) h.set(x, 27, 150, DSTAIR + "[facing=south,half=top]");
        // Wall strips at head height, so the round can read its gauges.
        for (int z = 124; z <= 148; z += 4) h.set(67, 30, z, WARM + "[facing=east,across=true]");
        for (int x = 71; x <= 91; x += 4) h.set(x, 30, 150, WARM + "[facing=north,across=true]");
        // What a morning round leaves on a gallery.
        h.set(67, 29, 126, "create:fluid_tank|minecraft:iron_block").set(67, 29, 138, "minecraft:lantern").set(67, 29, 143, "allclear:supply_case[facing=east]");
        h.set(86, 29, 150, "create:fluid_tank|minecraft:iron_block").set(79, 29, 150, "allclear:supply_case[facing=north]").set(91, 29, 149, "minecraft:lantern");
    }

    /** One straight flight across the front of the cage, floor to top landing: high over the walk, so the way under stays free. */
    private static void front(Builder b, Kit h) {
        for (int i = 0; i <= 14; i++) {
            int x = 70 + i, y = 20 + i;
            h.fill(x, y, 130, x, y, 131, DSTAIR + "[facing=east,half=bottom]");
            if (i > 0) h.fill(x, y - 1, 130, x, y - 1, 131, DSTAIR + "[facing=west,half=top]");
            h.set(x, y, 129, i % 4 == 2 ? FROG : "minecraft:yellow_concrete").set(x, y + 1, 129, BARS);
            // The far rail, clear of the cage's posts and crown.
            for (int v = y; v <= y + 1; v++)
                if (x != 75 && x != 83 && !(x >= 76 && x <= 82 && (v == 31 || v == 32))) h.set(x, v, 132, BARS);
        }
        h.air(84, 35, 130, 84, 35, 131);                               // the top landing's rail opens to the flight
        h.fill(75, 27, 129, 75, 37, 129, "minecraft:chain[axis=y]").fill(81, 33, 129, 81, 37, 129, "minecraft:chain[axis=y]");
        // The foot, beside the first step and facing the door.
        h.fill(71, 20, 128, 71, 22, 128, ORANGE).set(71, 23, 128, FROG).set(70, 19, 128, FROG).set(70, 19, 129, FROG);
        sign(b, 71, 22, 127, Direction.NORTH, "UP THE TOWER");
    }

    // ---------------------------------------------------------------- the crane

    private static void crane(Kit h) {
        h.fill(67, 37, 122, 67, 37, 150, DARK).fill(91, 37, 122, 91, 37, 150, DARK);
        h.fill(68, 37, 136, 90, 37, 136, "minecraft:yellow_concrete").fill(67, 37, 136, 67, 37, 136, IRON).set(91, 37, 136, IRON);
        h.fill(78, 36, 136, 80, 36, 136, IRON);
        h.set(79, 35, 136, "minecraft:iron_trapdoor[half=top]");
    }

    // ---------------------------------------------------------------- the corners

    private static void corners(Builder b, Kit h) {
        // Workshop, north-west.
        Props.draw("workbench", Kit.at(b, 68, 20, 122, Direction.SOUTH), 1);
        Props.draw("parts-bins", Kit.at(b, 67, 20, 126, Direction.EAST), 1);
        Props.draw("tool-cart", Kit.at(b, 69, 20, 126, Direction.SOUTH), 2);
        h.set(71, 20, 124, "create:orange_seat").set(71, 20, 123, "allclear:supply_case[facing=south]");
        // The spare rotor, lying in its cradle.
        for (int z : new int[]{128, 131}) h.fill(67, 20, z, 69, 20, z, ORANGE).set(67, 21, z, DSTAIR + "[facing=west]").set(69, 21, z, DSTAIR + "[facing=east]").set(68, 21, z, IRON);
        h.fill(68, 21, 127, 68, 21, 131, "create:shaft[axis=z]|minecraft:iron_block").set(68, 21, 128, IRON).set(68, 21, 131, IRON);
        for (int z : new int[]{129, 130}) {
            h.set(68, 21, z, "create:industrial_iron_block|minecraft:gray_concrete");
            h.set(67, 21, z, "minecraft:iron_trapdoor[half=top]").set(69, 21, z, "minecraft:iron_trapdoor[half=top]");
            h.set(68, 22, z, "minecraft:iron_trapdoor[half=top]").set(68, 20, z, "minecraft:iron_trapdoor[half=top]");
        }
        h.fill(67, 20, 133, 67, 22, 133, "mekanismgenerators:turbine_rotor|minecraft:iron_bars");
        String blade = "mekanismgenerators:turbine_blade";
        for (int y = 20; y <= 22; y++) h.lay(68, y, 133, Direction.EAST, blade, y % 2).lay(67, y, 132, Direction.NORTH, blade, y % 2).lay(67, y, 134, Direction.SOUTH, blade, y % 2);
        for (int z = 129; z <= 130; z++) h.lay(67, 22, z, Direction.UP, blade, 1).lay(69, 22, z, Direction.UP, blade, 3).lay(68, 23, z, Direction.UP, blade, 0);
        h.set(69, 20, 133, "mekanismgenerators:turbine_rotor|minecraft:iron_bars");
        sign(b, 68, 21, 132, Direction.SOUTH, "SPARE ROTOR");
        // North-east, by the glass.
        Props.draw("notices", Kit.at(b, 83, 20, 122, Direction.SOUTH), 2);
        Props.draw("gauge-stand", Kit.at(b, 91, 20, 136, Direction.WEST), 1);
        Props.draw("pump", Kit.at(b, 91, 20, 138, Direction.WEST), 2);
        // Under the south gallery.
        Props.draw("pipe-rack", Kit.at(b, 85, 20, 150, Direction.NORTH), 0);
        Props.draw("switchboard", Kit.at(b, 80, 20, 150, Direction.NORTH), 1);
        Props.draw("gas-bottles", Kit.at(b, 76, 20, 150, Direction.NORTH), 2);
        Props.draw("cable-drum", Kit.at(b, 74, 20, 150, Direction.NORTH), 0);
        // Whistle lever beside the door.
        Works.lever(Kit.at(b, 73, 20, 121, Direction.SOUTH), WHISTLE, "STEAM WHISTLE", false, How.PRESS);
    }

    // ---------------------------------------------------------------- the people

    private static void finds(Builder b, Kit h) {
        // Fifty-two strokes on the post east of the door; the last one longer.
        Lights.note(Kit.at(b, 82, 22, 122, Direction.SOUTH), "||||\\ ||||\\/||||\\ ||||\\/||||\\ ||||\\/||||\\ ||||\\");
        Lights.note(Kit.at(b, 82, 21, 122, Direction.SOUTH), "||||\\ ||||\\/| \u2503");
        h.set(82, 22, 121, ORANGE).set(82, 21, 121, ORANGE);
        // The coast: a warm pipe, a deck chair, a sock and a paperback.
        h.fill(91, 20, 142, 91, 20, 147, HOT).set(91, 20, 142, IRON).set(91, 20, 147, IRON).set(91, 21, 143, VALVE);
        h.set(89, 20, 145, "bits_n_bobs:orange_chair[facing=west]|create:orange_seat").set(88, 20, 145, "minecraft:white_carpet").set(87, 20, 145, "minecraft:orange_carpet");
        h.set(89, 20, 147, IRON).set(89, 20, 143, "minecraft:potted_dead_bush");
        named(h, 91, 21, 145, Direction.UP, "minecraft:white_wool", 1, "One sock, drying");
        named(h, 89, 21, 147, Direction.UP, "minecraft:book", 7, "Paperback, page 211");
        named(h, 89, 21, 147, Direction.SOUTH, "minecraft:paper", 2, "Queen of hearts");
        h.set(90, 20, 147, "supplementaries:candle_holder_orange[candles=2,face=floor,lit=true]|minecraft:orange_candle[lit=true]");
        // On the glass, at eye level.
        named(h, 91, 22, 126, Direction.WEST, "minecraft:gray_dye", 1, "Grease thumbprint");
    }

    private static void sign(Builder b, int x, int y, int z, Direction out, String text) { Lights.sign(Kit.at(b, x, y, z, out), text); }

    /** A find lying on something, with its name on it. */
    private static void named(Kit p, int x, int y, int z, Direction side, String item, int spin, String name) {
        var s = p.spot(x, y, z);
        var stack = Kit.item(item);
        if (stack.isEmpty() || !p.b.inChunk(s.getX(), s.getY(), s.getZ())) return;
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        var f = new ItemFrame(p.b.level().getLevel(), p.b.world(s.getX(), s.getY(), s.getZ()), side.getAxis() == Direction.Axis.Y ? side : p.b.face(side));
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        p.b.level().addFreshEntity(f);
    }
}
