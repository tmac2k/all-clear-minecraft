package com.tmac2k.allclear.cradle.rooms;

import com.tmac2k.allclear.cradle.CradleLab;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.CradlePlan.Lift;
import com.tmac2k.allclear.cradle.CradleRooms;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * The lifts (M2): cabins, machine houses, call buttons and backup pads.
 *
 * <p>Each lift is written in one frame, seen from outside its landing door: {@code u} to the right, {@code d} out of
 * the door towards the rider, the cabin on u and d of -1 to 1, its front wall at d = 1 and the landing doors at d = 2.
 * The machine house sits on the shaft: u -2..3, d -3..1, five high from the block over {@code box.y1()}.
 */
public final class Lifts {
    private Lifts() {}

    private static final String PALE = "allclear:hull_plate";
    private static final String STEEL = "allclear:hull_plate_dark|minecraft:polished_deepslate", RIB = "minecraft:orange_concrete",
            WHITE = "minecraft:white_concrete", PAD = "elevatorid:elevator_orange|minecraft:orange_wool", AIR = "minecraft:air";

    /** Where a lift's cabin stands, which way its doors look, and where its backup pads are. */
    private record Frame(int px, int pz, Direction out, int padU, int padD) {
        Kit at(Builder b, int y) { return Kit.at(b, px, y, pz, out); }
    }

    private static Frame frame(Lift l) {
        Box s = l.box();
        // The two wide shafts: the cabin stands against the door side, the rest of the shaft is solid.
        if (l.id().equals("HOT")) return new Frame(s.x1() - 1, (s.z0() + s.z1()) / 2, Direction.EAST, -2, 6);
        if (l.id().equals("DEEP")) return new Frame((s.x0() + s.x1()) / 2, s.z0() + 1, Direction.NORTH, 2, 4);
        return new Frame(s.x0() + 1, s.z0() + 1, s.z0() < 112 ? Direction.SOUTH : Direction.NORTH, -2, 3);
    }

    /** The pulley, in lab coordinates: what {@link #wake} wants, once turned into the world. */
    public static BlockPos pulley(Lift l) {
        Frame f = frame(l);
        return new BlockPos(f.px, l.box().y1(), f.pz);
    }

    /** The machine house, in lab coordinates: its floor is the shaft's lid. */
    public static Box house(Lift l) {
        Kit h = frame(l).at(null, l.box().y1() + 1);
        return span(h.spot(-2, 0, -3), h.spot(3, 4, 1));
    }

    /** The two backup pads (the floor block under the rider's feet), from the bottom up. */
    public static List<BlockPos> pads(Lift l) {
        Frame f = frame(l);
        List<BlockPos> out = new ArrayList<>();
        for (int y : l.floors()) out.add(f.at(null, y).spot(f.padU, -1, f.padD));
        return out;
    }

    /** Every block {@link #whole} and {@link #draw} touch lies in this. */
    public static Box area(Lift l) {
        Box s = l.box(), h = house(l);
        BlockPos pad = pads(l).get(0);
        return new Box(Math.min(Math.min(s.x0() - 1, h.x0()), pad.getX()), l.floors().get(0) - 2, Math.min(Math.min(s.z0() - 1, h.z0()), pad.getZ()),
                Math.max(Math.max(s.x1() + 1, h.x1()), pad.getX()), h.y1(), Math.max(Math.max(s.z1() + 1, h.z1()), pad.getZ()));
    }

    /** Whether this block, in lab coordinates, is a landing's door: only the cabin may open it, or someone walks into an empty shaft. */
    public static boolean landingDoor(BlockPos p) {
        for (Lift l : CradlePlan.LIFTS) {
            if (!l.people()) continue;
            Frame f = frame(l);
            for (int y : l.floors()) if (p.equals(f.at(null, y).spot(0, 0, 2)) || p.equals(f.at(null, y).spot(0, 1, 2))) return true;
        }
        return false;
    }

    /** Tells the cabin's panel what its floors are called. Once the cabin lives: Create makes the contacts its own only then. */
    public static void name(ServerLevel level, BlockPos origin, Rotation site, Lift l) {
        for (int i = 0; i < l.floors().size(); i++) {
            var be = level.getBlockEntity(origin.offset(frame(l).at(null, l.floors().get(i)).spot(1, 2, 2).rotate(site)));
            if (be == null) continue;
            try {
                be.getClass().getMethod("updateName", String.class, String.class).invoke(be, i == 0 ? "DOWN" : "UP", CradlePlan.CARDS.get(l.stops().get(i)).name());
            } catch (ReflectiveOperationException e) {
                com.tmac2k.allclear.AllClear.LOGGER.warn("Could not name a floor of the lift {}", l.id(), e);
            }
        }
    }

    private static Box span(BlockPos a, BlockPos b) {
        return new Box(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }

    private static String door(String half) { return door(half, false); }

    private static String door(String half, boolean open) {
        String p = "[facing=south,half=" + half + ",hinge=left,open=" + open + (open ? ",visible=false]" : "]");
        return "create:framed_glass_door" + p + "|create:andesite_door" + p + "|minecraft:iron_door" + p;
    }

    // ---------------------------------------------------------------- drawn a chunk at a time

    /** Shaft, landings, signs, buttons and pads. After the rooms and after their shafts and doors are cut. */
    public static void draw(Builder b, Lift l) {
        if (!l.people()) return;
        Frame f = frame(l);
        Box s = l.box();
        int low = l.floors().get(0), high = l.floors().get(1), top = s.y1();
        // The lining: everything in the shaft's box and skin but the cabin's own three by three.
        BlockPos back = f.at(null, 0).spot(0, 0, -2), contact = f.at(null, 0).spot(1, 0, 2);
        for (int x = s.x0() - 1; x <= s.x1() + 1; x++) for (int z = s.z0() - 1; z <= s.z1() + 1; z++) {
            if (!b.columnInChunk(x, z)) continue;
            Kit k = Kit.at(b, x, 0, z, f.out);
            if (Math.abs(x - f.px) <= 1 && Math.abs(z - f.pz) <= 1) {
                k.set(0, low - 2, 0, STEEL);
                continue;
            }
            for (int y = low - 2; y <= top; y++) {
                if (x == contact.getX() && z == contact.getZ() && (y == low + 2 || y == high + 2)) continue;     // the contacts go in whole
                int m = Math.floorMod(y - low, 4);
                k.set(0, y, 0, m == 3 ? RIB : m == 1 && x == back.getX() && z == back.getZ() ? "allclear:light_strip_warm_white[facing=south,across=true]|minecraft:ochre_froglight" : STEEL);
            }
        }
        for (int i = 0; i < l.floors().size(); i++) {
            int y = l.floors().get(i);
            Kit p = f.at(b, y);
            // The front, as the room sees it: pale between two dark posts, a vent in every other band, and a lamp each side over the door.
            for (int v = 4; v <= 11 && y + v <= (i + 1 < l.floors().size() ? l.floors().get(i + 1) - 3 : top); v++) {
                boolean band = Math.floorMod(v, 4) == 3;
                if (!band) p.fill(-1, v, 2, 1, v, 2, PALE);
                if (v % 4 == 1) p.set(0, v, 2, "allclear:hull_vent[facing=south]");
            }
            for (int u : new int[]{-2, 2}) p.set(u, 3, 2, "minecraft:ochre_froglight");
            // The frame, the door and the sill.
            p.fill(-1, -1, 2, 1, -1, 2, RIB).fill(-1, 0, 2, -1, 3, 2, RIB).fill(1, 0, 2, 1, 1, 2, RIB).set(1, 3, 2, RIB).fill(0, 2, 2, 0, 3, 2, RIB);
            p.set(0, 0, 2, door("lower")).set(0, 1, 2, door("upper"));
            p.set(1, 2, 3, "minecraft:polished_blackstone_button[face=wall,facing=south]");
            // This floor's name over the door, and beside it where the lift goes.
            Lights.sign(p.to(0, 3, 3), lines("", CradlePlan.CARDS.get(l.stops().get(i)).name()));
            Lights.sign(p.to(-1, 3, 3), lines("LIFT", CradlePlan.CARDS.get(l.stops().get(1 - i)).name()));
            Lights.sign(p.to(1, 3, 3), "CALL THE LIFT/PRESS BUTTON/BELOW");
            Lights.sign(p.to(-1, 2, 3), "NO LIFT?/ORANGE PAD:/JUMP = UP/SNEAK = DOWN");
            p.set(f.padU, -1, f.padD, PAD).air(f.padU, 0, f.padD, f.padU, 1, f.padD);
        }
    }

    /** A name as a sign has it: capitals, fifteen letters a line, after a first line if there is one. */
    private static String lines(String first, String name) {
        StringBuilder out = new StringBuilder(first), line = new StringBuilder();
        for (String w : name.toUpperCase(java.util.Locale.ROOT).split(" ")) {
            if (line.length() > 0 && line.length() + w.length() + 1 > 15) {
                out.append(out.length() > 0 ? "/" : "").append(line);
                line.setLength(0);
            }
            line.append(line.length() > 0 ? " " : "").append(w);
        }
        return out.append(out.length() > 0 ? "/" : "").append(line).toString();
    }

    // ---------------------------------------------------------------- put in whole

    /** The cabin at the upper floor, the contacts, the pulley and the water wheel that turns it. Then {@link #wake}. */
    public static void whole(Builder b, Lift l) {
        if (!l.people()) return;
        Frame f = frame(l);
        int low = l.floors().get(0), high = l.floors().get(1), top = l.box().y1();
        CradleRooms.box(b, f.px - 1, low - 1, f.pz - 1, f.px + 1, top, f.pz + 1, Kit.state(AIR));

        // The machine house: a shut box of dark steel with an orange rim.
        Kit h = f.at(b, top + 1);
        h.fill(-2, 0, -3, 3, 4, 1, STEEL);
        h.fill(-2, 4, -3, 3, 4, -3, RIB).fill(-2, 4, 1, 3, 4, 1, RIB).fill(-2, 4, -3, -2, 4, 1, RIB).fill(3, 4, -3, 3, 4, 1, RIB);
        h.air(-1, 1, -2, 1, 3, 0);
        // Water falls past the wheel's right side in a closed column one block square.
        h.set(2, 3, -2, "minecraft:water").set(2, 2, -2, "minecraft:water[level=8]").set(2, 1, -2, "minecraft:water[level=8]");
        h.set(0, 2, -2, "create:large_water_wheel[axis=z,extension=false]");
        h.set(0, 2, -1, "create:shaft[axis=z]").set(0, 2, 0, "create:large_cogwheel[axis=z]");
        h.set(0, 1, 0, "create:rotation_speed_controller[axis=x]").data(0, 1, 0, t -> t.putInt("ScrollValue", 64));
        h.set(-1, 1, 0, "create:gearbox[axis=z]").set(-1, 0, 0, "create:shaft[axis=y]").set(-1, -1, 0, "create:gearbox[axis=z]");
        h.set(0, -1, 0, "create:elevator_pulley[facing=south]");

        // The cabin.
        Kit c = f.at(b, high);
        c.fill(-1, -1, -1, 1, -1, 1, WHITE).set(0, -1, 0, RIB);
        c.fill(-1, 3, -1, 1, 3, 1, WHITE).set(0, 3, 0, "minecraft:ochre_froglight");
        for (int u : new int[]{-1, 1}) for (int d : new int[]{-1, 1}) c.fill(u, 0, d, u, 2, d, RIB).set(u, 3, d, RIB);
        c.fill(0, 0, -1, 0, 2, -1, "minecraft:glass_pane").fill(1, 0, 0, 1, 2, 0, "minecraft:glass_pane");
        c.set(-1, 0, 0, WHITE).set(-1, 1, 0, "create:contraption_controls[facing=east]|minecraft:glass_pane").set(-1, 2, 0, "minecraft:glass_pane");
        c.set(0, 1, -1, WHITE);
        Lights.sign(c.to(0, 1, 0), "TO RIDE:/SCROLL ON PANEL/TO PICK FLOOR/CLICK TO GO");
        // Create's own lift doors: the cabin's opens the landing's when it arrives, and shuts it before leaving.
        // Both stand open: a cabin that has not yet travelled leaves its doors as they are, and shuts them when it goes.
        c.set(0, 0, 1, door("lower", true)).set(0, 1, 1, door("upper", true)).set(0, 2, 1, WHITE);
        f.at(b, high).set(0, 0, 2, door("lower", true)).set(0, 1, 2, door("upper", true));
        c.set(1, 2, 1, "create:redstone_contact[facing=south]");
        for (int y : l.floors()) f.at(b, y).set(1, 2, 2, "create:redstone_contact[facing=north]");
        BlockPos a = c.spot(-1, -1, -1), z = c.spot(1, 3, 1);
        b.glue(a.getX(), a.getY(), a.getZ(), z.getX(), z.getY(), z.getZ());
    }

    /**
     * Brings the cabin to life, as a player's click on the pulley would. Does nothing if the pulley has its cabin
     * already, or isn't turning yet: call again then. {@code pulley} is the world's position.
     */
    public static void wake(ServerLevel level, BlockPos pulley) {
        var be = level.getBlockEntity(pulley);
        if (be == null || !BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString().equals("create:elevator_pulley")) return;
        var tag = be.saveWithoutMetadata(level.registryAccess());
        if (tag.getBoolean("Running") || tag.getFloat("Speed") == 0) return;
        // What a click would do on the next tick, done now, so the cabin can also be told it has arrived:
        // Create opens a lift's doors only after a journey, and this cabin starts where it is wanted.
        try {
            var assemble = be.getClass().getDeclaredMethod("assemble");
            assemble.setAccessible(true);
            assemble.invoke(be);
            var arrived = be.getClass().getDeclaredField("arrived");
            arrived.setAccessible(true);
            arrived.setBoolean(be, true);
        } catch (ReflectiveOperationException e) {
            com.tmac2k.allclear.AllClear.LOGGER.warn("Could not start the lift at {}", pulley, e);
        }
    }

    // ---------------------------------------------------------------- checks

    /** Lab checks, by name. */
    public static void checks(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("lifts", () -> new Ride("L7", Rotation.NONE));
        to.put("lifts-deep", () -> new Ride("DEEP", Rotation.NONE));
        to.put("lifts-hot", () -> new Ride("HOT", Rotation.NONE));
        to.put("lifts-turned", () -> new Ride("L7", Rotation.CLOCKWISE_90));
        to.put("lifts-north", () -> new Ride("L1", Rotation.NONE));       // doors looking south, as the north rooms' do
        for (String id : List.of("HOT", "DEEP", "L7", "L1")) {
            to.put("lifts-new-" + id, () -> new Unridden(id));
            to.put("lifts-new-" + id + "-again", () -> new UnriddenAgain(id));
        }
    }

    /** The same ride, but called from both floors within a second (X9): it comes to rest, and still answers. */
    public static CradleLab.Check twoCalls() {
        Ride r = new Ride("L7", Rotation.NONE);
        r.both = true;
        return r;
    }

    /** A lift drawn in rock with a little room before each door; a pig goes down by the lower button and up by the upper one. */
    private static class Ride implements CradleLab.Check {
        final Lift l;
        final Rotation site;
        final Frame f;
        CradleLab lab;
        BlockPos origin;
        Entity pig;
        float up;
        int phase, since, travelled;
        boolean both;
        int rested, sent = -1;

        Ride(String id, Rotation site) {
            l = CradlePlan.LIFTS.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
            this.site = site;
            f = frame(l);
        }

        BlockPos at(BlockPos p) { return origin.offset(p.rotate(site)); }

        /** A spot of the lift's frame at a floor, in the world. */
        BlockPos spot(int floor, int u, int v, int d) { return at(f.at(null, l.floors().get(floor)).spot(u, v, d)); }

        public void start(CradleLab lab) {
            this.lab = lab;
            origin = lab.at.atY(0).offset(new BlockPos(-(l.box().x0() & ~15), 0, -(l.box().z0() & ~15)).rotate(site));
            Box a = area(l);
            BlockPos p = at(new BlockPos(a.x0() - 12, 0, a.z0() - 12)).subtract(lab.at), q = at(new BlockPos(a.x1() + 12, 0, a.z1() + 12)).subtract(lab.at);
            lab.hold(Math.min(p.getX(), q.getX()), Math.min(p.getZ(), q.getZ()), Math.max(p.getX(), q.getX()), Math.max(p.getZ(), q.getZ()));
        }

        Builder builder(BlockPos a, BlockPos b) { return Builder.live(lab.level, BoundingBox.fromCorners(a, b), origin, site); }

        void build() {
            Box a = area(l), s = l.box();
            BlockPos p = at(new BlockPos(a.x0() - 10, 0, a.z0() - 10)), q = at(new BlockPos(a.x1() + 10, 0, a.z1() + 10));
            Builder all = builder(p.atY(lab.level.getMinBuildHeight()), q.atY(lab.level.getMaxBuildHeight() - 1));
            CradleRooms.box(all, a.x0() - 3, a.y0() - 2, a.z0() - 3, a.x1() + 3, a.y1() + 2, a.z1() + 3, Kit.state("minecraft:deepslate"));
            // What the site does first: a room before each door, then the shaft and the doorway cut.
            for (int y : l.floors()) f.at(all, y).air(-3, 0, 3, 3, 4, 7);
            CradleRooms.box(all, s.x0(), s.y0(), s.z0(), s.x1(), s.y1(), s.z1(), Kit.state(AIR));
            for (int y : l.floors()) f.at(all, y).air(-1, 0, 2, 1, 2, 2);
            for (var d : CradlePlan.DOORS) if (d.a().equals(l.id()) || d.b().equals(l.id())) {
                Box g = d.gap();
                CradleRooms.box(all, g.x0(), g.y0(), g.z0(), g.x1(), g.y1(), g.z1(), Kit.state(AIR));
            }
            // Chunk by chunk over the lift, then the whole parts.
            BlockPos c = at(new BlockPos(a.x0(), 0, a.z0())), e = at(new BlockPos(a.x1(), 0, a.z1()));
            for (int x = Math.min(c.getX(), e.getX()) >> 4; x <= Math.max(c.getX(), e.getX()) >> 4; x++)
                for (int z = Math.min(c.getZ(), e.getZ()) >> 4; z <= Math.max(c.getZ(), e.getZ()) >> 4; z++)
                    Lifts.draw(builder(new BlockPos(x << 4, lab.level.getMinBuildHeight(), z << 4), new BlockPos((x << 4) + 15, lab.level.getMaxBuildHeight() - 1, (z << 4) + 15)), l);
            Lifts.whole(all, l);
        }

        net.minecraft.nbt.CompoundTag tag() {
            var be = lab.level.getBlockEntity(at(pulley(l)));
            return be == null ? new net.minecraft.nbt.CompoundTag() : be.saveWithoutMetadata(lab.level.registryAccess());
        }

        boolean open(int floor) {
            var s = lab.level.getBlockState(spot(floor, 0, 0, 2));
            return s.hasProperty(BlockStateProperties.OPEN) && s.getValue(BlockStateProperties.OPEN);
        }

        void press(int floor) {
            BlockPos r = spot(floor, 1, 2, 3).subtract(lab.at);
            lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
        }

        /** Water anywhere but the three blocks of the column; -1 if the column is not whole. */
        int strayWater() {
            Box a = area(l);
            Kit h = f.at(null, l.box().y1() + 1);
            int stray = 0, own = 0;
            for (BlockPos p : BlockPos.betweenClosed(new BlockPos(a.x0() - 3, a.y0() - 2, a.z0() - 3), new BlockPos(a.x1() + 3, a.y1() + 2, a.z1() + 3))) {
                if (lab.level.getFluidState(at(p)).isEmpty()) continue;
                if (p.equals(h.spot(2, 1, -2)) || p.equals(h.spot(2, 2, -2)) || p.equals(h.spot(2, 3, -2))) own++;
                else stray++;
            }
            return own == 3 ? stray : -1;
        }

        int spilt() {
            Box a = area(l);
            return lab.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(at(new BlockPos(a.x0() - 3, a.y0() - 2, a.z0() - 3)), at(new BlockPos(a.x1() + 3, a.y1() + 2, a.z1() + 3)))).size();
        }

        /** What is wrong with the pads, or null. */
        @Nullable
        String padFault() {
            var pads = pads(l);
            if (pads.get(0).getX() != pads.get(1).getX() || pads.get(0).getZ() != pads.get(1).getZ()) return "the pads are not in one column";
            int a = pads.get(0).getY(), z = pads.get(1).getY();
            for (int y = a; y <= z + 2; y++) {
                var state = lab.level.getBlockState(at(pads.get(0).atY(y)));
                String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                if ((y == a || y == z) != id.startsWith("elevatorid:")) return "in the pads' column, " + id + " at height " + y;
                if ((y > a && y <= a + 2 || y > z) && !state.isAir()) return "no head room over a pad: " + id;
            }
            return null;
        }

        String why() { return "upper door " + (open(1) ? "open" : "shut") + ", lower " + (open(0) ? "open" : "shut") + ", pig at " + (pig == null ? "-" : pig.position()) + ", pulley " + tag(); }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            int depth = l.floors().get(1) - l.floors().get(0);
            if (t == 1) build();
            if (t < 100) return null;
            if (t == 100) {
                String pads = padFault();
                if (pads != null) return "FAIL " + pads;
                float speed = Math.abs(tag().getFloat("Speed"));
                if (speed != 64) return "FAIL the pulley turns at " + speed + ", not 64";
                wake(lab.level, at(pulley(l)));
            }
            if (t < 160) return null;
            if (t == 160) {
                if (!tag().getBoolean("Running")) return "FAIL the cabin did not come away; " + why();
                name(lab.level, origin, site, l);
                if (!landingDoor(f.at(null, l.floors().get(0)).spot(0, 1, 2))) return "FAIL the landing door is not known as one";
                wake(lab.level, at(pulley(l)));
                var made = EntityType.PIG.create(lab.level);
                BlockPos in = spot(1, 0, 0, 0);
                made.moveTo(in.getX() + 0.5, in.getY() + 0.05, in.getZ() + 0.5);
                made.setPersistenceRequired();
                made.goalSelector.removeAllGoals(g -> true);       // it must not stroll out while the door is open
                lab.level.addFreshEntity(made);
                pig = made;
                up = tag().getFloat("Offset");
                return null;
            }
            if (t < 200) return null;
            if (t == 200) {
                if (open(0)) return "FAIL the lower door stands open with the cabin upstairs; " + why();
                if (!open(1)) return "FAIL the upper door is shut though the cabin stands there; " + why();
                press(0);
                since = t;
                return null;
            }
            float gone = tag().getFloat("Offset") - up;
            if (both) {
                if (sent < 0 && t == since + 15) press(1);
                int here = Math.abs(gone - depth) < 0.05 ? 0 : Math.abs(gone) < 0.05 ? 1 : -1;
                rested = here >= 0 && open(here) && !open(1 - here) ? rested + 1 : 0;
                if (sent < 0 && t > since + 100 && rested >= 200) {
                    sent = 1 - here;
                    press(sent);
                    since = t;
                    rested = 0;
                } else if (sent >= 0 && here == sent && rested >= 40)
                    return "PASS " + l.name() + " called from both floors came to rest, then answered the next call";
                return t - since > 6000 ? "FAIL two calls: " + (sent < 0 ? "it never came to rest" : "it did not answer after") + ", " + gone + " of " + depth + " down; " + why() : null;
            }
            if (gone > 2 && gone < depth - 2) {
                travelled++;
                if (open(0) || open(1)) return "FAIL a door is open while the cabin is " + gone + " blocks down; " + why();
            }
            if ((phase == 0 && Math.abs(gone - depth) < 0.05) || (phase == 2 && Math.abs(gone) < 0.05)) {
                phase++;
                since = t;
            } else if ((phase == 1 || phase == 3) && t - since == 60) {
                int here = phase == 1 ? 0 : 1;
                BlockPos stand = spot(here, 0, 0, 0);
                if (Math.abs(pig.getY() - stand.getY()) > 1 || pig.distanceToSqr(stand.getX() + 0.5, pig.getY(), stand.getZ() + 0.5) > 2) return "FAIL the rider is not aboard; " + why();
                if (!open(here)) return "FAIL the door where the cabin stands is shut; " + why();
                if (open(1 - here)) return "FAIL the door where the cabin is not stands open; " + why();
                if (phase == 1) {
                    press(1);
                    phase = 2;
                    since = t;
                } else {
                    int stray = strayWater(), loose = spilt();
                    float speed = Math.abs(tag().getFloat("Speed"));
                    if (stray != 0) return "FAIL " + (stray < 0 ? "the water column is not whole" : stray + " water blocks out of the house");
                    if (loose > 0) return "FAIL " + loose + " items spilt";
                    var contact = lab.level.getBlockEntity(spot(0, 1, 2, 2));
                    String floor = contact == null ? "no contact" : contact.saveWithoutMetadata(lab.level.registryAccess()).getString("LongName");
                    if (!floor.equals(CradlePlan.CARDS.get(l.stops().get(0)).name())) return "FAIL the lower floor is called '" + floor + "'";
                    return "PASS " + l.name() + ", " + depth + " blocks down and up with a pig at " + speed + " RPM; doors shut in " + travelled + " ticks of travel and open only at the cabin; no stray water, nothing spilt, pads in line";
                }
            }
            return t - since > 6000 ? "FAIL stuck in phase " + phase + ", " + gone + " of " + depth + " down; " + why() : null;
        }
    }
    /** A lift nobody has ridden yet, left for a restart: then {@link UnriddenAgain}. */
    private static final class Unridden extends Ride {
        Unridden(String id) { super(id, Rotation.NONE); }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t < 200) return super.tick(lab, t);
            pig.discard();
            return (open(1) && !open(0) ? "PASS " : "FAIL ") + l.name() + " waits with its door open; " + why();
        }
    }

    /** After a restart its door must still stand open where the cabin is, and the ride must work. */
    private static final class UnriddenAgain extends Ride {
        UnriddenAgain(String id) { super(id, Rotation.NONE); }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t < 100) return null;
            if (t == 100) return open(1) && !open(0) ? null : "FAIL after a restart the door is shut with the cabin behind it; " + why();
            return super.tick(lab, t + 59);
        }
    }
}
