package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.CradlePlan.Box;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * What a finished room says about itself besides its blocks, in lab coordinates: a room's file has one as {@code SPEC}.
 * The site puts in its {@link #whole} parts and hears its {@link #then switches}; the room check reads the rest.
 */
public final class CradleSpec {
    /** Open floor with a reason. */
    public record Clear(Box box, String why) {}

    /** Somewhere a player must be able to stand. The door, the ports and the lift are known already. */
    public record Target(String name, BlockPos at) {}

    /** Something that must be put in whole or not at all: a belt drawn a chunk at a time breaks itself. */
    public record Whole(String id, Box area, Consumer<Builder> draw) {}

    /** A picture from eye height, standing at {@code from} (the floor's block of air) and looking at {@code to}. */
    public record View(String name, BlockPos from, BlockPos to) {}

    /** The room's production: the lever that starts it, what goes in where, and what must come out where. */
    public record Line(BlockPos lever, Map<BlockPos, String> feeds, Map<BlockPos, String> makes) {}

    public BlockPos hero;
    public final List<Clear> clear = new ArrayList<>();
    public final List<Target> targets = new ArrayList<>();
    public final Set<String> allowed = new LinkedHashSet<>();
    public final List<Whole> whole = new ArrayList<>();
    public final List<View> views = new ArrayList<>();
    public final Map<String, CradleControls.Then> then = new LinkedHashMap<>();
    @Nullable public Line line;

    /** The one thing seen from the door. */
    public CradleSpec hero(int x, int y, int z) { hero = new BlockPos(x, y, z); return this; }

    public CradleSpec clear(int x0, int y0, int z0, int x1, int y1, int z1, String why) { clear.add(new Clear(new Box(x0, y0, z0, x1, y1, z1), why)); return this; }

    public CradleSpec target(String name, int x, int y, int z) { targets.add(new Target(name, new BlockPos(x, y, z))); return this; }

    /** Blocks that may be more than their share: declared racks, pots, belts and drawers. */
    public CradleSpec allow(String... ids) { allowed.addAll(List.of(ids)); return this; }

    /** {@code area}: every block it touches, so that all its chunks are there. The id is saved with the world: never change it. */
    public CradleSpec whole(String id, Box area, Consumer<Builder> draw) { whole.add(new Whole(id, area, draw)); return this; }

    public CradleSpec view(String name, int x, int y, int z, int tx, int ty, int tz) { views.add(new View(name, new BlockPos(x, y, z), new BlockPos(tx, ty, tz))); return this; }

    /** What happens besides the lamps when one of the room's switches turns. */
    public CradleSpec then(String id, CradleControls.Then what) { then.put(id, what); return this; }

    public CradleSpec line(BlockPos lever, Map<BlockPos, String> feeds, Map<BlockPos, String> makes) { line = new Line(lever, feeds, makes); return this; }
}
