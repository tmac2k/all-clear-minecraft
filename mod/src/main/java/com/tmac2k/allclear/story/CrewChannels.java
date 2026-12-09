package com.tmac2k.allclear.story;

import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.Level;

/**
 * C2: the crew channels. From the first full Cradle suit, the helmet listens on the crew's emergency band. Five times,
 * after five milestones, standing high under a clear night sky, a crew suit's looped beacon comes through: one line and
 * a bearing. The fourth crosses the others and marks the Facility (knowing where it is doesn't get you in).
 *
 * <p>Per player: {@code CrewChannels} (bit i set: fragment i+1 played), {@code CrewChannelNight} (one a night).
 */
public final class CrewChannels {
    private CrewChannels() {}

    public static final int MIN_Y = 90, PERIOD = 100;
    /** By fragment: who speaks (crew variant) and the thought after it. */
    static final int[] WHO = {5, 4, 3, 2, 1};
    static final String[] THOUGHT = {"crew_channel_1", "crew_channel_2", "crew_channel_3", "crew_channel_fix", "crew_channel_5"};

    /** Did this player hear that crew member's fragment? (Their freed thought changes.) */
    public static boolean heard(ServerPlayer p, int variant) {
        int bits = StoryEvents.data(p).getInt("CrewChannels");
        for (int i = 0; i < WHO.length; i++) if (WHO[i] == variant && (bits & (1 << i)) != 0) return true;
        return false;
    }

    /** Which fragment is due (0-4), or -1. */
    public static int due(ServerPlayer p) {
        int bits = StoryEvents.data(p).getInt("CrewChannels");
        AllClearState state = AllClearState.get(p.server);
        boolean inside = Story.has(p, "facility_entered");
        for (int i = 0; i < 5; i++) {
            if ((bits & (1 << i)) != 0) continue;
            boolean reached = switch (i) {
                case 0 -> worn(p, "cradlium");
                case 1 -> Story.has(p, "choir_broken");
                case 2 -> worn(p, "vigilite");
                case 3 -> Story.has(p, "keystone_signed");
                default -> Story.has(p, "relay_online") && !state.has("crew_freed:1");
            };
            if (!reached) return -1;   // in order: each waits for the one before
            if (i < 4 && inside) continue;   // in the Facility already: 1-4 have nothing to tell
            return i;
        }
        return -1;
    }

    static boolean worn(ServerPlayer p, String metal) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var id = BuiltInRegistries.ITEM.getKey(p.getItemBySlot(slot).getItem());
            if (!id.getNamespace().equals("allclear") || !id.getPath().startsWith(metal + "_")) return false;
        }
        return true;
    }

    /** A Cradle-or-better helmet: the band is in the helmet. */
    static boolean helmet(ServerPlayer p) {
        var id = BuiltInRegistries.ITEM.getKey(p.getItemBySlot(EquipmentSlot.HEAD).getItem());
        return id.getNamespace().equals("allclear") && (id.getPath().equals("cradlium_helmet") || id.getPath().equals("vigilite_helmet")
                || id.getPath().equals("hexium_helmet"));
    }

    /** High and under open sky at night, clear weather. */
    public static boolean canHear(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long t = level.getDayTime() % 24000L;
        return level.dimension() == Level.OVERWORLD && t >= 13000 && t <= 23000 && !level.isRaining()
                && p.getBlockY() >= MIN_Y && level.canSeeSky(p.blockPosition().above()) && helmet(p);
    }

    /** Every {@link #PERIOD} ticks from the player tick. */
    static void tick(ServerPlayer p) {
        if (p.tickCount % PERIOD != 13) return;
        int i = due(p);
        if (i < 0) return;
        ServerLevel level = p.serverLevel();
        long day = level.getDayTime() / 24000L, t = level.getDayTime() % 24000L;
        var d = StoryEvents.data(p);
        if (d.contains("CrewChannelNight") && d.getLong("CrewChannelNight") == day) return;
        if (!canHear(p)) {
            if (level.dimension() == Level.OVERWORLD && t >= 13000 && t <= 23000 && helmet(p)) Thoughts.think(p, "crew_channel_low");
            return;
        }
        play(p, i);
    }

    /** Plays fragment {@code i} (0-4). Public for the tests. */
    public static void play(ServerPlayer p, int i) {
        ServerLevel level = p.serverLevel();
        var d = StoryEvents.data(p);
        d.putInt("CrewChannels", d.getInt("CrewChannels") | (1 << i));
        d.putLong("CrewChannelNight", level.getDayTime() / 24000L);
        int who = WHO[i];
        level.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.4F, 0.5F);
        if (i == 4) Thoughts.speak(p, "crew_channel_frag_5", CrewTalk.voice(who), p.getGameProfile().getName());
        else Thoughts.speak(p, "crew_channel_frag_" + (i + 1), CrewTalk.voice(who));
        Thoughts.say(p, THOUGHT[i], Thoughts.SELF);
        Story.award(p, "crew_channel_" + (i + 1));
        // The bearing: toward the Facility, which is where they all are.
        var facility = Anchors.block(level.getSeed(), Anchors.FACILITY);
        if (facility.isPresent() && i < 4) {
            BlockPos at = facility.get();
            int dx = at.getX() - p.getBlockX(), dz = at.getZ() - p.getBlockZ();
            int bearing = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz))), 360);
            p.sendSystemMessage(Component.translatable("message.allclear.crew_channel.bearing",
                    Component.translatable("entity.allclear.crew." + who),
                    Component.translatable("message.allclear.radio.dir." + com.tmac2k.allclear.block.RadioBlock.compass(bearing))).withStyle(ChatFormatting.DARK_AQUA));
            if (i == 3) {
                Guidance.remember(p, Guidance.FACILITY_KEY, GlobalPos.of(Level.OVERWORLD, at));
                p.sendSystemMessage(Component.translatable("message.allclear.crew_channel.fix").withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        if (i == 4 && !AllClearState.get(level).isStewardDestroyed()) Thoughts.say(p, "steward_crew_channel", Thoughts.STEWARD);
    }
}
