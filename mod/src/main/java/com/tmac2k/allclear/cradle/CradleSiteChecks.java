package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradleLab.Check;
import com.tmac2k.allclear.cradle.CradleSite.Spot;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Lab checks of where the site goes and how it is drawn (F8, S7). They want a world with real land. */
public final class CradleSiteChecks {
    private CradleSiteChecks() {}

    /** Twenty other worlds' land, read from the generator: is there a place in every one? One seed a tick, so the server stays alive. */
    public static final class Seeds implements Check {
        int found;
        double far, cost;
        final StringBuilder none = new StringBuilder();

        public void start(CradleLab lab) {}

        @Nullable
        public String tick(CradleLab lab, int t) {
            long seed = 1000L + 7919L * t;
            var gen = (NoiseBasedChunkGenerator) lab.level.getChunkSource().getGenerator();
            var state = RandomState.create(gen.generatorSettings().value(), lab.level.registryAccess().lookupOrThrow(Registries.NOISE), seed);
            long since = System.nanoTime();
            int stage = 0;
            var all = CradleSite.find(lab.level, state, BlockPos.ZERO, 0);
            while (all.isEmpty() && ++stage < CradleSite.STAGES) all = CradleSite.find(lab.level, state, BlockPos.ZERO, stage);
            Spot s = all.isEmpty() ? null : all.get(0);
            if (s == null) none.append(' ').append(seed);
            else {
                found++;
                BlockPos mid = s.at(170, 116);
                far += Math.hypot(mid.getX(), mid.getZ());
                cost += s.cost();
            }
            CradleLab.say(String.format("NOTE seed %d: %d places, best %s, %.1f s", seed, all.size(), s, (System.nanoTime() - since) / 1e9));
            if (t < 20) return null;
            String line = String.format("%d of 20 worlds have a place, on average %.0f blocks from the start, cost %.0f%s", found, far / Math.max(1, found), cost / Math.max(1, found), none.isEmpty() ? "" : "; none for" + none);
            return found == 20 ? "PASS " + line : "FAIL " + line;
        }
    }

    /** The whole of it in this world: it finds its place, and draws itself there as the land loads. */
    public static class Site implements Check {
        CradleSite.Data d;
        List<ChunkPos> chunks;
        int sited, ready, fed;
        long readied;
        double worst;
        @Nullable BlockPos hut;

        public void start(CradleLab lab) {
            d = CradleSite.Data.get(lab.level.getServer());
            CradleSite.on = true;
        }

        /** Something of a player's put in the way after the place was chosen. */
        void meddle(CradleLab lab) {
            BlockPos at = d.origin.offset(new BlockPos(60, 0, 100).rotate(d.rotation));
            lab.level.getChunk(at);
            hut = at.atY(lab.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
            var before = net.neoforged.neoforge.common.util.BlockSnapshot.create(lab.level.dimension(), lab.level, hut);
            lab.level.setBlock(hut, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            // As the game tells it when a player puts one down.
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(before, lab.level.getBlockState(hut.below()),
                    net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(lab.level)));
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            if (d.origin == null) return t > 40_000 || d.stage >= CradleSite.STAGES ? "FAIL no place found" : null;
            if (chunks == null) {
                sited = t;
                // What looks for a place later keeps off it, end to end and no farther.
                for (int[] q : new int[][]{{170, 116, 1}, {CradlePlan.X0, CradlePlan.Z0, 1}, {CradlePlan.X1, CradlePlan.Z1, 1}, {CradlePlan.X1 + 60, 116, 1}, {CradlePlan.X1 + 70, 116, 0}, {170, CradlePlan.Z0 - 70, 0}}) {
                    BlockPos at = d.origin.offset(new BlockPos(q[0], 0, q[1]).rotate(d.rotation));
                    if (CradleSite.near(lab.level, at.getX(), at.getZ(), 64) != (q[2] == 1)) return "FAIL near() is wrong at " + q[0] + ", " + q[1];
                }
                meddle(lab);
                chunks = CradleSite.footprint(d.origin, d.rotation);
                // Its edge too: a chunk is drawn once all its neighbours are there.
                for (ChunkPos c : chunks) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) lab.level.setChunkForced(c.x + dx, c.z + dz, true);
                return null;
            }
            worst = Math.max(worst, lab.mspt());
            if (d.drawn.size() + d.skipped.size() < chunks.size()) return t > sited + 200_000 ? "FAIL only " + d.drawn.size() + " of " + chunks.size() + " chunks drawn" : null;
            if (ready == 0) {
                ready = t;
                readied = System.nanoTime();
            }
            // By the clock too: a chunk's machines start when its loading is done, and a sprint runs thousands of ticks before that.
            if (t < ready + 100 || !d.whole.contains("X2:dam_feed") && (t < ready + 2000 || System.nanoTime() - readied < 60_000_000_000L)) return null;
            if (fed == 0) fed = t;
            if (t < fed + 200) return null;
            CradleSite.on = false;
            int rooms = 0, belts = 0, wrong = 0, notes = 0;
            StringBuilder bad = new StringBuilder();
            for (var c : CradlePlan.CARDS.values()) {
                if (c.open()) continue;
                var b = c.box();
                BlockPos in = d.origin.offset(new BlockPos(b.x0() + 2, b.y0() + 1, b.z0() + 2).rotate(d.rotation));
                BlockPos wall = d.origin.offset(new BlockPos(b.x0() + 2, b.y0() - 1, b.z0() + 2).rotate(d.rotation));
                if (d.skipped.contains(new ChunkPos(in).toLong())) continue;
                rooms++;
                String w = lab.level.getBlockState(wall).getBlock().getDescriptionId();
                // A finished room may have anything standing there, but it has a floor.
                var spec = CradleRooms.SPECS.get(c.id());
                boolean done = spec != null && !spec.targets.isEmpty();      // a room nobody has built yet has an empty sheet
                if (done ? lab.level.getBlockState(wall).isAir() || lab.level.getBlockState(wall).is(Blocks.GRAY_CONCRETE) : !lab.level.getBlockState(in).isAir() || !w.contains("concrete") && !w.contains("belt")) {
                    wrong++;
                    bad.append(' ').append(c.id()).append(' ').append(lab.level.getBlockState(in)).append('/').append(w);
                }
            }
            // The four notes of the main path, each on its stand.
            for (int[] n : new int[][]{{0, 100, 112}, {176, -40, 139}, {162, -40, 119}, {24, 14, 159}}) {
                BlockPos at = d.origin.offset(new BlockPos(n[0], n[1], n[2]).rotate(d.rotation));
                if (lab.level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity stand && stand.hasBook()) notes++;
                else bad.append(" | no note at ").append(n[0]).append(' ').append(n[1]).append(' ').append(n[2]).append(": ").append(lab.level.getBlockState(at));
            }
            // A sign with nothing behind it falls at the first touch; a case with nothing in it is a let-down.
            int signs = 0, cases = 0;
            BlockPos p0 = d.origin.offset(new BlockPos(-40, 0, 70).rotate(d.rotation)), p1 = d.origin.offset(new BlockPos(330, 0, 200).rotate(d.rotation));
            for (int cx = Math.min(p0.getX(), p1.getX()) >> 4; cx <= Math.max(p0.getX(), p1.getX()) >> 4; cx++) for (int cz = Math.min(p0.getZ(), p1.getZ()) >> 4; cz <= Math.max(p0.getZ(), p1.getZ()) >> 4; cz++) {
                for (var be : List.copyOf(lab.level.getChunk(cx, cz).getBlockEntities().values())) {
                    var in = be.getBlockPos().subtract(d.origin).rotate(switch (d.rotation) { case CLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90; case COUNTERCLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.CLOCKWISE_90; default -> d.rotation; });
                    if (be instanceof net.minecraft.world.level.block.entity.SignBlockEntity) {
                        signs++;
                        // What it hung on may be part of a machine that was left out for somebody's chest.
                        if (!be.getBlockState().canSurvive(lab.level, be.getBlockPos()) && CradleSite.WHOLE.stream().noneMatch(w -> CradleSite.spoilt(d, w)
                                && in.getX() >= w.area().x0() - 1 && in.getX() <= w.area().x1() + 1 && in.getZ() >= w.area().z0() - 1 && in.getZ() <= w.area().z1() + 1)) { wrong++; bad.append(" | loose sign at ").append(in.toShortString()).append(", ").append(be.getBlockState()).append(" round it");
                            for (var side : net.minecraft.core.Direction.values()) bad.append(' ').append(side.getName()).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(be.getBlockPos().relative(side)).getBlock())); }
                    }
                    if (be instanceof com.tmac2k.allclear.block.LabCaseBlock.Case box) {
                        cases++;
                        if (box.isEmpty()) { wrong++; bad.append(" | empty case at ").append(in.toShortString()); }
                    }
                }
            }
            CradleLab.say("NOTE " + signs + " signs and " + cases + " cases looked at");
            // Every place a card of the main line points to can be stood in; the Tunneler counts as gone once her lever is.
            for (String card : new String[]{"cradle", "cradle_deep", "cradle_reactor"}) for (int[] from : new int[][]{{0, 100}, {60, 100}, {110, 100}, {150, 100}, {220, 100}, {60, 70}, {60, 20}, {60, -40}}) {
                BlockPos way = com.tmac2k.allclear.story.CradleStory.way(card, new BlockPos(from[0], from[1], 116)), at = d.origin.offset(way.rotate(d.rotation));
                if (!lab.level.getBlockState(at).getCollisionShape(lab.level, at).isEmpty() || !lab.level.getBlockState(at.above()).getCollisionShape(lab.level, at.above()).isEmpty()
                        || lab.level.getBlockState(at.below()).getCollisionShape(lab.level, at.below()).isEmpty()) {
                    wrong++;
                    bad.append(" | ").append(card).append(" points to ").append(way.toShortString()).append(", no place to stand: ").append(lab.level.getBlockState(at));
                }
            }
            BlockPos lever = d.origin.offset(com.tmac2k.allclear.cradle.rooms.Tunneler.LEVER.rotate(d.rotation));
            var was = lab.level.getBlockState(lever);
            boolean parked = was.is(Blocks.LEVER) && !CradleSite.tunnelerGone(lab.level);
            lab.level.setBlock(lever, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            boolean gone = CradleSite.tunnelerGone(lab.level);
            lab.level.setBlock(lever, was, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (!parked || !gone) {
                wrong++;
                bad.append(" | the Tunneler: parked ").append(parked).append(", gone without her lever ").append(gone).append(", there ").append(was);
            }
            StringBuilder gaps = new StringBuilder();
            for (int z : new int[]{114, 118}) for (int x = 10, from = -1; x <= 149; x++) {
                boolean there = x == 149 || lab.level.getBlockState(d.origin.offset(new BlockPos(x, 68, z).rotate(d.rotation))).getBlock().getDescriptionId().equals("block.create.belt");
                if (there && x < 149) belts++;
                if (!there && from < 0) from = x;
                if (there && from >= 0) {
                    gaps.append(" z").append(z).append(" x").append(from).append("..").append(x - 1);
                    from = -1;
                }
            }
            if (!gaps.isEmpty()) bad.append(" | trunk missing at").append(gaps).append(" | wholes not drawn:").append(CradleSite.WHOLE.stream().map(w -> w.id()).filter(i -> !d.whole.contains(i)).toList());
            // What it looks like from above and in section, for a person to judge.
            BlockPos a = d.origin.offset(new BlockPos(-30, 0, 70).rotate(d.rotation)), z = d.origin.offset(new BlockPos(160, 0, 156).rotate(d.rotation));
            try {
                com.tmac2k.allclear.test.CradleViews.draw(lab.level, "terrace", a.atY(97), z.atY(134), Path.of("views"));
                // As a person would see it: from the air, the gate, the yard and behind.
                int[][] eye = {{-22, 136, 168, 75, 102, 110}, {166, 138, 66, 70, 102, 115}, {-12, 102, 116, 60, 104, 114}, {76, 101, 92, 62, 108, 126}, {60, 101, 116, 158, 104, 116}, {75, 142, 156, 75, 104, 118}, {132, 116, 64, 100, 104, 110}, {-14, 128, 112, 14, 100, 138}, {44, 101, 114, 63, 112, 130}, {120, 104, 117, 30, 104, 114}, {140, 101, 116, 158, 104, 116}};
                String[] name = {"01-air-southwest", "02-air-northeast", "03-gate", "04-from-the-pad", "05-road-east", "06-behind-south", "07-behind-north", "08-dam", "09-greenhouse", "10-road-west", "11-mountain"};
                var eyes = new java.util.ArrayList<com.tmac2k.allclear.test.CradleViews.Eye>();
                for (int i = 0; i < eye.length; i++) eyes.add(new com.tmac2k.allclear.test.CradleViews.Eye(name[i], d.origin.offset(new BlockPos(eye[i][0], eye[i][1], eye[i][2]).rotate(d.rotation)), d.origin.offset(new BlockPos(eye[i][3], eye[i][4], eye[i][5]).rotate(d.rotation))));
                com.tmac2k.allclear.test.CradleViews.eyes(lab.level, "site", a.atY(d.origin.getY() + 86), z.atY(d.origin.getY() + 138), eyes, Path.of("views"), 28, 0x9DB9DC);
            } catch (Exception x) {
                CradleLab.say("NOTE no pictures: " + x);
            }
            Files.writeString(Path.of("site.txt"), d.origin.getX() + " " + d.origin.getZ() + " " + d.rotation);
            String s = String.format("at %s turned %s; %d chunks drawn, %d left alone; %d rooms standing, %d wrong%s; %d trunk belt pieces of 278", d.origin.toShortString(), d.rotation, d.drawn.size(), d.skipped.size(), rooms, wrong, bad, belts);
            if (hut != null && !lab.level.getBlockState(hut).is(Blocks.CHEST)) return "FAIL a player's chest was built over; " + s;
            return wrong == 0 && notes == 4 && d.skipped.size() == (hut == null ? 0 : 1) && belts >= 278 - 40 ? "PASS " + s : "FAIL " + s;
        }
    }

    /**
     * A world for a person to walk the finished rooms in: the whole site with nothing in its way, daylight, creative, no
     * monsters, no opening film, and a creative motor where the dam's shaft will come in. Copy the world from build/cradle/world afterwards.
     */
    public static final class Walk extends Site {
        private int since;
        private String site;
        @Nullable private String last;
        private int rest;
        private java.util.List<BlockPos> levers;

        @Override
        void meddle(CradleLab lab) {}

        @Nullable
        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (site == null) {
                site = super.tick(lab, t);
                if (site == null || !site.startsWith("PASS")) return site;
                since = t;
                ready(lab);
                return null;
            }
            if (t < since + 100) return null;
            // Then everything a hand can switch on in the Works rooms at once: how much force must the dam give?
            if (levers == null) {
                levers = new java.util.ArrayList<>();
                for (var c : CradlePlan.CARDS.values()) if (c.id().startsWith("W")) {
                    var b = c.box();
                    levers.addAll(CradleControls.switches(lab.level, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(d.origin.offset(new BlockPos(b.x0() - 1, b.y0() - 4, b.z0() - 1).rotate(d.rotation)), d.origin.offset(new BlockPos(b.x1() + 1, b.y1() + 1, b.z1() + 1).rotate(d.rotation)))));
                }
                levers.removeIf(p -> CradleControls.howAt(lab.level, p) != CradleControls.How.FLIP);
                for (BlockPos p : levers) CradleControls.turn(lab.level, CradleControls.idAt(lab.level, p), true, p, null);
            }
            if (last != null) return t < rest ? null : last;
            if (t < since + 700) return null;
            StringBuilder out = new StringBuilder();
            boolean good = true;
            for (var p : CradlePlan.PORTS) if (p.kind() == CradlePlan.Kind.SHAFT) {
                BlockPos at = d.origin.offset(new BlockPos(p.gap().x0(), p.gap().y0(), p.gap().z0()).rotate(d.rotation)).subtract(lab.at);
                float speed = lab.be(at.getX(), at.getY(), at.getZ()) == null ? Float.NaN : lab.speed(at.getX(), at.getY(), at.getZ());
                good &= Math.abs(speed) == 64;
                out.append("; ").append(p.room()).append(" turns at ").append(speed);
                if (p.room().equals("W6")) {
                    var net = lab.tag(at.getX(), at.getY(), at.getZ()).getCompound("Network");
                    out.append(" (the whole hall draws a force of ").append(net.getFloat("Stress")).append(" of ").append(net.getFloat("Capacity")).append(")");
                }
                if (Math.abs(speed) != 64) for (int z = p.gap().z0() - 2; z <= p.gap().z1() + 2; z++) {
                    BlockPos q = d.origin.offset(new BlockPos(p.gap().x0(), p.gap().y0(), z).rotate(d.rotation)).subtract(lab.at);
                    out.append(" | z ").append(z).append(' ').append(lab.level.getBlockState(q.offset(lab.at))).append(' ').append(lab.be(q.getX(), q.getY(), q.getZ()) == null ? "no insides" : lab.tag(q.getX(), q.getY(), q.getZ()).toString());
                }
            }
            if (!good) out.append("; not put in: ").append(CradleSite.WHOLE.stream().map(w -> w.id()).filter(i -> !d.whole.contains(i)).toList()).append(", settled at ").append(d.settled).append(" of ").append(lab.level.getGameTime()).append(CradleSite.unsettled(lab.level, d));
            out.append("; ").append(levers.size()).append(" switches on");
            String over = CradleStress.tell(CradleStress.live(lab, d), true);
            good &= over.isEmpty();
            out.append(over.isEmpty() ? ", no line overstressed" : ", OVERSTRESSED: " + over);
            for (BlockPos p : levers) CradleControls.turn(lab.level, CradleControls.idAt(lab.level, p), false, p, null);
            for (ChunkPos c : chunks) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) lab.level.setChunkForced(c.x + dx, c.z + dz, false);
            BlockPos hall = d.origin.offset(new BlockPos(40, 70, 116).rotate(d.rotation));
            last = (good ? "PASS" : "FAIL") + " walk: hall between the rooms at " + hall.toShortString() + out + "; " + site;
            // Saved while the lines are still stopping, the world would count their force twice from then on: see CradleDrive.
            rest = t + 100;
            return null;
        }

        private void ready(CradleLab lab) throws Exception {
            var server = lab.level.getServer();
            var b = com.tmac2k.allclear.worldgen.Builder.live(lab.level, net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(
                    d.origin.offset(new BlockPos(0, -60, 80).rotate(d.rotation)), d.origin.offset(new BlockPos(150, 300, 150).rotate(d.rotation))), d.origin, d.rotation);
            com.tmac2k.allclear.world.AllClearState.get(server).editIntro(i -> i.setWorldEligible(false));
            var rules = server.getGameRules();
            rules.getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
            rules.getRule(net.minecraft.world.level.GameRules.RULE_WEATHER_CYCLE).set(false, server);
            rules.getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
            lab.level.setDayTime(6000);
            // Before the gate, looking up the road.
            rules.getRule(net.minecraft.world.level.GameRules.RULE_SPAWN_RADIUS).set(0, server);
            lab.level.setDefaultSpawnPos(d.origin.offset(new BlockPos(-10, 100, 116).rotate(d.rotation)), d.rotation.rotate(net.minecraft.core.Direction.EAST).toYRot());
            // A server's world has neither a name nor commands of its own; a player's has both.
            var f = net.minecraft.world.level.storage.PrimaryLevelData.class.getDeclaredField("settings");
            f.setAccessible(true);
            f.set(server.getWorldData(), new net.minecraft.world.level.LevelSettings("CRADLE-01 walk", net.minecraft.world.level.GameType.CREATIVE, false,
                    net.minecraft.world.Difficulty.PEACEFUL, true, rules, server.getWorldData().getDataConfiguration()));
        }
    }

    /** What the whole site costs a tick (X11), over 600 ticks with every switch off and again with every one on. */
    public static final class Speed extends Site {
        /** docs/cradle/gate-a.md, S8. */
        private static final double LIMIT = 40;
        private static final int SETTLE = 200, TICKS = 600;
        private int since = -1, switches;
        private double sum, most;
        private String off;

        @Override
        void meddle(CradleLab lab) {}

        @Nullable
        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (since < 0) {
                String site = super.tick(lab, t);
                if (site == null || !site.startsWith("PASS")) return site;
                since = t;
                for (String id : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, id, false, BlockPos.ZERO, null);
                return null;
            }
            int at = t - since;
            if (at <= SETTLE) return null;
            var server = lab.level.getServer();
            // The tick before this one, whole: its own work, not the wait after it.
            double ms = server.getTickTimesNanos()[Math.floorMod(server.getTickCount() - 1, 100)] / 1e6;
            sum += ms;
            most = Math.max(most, ms);
            if (at < SETTLE + TICKS) return null;
            double mean = sum / TICKS;
            String line = String.format("mean %.1f ms, worst %.1f ms", mean, most);
            if (off == null) {
                off = "all off: " + line + (mean > LIMIT ? ", over; dearest " + dearest(lab) : "");
                var ids = new java.util.LinkedHashMap<String, BlockPos>();
                var all = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(
                        d.origin.offset(new BlockPos(CradlePlan.X0 - 4, -70, CradlePlan.Z0 - 4).rotate(d.rotation)),
                        d.origin.offset(new BlockPos(CradlePlan.X1 + 4, 200, CradlePlan.Z1 + 4).rotate(d.rotation)));
                for (BlockPos p : CradleControls.switches(lab.level, all))
                    if (CradleControls.howAt(lab.level, p) == CradleControls.How.FLIP) ids.putIfAbsent(CradleControls.idAt(lab.level, p), p);
                ids.forEach((id, p) -> CradleControls.turn(lab.level, id, true, p, null));
                switches = ids.size();
                sum = most = 0;
                since = t;
                return null;
            }
            String on = "; " + switches + " switches on: " + line + (mean > LIMIT ? ", over; dearest " + dearest(lab) : "");
            String over = CradleStress.tell(CradleStress.live(lab, d), true);
            if (!over.isEmpty()) on += "; OVERSTRESSED: " + over;
            boolean good = mean <= LIMIT && !off.contains(", over") && over.isEmpty();
            for (String id : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, id, false, BlockPos.ZERO, null);
            for (ChunkPos c : chunks) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) lab.level.setChunkForced(c.x + dx, c.z + dz, false);
            return (good ? "PASS " : "FAIL ") + off + on + " (limit " + (int) LIMIT + " ms mean)";
        }

        /** The three kinds of block entity whose ticks take longest: each ticked twenty times more by hand and timed. */
        @SuppressWarnings("unchecked")
        private String dearest(CradleLab lab) {
            var cost = new java.util.HashMap<String, Long>();
            for (ChunkPos c : chunks) for (var be : java.util.List.copyOf(lab.level.getChunk(c.x, c.z).getBlockEntities().values())) {
                var type = (net.minecraft.world.level.block.entity.BlockEntityType<net.minecraft.world.level.block.entity.BlockEntity>) be.getType();
                var ticker = be.getBlockState().getTicker(lab.level, type);
                if (ticker == null) continue;
                long from = System.nanoTime();
                for (int i = 0; i < 20 && !be.isRemoved(); i++) ticker.tick(lab.level, be.getBlockPos(), be.getBlockState(), be);
                cost.merge(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)), System.nanoTime() - from, Long::sum);
            }
            return cost.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(3)
                    .map(e -> String.format("%s %.1f ms", e.getKey(), e.getValue() / 20e6)).collect(java.util.stream.Collectors.joining(", "));
        }
    }

    /** Every place in the first three rings is taken: it goes on outward, and stands just as well there. */
    public static final class Far extends Site {
        @Override
        public void start(CradleLab lab) {
            super.start(lab);
            d.stage = CradleSite.FAR.length * 3;
        }
    }

    /** An old world: somebody's house already stands in the best place there is. Saved, for {@link OldDrawn} after a restart. */
    public static final class Old implements Check {
        CradleSite.Data d;

        public void start(CradleLab lab) {
            d = CradleSite.Data.get(lab.level.getServer());
            CradleSite.on = true;
        }

        @Nullable
        public String tick(CradleLab lab, int t) throws Exception {
            if (d.origin == null) return t > 40_000 || d.stage >= CradleSite.STAGES ? "FAIL no place found" : null;
            CradleSite.on = false;
            BlockPos at = d.origin.offset(new BlockPos(60, 0, 100).rotate(d.rotation));
            lab.level.getChunk(at);
            at = at.atY(lab.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) for (int y = 0; y < 4; y++)
                if (x % 4 == 0 || z % 4 == 0 || y == 3) lab.level.setBlock(at.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            lab.level.setBlock(at.offset(2, 0, 2), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            Files.writeString(Path.of("house.txt"), at.getX() + " " + at.getY() + " " + at.getZ());
            d.origin = null;
            d.setDirty();
            return "PASS a house at " + at.toShortString() + ", in the lab's first choice of place";
        }
    }

    public static final class OldDrawn extends Site {
        @Override
        void meddle(CradleLab lab) {}

        @Nullable
        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            String s = super.tick(lab, t);
            if (s == null || !s.startsWith("PASS")) return s;
            String[] h = Files.readString(Path.of("house.txt")).split(" ");
            BlockPos at = new BlockPos(Integer.parseInt(h[0]), Integer.parseInt(h[1]), Integer.parseInt(h[2]));
            if (chunks.contains(new ChunkPos(at))) return "FAIL it chose the house's place again";
            lab.level.getChunk(at);
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) if (!lab.level.getBlockState(at.offset(x, 3, z)).is(Blocks.OAK_PLANKS)) return "FAIL the house is damaged";
            return s + "; the house stands, and the lab went elsewhere";
        }
    }
}
