package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.FacsimileEntity.SquadKind;
import com.tmac2k.allclear.world.AllClearState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/**
 * B2: STEWARD adapts each relay hold to how you won the last. A hold records melee and ranged kills, how far the
 * striker moved and who made the kills; when the cut finishes that becomes a profile, kept world-wide as
 * {@code hold_profile:<n>:<profile>}. Hold 2 answers hold 1's profile; hold 3 answers both.
 */
public final class HoldPlan {
    public static final String KEY = "hold_profile:";
    public static final String MET_BULWARK = "met_bulwark";
    static final int MAX = 6;

    private HoldPlan() {}

    /** What a call brings: the kinds in order, how many of them stand on the substation roof, and whether to split. */
    public record Plan(List<SquadKind> kinds, int roof, boolean split) {}

    /** The profile of a finished hold, first match: team, held, mobile, ranged, melee. */
    public static String profile(int melee, int ranged, double moved, Map<UUID, Integer> kills) {
        int total = melee + ranged;
        if (total > 0) {
            long big = kills.values().stream().filter(k -> k * 4 >= total).count();
            if (big >= 2) return "team";
        }
        if (total == 0) return "held";
        String s = StewardFight.style(melee, ranged, moved);
        return s;
    }

    /**
     * The call {@code wave} (1-3) of hold {@code hold} (1-3) with {@code n} figures, answering {@code prior}
     * (the profiles of the earlier holds, in order). {@code metBulwark}: whether a Bulwark has been seen in this world.
     */
    public static Plan compose(int hold, int wave, int n, List<String> prior, boolean metBulwark) {
        List<SquadKind> kinds = new ArrayList<>();
        for (int k = 0; k < n; k++) kinds.add(k == 2 ? SquadKind.GUNNER : SquadKind.BRAWLER);
        int roof = 0;
        boolean split = false;
        if (hold <= 1 || prior.isEmpty()) {
            if (wave == 2) put(kinds, SquadKind.LINEMAN, 1);   // the first hold teaches the Lineman
            if (wave >= 3) put(kinds, SquadKind.BULWARK, 1);
            return new Plan(kinds, 0, false);
        }
        List<String> answers = hold == 2 ? prior.subList(0, 1) : prior.subList(0, Math.min(2, prior.size()));
        for (String a : answers) {
            switch (a) {
                case "melee" -> {
                    int g = wave == 1 ? 2 : 1;
                    put(kinds, SquadKind.GUNNER, g);
                    roof += g;
                }
                case "ranged" -> put(kinds, SquadKind.BULWARK, wave >= 3 ? 2 : 1);
                case "mobile", "held" -> put(kinds, SquadKind.LINEMAN, 1);
                case "team" -> { split = true; put(kinds, SquadKind.LINEMAN, 1); }
                case "engineer" -> { put(kinds, SquadKind.LINEMAN, 1); put(kinds, SquadKind.BULWARK, 1); }
                default -> { }
            }
        }
        if (hold >= 3 && wave >= 3 && !metBulwark && !kinds.contains(SquadKind.BULWARK)) put(kinds, SquadKind.BULWARK, 1);
        return new Plan(kinds, Math.min(roof, count(kinds, SquadKind.GUNNER)), split);
    }

    /** Turns {@code count} brawlers into {@code kind}, front first (the answer leads), adding figures when none are left. */
    private static void put(List<SquadKind> kinds, SquadKind kind, int count) {
        for (int c = 0; c < count; c++) {
            int at = kinds.indexOf(SquadKind.BRAWLER);
            if (kind == SquadKind.GUNNER && at < 0) at = -1;
            if (at >= 0) {
                kinds.remove(at);
                kinds.add(0, kind);
            } else if (kinds.size() < MAX) {
                kinds.add(0, kind);
            }
        }
    }

    private static int count(List<SquadKind> kinds, SquadKind kind) {
        return (int) kinds.stream().filter(k -> k == kind).count();
    }

    /** The profiles stored so far, in cut order. */
    public static List<String> profiles(ServerLevel level) {
        AllClearState st = AllClearState.get(level);
        List<String> out = new ArrayList<>();
        for (int n = 1; n <= FacilityDefenses.RELAYS; n++) {
            String found = null;
            for (String k : st.keysStarting(KEY + n + ":")) found = k.substring((KEY + n + ":").length());
            if (found == null) break;
            out.add(found);
        }
        return out;
    }

    public static void store(ServerLevel level, int n, String profile) {
        AllClearState st = AllClearState.get(level);
        for (String k : st.keysStarting(KEY + n + ":")) st.forgetOnce(k);
        st.firstTime(KEY + n + ":" + profile);
    }

    public static void clear(ServerLevel level) {
        AllClearState st = AllClearState.get(level);
        for (String k : st.keysStarting(KEY)) st.forgetOnce(k);
    }

    /** The last stored profile, or empty. */
    public static String last(ServerLevel level) {
        List<String> p = profiles(level);
        return p.isEmpty() ? "" : p.get(p.size() - 1);
    }
}
