package com.tmac2k.allclear.story;

import com.tmac2k.allclear.cinematic.Act0Server;
import com.tmac2k.allclear.network.StoryNetwork;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The player's own thoughts (game plan 1.1): short first-person lines shown above the hotbar in the
 * suit's orange and echoed to that player's chat. They notice things and say why they matter; the
 * quest book says what to do. Each thought plays once per player (remembered through death), and
 * they queue so two never overlap. Nothing plays while the opening cinematic is on screen.
 *
 * <p>Text: {@code thought.allclear.<id>} in {@code assets/allclear_story/lang/en_us.json}.
 */
public final class Thoughts {
    private Thoughts() {}

    public static final int SELF = 0, STEWARD = 1, MARIAN = 2, CREW = 3;
    /** Adam (8.3): his own pale voice, not the crew's (client colour in StoryHud). */
    public static final int ADAM = 4;
    /** The Porchlight: a ship reading its checklist. Amber, with a chime of its own. */
    public static final int SHIP = 6;
    /** The First Settlers: a worn blue, like their aprons. They make their own sound, so the caption has none. */
    public static final int FIRST_SETTLER = 5;
    /** C0: crew member n (1-5: Adeyemi, Voss, Castillo, Mori, Haddad) speaks as voice CREW_BASE + n. Voice 3 stays for old lines. */
    public static final int CREW_BASE = 10;

    public static int crew(int variant) {
        return CREW_BASE + Math.max(1, Math.min(5, variant));
    }
    /** Ticks between two thoughts: long enough to read one before the next. */
    static final int SPACING = 140;
    private static final String TAG = "allclear_thoughts";

    /** A queued line, and where the player was when it was queued (for lines about a place). */
    private record Pending(String id, int voice, net.minecraft.core.BlockPos where, java.util.List<String> args) {
        Pending(String id, int voice) { this(id, voice, null, java.util.List.of()); }
        Pending(String id, int voice, net.minecraft.core.BlockPos where) { this(id, voice, where, java.util.List.of()); }
    }

    /** C0: arguments are for other voices only: the player's own thoughts never carry names or numbers. */
    private static java.util.List<String> args(int voice, String... args) {
        if (voice == SELF || args.length == 0) return java.util.List.of();
        return java.util.List.of(args).subList(0, Math.min(4, args.length));
    }

    /** Lines about the spot the player is standing in: dropped if they've walked well away before it plays. */
    // Only small noticing lines: anything the story depends on (the map room, the settlement) always plays.
    private static final java.util.Set<String> LOCAL = java.util.Set.of("console", "outside", "drag_marks", "hold_day", "hold_night");
    private static final int STALE = 40;

    private static final Map<UUID, Deque<Pending>> QUEUES = new HashMap<>();
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(Thoughts::onClone);
        bus.addListener(Thoughts::onLogout);
        bus.addListener(Thoughts::onLogin);
    }

    /** Queues a thought unless this player has already had it. Returns true when it was new. */
    public static boolean think(ServerPlayer player, String id) {
        return say(player, id, SELF);
    }

    public static boolean say(ServerPlayer player, String id, int voice) {
        return say(player, id, voice, new String[0]);
    }

    public static boolean say(ServerPlayer player, String id, int voice, String... args) {
        if (had(player, id)) return false;
        Deque<Pending> q = QUEUES.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
        if (q.stream().anyMatch(p -> p.id().equals(id))) return false;
        // Marked as seen when it's actually shown (tick), so logging out with lines queued doesn't lose them.
        add(q, new Pending(id, voice, LOCAL.contains(id) ? player.blockPosition() : null, args(voice, args)));
        return true;
    }

    /** Shows a line this tick, ahead of the queue, if the player has not had it: for a timed scene whose lines must land on their beats. */
    public static boolean now(ServerPlayer player, String id, int voice) {
        if (had(player, id)) return false;
        mark(player, id);
        StoryNetwork.sendThought(player, "thought.allclear." + id, voice, java.util.List.of());
        return true;
    }

    /** Keeps the queue quiet for this many ticks from now, so nothing queued talks over a timed scene. */
    public static void hold(ServerPlayer player, int ticks) {
        NEXT.merge(player.getUUID(), player.level().getGameTime() + ticks, Math::max);
    }

    /** The boss fight's lines go ahead of anything else waiting, so they land on time (Monolith review r3). */
    static final String URGENT = "monolith_";
    static final int URGENT_SPACING = 50;

    private static void add(Deque<Pending> q, Pending p) {
        if (!p.id().startsWith(URGENT) || q.stream().allMatch(o -> o.id().startsWith(URGENT))) { q.add(p); return; }
        Deque<Pending> head = new ArrayDeque<>();
        while (!q.isEmpty() && q.peekFirst().id().startsWith(URGENT)) head.add(q.pollFirst());
        head.add(p);
        while (!head.isEmpty()) q.addFirst(head.pollLast());
    }

    /** A line that can come again (replies to each report), queued like any thought. */
    public static void speak(ServerPlayer player, String id, int voice) {
        speak(player, id, voice, new String[0]);
    }

    public static void speak(ServerPlayer player, String id, int voice, String... args) {
        add(QUEUES.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>()), new Pending(id, voice, null, args(voice, args)));
    }

    /**
     * Puts queued lines whose id starts with the prefix first, the rest after them in their old order: nothing is
     * lost (a one-shot line whose trigger never fires again would never come back), it just waits (review r3).
     */
    public static void dropExcept(ServerPlayer player, String prefix) {
        Deque<Pending> q = QUEUES.get(player.getUUID());
        if (q == null) return;
        Deque<Pending> first = new ArrayDeque<>(), rest = new ArrayDeque<>();
        for (Pending p : q) (p.id().startsWith(prefix) ? first : rest).add(p);
        q.clear();
        q.addAll(first);
        q.addAll(rest);
    }

    /** CANOPY: drops queued lines whose id starts with the prefix (a scene that ends must not be talked over by its own leftovers). */
    public static void drop(ServerPlayer player, String prefix) {
        Deque<Pending> q = QUEUES.get(player.getUUID());
        if (q != null) q.removeIf(p -> p.id().startsWith(prefix));
    }

    /** CANOPY: a line shown at once, ahead of the queue, every time it is asked for (a hold can be tried again): {@link #now} is the once-only one. */
    public static void again(ServerPlayer player, String id, int voice) {
        StoryNetwork.sendThought(player, "thought.allclear." + id, voice, args(voice, new String[0]));
        NEXT.put(player.getUUID(), player.level().getGameTime() + SPACING);
    }

    /** E S8: marks a thought as already heard (a landing point skipped its chapter). */
    public static void mark(ServerPlayer player, String id) {
        CompoundTag seen = player.getPersistentData().getCompound(TAG);
        seen.putBoolean(id, true);
        player.getPersistentData().put(TAG, seen);
    }

    public static boolean had(ServerPlayer player, String id) {
        return player.getPersistentData().getCompound(TAG).getBoolean(id);
    }

    /** Forget a thought so it can play again (tests and the reset command). */
    public static void forget(ServerPlayer player, String id) {
        CompoundTag seen = player.getPersistentData().getCompound(TAG);
        seen.remove(id);
        player.getPersistentData().put(TAG, seen);
    }

    /** The wait after a line. Marian's radio lines are spoken aloud, so the next waits for her to finish. */
    static int spacing(String id, int voice) {
        if (voice != MARIAN) return SPACING;
        String text = net.minecraft.locale.Language.getInstance().getOrDefault("thought.allclear." + id, "");
        return text.startsWith("MARIAN COLONY") ? Math.max(SPACING, 20 + 2 * text.length()) : SPACING;
    }

    /** Called every second from {@link StoryEvents}: sends the next queued thought when it's time. */
    static void tick(ServerPlayer player) {
        Deque<Pending> q = QUEUES.get(player.getUUID());
        if (q == null || q.isEmpty() || Act0Server.isWatching(player)) return;
        long now = player.level().getGameTime();
        // A fight line waits only a short beat after the last line, not the full spacing (Monolith review r4).
        long next = NEXT.getOrDefault(player.getUUID(), 0L);
        if (q.peekFirst().id().startsWith(URGENT) || q.peekFirst().voice() == SHIP) next -= SPACING - URGENT_SPACING;   // the ship answers a hand at once
        if (now < next) return;
        Pending p = next(player, q);
        if (p == null) return;
        // Moved on: skip it, unseen, so it can play the next time the player is there.
        if (p.where() != null && !player.blockPosition().closerThan(p.where(), STALE)) return;
        CompoundTag seen = player.getPersistentData().getCompound(TAG);
        seen.putBoolean(p.id(), true);
        player.getPersistentData().put(TAG, seen);
        StoryNetwork.sendThought(player, "thought.allclear." + p.id(), p.voice(), p.args());
        NEXT.put(player.getUUID(), now + spacing(p.id(), p.voice()));
    }

    /**
     * The next line to show. Aboard the Porchlight STEWARD has no authority, so its lines wait at the airlock: the first
     * line in any other voice goes ahead of them, and nothing is lost.
     */
    private static Pending next(ServerPlayer player, Deque<Pending> q) {
        if (q.peekFirst().voice() != STEWARD || !com.tmac2k.allclear.sky.Ship.inside(player)) return q.poll();
        for (var it = q.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (p.voice() != STEWARD) { it.remove(); return p; }
        }
        return null;
    }

    /** Shows a line at once, ahead of the queue: an answer to a click, which would be odd a while later. It can come again. */
    public static void speakNow(ServerPlayer player, String id, int voice) {
        StoryNetwork.sendThought(player, "thought.allclear." + id, voice);
        NEXT.put(player.getUUID(), player.level().getGameTime() + SPACING);
    }

    /** How many lines are waiting for this player. */
    public static int queued(ServerPlayer player) {
        Deque<Pending> q = QUEUES.get(player.getUUID());
        return q == null ? 0 : q.size();
    }

    /** The ids waiting, in order (tests). */
    public static java.util.List<String> queuedIds(ServerPlayer player) {
        Deque<Pending> q = QUEUES.get(player.getUUID());
        return q == null ? java.util.List.of() : q.stream().map(Pending::id).toList();
    }

    /** True when nothing is queued (tests). */
    public static boolean idle(ServerPlayer player) {
        Deque<Pending> q = QUEUES.get(player.getUUID());
        return q == null || q.isEmpty();
    }

    private static void onClone(PlayerEvent.Clone event) {
        CompoundTag seen = event.getOriginal().getPersistentData().getCompound(TAG);
        if (!seen.isEmpty()) event.getEntity().getPersistentData().put(TAG, seen.copy());
    }

    private static final String QUEUE_TAG = "allclear_thought_queue";

    /** Lines still waiting are saved with the player, so a logout never loses one. */
    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        event.getEntity().getPersistentData().putLong(LOGOUT_TAG, System.currentTimeMillis());
        Deque<Pending> q = QUEUES.remove(event.getEntity().getUUID());
        NEXT.remove(event.getEntity().getUUID());
        var list = new net.minecraft.nbt.ListTag();
        if (q != null) for (Pending p : q) list.add(net.minecraft.nbt.StringTag.valueOf(encode(p)));
        if (list.isEmpty()) event.getEntity().getPersistentData().remove(QUEUE_TAG);
        else event.getEntity().getPersistentData().put(QUEUE_TAG, list);
    }

    /** Persistent data: when the player last logged out (real time, ms), for the "where I am" thought. */
    public static final String LOGOUT_TAG = "allclear_logout_ms";
    /** How long away before the "where I am" thought plays: half an hour, real time. */
    public static final long RESUME_AFTER_MS = 30L * 60 * 1000;

    /**
     * Back after a while (proposal D5): ten seconds after login, one thought on where the story stands, from the current
     * objective's id ({@code resume_<id>}). The card says what; this says why. Public for the tests.
     */
    public static boolean resume(ServerPlayer player, long nowMs) {
        var data = player.getPersistentData();
        if (!data.contains(LOGOUT_TAG)) return false;
        long away = nowMs - data.getLong(LOGOUT_TAG);
        if (away < RESUME_AFTER_MS || Endings.ended(player)) return false;
        String id = Guidance.current(player).id();
        if (id.isEmpty()) return false;
        Scenes.after(player, 200, () -> {
            if (!Act0Server.isWatching(player)) speak(player, "resume_" + id, SELF);
        });
        return true;
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) resume(sp, System.currentTimeMillis());
        var data = event.getEntity().getPersistentData();
        if (!data.contains(QUEUE_TAG)) return;
        Deque<Pending> q = QUEUES.computeIfAbsent(event.getEntity().getUUID(), k -> new ArrayDeque<>());
        for (var t : data.getList(QUEUE_TAG, net.minecraft.nbt.Tag.TAG_STRING)) {
            Pending p = decode(t.getAsString());
            if (p != null) q.add(p);
        }
        data.remove(QUEUE_TAG);
    }

    /** C0: a queued line as saved with the player: {@code voice|id|a1<US>a2} (US the unit separator); old saves have no args. */
    private static final String US = "\u001F";

    static String encode(Pending p) {
        return p.voice() + "|" + p.id() + (p.args().isEmpty() ? "" : "|" + String.join(US, p.args()));
    }

    static Pending decode(String s) {
        String[] part = s.split("\\|", 3);
        if (part.length < 2 || part[1].isEmpty()) return null;
        try {
            int voice = Integer.parseInt(part[0]);
            return new Pending(part[1], voice, null, part.length > 2 ? args(voice, part[2].split(US, -1)) : java.util.List.of());
        } catch (NumberFormatException e) {
            return null;   // a damaged entry: skip it
        }
    }

    /** Tests: does a line with these args survive the logout save? Returns the args read back. */
    public static java.util.List<String> roundTrip(String id, int voice, String... args) {
        Pending p = decode(encode(new Pending(id, voice, null, args(voice, args))));
        return p == null || !p.id().equals(id) || p.voice() != voice ? null : p.args();
    }

    /** Server stopped: drop the in-memory queues (they were saved with each player on logout). */
    static void clearAll() {
        QUEUES.clear();
        NEXT.clear();
    }
}
