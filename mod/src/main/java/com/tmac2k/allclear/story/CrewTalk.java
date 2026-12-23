package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.CrewEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * C1: the crew as people. Each of the five has their own voice ({@link Thoughts#crew}), a line when freed, a pool of
 * things to say when talked to (unlocked by the story), a line when shown their patch, a word after your reports,
 * an argument at the Keystone, and a line in the ending they argued for.
 *
 * <p>Talk: the first line from that person's unlocked pool this player hasn't heard, in order; then a repeatable
 * idle line. Which lines a player has heard is theirs ({@link Thoughts#say} is once per player).
 */
public final class CrewTalk {
    private CrewTalk() {}

    /** By variant: 1 Adeyemi (pilot), 2 Voss (systems), 3 Castillo (medic), 4 Mori (geology), 5 Haddad (captain). */
    public static final String[] NAMES = {"", "adeyemi", "voss", "castillo", "mori", "haddad"};
    /** Which ending each argues for at the Keystone, by variant. */
    static final String[] ENDING = {"", "leave", "destroy", "cure", "amend", "fight"};

    public static String name(int variant) {
        return NAMES[Math.max(1, Math.min(5, variant))];
    }

    public static int voice(int variant) {
        return Thoughts.crew(variant);
    }

    /** Freed, awake, not downed or being carried. */
    public static boolean present(CrewEntity c) {
        return c.isAlive() && !c.isAsleep() && !c.isDowned() && c.getCrewState() != CrewEntity.State.CAPTIVE;
    }

    @Nullable
    public static CrewEntity nearby(ServerLevel level, BlockPos pos, double r, int variant) {
        CrewEntity best = null;
        for (CrewEntity c : level.getEntitiesOfClass(CrewEntity.class, new AABB(pos).inflate(r),
                c -> present(c) && (variant == 0 || c.getVariant() == variant))) {
            if (best == null || c.distanceToSqr(pos.getCenter()) < best.distanceToSqr(pos.getCenter())) best = c;
        }
        return best;
    }

    // ---------------------------------------------------------------- freed

    /** As the pod breaks: your thought on who it is, then theirs. With the fifth out, Haddad closes it. */
    public static void freed(ServerPlayer player, int n, int count) {
        String who = name(n);
        boolean heard = CrewChannels.heard(player, n);
        Thoughts.speak(player, "crew_name_" + who + (heard ? "_heard" : ""), Thoughts.SELF);
        if (n == 5) Facility.haddad(player);
        else Thoughts.say(player, "crew_" + who + "_freed", voice(n));
        if (count >= 5) Thoughts.say(player, "crew_all_out", voice(5));
    }

    // ---------------------------------------------------------------- talk

    /** Plain use: one line from what they have to say to you now. */
    public static void talk(ServerPlayer player, CrewEntity crew) {
        int n = Math.max(1, Math.min(5, crew.getVariant()));
        String who = name(n);
        var data = StoryEvents.data(player);
        if (!data.getBoolean("CrewControlsShown")) {
            data.putBoolean("CrewControlsShown", true);
            player.displayClientMessage(Component.translatable("message.allclear.crew_controls").withStyle(ChatFormatting.GOLD), true);
        }
        for (String id : pool(player, crew, n)) {
            if (Thoughts.say(player, id, voice(n))) return;
        }
        Thoughts.speak(player, "crew_" + who + "_idle", voice(n));
    }

    /** The unlocked pool, in order. Crew freed before this update say their freed line first. */
    static List<String> pool(ServerPlayer player, CrewEntity crew, int n) {
        String who = name(n);
        var out = new java.util.ArrayList<String>();
        if (n != 5) out.add("crew_" + who + "_freed");
        if (nightUnlocked(player, n)) out.add("crew_" + who + "_night");
        if (crew.getCrewState() == CrewEntity.State.SETTLED && CrewJobs.open(player.serverLevel(), n)) out.add("crew_" + who + "_job_ask");
        return out;
    }

    static boolean nightUnlocked(ServerPlayer player, int n) {
        return StoryEvents.data(player).getBoolean("CrewNight" + n);
    }

    /** The patch that's theirs, held out to them: they look, and hand it back. */
    public static boolean patch(ServerPlayer player, CrewEntity crew, int patchOf) {
        int n = Math.max(1, Math.min(5, crew.getVariant()));
        if (patchOf != n) return false;
        Thoughts.say(player, "crew_" + name(n) + "_patch", voice(n));
        return true;
    }

    /** The spool case, held out: they hear their letter from home, or hear that it was left on the rack. Once each way. */
    public static boolean letter(ServerPlayer player, CrewEntity crew, net.minecraft.world.item.ItemStack held) {
        if (!held.is(com.tmac2k.allclear.registry.CanopyItems.SPOOL_CASE.get())) return false;
        int n = Math.max(1, Math.min(5, crew.getVariant())), mask = com.tmac2k.allclear.registry.CanopyItems.mask(held);
        if (mask == 0) return false;
        String line = "crew_" + name(n) + ((mask >> n - 1 & 1) != 0 ? "_letter" : n == 5 && mask == 1 << 5 && com.tmac2k.allclear.sky.CanopyStory.accepted(player.server) ? "_unread_accept" : "_unread");
        if (Thoughts.had(player, line)) return false;
        Thoughts.say(player, line, voice(n));
        return true;
    }

    /**
     * Every 100 ticks from a settled crew member: the first dusk at your base with you close by (within 16, their home
     * within 16 of your bed), they say how it feels to be home.
     */
    public static void tick(CrewEntity crew) {
        if (!(crew.level() instanceof ServerLevel level) || crew.getCrewState() != CrewEntity.State.SETTLED || !present(crew)) return;
        long t = level.getDayTime() % 24000L;
        if (t < 12000 || t > 14000 || crew.getHome() == null) return;
        int n = Math.max(1, Math.min(5, crew.getVariant()));
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, crew.getBoundingBox().inflate(16))) {
            BlockPos bed = p.getRespawnPosition();
            if (bed == null || p.getRespawnDimension() != level.dimension() || !bed.closerThan(crew.getHome(), 16)) continue;
            var d = StoryEvents.data(p);
            if (d.getBoolean("CrewNight" + n)) continue;
            d.putBoolean("CrewNight" + n, true);
            Thoughts.say(p, "crew_" + name(n) + "_night", voice(n));
        }
    }

    // ---------------------------------------------------------------- the story's beats

    /** After a report: the nearest crew member within 32 who hasn't answered that kind of report yet. One per report. */
    static void onReport(ServerPlayer player, String choice) {
        String kind = choice.equals("well") ? "well" : "true";
        CrewEntity best = null;
        for (CrewEntity c : player.serverLevel().getEntitiesOfClass(CrewEntity.class, player.getBoundingBox().inflate(32), CrewTalk::present)) {
            if (Thoughts.had(player, "crew_" + name(c.getVariant()) + "_report_" + kind)) continue;
            if (best == null || c.distanceToSqr(player) < best.distanceToSqr(player)) best = c;
        }
        if (best != null) {
            CrewEntity c = best;
            Scenes.after(player, 160, () -> Thoughts.say(player, "crew_" + name(c.getVariant()) + "_report_" + kind, voice(c.getVariant())));
        }
    }

    /** At the Keystone: each freed crew member within 24 argues for one ending, in a fixed order. Returns how many spoke. */
    public static int keystone(ServerPlayer player) {
        int spoke = 0;
        for (int v = 1; v <= 5; v++) {
            if (nearby(player.serverLevel(), player.blockPosition(), 24, v) == null) continue;
            if (Thoughts.say(player, "crew_" + name(v) + "_keystone", voice(v))) spoke++;
        }
        return spoke;
    }

    /** In the ending: if the one who argued for it is beside you, a line of their own. */
    public static boolean endingLine(ServerPlayer player, String ending) {
        for (int v = 1; v <= 5; v++) {
            if (!ENDING[v].equals(ending)) continue;
            if (nearby(player.serverLevel(), player.blockPosition(), 24, v) == null) return false;
            Thoughts.speak(player, "ending_" + ending + "_crew", voice(v));
            return true;
        }
        return false;
    }
}
