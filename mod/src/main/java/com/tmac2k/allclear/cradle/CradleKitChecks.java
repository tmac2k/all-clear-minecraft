package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Lights;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.cradle.kit.Shells;
import com.tmac2k.allclear.cradle.kit.Shells.Bay;
import com.tmac2k.allclear.cradle.kit.Shells.Ceiling;
import com.tmac2k.allclear.cradle.kit.Shells.Floor;
import com.tmac2k.allclear.cradle.kit.Style;
import com.tmac2k.allclear.cradle.kit.Works;
import com.tmac2k.allclear.test.CradleReport;
import com.tmac2k.allclear.test.CradleViews;
import com.tmac2k.allclear.worldgen.Builder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Rotation;

/** The lab's checks of the kit: its parts, its port and its switches. */
final class CradleKitChecks {
    private CradleKitChecks() {}

    static void add(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("blocks-list", BlocksList::new);
        to.put("kit-shells", KitShells::new);
        to.put("kit-props", KitProps::new);
        to.put("kit-parts", KitParts::new);
        to.put("port", Port::new);
        to.put("port-again", PortAgain::new);
        to.put("drawers", Drawers::new);
        to.put("switches", Switches::new);
        to.put("switches-again", SwitchesAgain::new);
    }

    static Builder builder(CradleLab lab, int r) {
        return Builder.live(lab.level, lab.box(-r, -40, -r, r, 60, r), lab.at, Rotation.NONE);
    }

    static final Path PICTURES = Path.of("views");

    /** Every block there is with its properties, into blocks.txt: what the kit may be written with. */
    static final class BlocksList implements CradleLab.Check {
        @Override public void start(CradleLab lab) {}

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            List<String> out = new ArrayList<>();
            for (var b : BuiltInRegistries.BLOCK) out.add(BuiltInRegistries.BLOCK.getKey(b) + " " + b.getStateDefinition().getProperties().stream()
                    .map(p -> p.getName() + "=" + p.getPossibleValues().stream().map(Object::toString).collect(Collectors.joining("|"))).collect(Collectors.joining(" ")));
            Files.write(Path.of("blocks.txt"), out);
            return "PASS " + out.size() + " blocks";
        }
    }

    /** K1: nine bare rooms, a ceiling each, all bays and floors among them, measured with the room report and drawn. */
    static final class KitShells implements CradleLab.Check {
        static final int W = 21, L = 15;
        static final Style[] STYLES = {Style.WORKS, Style.HOT, Style.DEEP, Style.HOME, Style.CLEAN};

        static Box room(int i) {
            int x = (i % 3) * 32 - 40, z = (i / 3) * 28 - 34;
            return new Box(x, 0, z, x + W - 1, (i % 3 == 0 ? 7 : i % 3 == 1 ? 9 : 14) - 1, z + L - 1);
        }

        @Override
        public void start(CradleLab lab) {
            lab.hold(-64, -64, 72, 64);
        }

        void draw(CradleLab lab) {
            Builder b = builder(lab, 90);
            Bay[] all = Bay.values();
            int n = 0;
            for (int i = 0; i < Ceiling.values().length; i++) {
                Box r = room(i);
                Ceiling c = Ceiling.values()[i];
                Style s = c == Ceiling.RIBS ? Style.HOME : c == Ceiling.ROCK ? Style.DEEP : c == Ceiling.COFFERS ? Style.CLEAN : STYLES[i % 3];
                CradleRooms.box(b, r.x0() - 1, -2, r.z0() - 1, r.x1() + 1, r.y1() + 1, r.z1() + 1, Kit.state("minecraft:stone"));
                CradleRooms.box(b, r.x0(), 0, r.z0(), r.x1(), r.y1(), r.z1(), Kit.state("minecraft:air"));
                Shells.floor(Kit.at(b, r.x0(), 0, r.z0(), Direction.SOUTH), W, L, s, Floor.values()[i % 7], (u, d) -> Math.abs(u - W / 2) <= 2 || d >= 6 && d <= 8);
                Shells.ceiling(Kit.at(b, r.x0(), r.y1(), r.z0(), Direction.SOUTH), W, L, s, c);
                for (Direction side : new Direction[]{Direction.NORTH, Direction.EAST, Direction.WEST})
                    Shells.wall(Shells.wallOf(b, r, side), side == Direction.NORTH ? W : L, r.high(), s, side == Direction.NORTH
                            ? new Bay[]{all[n++ % 16], all[n++ % 16], all[n++ % 16], all[n++ % 16]} : new Bay[]{all[n++ % 16], all[n++ % 16], all[n++ % 16]});
                Kit south = Shells.wallOf(b, r, Direction.SOUTH);
                Shells.wall(south, 9, r.high(), s, all[n++ % 16], all[n++ % 16]);
                Shells.wall(south.to(W - 8, 0, 0), 8, r.high(), s, all[n++ % 16], all[n++ % 16]);
                Shells.door(south.to(8, 0, 0), 5, 4, r.high(), s, s.colour(), "FIRST LOOP/2");
                south.air(8, 0, -1, 12, 3, -1);
            }
        }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) draw(lab);
            if (t < 100) return null;
            Set<String> bad = new TreeSet<>();
            for (int i = 0; i < Ceiling.values().length; i++) {
                Box r = room(i);
                BlockPos a = lab.p(r.x0(), 0, r.z0()), z = lab.p(r.x1(), r.y1(), r.z1());
                String name = "shell_" + Ceiling.values()[i].name().toLowerCase(java.util.Locale.ROOT);
                var res = CradleReport.run(lab.level, new CradleReport.Room(name, a, z, false, 0, List.of(), List.of(new CradleReport.Target("door", lab.p(r.x1() - 10, 0, r.z1() + 1))), Set.of(), List.of()));
                for (BlockPos q : BlockPos.betweenClosed(a.offset(1, 1, 1), z.offset(-1, 0, -1))) {
                    if (lab.level.getBlockState(q).isAir()) continue;
                    String loose = loose(lab.level, q.immutable());
                    if (loose != null) bad.add(name + " touches nothing at " + q.subtract(a).toShortString() + ": " + loose);
                }
                for (int no : new int[]{3, 4, 9, 11, 12}) {
                    if (!res.line(no).pass()) bad.add(name + " " + no);
                    CradleLab.say("NOTE " + name + " " + res.line(no));
                }
                CradleViews.draw(lab.level, name, a, z, PICTURES);
            }
            return verdict(bad, Bay.values().length + " bays, " + Ceiling.values().length + " ceilings, " + Floor.values().length + " floors");
        }
    }

    /** K3: every prop set, three variants side by side against a wall and a fourth in a mirror; turned a quarter from group to group. */
    static final class KitProps implements CradleLab.Check {
        final List<Props.Prop> all = List.copyOf(Props.ALL.values());

        /** A stall for each set: four variants in a row, in the direction {@code i} asks for. */
        static int[] stall(int i) { return new int[]{(i % 6) * 34 - 100, (i / 6) * 14 - 84}; }

        static Kit wall(Builder b, int i) {
            int[] s = stall(i);
            return Kit.at(b, s[0], 0, s[1], Direction.SOUTH);
        }

        static Kit side(Builder b, int i, int k) {
            int[] s = stall(i);
            return Kit.at(b, s[0] + 7, 12 + k * 10, s[1] + 6, new Direction[]{Direction.EAST, Direction.NORTH, Direction.WEST}[k]);
        }

        @Override public void start(CradleLab lab) { lab.hold(-112, -96, 112, 96); }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) {
                Builder b = builder(lab, 112);
                for (int i = 0; i < all.size(); i++) {
                    Props.Prop s = all.get(i);
                    Kit p = wall(b, i);
                    int w = 4 * (s.wide() + 2) - 1;
                    p.fill(-1, -1, -1, w, 6, 6, "minecraft:air").fill(-1, -1, -1, w, -1, 6, "minecraft:light_gray_concrete").fill(-1, 0, -1, w, 5, -1, "minecraft:white_concrete");
                    for (int k = 0; k < 4; k++) s.draw().draw(k < 3 ? p.to(k * (s.wide() + 2), 0, 0) : p.to(k * (s.wide() + 2), 0, 0).mirrored(s.wide()), k % 3);
                    for (int k = 0; k < 3; k++) {                // and each variant against another wall, higher up
                        Kit q = side(b, i, k);
                        q.fill(-1, -1, -1, s.wide(), -1, s.deep(), "minecraft:stone").fill(-1, 0, -1, s.wide(), 5, -1, "minecraft:stone");
                        s.draw().draw(q, k);
                    }
                }
            }
            if (t < 100) return null;
            Set<String> bad = new TreeSet<>();
            Builder b = builder(lab, 112);
            for (int i = 0; i < all.size(); i++) {
                Props.Prop s = all.get(i);
                Kit p = wall(b, i);
                int w = 4 * (s.wide() + 2) - 1;
                Set<String> looks = new java.util.HashSet<>();
                for (int k = 0; k < 4; k++) {
                    StringBuilder look = new StringBuilder();
                    int blocks = 0;
                    for (int u = -1; u <= s.wide(); u++) for (int v = 0; v < 6; v++) for (int d = 0; d < 6; d++) {
                        BlockPos c = p.spot(k * (s.wide() + 2) + u, v, d);
                        BlockPos at = lab.p(c.getX(), c.getY(), c.getZ());
                        var state = lab.level.getBlockState(at);
                        if (state.isAir()) continue;
                        boolean inside = u >= 0 && u < s.wide() && v < s.high() && d < s.deep();
                        if (!inside) bad.add(s.id() + "/" + k + " sticks out at " + u + " " + v + " " + d + ": " + state.getBlock());
                        else blocks++;
                        look.append(u).append(v).append(d).append(state);
                        String loose = loose(lab.level, at);
                        if (loose != null) bad.add(s.id() + "/" + k + " touches nothing at " + u + " " + v + " " + d + ": " + loose);
                        if (!state.canSurvive(lab.level, at)) bad.add(s.id() + "/" + k + " will fall off at " + u + " " + v + " " + d + ": " + state.getBlock());
                    }
                    if (blocks < 1) bad.add(s.id() + "/" + k + " is empty");
                    look.append(lab.level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(lab.at.offset(p.spot(k * (s.wide() + 2), 0, 0))).expandTowards(s.wide() - 1, s.high() - 1, s.deep() - 1))
                            .stream().map(f -> f.blockPosition().subtract(lab.at.offset(p.spot(0, 0, 0))).getY() + f.getItem().toString()).sorted().toList());
                    if (k < 3 && !looks.add(look.toString())) bad.add(s.id() + "/" + k + " is the same as another");
                }
                for (int k = 0; k < 3; k++) for (int u = 0; u < s.wide(); u++) for (int v = 0; v < s.high(); v++) for (int d = 0; d < s.deep(); d++) {
                    BlockPos c = side(b, i, k).spot(u, v, d), at = lab.p(c.getX(), c.getY(), c.getZ());
                    var state = lab.level.getBlockState(at);
                    if (state.isAir()) continue;
                    String loose = loose(lab.level, at);
                    if (loose != null || !state.canSurvive(lab.level, at)) bad.add(s.id() + "/" + k + " on another wall: " + state + (loose != null ? " touches nothing" : " will fall off"));
                }
                BlockPos a = p.spot(0, 0, 0), z = p.spot(w - 1, Math.max(s.high(), 3), s.deep());
                CradleViews.draw(lab.level, "prop_" + s.id(), lab.p(a.getX(), a.getY(), a.getZ()), lab.p(z.getX(), z.getY(), z.getZ()), PICTURES);
            }
            CradleLab.say("NOTE " + all.size() + " sets");
            bad.addAll(boards(lab));
            for (String s : bad) CradleLab.say("NOTE " + s);
            return verdict(bad.isEmpty() ? bad : new TreeSet<>(Set.of(bad.size() + " faults")), all.size() + " sets, three variants each");
        }
    }

    /**
     * K2: a lane with a port in and a port out, for a room on either side of the trunk and in a site turned a quarter. Iron is
     * asked for: iron comes to the depot in the room, gold runs on, and what is put in the barrel gets on to the lane.
     */
    static class Port implements CradleLab.Check {
        static final int FROM = -9, IN = 0, OUT = 8, TO = 14;
        /** Rooms north and south of the lane, unturned and turned. */
        static final Direction[] WAY = {Direction.SOUTH, Direction.NORTH, Direction.SOUTH, Direction.NORTH};
        static final Rotation[] SITE = {Rotation.NONE, Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.COUNTERCLOCKWISE_90};
        static final BlockPos[] AT = {new BlockPos(-24, 0, -30), new BlockPos(24, 0, -30), new BlockPos(-24, 0, 30), new BlockPos(24, 0, 30)};
        final String[] state = new String[4];

        @Override public void start(CradleLab lab) { lab.hold(-56, -56, 56, 56); }

        static Kit hand(CradleLab lab, int i, int u) {
            Builder b = Builder.live(lab.level, lab.box(-60, -20, -60, 60, 40, 60), lab.at.offset(AT[i]), SITE[i]);
            // The trunk runs east in the design: to the right for a room south of it, to the left for one north.
            return Kit.at(b, WAY[i] == Direction.SOUTH ? u : -u, 0, WAY[i] == Direction.SOUTH ? 0 : 0, WAY[i]);
        }

        static BlockPos spot(CradleLab lab, int i, int along, int v, int d) {
            BlockPos p = hand(lab, i, 0).spot(WAY[i] == Direction.SOUTH ? along : -along, v, d);
            return lab.at.offset(AT[i]).offset(p.rotate(SITE[i]));
        }

        static Kit port(CradleLab lab, int i, int along) {
            return hand(lab, i, 0).to(WAY[i] == Direction.SOUTH ? along : -along, 0, 0);
        }

        void draw(CradleLab lab, int i) {
            boolean right = WAY[i] == Direction.SOUTH;
            Kit p = hand(lab, i, 0);
            int s = right ? 1 : -1;
            p.fill(s * (FROM - 2), -4, -8, s * (TO + 4), -4, 6, "minecraft:stone").fill(s * (FROM - 2), -1, -1, s * (TO + 4), -1, 6, "minecraft:light_gray_concrete");
            p.fill(s * (FROM - 2), 0, -2, s * (TO + 4), 4, -1, "minecraft:white_concrete").fill(s * (FROM - 2), -1, -2, s * (TO + 4), -1, -2, "minecraft:stone");
            for (int a = FROM; a <= TO; a++) {
                String part = a == FROM ? "start" : a == TO ? "end" : a == IN + 1 || a == OUT - 1 ? "pulley" : "middle";
                p.set(s * a, Works.LANE_V, Works.LANE_D, "create:belt[facing=" + (right ? "east" : "west") + ",slope=horizontal,casing=false,part=" + part + "]");
            }
            p.set(s * FROM, Works.LANE_V, Works.LANE_D + (right ? 1 : -1), "create:creative_motor[facing=" + (right ? "north" : "south") + "]");
            Works.portFrame(port(lab, i, IN), true);
            Works.portFrame(port(lab, i, OUT), false);
            Works.bringsIn(port(lab, i, IN), right);
            Works.takesOut(port(lab, i, OUT), right);
            p.set(s * FROM, Works.LANE_V + 2, Works.LANE_D, "create:chute[facing=down]").set(s * FROM, Works.LANE_V + 3, Works.LANE_D, "minecraft:barrel[facing=up]");
        }

        /** What stands in the lane's own box, the room's depot, and what has come off the lane's end. */
        static int count(CradleLab lab, int i, String item, String where) {
            var want = net.minecraft.resources.ResourceLocation.parse(item);
            if (where.equals("depot")) {
                var be = lab.level.getBlockEntity(spot(lab, i, IN, 1, 2));
                String held = be == null ? "" : be.saveWithoutMetadata(lab.level.registryAccess()).toString();
                var m = java.util.regex.Pattern.compile("count:(\\d+)[^{}]*id:\"" + item + "\"").matcher(held);
                int n = 0;
                while (m.find()) n += Integer.parseInt(m.group(1));
                return n;
            }
            BlockPos end = spot(lab, i, TO, Works.LANE_V, Works.LANE_D);
            return lab.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(end).inflate(5)).stream()
                    .filter(e -> BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).equals(want)).mapToInt(e -> e.getItem().getCount()).sum();
        }

        static void load(CradleLab lab, int i, String... items) {
            var box = (net.minecraft.world.Container) lab.level.getBlockEntity(spot(lab, i, FROM, Works.LANE_V + 3, Works.LANE_D));
            for (int k = 0; k < items.length; k++) box.setItem(k, Kit.item(items[k]));
        }

        void begin(CradleLab lab, int i) {
            load(lab, i, "minecraft:iron_ingot*8", "minecraft:gold_ingot*8");
            ((net.minecraft.world.Container) lab.level.getBlockEntity(spot(lab, i, OUT, 3, 1))).setItem(0, Kit.item("minecraft:copper_ingot*5"));
        }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) for (int i = 0; i < 4; i++) draw(lab, i);
            if (t == 10) for (int i = 0; i < 4; i++) {
                Direction side = SITE[i].rotate(WAY[i]);
                BlockPos tunnel = spot(lab, i, IN, Works.LANE_V + 1, Works.LANE_D);
                var be = lab.level.getBlockEntity(tunnel);
                if (be == null) return "FAIL no tunnel in set-up " + i + " but " + lab.level.getBlockState(tunnel);
                boolean m = filter(be, side, Kit.item("minecraft:iron_ingot"));
                if (!m) return "FAIL the filter can't be set in set-up " + i + ": " + lab.level.getBlockState(tunnel);
                begin(lab, i);
            }
            if (first == null) {
                first = judge(lab, t, 900);
                if (first == null || first.startsWith("FAIL")) return first;
                then = t;
                // Nobody empties the depot: six stacks of iron more, and then gold. The trunk is everybody's and must run on.
                for (int i = 0; i < 4; i++) load(lab, i, "minecraft:iron_ingot*64", "minecraft:iron_ingot*64", "minecraft:iron_ingot*64", "minecraft:iron_ingot*64", "minecraft:iron_ingot*64", "minecraft:iron_ingot*64", "minecraft:gold_ingot*9");
            }
            StringBuilder s = new StringBuilder();
            boolean all = true;
            for (int i = 0; i < 4; i++) {
                int gold = count(lab, i, "minecraft:gold_ingot", "end");
                all &= gold == 17;
                s.append(gold - 8).append(" of 9 gold past the full depot, ").append(count(lab, i, "minecraft:iron_ingot", "end")).append(" iron went on; ");
            }
            return all ? first + "; with a full depot: " + s : t - then < 1500 ? null : "FAIL a full depot stops the trunk: " + s;
        }

        String first;
        int then;

        boolean again() { return false; }

        String judge(CradleLab lab, int t, int until) {
            if (t < 20) return null;
            boolean all = true;
            for (int i = 0; i < 4; i++) {
                int iron = count(lab, i, "minecraft:iron_ingot", "depot"), lost = count(lab, i, "minecraft:iron_ingot", "end"), gold = count(lab, i, "minecraft:gold_ingot", "end"), copper = count(lab, i, "minecraft:copper_ingot", "end");
                state[i] = "room " + i + ": " + iron + " of 8 iron in, " + lost + " iron gone by, " + gold + " of 8 gold and " + copper + " of 5 copper at the end";
                // The second time round, what was still under way arrives as well.
                all &= again() ? iron >= 8 && gold >= 8 && copper == 5 : iron == 8 && lost == 0 && gold == 8 && copper == 5;
            }
            if (all) return "PASS after " + t / 20 + " s; " + state[0];
            if (t < until) return null;
            StringBuilder why = new StringBuilder("FAIL " + String.join("; ", state));
            for (int i = 0; i < 4; i++) {
                why.append("\n speeds ").append(i).append(": ");
                for (int[] c : new int[][]{{FROM, -2, -5}, {IN, -2, -5}, {IN - 1, -2, -4}, {IN - 1, -2, -3}, {IN, -2, -3}, {IN + 1, -2, -3}, {IN + 1, -2, -2}, {IN, -2, -2}, {IN, 1, 1}, {OUT, 1, 1}, {OUT, -2, -3}}) {
                    BlockPos p = spot(lab, i, c[0], c[1], c[2]);
                    var be = lab.level.getBlockEntity(p);
                    if (be != null && be.getClass().getSimpleName().equals("BeltBlockEntity")) try {
                        why.append(be.getClass().getMethod("getMovementFacing").invoke(be)).append(' ').append(be.saveWithoutMetadata(lab.level.registryAccess()).getCompound("Inventory")).append(' ');
                    } catch (ReflectiveOperationException e) { why.append(e); }
                    why.append(BuiltInRegistries.BLOCK.getKey(lab.level.getBlockState(p).getBlock()).getPath()).append(' ').append(be == null ? "-" : be.saveWithoutMetadata(lab.level.registryAccess()).getFloat("Speed")).append(", ");
                }
            }
            why.append(" tunnel ").append(lab.level.getBlockState(spot(lab, 0, IN, -1, -5))).append(" start barrel ").append(lab.level.getBlockEntity(spot(lab, 0, FROM, 1, -5)).saveWithoutMetadata(lab.level.registryAccess()));
            why.append(" loose ").append(lab.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(lab.at).inflate(60)).stream().map(e -> e.getItem() + "@" + e.blockPosition().subtract(lab.at).toShortString()).toList());
            return why.toString();
        }
    }

    /** The same ports after a restart, with the room's depot cleared and everything sent again. */
    static final class PortAgain extends Port {
        @Override boolean again() { return true; }

        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 20) for (int i = 0; i < 4; i++) {
                BlockPos d = spot(lab, i, IN, 1, 2);
                var s = lab.level.getBlockState(d);
                lab.level.setBlock(d, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                lab.level.setBlock(d, s, 3);
                lab.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(d).inflate(30)).forEach(net.minecraft.world.entity.Entity::discard);
                begin(lab, i);
            }
            return t < 40 ? null : judge(lab, t, 1000);
        }
    }

    /** K5: three kinds of switch worked by two players, and what a player has replaced left alone. */
    static class Switches implements CradleLab.Check {
        static final String[] ID = {"T1:line", "T1:bell", "T1:radio", "T1:gone"};
        static final CradleControls.How[] HOW = {CradleControls.How.FLIP, CradleControls.How.PRESS, CradleControls.How.ONCE, CradleControls.How.FLIP};
        final List<String> bad = new ArrayList<>();

        @Override public void start(CradleLab lab) { lab.hold(-8, -8, 24, 8); }

        static BlockPos lever(CradleLab lab, int i) { return lab.p(i * 4, 1, 1); }

        static net.minecraft.server.level.ServerPlayer player(CradleLab lab, String name) {
            var p = net.neoforged.neoforge.common.util.FakePlayerFactory.get(lab.level, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name));
            p.setPos(lab.at.getX() + 2, lab.at.getY(), lab.at.getZ() + 3);
            return p;
        }

        static void click(CradleLab lab, String who, int i) {
            BlockPos at = lever(lab, i);
            player(lab, who).gameMode.useItemOn(player(lab, who), lab.level, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(at.getCenter(), Direction.SOUTH, at, false));
        }

        void want(CradleLab lab, int i, boolean on, String when) {
            var s = lab.level.getBlockState(lever(lab, i));
            boolean lever = s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED) && s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED);
            boolean lamp = lab.level.getBlockState(lever(lab, i).above()).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT);
            boolean signal = lab.level.getBlockState(lever(lab, i).below(4)).is(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
            if (CradleControls.on(lab.level, ID[i]) != on || lever != on || lamp != on || signal != on) bad.add(ID[i] + " " + when + ": should be " + on + ", lever " + lever + ", lamp " + lamp + ", signal " + signal);
        }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) {
                Kit p = Kit.at(builder(lab, 40), 0, 0, 0, Direction.SOUTH);
                p.fill(-2, 0, -1, 16, 4, 0, "minecraft:white_concrete");
                for (int i = 0; i < 4; i++) {
                    Works.lever(p.to(i * 4, 0, 0), ID[i], new String[]{"LINE", "BELL", "RADIO", "GONE"}[i], i == 0, HOW[i]);
                    Works.signal(p.to(i * 4, -3, 1), ID[i], "minecraft:gray_concrete");
                }
            }
            if (t == 5) for (int i = 0; i < 4; i++) want(lab, i, false, "to begin with");
            if (t == 10) { click(lab, "Ada", 0); want(lab, 0, true, "when Ada turns it on"); want(lab, 2, false, "when another is turned"); }
            if (t == 12) { click(lab, "Ben", 0); want(lab, 0, false, "when Ben turns it off"); }
            if (t == 14) { click(lab, "Ada", 0); click(lab, "Ben", 1); click(lab, "Ben", 2); want(lab, 1, true, "when Ben rings"); }
            if (t == 16) { click(lab, "Ada", 2); want(lab, 2, true, "when it is clicked again"); }
            if (t == 20) {                                       // a player takes the lever away and puts a block of their own there
                lab.level.setBlock(lever(lab, 3), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 3);
                click(lab, "Ben", 3);
                if (CradleControls.on(lab.level, ID[3])) bad.add("a player's own block still works the switch");
                if (!lab.level.getBlockState(lever(lab, 3)).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS)) bad.add("a player's own block was changed");
            }
            if (t == 40) { want(lab, 1, false, "a second after ringing"); want(lab, 0, true, "left on"); want(lab, 2, true, "for good"); }
            return t < 45 ? null : bad.isEmpty() ? "PASS two players, three kinds of switch" : "FAIL " + bad;
        }
    }

    /** After a restart: as it was left, and still working. */
    static final class SwitchesAgain extends Switches {
        @Override
        public String tick(CradleLab lab, int t) {
            if (t == 30) {
                want(lab, 0, true, "after a restart");
                want(lab, 1, false, "after a restart");
                want(lab, 2, true, "after a restart");
                click(lab, "Ada", 0);
                want(lab, 0, false, "turned off after a restart");
            }
            return t < 35 ? null : bad.isEmpty() ? "PASS as they were left, and still working" : "FAIL " + bad;
        }
    }

    /** The clad drawer on all four walls: its front the right way, its cladding kept, and a locked one true to its kind when emptied. */
    static final class Drawers implements CradleLab.Check {
        @Override
        public void start(CradleLab lab) { lab.hold(-8, -8, 8, 8); }

        @Override
        public String tick(CradleLab lab, int t) {
            Direction[] out = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
            if (t == 5) {
                Builder b = Builder.live(lab.level, new net.minecraft.world.level.levelgen.structure.BoundingBox(lab.at.getX() - 8, lab.level.getMinBuildHeight(), lab.at.getZ() - 8, lab.at.getX() + 8, lab.level.getMaxBuildHeight() - 1, lab.at.getZ() + 8), lab.at.atY(0), net.minecraft.world.level.block.Rotation.NONE);
                for (int i = 0; i < 4; i++) Works.drawer(Kit.at(b, i * 2 - 3, lab.at.getY() + 2, 0, out[i]), new int[]{1, 2, 4, 1}[i], i != 3, "minecraft:flint*12", "minecraft:iron_nugget*1");
            }
            if (t < 20) return null;
            Set<String> bad = new TreeSet<>();
            for (int i = 0; i < 4; i++) {
                BlockPos r = new BlockPos(i * 2 - 3, 2, 0);
                String s = lab.level.getBlockState(lab.at.offset(r)).toString();
                if (!s.contains("subfacing=" + out[i].getName()) || !s.contains("facing=down")) bad.add(i + " stands wrong: " + s);
                String data = lab.level.getBlockEntity(lab.at.offset(r)).saveWithoutMetadata(lab.level.registryAccess()).toString();
                if (!data.contains("side:\"allclear:hull_plate_dark\"")) bad.add(i + " lost its cladding: " + data);
                var h = lab.items(r.getX(), r.getY(), r.getZ(), null);
                if (h.getStackInSlot(0).getCount() != 12) bad.add(i + " holds " + h.getStackInSlot(0));
                h.extractItem(0, 64, false);
                var left = h.insertItem(0, CradleLab.item("minecraft:dirt", 1), false);
                if ((i != 3) != (left.getCount() == 1)) bad.add(i + (i != 3 ? " is locked and took dirt: " + data : " is not locked and refused dirt"));
            }
            return verdict(bad, "four drawers");
        }
    }

    /** Sets a tunnel's filter on one side, as a player's click on it does. */
    static boolean filter(net.minecraft.world.level.block.entity.BlockEntity tunnel, Direction side, net.minecraft.world.item.ItemStack what) throws ReflectiveOperationException {
        var type = Class.forName("com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour").getField("TYPE");
        var get = java.util.Arrays.stream(tunnel.getClass().getMethods()).filter(m -> m.getName().equals("getBehaviour")).findFirst().orElseThrow();
        Object all = get.invoke(tunnel, type.get(null));
        return (boolean) all.getClass().getMethod("setFilter", Direction.class, net.minecraft.world.item.ItemStack.class).invoke(all, side, what);
    }

    /** K1, K2 and K4 part by part, each on its own bit of wall: for the kit's page, and to see that nothing hangs loose. */
    static final class KitParts implements CradleLab.Check {
        record Part(String name, int wide, int high, int deep, java.util.function.Consumer<Kit> draw) {}

        static final List<Part> PARTS = new ArrayList<>();

        static {
            Style[] st = {Style.WORKS, Style.HOT, Style.DEEP, Style.HOME, Style.CLEAN};
            for (Bay y : Bay.values()) PARTS.add(new Part("bay_" + y.name().toLowerCase(java.util.Locale.ROOT), 26, 6, 3, p -> {
                for (int i = 0; i < 3; i++) Shells.wall(p.to(i * 8, 0, 0), i == 2 ? 10 : 9, 6, st[(y.ordinal() + i * 2) % 5], y);
            }));
            for (Floor f : Floor.values()) PARTS.add(new Part("floor_" + f.name().toLowerCase(java.util.Locale.ROOT), 14, 3, 9, p ->
                    Shells.floor(p, 14, 9, f == Floor.DECK ? Style.HOME : f == Floor.TILES ? Style.HOT : f == Floor.STONE || f == Floor.RAILS ? Style.DEEP : Style.WORKS, f, (u, d) -> d >= 3 && d <= 5)));
            PARTS.add(new Part("light_all", 24, 5, 3, p -> {
                Lights.Lamp[] all = Lights.Lamp.values();
                for (int i = 0; i < all.length; i++) {
                    Kit q = p.to(1 + i * 2 + (i >= 8 ? 2 : 0), 0, 0);
                    switch (all[i]) {
                        case PENDANT -> { q.set(0, 4, 0, "minecraft:spruce_planks"); Lights.lamp(q.to(0, 3, 0), all[i], 1); }
                        case CEILING -> { q.set(0, 4, 0, "minecraft:spruce_planks"); Lights.lamp(q.to(0, 3, 0), all[i], 0); }
                        case DESK -> { q.set(0, 0, 0, "minecraft:spruce_slab[type=top]"); Lights.lamp(q.to(0, 1, 0), all[i], 0); }
                        case STAND -> Lights.lamp(q, all[i], 0);
                        default -> Lights.lamp(q.to(0, 2, 0), all[i], 0);
                    }
                }
            }));
            PARTS.add(new Part("sign_all", 24, 6, 3, p -> {
                Lights.sign(p.to(1, 2, 0), "THE SPINE/1");
                Lights.sign(p.to(3, 2, 0), "PRESS LINE/keep hands/out of it");
                Lights.note(p.to(5, 2, 0), "Whoever took/my spoon:/I know.");
                Lights.number(p.to(8, 1, -1), 12, "minecraft:orange_concrete");
                Lights.guide(p.to(15, 1, 0), 9);
                Lights.switched(p.to(16, 3, 0), "kit:off");
                Works.lever(p.to(19, 0, -1), "kit:stop", "STOP", true, CradleControls.How.FLIP);
                Works.lever(p.to(22, 0, -1), "kit:line", "LINE", false, CradleControls.How.FLIP);
            }));
            PARTS.add(new Part("work_port", 14, 6, 6, p -> {
                Works.portFrame(p.to(3, 0, 0), true);
                Works.portFrame(p.to(10, 0, 0), false);
                Works.bringsIn(p.to(3, 0, 0), true);
                Works.takesOut(p.to(10, 0, 0), true);
            }));
            PARTS.add(new Part("work_square", 14, 5, 6, p -> {
                Works.square(p.to(1, 0, 1), 5, 4, "MECHANICAL/PRESS");
                Works.hookups(p.to(3, 0, -1));
                Works.sample(p.to(9, 0, 0), "minecraft:iron_ingot", true);
                Works.sample(p.to(12, 0, 0), "create:iron_sheet", false);
            }));
            PARTS.add(new Part("work_floors", 22, 5, 7, p -> {
                Works.glassFloor(p, 9, 6);
                Works.railing(p.to(0, 0, 6), 9);
                Works.drain(p.to(11, 0, 3));
                Works.steps(p.to(15, 0, 0), 4, 4, Style.WORKS);
            }));
            PARTS.add(new Part("work_catwalk", 14, 6, 4, p -> Works.catwalk(p.to(0, 3, 0), 14, 3)));
            PARTS.add(new Part("door_all", 24, 9, 3, p -> {
                Shells.door(p.to(2, 0, 0), 4, 4, 9, Style.WORKS, "minecraft:orange_concrete", "FIRST LOOP");
                Shells.door(p.to(10, 0, 0), 3, 3, 9, Style.HOT, "minecraft:yellow_concrete", "ISOTOPES");
                Shells.door(p.to(17, 0, 0), 5, 5, 9, Style.HOME, "minecraft:orange_terracotta", "THE MESS");
            }));
        }

        static Kit at(Builder b, int i) { return Kit.at(b, (i % 5) * 34 - 80, 0, (i / 5) * 22 - 70, Direction.SOUTH); }

        @Override public void start(CradleLab lab) { lab.hold(-90, -84, 96, 84); }

        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            Builder b = builder(lab, 110);
            if (t == 1) for (int i = 0; i < PARTS.size(); i++) {
                Part s = PARTS.get(i);
                at(b, i).fill(-1, -4, -6, s.wide, -1, s.deep, "minecraft:light_gray_concrete").fill(-1, 0, -6, s.wide, s.high, -1, "minecraft:white_concrete");
                s.draw.accept(at(b, i));
            }
            if (t < 60) return null;
            Set<String> bad = new TreeSet<>();
            for (int i = 0; i < PARTS.size(); i++) {
                Part s = PARTS.get(i);
                for (int u = 0; u < s.wide; u++) for (int v = 0; v < s.high; v++) for (int d = 0; d <= s.deep; d++) {
                    BlockPos c = at(b, i).spot(u, v, d), q = lab.p(c.getX(), c.getY(), c.getZ());
                    var state = lab.level.getBlockState(q);
                    if (state.isAir()) continue;
                    String loose = loose(lab.level, q);
                    if (loose != null) bad.add(s.name + " touches nothing at " + u + " " + v + " " + d + ": " + loose);
                    else if (!state.canSurvive(lab.level, q)) bad.add(s.name + " will fall off at " + u + " " + v + " " + d + ": " + state);
                }
                BlockPos a = at(b, i).spot(0, 0, 0), z = at(b, i).spot(s.wide - 1, s.high - 1, s.deep);
                CradleViews.draw(lab.level, "part_" + s.name, lab.p(a.getX(), a.getY(), a.getZ()), lab.p(z.getX(), z.getY(), z.getZ()), PICTURES);
            }
            for (String s : bad) CradleLab.say("NOTE " + s);
            return verdict(bad.isEmpty() ? bad : new TreeSet<>(Set.of(bad.size() + " faults")), PARTS.size() + " parts");
        }
    }

    /** The blackboards as their own block holds them after loading: one read back in letters, and any that came out blank. */
    static Set<String> boards(CradleLab lab) {
        Set<String> bad = new TreeSet<>(), seen = new TreeSet<>();
        int n = 0;
        for (int cx = -12; cx <= 12; cx++) for (int cz = -12; cz <= 12; cz++) {
            BlockPos at = lab.p(cx * 16, 0, cz * 16);
            if (!lab.level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
            for (var e : lab.level.getChunk(at.getX() >> 4, at.getZ() >> 4).getBlockEntities().entrySet()) {
                if (!BuiltInRegistries.BLOCK.getKey(e.getValue().getBlockState().getBlock()).toString().equals("supplementaries:blackboard")) continue;
                n++;
                byte[] dots = e.getValue().saveWithoutMetadata(lab.level.registryAccess()).getByteArray("values");    // a column after the other
                StringBuilder s = new StringBuilder();
                for (int y = 0; y < 16 && dots.length >= 256; y++) {
                    for (int x = 0; x < 16; x++) s.append(dots[x * 16 + y] == 0 ? '.' : dots[x * 16 + y] == 1 ? '#' : 'o');
                    s.append('/');
                }
                if (s.indexOf("#") < 0 && s.indexOf("o") < 0) bad.add("a blank blackboard at " + e.getKey().toShortString() + ", " + dots.length + " dots");
                else if (seen.add(s.toString()) && seen.size() <= 2) for (String row : s.toString().split("/")) CradleLab.say("NOTE board " + row);
            }
        }
        CradleLab.say("NOTE " + n + " blackboards, " + seen.size() + " drawings");
        if (n == 0) bad.add("no blackboards found");
        return bad;
    }

    /** A block whose shape reaches none of its neighbours hangs in the air, most often because it faces the wrong way. */
    static String loose(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        var state = level.getBlockState(at);
        var shape = state.getShape(level, at);
        if (shape.isEmpty() || state.is(net.minecraft.world.level.block.Blocks.LANTERN) || state.getBlock().getClass().getSimpleName().equals("BeltBlock")) return null;   // a hung lantern draws its own chain
        var b = shape.bounds();
        for (Direction side : Direction.values()) {
            double gap = side.getAxisDirection().getStep() > 0 ? 1 - b.max(side.getAxis()) : b.min(side.getAxis());
            var next = level.getBlockState(at.relative(side));
            if (gap > 0.07 || next.isAir()) continue;
            var other = next.getShape(level, at.relative(side));
            if (other.isEmpty()) continue;
            var o = other.bounds();
            double away = side.getAxisDirection().getStep() > 0 ? o.min(side.getAxis()) : 1 - o.max(side.getAxis());
            if (away <= 0.07) return null;
        }
        return state + " " + b;
    }

    static String verdict(Set<String> bad, String what) {
        if (!Kit.MISSING.isEmpty()) bad.add("missing " + Kit.MISSING);
        if (!Kit.WRONG.isEmpty()) bad.add("wrong " + Kit.WRONG);
        return bad.isEmpty() ? "PASS " + what : "FAIL " + bad;
    }
}
