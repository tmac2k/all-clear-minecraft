package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.story.CrewJobs;
import com.tmac2k.allclear.story.MachineNoise;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;

/** The lab in the living world: cradle-noise, cradle-loot, cradle-crew. Each draws the whole lab once. */
public final class CradleRoomLifeChecks {
    private CradleRoomLifeChecks() {}

    static void add(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("cradle-noise", Noise::new);
        to.put("cradle-loot", Loot::new);
        to.put("cradle-crew", Crew::new);
    }

    abstract static class Whole implements CradleLab.Check {
        CradleLab lab;
        BlockPos origin;
        final List<ChunkPos> chunks = new ArrayList<>();

        @Override
        public void start(CradleLab lab) {
            this.lab = lab;
            origin = lab.at.atY(0).offset(-(CradlePlan.X0 & ~15), 0, -(CradlePlan.Z0 & ~15));
            BlockPos a = origin.offset(CradlePlan.X0 - 16, 0, CradlePlan.Z0 - 16).subtract(lab.at), b = origin.offset(CradlePlan.X1 + 16, 0, CradlePlan.Z1 + 16).subtract(lab.at);
            lab.hold(a.getX(), a.getZ(), b.getX(), b.getZ());
            for (int x = (origin.getX() + CradlePlan.X0) >> 4; x <= (origin.getX() + CradlePlan.X1) >> 4; x++)
                for (int z = (origin.getZ() + CradlePlan.Z0) >> 4; z <= (origin.getZ() + CradlePlan.Z1) >> 4; z++) chunks.add(new ChunkPos(x, z));
        }

        BlockPos at(int x, int y, int z) { return origin.offset(x, y, z); }

        Builder builder(BlockPos a, BlockPos b) {
            return Builder.live(lab.level, BoundingBox.fromCorners(a.atY(lab.level.getMinBuildHeight()), b.atY(lab.level.getMaxBuildHeight() - 1)), origin, Rotation.NONE);
        }

        void draw() {
            for (String s : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, s, false, BlockPos.ZERO, null);
            CradleRooms.SPECS.values().forEach(s -> s.then.forEach(CradleControls::hears));
            for (ChunkPos c : chunks) {
                Builder b = builder(new BlockPos(c.getMinBlockX(), 0, c.getMinBlockZ()), new BlockPos(c.getMaxBlockX(), 0, c.getMaxBlockZ()));
                for (String id : CradlePlan.CARDS.keySet()) CradleRooms.room(b, id);
            }
            for (var l : CradlePlan.LIFTS) if (l.people()) com.tmac2k.allclear.cradle.rooms.Lifts.whole(builder(at(CradlePlan.X0, 0, CradlePlan.Z0), at(CradlePlan.X1, 0, CradlePlan.Z1)), l);
            Builder all = builder(at(CradlePlan.X0, 0, CradlePlan.Z0), at(CradlePlan.X1, 0, CradlePlan.Z1));
            for (var s : CradleRooms.SPECS.values()) for (var w : s.whole) w.draw().accept(all);
        }

        /** The card a spot (lab coordinates) is in, skin and all. */
        static String room(BlockPos l) {
            for (var c : CradlePlan.CARDS.values()) for (var x : c.boxes())
                if (l.getX() >= x.x0() - 1 && l.getX() <= x.x1() + 1 && l.getZ() >= x.z0() - 1 && l.getZ() <= x.z1() + 1 && l.getY() >= x.y0() - 4 && l.getY() <= x.y1() + 1) return c.id();
            return "-";
        }

        List<BlockEntity> entities() {
            List<BlockEntity> out = new ArrayList<>();
            for (ChunkPos c : chunks) out.addAll(lab.level.getChunk(c.x, c.z).getBlockEntities().values());
            out.sort(java.util.Comparator.comparingLong(e -> e.getBlockPos().asLong()));
            return out;
        }

        String done(String answer) {
            for (String s : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, s, false, BlockPos.ZERO, null);
            for (ChunkPos c : chunks) lab.level.setChunkForced(c.x, c.z, false);
            return answer;
        }

        static String id(BlockEntity be) { return BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString(); }

        static String xyz(BlockPos p) { return p.getX() + " " + p.getY() + " " + p.getZ(); }
    }

    /** The hall's shafts turning and every room's switch down (the Tunneler's aside): how loud, and what it costs to hear. */
    static final class Noise extends Whole {
        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 1) {
                draw();
                for (var p : CradlePlan.PORTS) if (p.kind() == CradlePlan.Kind.SHAFT && p.room().startsWith("W")) {
                    boolean north = CradlePlan.CARDS.get(p.room()).box().z0() < 112;
                    int z = north ? p.gap().z1() + 1 : p.gap().z0() - 1;
                    Builder all = builder(at(CradlePlan.X0, 0, CradlePlan.Z0), at(CradlePlan.X1, 0, CradlePlan.Z1));
                    Kit.at(all, p.gap().x0(), p.gap().y0(), z, Direction.SOUTH).set(0, 0, 0, "create:creative_motor[facing=" + (north ? "north" : "south") + "]");
                    BlockPos m = at(p.gap().x0(), p.gap().y0(), z).subtract(lab.at);
                    CradleSpikes.tag(lab, m.getX(), m.getY(), m.getZ(), n -> n.putInt("ScrollValue", 64));
                }
            }
            if (t == 100) CradleRooms.SPECS.forEach((id, s) -> {
                if (!id.equals("C4")) s.then.keySet().forEach(k -> CradleControls.turn(lab.level, k, true, BlockPos.ZERO, null));
            });
            if (t < 700) return null;
            // W5's front door, the Ore Dock, the Pellet Room and the Ore Works.
            int[][] stands = {{130, 70, 112}, {134, -40, 114}, {64, 20, 100}, {130, 100, 98}};
            for (int[] s : stands) {
                BlockPos from = at(s[0], s[1], s[2]);
                MachineNoise.Scan scan = MachineNoise.scan(lab.level, from, lab.level.getGameTime(), false);
                for (int i = 0; i < 50; i++) MachineNoise.scan(lab.level, from, lab.level.getGameTime(), false);
                long began = System.nanoTime();
                for (int i = 0; i < 50; i++) scan = MachineNoise.scan(lab.level, from, lab.level.getGameTime(), false);
                double ms = (System.nanoTime() - began) / 50e6;
                String loud = "none";
                if (scan.loudest() != null) {
                    BlockPos l = scan.loudest().subtract(origin);
                    loud = BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(scan.loudest()).getBlock()) + " at " + xyz(l) + " in " + room(l) + " weight " + scan.loudestWeight();
                }
                CradleLab.say("NOTE from " + s[0] + " " + s[1] + " " + s[2] + ": weight " + scan.weight() + " heat/min " + scan.heat() + " read " + scan.read() + " scan " + String.format("%.2f", ms) + " ms; loudest " + loud);
            }
            MachineNoise.describe(lab.level, at(130, 70, 112)).forEach(l -> CradleLab.say("NOTE " + l));
            return done("PASS cradle-noise");
        }
    }

    /** What every container of the lab holds, and the raw metal standing as blocks. */
    static final class Loot extends Whole {
        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 1) draw();
            if (t < 20) return null;
            Map<String, Map<String, Integer>> held = new TreeMap<>();
            Map<String, Set<String>> where = new TreeMap<>(), empty = new TreeMap<>();
            for (BlockEntity be : entities()) {
                BlockPos l = be.getBlockPos().subtract(origin);
                String room = room(l);
                if (be instanceof RandomizableContainer r && r.getLootTable() != null) CradleLab.say("NOTE loot table " + r.getLootTable().location() + " in " + room + " at " + xyz(l));
                var handler = lab.level.getCapability(Capabilities.ItemHandler.BLOCK, be.getBlockPos(), null);
                List<ItemStack> stacks = new ArrayList<>();
                if (handler != null) for (int i = 0; i < handler.getSlots(); i++) stacks.add(handler.getStackInSlot(i));
                else if (be instanceof Container c) for (int i = 0; i < c.getContainerSize(); i++) stacks.add(c.getItem(i));
                String kind = id(be).replaceFirst(".*:", "");
                boolean any = false;
                for (ItemStack s : stacks) if (!s.isEmpty()) {
                    any = true;
                    held.computeIfAbsent(room, k -> new TreeMap<>()).merge(BuiltInRegistries.ITEM.getKey(s.getItem()).toString().replace("minecraft:", ""), s.getCount(), Integer::sum);
                    where.computeIfAbsent(room, k -> new LinkedHashSet<>()).add(kind);
                }
                if (!any && (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || kind.contains("supply") || kind.contains("crate") || kind.contains("locker")))
                    empty.computeIfAbsent(room + " " + kind, k -> new LinkedHashSet<>()).add(xyz(l));
            }
            held.forEach((room, items) -> CradleLab.say("NOTE " + room + " " + where.get(room) + ": " + items.toString().replace("=", " ")));
            empty.forEach((k, v) -> CradleLab.say("NOTE empty " + k + " x" + v.size() + " first " + v.iterator().next()));
            Map<String, Integer> raw = new TreeMap<>();
            var m = new BlockPos.MutableBlockPos();
            for (var c : CradlePlan.CARDS.values()) for (var x : c.boxes())
                for (int i = x.x0(); i <= x.x1(); i++) for (int k = x.z0(); k <= x.z1(); k++) for (int y = x.y0(); y <= x.y1(); y++) {
                    var s = lab.level.getBlockState(m.setWithOffset(origin, i, y, k));
                    if (s.isAir()) continue;
                    String n = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
                    if (n.startsWith("raw_") && n.endsWith("_block") || n.endsWith("_ore")) raw.merge(c.id() + " " + n, 1, Integer::sum);
                }
            CradleLab.say("NOTE raw and ore blocks " + raw);
            return done("PASS cradle-loot");
        }
    }

    /** Castillo in H6, Haddad in W3, Mori in W10: a spot to stay at with the station and a chest in reach, and a day's work done there. */
    static final class Crew extends Whole {
        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 1) draw();
            if (t < 20) return null;
            List<String> bad = new ArrayList<>();
            job(bad, "Castillo", 3, "H6", id -> id.startsWith("mekanismgenerators:fission_reactor"), "mekanism:pellet_polonium",
                    new String[] {"alltheores:lead_ingot*4", "allclear:hexium_shard*1"});
            job(bad, "Haddad", 5, "W3", id -> id.equals("create:mechanical_press") || id.equals("create:deployer"), "create:precision_mechanism",
                    new String[] {"create:incomplete_precision_mechanism*1", "create:golden_sheet*1"});
            job(bad, "Mori", 4, "W10", id -> id.equals("powah:energizing_orb") || id.startsWith("oritech:"), "?",
                    new String[] {"minecraft:diamond*1", "allclear:vigilite_shard*1", "minecraft:redstone_block*1"});
            return done(bad.isEmpty() ? "PASS cradle-crew" : "FAIL cradle-crew " + bad);
        }

        private void job(List<String> bad, String who, int n, String card, java.util.function.Predicate<String> station, String out, String[] inputs) {
            var box = CradlePlan.CARDS.get(card).box();
            // H6 has no barrel until the lines in build/orders/h6-castillo.md are in: stand theirs there to prove them.
            if (card.equals("H6") && !(lab.level.getBlockEntity(at(59, 20, 108)) instanceof BarrelBlockEntity)) {
                lab.level.setBlock(at(59, 20, 108), Kit.state("chipped:metal_barrel[facing=north]|minecraft:barrel[facing=north]"), 3);
                CradleLab.say("NOTE H6: barrel stood in for the proposed lines");
            }
            List<BlockPos> stations = new ArrayList<>(), chests = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(at(box.x0() - 1, box.y0() - 1, box.z0() - 1), at(box.x1() + 1, box.y1() + 1, box.z1() + 1))) {
                if (station.test(BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(p).getBlock()).toString())) stations.add(p.immutable());
                var be = lab.level.getBlockEntity(p);
                if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) chests.add(p.immutable());
            }
            // The floor spot nearest the middle of the room that reaches both.
            BlockPos mid = at((box.x0() + box.x1()) / 2, box.y0(), (box.z0() + box.z1()) / 2), spot = null;
            for (BlockPos p : BlockPos.betweenClosed(at(box.x0(), box.y0(), box.z0()), at(box.x1(), box.y0() + 1, box.z1()))) {
                if (!lab.level.getBlockState(p).isAir() || !lab.level.getBlockState(p.above()).isAir() || lab.level.getBlockState(p.below()).getCollisionShape(lab.level, p.below()).isEmpty()) continue;
                if (near(stations, p, CrewJobs.STATION, 3) == null || near(chests, p, CrewJobs.CHEST, 2) == null) continue;
                if (spot == null || p.distSqr(mid) < spot.distSqr(mid)) spot = p.immutable();
            }
            CradleLab.say("NOTE " + who + " " + card + ": stations " + stations.size() + " chests " + chests.stream().map(p -> xyz(p.subtract(origin))).toList());
            if (spot == null) { bad.add(who + ": no spot with station and chest"); return; }
            CrewEntity crew = ModEntities.CREW.get().create(lab.level);
            crew.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0, 0);
            crew.setVariant(n);
            crew.stayHome(spot);
            BlockPos chest = near(chests, spot, CrewJobs.CHEST, 2);
            Container c = (Container) lab.level.getBlockEntity(chest);
            int free = 0, used = 0;
            for (int i = 0; i < c.getContainerSize() && used < inputs.length; i++) if (c.getItem(i).isEmpty()) { c.setItem(i, Kit.item(inputs[used++])); free++; }
            boolean done = free == inputs.length && CrewJobs.work(lab.level, crew, n, 1);
            CradleLab.say("NOTE " + who + " stays at " + xyz(spot.subtract(origin)) + ", chest " + xyz(chest.subtract(origin)) + ", station " + xyz(near(stations, spot, CrewJobs.STATION, 3).subtract(origin)) + ", job " + (done ? "done" : "NOT done"));
            if (!done) bad.add(who + ": job not done");
        }

        private static BlockPos near(List<BlockPos> of, BlockPos from, int r, int up) {
            BlockPos best = null;
            for (BlockPos p : of) if (Math.abs(p.getX() - from.getX()) <= r && Math.abs(p.getZ() - from.getZ()) <= r && Math.abs(p.getY() - from.getY()) <= up
                    && (best == null || p.distSqr(from) < best.distSqr(from))) best = p;
            return best;
        }
    }
}
