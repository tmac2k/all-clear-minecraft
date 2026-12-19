package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.RestlessEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Noise the player makes on day one sizes night one's pack (game plan 1.6): a quiet day brings three
 * Restless, a loud one up to six. Loud tools also call any Restless within earshot straight away.
 */
public final class Noise {
    private Noise() {}

    public static final int BLOCK = 1, TORCH = 6, NOISEMAKER = 0;
    /** Day-one noise per extra Restless on night one (three extra at most). */
    public static final int PER_EXTRA = 60;
    /** How far a loud tool carries. */
    public static final double LOUD_RANGE = 28;
    private static final String TAG = "allclear_day_noise";

    /**
     * Adds noise for this player. Before the first night it sizes night one's pack; after, it builds
     * <b>heat</b>: a loud day brings a pack to your door that night ({@link #HEAT_PACK}).
     */
    public static void add(ServerPlayer player, int amount) {
        if (amount <= 0) return;
        CompoundTag data = player.getPersistentData();
        if (!Story.has(player, "first_dusk")) data.putInt(TAG, data.getInt(TAG) + amount);
        else if (Story.has(player, "first_dawn")) {
            int before = data.getInt(HEAT), now = before + amount, pack = heatPack(player.level());
            data.putInt(HEAT, now);
            retireOldWarnings(player);
            // Felt before it arrives: once at half, once at the line. The line is checked as a state, not a crossing:
            // heat carried over from yesterday, or built while no pack could come, still warns when one can.
            if (now >= pack) warn(player, "heat_full");
            else if (before < pack / 2 && now >= pack / 2) warn(player, "heat_half");
        }
    }

    /** Each heat warning plays on this many days, then never again: by then the player knows. */
    public static final int WARNINGS = 3;
    private static final String WARNED = "HeatWarned_", WARNED_DAY = "HeatWarnedDay_", WARN_INIT = "HeatWarnInit";

    private static long day(ServerPlayer player) { return player.level().getDayTime() / 24000L; }

    /** One heat warning, at most once a day, {@link #WARNINGS} times in all, and only when it's true. */
    private static void warn(ServerPlayer player, String id) {
        CompoundTag d = StoryEvents.data(player);
        long day = day(player);
        if (d.getInt(WARNED + id) >= WARNINGS || d.contains(WARNED_DAY + id) && d.getLong(WARNED_DAY + id) == day) return;
        if (!packCanCome(player)) return;
        d.putInt(WARNED + id, d.getInt(WARNED + id) + 1);
        d.putLong(WARNED_DAY + id, day);
        Thoughts.speak(player, id, Thoughts.SELF);
    }

    /** Players from before the limit who have already had a heat pack have seen plenty of these. */
    private static void retireOldWarnings(ServerPlayer player) {
        CompoundTag d = StoryEvents.data(player);
        if (d.getBoolean(WARN_INIT)) return;
        d.putBoolean(WARN_INIT, true);
        if (!Thoughts.had(player, "heat_pack")) return;
        d.putInt(WARNED + "heat_half", WARNINGS);
        d.putInt(WARNED + "heat_full", WARNINGS);
    }

    /** Are noise packs possible on this day: from the night after the first hunt night. */
    static boolean packDay(CompoundTag d, long day) {
        return d.contains("DuskDay") && day > d.getLong("DuskDay") + 2;
    }

    /** Has this day's noise pack (or the siege in its place) already come? */
    static boolean packCame(CompoundTag d, long day) {
        return d.contains("HeatNight") && d.getLong("HeatNight") == day;
    }

    /** Could noise made here and now still bring a pack tonight? Not off Earth, nor at a base STEWARD watches. */
    static boolean packCanCome(ServerPlayer player) {
        CompoundTag d = StoryEvents.data(player);
        long day = day(player);
        return player.level().dimension() == Level.OVERWORLD && packDay(d, day) && !packCame(d, day)
                && !StewardOffer.watched(player.serverLevel(), player.blockPosition(), StewardOffer.PARTY);
    }

    /** Too loud a day to sleep, unless tonight's pack has already come: noise made since is tomorrow's. */
    public static boolean keepsAwake(ServerPlayer player) {
        return heat(player) >= heatPack(player.level()) && !packCame(StoryEvents.data(player), day(player));
    }

    private static final String HEAT = "allclear_heat";
    /** Heat that sends a pack after you at night (about 200 loud block breaks, or 35 cutter cuts). */
    public static final int HEAT_PACK = 200;

    /** E S2: the heat that sends a pack, by mission profile (Survivor: {@link #HEAT_PACK}). */
    public static int heatPack(Level level) { return MissionProfile.of(level).heatPack(); }

    public static int heat(ServerPlayer player) {
        return player.getPersistentData().getInt(HEAT);
    }

    static void setHeat(ServerPlayer player, int heat) {
        player.getPersistentData().putInt(HEAT, Math.max(0, heat));
    }

    public static int dayOne(ServerPlayer player) {
        return player.getPersistentData().getInt(TAG);
    }

    /** Night one's pack size for this player: 3, plus one per {@link #PER_EXTRA} noise, at most 6. */
    public static int nightOnePack(ServerPlayer player) {
        return MissionProfile.of(player.level()).nightOne(3 + Math.min(3, dayOne(player) / PER_EXTRA));   // E S2
    }

    /** A loud sound at {@code pos}: counts as noise and sends every Restless in range to look. */
    public static int loud(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player, int amount) {
        if (player != null) add(player, amount);
        if (player != null && Arena.find(player) != null) FacilityAlert.loud(level, pos);   // B3
        int heard = 0;
        for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, new AABB(pos).inflate(LOUD_RANGE))) {
            if (r.getTarget() == null && !r.isNoAi()) {
                r.hearNoise(pos, false);
                heard++;
            }
        }
        return heard;
    }
}
