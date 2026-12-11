package com.tmac2k.allclear.command;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.tmac2k.allclear.flyer.ShotAircraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;

/**
 * {@code /allclear shotcraft}: script-flown aircraft for the trailer ({@link ShotAircraft}).
 * <pre>
 *   shotcraft spawn kestrel|flyer &lt;pos&gt; &lt;yaw&gt; [tag]   a fuelled craft, no pilot (ride one in with /ride)
 *   shotcraft input &lt;tag&gt; &lt;x&gt; &lt;y&gt; &lt;z&gt;                  held inputs: x turn/strafe, y throttle/climb, z pitch/forward
 *   shotcraft clear                                    remove them all
 * </pre>
 */
final class ShotCraftCommand {
    private ShotCraftCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("shotcraft")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"kestrel", "flyer"}, b))
                                .then(Commands.argument("pos", Vec3Argument.vec3())
                                        .executes(c -> spawnFacing(c))
                                        .then(Commands.argument("yaw", FloatArgumentType.floatArg())
                                                .executes(c -> spawn(c, ""))
                                                .then(Commands.argument("tag", StringArgumentType.word())
                                                        .executes(c -> spawn(c, StringArgumentType.getString(c, "tag"))))))))
                .then(Commands.literal("input")
                        .then(Commands.argument("tag", StringArgumentType.word())
                                .then(Commands.argument("x", FloatArgumentType.floatArg(-1, 1))
                                        .then(Commands.argument("y", FloatArgumentType.floatArg(-1, 1))
                                                .then(Commands.argument("z", FloatArgumentType.floatArg(-1, 1))
                                                        .executes(ShotCraftCommand::input))))))
                .then(Commands.literal("clear").executes(c -> {
                    int n = ShotAircraft.clear(c.getSource().getLevel());
                    c.getSource().sendSuccess(() -> Component.literal("Removed " + n + " shot craft"), false);
                    return n;
                }));
    }

    private static int spawn(CommandContext<CommandSourceStack> c, String tag) {
        String kind = StringArgumentType.getString(c, "kind");
        var at = Vec3Argument.getVec3(c, "pos");
        float yaw = FloatArgumentType.getFloat(c, "yaw");
        var craft = ShotAircraft.spawn(c.getSource().getLevel(), !kind.equals("flyer"), at, yaw, tag);
        c.getSource().sendSuccess(() -> Component.literal("Shot craft " + kind + " at " + craft.blockPosition()), false);
        return 1;
    }

    /** No yaw given: the craft faces the way the command source does ({@code execute rotated as @s ...}). */
    private static int spawnFacing(CommandContext<CommandSourceStack> c) {
        String kind = StringArgumentType.getString(c, "kind");
        var craft = ShotAircraft.spawn(c.getSource().getLevel(), !kind.equals("flyer"), Vec3Argument.getVec3(c, "pos"),
                c.getSource().getRotation().y, "");
        c.getSource().sendSuccess(() -> Component.literal("Shot craft " + kind + " at " + craft.blockPosition()), false);
        return 1;
    }

    private static int input(CommandContext<CommandSourceStack> c) {
        int n = ShotAircraft.input(c.getSource().getLevel(), StringArgumentType.getString(c, "tag"),
                FloatArgumentType.getFloat(c, "x"), FloatArgumentType.getFloat(c, "y"), FloatArgumentType.getFloat(c, "z"));
        c.getSource().sendSuccess(() -> Component.literal("Inputs set on " + n + " shot craft"), false);
        return n;
    }
}
