package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.AllClear;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Keeps the lab's shafts turning as Create's own sums would not.
 *
 * <p>Create saves with each block what its whole line used. Saved while a line is being switched off, or chunk by chunk at
 * different times, that is too much, and what no block answers for is counted on top for ever: the line stands still,
 * "overstressed". And a water wheel whose chunk is not loaded gives nothing, so that the hall would stop for a player at
 * its far end.
 */
public final class CradleDrive {
    private CradleDrive() {}

    private static final int EVERY = 40, NEAR = 64;
    private static final TicketType<ChunkPos> DAM = TicketType.create("allclear_cradle_dam", Comparator.comparingLong(ChunkPos::toLong), 5 * EVERY);
    private static boolean broken;

    public static void register(IEventBus bus) {
        if (!ModList.get().isLoaded("create")) return;
        bus.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % EVERY != 0) return;
            var d = CradleSite.Data.get(e.getServer());
            if (d.origin == null) return;
            var level = e.getServer().overworld();
            var near = lab(d).inflatedBy(NEAR);
            if (level.players().stream().anyMatch(p -> near.isInside(p.blockPosition()))) keep(level, d);
        });
    }

    private static BoundingBox box(CradleSite.Data d, int x0, int z0, int x1, int z1) {
        return BoundingBox.fromCorners(d.origin.offset(new BlockPos(x0, -70, z0).rotate(d.rotation)), d.origin.offset(new BlockPos(x1, 200, z1).rotate(d.rotation)));
    }

    private static BoundingBox lab(CradleSite.Data d) { return box(d, CradlePlan.X0, CradlePlan.Z0, CradlePlan.X1, CradlePlan.Z1); }

    /** The chunks of the dam's twelve wheels and the gears that bring their turning down to the hall. */
    static List<ChunkPos> dam(CradleSite.Data d) {
        var b = box(d, -3, 120, 28, 147);
        return ChunkPos.rangeClosed(new ChunkPos(b.minX() >> 4, b.minZ() >> 4), new ChunkPos(b.maxX() >> 4, b.maxZ() >> 4)).toList();
    }

    static void keep(ServerLevel level, CradleSite.Data d) {
        for (ChunkPos c : dam(d)) level.getChunkSource().addRegionTicket(DAM, c, 2, c);
        mend(level, lab(d));
    }

    /** Takes away what Create counts for machines that are not there. One that is only out of reach asks again when it loads. */
    static int mend(ServerLevel level, BoundingBox in) {
        if (broken) return 0;
        int mended = 0;
        try {
            Field all = Class.forName("com.simibubi.create.content.kinetics.TorquePropagator").getDeclaredField("networks");
            all.setAccessible(true);
            var here = (Map<?, ?>) ((Map<?, ?>) all.get(null)).get(level);
            if (here == null || here.isEmpty()) return 0;
            Class<?> type = Class.forName("com.simibubi.create.content.kinetics.KineticNetwork");
            Class<?> part = Class.forName("com.simibubi.create.content.kinetics.base.KineticBlockEntity");
            Field extra = type.getDeclaredField("unloadedStress"), members = type.getField("members"), sources = type.getField("sources"), gone = type.getDeclaredField("unloadedCapacity"), used = type.getDeclaredField("currentStress"), has = type.getDeclaredField("currentCapacity"),
                    saysUsed = part.getDeclaredField("stress"), saysHas = part.getDeclaredField("capacity");
            for (Field f : List.of(extra, gone, used, has, saysUsed, saysHas)) f.setAccessible(true);
            Method sum = type.getMethod("updateNetwork"), tell = type.getMethod("sync"), gives = type.getMethod("getActualCapacityOf", part);
            for (Object net : List.copyOf(here.values())) {
                var of = ((Map<?, ?>) members.get(net)).keySet();
                if (of.isEmpty() || !in.isInside(((BlockEntity) of.iterator().next()).getBlockPos())) continue;
                // A wheel that comes back is not counted again until something else changes, either.
                float wheels = gone.getFloat(net);
                for (Object be : ((Map<?, ?>) sources.get(net)).keySet()) wheels += (float) gives.invoke(net, be);
                boolean wrong = extra.getFloat(net) > 0 || wheels > has.getFloat(net) + 1;
                if (wrong) {
                    extra.setFloat(net, 0);
                    sum.invoke(net);
                }
                // A part that loads later goes by what it was saved with until the sum next changes: it is told now.
                float u = used.getFloat(net), h = has.getFloat(net);
                boolean late = false;
                for (Object be : of) if (saysUsed.getFloat(be) != u || saysHas.getFloat(be) != h) { late = true; break; }
                if (late) tell.invoke(net);
                if (wrong || late) mended++;
            }
        } catch (ReflectiveOperationException | ClassCastException e) {
            broken = true;
            AllClear.LOGGER.warn("CRADLE-01: Create's lines can't be put right", e);
        }
        return mended;
    }
}
