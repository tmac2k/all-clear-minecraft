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
 *   <li>{@code place}: sets a new, refitted Pilgrim down in her berth, once no other ship is in the way;</li>
 *   <li>{@code reset}: puts the unrefitted wreck back in her berth and forgets the refit, so keels at her console work again;</li>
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
                .then(Commands.literal("doors").executes(PilgrimCommand::doors))
                .then(Commands.literal("survey").executes(PilgrimCommand::survey))
                .then(Commands.literal("station").executes(PilgrimCommand::station))
                .then(Commands.literal("refit").executes(PilgrimCommand::refit))
                .then(Commands.literal("place").executes(PilgrimCommand::place))
                .then(Commands.literal("reset").executes(PilgrimCommand::reset))
                .then(Commands.literal("bodies").executes(PilgrimCommand::bodies))
                .then(Commands.literal("thrusters").executes(PilgrimCommand::thrusters))
                .then(Commands.literal("envelope").executes(PilgrimCommand::envelope))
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

    /** Logs the stores console in her flight deck, block by block (PilgrimStation). */
    private static int station(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        String report = com.tmac2k.allclear.worldgen.design.PilgrimStation.report(ctx.getSource().getLevel(), p.origin(), p.rot());
        com.tmac2k.allclear.AllClear.LOGGER.info(report);
        return say(ctx, "station logged");
    }

    private static int refit(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        var r = PilgrimRefit.refit(ctx.getSource().getLevel(), p.origin(), p.rot());
        if (!r.ok()) return say(ctx, "refit failed: " + r.message()) - 1;
        return say(ctx, String.format(Locale.ROOT, "refitted: %d blocks moved, about %.0f mass, centre at x %.1f, %d keels; assembler at %s",
                r.moved(), r.mass(), r.comX(), r.keels(), PilgrimRefit.assemblerAt(p.origin(), p.rot()).toShortString()));
    }

    /**
     * Sets a new Pilgrim down in her berth at the crash site, refitted and dressed as a new world's is. The berth has to
     * be free of other ships first: a craft flying or standing there as a physics body, or a refitted Pilgrim parked there
     * (an older one, say), is reported and nothing is touched, so the player can fly her clear and run the command again.
     * With the wreck still lying unrefitted, it is refitted in place, which gives the same ship.
     */
    private static int place(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        ServerLevel level = ctx.getSource().getLevel();
        var box = PilgrimRefit.glueBox(p.origin(), p.rot());
        var berth = clearBerth(ctx, p, "place");
        if (berth == null) return -1;
        boolean wreck = berth.hull() >= PilgrimRefit.WRECK_HULL;
        if (wreck) say(ctx, "The wreck still lies in her berth: refitting her where she is.");
        var r = wreck ? PilgrimRefit.refit(level, p.origin(), p.rot()) : PilgrimRefit.place(level, p.origin(), p.rot());
        if (!r.ok()) return say(ctx, "could not place her: " + r.message()) - 1;
        return say(ctx, String.format(Locale.ROOT, "A new Pilgrim stands in her berth at %s: %d blocks, about %.0f mass, %d keels; her assembler is at %s",
                box.getCenter().toShortString(), r.moved(), r.mass(), r.keels(), PilgrimRefit.assemblerAt(p.origin(), p.rot()).toShortString()));
    }

    /**
     * Puts the wreck back in her berth as the crash left her and forgets the world's refit, so Lattice Keels at her
     * console refit her again: for testing the story's refit (in Creative, or after flying her off). The berth has to be
     * clear, as for {@link #place}. A Pilgrim flown off and parked elsewhere stays where she is.
     */
    private static int reset(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        if (clearBerth(ctx, p, "reset") == null) return -1;
        boolean built = PilgrimRefit.reset(ctx.getSource().getLevel(), p.origin(), p.rot());
        say(ctx, built ? "The wreck lies in her berth again, as the crash left her." : "The wreck still lies in her berth: left as she is.");
        return say(ctx, "This world's refit is forgotten: Lattice Keels at her flight console refit her again. Her console is at "
                + PilgrimRefit.box(p.origin(), p.rot()).getCenter().toShortString() + ".");
    }

    /**
     * The berth's survey if nothing stands in the way of {@code verb} (no craft flying or standing there as a physics body,
     * no refitted Pilgrim parked there, nothing much built there); otherwise says what's in the way and returns null.
     */
    @Nullable
    private static PilgrimRefit.Berth clearBerth(CommandContext<CommandSourceStack> ctx, BuildPiece p, String verb) {
        ServerLevel level = ctx.getSource().getLevel();
        var box = PilgrimRefit.glueBox(p.origin(), p.rot());
        String where = "the berth is " + box.getXSpan() + " by " + box.getZSpan() + " blocks round " + box.getCenter().toShortString();
        var bodies = com.tmac2k.allclear.skiff.Berth.bodiesIn(level, box, 3);
        if (bodies == null) {
            say(ctx, "could not check the berth for flying craft: nothing changed");
            return null;
        }
        if (!bodies.isEmpty()) {
            say(ctx, "The berth isn't clear: " + String.join("; ", bodies) + " is in it.");
            say(ctx, "Fly it clear (" + where + "), then run /allclear pilgrim " + verb + " again.");
            return null;
        }
        var berth = PilgrimRefit.surveyBerth(level, p.origin(), p.rot());
        if (berth.machines() > 0) {
            say(ctx, "The berth isn't clear: a refitted Pilgrim is parked in it (" + berth.hull() + " hull blocks, " + berth.machines() + " flight machines).");
            say(ctx, "Take her up, fly her clear of the crater (" + where + ") and park her, then run /allclear pilgrim " + verb + " again.");
            return null;
        }
        if (berth.hull() < PilgrimRefit.WRECK_HULL && berth.other() > 40) {
            say(ctx, "The berth isn't clear: " + berth.other() + " blocks built in it (" + String.join(", ", berth.sample()) + ").");
            say(ctx, "Take them away, then run /allclear pilgrim " + verb + " again.");
            return null;
        }
        return berth;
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
        BlockPos parked = find(level, PilgrimRefit.assemblerAt(p.origin(), p.rot()), "simulated:physics_assembler");
        if (parked != null) return level.getBlockEntity(parked);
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
            if (failure == null) PilgrimRefit.sweepLeftovers(ctx.getSource().getLevel(), p.origin(), p.rot());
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
        // Parked again a little way from where she was built: look round the built spot.
        for (BlockPos q : BlockPos.betweenClosed(built.offset(-12, -6, -12), built.offset(12, 6, 12)))
            if (id(level, q).equals(block) && pilgrimTypewriter(level, q, block)) return q.immutable();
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
                say(ctx, "  plot box " + SkiffPilot.call(SkiffPilot.call(sub, "getPlot"), "getBoundingBox"));
                shipFrame(ctx, level, sub);
                say(ctx, "  velocity " + sub.getClass().getField("latestLinearVelocity").get(sub)
                        + " spin " + sub.getClass().getField("latestAngularVelocity").get(sub));
            }
            return subs.size();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return say(ctx, "could not read the physics bodies: " + e) - 1;
        }
    }

    /** Her centre of mass in the refit's own frame (sx along her, sy up from the base, lz across), from the typewriter's plot position. */
    private static void shipFrame(CommandContext<CommandSourceStack> ctx, ServerLevel level, Object sub) {
        BuildPiece p = piece(ctx);
        if (p == null) return;
        BlockPos tw = typewriter(level, p);
        if (tw == null) return;
        try {
            Object com = SkiffPilot.call(SkiffPilot.call(sub, "logicalPose"), "rotationPoint");
            double cx = (double) com.getClass().getMethod("x").invoke(com) - (tw.getX() + 0.5), cy = (double) com.getClass().getMethod("y").invoke(com) - (tw.getY() + 0.5),
                    cz = (double) com.getClass().getMethod("z").invoke(com) - (tw.getZ() + 0.5);
            BlockPos ax = new BlockPos(1, 0, 0).rotate(p.rot()), az = new BlockPos(0, 0, 1).rotate(p.rot());
            say(ctx, String.format(Locale.ROOT, "  centre in her frame: sx %.2f sy %.2f lz %.2f", PilgrimRefit.TYPEWRITER.getX() + cx * ax.getX() + cz * ax.getZ(),
                    PilgrimRefit.TYPEWRITER.getY() + cy, PilgrimRefit.TYPEWRITER.getZ() + cx * az.getX() + cz * az.getZ()));
            // Where her lift really is, in the same plot space as the centre of mass: keels, belly thrusters.
            double kx = 0, kz = 0, bx = 0, bz = 0; int kn = 0, bn = 0;
            for (BlockPos q : BlockPos.betweenClosed(tw.offset(-70, -25, -40), tw.offset(70, 25, 40))) {
                var st = level.getBlockState(q);
                if (st.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("allclear:lattice_keel")))) { kx += q.getX() + 0.5; kz += q.getZ() + 0.5; kn++; }
                else if (id(level, q).equals("createpropulsion:thruster") && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING) == net.minecraft.core.Direction.UP) { bx += q.getX() + 0.5; bz += q.getZ() + 0.5; bn++; }
            }
            double ox = (double) com.getClass().getMethod("x").invoke(com), oz = (double) com.getClass().getMethod("z").invoke(com);
            say(ctx, String.format(Locale.ROOT, "  lift vs centre (plot x, z): %d keels at %+.2f %+.2f, %d belly at %+.2f %+.2f; plot axis of sx is (%d, %d)",
                    kn, kn == 0 ? 0 : kx / kn - ox, kn == 0 ? 0 : kz / kn - oz, bn, bn == 0 ? 0 : bx / bn - ox, bn == 0 ? 0 : bz / bn - oz, ax.getX(), ax.getZ()));
        } catch (ReflectiveOperationException | RuntimeException e) {
            say(ctx, "  centre in her frame: " + e);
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
            for (Object sub : SkiffPilot.subLevels(level)) SkiffPilot.wake(level, sub);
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

    /** What's left in her flight envelope outside her glue box (anything here can catch her as she rises). */
    private static int envelope(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        ServerLevel level = ctx.getSource().getLevel();
        var g = PilgrimRefit.glueBox(p.origin(), p.rot());
        java.util.Map<String, Integer> ids = new java.util.TreeMap<>();
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(g.minX() - 2, g.minY(), g.minZ() - 2, g.maxX() + 2, g.maxY() + 25, g.maxZ() + 2)) {
            if (g.isInside(q) || level.getBlockState(q).isAir()) continue;
            if (q.getY() < g.minY() + 3 && !(q.getX() >= g.minX() && q.getX() <= g.maxX() && q.getZ() >= g.minZ() && q.getZ() <= g.maxZ())) continue;
            String id = id(level, q);
            if (ids.merge(id, 1, Integer::sum) <= 2) say(ctx, "  " + id + " at " + q.toShortString());
            n++;
        }
        // Left in the world inside her glue box above the ground (after assembly: what she can hit climbing).
        java.util.Map<String, Integer> left = new java.util.TreeMap<>();
        for (BlockPos q : BlockPos.betweenClosed(g.minX(), g.minY() + 3, g.minZ(), g.maxX(), g.maxY(), g.maxZ())) {
            if (level.getBlockState(q).isAir()) continue;
            String id = id(level, q);
            if (left.merge(id, 1, Integer::sum) <= 3) say(ctx, "  left " + id + " at " + q.toShortString());
        }
        left.forEach((k, v) -> say(ctx, String.format(Locale.ROOT, "%5d left %s", v, k)));
        ids.forEach((k, v) -> say(ctx, String.format(Locale.ROOT, "%5d %s", v, k)));
        // Under each belly thruster: what its exhaust meets first.
        for (BlockPos q : BlockPos.betweenClosed(g.minX(), g.minY(), g.minZ(), g.maxX(), g.maxY(), g.maxZ())) {
            var st = level.getBlockState(q);
            if (!id(level, q).equals("createpropulsion:thruster")) continue;
            if (st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING) != net.minecraft.core.Direction.UP) continue;
            StringBuilder sb = new StringBuilder("  belly " + q.toShortString() + ":");
            for (int d = 1; d <= 6; d++) sb.append(" ").append(id(level, q.below(d)).replace("minecraft:", ""));
            say(ctx, sb.toString());
        }
        return say(ctx, n + " blocks in her envelope; glue box " + g);
    }

    /** Every door in her glue box, and anything solid standing in its way (either side, either half). */
    private static int doors(CommandContext<CommandSourceStack> ctx) {
        BuildPiece p = piece(ctx);
        if (p == null) return say(ctx, "no crash site on this world") - 1;
        ServerLevel level = ctx.getSource().getLevel();
        var g = PilgrimRefit.glueBox(p.origin(), p.rot());
        int doors = 0, blocked = 0;
        for (BlockPos q : BlockPos.betweenClosed(g.minX(), g.minY(), g.minZ(), g.maxX(), g.maxY(), g.maxZ())) {
            var st = level.getBlockState(q);
            if (!(st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)) continue;
            if (st.getValue(net.minecraft.world.level.block.DoorBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) continue;
            doors++;
            var f = st.getValue(net.minecraft.world.level.block.DoorBlock.FACING);
            StringBuilder sb = new StringBuilder();
            for (var side : new net.minecraft.core.Direction[]{f, f.getOpposite()})
                for (int up = 0; up <= 1; up++) {
                    BlockPos c = q.relative(side).above(up);
                    var cs = level.getBlockState(c);
                    if (!cs.getCollisionShape(level, c).isEmpty() && !(cs.getBlock() instanceof net.minecraft.world.level.block.DoorBlock))
                        sb.append(" ").append(side).append(up == 0 ? " low " : " high ").append(id(level, c)).append(" at ").append(c.toShortString()).append(";");
                }
            if (sb.length() > 0) blocked++;
            say(ctx, "  door " + id(level, q) + " at " + q.toShortString() + " facing " + f + (sb.length() > 0 ? " BLOCKED:" + sb : " clear"));
        }
        return say(ctx, doors + " doors, " + blocked + " blocked");
    }

    private static int say(CommandContext<CommandSourceStack> ctx, String line) {
        AllClear.LOGGER.info("[PILGRIM] {}", line);
        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
