package com.tmac2k.allclear.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.skiff.SkiffPilot;
import com.tmac2k.allclear.world.WorldEvents;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.design.PilgrimRefit;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Dev: the Pilgrim's flight (docs/lander-flight-analysis.md).
 * <ul>
 *   <li>{@code box | strip | glue | assemble}: stage 0, lifting the wreck as it lies to weigh it ({@code strip} is
 *       destructive: test worlds only);</li>
 *   <li>{@code survey}: what the refit would lift, and how many keels it takes; {@code refit}: refits her now,
 *       without the keels a player would hand over;</li>
 *   <li>{@code bodies}: every physics body's mass, centre and pose;</li>
 *   <li>{@code throttle <channel> <0-15>} and {@code key <key> <down|up>}: flying her without hands.</li>
 * </ul>
 * Once assembled her blocks live in a Sable plot far away; they are found from the assembler's offset, as the
 * skiff's are.
 */
final class PilgrimCommand {
    private PilgrimCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("pilgrim")
                .then(Commands.literal("box").executes(PilgrimCommand::box))
                .then(Commands.literal("strip").executes(PilgrimCommand::strip))
                .then(Commands.literal("glue").executes(PilgrimCommand::glue))
                .then(Commands.literal("assemble").executes(PilgrimCommand::assemble))
                .then(Commands.literal("survey").executes(PilgrimCommand::survey))
                .then(Commands.literal("refit").executes(PilgrimCommand::refit))
                .then(Commands.literal("bodies").executes(PilgrimCommand::bodies))
                .then(Commands.literal("thrusters").executes(PilgrimCommand::thrusters))
                .then(Commands.literal("key")
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(KEYS.keySet(), b))
                                .then(Commands.literal("down").executes(c -> key(c, true)))
                                .then(Commands.literal("up").executes(c -> key(c, false)))))
                .then(Commands.literal("throttle")
                        .then(Commands.argument("channel", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(PilgrimRefit.Channel.values()).map(ch -> ch.name().toLowerCase(Locale.ROOT)), b))
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, 15)).executes(PilgrimCommand::throttle))));
    }

    private static BuildPiece piece(CommandContext<CommandSourceStack> ctx) {
        return WorldEvents.crashPiece(ctx.getSource().getLevel());
    }

    private static int box(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        ServerLevel level = ctx.getSource().getLevel();
        say(ctx, "crash site at " + p.origin().toShortString() + ", turned " + p.rot() + "; wreck box " + PilgrimRefit.box(p.origin(), p.rot()));
        return say(ctx, PilgrimRefit.blocks(level, PilgrimRefit.box(p.origin(), p.rot())) + " non-air blocks in the box");
    }

    private static int strip(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        ServerLevel level = ctx.getSource().getLevel();
        int cleared = PilgrimRefit.strip(level, p.origin(), p.rot());
        say(ctx, "cleared " + cleared + " blocks of earth, plants and water from the wreck's box");
        return say(ctx, PilgrimRefit.blocks(level, PilgrimRefit.box(p.origin(), p.rot())) + " blocks left to lift");
    }

    private static int glue(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        if (!PilgrimRefit.glueAsIs(ctx.getSource().getLevel(), p.origin(), p.rot())) return say(ctx, "no Create Aeronautics in this pack") - 1;
        return say(ctx, "glued as it lies; assembler at " + PilgrimRefit.calibrationAssemblerAt(p.origin(), p.rot()).toShortString());
    }

    private static int survey(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        var s = PilgrimRefit.survey(ctx.getSource().getLevel(), p.origin(), p.rot());
        return say(ctx, String.format(Locale.ROOT, "survey: %d blocks, about %.0f mass with the refit, centre at x %.1f, sy %.1f; %d keels",
                s.blocks(), s.mass(), s.comX(), s.comSy(), s.keels()));
    }

    private static int refit(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        var r = PilgrimRefit.refit(ctx.getSource().getLevel(), p.origin(), p.rot());
        if (!r.ok()) return say(ctx, "refit failed: " + r.message()) - 1;
        return say(ctx, String.format(Locale.ROOT, "refitted: %d blocks moved, about %.0f mass, centre at x %.1f, %d keels; assembler at %s",
                r.moved(), r.mass(), r.comX(), r.keels(), PilgrimRefit.assemblerAt(p.origin(), p.rot()).toShortString()));
    }

    /** The refitted ship's assembler, or the calibration one, wherever it now is; null if neither. */
    @Nullable
    private static BlockEntity assembler(ServerLevel level, BuildPiece p) {
        BlockPos tw = typewriter(level, p);
        if (tw != null) {
            BlockPos shift = tw.subtract(PilgrimRefit.typewriterAt(p.origin(), p.rot()));
            BlockEntity be = level.getBlockEntity(PilgrimRefit.assemblerAt(p.origin(), p.rot()).offset(shift));
            if (be != null) return be;
        }
        BlockPos calibration = PilgrimRefit.calibrationAssemblerAt(p.origin(), p.rot());
        return id(level, calibration).equals("simulated:physics_assembler") ? level.getBlockEntity(calibration) : null;
    }

    private static int assemble(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        BlockEntity be = assembler(ctx.getSource().getLevel(), p);
        if (be == null) return say(ctx, "no physics assembler on the Pilgrim (refit or glue first)") - 1;
        try {
            be.getClass().getMethod("assembleOrDisassemble").invoke(be);
            Object failure = be.getClass().getMethod("getLastAssemblyException").invoke(be);
            return say(ctx, failure == null ? "assembler pulled" : "assembly failed: " + failure);
        } catch (ReflectiveOperationException e) {
            return say(ctx, "could not pull the assembler: " + e) - 1;
        }
    }

    /**
     * Where a block of the parked ship is now: the same place while parked, or the matching block in the plot
     * of the physics body holding her (searched by the kind of block at {@code built} before she flew).
     */
    @Nullable
    static BlockPos find(ServerLevel level, BlockPos built, String block) {
        if (id(level, built).equals(block)) return built;
        try {
            for (Object sub : SkiffPilot.subLevels(level)) {
                Object box = SkiffPilot.call(SkiffPilot.call(sub, "getPlot"), "getBoundingBox");
                int x0 = (int) SkiffPilot.call(box, "minX"), y0 = (int) SkiffPilot.call(box, "minY"), z0 = (int) SkiffPilot.call(box, "minZ");
                int x1 = (int) SkiffPilot.call(box, "maxX"), y1 = (int) SkiffPilot.call(box, "maxY"), z1 = (int) SkiffPilot.call(box, "maxZ");
                if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > 400_000) continue;
                for (BlockPos q : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1))
                    if (id(level, q).equals(block) && pilgrimTypewriter(level, q, block)) return q.immutable();
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("[PILGRIM] could not search the physics plots", e);
        }
        return null;
    }

    /** For a typewriter, true only if it's the Pilgrim's (its keys on her band); anything else passes. */
    private static boolean pilgrimTypewriter(ServerLevel level, BlockPos q, String block) {
        if (!block.equals("simulated:linked_typewriter")) return true;
        return SkiffPilot.profileOf(level, q) == SkiffPilot.Profile.PILGRIM;
    }

    private static String id(ServerLevel level, BlockPos p) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString();
    }

    /** The Pilgrim's typewriter, parked or flying. */
    @Nullable
    private static BlockPos typewriter(ServerLevel level, BuildPiece p) {
        return find(level, PilgrimRefit.typewriterAt(p.origin(), p.rot()), "simulated:linked_typewriter");
    }

    /** Mass, centre of mass and bounds of every physics body (the skiff is one, once flown). */
    private static int bodies(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        try {
            var subs = SkiffPilot.subLevels(level);
            if (subs.isEmpty()) return say(ctx, "no physics bodies") - 1;
            for (Object sub : subs) {
                Object mass = SkiffPilot.call(sub, "getMassTracker");
                say(ctx, String.format(Locale.ROOT, "body: mass %.2f centre %s", (double) SkiffPilot.call(mass, "getMass"),
                        SkiffPilot.call(mass, "getCenterOfMass")));
                say(ctx, "  pose " + SkiffPilot.call(sub, "logicalPose"));
                say(ctx, "  velocity " + sub.getClass().getField("latestLinearVelocity").get(sub)
                        + " spin " + sub.getClass().getField("latestAngularVelocity").get(sub));
            }
            return subs.size();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return say(ctx, "could not read the physics bodies: " + e) - 1;
        }
    }

    private static final java.util.Map<String, Integer> KEYS = java.util.Map.of("w", SkiffPilot.W, "s", SkiffPilot.S, "a", SkiffPilot.A,
            "d", SkiffPilot.D, "space", SkiffPilot.SPACE, "ctrl", SkiffPilot.CTRL, "x", SkiffPilot.X);

    private static int key(CommandContext<CommandSourceStack> ctx, boolean down) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        Integer code = KEYS.get(StringArgumentType.getString(ctx, "key").toLowerCase(Locale.ROOT));
        if (code == null) return say(ctx, "keys: " + KEYS.keySet()) - 1;
        BlockPos at = typewriter(level, p);
        BlockEntity be = at == null ? null : level.getBlockEntity(at);
        if (be == null) return say(ctx, "no Pilgrim typewriter found") - 1;
        try {
            be.getClass().getMethod(down ? "pressKey" : "releaseKey", int.class).invoke(be, code);
            SkiffPilot.force(level, at);
            return say(ctx, "key " + code + (down ? " down" : " up"));
        } catch (ReflectiveOperationException ex) {
            return say(ctx, "could not work the typewriter: " + ex) - 1;
        }
    }

    /** Sets one of her throttles directly. The lever positions follow the dash: from the typewriter. */
    private static int throttle(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        PilgrimRefit.Channel ch;
        try {
            ch = PilgrimRefit.Channel.valueOf(StringArgumentType.getString(ctx, "channel").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return say(ctx, "no such channel") - 1;
        }
        int power = IntegerArgumentType.getInteger(ctx, "level");
        BlockPos at = typewriter(level, p);
        if (at == null) return say(ctx, "no Pilgrim typewriter found") - 1;
        BlockPos builtTw = PilgrimRefit.typewriterAt(p.origin(), p.rot());
        BlockPos shift = at.subtract(builtTw);
        BlockPos lever = PilgrimRefit.leverAt(p.origin(), p.rot(), ch);
        if (lever == null) return say(ctx, "no lever for " + ch) - 1;
        BlockEntity be = level.getBlockEntity(lever.offset(shift));
        if (be == null) return say(ctx, "no " + ch + " throttle at " + lever.offset(shift).toShortString()) - 1;
        try {
            be.getClass().getMethod("setSignal", int.class).invoke(be, power);
            return say(ctx, ch + " throttle at " + power);
        } catch (ReflectiveOperationException ex) {
            return say(ctx, "could not move the throttle: " + ex) - 1;
        }
    }

    /** Every thruster in her body: where, facing, signal, fuel and how clear its exhaust is (thrust scales with it). */
    private static int thrusters(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        int n = 0;
        try {
            for (Object sub : SkiffPilot.subLevels(level)) {
                Object box = SkiffPilot.call(SkiffPilot.call(sub, "getPlot"), "getBoundingBox");
                int x0 = (int) SkiffPilot.call(box, "minX"), y0 = (int) SkiffPilot.call(box, "minY"), z0 = (int) SkiffPilot.call(box, "minZ");
                int x1 = (int) SkiffPilot.call(box, "maxX"), y1 = (int) SkiffPilot.call(box, "maxY"), z1 = (int) SkiffPilot.call(box, "maxZ");
                if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > 400_000) continue;
                for (BlockPos q : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
                    if (!id(level, q).equals("createpropulsion:thruster")) continue;
                    BlockEntity be = level.getBlockEntity(q);
                    String clear = "?";
                    try {
                        clear = be.getClass().getMethod("getEmptyBlocks").invoke(be) + "/" + be.getClass().getMethod("getUnobstructedBlocks").invoke(be);
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                    var tank = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, q, null);
                    String fuel = tank == null || tank.getTanks() == 0 ? "no tank" : tank.getFluidInTank(0).getAmount() + " mB";
                    say(ctx, String.format(Locale.ROOT, "thruster %s facing %s signal %d fuel %s clear %s", q.subtract(new BlockPos(x0, y0, z0)).toShortString(),
                            level.getBlockState(q).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING),
                            level.getBestNeighborSignal(q), fuel, clear));
                    n++;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return say(ctx, "could not list her thrusters: " + e) - 1;
        }
        return say(ctx, n + " thrusters");
    }

    private static int say(CommandContext<CommandSourceStack> ctx, String line) {
        AllClear.LOGGER.info("[PILGRIM] {}", line);
        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
