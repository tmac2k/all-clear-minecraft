package com.tmac2k.allclear.worldgen;

import com.tmac2k.allclear.AllClear;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Functional Storage's drawers, which keep two directions. One standing on a floor has {@code facing=down} and its
 * front in {@code subfacing}; only one on its back or its face uses {@code facing} for anything else. With both
 * sideways there is no model, and the drawer can't be seen at all. Up to 0.3.3 our stations were drawn with drawers
 * like that, so worlds that have them are put right here as their chunks load. Only the directions change: the block
 * and what it holds stay.
 */
public final class Drawers {
    private Drawers() {}

    /** Drawers found with no model, until the end of the tick: a chunk that is still loading is not written to. */
    private static final Map<ServerLevel, LongArrayList> BROKEN = new WeakHashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener((ChunkEvent.Load e) -> {
            if (e.getLevel() instanceof ServerLevel level && e.getChunk() instanceof LevelChunk chunk) look(level, chunk);
        });
        bus.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) repair(level);
        });
        bus.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel level) synchronized (BROKEN) { BROKEN.remove(level); }
        });
    }

    @SuppressWarnings("unchecked")
    private static Property<Direction> direction(BlockState s, String name) {
        Property<?> p = s.getBlock().getStateDefinition().getProperty(name);
        return p != null && p.getValueClass() == Direction.class ? (Property<Direction>) p : null;
    }

    /** One of the mod's drawers. Its controllers only have the one direction, and need none of this. */
    public static boolean is(BlockState s) {
        return direction(s, "subfacing") != null && direction(s, "facing") != null
                && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("functionalstorage");
    }

    /** A drawer standing on the floor with its front to {@code face}. */
    public static BlockState turned(BlockState s, Direction face) {
        return s.setValue(direction(s, "facing"), Direction.DOWN).setValue(direction(s, "subfacing"), face);
    }

    /** A drawer turned with its building. The mod's own rotate leaves the front where it was. */
    static BlockState rotated(BlockState s, Rotation rotation) {
        Property<Direction> facing = direction(s, "facing"), front = direction(s, "subfacing");
        return s.setValue(facing, rotation.rotate(s.getValue(facing))).setValue(front, rotation.rotate(s.getValue(front)));
    }

    /** The drawer as it was meant to stand, if it is one that can't be seen; otherwise the state as it is. */
    public static BlockState repaired(BlockState s) {
        if (!is(s)) return s;
        Direction facing = s.getValue(direction(s, "facing")), front = s.getValue(direction(s, "subfacing"));
        // Our stations wrote the way it should face into "facing" and left "subfacing" alone.
        return facing.getAxis().isHorizontal() && front.getAxis().isHorizontal() ? turned(s, facing) : s;
    }

    private static void look(ServerLevel level, LevelChunk chunk) {
        for (BlockPos p : chunk.getBlockEntitiesPos()) {
            BlockState s = chunk.getBlockState(p);
            if (repaired(s) != s) synchronized (BROKEN) { BROKEN.computeIfAbsent(level, k -> new LongArrayList()).add(p.asLong()); }
        }
    }

    private static void repair(ServerLevel level) {
        LongArrayList found;
        synchronized (BROKEN) {
            if (BROKEN.isEmpty() || (found = BROKEN.remove(level)) == null) return;
        }
        int n = 0;
        for (long at : found) {
            BlockPos p = BlockPos.of(at);
            // Gone again already: it is found the next time it loads.
            if (level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) continue;
            BlockState s = level.getBlockState(p), right = repaired(s);
            if (right != s && level.setBlock(p, right, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) n++;
        }
        if (n > 0) AllClear.LOGGER.info("Turned {} drawers that could not be seen", n);
    }
}
