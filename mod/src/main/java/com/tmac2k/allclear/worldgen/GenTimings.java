package com.tmac2k.allclear.worldgen;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * How long All Clear's own world generation takes (fixes plan 4.1): calls and total time per set-piece design
 * (one call per chunk a piece touches), plus one-off steps such as the anchor search and the spawn setup.
 * Cheap enough to leave on. {@code /allclear timings} prints it; {@code /allclear timings reset} starts over.
 */
public final class GenTimings {
    private GenTimings() {}

    private record Tally(LongAdder calls, LongAdder nanos) {}

    private static final Map<String, Tally> TALLIES = new ConcurrentHashMap<>();

    /** Chunks generated for the first time since the last reset, and when the 250th, 500th and 800th came. */
    private static final LongAdder NEW_CHUNKS = new LongAdder();
    private static volatile long since = System.nanoTime();
    private static final int[] MARKS = {250, 500, 800};
    private static final long[] MARK_AT = new long[MARKS.length];

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load e) -> {
            if (!e.isNewChunk() || e.getLevel().isClientSide()) return;
            NEW_CHUNKS.increment();
            long n = NEW_CHUNKS.sum();
            for (int i = 0; i < MARKS.length; i++) if (n == MARKS[i]) MARK_AT[i] = System.nanoTime();
        });
    }

    /** "N new chunks in T s (R a second); 250 at a s, 500 at b s, 800 at c s" since the last reset. */
    public static String chunkLine() {
        double s = (System.nanoTime() - since) / 1e9;
        long n = NEW_CHUNKS.sum();
        StringBuilder b = new StringBuilder(String.format(java.util.Locale.ROOT, "new chunks: %d in %.0f s (%.1f a second)", n, s, n / Math.max(1e-9, s)));
        for (int i = 0; i < MARKS.length; i++)
            if (MARK_AT[i] != 0) b.append(String.format(java.util.Locale.ROOT, "%s%d at %.1f s", i == 0 ? "; " : ", ", MARKS[i], (MARK_AT[i] - since) / 1e9));
        return b.toString();
    }

    public static void record(String what, long nanos) {
        Tally t = TALLIES.computeIfAbsent(what, k -> new Tally(new LongAdder(), new LongAdder()));
        t.calls.increment();
        t.nanos.add(nanos);
    }

    public static void reset() {
        TALLIES.clear();
        NEW_CHUNKS.reset();
        java.util.Arrays.fill(MARK_AT, 0);
        since = System.nanoTime();
    }

    /** One line per entry, slowest first: name, calls, total ms, ms per call. */
    public static java.util.List<String> report() {
        return TALLIES.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().nanos.sum(), a.getValue().nanos.sum()))
                .map(e -> {
                    long calls = e.getValue().calls.sum();
                    double ms = e.getValue().nanos.sum() / 1e6;
                    return String.format(java.util.Locale.ROOT, "%s: %d calls, %.1f ms (%.2f ms each)", e.getKey(), calls, ms, ms / Math.max(1, calls));
                })
                .toList();
    }
}
