package com.tmac2k.allclear.sky;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Dev commands for CANOPY, merged into the mod's own {@code /allclear} root: {@code /allclear goto canopy},
 * {@code /allclear canopy room <name>} and {@code /allclear canopy <state>}.
 */
public final class CanopyCommands {
    private CanopyCommands() {}

    /** Where to stand to look at each room: x, y, z (station frame), yaw, pitch. */
    static final Map<String, float[]> ROOMS = new LinkedHashMap<>();

    static {
        ROOMS.put("deck", new float[]{60, 9, 0, 90, 0});
        ROOMS.put("lockers", new float[]{7, 9, 0, -90, 5});
        ROOMS.put("concourse", new float[]{14, 1, 9, 125, 0});
        ROOMS.put("control", new float[]{-7, 9, 0, 90, 5});
        ROOMS.put("archive", new float[]{0, 17, -14, 0, 5});
        ROOMS.put("core", new float[]{0, 25, -16, 0, 0});
        ROOMS.put("core_south", new float[]{-8, 25, 8, -60, 0});
        ROOMS.put("console", new float[]{0, 25, -12, 0, 12});
        ROOMS.put("corrections", new float[]{-8, 9, -11, 90, 10});
        ROOMS.put("tube", new float[]{0, 25, 9, 180, -5});
        ROOMS.put("repeater", new float[]{3, 25, -12, -90, 15});
        ROOMS.put("postboxes", new float[]{0, 17, 15, 0, 0});
        ROOMS.put("reactors", new float[]{144, 1, 10, -60, 0});
        ROOMS.put("kitchen", new float[]{-10, 1, 140, -30, 5});
        ROOMS.put("bay6", bay(5));
        ROOMS.put("lab_centre", new float[]{-5, 33, -5, -45, 10});
        ROOMS.put("greeter", new float[]{46, 9, 2, 75, 0});
        ROOMS.put("hatch", new float[]{9, 9, 0, -80, 0});
        ROOMS.put("splice_west", new float[]{-6, 25, -6, 90, -10});
        ROOMS.put("timing", new float[]{0, 33, 12, 180, 0});
        ROOMS.put("spoke", new float[]{30, 1, 2, -90, 0});
        ROOMS.put("stop", new float[]{104, 1, 0, -90, 0});
        ROOMS.put("ring", new float[]{121, 1, 20, 0, 0});
        ROOMS.put("power", new float[]{130, 1, -6, -75, 0});
        ROOMS.put("breakers", new float[]{147, 1, 0, -90, 0});
        ROOMS.put("commons", new float[]{6, 1, 130, -15, 5});
        ROOMS.put("quarters", new float[]{-129, 1, 0, 90, 0});
        ROOMS.put("bunk", new float[]{-128, 1, 6, 25, 12});
        ROOMS.put("garden", new float[]{0, 1, -129, 180, 0});
        ROOMS.put("bay", bay(0));
        ROOMS.put("bay4", bay(3));
        ROOMS.put("numeral", new float[]{117.5F, 1, 30, 0, 35});
        ROOMS.put("glyph", new float[]{114, 1, 0, -90, 35});
        ROOMS.put("gate", new float[]{11, 1, 0, -90, 25});
        ROOMS.put("plan", new float[]{0, 1, 16, 180, 35});
        ROOMS.put("table", new float[]{0, 1, 137, -45, 10});
        ROOMS.put("clock", new float[]{-2, 33, -9, 160, 5});
        ROOMS.put("stairs", new float[]{8, 1, -10, -90, -20});
        ROOMS.put("outside", new float[]{150, 70, 150, 135, 22});
        ROOMS.put("above", new float[]{40, 120, 0, 90, 75});
        ROOMS.put("mast", new float[]{60, 30, 30, 117, -5});
        ROOMS.put("under", new float[]{90, -30, 60, 124, -25});
        ROOMS.put("ground", new float[]{520, -170, 0, 90, -18});
    }

    /** Just inside a bay's mouth, beside its pylon, looking out across it. */
    private static float[] bay(int k) {
        double a = Math.toRadians(22.5 + 45 * k), t = 5;
        return new float[]{(float) (Math.cos(a) * 124 - Math.sin(a) * t), 1, (float) (Math.sin(a) * 124 + Math.cos(a) * t),
                (float) Math.toDegrees(Math.atan2(-Math.cos(a), Math.sin(a))) - 25, 8};
    }

    static final String[] STATES = {"pristine", "dark", "refused", "accepted", "alarm", "breach", "sealed", "relit", "timed",
            "destroy", "fight", "leave", "amend", "cure", "clear_ending"};

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("allclear")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("goto").then(Commands.literal("canopy").executes(ctx -> go(ctx.getSource().getPlayerOrException(), "deck"))))
                .then(Commands.literal("canopy")
                        .then(Commands.literal("room").then(Commands.argument("room", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(ROOMS.keySet(), b))
                                .executes(ctx -> go(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "room")))))
                        .then(Commands.literal("story").then(Commands.argument("step", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CanopyStory.STEPS, b))
                                .executes(ctx -> CanopyStory.dev(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "step")) ? 1 : 0)))
                        .then(Commands.argument("state", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(STATES, b))
                                .executes(ctx -> state(ctx.getSource().getLevel().getServer().overworld(), ctx.getSource().getPlayer(), StringArgumentType.getString(ctx, "state"))))));
    }

    public static int go(ServerPlayer p, String room) {
        ServerLevel level = p.server.overworld();
        BlockPos o = Canopy.origin(p.server);
        float[] at = ROOMS.get(room);
        if (o == null || at == null) return 0;
        Canopy.drawNow(level);
        p.teleportTo(level, o.getX() + at[0] + 0.5, o.getY() + at[1], o.getZ() + at[2] + 0.5, at[3], at[4]);
        return 1;
    }

    /** What a click in chat runs: no permission needed, and each checks that the player is where it makes sense. */
    static void registerAnswers(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("canopyanswer")
                .then(Commands.literal("accept").executes(ctx -> CanopyStory.answer(ctx.getSource().getPlayerOrException(), true) ? 1 : 0))
                .then(Commands.literal("refuse").executes(ctx -> CanopyStory.answer(ctx.getSource().getPlayerOrException(), false) ? 1 : 0)));
        event.getDispatcher().register(Commands.literal("canopyspool")
                .then(Commands.argument("spool", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 8)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    return CanopyStory.toggle(p.server.overworld(), Canopy.Data.get(p.server), p, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "spool") - 1) ? 1 : 0;
                })));
    }

    static int state(ServerLevel level, ServerPlayer p, String state) {
        Canopy.Data d = Canopy.Data.get(level.getServer());
        if (d.origin == null) return 0;
        long lights = CanopyStation.SECTORS | CanopyStation.HUB_POWER;
        switch (state) {
            case "pristine" -> { d.bits = CanopyStation.PRISTINE; d.ending = ""; }
            case "dark" -> d.bits &= ~(lights | CanopyStation.PYLONS | CanopyStation.EXTERIOR);
            case "refused" -> d.bits = d.bits & ~(CanopyStation.PYLONS | CanopyStation.EXTERIOR) | CanopyStation.AMBER;
            case "accepted" -> d.bits |= CanopyStation.EXTERIOR | CanopyStation.AMBER | lights;
            case "alarm" -> d.bits ^= CanopyStation.ALARM;
            case "breach" -> d.bits |= 3L << CanopyStation.OUTER_BIT;
            case "sealed" -> d.bits &= ~(3L << CanopyStation.OUTER_BIT);
            case "relit" -> { Canopy.relight(level, 0); return 1; }
            case "timed" -> d.bits = d.bits & ~(0x1FFL << CanopyStation.PHASE_SHIFT) | (2L << CanopyStation.PHASE_SHIFT + 3) | (4L << CanopyStation.PHASE_SHIFT + 6) | CanopyStation.TIMED;
            case "destroy", "fight", "leave", "amend", "cure" -> { if (p == null) return 0; Canopy.ending(p, state); return 1; }
            case "clear_ending" -> d.ending = "";
            default -> { return 0; }
        }
        d.setDirty();
        Canopy.tellSky(level.getServer());
        Canopy.refresh(level);
        return 1;
    }
}
