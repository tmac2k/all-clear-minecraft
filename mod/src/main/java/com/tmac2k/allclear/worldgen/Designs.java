package com.tmac2k.allclear.worldgen;

import com.tmac2k.allclear.worldgen.design.CrashSite;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** Every {@link Design}, by the name a {@link BuildPiece} saves. */
public final class Designs {
    private static final Map<String, Design> DESIGNS = new HashMap<>();

    static {
        DESIGNS.put("crash_site", new CrashSite());
        DESIGNS.put("scout_lander", new com.tmac2k.allclear.worldgen.design.ScoutLander());
        DESIGNS.put("ruin", new com.tmac2k.allclear.worldgen.design.Ruins());
        DESIGNS.put("road", new com.tmac2k.allclear.worldgen.design.Road());
        DESIGNS.put("settlement_ground", new com.tmac2k.allclear.worldgen.design.Settlement.Ground());
        DESIGNS.put("settlement_wall", new com.tmac2k.allclear.worldgen.design.Settlement.Wall());
        DESIGNS.put("settlement_house", new com.tmac2k.allclear.worldgen.design.Settlement.House());
        DESIGNS.put("settlement_hall", new com.tmac2k.allclear.worldgen.design.Settlement.Hall());
        DESIGNS.put("settlement_gardens", new com.tmac2k.allclear.worldgen.design.Settlement.Gardens());
        DESIGNS.put("bunker", new com.tmac2k.allclear.worldgen.design.Bunker());
        DESIGNS.put("waypoint", new com.tmac2k.allclear.worldgen.design.Waypoint());
        DESIGNS.put("lifeboat_field", new com.tmac2k.allclear.worldgen.design.LifeboatField.Field());
        DESIGNS.put("port_state", new com.tmac2k.allclear.worldgen.design.LifeboatField.State());
        DESIGNS.put("facility_exterior", new com.tmac2k.allclear.worldgen.design.Facility.Exterior());
        DESIGNS.put("facility_corridors", new com.tmac2k.allclear.worldgen.design.Facility.Corridors());
        DESIGNS.put("facility_vaults", new com.tmac2k.allclear.worldgen.design.Facility.Vaults());
        DESIGNS.put("facility_wing", new com.tmac2k.allclear.worldgen.design.Facility.Wing());
        DESIGNS.put("facility_halls", new com.tmac2k.allclear.worldgen.design.Facility.Halls());
        DESIGNS.put(com.tmac2k.allclear.worldgen.design.Porchlight.NAME, new com.tmac2k.allclear.worldgen.design.Porchlight());
        DESIGNS.put(com.tmac2k.allclear.worldgen.design.Horizon01.NAME, new com.tmac2k.allclear.worldgen.design.Horizon01());
    }

    private Designs() {}

    @Nullable
    public static Design get(String name) {
        return DESIGNS.get(name);
    }

    public static void register(String name, Design design) {
        DESIGNS.put(name, design);
    }
}
