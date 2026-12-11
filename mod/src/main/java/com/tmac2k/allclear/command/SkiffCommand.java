package com.tmac2k.allclear.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.skiff.SkiffPilot;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.design.ScoutLander;
import com.tmac2k.allclear.worldgen.design.ScoutModel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jetbrains.annotations.Nullable;

/**
 * Dev: {@code /allclear skiff status|verify|repair|place|assemble|track|throttle <lift|port|starboard|down> <0-15>|key <w|s|a|d|space|ctrl|x> <down|up>}, for checking the
 * survey skiff without hands (screenshot scripts, test worlds). It follows the skiff into the air: once
 * assembled its blocks live in a physics plot far from where they were built, found by its assembler.
 * The other mods' machines are driven by reflection, since All Clear doesn't compile against them.
 */
final class SkiffCommand {
    private SkiffCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("skiff")
                .then(Commands.literal("status").executes(SkiffCommand::status))
                .then(Commands.literal("verify").executes(SkiffCommand::verify))
                .then(Commands.literal("repair").executes(SkiffCommand::repair))
                .then(Commands.literal("place").executes(SkiffCommand::place))
                .then(Commands.literal("assemble").executes(SkiffCommand::assemble))
                .then(Commands.literal("track").executes(SkiffCommand::track))
                .then(Commands.literal("key")
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(KEYS.keySet(), b))
                                .then(Commands.literal("down").executes(c -> key(c, true)))
                                .then(Commands.literal("up").executes(c -> key(c, false)))))
                .then(Commands.literal("throttle")
                        .then(Commands.argument("channel", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[]{"lift", "port", "starboard", "down"}, b))
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, 15)).executes(SkiffCommand::throttle))));
    }

    /** The skiff's piece on this world's crash site, or null. */
    @Nullable
    private static BuildPiece piece(ServerLevel level) {
        return com.tmac2k.allclear.skiff.SkiffIntegrity.piece(level, true);
    }

    /** The parked skiff against its model: wrong blocks, strays in its glue box, glue boxes. */
    private static int verify(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece piece = piece(level);
        if (piece == null) return say(ctx, "no skiff on this world's crash site") - 1;
        if (!ScoutLander.parked(level, piece.origin(), piece.rot())) return say(ctx, "the skiff has flown: nothing to check on the deck") - 1;
        var check = ScoutLander.check(level, piece.origin(), piece.rot());
        say(ctx, (check.clean() ? "as built: " : "NOT as built: ") + check.summary());
        return check.clean() ? 1 : 0;
    }

    /** Puts the parked skiff right (strays cleared, rebuilt with a fresh glue box if needed). For older saves, which the automatic pass leaves alone. */
    private static int repair(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece piece = piece(level);
        if (piece == null) return say(ctx, "no skiff on this world's crash site") - 1;
        if (!ScoutLander.parked(level, piece.origin(), piece.rot())) return say(ctx, "the skiff has flown: only a parked skiff can be repaired") - 1;
        var before = ScoutLander.repair(level, piece.origin(), piece.rot());
        if (before.clean()) return say(ctx, "nothing to repair: " + before.summary());
        say(ctx, "repaired: " + before.summary());
        return say(ctx, "now: " + ScoutLander.check(level, piece.origin(), piece.rot()).summary());
    }

    /**
     * Sets a new skiff down on the pad where a new world has it. The berth has to be free first: a craft hovering or
     * standing on it as a physics body, a parked skiff (an older one, say) or anything else built there is reported and
     * nothing is touched, so the player can fly or move the old craft away and run the command again.
     */
    private static int place(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece piece = piece(level);
        if (piece == null) return say(ctx, "no skiff pad on this world's crash site") - 1;
        var box = ScoutLander.glueBox(piece.origin(), piece.rot());
        var bodies = com.tmac2k.allclear.skiff.Berth.bodiesIn(level, box, 1);
        if (bodies == null) return say(ctx, "could not check the pad for flying craft: nothing placed") - 1;
        if (!bodies.isEmpty()) {
            say(ctx, "The pad isn't clear: " + String.join("; ", bodies) + " is over it.");
            return say(ctx, "Fly it clear of the pad (the berth is " + box.getXSpan() + " by " + box.getZSpan() + " blocks round "
                    + box.getCenter().toShortString() + "), then run /allclear skiff place again.") - 1;
        }
        var pad = ScoutLander.surveyPad(level, piece.origin(), piece.rot());
        if (!pad.clear()) {
            say(ctx, "The pad isn't clear: " + pad.blocks() + " blocks in the berth (" + String.join(", ", pad.sample()) + ").");
            return say(ctx, (pad.craft() ? "A skiff is parked there. Board it, pull the assembly lever, fly it off the pad and park it elsewhere"
                    : "Take them away") + ", then run /allclear skiff place again.") - 1;
        }
        var check = ScoutLander.place(level, piece.origin(), piece.rot());
        return say(ctx, "A new skiff stands on the pad at " + box.getCenter().toShortString() + ": " + check.summary());
    }

    private static BlockPos world(BuildPiece piece, ScoutModel.Pos p) {
        return piece.origin().offset(new BlockPos(p.x(), ScoutLander.CRAFT_Y + p.y(), p.z()).rotate(piece.rot()));
    }

    /**
     * How far the skiff's blocks have moved from where they were built: zero while it stands on the deck.
     * Once assembled they sit in a Sable physics plot, moved as a block without turning, so the one physics
     * assembler found in a plot gives the offset for all of them. Null when the skiff can't be found.
     */
    @Nullable
    private static BlockPos offset(ServerLevel level, BuildPiece piece) {
        BlockPos built = piece.origin().offset(ScoutLander.ASSEMBLER.rotate(piece.rot()));
        if (isAssembler(level, built)) return BlockPos.ZERO;
        try {
            for (Object sub : subLevels(level)) {
                Object box = call(call(sub, "getPlot"), "getBoundingBox");
                int x0 = (int) call(box, "minX"), y0 = (int) call(box, "minY"), z0 = (int) call(box, "minZ");
                int x1 = (int) call(box, "maxX"), y1 = (int) call(box, "maxY"), z1 = (int) call(box, "maxZ");
                if ((long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1) > 200_000) continue;
                for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1))
                    if (isAssembler(level, p)) return p.subtract(built);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("[SKIFF] could not search the physics plots", e);
        }
        return null;
    }

    private static boolean isAssembler(ServerLevel level, BlockPos p) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).toString().equals("simulated:physics_assembler");
    }

    private static java.util.List<?> subLevels(ServerLevel level) throws ReflectiveOperationException {
        return SkiffPilot.subLevels(level);
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        return SkiffPilot.call(target, method);
    }

    /** Dev: mass, centre of mass, pose and speed of every physics body, to check the skiff against {@link ScoutModel}. */
    private static int track(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        try {
            var subs = subLevels(level);
            if (subs.isEmpty()) return say(ctx, "no physics bodies") - 1;
            for (Object sub : subs) {
                Object mass = call(sub, "getMassTracker");
                say(ctx, String.format(java.util.Locale.ROOT, "body: mass %.2f centre %s", (double) call(mass, "getMass"), call(mass, "getCenterOfMass")));
                say(ctx, "  pose " + call(sub, "logicalPose"));
                say(ctx, "  bounds " + call(sub, "boundingBox") + " velocity " + sub.getClass().getField("latestLinearVelocity").get(sub)
                        + " spin " + sub.getClass().getField("latestAngularVelocity").get(sub));
            }
            return subs.size();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return say(ctx, "could not read the physics bodies: " + e) - 1;
        }
    }

    private static int say(CommandContext<CommandSourceStack> ctx, String line) {
        AllClear.LOGGER.info("[SKIFF] {}", line);
        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece piece = piece(level);
        if (piece == null) return say(ctx, "no skiff on this world's crash site") - 1;
        say(ctx, "deck at " + piece.origin().toShortString() + ", turned " + piece.rot());
        BlockPos moved = offset(level, piece);
        if (moved == null) return say(ctx, "the skiff is gone from the deck and no physics body holds its assembler") - 1;
        if (!moved.equals(BlockPos.ZERO)) say(ctx, "assembled: its blocks are in a physics plot, moved by " + moved.toShortString());
        int present = 0, total = 0;
        for (var e : ScoutModel.build().entrySet()) {
            BlockPos at = world(piece, e.getKey()).offset(moved);
            var state = level.getBlockState(at);
            total++;
            if (!state.isAir()) present++;
            switch (e.getValue().part()) {
                case LIFT_THRUSTER, MAIN_THRUSTER, DOWN_THRUSTER, RETRO_THRUSTER, LINK, LEVER, ASSEMBLER, LEVITITE, DOOR, PILOT_SEAT, TYPEWRITER -> {
                    if (e.getValue().part() == ScoutModel.Part.LEVITITE && e.getKey().x() != 0) continue;
                    var be = level.getBlockEntity(at);
                    String data = be == null ? "" : " " + be.saveWithoutMetadata(level.registryAccess());
                    say(ctx, e.getValue().part() + " " + e.getKey() + ": " + state + (data.length() > 400 ? data.substring(0, 400) : data));
                }
                default -> { }
            }
        }
        var box = new net.minecraft.world.phys.AABB(world(piece, new ScoutModel.Pos(0, 3, 0))).inflate(12);
        long glue = level.getEntities((net.minecraft.world.entity.Entity) null, box,
                en -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(en.getType()).toString().equals("create:super_glue")).size();
        return say(ctx, present + " of " + total + " blocks on the deck, " + glue + " glue box(es)");
    }

    private static int assemble(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece piece = piece(level);
        if (piece == null) return say(ctx, "no skiff on this world's crash site") - 1;
        BlockPos moved = offset(level, piece);
        var be = moved == null ? null : level.getBlockEntity(piece.origin().offset(ScoutLander.ASSEMBLER.rotate(piece.rot())).offset(moved));
        if (be == null) return say(ctx, "no physics assembler on the deck (already flying, or the pack's mods are missing)") - 1;
        try {
            be.getClass().getMethod("assembleOrDisassemble").invoke(be);
            Object failure = be.getClass().getMethod("getLastAssemblyException").invoke(be);
            return say(ctx, failure == null ? "assembled" : "assembly failed: " + failure);
        } catch (ReflectiveOperationException e) {
            return say(ctx, "could not pull the assembler: " + e) - 1;
        }
    }

    /** The typewriter's keys, by GLFW code (as bound in {@link ScoutLander}). */
    private static final java.util.Map<String, Integer> KEYS = java.util.Map.of("w", SkiffPilot.W, "s", SkiffPilot.S, "a", SkiffPilot.A,
            "d", SkiffPilot.D, "space", SkiffPilot.SPACE, "ctrl", SkiffPilot.CTRL, "x", SkiffPilot.X);

    /** Presses or releases one of the typewriter's keys, as a pilot at the keyboard would; {@link SkiffPilot} flies from them. */
    private static int key(CommandContext<CommandSourceStack> ctx, boolean down) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece piece = piece(level);
        if (piece == null) return say(ctx, "no skiff on this world's crash site") - 1;
        Integer code = KEYS.get(StringArgumentType.getString(ctx, "key").toLowerCase(java.util.Locale.ROOT));
        if (code == null) return say(ctx, "keys: " + KEYS.keySet()) - 1;
        for (var e : ScoutModel.build().entrySet()) {
            if (e.getValue().part() != ScoutModel.Part.TYPEWRITER) continue;
            BlockPos moved = offset(level, piece);
            var be = moved == null ? null : level.getBlockEntity(world(piece, e.getKey()).offset(moved));
            if (be == null) break;
            try {
                be.getClass().getMethod(down ? "pressKey" : "releaseKey", int.class).invoke(be, code);
                SkiffPilot.force(level, be.getBlockPos());
                return say(ctx, "key " + code + (down ? " down" : " up"));
            } catch (ReflectiveOperationException ex) {
                return say(ctx, "could not work the typewriter: " + ex) - 1;
            }
        }
        return say(ctx, "no typewriter on the dash") - 1;
    }

    private static int throttle(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BuildPiece piece = piece(level);
        if (piece == null) return say(ctx, "no skiff on this world's crash site") - 1;
        ScoutModel.Channel channel = ScoutModel.Channel.valueOf(StringArgumentType.getString(ctx, "channel").toUpperCase(java.util.Locale.ROOT));
        int power = IntegerArgumentType.getInteger(ctx, "level");
        for (var e : ScoutModel.build().entrySet()) {
            if (e.getValue().part() != ScoutModel.Part.LEVER || e.getValue().channel() != channel) continue;
            BlockPos moved = offset(level, piece);
            var be = moved == null ? null : level.getBlockEntity(world(piece, e.getKey()).offset(moved));
            if (be == null) break;
            try {
                be.getClass().getMethod("setSignal", int.class).invoke(be, power);
                return say(ctx, channel + " throttle at " + power);
            } catch (ReflectiveOperationException ex) {
                return say(ctx, "could not move the throttle: " + ex) - 1;
            }
        }
        return say(ctx, "no " + channel + " throttle on the deck") - 1;
    }
}
