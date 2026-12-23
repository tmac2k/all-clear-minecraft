package com.tmac2k.allclear.story;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.OreGear;
import com.tmac2k.allclear.registry.StoryItems;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;

/**
 * E S8: start a new world mid-story. Chosen at world creation (or {@code landing} in allclear-mission.toml); the
 * world is set once at the first login, each player once at their own first login, so a friend who joins later lands
 * at the same point. No cinematic either way.
 * <ul>
 *   <li>From Dig In: chapter 3, the morning of day 9 at the edge of the settlement, every required chapter 0-2 event
 *   awarded (their autoclaim rewards come by themselves).</li>
 *   <li>From the Facility: chapter 7, day 30, outside STEWARD's warning band in a full Vigil suit, chapters 0-6
 *   done, and a report history from the world's answer to "What have you told Marian?" (the truth opens Leave and
 *   Amend). A long-range relay of your own is in the pack, since the one you'd have built isn't there.</li>
 * </ul>
 */
public final class LandingPoint {
    private LandingPoint() {}

    public enum Point {
        WAKE(1, 0, 0), DIG_IN(3, 9, 20), FACILITY(7, 30, 45);

        public final int chapter, day, readiness;

        Point(int chapter, int day, int readiness) {
            this.chapter = chapter;
            this.day = day;
            this.readiness = readiness;
        }
    }

    static final String DONE = "Landed";
    /** From the Facility: the world's answer was "The truth". */
    public static final String TRUTH_KEY = "landing_told_truth";
    public static final int DIG_IN_DAY = Point.DIG_IN.day;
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

    /** At world creation: the screen's choice, else the mission file's. */
    public static void choose(AllClearState st, String point) {
        String p = point.toUpperCase(Locale.ROOT);
        try {
            Point.valueOf(p);
        } catch (IllegalArgumentException e) {
            return;
        }
        st.setLanding(p);
    }

    /** At world creation, From the Facility: "WELL" or "TRUTH". */
    public static void chooseReport(AllClearState st, String told) {
        if ("TRUTH".equalsIgnoreCase(told)) st.firstTime(TRUTH_KEY);
        else st.forgetOnce(TRUTH_KEY);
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
        if (st.getChapter() < point.chapter) st.setChapter(point.chapter);
        if (st.getReadiness() < point.readiness) st.setReadiness(point.readiness);
        st.editIntro(intro -> intro.setWorldEligible(false));   // no cinematic
        long day = level.getDayTime() / 24000L;
        if (day < point.day - 1) level.setDayTime((point.day - 1) * 24000L + 1000);
        // Marian has already answered in this world: the ring over it is past its chapter too.
        if (point == Point.FACILITY) com.tmac2k.allclear.sky.CanopyStory.skipWorld(level.getServer());
        StoryGates.syncAll(level.getServer());
    }

    /** Awards the skipped chapters' events in order, sets the night clocks, and puts the player where the story picks up. */
    public static boolean applyPlayer(ServerPlayer p, Point point) {
        CompoundTag d = StoryEvents.data(p);
        if (d.getBoolean(DONE)) return false;
        d.putBoolean(DONE, true);
        long day = p.level().getDayTime() / 24000L;
        d.putLong("WakeDay", day - (point.day - 1));
        d.putLong("DuskDay", day - 3);
        if (!d.contains(Welcome.FIRST_KEY)) d.putString(Welcome.FIRST_KEY, "hopeful");
        for (String t : SKIPPED_THOUGHTS) Thoughts.mark(p, t);
        Story.quiet = true;
        try {
            Story.award(p, "wake");
            for (int ch = 0; ch < point.chapter; ch++) for (String e : events(ch)) Story.award(p, e);
            Story.award(p, "survived_night_one");
            if (point == Point.FACILITY) reportHistory(p, AllClearState.get(p.level()).has(TRUTH_KEY));
            Story.award(p, "landed");
        } finally {
            Story.quiet = false;
        }
        completeQuests(p, point.chapter);
        if (point == Point.FACILITY) {
            kit(p);
            BlockPos f = com.tmac2k.allclear.worldgen.Anchors.block(p.serverLevel().getSeed(), "facility").orElse(null);
            if (f != null) put(p, f, FacilityDefenses.WARN + 40);
            Scenes.after(p, 60, () -> Thoughts.think(p, "landed_facility"));
        } else {
            BlockPos s = Welcome.settlement(p.serverLevel());
            if (s != null) put(p, s, 40);
            Scenes.after(p, 60, () -> Thoughts.think(p, "landed_dig_in"));
        }
        return true;
    }

    /** From the Facility: the reports you'd have sent. The truth opens Leave and Amend ({@link Endings#available}). */
    static void reportHistory(ServerPlayer p, boolean truth) {
        CompoundTag d = StoryEvents.data(p);
        String kind = truth ? "warn" : "well";
        d.putInt("Reports_" + kind, Math.max(1, d.getInt("Reports_" + kind)));
        d.putString("LastReport", kind);
        d.putString(Welcome.FIRST_KEY, truth ? "alarm" : "hopeful");
        Story.award(p, truth ? "report_warned" : "report_well");
    }

    /** From the Facility: a full Vigil suit and tools, a long-range relay of your own, food, light and hull plates. */
    static void kit(ServerPlayer p) {
        var v = OreGear.VIGILITE;
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(v.helmet.get()));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(v.chestplate.get()));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(v.leggings.get()));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(v.boots.get()));
        var inv = p.getInventory();
        inv.add(new ItemStack(v.sword.get()));
        inv.add(new ItemStack(v.pickaxe.get()));
        inv.add(new ItemStack(StoryItems.RELAY.get()));
        inv.add(new ItemStack(Items.COOKED_BEEF, 32));
        inv.add(new ItemStack(Items.TORCH, 32));
        inv.add(new ItemStack(ModBlocks.HULL_PLATE.get(), 32));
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

    /** {@code out} blocks from {@code c}, toward spawn, facing it, as /allclear goto does; the respawn point too. */
    static void put(ServerPlayer p, BlockPos c, int out) {
        ServerLevel level = p.serverLevel();
        var spawn = level.getSharedSpawnPos();
        double dx = spawn.getX() - c.getX(), dz = spawn.getZ() - c.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        int x = c.getX() + (int) (dx / len * out), z = c.getZ() + (int) (dz / len * out);
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        float yaw = (float) Math.toDegrees(Math.atan2(-(c.getX() - x), c.getZ() - z));
        p.teleportTo(level, x + 0.5, y, z + 0.5, yaw, 0F);
        p.setRespawnPosition(level.dimension(), new BlockPos(x, y, z), yaw, true, false);
    }

    public static void registerCommand(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> disp) {
        disp.register(net.minecraft.commands.Commands.literal("allclear_landing").requires(s -> s.hasPermission(2))
                .then(net.minecraft.commands.Commands.literal("dig_in").executes(ctx -> command(ctx.getSource().getPlayerOrException(), Point.DIG_IN, false)))
                .then(net.minecraft.commands.Commands.literal("facility").executes(ctx -> command(ctx.getSource().getPlayerOrException(), Point.FACILITY, false))
                        .then(net.minecraft.commands.Commands.literal("truth").executes(ctx -> command(ctx.getSource().getPlayerOrException(), Point.FACILITY, true)))));
    }

    /** The playtest tool: applies a landing to this world and this player. */
    static int command(ServerPlayer p, Point point, boolean truth) {
        AllClearState st = AllClearState.get(p.level());
        st.setLanding(point.name());
        chooseReport(st, truth ? "TRUTH" : "WELL");
        applyWorld(p.serverLevel(), st, point);
        return applyPlayer(p, point) ? 1 : 0;
    }
}
