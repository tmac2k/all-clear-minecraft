package com.tmac2k.allclear.cradle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * CRADLE-01's measurements: every room, door, port and lift shaft, in lab coordinates (x east, z south, y the world's
 * own height: the terrace stands at 100). Boxes are the open space inside, both corners included; a room also owns the
 * one-block skin round it, and nothing else. Builders read this and never change it: {@link #problems()} must stay empty.
 */
public final class CradlePlan {
    private CradlePlan() {}

    public record Box(int x0, int y0, int z0, int x1, int y1, int z1) {
        /** Whether the two, each with a skin of its own, would share a block. */
        boolean clash(Box o) {
            return x0 - 1 <= o.x1 + 1 && o.x0 - 1 <= x1 + 1 && y0 - 1 <= o.y1 + 1 && o.y0 - 1 <= y1 + 1 && z0 - 1 <= o.z1 + 1 && o.z0 - 1 <= z1 + 1;
        }

        boolean has(int x, int y, int z) { return x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1; }

        /** Whether this and the other touch or overlap once this has grown by {@code by}. */
        boolean near(Box o, int by) {
            return x0 - by <= o.x1 && o.x0 <= x1 + by && y0 - by <= o.y1 && o.y0 <= y1 + by && z0 - by <= o.z1 && o.z0 <= z1 + by;
        }

        public int wide() { return x1 - x0 + 1; }
        public int high() { return y1 - y0 + 1; }
        public int deep() { return z1 - z0 + 1; }
    }

    /** One card: one builder's job. {@code open}: out of doors, so it has no walls or ceiling of its own. */
    public record Card(String id, String name, String file, boolean key, boolean open, List<Box> boxes) {
        public Box box() { return boxes.get(0); }
    }

    /** The gap between two rooms' open spaces: both walls. */
    public record Door(String a, String b, Box gap) {}

    /** What comes through the wall beside a Works room's door, always in the same places. */
    public enum Kind { ITEMS_IN, ITEMS_OUT, SHAFT, WATER, POWER }

    public record Port(String room, Kind kind, Box gap) {}

    /** A shaft and the cards it stops at, from the bottom up. {@code box} is the open shaft; its walls are its skin. */
    public record Lift(String id, String name, Box box, List<String> stops, List<Integer> floors, boolean people) {}

    /** A way that is neither door nor lift: steps, a ladder, a path. */
    public record Link(String a, String b, String how) {}

    public static final Map<String, Card> CARDS = new LinkedHashMap<>();
    public static final List<Door> DOORS = new ArrayList<>();
    public static final List<Port> PORTS = new ArrayList<>();
    public static final List<Lift> LIFTS = new ArrayList<>();
    public static final List<Link> LINKS = new ArrayList<>();
    public static final int TERRACE = 100, WORKS = 70, HOT = 20, DEEP = -40;
    /** The whole lab, skins and all, seen from above. */
    public static final int X0 = -18, X1 = 356, Z0 = 70, Z1 = 180;

    /** x, z, width, depth, floor, height, as the plan drawings give them. */
    static Box b(int x, int z, int w, int d, int y, int h) { return new Box(x, y, z, x + w - 1, y + h - 1, z + d - 1); }

    private static void card(String id, String name, String file, boolean key, boolean open, Box... boxes) {
        CARDS.put(id, new Card(id, name, file, key, open, List.of(boxes)));
    }

    /** A door in a wall that runs east to west: {@code x}, and the two wall blocks {@code z} and {@code z + 1}. */
    private static void doorZ(String a, String b, int x, int z, int wide, int y, int h) { DOORS.add(new Door(a, b, new Box(x, y, z, x + wide - 1, y + h - 1, z + 1))); }

    private static void doorX(String a, String b, int x0, int x1, int z, int deep, int y, int h) { DOORS.add(new Door(a, b, new Box(x0, y, z, x1, y + h - 1, z + deep - 1))); }

    static {
        card("W1", "Dispatch", "Dispatch", false, false, b(10, 88, 17, 22, WORKS, 9));
        card("W2", "First Loop", "FirstLoop", true, false, b(30, 88, 23, 22, WORKS, 11));
        card("W3", "Assembly Shop", "AssemblyShop", false, false, b(56, 88, 23, 22, WORKS, 9));
        card("W4", "Smeltery", "Smeltery", false, false, b(82, 88, 27, 22, WORKS, 11));
        card("W5", "Ore Hall", "OreHall", true, false, b(112, 88, 37, 22, WORKS, 15));
        card("W6", "Fluids Plant", "FluidsPlant", false, false, b(10, 123, 19, 22, WORKS, 11));
        card("W7", "Crew Lobby", "CrewLobby", true, false, b(32, 123, 17, 22, WORKS, 7));
        card("W8", "Grow Room", "GrowRoom", false, false, b(52, 123, 23, 22, WORKS, 9));
        card("W9", "Accord Workshop", "AccordWorkshop", false, false, b(78, 123, 17, 22, WORKS, 9));
        card("W10", "Component Lab", "ComponentLab", false, false, b(98, 123, 23, 22, WORKS, 9));
        card("W11", "Storage Core", "StorageCore", true, false, b(124, 123, 25, 22, WORKS, 15));
        card("H1", "Suit-Up and Airlock", "Airlock", false, false, b(8, 121, 19, 13, HOT, 6));
        // The second box is the stair up from the hall: the room's floor is four higher, to see over the reactor's rim.
        card("H2", "Control Room", "ControlRoom", true, false, b(30, 121, 23, 13, 24, 7), b(38, 121, 5, 5, HOT, 4));
        card("H3", "Reactor Hall", "ReactorHall", true, false, b(20, 136, 43, 43, 14, 28));
        card("H4", "Turbine Hall", "TurbineHall", false, false, b(66, 121, 27, 31, HOT, 20));
        card("H5", "Fuel Works", "FuelWorks", false, false, b(10, 92, 39, 18, HOT, 9));
        card("H6", "Pellet Room", "PelletRoom", true, false, b(52, 92, 25, 18, HOT, 9));
        card("H7", "Waste Vault", "WasteVault", false, false, b(80, 92, 21, 18, HOT, 7));
        card("H8", "Battery Room", "BatteryRoom", false, false, b(96, 121, 23, 19, HOT, 11));
        card("D1", "Deep Hall", "DeepHall", true, false, b(150, 92, 43, 48, DEEP, 19));
        card("D2", "Ore Dock", "OreDock", false, false, b(121, 104, 27, 21, DEEP, 11));
        card("D3", "Service Bay", "ServiceBay", false, false, b(195, 104, 23, 21, DEEP, 11));
        card("D4", "Quiet Room", "QuietRoom", false, false, b(121, 127, 19, 13, DEEP, 6));
        card("P1", "The Spine", "Spine", true, false, b(10, 112, 139, 9, WORKS, 7));
        card("P2", "Yellow Hall", "YellowHall", false, false, b(8, 112, 112, 7, HOT, 6));
        card("P3", "Drive Hall", "DriveHall", true, false, b(151, 93, 39, 47, WORKS, 24));
        card("P4", "Main Tunnel", "MainTunnel", false, false, b(192, 111, 113, 11, WORKS, 11));
        card("C1", "Crystal Geode", "Geode", false, false, b(200, 84, 29, 25, 68, 20));
        card("C2", "Lake Cavern", "LakeCavern", false, false, b(206, 124, 41, 35, 66, 24));
        card("C3", "Sorting Room", "SortingRoom", false, false, b(244, 88, 25, 21, WORKS, 11));
        card("C4", "Builder Cavern and pit", "BuilderCavern", true, false, b(307, 92, 48, 48, WORKS, 30), b(315, 100, 32, 32, -63, 133));
        // The terrace. Each building stands on its room's own footprint, so one straight shaft joins them.
        card("T1", "Control Tower", "ControlTower", true, false, b(10, 88, 17, 22, TERRACE, 28));
        card("T2", "Ore Works", "OreWorks", false, false, b(112, 88, 37, 22, TERRACE, 20));
        card("T3", "Storage Hall", "StorageHall", false, false, b(124, 123, 25, 22, TERRACE, 14));
        card("T4", "Power House and dam", "PowerHouse", true, false, b(10, 123, 19, 22, TERRACE, 12), b(-16, 123, 24, 28, 84, 26));
        card("T5", "Greenhouse", "Greenhouse", false, false, b(52, 123, 23, 22, TERRACE, 12));
        card("T6", "Core Library", "CoreLibrary", false, false, b(78, 123, 17, 22, TERRACE, 14));
        card("T7", "Test Bay", "TestBay", false, false, b(98, 123, 23, 22, TERRACE, 10));
        card("T8", "Living Quarters", "LivingQuarters", true, false, b(32, 123, 17, 22, TERRACE, 10));
        card("T9", "Freight yard and grounds", "Grounds", false, true, b(29, 88, 82, 34, TERRACE, 16), b(-4, 111, 33, 11, TERRACE, 16), b(111, 111, 38, 11, TERRACE, 16));
        card("T10", "Sun Deck", "SunDeck", false, true, b(66, 72, 27, 14, TERRACE, 8));
        // Its first box is the tunnel mouth; the rest of its ground is all the site's land that no other card owns.
        card("T11", "Mountain edge", "MountainEdge", false, true, b(151, 111, 16, 11, TERRACE, 11));
        card("T12", "Roof Garden", "RoofGarden", false, true, b(52, 123, 23, 22, 114, 8));

        String[] north = {"W1", "W2", "W3", "W4", "W5"}, south = {"W6", "W7", "W8", "W9", "W10", "W11"};
        int[] nx = {16, 39, 65, 93, 126}, sx = {17, 38, 61, 84, 107, 132};
        for (int i = 0; i < nx.length; i++) works(north[i], nx[i], 110, i == 4 ? 9 : 5);
        for (int i = 0; i < sx.length; i++) works(south[i], sx[i], 121, i == 5 ? 9 : 5);
        doorX("P1", "HOT", 6, 9, 114, 5, WORKS, 4);
        doorX("P1", "P3", 149, 150, 112, 9, WORKS, 7);
        doorX("P3", "P4", 190, 191, 111, 11, WORKS, 11);
        doorX("P4", "C4", 305, 306, 111, 11, WORKS, 11);
        doorZ("P4", "C1", 211, 109, 7, WORKS, 6);
        doorZ("P4", "C2", 223, 122, 7, WORKS, 6);
        doorZ("P4", "C3", 253, 109, 7, WORKS, 6);
        doorZ("P3", "DEEP", 169, 140, 5, WORKS, 5);
        doorX("P2", "HOT", 6, 7, 114, 5, HOT, 4);
        doorZ("P2", "H1", 14, 119, 5, HOT, 4);
        doorZ("P2", "H2", 38, 119, 5, HOT, 4);
        doorZ("P2", "H4", 77, 119, 5, HOT, 4);
        doorZ("P2", "H8", 104, 119, 5, HOT, 4);
        doorZ("P2", "H5", 27, 110, 5, HOT, 4);
        doorZ("P2", "H6", 62, 110, 5, HOT, 4);
        doorZ("P2", "H7", 88, 110, 5, HOT, 4);
        doorZ("H1", "H3", 21, 134, 4, HOT, 4);
        doorX("D2", "D1", 148, 149, 111, 5, DEEP, 5);
        doorX("D1", "D3", 193, 194, 111, 5, DEEP, 5);
        doorZ("D1", "DEEP", 168, 140, 5, DEEP, 5);
        doorZ("D2", "D4", 130, 125, 5, DEEP, 4);

        String[][] pairs = {{"W1", "T1"}, {"W5", "T2"}, {"W11", "T3"}, {"W6", "T4"}, {"W8", "T5"}, {"W9", "T6"}, {"W10", "T7"}, {"W7", "T8"}};
        for (String[] p : pairs) {
            Box room = CARDS.get(p[0]).box();
            boolean n = room.z0 < 112;
            int cx = (room.x0 + room.x1) / 2, z = n ? 89 : 141;
            // Against the wall facing the door, so the way in is always clear.
            LIFTS.add(new Lift("L" + p[0].substring(1), CARDS.get(p[1]).name() + " lift", new Box(cx - 1, WORKS, z, cx + 1, TERRACE + 5, z + 2), List.of(p[0], p[1]), List.of(WORKS, TERRACE), true));
            DOORS.add(new Door(p[1], "T9", n ? new Box(cx - 1, TERRACE, 110, cx + 1, TERRACE + 2, 110) : new Box(cx - 1, TERRACE, 122, cx + 1, TERRACE + 2, 122)));
        }
        LIFTS.add(new Lift("HOT", "Hot Lift", new Box(1, HOT, 114, 5, WORKS + 6, 118), List.of("P2", "P1"), List.of(HOT, WORKS), true));
        LIFTS.add(new Lift("DEEP", "Deep Lift", new Box(168, DEEP, 142, 174, WORKS + 13, 148), List.of("D1", "P3"), List.of(DEEP, WORKS), true));
        // Pipes, not people: spent fuel up into the sun and polonium back down.
        LIFTS.add(new Lift("SUN", "Sun Riser", new Box(78, HOT, 83, 80, TERRACE - 1, 85), List.of("H6", "T10"), List.of(HOT, TERRACE), false));
        LINKS.add(new Link("T9", "T10", "steps"));
        LINKS.add(new Link("T9", "T11", "the road"));
        LINKS.add(new Link("T5", "T12", "the ladder"));
    }

    /** A Works room's door on the Spine, and the five ports beside it, always in the same places: things at the floor, the rest over the port's frame. */
    private static void works(String id, int x, int z, int wide) {
        doorZ("P1", id, x, z, wide, WORKS, 4);
        int l = x - 2, r = x + wide + 1;
        // The trunk is a loop: east along z 114, back west along z 118. Storage takes everything off it before it puts anything on.
        boolean store = id.equals("W11");
        for (Object[] p : new Object[][]{{Kind.ITEMS_IN, store ? r : l, 70, 71}, {Kind.ITEMS_OUT, store ? l : r, 70, 71}, {Kind.SHAFT, l, 74, 74}, {Kind.WATER, r, 74, 74}, {Kind.POWER, l, 76, 76}})
            PORTS.add(new Port(id, (Kind) p[0], new Box((int) p[1], (int) p[2], z, (int) p[1], (int) p[3], z + 1)));
    }

    /** The boxes of a card or a lift. */
    static List<Box> boxes(String id) {
        if (CARDS.containsKey(id)) return CARDS.get(id).boxes();
        return LIFTS.stream().filter(l -> l.id().equals(id)).map(Lift::box).toList();
    }

    /** Everything wrong with the plan, in words. Empty is the only right answer. */
    public static List<String> problems() {
        List<String> bad = new ArrayList<>();
        if (CARDS.size() != 43) bad.add(CARDS.size() + " cards, not 43");
        var files = new HashSet<String>();
        for (Card c : CARDS.values()) if (!files.add(c.file())) bad.add("two cards share " + c.file());
        List<String> all = new ArrayList<>(CARDS.keySet());
        for (Lift l : LIFTS) all.add(l.id());
        for (int i = 0; i < all.size(); i++) for (int j = i + 1; j < all.size(); j++) {
            String p = all.get(i), q = all.get(j);
            boolean serves = LIFTS.stream().anyMatch(l -> l.id().equals(q) && l.stops().contains(p));
            if (serves && !q.equals("HOT") && !q.equals("DEEP")) continue;      // these shafts stand inside the rooms they join
            for (Box a : boxes(p)) for (Box b : boxes(q)) {
                boolean open = CARDS.get(p) != null && CARDS.get(p).open() || CARDS.get(q) != null && CARDS.get(q).open();
                // Out of doors there is no skin: the ground may run right up to a building's own wall.
                if (open ? a.near(b, 1) : a.clash(b)) bad.add(p + " and " + q + " overlap: " + a + " " + b);
            }
        }
        for (Door d : DOORS) for (String side : List.of(d.a(), d.b())) {
            if (boxes(side).stream().noneMatch(b -> touches(b, d.gap()))) bad.add("the door " + d.a() + " to " + d.b() + " does not open into " + side);
        }
        for (Port p : PORTS) for (String side : List.of(p.room(), "P1"))
            if (boxes(side).stream().noneMatch(b -> touches(b, p.gap()))) bad.add("the " + p.kind() + " port of " + p.room() + " does not open into " + side);
        for (Port p : PORTS) for (Door d : DOORS) if (p.gap().near(d.gap(), 0)) bad.add("the " + p.kind() + " port of " + p.room() + " is in a doorway");
        for (Lift l : LIFTS) for (int i = 0; i < l.stops().size(); i++) {
            int y = l.floors().get(i);
            if (y < l.box().y0() || y > l.box().y1() + 1) bad.add(l.name() + " does not reach " + l.stops().get(i));
        }
        // Everywhere can be walked to from every building on the terrace.
        for (Card c : CARDS.values()) if (c.id().startsWith("T")) {
            Set<String> seen = reach(c.id());
            for (String to : CARDS.keySet()) if (!seen.contains(to)) bad.add(to + " cannot be reached from " + c.id());
        }
        // And each of the eight has a lift of its own straight down, with no walk outside.
        for (int i = 1; i <= 8; i++) {
            String t = "T" + i;
            if (LIFTS.stream().noneMatch(l -> l.people() && l.stops().contains(t))) bad.add(t + " has no lift");
        }
        return bad;
    }

    /** Whether a doorway meets a room's open space face to face, over its whole width. */
    private static boolean touches(Box room, Box gap) {
        boolean x = gap.x0 == room.x1 + 1 || gap.x1 == room.x0 - 1, z = gap.z0 == room.z1 + 1 || gap.z1 == room.z0 - 1;
        boolean inX = gap.x0 >= room.x0 && gap.x1 <= room.x1, inZ = gap.z0 >= room.z0 && gap.z1 <= room.z1, inY = gap.y0 >= room.y0 && gap.y1 <= room.y1;
        return inY && (x && inZ || z && inX);
    }

    static Set<String> reach(String from) {
        Map<String, List<String>> next = new HashMap<>();
        java.util.function.BiConsumer<String, String> way = (a, b) -> {
            next.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
            next.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
        };
        for (Door d : DOORS) way.accept(d.a(), d.b());
        for (Link l : LINKS) way.accept(l.a(), l.b());
        for (Lift l : LIFTS) if (l.people()) for (String s : l.stops()) way.accept(l.id(), s);
        Set<String> seen = new HashSet<>(Set.of(from));
        var queue = new java.util.ArrayDeque<>(List.of(from));
        while (!queue.isEmpty()) for (String n : next.getOrDefault(queue.poll(), List.of())) if (seen.add(n)) queue.add(n);
        return seen;
    }
}
