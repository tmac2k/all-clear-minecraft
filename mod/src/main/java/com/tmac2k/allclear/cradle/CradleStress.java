package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradleLab.Check;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;

/** Which of Create's lines in the lab are asked for more force than they have. */
final class CradleStress {
    private CradleStress() {}

    /** One line of shafts: what it has, what it is asked for, and by what. */
    private static final class Net {
        final Map<String, Integer> said = new TreeMap<>(), blocks = new TreeMap<>();
        final Map<String, Float> gives = new TreeMap<>(), takes = new TreeMap<>();
        BlockPos at = BlockPos.ZERO;
        boolean over;
        float least = Float.MAX_VALUE;

        @Override
        public String toString() { return "at " + at.toShortString() + " says used/has x blocks " + said + "; gives " + gives + "; takes " + takes; }
    }

    private static void add(Map<Long, Net> nets, CompoundTag be, BlockPos at) {
        if (!be.contains("Network")) return;
        var t = be.getCompound("Network");
        var n = nets.computeIfAbsent(t.getLong("Id"), k -> new Net());
        float speed = Math.abs(be.getFloat("Speed")), cap = t.getFloat("Capacity"), used = t.getFloat("Stress");
        String id = be.getString("id").replace("create:", "");
        n.at = at;
        n.over |= used > cap;
        n.least = Math.min(n.least, cap);
        n.said.merge(used + "/" + cap, 1, Integer::sum);
        if (t.getFloat("AddedCapacity") > 0) { n.gives.merge(id, t.getFloat("AddedCapacity") * speed, Float::sum); }
        if (t.getFloat("AddedStress") > 0) { n.takes.merge(id, t.getFloat("AddedStress") * speed, Float::sum); }
    }

    private static List<ChunkPos> chunks(CradleSite.Data d) {
        BlockPos a = d.origin.offset(new BlockPos(CradlePlan.X0 - 20, 0, CradlePlan.Z0 - 4).rotate(d.rotation)), b = d.origin.offset(new BlockPos(CradlePlan.X1 + 4, 0, CradlePlan.Z1 + 4).rotate(d.rotation));
        return ChunkPos.rangeClosed(new ChunkPos(a), new ChunkPos(b)).toList();
    }

    /** Only the lines that stand still for want of force, or count less than their wheels give; empty if none does. */
    static String tell(Map<Long, Net> nets, boolean over) { return String.join("; ", nets.values().stream().filter(n -> n.over || n.least + 1 < n.gives.values().stream().reduce(0f, Float::sum)).map(Net::toString).toList()); }

    private static String tell(Map<Long, Net> nets) {
        var bad = new ArrayList<String>();
        for (var n : nets.values()) if (n.over || n.takes.values().stream().anyMatch(f -> f > 500)) bad.add((n.over ? "OVER " : "") + n);
        return nets.size() + " lines: " + String.join("\n    ", bad);
    }

    /** An old save as it lies on the disk, before anything of it is loaded; then the same once all of it is. */
    static final class Saved implements Check {
        private final boolean keeps;
        private CradleSite.Data d;
        private long was;
        private int since;
        private String over = "";

        /** {@code keeps}: with what holds the dam for a player; without, it shows what that is for. */
        Saved(boolean keeps) { this.keeps = keeps; }

        @Override
        public void start(CradleLab lab) { d = CradleSite.Data.get(lab.level.getServer()); }

        @Nullable
        @Override
        public String tick(CradleLab lab, int t) throws Exception {
            if (t == 1) {
                var nets = new TreeMap<Long, Net>();
                for (ChunkPos c : chunks(d)) {
                    var tag = lab.level.getChunkSource().chunkMap.read(c).get();
                    if (tag.isEmpty()) continue;
                    for (Tag x : tag.get().getList("block_entities", Tag.TAG_COMPOUND)) {
                        var be = (CompoundTag) x;
                        add(nets, be, new BlockPos(be.getInt("x"), be.getInt("y"), be.getInt("z")).subtract(d.origin));
                    }
                }
                CradleLab.say("NOTE on disk, " + tell(nets));
                CradleLab.say("NOTE switches on: " + CradleControls.allOn(lab.level, ""));
                for (ChunkPos c : chunks(d)) lab.level.setChunkForced(c.x, c.z, true);
            }
            // The server runs faster than it can read the disk.
            if (since == 0) {
                if (t > 1 && chunks(d).stream().allMatch(c -> lab.level.isPositionEntityTicking(c.getWorldPosition()))) since = t;
                return t > 100_000 ? "FAIL the lab does not load" : null;
            }
            t -= since;
            if (t == 300) {
                var nets = live(lab, d);
                was = nets.values().stream().filter(n -> n.over).count();
                CradleLab.say("NOTE loaded, " + tell(nets));
            }
            if (t >= 300 && t < 400 && t % 40 == 20) CradleDrive.keep(lab.level, d);
            if (t == 400) {
                over = tell(live(lab, d), true);
                CradleLab.say("NOTE put right, " + tell(live(lab, d)));
                // Now as a player at the hall's far end has it, in a world that starts somewhere else.
                lab.level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_SPAWN_CHUNK_RADIUS).set(0, lab.level.getServer());
                for (ChunkPos c : chunks(d)) lab.level.setChunkForced(c.x, c.z, false);
                for (ChunkPos c : far()) lab.level.setChunkForced(c.x, c.z, true);
            }
            if (t == 699 || t == 799 || t == 999) CradleLab.say("NOTE at " + t + ", dam in reach " + dams(lab) + ": " + tell(live(lab, d)));
            // Create only adds up anew when something changes.
            if (t == 700 || t == 800) CradleControls.turn(lab.level, "W5:line", t == 800, d.origin, null);
            if (t > 400 && t < 1000 && t % 40 == 0 && keeps) CradleDrive.keep(lab.level, d);
            if (t != 1000) return null;
            var nets = live(lab, d);
            long there = chunks(d).stream().filter(c -> lab.level.getChunkSource().getChunkNow(c.x, c.z) != null).count();
            String end = tell(nets, true);
            CradleLab.say("NOTE far end only, " + there + " chunks loaded, " + tell(nets));
            for (ChunkPos c : far()) lab.level.setChunkForced(c.x, c.z, false);
            String s = was + " lines overstressed as saved; after: " + (over.isEmpty() ? "none" : over) + "; from the far end: " + (end.isEmpty() ? "none" : end);
            return (!keeps ? "NOTE without the dam held: " : over.isEmpty() && end.isEmpty() ? "PASS " : "FAIL ") + s;
        }

        private long dams(CradleLab lab) { return CradleDrive.dam(d).stream().filter(c -> lab.level.getChunkSource().getChunkNow(c.x, c.z) != null).count(); }

        private List<ChunkPos> far() {
            return ChunkPos.rangeClosed(new ChunkPos(d.origin.offset(new BlockPos(106, 0, 84).rotate(d.rotation))), new ChunkPos(d.origin.offset(new BlockPos(150, 0, 148).rotate(d.rotation)))).toList();
        }
    }

    static Map<Long, Net> live(CradleLab lab, CradleSite.Data d) {
        var nets = new TreeMap<Long, Net>();
        for (ChunkPos c : chunks(d)) {
            var chunk = lab.level.getChunkSource().getChunkNow(c.x, c.z);
            if (chunk == null) continue;
            for (var be : List.copyOf(chunk.getBlockEntities().values())) {
                if (!BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).getNamespace().startsWith("create")) continue;
                var tag = be.saveWithoutMetadata(lab.level.registryAccess());
                tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).toString());
                add(nets, tag, be.getBlockPos().subtract(d.origin));
            }
        }
        return nets;
    }
}
