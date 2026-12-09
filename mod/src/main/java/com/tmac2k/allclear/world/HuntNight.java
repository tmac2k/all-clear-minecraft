package com.tmac2k.allclear.world;

import com.tmac2k.allclear.AllClear;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Hunt nights (R4): nights when the Restless come in bigger packs and smell further.
 *
 * <p>By default a hunt night is any Enhanced Celestials lunar event in the tag
 * {@code #allclear:hunt_night} (data/allclear/tags/enhancedcelestials2core/lunar/event/hunt_night.json:
 * the Blood Moon and Super Blood Moon). {@code /allclear huntnight on|off} overrides that for testing;
 * {@code /allclear huntnight auto} goes back to following the moon.
 *
 * <p>Enhanced Celestials is read through reflection, so the mod still runs without it (then only
 * the command can start a hunt night).
 */
public final class HuntNight {
    private static final ResourceLocation TAG = AllClear.id("hunt_night");

    private static boolean triedLookup;
    private static Method forecastGetter; // EnhancedCelestials.lunarForecastWorldData(Level)
    private static Method currentEvent;   // LunarForecast.currentLunarEventHolder()

    private HuntNight() {}

    /** True during a hunt night in this level. Server side only; false on the client. */
    public static boolean isActive(Level level) {
        if (level.isClientSide) return false;
        AllClearState.HuntMode mode = AllClearState.get(level).getHuntMode();
        if (mode == AllClearState.HuntMode.ON) return level.isNight();
        if (mode == AllClearState.HuntMode.OFF) return false;
        // The story's first hunt night (game plan 1.9), the second night after a player's night one.
        if (level instanceof net.minecraft.server.level.ServerLevel sl && com.tmac2k.allclear.story.StoryEvents.storyHuntNight(sl)) return true;
        return isHuntMoon(level) && com.tmac2k.allclear.story.MissionProfile.of(level).countsHuntMoon(level);   // E S2: Story counts every other blood moon
    }

    /** The id of the current Enhanced Celestials lunar event, if there is one. */
    public static Optional<ResourceLocation> currentLunarEvent(Level level) {
        return currentHolder(level).flatMap(Holder::unwrapKey).map(k -> k.location());
    }

    private static boolean isHuntMoon(Level level) {
        // Fun review backlog 19: without Enhanced Celestials (or with its API changed) the full moon is the hunt
        // moon, once every eight nights, so hunt nights never quietly stop.
        if (!lookup()) return level.isNight() && level.getMoonPhase() == 0 && level.getDayTime() / 24000L >= 3;
        return currentHolder(level)
                .map(h -> h.tags().anyMatch(t -> t.location().equals(TAG)))
                .orElse(false);
    }

    private static Optional<Holder<?>> currentHolder(Level level) {
        if (!lookup()) return Optional.empty();
        try {
            Optional<?> forecast = (Optional<?>) forecastGetter.invoke(null, level);
            if (forecast.isEmpty()) return Optional.empty();
            Object holder = currentEvent.invoke(forecast.get());
            return holder instanceof Holder<?> h ? Optional.of(h) : Optional.empty();
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("Couldn't read the Enhanced Celestials lunar event; hunt nights follow the command only", e);
            forecastGetter = null;
            return Optional.empty();
        }
    }

    private static boolean lookup() {
        if (triedLookup) return forecastGetter != null;
        triedLookup = true;
        if (!ModList.get().isLoaded("enhancedcelestials2core")) return false;
        try {
            Class<?> ec = Class.forName("dev.corgitaco.enhancedcelestials2core.EnhancedCelestials");
            forecastGetter = ec.getMethod("lunarForecastWorldData", Level.class);
            Class<?> forecast = Class.forName("dev.corgitaco.enhancedcelestials2core.api.lunarevent.LunarForecast");
            currentEvent = forecast.getMethod("currentLunarEventHolder");
            return true;
        } catch (ReflectiveOperationException e) {
            AllClear.LOGGER.warn("Enhanced Celestials is loaded but its API changed; hunt nights follow the command only", e);
            forecastGetter = null;
            return false;
        }
    }
}
