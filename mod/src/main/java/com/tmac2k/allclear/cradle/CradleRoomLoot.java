package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;

/** {@code loot}: every supply case in every room opens on something, and how the other stores stand. */
final class CradleRoomLoot implements CradleLab.Check {
    static void add(Map<String, Supplier<CradleLab.Check>> to) { to.put("loot", CradleRoomLoot::new); }

    private java.util.Iterator<String> rooms;
    private BoundingBox old = new BoundingBox(0, 0, 0, 0, 0, 0);
    private int cases, bare;
    private final StringBuilder out = new StringBuilder();

    @Override
    public void start(CradleLab lab) {
        CradleControls.turn(lab.level, "P1:crane", false, net.minecraft.core.BlockPos.ZERO, null);
        rooms = CradlePlan.CARDS.keySet().stream().filter(r -> !r.equals("C4")).iterator();
    }

    @Override
    public String tick(CradleLab lab, int t) {
        if (!rooms.hasNext()) return (bare == 0 && cases > 20 ? "PASS " : "FAIL ") + cases + " cases, " + bare + " empty;  other stores with nothing in them:" + out;
        String id = rooms.next();
        var c = CradlePlan.CARDS.get(id).box();
        var origin = lab.at.offset(-c.x0(), 0, -c.z0()).atY(0);
        var box = BoundingBox.fromCorners(origin.offset(c.x0() - 1, c.y0() - 2, c.z0() - 1), origin.offset(c.x1() + 1, c.y1() + 2, c.z1() + 1));
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) lab.level.getChunk(x, z);
        // Every room on the same ground: nothing of the last one may be taken for this one's.
        for (var p : net.minecraft.core.BlockPos.betweenClosed(old.minX(), old.minY(), old.minZ(), old.maxX(), old.maxY(), old.maxZ())) {
            net.minecraft.world.Clearable.tryClear(lab.level.getBlockEntity(p));
            lab.level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
        }
        old = box;
        CradleRooms.room(Builder.live(lab.level, box, origin, Rotation.NONE), id);
        var empty = new TreeMap<String, Integer>();
        for (var p : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var be = lab.level.getBlockEntity(p);
            if (be == null) continue;
            boolean mine = be instanceof com.tmac2k.allclear.block.LabCaseBlock.Case;
            if (mine) cases++;
            var h = lab.level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (!(be instanceof net.minecraft.world.Container) && h == null) continue;
            boolean any = be instanceof net.minecraft.world.Container k && !k.isEmpty();
            if (h != null) for (int i = 0; i < h.getSlots() && !any; i++) any = !h.getStackInSlot(i).isEmpty();
            if (any) continue;
            if (mine) bare++;
            empty.merge(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath(), 1, Integer::sum);
        }
        out.append(' ').append(id).append(empty);
        return null;
    }
}
