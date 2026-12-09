package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.RestlessEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
            int before = data.getInt(HEAT), now = before + amount;
            data.putInt(HEAT, now);
            // Felt before it arrives: once at half, once at the line.
            if (before < heatPack(player.level()) / 2 && now >= heatPack(player.level()) / 2) Thoughts.speak(player, "heat_half", Thoughts.SELF);
            if (before < heatPack(player.level()) && now >= heatPack(player.level())) Thoughts.speak(player, "heat_full", Thoughts.SELF);
        }
    }

    private static final String HEAT = "allclear_heat";
    /** Heat that sends a pack after you at night (about 200 loud block breaks, or 35 cutter cuts). */
    public static final int HEAT_PACK = 200;

    /** E S2: the heat that sends a pack, by mission profile (Survivor: {@link #HEAT_PACK}). */
    public static int heatPack(net.minecraft.world.level.Level level) { return MissionProfile.of(level).heatPack(); }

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
