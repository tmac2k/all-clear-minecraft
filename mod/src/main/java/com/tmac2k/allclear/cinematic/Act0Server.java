package com.tmac2k.allclear.cinematic;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.network.Act0Network;
import com.tmac2k.allclear.world.AllClearState;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the Act 0 opening: decides who sees it, keeps them safe while they watch, and
 * records the result in {@link AllClearState#intro()}.
 *
 * <p><b>When it plays.</b> When a player joins a world that is {@linkplain IntroLedger#isWorldEligible()
 * eligible} (made with this version, or opted in) and they have not completed it. Not on respawn,
 * dimension change or a normal rejoin after completing it. On a dedicated server every new player
 * gets it once; nobody else is affected and the world is never paused.
 *
 * <p><b>While it plays.</b> The player has a session: incoming damage is cancelled (except damage
 * that ignores invulnerability, like /kill and the void), mobs can't target them, and hostile mobs
 * don't spawn naturally near them. The session ends on finish, logout, server stop or after
 * {@link #SESSION_TIMEOUT_TICKS} — never a lasting invulnerability, never creative mode. The client
 * screen covers the game, so there is no input to block.
 *
 * <p><b>Handoff.</b> Act 1 already begins with the player waking in the crash-site lander at spawn
 * ({@code WorldEvents.wakeInTheLander}), so finishing or skipping simply closes the cinematic there.
 * {@link Act0HandoffEvent} is posted once per finish for anything (quests) that wants to start then.
 */
public final class Act0Server {
    private Act0Server() {}

    /** Protection lasts at most 15 minutes, even if the client never reports back. */
    public static final int SESSION_TIMEOUT_TICKS = 15 * 60 * 20;
    /** No natural hostile spawns this close to a player watching the opening. */
    public static final double SPAWN_GUARD_RADIUS = 48.0;

    private record Session(int id, long startedTick) {}

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final SecureRandom RANDOM = new SecureRandom();

    public static void register(IEventBus bus) {
        bus.addListener(Act0Server::onLogin);
        bus.addListener(Act0Server::onLogout);
        bus.addListener(Act0Server::onServerTick);
        bus.addListener(Act0Server::onServerStopped);
        bus.addListener(Act0Server::onIncomingDamage);
        bus.addListener(Act0Server::onChangeTarget);
        bus.addListener(Act0Server::onFinalizeSpawn);
    }

    // ---------------------------------------------------------------- starting

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        AllClearState state = AllClearState.get(player.server);
        if (com.tmac2k.allclear.story.LandingPoint.of(state) != com.tmac2k.allclear.story.LandingPoint.Point.WAKE) return;   // E S8: no opening
        if (!state.intro().shouldAutoPlay(player.getUUID())) return;
        if (!player.connection.hasChannel(Act0Network.Start.TYPE)) {
            // A client that can't play it (or a GameTest mock player): no session, no protection, no record.
            AllClear.LOGGER.debug("Act 0: {} can't receive the opening; skipping it", player.getGameProfile().getName());
            return;
        }
        Act0Network.Start start = startSession(player);
        send(player, start);
    }

    /**
     * Opens a session for the player and marks the opening IN_PROGRESS. Returns the message to send
     * (kept separate from sending so GameTests can drive it with mock players).
     */
    public static Act0Network.Start startSession(ServerPlayer player) {
        AllClearState state = AllClearState.get(player.server);
        UUID id = player.getUUID();
        String resume = state.intro().resumeSceneId(id);
        int session;
        do {
            session = RANDOM.nextInt();
        } while (session == 0);
        SESSIONS.put(id, new Session(session, player.server.getTickCount()));
        state.editIntro(intro -> intro.begin(id));
        AllClear.LOGGER.info("Act 0: starting the opening for {} (session {}, resume at {})",
                player.getGameProfile().getName(), Integer.toHexString(session), resume.isEmpty() ? "the start" : resume);
        return new Act0Network.Start(session, resume);
    }

    /** {@code /allclear intro play}: start it now, whatever the record says (an explicit opt-in). */
    public static boolean playNow(ServerPlayer player) {
        if (!player.connection.hasChannel(Act0Network.Start.TYPE)) return false;
        send(player, startSession(player));
        return true;
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    // ---------------------------------------------------------------- client reports

    public static boolean handleProgress(ServerPlayer player, Act0Network.Progress msg) {
        if (!isCurrent(player, msg.session())) return false;
        AllClearState state = AllClearState.get(player.server);
        if (msg.scene() < 0 || msg.scene() > IntroLedger.MAX_SCENE_INDEX || !IntroLedger.validSceneId(msg.sceneId())) return false;
        boolean[] kept = new boolean[1];
        state.editIntro(intro -> kept[0] = intro.progress(player.getUUID(), msg.scene(), msg.sceneId()));
        return kept[0];
    }

    /**
     * The client finished (or skipped, or gave up on an error). Accepted once per session; anything
     * from an old, unknown or already finished session is ignored.
     *
     * @return whether it was accepted
     */
    public static boolean handleFinish(ServerPlayer player, Act0Network.Finish msg) {
        if (!isCurrent(player, msg.session())) {
            AllClear.LOGGER.debug("Act 0: ignoring finish from {} for session {} (not current)",
                    player.getGameProfile().getName(), Integer.toHexString(msg.session()));
            return false;
        }
        CinematicController.Outcome[] outcomes = CinematicController.Outcome.values();
        if (msg.outcome() < 0 || msg.outcome() >= outcomes.length) return false;
        CinematicController.Outcome outcome = outcomes[msg.outcome()];
        if (!outcome.handsOff()) return false;
        SESSIONS.remove(player.getUUID());
        AllClearState state = AllClearState.get(player.server);
        boolean[] done = new boolean[1];
        state.editIntro(intro -> done[0] = intro.finish(player.getUUID(), outcome,
                Math.max(1, Math.min(1000, msg.completionVersion()))));
        if (!done[0]) return false;
        switch (outcome) {
            case ERROR -> AllClear.LOGGER.warn("Act 0: {} continued past a cinematic error at scene {}; handing off to Act 1",
                    player.getGameProfile().getName(), msg.scene() + 1);
            case SKIPPED -> AllClear.LOGGER.info("Act 0: {} skipped the opening at scene {}; handing off to Act 1",
                    player.getGameProfile().getName(), msg.scene() + 1);
            default -> AllClear.LOGGER.info("Act 0: {} watched the opening; handing off to Act 1",
                    player.getGameProfile().getName());
        }
        NeoForge.EVENT_BUS.post(new Act0HandoffEvent(player, outcome));
        return true;
    }

    private static boolean isCurrent(ServerPlayer player, int session) {
        Session s = SESSIONS.get(player.getUUID());
        return s != null && session != 0 && s.id() == session;
    }

    // ---------------------------------------------------------------- protection

    /** True while the player has an open session (watching the opening). */
    public static boolean isWatching(Player player) {
        return !player.level().isClientSide && SESSIONS.containsKey(player.getUUID());
    }

    public static Optional<Integer> sessionOf(Player player) {
        Session s = SESSIONS.get(player.getUUID());
        return s == null ? Optional.empty() : Optional.of(s.id());
    }

    /** Ends the player's protection without recording anything (logout, timeout, tests). */
    public static void endSession(UUID player) {
        SESSIONS.remove(player);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        // The record stays IN_PROGRESS: the next join offers resume or restart.
        SESSIONS.remove(event.getEntity().getUUID());
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (SESSIONS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        SESSIONS.entrySet().removeIf(e -> {
            boolean expired = now - e.getValue().startedTick() > SESSION_TIMEOUT_TICKS;
            boolean gone = server.getPlayerList().getPlayer(e.getKey()) == null;
            if (expired) AllClear.LOGGER.warn("Act 0: protection for {} timed out", e.getKey());
            return expired || gone;
        });
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isWatching(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    private static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && isWatching(player)) {
            event.setCanceled(true);
        }
    }

    private static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (SESSIONS.isEmpty() || event.getSpawnType() != MobSpawnType.NATURAL || !(event.getEntity() instanceof Enemy)) return;
        ServerLevel level = event.getLevel().getLevel();
        for (ServerPlayer player : level.players()) {
            if (isWatching(player) && player.distanceToSqr(event.getX(), event.getY(), event.getZ())
                    < SPAWN_GUARD_RADIUS * SPAWN_GUARD_RADIUS) {
                event.setSpawnCancelled(true);
                return;
            }
        }
    }

    /**
     * Posted on the game bus once when a player's opening ends with a handoff (watched, skipped or
     * continued past an error), right before they are back in the lander. The hook for anything that
     * should begin with Act 1.
     */
    public static final class Act0HandoffEvent extends Event {
        private final ServerPlayer player;
        private final CinematicController.Outcome outcome;

        public Act0HandoffEvent(ServerPlayer player, CinematicController.Outcome outcome) {
            this.player = player;
            this.outcome = outcome;
        }

        public ServerPlayer getPlayer() {
            return player;
        }

        public CinematicController.Outcome getOutcome() {
            return outcome;
        }
    }
}
