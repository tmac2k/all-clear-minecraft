package com.tmac2k.allclear.story;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.world.AllClearState;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;

/**
 * E S8: start a new world mid-story. Chosen at world creation (or {@code landing} in allclear-mission.toml); the
 * world is set once at the first login, each player once at their own first login, so a friend who joins later lands
 * at the same point. "From Dig In": chapter 3, the morning of day 9 at the edge of the settlement, every required
 * chapter 0-2 event awarded (their autoclaim rewards come by themselves), no cinematic. The Facility is a later wave.
 */
public final class LandingPoint {
    private LandingPoint() {}

    public enum Point { WAKE, DIG_IN }

    static final String DONE = "Landed";
    public static final int DIG_IN_DAY = 9, DIG_IN_READINESS = 20, DIG_IN_CHAPTER = 3;
    /** Day-one and early lines the skipped chapters would have played, so they don't play out of order now. */
    static final List<String> SKIPPED_THOUGHTS = List.of("wake", "log", "log_dark", "first_dusk", "first_dawn", "night_one", "dusk", "radio",
            "settlement", "reveal", "seats", "step_outside", "shelter", "bunk", "trail");

    public static Point of(AllClearState st) {
        try {
            return Point.valueOf(st.getLanding());
        } catch (IllegalArgumentException e) {
            return Point.WAKE;
        }
    }

    /** At world creation: the screen's choice, else the mission file's. Only before anyone has played. */
    public static void choose(AllClearState st, String point) {
        String p = point.toUpperCase(Locale.ROOT);
        try {
            Point.valueOf(p);
        } catch (IllegalArgumentException e) {
            return;
        }
        st.setLanding(p);
    }

    /** From the first login: the world once, then this player once. Returns true when it landed this player. */
    public static boolean onLogin(ServerPlayer p) {
        AllClearState st = AllClearState.get(p.level());
        Point point = of(st);
        if (point == Point.WAKE) return false;
        applyWorld(p.serverLevel(), st, point);
        return applyPlayer(p, point);
    }

    static void applyWorld(ServerLevel level, AllClearState st, Point point) {
        if (!st.firstTime("landing_world")) return;
        if (st.getChapter() < DIG_IN_CHAPTER) st.setChapter(DIG_IN_CHAPTER);
        if (st.getReadiness() < DIG_IN_READINESS) st.setReadiness(DIG_IN_READINESS);
        st.editIntro(intro -> intro.setWorldEligible(false));   // no cinematic
        long day = level.getDayTime() / 24000L;
        if (day < DIG_IN_DAY - 1) level.setDayTime((DIG_IN_DAY - 1) * 24000L + 1000);
        StoryGates.syncAll(level.getServer());
    }

    /** Awards the skipped chapters' events in order, sets the night clocks, and puts the player at the settlement. */
    public static boolean applyPlayer(ServerPlayer p, Point point) {
        CompoundTag d = StoryEvents.data(p);
        if (d.getBoolean(DONE)) return false;
        d.putBoolean(DONE, true);
        long day = p.level().getDayTime() / 24000L;
        d.putLong("WakeDay", day - (DIG_IN_DAY - 1));
        d.putLong("DuskDay", day - 3);
        if (!d.contains(Welcome.FIRST_KEY)) d.putString(Welcome.FIRST_KEY, "hopeful");
        for (String t : SKIPPED_THOUGHTS) Thoughts.mark(p, t);
        Story.quiet = true;
        try {
            Story.award(p, "wake");
            for (int ch = 0; ch < DIG_IN_CHAPTER; ch++) for (String e : events(ch)) Story.award(p, e);
            Story.award(p, "survived_night_one");
            Story.award(p, "landed");
        } finally {
            Story.quiet = false;
        }
        completeQuests(p, DIG_IN_CHAPTER);
        BlockPos s = Welcome.settlement(p.serverLevel());
        if (s != null) put(p, s);
        Scenes.after(p, 60, () -> Thoughts.think(p, "landed_dig_in"));
        return true;
    }

    /** Required story events of chapter part {@code ch}, from the list the quest builder writes. */
    public static List<String> events(int ch) {
        return list(ch, "events");
    }

    static List<String> list(int ch, String key) {
        List<String> out = new ArrayList<>();
        var in = LandingPoint.class.getResourceAsStream("/data/allclear/landing/events_ch" + ch + ".json");
        if (in == null) return out;
        try (var r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
            for (var e : o.getAsJsonArray(key)) if (!out.contains(e.getAsString())) out.add(e.getAsString());
        } catch (Exception e) {
            AllClear.LOGGER.warn("[STORY] landing list ch{} unreadable", ch, e);
        }
        return out;
    }

    /** Item quests can't complete from events: FTB Quests is told to complete the skipped chapters' required quests. */
    static void completeQuests(ServerPlayer p, int before) {
        if (!ModList.get().isLoaded("ftbquests")) return;
        var src = p.server.createCommandSourceStack().withSuppressedOutput().withPermission(4);
        for (int ch = 0; ch < before; ch++) for (String q : list(ch, "quests"))
            p.server.getCommands().performPrefixedCommand(src, "ftbquests change_progress " + p.getGameProfile().getName() + " complete " + q);
    }

    /** Just outside the settlement, toward spawn, as /allclear goto does. */
    static void put(ServerPlayer p, BlockPos c) {
        ServerLevel level = p.serverLevel();
        var spawn = level.getSharedSpawnPos();
        double dx = spawn.getX() - c.getX(), dz = spawn.getZ() - c.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        int x = c.getX() + (int) (dx / len * 40), z = c.getZ() + (int) (dz / len * 40);
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        float yaw = (float) Math.toDegrees(Math.atan2(-(c.getX() - x), c.getZ() - z));
        p.teleportTo(level, x + 0.5, y, z + 0.5, yaw, 0F);
        p.setRespawnPosition(level.dimension(), new BlockPos(x, y, z), yaw, true, false);
    }

    public static void registerCommand(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> disp) {
        disp.register(net.minecraft.commands.Commands.literal("allclear_landing").requires(s -> s.hasPermission(2))
                .then(net.minecraft.commands.Commands.literal("dig_in").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    AllClearState st = AllClearState.get(p.level());
                    st.setLanding(Point.DIG_IN.name());
                    applyWorld(p.serverLevel(), st, Point.DIG_IN);
                    return applyPlayer(p, Point.DIG_IN) ? 1 : 0;
                })));
    }
}
