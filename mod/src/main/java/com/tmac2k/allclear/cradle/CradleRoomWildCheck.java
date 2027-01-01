package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.test.CradleViews;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import com.tmac2k.allclear.cradle.rooms.Wild;

/** {@code wild}: the whole terrace on a stand-in for the land, overgrown, and pictures of it. What must stay open is looked at too. */
final class CradleRoomWildCheck implements CradleLab.Check {
    static void add(Map<String, Supplier<CradleLab.Check>> to) { to.put("wild", CradleRoomWildCheck::new); }

    private static final int X0 = -36, X1 = 152, Z0 = 44, Z1 = 180;
    private final List<ChunkAt> todo = new ArrayList<>();
    private CradleLab lab;
    private BlockPos o;
    private int drawnAt = -1;

    private record ChunkAt(int x, int z) {}

    @Override
    public void start(CradleLab lab) {
        this.lab = lab;
        o = lab.at.atY(0);
        lab.hold(X0, Z0, X1, Z1);
        for (int cx = o.getX() + X0 >> 4; cx <= o.getX() + X1 >> 4; cx++) for (int cz = o.getZ() + Z0 >> 4; cz <= o.getZ() + Z1 >> 4; cz++) todo.add(new ChunkAt(cx, cz));
    }

    @Override
    public String tick(CradleLab lab, int t) throws Exception {
        long until = System.nanoTime() + 400_000_000L;
        while (!todo.isEmpty() && System.nanoTime() < until) {
            ChunkAt a = todo.remove(todo.size() - 1);
            Builder b = Builder.live(lab.level, new BoundingBox(a.x << 4, lab.level.getMinBuildHeight(), a.z << 4, (a.x << 4) + 15, lab.level.getMaxBuildHeight() - 1, (a.z << 4) + 15), o, Rotation.NONE);
            for (int x = X0; x <= X1; x++) for (int z = Z0; z <= Z1; z++) {
                if (!b.columnInChunk(x, z)) continue;
                double out = Math.max(0, Math.max(-6 - x, Math.max(72 - z, z - 150)));
                int y = 99 + (int) Math.round(out / 28 * 4 * Math.sin(x * 0.09 + z * 0.05));
                b.fill(x, 88, z, x, y - 1, z, Blocks.DIRT.defaultBlockState());
                b.set(x, y, z, Blocks.GRASS_BLOCK.defaultBlockState());
            }
            for (var c : CradlePlan.CARDS.values()) if (c.id().startsWith("T") && !c.id().equals("T11")) CradleRooms.room(b, c.id());
            Wild.grow(b);
        }
        if (!todo.isEmpty()) return null;
        if (drawnAt < 0) for (var w : CradleRooms.SPECS.get("T4").whole) w.draw().accept(Builder.live(lab.level, new BoundingBox(o.getX() + X0, lab.level.getMinBuildHeight(), o.getZ() + Z0, o.getX() + X1, lab.level.getMaxBuildHeight() - 1, o.getZ() + Z1), o, Rotation.NONE));
        if (drawnAt < 0) drawnAt = t;
        if (t < drawnAt + 40) return null;
        var dir = java.nio.file.Path.of("views");
        BlockPos lo = o.offset(X0, 90, Z0), hi = o.offset(X1, 132, Z1);
        CradleViews.eyes(lab.level, "wild", lo, hi, List.of(eye("air-west", -40, 130, 150, 50, 98, 105), eye("air-north", 20, 128, 40, 75, 98, 100), eye("air-east", 150, 130, 50, 90, 98, 100), eye("air-south", 100, 128, 185, 60, 98, 110),
                eye("arrive", -30, 103, 116, 10, 104, 114), eye("board", -24, 103, 111, -8, 104, 105), eye("road", 8, 101, 116, 60, 104, 112), eye("yard", 54, 101, 114, 30, 104, 94),
                eye("pylon", 28, 101, 86, 45, 106, 77), eye("hut", 9, 100, 87, 8, 102, 78), eye("pond", 133, 102, 87, 128, 100, 76), eye("south", 44, 102, 152, 90, 103, 146),
                eye("garden", 92, 103, 108, 108, 103, 92), eye("quarters", 40, 101, 112, 40, 105, 126), eye("fence", 66, 102, 60, 35, 103, 76), eye("green", 66, 101, 113, 62, 106, 125)), dir, 21, 0x9DB6C8);
        return "NOTE drawn";
    }

    private CradleViews.Eye eye(String n, int x, int y, int z, int tx, int ty, int tz) { return new CradleViews.Eye(n, o.offset(x, y, z), o.offset(tx, ty, tz)); }
}
