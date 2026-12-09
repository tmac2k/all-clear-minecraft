package com.tmac2k.allclear.story;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * D8: the Atlas as evidence. Two holds of one region, a broken Choir or a killed Elder each make one piece; sent
 * with the truth, a piece stops STEWARD's counter-forgery for that report. Each is spent once, in a fixed order,
 * per player ({@code EvidenceSpent}). The regions are a mod-side copy of the Atlas's rows (quests/Atlas.java),
 * checked by a game test so the two can't drift.
 */
public final class Evidence {
    public static final String SPENT = "EvidenceSpent";
    public static final String[] ORDER = {"open", "under", "old", "coast", "sky", "choir", "elder"};

    /** Hold (structure key, as in {@code story/hold_<key>}) to Atlas region. */
    public static final Map<String, String> REGIONS = new LinkedHashMap<>();
    static {
        for (String h : new String[] {"keep_kayra", "thornborn_towers", "bandit_towers", "bandit_village", "illager_fort", "illager_campsite", "illager_windmill"}) REGIONS.put(h, "open");
        for (String h : new String[] {"foundry", "mining_complex", "mining_system", "scorched_mines", "mechanical_nest"}) REGIONS.put(h, "under");
        for (String h : new String[] {"monastery", "plague_asylum", "abandoned_temple", "infested_temple", "coliseum", "bathhouse", "kisegi_sanctuary", "jungle_tree_house"}) REGIONS.put(h, "old");
        for (String h : new String[] {"lighthouse", "fishing_hut", "illager_corsair", "illager_galley", "typhon"}) REGIONS.put(h, "coast");
        for (String h : new String[] {"small_blimp", "heavenly_rider", "heavenly_challenger", "heavenly_conqueror"}) REGIONS.put(h, "sky");
    }

    private Evidence() {}

    /** Whether this player holds the piece {@code id} (spent or not). */
    public static boolean has(ServerPlayer p, String id) {
        switch (id) {
            case "choir": return Story.has(p, "choir_broken");
            case "elder": return Story.has(p, "elder_killed");
            default: {
                int n = 0;
                for (var e : REGIONS.entrySet()) if (e.getValue().equals(id) && Story.has(p, "hold_" + e.getKey())) n++;
                return n >= 2;
            }
        }
    }

    static boolean spent(ServerPlayer p, String id) {
        ListTag l = StoryEvents.data(p).getList(SPENT, 8);
        for (int i = 0; i < l.size(); i++) if (l.getString(i).equals(id)) return true;
        return false;
    }

    /** The next unspent piece, or null. */
    @Nullable
    public static String available(ServerPlayer p) {
        for (String id : ORDER) if (!spent(p, id) && has(p, id)) return id;
        return null;
    }

    /** Spends the next piece; null when there's none. */
    @Nullable
    public static String spend(ServerPlayer p) {
        String id = available(p);
        if (id == null) return null;
        CompoundTag d = StoryEvents.data(p);
        ListTag l = d.getList(SPENT, 8);
        l.add(StringTag.valueOf(id));
        d.put(SPENT, l);
        return id;
    }
}
