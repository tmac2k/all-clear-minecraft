package com.tmac2k.allclear.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.skiff.SkiffPilot;
import com.tmac2k.allclear.world.WorldEvents;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.design.PilgrimRefit;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * Dev: {@code /allclear pilgrim box|strip|glue|assemble|bodies}, the calibration steps for making the Pilgrim
 * fly (docs/lander-flight-analysis.md). {@code strip} is destructive: test worlds only.
 */
final class PilgrimCommand {
    private PilgrimCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("pilgrim")
                .then(Commands.literal("box").executes(PilgrimCommand::box))
                .then(Commands.literal("strip").executes(PilgrimCommand::strip))
                .then(Commands.literal("glue").executes(PilgrimCommand::glue))
                .then(Commands.literal("assemble").executes(PilgrimCommand::assemble))
                .then(Commands.literal("bodies").executes(PilgrimCommand::bodies));
    }

    private static BuildPiece piece(CommandContext<CommandSourceStack> ctx) {
        return WorldEvents.crashPiece(ctx.getSource().getLevel());
    }

    private static int box(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        ServerLevel level = ctx.getSource().getLevel();
        say(ctx, "crash site at " + p.origin().toShortString() + ", turned " + p.rot() + "; ship box " + PilgrimRefit.box(p.origin(), p.rot()));
        return say(ctx, PilgrimRefit.blocks(level, p.origin(), p.rot()) + " non-air blocks in the box");
    }

    private static int strip(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        ServerLevel level = ctx.getSource().getLevel();
        int cleared = PilgrimRefit.strip(level, p.origin(), p.rot());
        say(ctx, "cleared " + cleared + " blocks of earth, plants and water from the ship's box");
        return say(ctx, PilgrimRefit.blocks(level, p.origin(), p.rot()) + " blocks left to lift");
    }

    private static int glue(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        if (!PilgrimRefit.glue(ctx.getSource().getLevel(), p.origin(), p.rot())) return say(ctx, "no Create Aeronautics in this pack") - 1;
        return say(ctx, "glued; assembler at " + PilgrimRefit.assemblerAt(p.origin(), p.rot()).toShortString());
    }

    private static int assemble(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        var be = ctx.getSource().getLevel().getBlockEntity(PilgrimRefit.assemblerAt(p.origin(), p.rot()));
        if (be == null) return say(ctx, "no physics assembler on the cabin deck (glue first, or already assembled)") - 1;
        try {
            be.getClass().getMethod("assembleOrDisassemble").invoke(be);
            Object failure = be.getClass().getMethod("getLastAssemblyException").invoke(be);
            return say(ctx, failure == null ? "assembled" : "assembly failed: " + failure);
        } catch (ReflectiveOperationException e) {
            return say(ctx, "could not pull the assembler: " + e) - 1;
        }
    }

    /** Mass, centre of mass and bounds of every physics body (the skiff is one, once flown). */
    private static int bodies(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        try {
            var subs = SkiffPilot.subLevels(level);
            if (subs.isEmpty()) return say(ctx, "no physics bodies") - 1;
            for (Object sub : subs) {
                Object mass = SkiffPilot.call(sub, "getMassTracker");
                say(ctx, String.format(java.util.Locale.ROOT, "body: mass %.2f centre %s", (double) SkiffPilot.call(mass, "getMass"),
                        SkiffPilot.call(mass, "getCenterOfMass")));
                say(ctx, "  bounds " + SkiffPilot.call(sub, "boundingBox") + " pose " + SkiffPilot.call(sub, "logicalPose"));
            }
            return subs.size();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return say(ctx, "could not read the physics bodies: " + e) - 1;
        }
    }

    private static int say(CommandContext<CommandSourceStack> ctx, String line) {
        AllClear.LOGGER.info("[PILGRIM] {}", line);
        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
