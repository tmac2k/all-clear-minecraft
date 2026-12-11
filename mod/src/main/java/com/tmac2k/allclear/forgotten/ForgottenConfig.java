package com.tmac2k.allclear.forgotten;

import net.neoforged.neoforge.common.ModConfigSpec;

/** allclear-common.toml, section "forgotten" (docs/forgotten-spec.md section 10). */
public final class ForgottenConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.IntValue MAX_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue SPAWN_CHANCE;
    public static final ModConfigSpec.IntValue GROUP_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue FIRST_DAY;
    public static final ModConfigSpec.IntValue SPOT_RANGE;
    public static final ModConfigSpec.IntValue CREEP_RANGE;
    public static final ModConfigSpec.IntValue MAX_STACK_TAKEN;
    public static final ModConfigSpec.BooleanValue STEAL_VEHICLES;
    public static final ModConfigSpec.BooleanValue STEAL_AIRCRAFT;
    public static final ModConfigSpec.BooleanValue NIGHT_RAIDS;
    public static final ModConfigSpec.DoubleValue NIGHT_RAID_CHANCE;
    public static final ModConfigSpec.IntValue NIGHT_MAX_NEAR_SHIP;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("The Forgotten: masked scavengers who scatter when seen, creep through open doors to take",
                "something from a chest, and leave in any vehicle they can take: a fuelled aircraft, a loose boat or horse.").push("forgotten");
        ENABLED = b.comment("Spawn the Forgotten at all.").define("enabled", true);
        MAX_PER_PLAYER = b.comment("Most Forgotten within 96 blocks of any one player.").defineInRange("maxPerPlayer", 4, 0, 16);
        SPAWN_CHANCE = b.comment("Chance per player, every 10 seconds of daytime, that a group shows up.")
                .defineInRange("spawnChance", 0.06, 0.0, 1.0);
        GROUP_COOLDOWN_SECONDS = b.comment("Seconds after a group shows up before the next one can, per player.")
                .defineInRange("groupCooldownSeconds", 360, 0, 3600);
        FIRST_DAY = b.comment("The first in-game day they can appear (0 = the first day; 1 = after the first night).")
                .defineInRange("firstDay", 1, 0, 100);
        SPOT_RANGE = b.comment("How far they notice a player who is looking their way.").defineInRange("spotRange", 24, 4, 64);
        CREEP_RANGE = b.comment("How far they look for a container to rummage in.").defineInRange("creepRange", 32, 4, 64);
        MAX_STACK_TAKEN = b.comment("Most of one stackable item taken per visit.").defineInRange("maxStackTaken", 8, 1, 64);
        STEAL_VEHICLES = b.comment("Leave in boats that aren't tied up and on tamed, saddled horses that aren't tied up.").define("stealVehicles", true);
        STEAL_AIRCRAFT = b.comment("Fly away in Immersive Aircraft (the Kestrel included) left with fuel in the boiler.").define("stealAircraft", true);
        NIGHT_RAIDS = b.comment("At night, groups creep up on the Pilgrim's wreck while a player is near it, circle it, and one or two",
                "slip inside to take something before they all run.").define("nightRaids", true);
        NIGHT_RAID_CHANCE = b.comment("Chance per player near the wreck, every 10 seconds of night, that a raiding group shows up.")
                .defineInRange("nightRaidChance", 0.35, 0.0, 1.0);
        NIGHT_MAX_NEAR_SHIP = b.comment("Most Forgotten round the wreck at night.").defineInRange("nightMaxNearShip", 8, 0, 24);
        b.pop();
        SPEC = b.build();
    }

    private ForgottenConfig() {}

    /** Values read safely: game tests and early ticks can run before the config file loads. */
    static boolean on(ModConfigSpec.BooleanValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    static int i(ModConfigSpec.IntValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    static double d(ModConfigSpec.DoubleValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static boolean enabled() { return on(ENABLED); }
    public static int maxPerPlayer() { return i(MAX_PER_PLAYER); }
    public static double spawnChance() { return d(SPAWN_CHANCE); }
    public static int groupCooldownTicks() { return i(GROUP_COOLDOWN_SECONDS) * 20; }
    public static int firstDay() { return i(FIRST_DAY); }
    public static int spotRange() { return i(SPOT_RANGE); }
    public static int creepRange() { return i(CREEP_RANGE); }
    public static int maxStackTaken() { return i(MAX_STACK_TAKEN); }
    public static boolean stealVehicles() { return on(STEAL_VEHICLES); }
    public static boolean stealAircraft() { return on(STEAL_AIRCRAFT); }
    public static boolean nightRaids() { return on(NIGHT_RAIDS); }
    public static double nightRaidChance() { return d(NIGHT_RAID_CHANCE); }
    public static int nightMaxNearShip() { return i(NIGHT_MAX_NEAR_SHIP); }
}
