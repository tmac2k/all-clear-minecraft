package com.tmac2k.allclear.story;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Timed story beats: "in three seconds, do this". Scenes like the first report are a handful of these
 * in a row. Not saved: a scene interrupted by a logout or a server stop simply doesn't finish (and its
 * story event isn't awarded, so it plays again next time). Steps owned by a player are dropped once that
 * player has left, so a stale player object never acts on the next session or the next world.
 */
public final class Scenes {
    private Scenes() {}

    private record Step(long at, Runnable action, ServerPlayer owner) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static long now;

    public static void register(IEventBus bus) {
        bus.addListener(Scenes::onTick);
        bus.addListener(Scenes::onStopped);
        bus.addListener(Scenes::onLogout);
        bus.addListener(Scenes::onRespawn);
    }

    /** Tests: what a server stop does to every scene in hand. */
    public static void clearForTests() {
        STEPS.clear();
    }

    /** Runs {@code action} on the server thread {@code delay} ticks from now. */
    public static void after(int delay, Runnable action) {
        STEPS.add(new Step(now + Math.max(1, delay), action, null));
    }

    /** As above, but dropped if {@code player} has left by then. */
    public static void after(ServerPlayer player, int delay, Runnable action) {
        STEPS.add(new Step(now + Math.max(1, delay), action, player));
    }

    /**
     * Runs {@code action} once this player's queued thoughts have all played, plus {@code delay} ticks
     * (so a menu or a title never lands before the lines that lead up to it). Waits as long as the
     * queue needs, and is dropped if the player leaves.
     */
    public static void afterThoughts(ServerPlayer player, int delay, Runnable action) {
        afterThoughts(player, delay, action, 0);
    }

    /**
     * Checks every two seconds. Gives up only once it has waited longer than the lines still queued could
     * take to play (each needs {@link Thoughts#SPACING} ticks), so a long scene is never cut short.
     */
    private static void afterThoughts(ServerPlayer player, int delay, Runnable action, int tries) {
        after(player, 40, () -> {
            int patience = Math.max(30, Thoughts.queued(player) * (Thoughts.SPACING / 40 + 1) + 10);
            if (!Thoughts.idle(player) && tries < patience) afterThoughts(player, delay, action, tries + 1);
            else after(player, delay, action);
        });
    }

    private static void onTick(ServerTickEvent.Post event) {
        now++;
        if (STEPS.isEmpty()) return;
        List<Step> due = new ArrayList<>();
        for (Iterator<Step> it = STEPS.iterator(); it.hasNext(); ) {
            Step s = it.next();
            if (s.at() <= now) { due.add(s); it.remove(); }
        }
        for (Step s : due) {
            // Gone (logged out) or replaced (died and respawned as a new player object): the scene ends here.
            if (s.owner() != null && (s.owner().hasDisconnected() || s.owner().isRemoved())) continue;
            try {
                s.action().run();
            } catch (RuntimeException e) {
                com.tmac2k.allclear.AllClear.LOGGER.error("[STORY] scene step failed", e);
            }
        }
    }

    /** A player left: anything they were in the middle of can start again next time. */
    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        forget(event.getEntity().getUUID());
    }

    /** Died: the old player object's scenes were dropped, so let them start again. */
    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered()) forget(event.getEntity().getUUID());
    }

    static void forget(UUID id) {
        Welcome.forget(id);
        OwnVoice.forget(id);
        Motif.forget(id);
        Ambience.forget(id);
        FacilityLife.forget(id);
        FacilityGuide.forget(id);
        FirstSettlers.forget(id);
    }

    /** The server stopped (or single-player went back to the title screen): drop every scene and its state. */
    private static void onStopped(ServerStoppedEvent event) {
        clear();
    }

    /** Drops everything pending. */
    public static void clear() {
        STEPS.clear();
        Welcome.clearAll();
        OwnVoice.clearAll();
        Endings.clearAll();
        Thoughts.clearAll();
        Monolith.PARTY.clear();   // one world's fights don't carry into the next (review r4)
        Monolith.KNOWN.clear();
        FacilityHardware.SITES.clear();
        TutorialRelay.SEALED.clear();
        StoryEvents.clearAll();
        MiningBase.clearAll();
        Motif.clearAll();
        Ambience.clearAll();
        FacilityLife.clearAll();
        FacilityGuide.clearAll();
        FirstSettlers.clearAll();
    }
}
