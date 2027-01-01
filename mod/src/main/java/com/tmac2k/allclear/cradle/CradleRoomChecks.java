package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.test.CradleReport;
import com.tmac2k.allclear.test.CradleViews;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * Checks of finished rooms, one by one, in rock and with a piece of the hall outside:
 * <ul>
 * <li>{@code room-W2}: drawn a chunk at a time as the world does it, the twelve measures, loose blocks, and pictures: seven paper views and the eye-level ones.
 * <li>{@code turned-W2}: the same with the site turned a quarter, no pictures.
 * <li>{@code port-W2}: things asked for come in from the trunk, things put in the barrel go out.
 * <li>{@code line-W2}: one click starts the room's line; it makes things, stops when full, goes on when emptied, stops on a second click. {@code line-W2-hour}: an hour of it. {@code line-W2-turned}: a turned one.
 * </ul>
 */
public final class CradleRoomChecks {
    private CradleRoomChecks() {}

    static void add(Map<String, Supplier<CradleLab.Check>> to) {
        com.tmac2k.allclear.cradle.rooms.Lifts.checks(to);
        com.tmac2k.allclear.cradle.rooms.Tunneler.checks(to);
        com.tmac2k.allclear.cradle.rooms.FluidsPlant.checks(to);
        com.tmac2k.allclear.cradle.rooms.AssemblyShop.checks(to);
        com.tmac2k.allclear.cradle.rooms.ControlRoom.checks(to);
        com.tmac2k.allclear.cradle.rooms.DriveHall.checks(to);
        com.tmac2k.allclear.cradle.rooms.Airlock.checks(to);
        to.put("trunk", () -> new TrunkLoop(Rotation.NONE));
        to.put("trunk-turned", () -> new TrunkLoop(Rotation.CLOCKWISE_90));
        com.tmac2k.allclear.cradle.rooms.DamFeed.checks(to);
        com.tmac2k.allclear.cradle.rooms.Joins.checks(to);
        com.tmac2k.allclear.cradle.CradlePlantCheck.add(to);
        CradlePlantFuel.add(to);
        CradleRoomLoot.add(to);
        CradleRoomGifts.add(to);
        CradleRoomWildCheck.add(to);
        for (String id : CradleRooms.SPECS.keySet()) {
            to.put("room-" + id, () -> new Report(id, Rotation.NONE));
            to.put("turned-" + id, () -> new Report(id, Rotation.CLOCKWISE_90));
            to.put("clicks-" + id, () -> new Clicks(id));
            if (id.startsWith("W")) to.put("port-" + id, () -> new Port(id));
            if (CradleRooms.SPECS.get(id).line == null) continue;
            to.put("line-" + id, () -> new Line(id, Rotation.NONE, 9_600));
            to.put("line-" + id + "-turned", () -> new Line(id, Rotation.COUNTERCLOCKWISE_90, 9_600));
            to.put("line-" + id + "-empty", () -> new Neglect(id, false));
            to.put("line-" + id + "-full", () -> new Neglect(id, true));
            to.put("line-" + id + "-hour", () -> new Line(id, Rotation.NONE, 72_000));
        }
    }

    /** Whatever looks like boards, whoever made it. Signs, saplings and leaves are let off. */
    static final java.util.regex.Pattern WOOD = java.util.regex.Pattern.compile("(?<!dark_)(oak|spruce|birch|jungle|acacia|mangrove|cherry|bamboo|crimson|warped)_(?!.*(sign|sapling|leaves))|dark_oak_(?!.*(sign|sapling|leaves))|^minecraft:(barrel|chest|composter|loom|ladder|lectern)$|andesite_casing$");
    static final int WOOD_LIMIT = 12;

    /** A room standing in rock, where the site would put it: same height, same place in its chunks. */
    abstract static class Standing implements CradleLab.Check {
        final String id;
        final Rotation site;
        final Box box;
        final CradleSpec spec;
        CradleLab lab;
        BlockPos origin;
        final Set<ChunkPos> held = new HashSet<>();

        Standing(String id, Rotation site) {
            this.id = id;
            this.site = site;
            box = CradlePlan.CARDS.get(id).box();
            spec = CradleRooms.SPECS.get(id);
        }

        /** Lab coordinates to the world's. */
        BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(site)); }

        BlockPos at(BlockPos p) { return at(p.getX(), p.getY(), p.getZ()); }

        static int in(int v, int low, int high) { return Math.max(low, Math.min(high, v)); }

        /** The middle of a doorway's last row before the room, whichever of its four walls it is in. */
        BlockPos doorway(Box g, int up) { return at(in(in((g.x0() + g.x1()) / 2, box.x0() - 1, box.x1() + 1), g.x0(), g.x1()), g.y0() + up, in(in((g.z0() + g.z1()) / 2, box.z0() - 1, box.z1() + 1), g.z0(), g.z1())); }

        /** Which side of the hall: its door looks south, or north. */
        boolean north() { return box.z0() < 112; }

        List<ChunkPos> chunks(int by) {
            BlockPos a = at(box.x0() - by, 0, box.z0() - by), b = at(box.x1() + by, 0, box.z1() + by);
            List<ChunkPos> out = new ArrayList<>();
            for (int x = Math.min(a.getX(), b.getX()) >> 4; x <= Math.max(a.getX(), b.getX()) >> 4; x++)
                for (int z = Math.min(a.getZ(), b.getZ()) >> 4; z <= Math.max(a.getZ(), b.getZ()) >> 4; z++) out.add(new ChunkPos(x, z));
            return out;
        }

        @Override
        public void start(CradleLab lab) {
            this.lab = lab;
            origin = lab.at.atY(0).offset(new BlockPos(-(box.x0() & ~15), 0, -(box.z0() & ~15)).rotate(site));
            BlockPos a = at(box.x0() - 28, 0, box.z0() - 28).subtract(lab.at), b = at(box.x1() + 28, 0, box.z1() + 28).subtract(lab.at);
            lab.hold(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()));
            held.addAll(chunks(28));
        }

        /** Switches belong to the whole world, so two rooms at once would turn each other's off: one at a time, by its own clock. */
        private static Standing turn;
        private int waited;

        abstract String step(CradleLab lab, int t) throws Exception;

        @Override
        public final String tick(CradleLab lab, int t) throws Exception {
            if (turn == null) turn = this;
            if (turn != this) {
                waited++;
                return null;
            }
            try {
                return step(lab, t - waited);
            } catch (Exception | Error x) {
                done("");
                throw x;
            }
        }

        /** Done with: its machines must not run on under the next check. */
        String done(String answer) {
            if (turn == this) turn = null;
            for (ChunkPos c : held) lab.level.setChunkForced(c.x, c.z, false);
            return answer;
        }

        Builder chunk(ChunkPos c) {
            return Builder.live(lab.level, new BoundingBox(c.getMinBlockX(), lab.level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), lab.level.getMaxBuildHeight() - 1, c.getMaxBlockZ()), origin, site);
        }

        Builder all() {
            BlockPos a = at(box.x0() - 28, 0, box.z0() - 28), b = at(box.x1() + 28, 0, box.z1() + 28);
            return Builder.live(lab.level, BoundingBox.fromCorners(a.atY(lab.level.getMinBuildHeight()), b.atY(lab.level.getMaxBuildHeight() - 1)), origin, site);
        }

        void draw() {
            // Whatever an earlier try left switched on.
            for (String s : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, s, false, BlockPos.ZERO, null);
            spec.then.forEach(CradleControls::hears);
            int far = 14;
            for (ChunkPos c : chunks(far)) {
                Builder b = chunk(c);
                CradleRooms.box(b, box.x0() - far, box.y0() - 6, box.z0() - far, box.x1() + far, box.y1() + 5, box.z1() + far, Kit.state(id.startsWith("T") ? "minecraft:infested_deepslate" : "minecraft:deepslate"));
                if (id.startsWith("W")) {
                    CradleRooms.box(b, box.x0() - 2, 70, 112, box.x1() + 2, 76, 120, Kit.state("minecraft:air"));
                    CradleRooms.box(b, box.x0() - 2, 69, 112, box.x1() + 2, 69, 120, Kit.state("minecraft:light_gray_concrete"));
                    for (int x = box.x0(); x <= box.x1(); x += 6) CradleRooms.box(b, x, 77, 116, x, 77, 116, Kit.state("minecraft:ochre_froglight"));
                }
            }
            // In a muddled order, as the land really loads.
            List<ChunkPos> todo = new ArrayList<>(chunks(3));
            java.util.Collections.shuffle(todo, new java.util.Random(7));
            for (ChunkPos c : todo) CradleRooms.room(chunk(c), id);
            for (var l : CradlePlan.LIFTS) if (l.people() && l.stops().contains(id)) com.tmac2k.allclear.cradle.rooms.Lifts.whole(CradleRooms.around(lab.level, origin, site, com.tmac2k.allclear.cradle.rooms.Lifts.area(l)), l);
            for (var w : spec.whole) w.draw().accept(all());
            // The hall's line shaft: 64 turns a minute at every room's shaft port.
            if (id.startsWith("W")) for (var p : CradlePlan.PORTS) if (p.room().equals(id) && p.kind() == CradlePlan.Kind.SHAFT) {
                int z = north() ? p.gap().z1() + 1 : p.gap().z0() - 1;
                Kit.at(all(), p.gap().x0(), p.gap().y0(), z, Direction.SOUTH).set(0, 0, 0, "create:creative_motor[facing=" + (north() ? "north" : "south") + "]");
                BlockPos m = at(p.gap().x0(), p.gap().y0(), z).subtract(lab.at);
                CradleSpikes.tag(lab, m.getX(), m.getY(), m.getZ(), t -> t.putInt("ScrollValue", 64));
            }
        }

        /** A bare-handed right click by some player, from the room's side. */
        void click(BlockPos where) {
            BlockPos r = at(where).subtract(lab.at);
            lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
        }

        int count(BlockPos where, String item) {
            BlockPos r = at(where).subtract(lab.at);
            return lab.count(r.getX(), r.getY(), r.getZ(), item);
        }

        String lying() {
            StringBuilder s = new StringBuilder(":");
            lab.level.getEntities(net.minecraft.world.entity.EntityType.ITEM, e -> true).stream().limit(40).forEach(e -> s.append(" ").append(e.getItem()).append(" at ").append(e.blockPosition().subtract(origin).toShortString()).append(";"));
            return s.toString();
        }

        int spilt() {
            return lab.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(at(box.x0() - 1, box.y0() - 5, box.z0() - 1), at(box.x1() + 1, box.y1() + 1, box.z1() + 1))).stream().mapToInt(e -> e.getItem().getCount()).sum();
        }

        /** The hand at one of the room's two item ports. */
        Kit port(CradlePlan.Kind kind) {
            for (var p : CradlePlan.PORTS) if (p.room().equals(id) && p.kind() == kind)
                return Kit.at(all(), p.gap().x0(), box.y0(), north() ? box.z1() : box.z0(), north() ? Direction.NORTH : Direction.SOUTH);
            throw new IllegalStateException("no port");
        }
    }

    /** Turns every switch of a room by hand, one after another, and again: each must do something, and a second click must put back what the first did. */
    static final class Clicks extends Standing {
        private List<BlockPos> switches;
        private int next, from;
        private Map<BlockPos, net.minecraft.world.level.block.state.BlockState> before, after;
        private final List<String> bad = new ArrayList<>(), good = new ArrayList<>();

        Clicks(String id) { super(id, Rotation.NONE); }

        private void hit(BlockPos p) {
            BlockPos r = p.subtract(lab.at);
            lab.use(r.getX(), r.getY(), r.getZ(), Direction.UP);
        }

        private boolean plate(BlockPos p) { return lab.level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.BasePressurePlateBlock; }

        private static int differ(Map<BlockPos, net.minecraft.world.level.block.state.BlockState> a, Map<BlockPos, net.minecraft.world.level.block.state.BlockState> b) {
            return (int) a.entrySet().stream().filter(e -> !e.getValue().equals(b.get(e.getKey()))).count();
        }

        @Override
        String step(CradleLab lab, int t) {
            var in = BoundingBox.fromCorners(at(box.x0() - (id.equals("T9") ? 33 : 2), box.y0() - 6, box.z0() - 2), at(box.x1() + 2, box.y1() + 2, box.z1() + 2));
            if (t == 1) draw();
            if (t < 80) return null;
            if (switches == null) {
                switches = CradleControls.switches(lab.level, in);
                if (switches.isEmpty()) return done("FAIL nothing to click in this room");
                from = t;
            }
            BlockPos p = switches.get(next);
            String name = CradleControls.idAt(lab.level, p);
            var how = CradleControls.howAt(lab.level, p);
            // The Tunneler's own lever has checks of its own: here she would drive off.
            boolean skip = name.startsWith("M1:");
            int s = t - from;
            if (!skip && s == 0) {
                before = CradleControls.shown(lab.level, in);
                if (!plate(p)) hit(p);
            }
            // A plate is stepped on, not clicked.
            if (!skip && s < 5 && plate(p)) {
                var foot = lab.hand();
                foot.setPos(p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5);
                CradleControls.stepped(lab.level, foot);
            }
            if (!skip && s == 8 && how == CradleControls.How.PRESS) after = CradleControls.shown(lab.level, in);
            if (!skip && s == 60) {
                if (how != CradleControls.How.PRESS) after = CradleControls.shown(lab.level, in);
                if (how == CradleControls.How.FLIP) hit(p);
            }
            if (!skip && s < 120) return null;
            if (!skip) {
                int did = differ(before, after), left = how == CradleControls.How.ONCE ? 0 : differ(before, CradleControls.shown(lab.level, in));
                String where = name + " at " + p.subtract(origin).toShortString();
                if (did == 0 && !CradleControls.heard(name)) bad.add(where + " does nothing");
                else if (left > 0) bad.add(where + " leaves " + left + " of " + did + " blocks changed");
                else good.add(name + " " + (did == 0 ? "heard only" : did + " blocks"));
            }
            next++;
            from = t + 1;
            if (next < switches.size()) return null;
            return done((bad.isEmpty() ? "PASS " : "FAIL " + bad + "; fine: ") + good);
        }
    }

    static final class Report extends Standing {
        private long lit = -1, seen;

        Report(String id, Rotation site) { super(id, site); }

        /** Light spreads off the main thread, and a check's ticks run faster than it: wait until it has been the same for half a second. */
        private boolean settled() {
            if (System.currentTimeMillis() - seen < 500) return false;
            long sum = 0;
            for (BlockPos p : BlockPos.betweenClosed(at(box.x0(), box.y0(), box.z0()), at(box.x1(), box.y1(), box.z1()))) sum += lab.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p);
            boolean same = sum == lit && sum > 0;
            lit = sum;
            seen = System.currentTimeMillis();
            return same;
        }

        @Override
        String step(CradleLab lab, int t) throws Exception {
            if (judged != null) {                                                         // a place in the open air: its pictures once the light is right
                if (t < opened + 60 || t < opened + 2_000 && !settled()) return null;
                pictures();
                return done(CradleKitChecks.verdict(judged, "all thirteen measures"));
            }
            if (t == 1) draw();
            if (t < (CradlePlan.CARDS.get(id).key() ? 400 : 140)) return null;      // light in the big halls takes its time
            if (t < 20_000 && !settled()) return null;
            Set<String> bad = new TreeSet<>();
            List<CradleReport.Target> targets = new ArrayList<>();
            for (var d : CradlePlan.DOORS) if (d.a().equals(id) || d.b().equals(id)) targets.add(new CradleReport.Target("door", doorway(d.gap(), 0)));
            for (var p : CradlePlan.PORTS) if (p.room().equals(id) && (p.kind() == CradlePlan.Kind.ITEMS_IN || p.kind() == CradlePlan.Kind.ITEMS_OUT))
                targets.add(new CradleReport.Target(p.kind() == CradlePlan.Kind.ITEMS_IN ? "port in" : "port out", at(p.gap().x0(), box.y0(), north() ? box.z1() - 3 : box.z0() + 3)));
            for (var l : CradlePlan.LIFTS) if (l.people() && l.stops().contains(id)) targets.add(new CradleReport.Target("lift", at(in(l.box().x0() + 1, box.x0(), box.x1()), box.y0(), in(l.box().z0() < 112 ? l.box().z1() + 2 : l.box().z0() - 2, box.z0(), box.z1()))));
            for (var s : spec.targets) targets.add(new CradleReport.Target(s.name(), at(s.at())));
            List<CradleReport.Clear> clear = new ArrayList<>();
            for (var c : spec.clear) {
                BlockPos a = at(c.box().x0(), c.box().y0(), c.box().z0()), b = at(c.box().x1(), c.box().y1(), c.box().z1());
                clear.add(new CradleReport.Clear(new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ())), new BlockPos(Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ())), c.why()));
            }
            var allowed = new HashSet<>(spec.allowed);
            BlockPos a = at(box.x0(), box.y0(), box.z0()), z = at(box.x1(), box.y1(), box.z1());
            var res = CradleReport.run(lab.level, new CradleReport.Room(id, a, z, CradlePlan.CARDS.get(id).key(), DRESSING.getOrDefault(id, 0), clear, targets, allowed, List.copyOf(Kit.MISSING)));
            for (var line : res.lines()) {
                CradleLab.say("NOTE " + line);
                // Out of doors there is daylight (the check's stone keeps it out), and the yard's doors belong to the buildings round it.
                if (!line.pass() && !(line.no() == 9 && id.matches("T9|T1[0-2]") || line.no() == 11 && id.equals("T9"))) bad.add("measure " + line.no());
            }
            // The lab is a machine, like the ship: metal, not timber.
            java.util.Map<String, Integer> wood = new java.util.TreeMap<>();
            for (BlockPos p : BlockPos.betweenClosed(at(box.x0() - 1, box.y0() - 4, box.z0() - 1), at(box.x1() + 1, box.y1() + 1, box.z1() + 1))) {
                String b = BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(p).getBlock()).toString();
                if (WOOD.matcher(b).find() && !(id.equals("T5") && b.equals("minecraft:oak_wood")) && !(id.matches("T9|T1[0-2]") && b.matches(".*_(log|wood)")))   // the one old tree
                    wood.merge(b, 1, Integer::sum);
                // A drawer is drawn only with facing=down and its front in subfacing; any other pair is invisible.
                if (b.startsWith("functionalstorage:") && lab.level.getBlockState(p).toString().matches(".*[\\[,]facing=(north|south|east|west).*")) bad.add("invisible drawer: " + b);
                // And its front must not stand against a wall, a funnel or a belt: then a player sees only its blank back.
                var sub = b.startsWith("functionalstorage:") ? java.util.regex.Pattern.compile("subfacing=(north|south|east|west)").matcher(lab.level.getBlockState(p).toString()) : null;
                if (sub != null && sub.find()) {
                    BlockPos f = p.relative(net.minecraft.core.Direction.byName(sub.group(1)));
                    var s = lab.level.getBlockState(f);
                    String n = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
                    if (s.isSolidRender(lab.level, f) || n.contains("funnel") || n.equals("belt")) {
                        BlockPos in = p.subtract(origin).rotate(site == Rotation.NONE ? site : Rotation.values()[4 - site.ordinal() & 3]);
                        CradleLab.say("NOTE hidden drawer front at " + in.toShortString() + ": " + n);
                        // Goods standing about before a rack are only noted: a player can move them.
                        if (!n.matches(".*(barrel|cardboard).*") && !id.equals("W11")) bad.add("hidden drawer front");
                    }
                }
            }
            int woods = wood.values().stream().mapToInt(i -> i).sum();
            CradleLab.say("NOTE 13 " + (woods <= WOOD_LIMIT ? "PASS" : "FAIL") + " wood               " + woods + " " + wood + "  (limit: " + WOOD_LIMIT + ")");
            if (woods > WOOD_LIMIT) bad.add("wood");
            for (String s : Kit.WRONG) bad.add("wrong: " + s);
            int loose = 0, off = 0;
            for (BlockPos q : BlockPos.betweenClosed(a, z)) {
                var state = lab.level.getBlockState(q);
                if (state.isAir()) continue;
                String l = CradleKitChecks.loose(lab.level, q.immutable());
                BlockPos in = q.subtract(origin).rotate(site == Rotation.NONE ? site : Rotation.values()[4 - site.ordinal() & 3]);
                if (l != null && loose++ < 12) CradleLab.say("NOTE touches nothing at " + in.toShortString() + ": " + l);
                if (!state.canSurvive(lab.level, q) && !com.tmac2k.allclear.test.CradleReport.crushing(lab.level, q, state) && off++ < 12) CradleLab.say("NOTE will fall off at " + in.toShortString() + ": " + state);
            }
            if (loose > 0) bad.add(loose + " blocks touch nothing");
            if (off > 0) bad.add(off + " blocks will fall off");
            if (spilt() > 0) bad.add(spilt() + " items lying about" + lying());
            if (site == Rotation.NONE && id.startsWith("T")) {
                openAir();
                judged = bad;
                opened = t;
                return null;
            }
            if (site == Rotation.NONE) pictures();
            return done(CradleKitChecks.verdict(bad, "all thirteen measures"));
        }

        private Set<String> judged;
        private int opened;

        /** Takes the rock away round a building of the terrace, and lets in something like daylight: only for its pictures. */
        private void openAir() {
            var mine = CradlePlan.CARDS.get(id).boxes();
            int far = 26;      // the filling is a stone nobody builds with, so that what is left of it can be told from the building
            net.minecraft.world.level.block.state.BlockState lamp = Kit.state("minecraft:light[level=15]"), air = Kit.state("minecraft:air"), grass = Kit.state("minecraft:grass_block");
            for (int x = box.x0() - far; x <= box.x1() + far; x++) for (int z = box.z0() - far; z <= box.z1() + far; z++) for (int y = 99; y <= box.y1() + 5; y++) {
                final int px = x, py = y, pz = z;
                if (lab.level.getBlockState(at(x, y, z)).is(net.minecraft.world.level.block.Blocks.INFESTED_DEEPSLATE) && y > 99) lab.level.setBlock(at(x, y, z), x % 5 == 0 && y % 5 == 0 && z % 5 == 0 ? lamp : air, 2);
                if (mine.stream().anyMatch(o -> px >= o.x0() - 1 && px <= o.x1() + 1 && py >= o.y0() - 1 && py <= o.y1() + 1 && pz >= o.z0() - 1 && pz <= o.z1() + 1)) continue;
                // What the place puts outside its box stays: its roof plant, the sign over its door.
                if (y > 99 && Math.abs(2 * x - box.x0() - box.x1()) <= box.x1() - box.x0() + 20 && Math.abs(2 * z - box.z0() - box.z1()) <= box.z1() - box.z0() + 20) continue;
                lab.level.setBlock(at(x, y, z), y == 99 ? grass : x % 5 == 0 && y % 5 == 0 && z % 5 == 0 ? lamp : air, 2);
            }
        }

        private void pictures() throws Exception {
            BlockPos a = at(box.x0(), box.y0(), box.z0()), z = at(box.x1(), box.y1(), box.z1());
                CradleViews.draw(lab.level, "room_" + id, a, z, CradleKitChecks.PICTURES);
                // Every box of the place is in the picture, the pit under the hall and the dam beside the house too.
                var all = CradlePlan.CARDS.get(id).boxes();
                BlockPos low = at(all.stream().mapToInt(CradlePlan.Box::x0).min().getAsInt(), all.stream().mapToInt(CradlePlan.Box::y0).min().getAsInt(), all.stream().mapToInt(CradlePlan.Box::z0).min().getAsInt());
                BlockPos high = at(all.stream().mapToInt(CradlePlan.Box::x1).max().getAsInt(), all.stream().mapToInt(CradlePlan.Box::y1).max().getAsInt(), all.stream().mapToInt(CradlePlan.Box::z1).max().getAsInt());
                if (id.startsWith("T")) CradleViews.eyes(lab.level, "room_" + id, low, high, eyes(), CradleKitChecks.PICTURES, 28, 0x9DB9DC);
            else CradleViews.eyes(lab.level, "room_" + id, low, high, eyes(), CradleKitChecks.PICTURES);
        }

        /** The six places every room is judged from, and the builder's own. */
        List<CradleViews.Eye> eyes() {
            int y = box.y0(), mx = (box.x0() + box.x1()) / 2, mz = (box.z0() + box.z1()) / 2;
            BlockPos mid = at(mx, y + 1, mz), hero = spec.hero == null ? mid : at(spec.hero);
            List<CradleViews.Eye> out = new ArrayList<>();
            if (id.startsWith("T")) {                                                     // from the yard, and from behind
                int front = north() ? box.z1() + 22 : box.z0() - 22, back = north() ? box.z0() - 20 : box.z1() + 20, up = (box.y0() + box.y1()) / 2;
                out.add(new CradleViews.Eye("0-yard", at(box.x0() - 10, 100, front), at(mx, up, mz)));
                out.add(new CradleViews.Eye("0-behind", at(box.x1() + 14, 100, back), at(mx, up, mz)));
            }
            for (var d : CradlePlan.DOORS) if (d.a().equals(id) || d.b().equals(id)) {
                out.add(new CradleViews.Eye("1-door", doorway(d.gap(), 0), hero));
                out.add(new CradleViews.Eye("2-middle-to-door", at(mx, y, mz), doorway(d.gap(), 1)));
                break;
            }
            int i = 3;
            for (int[] c : new int[][]{{box.x0() + 1, box.z0() + 1}, {box.x1() - 1, box.z0() + 1}, {box.x0() + 1, box.z1() - 1}, {box.x1() - 1, box.z1() - 1}})
                out.add(new CradleViews.Eye(i++ + "-" + (c[1] < mz ? "north" : "south") + (c[0] < mx ? "west" : "east"), at(c[0], y, c[1]), mid));
            for (var v : spec.views) out.add(new CradleViews.Eye(i++ + "-" + v.name(), at(v.from()), at(v.to())));
            return out;
        }
    }

    /** The card's numbers for the rooms that have a card with one. */
    static final Map<String, Integer> DRESSING = Map.ofEntries(Map.entry("W1", 340), Map.entry("W2", 440), Map.entry("W3", 440), Map.entry("W4", 500), Map.entry("W5", 670), Map.entry("W6", 370), Map.entry("W7", 340), Map.entry("W8", 440), Map.entry("W9", 310), Map.entry("W10", 440), Map.entry("W11", 470), Map.entry("H1", 240), Map.entry("H2", 290), Map.entry("H3", 710), Map.entry("H4", 650), Map.entry("H5", 590), Map.entry("H6", 400), Map.entry("H7", 340), Map.entry("H8", 360), Map.entry("D1", 1340), Map.entry("D2", 480), Map.entry("D3", 420), Map.entry("D4", 240), Map.entry("P1", 1190), Map.entry("P2", 830), Map.entry("P3", 1360), Map.entry("P4", 1120), Map.entry("C1", 530), Map.entry("C2", 670), Map.entry("C3", 450), Map.entry("C4", 1060), Map.entry("T1", 40), Map.entry("T2", 25), Map.entry("T3", 25), Map.entry("T4", 40), Map.entry("T5", 25), Map.entry("T6", 25), Map.entry("T7", 25), Map.entry("T8", 40), Map.entry("T9", 25), Map.entry("T10", 25), Map.entry("T11", 25), Map.entry("T12", 25));

    static final class Port extends Standing {
        Port(String id) { super(id, Rotation.NONE); }

        @Override
        String step(CradleLab lab, int t) throws Exception {
            boolean right = false, east = north();             // the trunk runs east past the north rooms and back west past the south ones
            int lane = north() ? 114 : 118, x0 = box.x0() - 2, x1 = box.x1() + 2, from0 = east ? x0 : x1, to0 = east ? x1 : x0;
            Kit in = null, out = null;
            if (t == 1) {
                draw();
                in = port(CradlePlan.Kind.ITEMS_IN);
                out = port(CradlePlan.Kind.ITEMS_OUT);
                int pi = in.spot(right ? 1 : -1, 0, 0).getX(), po = out.spot(right ? -1 : 1, 0, 0).getX();
                Kit k = Kit.at(all(), 0, 68, lane, Direction.SOUTH);
                for (int x = x0; x <= x1; x++) k.set(x, 0, 0, "create:belt[facing=east,slope=horizontal,casing=false,part=" + (x == x0 ? "start" : x == x1 ? "end" : x == pi || x == po ? "pulley" : "middle") + "]").set(x, 1, 0, "minecraft:air");
                k.set(x0, 0, 1, "create:creative_motor[facing=north]").set(from0, 1, 0, "create:chute[facing=down]").set(from0, 2, 0, "minecraft:barrel[facing=up]").fill(east ? x1 + 1 : x0 - 3, 0, 0, east ? x1 + 3 : x0 - 1, 3, 0, "minecraft:air");
                if (!east) {
                    BlockPos m = at(x0, 68, lane + 1).subtract(lab.at);
                    CradleSpikes.tag(lab, m.getX(), m.getY(), m.getZ(), tag -> tag.putInt("ScrollValue", -16));
                }
                Works.bringsIn(in, right);
                Works.takesOut(out, right);
            }
            in = port(CradlePlan.Kind.ITEMS_IN);
            out = port(CradlePlan.Kind.ITEMS_OUT);
            if (t == 10) {
                var tunnel = lab.level.getBlockEntity(at(in.spot(0, Works.LANE_V + 1, Works.LANE_D)));
                if (tunnel == null || !CradleKitChecks.filter(tunnel, in.out, Kit.item("minecraft:iron_ingot"))) return done("FAIL the tunnel's filter can't be set");
                if (!(lab.level.getBlockEntity(at(out.spot(0, 3, 1))) instanceof net.minecraft.world.Container barrel)) return done("FAIL no barrel to put things in");
                barrel.setItem(0, Kit.item("minecraft:copper_ingot*5"));
                var from = (net.minecraft.world.Container) lab.level.getBlockEntity(at(from0, 70, lane));
                from.setItem(0, Kit.item("minecraft:iron_ingot*8"));
                from.setItem(1, Kit.item("minecraft:gold_ingot*8"));
            }
            if (t < 100 || t % 20 != 0) return null;
            var be = lab.level.getBlockEntity(at(in.spot(0, 1, 2)));
            String held = be == null ? "" : be.saveWithoutMetadata(lab.level.registryAccess()).toString();
            var m = java.util.regex.Pattern.compile("count:(\\d+)[^{}]*id:\"minecraft:iron_ingot\"").matcher(held);
            int iron = 0;
            while (m.find()) iron += Integer.parseInt(m.group(1));
            int gold = 0, copper = 0;
            for (var e : lab.level.getEntitiesOfClass(ItemEntity.class, new AABB(at(to0, 68, lane)).inflate(5))) {
                String what = BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getPath();
                if (what.equals("gold_ingot")) gold += e.getItem().getCount();
                if (what.equals("copper_ingot")) copper += e.getItem().getCount();
            }
            String s = iron + " of 8 iron in, " + gold + " of 8 gold gone by, " + copper + " of 5 copper out";
            if (iron == 8 && gold == 8 && copper == 5) return done("PASS " + s);
            return t < 1600 ? null : done("FAIL " + s);
        }
    }

    /**
     * X1, the trunk with nothing but the Spine round it: five of a thing put in at every room must all reach Storage, and
     * what Storage puts on must reach the room that asks for it. Turned by one motor where the dam's shaft will come in.
     */
    static final class TrunkLoop extends Standing {
        private final Map<String, Integer> got = new java.util.TreeMap<>();
        private int back, kept;

        TrunkLoop(Rotation site) { super("P1", site); }

        private static List<CradlePlan.Port> ports(CradlePlan.Kind kind) { return CradlePlan.PORTS.stream().filter(p -> p.kind() == kind).toList(); }

        private BlockPos depot(CradlePlan.Port p) { return at(com.tmac2k.allclear.cradle.rooms.Trunk.hand(null, p).spot(0, 1, 2)); }

        private net.minecraft.world.Container barrel(CradlePlan.Port p) { return (net.minecraft.world.Container) lab.level.getBlockEntity(at(com.tmac2k.allclear.cradle.rooms.Trunk.hand(null, p).spot(0, 3, 1))); }

        private int holds(CradlePlan.Port p, String item) {
            var be = lab.level.getBlockEntity(depot(p));
            if (be == null) return 0;
            var m = java.util.regex.Pattern.compile("count:(\\d+)[^{}]*id:\"" + item + "\"").matcher(be.saveWithoutMetadata(lab.level.registryAccess()).toString());
            int n = 0;
            while (m.find()) n += Integer.parseInt(m.group(1));
            return n;
        }

        /** Where things are: still in a barrel, on which belt, or on the floor. */
        private String where() {
            StringBuilder s = new StringBuilder();
            for (var p : ports(CradlePlan.Kind.ITEMS_OUT)) if (!barrel(p).isEmpty()) s.append(" barrel ").append(p.room());
            for (BlockPos q : BlockPos.betweenClosed(8, 66, 104, 150, 72, 128)) {
                var be = lab.level.getBlockEntity(at(q));
                if (be == null || !BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath().matches("belt|depot|brass_tunnel|chute")) continue;
                String tag = be.saveWithoutMetadata(lab.level.registryAccess()).toString();
                var m = java.util.regex.Pattern.compile("count:(\\d+)[^{}]*id:\"minecraft:copper_ingot\"").matcher(tag);
                int n = 0;
                while (m.find()) n += Integer.parseInt(m.group(1));
                if (n > 0) s.append(" | ").append(n).append(" in ").append(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath()).append(' ').append(q.toShortString());
            }
            for (var e : lab.level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(at(8, 60, 100), at(150, 80, 130)))) s.append(" | loose ").append(e.getItem()).append(" at ").append(e.blockPosition().subtract(origin).toShortString());
            return s.toString();
        }

        private float speed(int x, int y, int z) {
            BlockPos r = at(x, y, z).subtract(lab.at);
            return lab.be(r.getX(), r.getY(), r.getZ()) == null ? Float.NaN : lab.speed(r.getX(), r.getY(), r.getZ());
        }

        @Override
        String step(CradleLab lab, int t) throws Exception {
            if (t == 1) {
                draw();
                for (var p : CradlePlan.PORTS) if (p.kind() == CradlePlan.Kind.SHAFT) CradleRooms.box(all(), p.gap().x0(), p.gap().y0(), p.gap().z0(), p.gap().x0(), p.gap().y0(), p.gap().z1(), Kit.state("create:shaft[axis=z]"));
                for (var p : CradlePlan.PORTS) if (p.kind() == CradlePlan.Kind.ITEMS_IN || p.kind() == CradlePlan.Kind.ITEMS_OUT) com.tmac2k.allclear.cradle.rooms.Trunk.hand(all(), p).air(-1, 0, 0, 1, 3, 2);
                for (var w : com.tmac2k.allclear.cradle.rooms.Trunk.wholes()) w.draw().accept(all());
                Kit.at(all(), 15, 74, 121, Direction.SOUTH).set(0, 0, 0, "create:creative_motor[facing=north]");
                BlockPos m = at(15, 74, 121).subtract(lab.at);
                CradleSpikes.tag(lab, m.getX(), m.getY(), m.getZ(), n -> n.putInt("ScrollValue", -64));
            }
            if (t == 40) for (var p : ports(CradlePlan.Kind.ITEMS_IN)) if (!com.tmac2k.allclear.cradle.rooms.Trunk.ask(lab.level, origin, site, p)) return done("FAIL " + p.room() + "'s tunnel can't be told what to take");
            if (t == 60) {
                StringBuilder s = new StringBuilder();
                // In a turned site the lab's z or x may run against the world's, and the same turning counts the other way.
                int onZ = site.rotate(Direction.SOUTH).getAxisDirection().getStep(), onX = site.rotate(Direction.EAST).getAxisDirection().getStep();
                for (var p : ports(CradlePlan.Kind.SHAFT)) {
                    float v = speed(p.gap().x0(), 74, p.gap().z0()), want = p.room().equals("W6") || p.gap().z0() > 116 ? 64 * onZ : -64 * onZ;
                    if (v != want) s.append(' ').append(p.room()).append(' ').append(v).append(" not ").append(want);
                }
                for (int[] q : new int[][]{{10, 114, -64 * onZ}, {147, 114, -64 * onZ}, {148, 118, 64 * onZ}, {11, 118, 64 * onZ}, {148, 116, 64 * onX}, {10, 116, -64 * onX}})
                    if (speed(q[0], 68, q[1]) != q[2]) s.append(" belt ").append(q[0]).append(',').append(q[1]).append(' ').append(speed(q[0], 68, q[1])).append(" not ").append(q[2]);
                if (!s.isEmpty()) return done("FAIL turning:" + s);
                for (var p : ports(CradlePlan.Kind.ITEMS_OUT)) if (!p.room().equals("W11")) barrel(p).setItem(0, Kit.item("minecraft:copper_ingot*5"));
            }
            if (t < 100 || t % 20 != 0) return null;
            var store = ports(CradlePlan.Kind.ITEMS_IN).stream().filter(p -> p.room().equals("W11")).findFirst().orElseThrow();
            if (back == 0) {
                // The Storage Core empties its table at once; here the test does.
                var table = lab.level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, depot(store), Direction.UP);
                if (table != null) for (int i = 0; i < table.getSlots(); i++) kept += table.extractItem(i, 64, false).getCount();
                int n = kept;
                if (n < 50) return t < 4000 ? null : done("FAIL only " + n + " of 50 copper reached Storage;" + where());
                back = t;
                var from = barrel(ports(CradlePlan.Kind.ITEMS_OUT).stream().filter(p -> p.room().equals("W11")).findFirst().orElseThrow());
                int i = 0;
                for (String item : com.tmac2k.allclear.cradle.rooms.Trunk.ASKS.values()) from.setItem(i++, Kit.item(item + "*4"));
                return null;
            }
            boolean all = true;
            for (var p : ports(CradlePlan.Kind.ITEMS_IN)) if (!p.room().equals("W11")) {
                got.put(p.room(), holds(p, com.tmac2k.allclear.cradle.rooms.Trunk.ASKS.get(p.room())));
                all &= got.get(p.room()) == 4;
            }
            String s = "50 of 50 copper from ten rooms in Storage after " + back / 20 + " s; 4 of each asked for came back: " + got + " after " + (t - back) / 20 + " s; " + spilt() + " spilt";
            if (all) return done((spilt() == 0 ? "PASS " : "FAIL ") + s);
            return t - back < 6000 ? null : done("FAIL " + s + where());
        }
    }

    /** Nobody looks after it: its own first stock runs out, or its store stands full, for a long time. Looked after again, it must go on. */
    static final class Neglect extends Line {
        final boolean fill;
        static final int LONG = 108_000;
        int before, stood;

        Neglect(String id, boolean fill) {
            super(id, Rotation.NONE, 0);
            this.fill = fill;
        }

        void stuff() {
            spec.line.makes().forEach((p, item) -> {
                BlockPos r = at(p).subtract(lab.at);
                for (int i = 0; i < 80; i++) lab.insert(r.getX(), r.getY(), r.getZ(), null, CradleLab.item(item, 64));
            });
        }

        /** What the line is still to be fed with. */
        int left() { return spec.line.feeds().entrySet().stream().mapToInt(e -> count(e.getKey(), e.getValue())).sum(); }

        /** Two stacks of each to work on and no more, so that it runs dry in good time. */
        void ration() {
            spec.line.feeds().forEach((p, item) -> {
                BlockPos r = at(p).subtract(lab.at);
                var h = lab.items(r.getX(), r.getY(), r.getZ(), null);
                for (int s = 0; s < h.getSlots(); s++) for (int n = 0; n < 200 && !h.extractItem(s, 64, false).isEmpty(); n++) {}
                for (int i = 0; i < 2; i++) lab.insert(r.getX(), r.getY(), r.getZ(), null, CradleLab.item(item, 64));
            });
        }

        @Override
        String step(CradleLab lab, int t) {
            if (t == 1) draw();
            if (t == 5) {
                if (fill) feed();
                else ration();
                had = made();
            }
            if (t == 201) click(spec.line.lever());
            if (t == 4_000) {
                before = made() - had;
                if (before <= 0) return done("FAIL made nothing at first");
                if (fill) stuff();
            }
            if (t % 200 == 0) worst = Math.max(worst, spilt());
            if (t == LONG) {
                stood = made();
                if (!fill && left() > 0) return done("FAIL never ran dry: " + left() + " still to work on");
                if (fill) empty();
                else feed();
            }
            if (t < LONG + 9_600) return null;
            int again = made() - (fill ? 0 : stood);
            return done((again > 5 && worst < 40 ? "PASS " : "FAIL ") + before + " made in 3 min, stood " + (fill ? "full" : "without anything to work on") + " with " + stood + " for " + LONG / 1200 + " min; looked after again, " + again + " in 8 min; most items lying about " + worst);
        }
    }

    /** Runs {@code length} ticks, then full, emptied, and switched off. */
    static class Line extends Standing {
        final int length;
        int had, mid, end, worst, full, after, off;

        Line(String id, Rotation site, int length) {
            super(id, site);
            this.length = length;
        }

        int made() { return spec.line.makes().entrySet().stream().mapToInt(e -> count(e.getKey(), e.getValue())).sum(); }

        void empty() {
            spec.line.makes().keySet().forEach(p -> {
                BlockPos r = at(p).subtract(lab.at);
                var h = lab.items(r.getX(), r.getY(), r.getZ(), null);
                for (int s = 0; s < h.getSlots(); s++) for (int n = 0; n < 200 && !h.extractItem(s, 64, false).isEmpty(); n++) {}
            });
        }

        void feed() {
            spec.line.feeds().forEach((p, item) -> {
                BlockPos r = at(p).subtract(lab.at);
                for (int i = 0; i < 40; i++) lab.insert(r.getX(), r.getY(), r.getZ(), null, CradleLab.item(item, 64));
            });
        }

        @Override
        String step(CradleLab lab, int t) {
            if (t == 1) draw();
            if (t == 5) feed();
            if (t == 200) {
                had = made();                               // a drawer may start with one, to keep its place
                mid = made();
            }
            if (t == 201) click(spec.line.lever());
            if (t % 200 == 0) worst = Math.max(worst, spilt());
            if (t == 200 + length / 2) {
                if (made() == mid) return done("FAIL made nothing in " + length / 2400 + " min; " + worst + " items lying about");
                mid = made();
            }
            if (t == 200 + length) {
                end = made();
                if (end == mid) return done("FAIL it stopped by itself after making " + end);
                feed();
                spec.line.makes().forEach((p, item) -> {
                    BlockPos r = at(p).subtract(lab.at);
                    for (int i = 0; i < 80; i++) lab.insert(r.getX(), r.getY(), r.getZ(), null, CradleLab.item(item, 64));
                });
            }
            int fill = length / 4;
            if (t == 200 + length + fill) {
                full = made();
                empty();
            }
            if (t == 200 + length + fill * 2) {
                after = made();
                click(spec.line.lever());
            }
            if (t == 400 + length + fill * 2) off = made();
            if (t < 1000 + length + fill * 2) return null;
            int last = made();
            String s = end - had + " made in " + length / 1200 + " min (" + (end - mid) + " in the second half); " + after + " after standing full at " + full + "; most items lying about " + worst + "; " + (last - off) + " after it was switched off";
            return done((after > 0 && worst < 40 && last == off ? "PASS " : "FAIL ") + s);
        }
    }
}
