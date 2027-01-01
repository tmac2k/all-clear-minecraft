package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradleLab;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.CradleSpec.Whole;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * X2: the dam turns the hall. A closed wheel chamber in the rock under the Power House holds nine more large wheels, and
 * their shaft meets the one from T4's three wheels in a gallery. From there four pairs of cogwheels, each large onto small,
 * step 4 turns a minute up to 64 and hand it to the shaft that stands in the Fluids Plant.
 *
 * <p>The water at every wheel stands as in CradleSpikes.Wheels. A gearbox that turns a shaft straight through turns it the
 * other way: the one under the junction is there for that, so that the port turns as the trunk wants it.
 */
public final class DamFeed {
    private DamFeed() {}

    private static final String PLATE = ControlTower.PLATE, STEEL = ControlTower.STEEL, ORANGE = ControlTower.ORANGE,
            BARS = "minecraft:iron_bars", LAMP = "minecraft:ochre_froglight", AIR = "minecraft:air";
    /** The chamber's wheels: their shaft's x and y, and their first and last z. Water falls at {@code X + SIDE}. */
    private static final int X = 24, Y = 91, Z0 = 128, Z1 = 136, SIDE = 2;

    public static List<Whole> wholes() {
        return List.of(new Whole("X2:dam_feed", new Box(10, 82, 122, 28, 101, 137), DamFeed::draw));
    }

    private static void draw(Builder b) {
        Kit c = Kit.at(b, 0, 0, 0, Direction.SOUTH);
        gallery(b, c);
        chamber(c);
        drive(c);
        wheels(c);
    }

    private static void chamber(Kit c) {
        c.fill(20, 86, 127, 28, 96, 137, PLATE).air(21, 87, 128, 27, 95, 136);
        c.fill(20, 86, 128, 28, 86, 136, STEEL).fill(20, 96, 128, 28, 96, 136, STEEL);
        for (int z : new int[]{127, 132, 137}) c.fill(20, 87, z, 20, 95, z, ORANGE).fill(28, 87, z, 28, 95, z, ORANGE);
        for (int y : new int[]{89, 93}) for (int z : new int[]{130, 134}) c.set(20, y, z, LAMP).set(28, y, z, LAMP);
        for (int x : new int[]{22, 26}) c.set(x, 91, 137, LAMP);
    }

    /** The room in front of the chamber, the well the gears hang in, and the cage of the shaft that comes down from T4. */
    private static void gallery(Builder b, Kit c) {
        c.fill(10, 86, 122, 28, 94, 127, PLATE).air(11, 87, 123, 27, 93, 126);
        c.fill(11, 86, 123, 27, 86, 126, STEEL).fill(10, 94, 122, 28, 94, 127, STEEL);
        for (int x = 10; x <= 28; x += 6) c.fill(x, 87, 122, x, 93, 122, ORANGE).fill(x, 87, 127, x, 93, 127, ORANGE);
        for (int x = 13; x <= 25; x += 6) c.set(x, 94, 125, LAMP).set(x, 90, 122, LAMP);
        // The gear well, down to the Fluids Plant's roof, railed round.
        c.fill(10, 82, 122, 15, 85, 127, PLATE).air(11, 82, 123, 14, 86, 126);
        c.set(10, 83, 125, LAMP).set(15, 83, 125, LAMP);
        c.fill(15, 87, 123, 15, 87, 126, BARS);
        // The cage up to the house.
        c.fill(11, 95, 123, 13, 98, 125, PLATE).air(12, 95, 124, 12, 98, 124);
        c.fill(11, 97, 123, 13, 97, 125, ORANGE).air(12, 97, 124, 12, 97, 124);
        c.set(13, 100, 124, BARS).set(11, 100, 124, BARS).set(12, 100, 125, BARS);
        // The chamber's door, drawn shut against its wall, and its name.
        c.fill(21, 87, 126, 23, 89, 126, STEEL);
        c.set(22, 87, 126, "createdeco:industrial_iron_door[facing=south,half=lower]|minecraft:iron_door[facing=south,half=lower]");
        c.set(22, 88, 126, "createdeco:industrial_iron_door[facing=south,half=upper]|minecraft:iron_door[facing=south,half=upper]");
        Lights.sign(Kit.at(b, 22, 89, 125, Direction.NORTH), "WHEEL CHAMBER/12 WHEELS/HER BEST WORK");
        c.set(26, 87, 123, "minecraft:barrel[facing=up]").set(27, 87, 123, "minecraft:barrel[facing=up]").set(27, 88, 123, "minecraft:barrel[facing=north]");
        c.set(27, 87, 126, "minecraft:grindstone[face=floor,facing=west]");
    }

    /** Every shaft and gear between the chamber, T4's shaft at (12, 101, 124) and the Fluids Plant's at (12, 81, 124). */
    private static void drive(Kit c) {
        // Down from the house, through its floor.
        c.set(12, 101, 124, "create:gearbox[axis=z]").fill(12, 92, 124, 12, 100, 124, "create:shaft[axis=y]");
        // The chamber's shaft: out through the wall, round the corner, to the junction.
        c.fill(X, Y, 125, X, Y, Z0 - 1, "create:shaft[axis=z]").set(X, Y, 124, "create:gearbox[axis=y]");
        c.fill(13, Y, 124, X - 1, Y, 124, "create:shaft[axis=x]").set(12, Y, 124, "create:gearbox[axis=z]");
        c.set(12, 90, 124, "create:gearbox[axis=z]");
        // Four times large onto small, over to the other line and back: 4, 8, 16, 32, 64.
        for (int i = 0; i < 4; i++) {
            int y = 89 - 2 * i;
            boolean a = i % 2 == 0;
            c.set(a ? 12 : 13, y, a ? 124 : 125, "create:large_cogwheel[axis=y]").set(a ? 13 : 12, y, a ? 125 : 124, "create:cogwheel[axis=y]");
            if (i < 3) c.set(a ? 13 : 12, y - 1, a ? 125 : 124, "create:shaft[axis=y]");
        }
        c.set(12, 82, 124, "create:shaft[axis=y]");
    }

    private static void wheels(Kit c) {
        for (int z = Z0; z <= Z1; z++) {
            c.set(X, Y, z, "create:large_water_wheel[axis=z,extension=" + (z > Z0) + "]");
            // The trough the source stands in: without its other side the water would run over the wheel.
            c.set(X + SIDE - 1, Y + 4, z, STEEL).set(X + SIDE + 1, Y + 4, z, STEEL);
        }
        for (int z = Z0; z <= Z1; z++) {
            c.set(X + SIDE, Y + 4, z, "minecraft:water");
            c.fill(X + SIDE, Y - 4, z, X + SIDE, Y + 3, z, "minecraft:water[level=8]");
        }
    }

    // ---------------------------------------------------------------- checks

    public static void checks(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("feed", () -> new Feed(Rotation.NONE));
        to.put("feed-turned", () -> new Feed(Rotation.CLOCKWISE_90));
    }

    /** T4, W6, the trunk and the feed: the port's turning, the network's force, whole shafts and dry rock. */
    static final class Feed implements CradleLab.Check {
        private final Rotation site;
        private CradleLab lab;
        private BlockPos origin;
        /** Every turning block drawn, in lab coordinates, with its id. */
        private final Map<BlockPos, String> drawn = new LinkedHashMap<>();
        private final List<ChunkPos> held = new ArrayList<>();

        Feed(Rotation site) { this.site = site; }

        private BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(site)); }

        private Builder live(int x0, int z0, int x1, int z1) {
            var box = BoundingBox.fromCorners(at(x0, 0, z0).atY(lab.level.getMinBuildHeight()), at(x1, 0, z1).atY(lab.level.getMaxBuildHeight() - 1));
            return Builder.live(lab.level, box, origin, site);
        }

        @Override
        public void start(CradleLab lab) {
            this.lab = lab;
            origin = lab.at.atY(0);
            BlockPos a = at(-32, 0, 96).subtract(lab.at), b = at(168, 0, 160).subtract(lab.at);
            lab.hold(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()));
        }

        private BlockPos rel(BlockPos p) { return at(p.getX(), p.getY(), p.getZ()).subtract(lab.at); }

        private String id(BlockPos p) { return BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(at(p.getX(), p.getY(), p.getZ())).getBlock()).toString(); }

        private void draw() {
            for (String s : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, s, false, BlockPos.ZERO, null);
            Builder all = live(-30, 98, 160, 158);
            // Open air round the chamber, so that a leak shows.
            CradleRooms.box(all, 9, 70, 100, 40, 112, 150, Kit.state(AIR));
            CradleRooms.box(all, 8, 70, 112, 150, 76, 120, Kit.state(AIR));
            for (String room : new String[]{"T4", "W6"}) CradleRooms.room(all, room);
            for (String room : new String[]{"T4", "W6"}) for (var w : CradleRooms.SPECS.get(room).whole) w.draw().accept(all);
            for (var p : CradlePlan.PORTS) if (p.kind() == CradlePlan.Kind.SHAFT) CradleRooms.box(all, p.gap().x0(), p.gap().y0(), p.gap().z0(), p.gap().x0(), p.gap().y0(), p.gap().z1(), Kit.state("create:shaft[axis=z]"));
            for (var w : Trunk.wholes()) w.draw().accept(all);
            for (BlockPos p : BlockPos.betweenClosed(10, 70, 110, 148, 101, 143)) {
                String id = id(p);
                if (id.matches("create:.*(shaft|gearbox|cogwheel|water_wheel|belt|chain_drive)")) drawn.put(p.immutable(), id);
            }
        }

        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 1) draw();
            if (t == 200) {      // as in the world: once the belts have settled
                for (var w : wholes()) w.draw().accept(live(-30, 98, 160, 158));
                // What the feed itself put in the place of T4's shaft end counts from here on.
                drawn.keySet().removeIf(p -> p.getX() >= 10 && p.getX() <= 28 && p.getY() >= 82 && p.getZ() >= 122 && p.getZ() <= 137);
                for (BlockPos p : BlockPos.betweenClosed(10, 82, 122, 28, 101, 137)) if (id(p).matches("create:.*(shaft|gearbox|cogwheel|water_wheel|belt|chain_drive)")) drawn.put(p.immutable(), id(p));
            }
            if (t < 600) return null;
            var bad = new ArrayList<String>();
            BlockPos port = new BlockPos(15, 74, 121), r = rel(port);
            int onZ = site.rotate(Direction.SOUTH).getAxisDirection().getStep();
            float v = lab.speed(r.getX(), r.getY(), r.getZ());
            var net = lab.tag(r.getX(), r.getY(), r.getZ()).getCompound("Network");
            float cap = net.getFloat("Capacity"), used = net.getFloat("Stress");
            if (v != 64 * onZ) bad.add("port " + v + " not " + 64 * onZ);
            if (cap < 6000) bad.add("capacity under 6000");
            int broken = 0;
            for (var e : drawn.entrySet()) if (!id(e.getKey()).equals(e.getValue())) {
                if (broken++ < 4) bad.add("broken " + e.getValue() + " at " + e.getKey().toShortString());
            }
            int wet = 0;
            String first = "";
            for (BlockPos p : BlockPos.betweenClosed(9, 70, 110, 40, 101, 150)) {
                if (p.getX() > 20 && p.getX() < 28 && p.getY() > 86 && p.getY() < 96 && p.getZ() > 127 && p.getZ() < 137) continue;
                // T4 and W6 hold water of their own.
                if (p.getY() < 82 || p.getY() > 98) continue;
                if (!lab.level.getFluidState(at(p.getX(), p.getY(), p.getZ())).isEmpty() && wet++ == 0) first = " first at " + p.toShortString();
            }
            if (wet > 0) bad.add(wet + " wet blocks outside the chamber," + first);
            StringBuilder speeds = new StringBuilder();
            for (int[] q : new int[][]{{X, Y, Z0}, {2, 101, 129}, {12, 101, 124}, {12, 92, 124}, {12, 82, 124}}) {
                BlockPos s = rel(new BlockPos(q[0], q[1], q[2]));
                speeds.append(' ').append(q[0]).append(',').append(q[1]).append(',').append(q[2]).append('=').append(lab.speed(s.getX(), s.getY(), s.getZ()));
            }
            String s = "port " + v + " RPM, capacity " + cap + ", stress " + used + ", " + drawn.size() + " turning blocks, RPM" + speeds;
            for (ChunkPos c : held) lab.level.setChunkForced(c.x, c.z, false);
            return bad.isEmpty() ? "PASS " + s : "FAIL " + s + "; " + bad;
        }
    }
}
