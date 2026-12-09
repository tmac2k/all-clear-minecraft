package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * E S1 shared plumbing: the story's moments, emitted once, heard by every recorder (the black box today; the flight
 * log and player record later). In-process, no I/O here, and it never throws: each listener is wrapped and logs once.
 */
public final class StoryRecord {
    private StoryRecord() {}

    public interface Listener {
        void on(MinecraftServer server, String type, @Nullable ServerPlayer player, Map<String, Object> fields);
    }

    private static final List<Listener> LISTENERS = new ArrayList<>();
    private static final java.util.Set<Listener> FAILED = new java.util.HashSet<>();

    public static void listen(Listener l) {
        LISTENERS.add(l);
    }

    /** Fields as alternating key, value pairs. */
    public static void emit(MinecraftServer server, String type, @Nullable ServerPlayer player, Object... kv) {
        if (server == null || LISTENERS.isEmpty()) return;
        Map<String, Object> fields = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) fields.put(String.valueOf(kv[i]), kv[i + 1]);
        for (Listener l : LISTENERS) {
            try {
                l.on(server, type, player, fields);
            } catch (Throwable t) {
                if (FAILED.add(l)) AllClear.LOGGER.warn("[STORY] a story recorder failed on {}: {}", type, t.toString());
            }
        }
    }

    public static void emit(ServerPlayer player, String type, Object... kv) {
        emit(player.server, type, player, kv);
    }
}
