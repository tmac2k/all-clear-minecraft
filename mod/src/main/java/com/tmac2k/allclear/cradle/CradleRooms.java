package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradlePlan.Card;
import com.tmac2k.allclear.cradle.rooms.*;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Every room and who draws it. All 43 are here from the start, so no builder ever has to edit this list: a card's own
 * file is the only one its builder changes. Doors, ports and shafts are cut afterwards, whatever a room has drawn there.
 */
public final class CradleRooms implements Design {
    public static final String NAME = "cradle01";
    static final Map<String, BiConsumer<Builder, Card>> ROOMS = new LinkedHashMap<>();
    /** What the finished rooms say about themselves; a room that isn't here is still a grey box. */
    public static final Map<String, CradleSpec> SPECS = new LinkedHashMap<>();
    static final BlockState AIR = Blocks.AIR.defaultBlockState();

    static {
        ROOMS.put("W1", Dispatch::build);
        ROOMS.put("W2", FirstLoop::build);
        ROOMS.put("W3", AssemblyShop::build);
        ROOMS.put("W4", Smeltery::build);
        ROOMS.put("W5", OreHall::build);
        ROOMS.put("W6", FluidsPlant::build);
        ROOMS.put("W7", CrewLobby::build);
        ROOMS.put("W8", GrowRoom::build);
        ROOMS.put("W9", AccordWorkshop::build);
        ROOMS.put("W10", ComponentLab::build);
        ROOMS.put("W11", StorageCore::build);
        ROOMS.put("H1", Airlock::build);
        ROOMS.put("H2", ControlRoom::build);
        ROOMS.put("H3", ReactorHall::build);
        ROOMS.put("H4", TurbineHall::build);
        ROOMS.put("H5", FuelWorks::build);
        ROOMS.put("H6", PelletRoom::build);
        ROOMS.put("H7", WasteVault::build);
        ROOMS.put("H8", BatteryRoom::build);
        ROOMS.put("D1", DeepHall::build);
        ROOMS.put("D2", OreDock::build);
        ROOMS.put("D3", ServiceBay::build);
        ROOMS.put("D4", QuietRoom::build);
        ROOMS.put("P1", Spine::build);
        ROOMS.put("P2", YellowHall::build);
        ROOMS.put("P3", DriveHall::build);
        ROOMS.put("P4", MainTunnel::build);
        ROOMS.put("C1", Geode::build);
        ROOMS.put("C2", LakeCavern::build);
        ROOMS.put("C3", SortingRoom::build);
        ROOMS.put("C4", BuilderCavern::build);
        ROOMS.put("T1", ControlTower::build);
        ROOMS.put("T2", OreWorks::build);
        ROOMS.put("T3", StorageHall::build);
        ROOMS.put("T4", PowerHouse::build);
        ROOMS.put("T5", Greenhouse::build);
        ROOMS.put("T6", CoreLibrary::build);
        ROOMS.put("T7", TestBay::build);
        ROOMS.put("T8", LivingQuarters::build);
        ROOMS.put("T9", Grounds::build);
        ROOMS.put("T10", SunDeck::build);
        ROOMS.put("T11", MountainEdge::build);
        ROOMS.put("T12", RoofGarden::build);
        SPECS.put("W2", FirstLoop.SPEC);
        SPECS.put("W7", CrewLobby.SPEC);
        SPECS.put("W5", OreHall.SPEC);
        SPECS.put("W11", StorageCore.SPEC);
        SPECS.put("H3", ReactorHall.SPEC);
        SPECS.put("D1", DeepHall.SPEC);
        SPECS.put("P1", Spine.SPEC);
        SPECS.put("W9", AccordWorkshop.SPEC);
        SPECS.put("H1", Airlock.SPEC);
        SPECS.put("W3", AssemblyShop.SPEC);
        SPECS.put("H8", BatteryRoom.SPEC);
        SPECS.put("C4", BuilderCavern.SPEC);
        SPECS.put("W10", ComponentLab.SPEC);
        SPECS.put("H2", ControlRoom.SPEC);
        SPECS.put("T1", ControlTower.SPEC);
        SPECS.put("T6", CoreLibrary.SPEC);
        SPECS.put("W1", Dispatch.SPEC);
        SPECS.put("P3", DriveHall.SPEC);
        SPECS.put("W6", FluidsPlant.SPEC);
        SPECS.put("H5", FuelWorks.SPEC);
        SPECS.put("C1", Geode.SPEC);
        SPECS.put("T5", Greenhouse.SPEC);
        SPECS.put("T9", Grounds.SPEC);
        SPECS.put("W8", GrowRoom.SPEC);
        SPECS.put("C2", LakeCavern.SPEC);
        SPECS.put("T8", LivingQuarters.SPEC);
        SPECS.put("P4", MainTunnel.SPEC);
        SPECS.put("T11", MountainEdge.SPEC);
        SPECS.put("D2", OreDock.SPEC);
        SPECS.put("T2", OreWorks.SPEC);
        SPECS.put("H6", PelletRoom.SPEC);
        SPECS.put("T4", PowerHouse.SPEC);
        SPECS.put("D4", QuietRoom.SPEC);
        SPECS.put("T12", RoofGarden.SPEC);
        SPECS.put("D3", ServiceBay.SPEC);
        SPECS.put("W4", Smeltery.SPEC);
        SPECS.put("C3", SortingRoom.SPEC);
        SPECS.put("T3", StorageHall.SPEC);
        SPECS.put("T10", SunDeck.SPEC);
        SPECS.put("T7", TestBay.SPEC);
        SPECS.put("H4", TurbineHall.SPEC);
        SPECS.put("H7", WasteVault.SPEC);
        SPECS.put("P2", YellowHall.SPEC);
    }

    @Override
    public void build(Builder b) {
        CradleSite.ground(b);
        for (Card c : CradlePlan.CARDS.values()) draw(b, c.id());
        cut(b, id -> true);
        Wild.grow(b);
    }

    /** One room by itself, with its doors, ports and lift: for the check of a room. */
    public static void room(Builder b, String id) {
        draw(b, id);
        cut(b, id::equals);
    }

    /** A builder for all of a box at once, in a world that is there already. */
    static Builder around(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos origin, net.minecraft.world.level.block.Rotation site, Box a) {
        return Builder.live(level, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(origin.offset(new net.minecraft.core.BlockPos(a.x0() - 2, a.y0() - 2, a.z0() - 2).rotate(site)), origin.offset(new net.minecraft.core.BlockPos(a.x1() + 2, a.y1() + 2, a.z1() + 2).rotate(site))), origin, site);
    }

    private static void draw(Builder b, String id) {
        Card c = CradlePlan.CARDS.get(id);
        if (c.boxes().stream().anyMatch(x -> here(b, x))) ROOMS.get(id).accept(b, c);
    }

    /** The ways into a room, cut through whatever it has drawn there. All shafts first: a door may be cut in one. */
    private static void cut(Builder b, java.util.function.Predicate<String> of) {
        for (var l : CradlePlan.LIFTS) if (l.stops().stream().anyMatch(of) && here(b, l.box())) {
            Box s = l.box();
            shell(b, s, Blocks.POLISHED_ANDESITE.defaultBlockState());
            for (int i = 0; i < l.floors().size(); i++) {
                // The shafts that stand inside a room open towards its door.
                int y = l.floors().get(i), z = s.z0() < 112 ? s.z1() + 1 : s.z0() - 1;
                if (l.people() && !l.id().equals("HOT") && !l.id().equals("DEEP")) box(b, s.x0(), y, z, s.x1(), y + 2, z, AIR);
            }
        }
        for (var d : CradlePlan.DOORS) if ((of.test(d.a()) || of.test(d.b())) && here(b, d.gap())) {
            Box g = d.gap();
            box(b, g.x0(), g.y0() - 1, g.z0(), g.x1(), g.y0() - 1, g.z1(), Blocks.ORANGE_CONCRETE.defaultBlockState());
            box(b, g.x0(), g.y0(), g.z0(), g.x1(), g.y1(), g.z1(), AIR);
        }
        for (var p : CradlePlan.PORTS) if (of.test(p.room()) && here(b, p.gap())) {
            Box g = p.gap();
            // The hall's line shaft turns every room's; the others are stopped up until the trunk is joined to them.
            BlockState shaft = p.kind() == CradlePlan.Kind.SHAFT ? Builder.foreign("create:shaft", "axis=z") : null;
            box(b, g.x0(), g.y0(), g.z0(), g.x1(), g.y1(), g.z1(), shaft != null ? shaft : Blocks.ORANGE_TERRACOTTA.defaultBlockState());
        }
        // Last, for a door cut afterwards would take its frames away.
        for (var l : CradlePlan.LIFTS) if (l.people() && l.stops().stream().anyMatch(of) && here(b, new Box(l.box().x0() - 6, 0, l.box().z0() - 6, l.box().x1() + 6, 0, l.box().z1() + 6))) Lifts.draw(b, l);
    }

    /** Whether any of a box, skin and all, is in the chunk being drawn. */
    static boolean here(Builder b, Box x) {
        for (int i = x.x0() - 1; ; i = Math.min(i + 16, x.x1() + 1)) {
            for (int k = x.z0() - 1; ; k = Math.min(k + 16, x.z1() + 1)) {
                if (b.columnInChunk(i, k)) return true;
                if (k == x.z1() + 1) break;
            }
            if (i == x.x1() + 1) break;
        }
        return false;
    }

    /** {@link Builder#fill}, a column at a time: only the columns in this chunk cost anything. */
    public static void box(Builder b, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (b.columnInChunk(x, z)) for (int y = y0; y <= y1; y++) b.set(x, y, z, s);
    }

    /** An empty box: its skin in one block and air inside. */
    static void shell(Builder b, Box s, BlockState wall) {
        for (int x = s.x0() - 1; x <= s.x1() + 1; x++) for (int z = s.z0() - 1; z <= s.z1() + 1; z++) if (b.columnInChunk(x, z)) {
            boolean side = x < s.x0() || x > s.x1() || z < s.z0() || z > s.z1();
            for (int y = Math.max(-63, s.y0() - 1); y <= s.y1() + 1; y++) b.set(x, y, z, side || y < s.y0() || y > s.y1() ? wall : AIR);
        }
    }

    /** What a room is until its builder comes: a grey box with a light every eight blocks. Never shipped. */
    public static void grey(Builder b, Card c) {
        if (c.open()) return;
        for (Box s : c.boxes()) shell(b, s, (c.key() ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState());
        // Rooms of more than one box are open to each other.
        for (Box s : c.boxes()) box(b, s.x0(), s.y0(), s.z0(), s.x1(), s.y1(), s.z1(), AIR);
        Box s = c.box();
        for (int x = s.x0() + 4; x < s.x1(); x += 8) for (int z = s.z0() + 4; z < s.z1(); z += 8) if (b.columnInChunk(x, z)) b.set(x, s.y1() + 1, z, Blocks.OCHRE_FROGLIGHT.defaultBlockState());
    }
}
