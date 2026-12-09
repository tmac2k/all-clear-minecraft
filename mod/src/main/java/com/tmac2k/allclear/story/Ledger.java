package com.tmac2k.allclear.story;

import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * C6: STEWARD's ledger. Real counters, per player in their story data: nights survived, packs that came, nights
 * they passed you by, hunt moons, packs STEWARD called off; and world-wide, reports forged in your name. The hex
 * hall's fourth screen reads the looking player's own numbers. Counting starts on update; days, deaths and gifts
 * are real from the start.
 */
public final class Ledger {
    public static final String NIGHTS = "Nights", PACKS = "Packs", QUIET = "QuietNights", HUNTS = "HuntMoons",
            CALLED_OFF = "PacksCalledOff", DIED_TONIGHT = "DiedTonight", FORGERIES = "forgeries:";
    /** The ledger screen, in the facility's local frame. */
    static final int[] SCREEN = {6, 2, 26};

    private Ledger() {}

    public static void register(IEventBus bus) {
        bus.addListener(Ledger::onDeath);
    }

    static void add(ServerPlayer p, String key) {
        CompoundTag d = StoryEvents.data(p);
        d.putInt(key, d.getInt(key) + 1);
    }

    public static int get(ServerPlayer p, String key) { return StoryEvents.data(p).getInt(key); }

    /** Each dawn (the once-a-day morning block): a night survived unless you fell in it; a quiet one if nothing came. */
    static void dawn(ServerPlayer p, CompoundTag d, long day, long huntDay) {
        if (!d.getBoolean(DIED_TONIGHT)) add(p, NIGHTS);
        d.remove(DIED_TONIGHT);
        long last = day - 1;
        if (last > huntDay && d.getLong("HeatNight") != last && d.getLong("ProbeNight") != last && d.getLong("PackNight") != last) add(p, QUIET);
        VoicedBounties.dawn(p, p.serverLevel(), day);   // D9: Night Watch
    }

    /** A pack came for this player (at least one Restless spawned). */
    static void pack(ServerPlayer p) {
        add(p, PACKS);
        StoryEvents.data(p).putLong("PackNight", p.level().getDayTime() / 24000L);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        long t = p.level().getDayTime() % 24000L;
        if (t >= StoryEvents.SUNSET || t < 100) StoryEvents.data(p).putBoolean(DIED_TONIGHT, true);
    }

    public static int days(ServerPlayer p) {
        long wake = StoryEvents.wakeDay(p);
        if (wake < 0) return 0;
        return (int) Math.max(1, p.level().getDayTime() / 24000L - wake + 1);
    }

    public static int deaths(ServerPlayer p) {
        return p.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
    }

    public static int gifts(ServerPlayer p) {
        return StoryEvents.data(p).getInt("Reports_well") + (Story.has(p, "steward_cache") ? 1 : 0);
    }

    public static int forgeries(ServerLevel level) {
        return AllClearState.get(level).keysStarting(FORGERIES).size();
    }

    static void forged(ServerLevel level) {
        AllClearState st = AllClearState.get(level);
        st.firstTime(FORGERIES + (forgeries(level) + 1));
    }

    static boolean isLedger(BlockPos local) {
        return local.getX() == SCREEN[0] && local.getY() == SCREEN[1] && local.getZ() == SCREEN[2];
    }

    /** Line {@code n} (any int; it wraps over the three) of the ledger, with this player's numbers. */
    public static Component line(ServerPlayer p, int n) {
        ServerLevel level = p.serverLevel();
        if (AllClearState.get(level).isStewardDestroyed())
            return Component.translatable("message.allclear.terminal.dark").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
        int k = Math.floorMod(n, 3) + 1;
        Component c = switch (k) {
            case 1 -> Component.translatable("message.allclear.terminal.ledger.1", p.getGameProfile().getName(),
                    days(p), get(p, NIGHTS), deaths(p));
            case 2 -> Component.translatable("message.allclear.terminal.ledger.2", get(p, PACKS), get(p, QUIET), get(p, HUNTS));
            default -> get(p, CALLED_OFF) > 0
                    ? Component.translatable("message.allclear.terminal.ledger.3_offer", gifts(p), forgeries(level), get(p, CALLED_OFF))
                    : Component.translatable("message.allclear.terminal.ledger.3", gifts(p), forgeries(level));
        };
        if (!Story.has(p, "steward_ledger_read")) {
            Story.award(p, "steward_ledger_read");
            Thoughts.say(p, "steward_ledger", Thoughts.STEWARD);
            Scenes.afterThoughts(p, 60, () -> Thoughts.think(p, "ledger"));
        }
        return c.copy().withStyle(ChatFormatting.DARK_AQUA);
    }
}
