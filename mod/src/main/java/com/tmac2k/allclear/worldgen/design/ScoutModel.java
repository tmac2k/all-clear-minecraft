package com.tmac2k.allclear.worldgen.design;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Pilgrim's survey skiff as a plain voxel model: which part sits in which cell, with no Minecraft
 * classes, so its balance can be checked in a unit test. {@link ScoutLander} turns the parts into blocks.
 *
 * <p>Craft frame: x forward (nose at +x), y up from the feet (y = 0 stands on the pad), z across with
 * port at -z. The cabin is 15 long and 7 wide; the Mk II round it (wedge nose, sponsons, engineering module, fins,
 * lights) is 22 long, 13 wide and 10 high (docs/skiff-mk2-plan.md).
 *
 * <p>How it flies (Create Aeronautics, Sable physics and Create Propulsion):
 * <ul>
 *   <li>A Physics Assembler on the cockpit floor turns every block inside one Super Glue box into a
 *       single physics body. The pad is outside the box, so it stays behind.</li>
 *   <li>Levitite in the roof carries most of the weight ({@link #LIFT_SHARE}); each block cancels the
 *       weight of {@link #LEVITITE_LIFT} mass. It never lifts more than the craft weighs, and it drags
 *       hard at low speed, so with the engines off the skiff settles gently instead of dropping.</li>
 *   <li>Two thrusters under the belly, nozzles down, carry the rest: they sit at the centre of mass along
 *       the hull, so they lift without pitching it. The levitite sits above the centre of mass, which
 *       keeps the skiff upright like a pendulum.</li>
 *   <li>Two thrusters in the stern push it forward. Each has its own throttle, so more port than
 *       starboard turns the nose to starboard.</li>
 *   <li>One thruster in the roof spine, nozzle up, pushes it down: with the belly thrusters closed the
 *       levitite only lets it settle at 0.6 blocks a second, too slow to land by. It sits over the centre
 *       of mass like the belly pair.</li>
 *   <li>Two retro thrusters low in the nose, nozzles forward, push it back: the brake. They sit
 *       either side of the centre line and a little below the centre of mass, where braking dips the nose
 *       against the levitite's drag lifting it.</li>
 *   <li>Five throttle levers (four on the dash, the retro beside the pilot) send their analog strength over redstone links (a wire would
 *       lose a level per block) to a receiver beside each thruster.</li>
 *   <li>A Linked Typewriter on the dash, left of the throttles, flies it from the keyboard. It only
 *       captures the keys: {@code SkiffPilot} reads them and moves the three levers gently.</li>
 * </ul>
 */
public final class ScoutModel {
    /** Mass a levitite block holds up (aeronautics:levitite, lift_strength 10). */
    public static final double LEVITITE_LIFT = 10.0;
    /** Share of the weight the levitite should carry; the belly thrusters carry the rest. */
    public static final double LIFT_SHARE = 0.88;

    /** Extent of the model, exterior lights included. */
    public static final int X0 = -11, X1 = 10, Y0 = 0, Y1 = 9, Z0 = -6, Z1 = 6;
    /** Where the belly thrusters sit along the hull (the centre of mass). */
    public static final int LIFT_X = -1;
    /** The levitite: two rows at z ±1 from LEVITITE_X0 to LEVITITE_X1, and three on the centre line round LIFT_X. */
    public static final int LEVITITE_X0 = LIFT_X - 3, LEVITITE_X1 = LIFT_X + 3;

    /** Masses follow Sable's block weights; the hull plates are tagged super_light in {@code data/sable/tags} (
     * they were light, 0.5, until the armour of the redesign made the skiff too heavy and slow). */
    public enum Part {
        HULL(0.25), HULL_ORANGE(0.25), HULL_DARK(0.25), HULL_SLAB(0.25), HULL_GRIMY(0.25), HULL_SCORCHED(0.25), HULL_STAIRS(0.25),
        HULL_DARK_STAIRS(0.25), HULL_DARK_SLAB(0.25),
        /** Wedges, three-pixel panels and the recessed vent: the Mk II's dress. Sable's half_volume and quarter_volume tags set a block's
         * volume, not its mass (at a plate's 0.25 each the Mk II weighed 259 and topped out at 1.6 b/s), so the wedges and
         * panels have their own weight class: data/allclear/physics_block_properties/hull_dress.json. */
        HULL_SLOPE(0.03125), HULL_DARK_SLOPE(0.03125), HULL_BEVEL(0.03125), HULL_DARK_BEVEL(0.03125), PANEL(0.03125), PANEL_DARK(0.03125), VENT(0.25),
        /** Trim ballast in the chin (polished blackstone, a full block's 1.0): the Mk II's stern dress put the weight behind the lift. */
        BALLAST(1.0),
        STRUT(0.0), GRILLE(0.0), ANTENNA(0.0), GLASS(0.0), WINDSHIELD(1.0), /* thin blocks and panes: Sable weighed them at about nothing (flight test) */ LEVITITE(1.0),
        LIFT_THRUSTER(2.0), MAIN_THRUSTER(2.0), LINK(0.25), LEVER(1.0), ASSEMBLER(1.0), PILOT_SEAT(0.5),
        CRASH_SEAT(0.5), CASE(0.5), CONSOLE(0.5), STRIP(0.25), DOOR(0.25), TYPEWRITER(1.0), DOWN_THRUSTER(2.0), RETRO_THRUSTER(2.0);

        public final double mass;

        Part(double mass) {
            this.mass = mass;
        }
    }

    /** The control channels, one per throttle. */
    public enum Channel { LIFT, PORT, STARBOARD, DOWN, RETRO }

    /**
     * One cell. {@code facing} is a direction name ("north", "up", ...) in the craft frame, or null;
     * {@code flag} is part-specific: strips run across, links receive, doors are the upper half, stairs and grilles sit in the
     * top half.
     */
    public record Cell(Part part, String facing, boolean flag, Channel channel) {
        static Cell of(Part part) {
            return new Cell(part, null, false, null);
        }

        static Cell of(Part part, String facing) {
            return new Cell(part, facing, false, null);
        }
    }

    public record Pos(int x, int y, int z) {}

    private ScoutModel() {}

    public static Map<Pos, Cell> build() {
        Map<Pos, Cell> m = new LinkedHashMap<>();
        // Mk II (docs/skiff-mk2-plan.md): the cabin inside is unchanged; outside it, a narrow wedge nose, broad hollow
        // sponsons that bulge out amidships, a three-step roof (low cockpit deck, raised equipment spine, tall stern
        // module with two raked fins), engine pods with chamfered casings, conduits, vents and panels. Hull first,
        // machines last (they overwrite).

        // ---- Undercarriage: a graphite chassis apart from the white cabin.
        // Legs at the four corners of the keel: a piston rod on a wide footpad (a block with three slabs round it).
        for (int sx : new int[]{-5, 5})
            for (int sz : new int[]{-2, 2}) {
                int ox = Integer.signum(sx), oz = Integer.signum(sz);
                put(m, sx, 0, sz, Cell.of(Part.HULL_DARK));
                put(m, sx + ox, 0, sz, Cell.of(Part.HULL_DARK_SLAB));
                put(m, sx, 0, sz + oz, Cell.of(Part.HULL_DARK_SLAB));
                put(m, sx + ox, 0, sz + oz, Cell.of(Part.HULL_DARK_SLAB));
                put(m, sx, 1, sz, Cell.of(Part.STRUT, "up"));
            }
        // Keel: a dark box stepped in under the floor, its ends chamfered, a stair collar outboard of each strut.
        for (int x = -5; x <= 5; x++)
            for (int z = -1; z <= 1; z++) put(m, x, 1, z, Cell.of(Part.HULL_DARK));
        for (int z = -1; z <= 1; z++) {
            put(m, 6, 1, z, new Cell(Part.HULL_DARK_STAIRS, "west", true, null));
            put(m, -6, 1, z, new Cell(Part.HULL_DARK_STAIRS, "east", true, null));
        }
        for (int sx : new int[]{-5, 5})
            for (int sz : new int[]{-3, 3}) put(m, sx, 1, sz, new Cell(Part.HULL_DARK_STAIRS, sz < 0 ? "south" : "north", true, null));
        // Lift pods either side of the keel: each thruster, nozzle down, in a three-wide shroud; four corner feet
        // reach down to the pad (daylight shows between them) and an amber ring glows round the bore. A receiver
        // inboard of each.
        for (int side : new int[]{-1, 1}) {
            for (int x = LIFT_X - 1; x <= LIFT_X + 1; x++)
                for (int k = 1; k <= 3; k++) {
                    put(m, x, 1, k * side, Cell.of(Part.HULL_DARK));
                    boolean cornerFoot = x != LIFT_X && k != 2, rim = (x == LIFT_X) != (k == 2);
                    if (cornerFoot) put(m, x, 0, k * side, Cell.of(Part.HULL_SCORCHED));
                    else if (rim) put(m, x, 0, k * side, new Cell(Part.STRIP, "down", x == LIFT_X, null));
                }
            put(m, LIFT_X, 1, 2 * side, Cell.of(Part.LIFT_THRUSTER, "up"));
            put(m, LIFT_X, 1, side, new Cell(Part.LINK, side > 0 ? "south" : "north", true, Channel.LIFT));
        }

        // ---- Cabin: floor, walls and roof (15 long, 7 wide), the nose's upper corners cut. The sponsons cover the
        // walls amidships, so the cabin has no ports of its own any more: only the cockpit's side windows show.
        for (int x = -7; x <= 7; x++)
            for (int z = -3; z <= 3; z++) {
                boolean corner = x == 7 && Math.abs(z) == 3;
                put(m, x, 2, z, Cell.of(Part.HULL_DARK));
                if (corner) {
                    put(m, x, 3, z, Cell.of(Part.HULL));                       // the lower nose stays full width
                    put(m, x, 4, z, bevel(false, 1, z < 0 ? -1 : 1));          // the cockpit's corners taper into the nose
                    continue;
                }
                put(m, x, 5, z, Cell.of(skin(x, 5, z)));
                boolean wall = Math.abs(z) == 3 || x == -7 || x == 7;
                if (!wall) continue;
                boolean rib = Math.abs(z) == 3 && (x == 4 || x == -6);        // grey seams between the modules
                put(m, x, 3, z, Cell.of(rib ? Part.HULL_GRIMY : skin(x, 3, z)));
                boolean window = Math.abs(z) == 3 && (x == 5 || x == 6);       // the cockpit's side windows
                put(m, x, 4, z, (window ? Cell.of(Part.GLASS, "east") : Cell.of(rib ? Part.HULL_GRIMY : skin(x, 4, z))));
            }
        // Raised plates on the cockpit flanks under the side windows.
        for (int x = 5; x <= 6; x++)
            for (int side : new int[]{-1, 1}) put(m, x, 3, 4 * side, new Cell(Part.PANEL, side < 0 ? "north" : "south", false, null));
        // ---- Cockpit: the windshield set back a block behind an armoured aperture.
        for (int z = -2; z <= 2; z++) {
            m.remove(new Pos(7, 4, z));
            put(m, 6, 4, z, Cell.of(Part.WINDSHIELD));   // solid smoked glass: its weight in the nose trims the stern module
            if (Math.abs(z) == 1) put(m, 7, 4, z, Cell.of(Part.HULL_DARK));    // mullions; the pilot at z 0 looks straight out
            put(m, 8, 5, z, new Cell(Part.HULL_SLOPE, "west", false, null));      // the brow: a raked visor over the aperture
        }
        put(m, 7, 5, -3, new Cell(Part.HULL_STAIRS, "south", false, null));     // brow shoulders over the cut corners
        put(m, 7, 5, 3, new Cell(Part.HULL_STAIRS, "north", false, null));

        // ---- Wedge nose: a graphite chin tapering 7, 5, 3 wide in plan (a bevel on each edge), a white snout over its
        // middle three, the retro nozzles open either side of the snout. Amber light at the tip, landing lights under it.
        for (int x = 8; x <= 10; x++) {
            int w = 10 - x;                                                    // full half-width: 2, 1, 0
            for (int z = -w; z <= w; z++) put(m, x, 2, z, Cell.of(Part.HULL_DARK));
            for (int side : new int[]{-1, 1}) put(m, x, 2, (w + 1) * side, bevel(true, 1, side));
        }
        put(m, 10, 2, 0, new Cell(Part.HULL_DARK_SLOPE, "west", true, null));   // the tip rakes up from the chin
        for (int z = -1; z <= 1; z++) put(m, 9, 2, z, Cell.of(Part.BALLAST));     // trim: brings the centre of mass back over the lift
        put(m, 8, 2, 0, Cell.of(Part.BALLAST));
        for (int z = -1; z <= 1; z++) put(m, 8, 3, z, Cell.of(Part.HULL));
        put(m, 9, 3, 0, Cell.of(Part.HULL));
        put(m, 9, 3, -1, bevel(false, 1, -1));
        put(m, 9, 3, 1, bevel(false, 1, 1));
        put(m, 10, 3, 0, new Cell(Part.STRIP, "east", false, null));
        for (int side : new int[]{-1, 1}) put(m, 9, 1, side, new Cell(Part.STRIP, "down", false, null));   // landing lights under the chin

        // ---- Sponsons: hollow armoured housings either side, full width (z ±6) over x -3..1, tapering in plan to the
        // cabin through bevels fore and aft. Graphite underbody with an undercut, a white face two blocks tall, a sloped shoulder level with the cabin roof.
        for (int side : new int[]{-1, 1})
            for (int x = -6; x <= 4; x++) {
                int w = sponsonHalfWidth(x);
                boolean hatchBay = side < 0 && x == 2;                         // the boarding alcove cuts through here
                for (int k = 4; k <= w; k++) {
                    int z = k * side;
                    boolean outer = k == w;
                    put(m, x, 2, z, outer ? new Cell(Part.HULL_DARK_SLOPE, inward(side), true, null) : Cell.of(Part.HULL_DARK));
                    put(m, x, 5, z, outer ? new Cell(Part.HULL_SLOPE, inward(side), false, null) : Cell.of(Part.HULL));
                    if (hatchBay || !outer) continue;                           // hollow behind the face
                    put(m, x, 3, z, sponsonFace(x, side, false));
                    put(m, x, 4, z, sponsonFace(x, side, true));
                }
                // The taper: a bevel just outside the profile where it narrows, fore (x 2..4) and aft (x -6..-4).
                int fore = x >= 2 ? 1 : x <= -4 ? -1 : 0;
                if (fore == 0) continue;
                int z = (w + 1) * side;
                put(m, x, 2, z, bevel(true, fore, side));
                put(m, x, 5, z, bevel(false, fore, side));
                if (hatchBay) continue;
                put(m, x, 3, z, bevel(false, fore, side));
                put(m, x, 4, z, bevel(false, fore, side));
            }
        for (int side : new int[]{-1, 1}) {
            // Under each sponson, an amber light at each end; on top, a cable tray along the roof's edge and service hatches.
            put(m, -3, 1, 6 * side, new Cell(Part.STRIP, "down", false, null));
            put(m, 1, 1, 6 * side, new Cell(Part.STRIP, "down", false, null));
            for (int x = -5; x <= 1; x++) put(m, x, 6, 4 * side, new Cell(Part.PANEL_DARK, "up", false, null));   // a cable tray (poles weigh a block each)
            put(m, -2, 6, 5 * side, new Cell(Part.PANEL_DARK, "up", false, null));
            put(m, -1, 6, 5 * side, new Cell(Part.PANEL_DARK, "up", false, null));
            put(m, 1, 6, 5 * side, new Cell(Part.PANEL, "up", false, null));
        }
        // The boarding alcove in the port sponson: dark walls, the sponson's top its hood, the sill its floor. The door is in the cabin wall.
        for (int y = 3; y <= 4; y++) {
            for (int z = -5; z <= -4; z++) put(m, 1, y, z, Cell.of(Part.HULL_DARK));
            put(m, 3, y, -4, Cell.of(Part.HULL_DARK));
        }
        put(m, 2, 2, -6, new Cell(Part.HULL_DARK_STAIRS, "south", false, null));   // the sill: the last step up

        // ---- Roof. Shoulders along the raised roof (x -7..3) slope in; an orange ID stripe crosses it at x -2.
        for (int x = -7; x <= 3; x++)
            for (int side : new int[]{-1, 1}) {
                put(m, x, 6, 3 * side, new Cell(Part.HULL_SLOPE, inward(side), false, null));
                put(m, x, 6, 2 * side, Cell.of(x == -2 ? Part.HULL_ORANGE : skin(x, 6, 2 * side)));
            }
        for (int z = -2; z <= 2; z++) put(m, 4, 6, z, new Cell(Part.HULL_STAIRS, "west", false, null));   // steps down to the cockpit deck
        // The centre of the raised roof: aft, recessed radiators; amidships, the equipment spine a level higher still.
        for (int x = -7; x <= 3; x++)
            for (int z = -1; z <= 1; z++) {
                Part p = x == -2 ? Part.HULL_ORANGE : x <= -4 && x >= -6 ? Part.VENT : Part.HULL_DARK;
                put(m, x, 6, z, p == Part.VENT ? new Cell(Part.VENT, "up", false, null) : Cell.of(p));
            }
        // The spine (x -3..2, y 7): graphite, chamfered at the sides and the ends, radiators set in its top, the descent
        // nozzle's duct open through it, a short antenna.
        for (int x = -3; x <= 2; x++)
            for (int z = -1; z <= 1; z++) {
                if (x == LIFT_X && z == 0) continue;                           // the descent thruster's duct
                if (z != 0) put(m, x, 7, z, new Cell(Part.HULL_DARK_SLOPE, z < 0 ? "south" : "north", false, null));
                else put(m, x, 7, z, x == 1 || x == 2 || x == -3 ? new Cell(Part.VENT, "up", false, null) : Cell.of(Part.HULL_DARK));
            }
        for (int z = -1; z <= 1; z++) {
            put(m, 3, 7, z, new Cell(Part.HULL_DARK_SLOPE, "west", false, null));
            put(m, -4, 7, z, new Cell(Part.HULL_DARK_SLOPE, "east", false, null));
        }
        put(m, -2, 8, 0, Cell.of(Part.ANTENNA, "up"));

        // ---- Engineering module at the stern (x -8..-9): white armour standing above the roof (a cap at y 7), a dark
        // recess across it at y 4, the bores open through it; on its back face (x -10) a graphite casing stands proud
        // round each bore, chamfered top and bottom, heat-stained over and under it. Two raked fins on the cap.
        for (int x = -9; x <= -8; x++)
            for (int z = -3; z <= 3; z++) {
                if (x == -8 || Math.abs(z) <= 2) put(m, x, 2, z, Cell.of(Part.HULL_DARK));
                for (int y = 3; y <= 5; y++) {
                    if (y == 4 && Math.abs(z) == 2) continue;                      // the bore: the engine's exhaust lane
                    boolean recess = y == 4 && Math.abs(z) <= 1;
                    if (recess && x == -9) continue;                               // the recess, a block deep
                    put(m, x, y, z, Cell.of(recess ? Part.HULL_DARK : Part.HULL));
                }
                boolean cap = Math.abs(z) == 3;
                put(m, x, 6, z, Cell.of(cap ? Part.HULL_ORANGE : Part.HULL));
                put(m, x, 7, z, cap ? Cell.of(Part.HULL) : Cell.of(Part.HULL_SLAB));
            }
        for (int z = -3; z <= 3; z++) put(m, -7, 7, z, new Cell(Part.HULL_SLOPE, "west", false, null));   // the cap chamfers down forward
        for (int side : new int[]{-1, 1}) {
            // Fins: raked aft, an orange band at the root.
            put(m, -8, 8, 3 * side, new Cell(Part.HULL_SLOPE, "west", false, null));
            put(m, -9, 8, 3 * side, Cell.of(Part.HULL_ORANGE));
            put(m, -9, 9, 3 * side, new Cell(Part.HULL_SLOPE, "west", false, null));
            for (int y = 3; y <= 5; y++)
                for (int k = 1; k <= 3; k++) {
                    if (y == 4 && k == 2) continue;                                // the bore
                    put(m, -10, y, k * side, Cell.of(k == 2 ? Part.HULL_SCORCHED : Part.HULL_DARK));
                }
            for (int k = 1; k <= 3; k++) {
                put(m, -10, 6, k * side, new Cell(Part.HULL_DARK_SLOPE, "east", false, null));
                put(m, -10, 2, k * side, new Cell(Part.HULL_DARK_SLOPE, "east", true, null));
            }
        }
        put(m, -10, 4, 0, new Cell(Part.VENT, "west", false, null));          // a service vent between the pods
        // Vent grilles down the module's flanks.
        for (int x = -9; x <= -8; x++)
            for (int y = 3; y <= 4; y++)
                for (int side : new int[]{-1, 1}) put(m, x, y, 4 * side, new Cell(Part.GRILLE, side < 0 ? "north" : "south", false, null));

        // ---- Levitite inside the raised roof (y 5), under the housings: none of it shows.
        for (int x = LEVITITE_X0; x <= LEVITITE_X1; x++)
            for (int z : new int[]{-1, 1}) put(m, x, 5, z, Cell.of(Part.LEVITITE));
        for (int x = LIFT_X - 1; x <= LIFT_X + 1; x++) put(m, x, 5, 0, Cell.of(Part.LEVITITE));
        for (int x : EXTRA_LEVITITE)
            for (int z : new int[]{-2, 2}) put(m, x, 5, z, Cell.of(Part.LEVITITE));

        // ---- Machines.
        // The descent thruster in the roof amidships, nozzle up, and its receiver ahead of it.
        put(m, LIFT_X, 6, 0, Cell.of(Part.DOWN_THRUSTER, "down"));
        put(m, LIFT_X + 1, 6, 0, new Cell(Part.LINK, "up", true, Channel.DOWN));
        // Retro thrusters low in the nose, nozzles forward: the brake. Each receiver sits in the floor under
        // its thruster, clear of every transmitter (a receiver beside one would feed it).
        for (int side : new int[]{-1, 1}) {
            put(m, 7, 3, 2 * side, Cell.of(Part.RETRO_THRUSTER, "west"));
            put(m, 7, 2, 2 * side, new Cell(Part.LINK, "east", true, Channel.RETRO));
        }
        // Hatch in the port side.
        put(m, 2, 3, -3, new Cell(Part.DOOR, "north", false, null));
        put(m, 2, 4, -3, new Cell(Part.DOOR, "north", true, null));
        // Main engines high in the stern wall, nozzles aft, firing down the casings' bores; a receiver ahead
        // of each. They sit above the centre of mass on purpose: the levitite's drag pulls back on the roof,
        // and engines any lower let it lift the nose.
        put(m, -7, 4, -2, Cell.of(Part.MAIN_THRUSTER, "east"));
        put(m, -7, 4, 2, Cell.of(Part.MAIN_THRUSTER, "east"));
        put(m, -6, 4, -2, new Cell(Part.LINK, "south", true, Channel.PORT));
        put(m, -6, 4, 2, new Cell(Part.LINK, "north", true, Channel.STARBOARD));
        // Cockpit: the pilot's seat, a dash with the flight throttles, their transmitters in the nose.
        put(m, 4, 3, 0, Cell.of(Part.PILOT_SEAT));
        put(m, 4, 3, 2, Cell.of(Part.ASSEMBLER, "east"));
        Channel[] dash = {Channel.PORT, Channel.LIFT, Channel.STARBOARD};
        for (int z = -1; z <= 1; z++) {
            put(m, 5, 3, z, Cell.of(Part.HULL_DARK));
            put(m, 5, 4, z, new Cell(Part.LEVER, "east", false, dash[z + 1]));
            put(m, 6, 3, z, new Cell(Part.LINK, "east", false, dash[z + 1]));
        }
        // Port end of the dash: the typewriter, its keys towards the pilot and the throttles in a row to its
        // right (SkiffPilot finds them there). It balances the assembler to starboard.
        put(m, 5, 3, -2, Cell.of(Part.HULL_DARK));
        put(m, 5, 4, -2, Cell.of(Part.TYPEWRITER, "west"));
        // Starboard end of the dash: the descent throttle, next in the row after the three flight throttles.
        put(m, 5, 3, 2, Cell.of(Part.HULL_DARK));
        put(m, 5, 4, 2, new Cell(Part.LEVER, "east", false, Channel.DOWN));
        put(m, 6, 3, 2, new Cell(Part.LINK, "east", false, Channel.DOWN));
        // The retro throttle at the pilot's left hand, behind the typewriter (SkiffPilot finds it there), on
        // its own stand; its transmitter aft of the stand, away from the dash's.
        put(m, 4, 3, -2, Cell.of(Part.HULL_DARK));
        put(m, 4, 4, -2, new Cell(Part.LEVER, "east", false, Channel.RETRO));
        put(m, 3, 3, -2, new Cell(Part.LINK, "west", false, Channel.RETRO));
        // Cabin: two crew seats facing the aisle, two cases aft, light strips on the ceiling.
        put(m, -3, 3, -2, Cell.of(Part.CRASH_SEAT, "south"));
        put(m, -3, 3, 2, Cell.of(Part.CRASH_SEAT, "north"));
        put(m, -5, 3, -2, Cell.of(Part.CASE, "south"));
        put(m, -5, 3, 2, Cell.of(Part.CASE, "north"));
        for (int x : new int[]{-4, 0})
            for (int z : new int[]{-2, 2}) put(m, x, 4, z, new Cell(Part.STRIP, "down", false, null));

        // ---- Lights: amber, and only where they explain the machine. Brightest at the engines: a rim round each
        // bore and a vertical marker up each outer corner of the stern.
        for (int side : new int[]{-1, 1}) {
            put(m, -11, 3, 2 * side, new Cell(Part.STRIP, "west", true, null));
            put(m, -11, 5, 2 * side, new Cell(Part.STRIP, "west", true, null));
            put(m, -11, 4, side, new Cell(Part.STRIP, "west", false, null));
            for (int y = 3; y <= 5; y++) put(m, -11, y, 3 * side, new Cell(Part.STRIP, "west", false, null));
        }
        return m;
    }

    /** Levitite rows added along the roof's edges (z ±2, y 5) to carry the sponsons' weight. */
    static final int[] EXTRA_LEVITITE = {-1};

    /** How far out the sponson's face stands at x: z ±6 amidships, stepping in to the cabin (3) fore and aft. */
    static int sponsonHalfWidth(int x) {
        if (x >= -3 && x <= 1) return 6;
        if (x == 2 || x == -4) return 5;
        if (x == 3 || x == -5) return 4;
        return 3;
    }

    /** The sponson's outer face: an orange ID panel, a recessed vent, a seam, white plate. */
    private static Cell sponsonFace(int x, int side, boolean upper) {
        if (x == -2 || x == -1) return Cell.of(Part.HULL_ORANGE);              // a 2 x 2 ID panel
        if ((x == 0 || x == -3) && !upper) return new Cell(Part.VENT, side < 0 ? "north" : "south", false, null);
        if (x == 1 && side > 0) return Cell.of(Part.HULL_GRIMY);
        return Cell.of(Part.HULL);
    }

    /** Toward the centre line from a side (-1 port, +1 starboard): south from port, north from starboard. */
    private static String inward(int side) {
        return side < 0 ? "south" : "north";
    }

    /**
     * A bevel at a taper's edge: its diagonal faces outboard on {@code side} and forward ({@code fore} 1) or aft
     * (-1); its two full faces turn the other way. FACING is the full face counter-clockwise of the other.
     */
    private static Cell bevel(boolean dark, int fore, int side) {
        // Full faces: back along the hull (west if the diagonal faces forward) and inboard.
        String along = fore > 0 ? "west" : "east", in = inward(side);
        // FACING d has full faces d and clockwise(d): north->east->south->west->north.
        String facing = clockwise(along).equals(in) ? along : in;
        return new Cell(dark ? Part.HULL_DARK_BEVEL : Part.HULL_BEVEL, facing, false, null);
    }

    private static String clockwise(String d) {
        return switch (d) {
            case "north" -> "east";
            case "east" -> "south";
            case "south" -> "west";
            default -> "north";
        };
    }

    /** White hull. (Random grey plates read as speckle from a distance: round 3 review.) */
    private static Part skin(int x, int y, int z) {
        return Part.HULL;
    }

    private static void put(Map<Pos, Cell> m, int x, int y, int z, Cell cell) {
        m.put(new Pos(x, y, z), cell);
    }

    /** {mass, centre x, centre y, centre z}, measured from block centres. */
    public static double[] massAndCentre(Map<Pos, Cell> m) {
        double mass = 0, sx = 0, sy = 0, sz = 0;
        for (var e : m.entrySet()) {
            double w = e.getValue().part().mass;
            mass += w;
            sx += w * e.getKey().x();
            sy += w * e.getKey().y();
            sz += w * e.getKey().z();
        }
        return new double[]{mass, sx / mass, sy / mass, sz / mass};
    }

    /** {count, centre x, centre y, centre z} of one part. */
    public static double[] centreOf(Map<Pos, Cell> m, Part part) {
        double n = 0, sx = 0, sy = 0, sz = 0;
        for (var e : m.entrySet()) {
            if (e.getValue().part() != part) continue;
            n++;
            sx += e.getKey().x();
            sy += e.getKey().y();
            sz += e.getKey().z();
        }
        return new double[]{n, sx / n, sy / n, sz / n};
    }

    /** Prints the balance sheet (run from the IDE or {@code java ScoutModel.java}). */
    public static void main(String[] args) {
        Map<Pos, Cell> m = build();
        double[] c = massAndCentre(m), lev = centreOf(m, Part.LEVITITE), lift = centreOf(m, Part.LIFT_THRUSTER),
                main = centreOf(m, Part.MAIN_THRUSTER);
        System.out.printf("blocks %d  mass %.2f  centre (%.3f, %.3f, %.3f)%n", m.size(), c[0], c[1], c[2], c[3]);
        System.out.printf("levitite %d at (%.3f, %.3f, %.3f): carries %.0f%% of the weight%n", (int) lev[0], lev[1], lev[2], lev[3],
                100 * lev[0] * LEVITITE_LIFT / c[0]);
        System.out.printf("lift thrusters at (%.3f, %.3f, %.3f); main thrusters at (%.3f, %.3f, %.3f)%n", lift[1], lift[2], lift[3],
                main[1], main[2], main[3]);
    }
}
