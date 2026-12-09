package com.tmac2k.allclear.story;

import com.tmac2k.allclear.world.AllClearState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;

/**
 * E S3: with two or more players online, after the reveal, STEWARD sometimes speaks to one player only, about another.
 * Polite, administrative, quietly divisive, and true (one deliberate lie, {@code whisper_faster}, is in character).
 * Once per in-game day per target, by day; each line once per target; never to the player it names.
 */
public final class Whispers {
    private Whispers() {}

    static final String DAY = "WhisperDay", SLEPT = "SleptDay";
    /** Who was near whom lately (target -> other -> game time), so the whisper prefers a teammate you've been with. */
    static final Map<UUID, Map<UUID, Long>> NEAR = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener((PlayerWakeUpEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !e.wakeImmediately())
                StoryEvents.data(p).putLong(SLEPT, p.level().getDayTime() / 24000L);
        });
    }

    /** The lines that fit {@code target} about {@code other}, from real flags and counters. */
    public static List<String> candidates(ServerPlayer target, ServerPlayer other) {
        List<String> out = new ArrayList<>();
        CompoundTag t = StoryEvents.data(target), o = StoryEvents.data(other);
        if ("well".equals(o.getString("LastReport"))) out.add("whisper_calm_report");
        if (o.getInt("Reports_warn") > 0) out.add("whisper_alarm_report");
        if (Story.has(other, "steward_bribe")) out.add("whisper_forged");
        if (!Story.has(target, "crew_freed") && Story.has(other, "crew_freed")) out.add("whisper_pod");
        if (reported(t) && reported(o)) out.add("whisper_faster");
        if (o.getInt("ForgottenSpared") > 0) out.add("whisper_spared");
        long last = target.level().getDayTime() / 24000L - 1;
        if (o.getLong(SLEPT) >= last && o.contains(SLEPT) && (!t.contains(SLEPT) || t.getLong(SLEPT) < last)) out.add("whisper_sleep");
        if (o.getInt("RelaysCut") > 0) out.add("whisper_relay");
        out.removeIf(id -> Thoughts.had(target, id));
        return out;
    }

    static boolean reported(CompoundTag d) {
        return d.getInt("Reports_well") + d.getInt("Reports_warn") + d.getInt("Reports_hold") > 0;
    }

    /** Whether a whisper may go to {@code p} now. */
    public static boolean eligible(ServerPlayer p) {
        if (!WhisperConfig.on()) return false;
        if (!Story.has(p, "the_reveal") || Endings.ended(p) || AllClearState.get(p.level()).isStewardDestroyed()) return false;
        long tod = p.level().getDayTime() % 24000L;
        if (tod >= StoryEvents.SUNSET) return false;
        return StoryEvents.data(p).getLong(DAY) != p.level().getDayTime() / 24000L || !StoryEvents.data(p).contains(DAY);
    }

    /** Once a second from the player tick. Returns the whispered line id, or null. */
    static String tick(ServerPlayer p) {
        List<ServerPlayer> others = new ArrayList<>(p.server.getPlayerList().getPlayers());
        others.removeIf(o -> o == p || o.isSpectator());
        long now = p.level().getGameTime();
        for (ServerPlayer o : others)
            if (o.level() == p.level() && o.distanceToSqr(p) < 64 * 64) NEAR.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(o.getUUID(), now);
        if (others.isEmpty() || p.tickCount % 200 != 0 || !eligible(p)) return null;
        return whisper(p, others);
    }

    /** Picks and speaks one whisper about one of {@code others}; marks the day either way. */
    public static String whisper(ServerPlayer p, List<ServerPlayer> others) {
        StoryEvents.data(p).putLong(DAY, p.level().getDayTime() / 24000L);
        Map<UUID, Long> near = NEAR.getOrDefault(p.getUUID(), Map.of());
        long now = p.level().getGameTime();
        List<ServerPlayer> order = new ArrayList<>(others);
        order.sort((a, b) -> Boolean.compare(now - near.getOrDefault(b.getUUID(), -24000L) < 24000, now - near.getOrDefault(a.getUUID(), -24000L) < 24000));
        for (ServerPlayer o : order) {
            if (o == p) continue;
            List<String> c = candidates(p, o);
            if (c.isEmpty()) continue;
            String id = c.get(p.getRandom().nextInt(c.size()));
            Thoughts.say(p, id, Thoughts.STEWARD, o.getGameProfile().getName());
            StoryRecord.emit(p, "whisper", "id", id);   // E S1: only the line id
            return id;
        }
        return null;
    }

    static void forget(UUID id) {
        NEAR.remove(id);
    }
}
