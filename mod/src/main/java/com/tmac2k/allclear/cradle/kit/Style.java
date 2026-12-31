package com.tmac2k.allclear.cradle.kit;

/**
 * What a part of the lab is made of. {@code face} is the wall you see most, {@code alt} its second panel, {@code rib} what
 * holds it up, {@code base} the kick plate, {@code back} the bottom of a recess, {@code colour} the level's own colour.
 */
public record Style(String face, String alt, String rib, String base, String back, String colour, String slab, String stairs,
                    String walk, String work, String edge, String bars) {
    /** Level 1, and the terrace's working buildings: white plate, dark steel, orange. */
    public static final Style WORKS = new Style("allclear:hull_plate|minecraft:white_concrete", "chipped:pegged_white_concrete|minecraft:white_concrete", "create:industrial_iron_block|minecraft:gray_concrete",
            "allclear:hull_plate_dark", "allclear:black_glossy_panel", "allclear:hull_plate_orange", "allclear:hull_plate_dark_slab", "allclear:hull_plate_dark_stairs",
            "minecraft:light_gray_concrete", "minecraft:polished_andesite", "allclear:hull_plate_dark", "createdeco:industrial_iron_bars|minecraft:iron_bars");
    /** The Hot Level: tiles that wash down, and yellow. */
    public static final Style HOT = new Style("minecraft:quartz_bricks", "minecraft:yellow_concrete", "allclear:hull_plate_dark", "minecraft:gray_concrete", "minecraft:light_gray_concrete", "minecraft:yellow_concrete",
            "minecraft:quartz_slab", "minecraft:quartz_stairs", "minecraft:white_concrete", "minecraft:smooth_stone", "minecraft:gray_concrete", "chipped:railed_iron_bars|minecraft:iron_bars");
    /** The Deep Level: rock, brick and heavy steel. */
    public static final Style DEEP = new Style("createdeco:dusk_bricks|minecraft:deepslate_bricks", "minecraft:polished_deepslate", "create:industrial_iron_block|minecraft:gray_concrete", "minecraft:deepslate_tiles", "minecraft:cobbled_deepslate",
            "allclear:hull_plate_orange", "minecraft:polished_deepslate_slab", "minecraft:polished_deepslate_stairs", "minecraft:smooth_basalt", "minecraft:deepslate_tiles", "minecraft:gravel", "minecraft:iron_bars");
    /** Where people lived: the ship's cabins, only kinder. White plate, orange ribs, dark steel; the warmth is in the cloth and the lamps, never in timber. */
    public static final Style HOME = new Style("allclear:hull_plate|minecraft:white_concrete", "createdeco:iron_sheet_metal|minecraft:white_concrete", "allclear:hull_plate_orange|minecraft:orange_concrete", "allclear:hull_plate_dark", "minecraft:light_gray_concrete", "allclear:hull_plate_orange",
            "allclear:hull_plate_dark_slab", "allclear:hull_plate_dark_stairs", "minecraft:light_gray_concrete", "minecraft:gray_concrete", "allclear:hull_plate_dark", "createdeco:industrial_iron_bars|minecraft:iron_bars");
    /** Clean rooms: all white, thin lines. */
    public static final Style CLEAN = new Style("minecraft:smooth_quartz", "minecraft:white_concrete", "allclear:hull_plate|minecraft:white_concrete", "minecraft:light_gray_concrete", "minecraft:chiseled_quartz_block", "allclear:hull_plate_orange",
            "minecraft:smooth_quartz_slab", "minecraft:smooth_quartz_stairs", "minecraft:smooth_quartz", "minecraft:white_concrete", "minecraft:light_gray_concrete", "minecraft:iron_bars");
}
