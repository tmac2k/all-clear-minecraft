package com.tmac2k.allclear.command;

import com.mojang.brigadier.CommandDispatcher;
import com.tmac2k.allclear.cradle.CradleSite;
import com.tmac2k.allclear.port.Port;
import com.tmac2k.allclear.port.PortData;
import com.tmac2k.allclear.sky.Canopy;
import com.tmac2k.allclear.sky.Ship;
import com.tmac2k.allclear.story.CradleStory;
import com.tmac2k.allclear.story.Horizon;
import com.tmac2k.allclear.world.Net;
import com.tmac2k.allclear.worldgen.Anchors;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /locate allclear <place>}: the places there is one of in a world. Most of them are not structures to the game
 * (they are sited and drawn by their own code), so {@code /locate structure} can't know them; and it only ever looks in
 * the dimension it is asked from, where this answers from any.
 */
public final class LocateCommand {
    private LocateCommand() {}

    /** Where a place is, or null while it has none. Height 0 means only the column is known. */
    private static final Map<String, Function<MinecraftServer, GlobalPos>> PLACES = new LinkedHashMap<>();

    static {
        PLACES.put("pilgrim", s -> anchor(s, Anchors.CRASH_SITE));
        PLACES.put("settlement", s -> anchor(s, Anchors.SETTLEMENT));
        PLACES.put("near_bunker", s -> anchor(s, Anchors.NEAR_BUNKER));
        PLACES.put("facility", s -> anchor(s, Anchors.FACILITY));
        PLACES.put("cradle_01", s -> {
            var d = CradleSite.Data.get(s);
            return d.origin() == null ? null : overworld(CradleStory.gateAt(d.origin(), d.rotation()));
        });
        PLACES.put("horizon_01", s -> overworld(Horizon.Data.get(s).origin()));
        PLACES.put("porchlight", s -> overworld(Ship.Data.get(s).origin()));
        PLACES.put("canopy", s -> overworld(Canopy.origin(s)));
        for (int i = 1; i <= Net.COUNT; i++) {
            int n = i;
            PLACES.put("station_" + n, s -> overworld(Net.position(s.overworld(), n)));
        }
        PLACES.put("lifeboat_field", s -> {
            PortData d = PortData.get(s);
            return d.hasSite() ? GlobalPos.of(ResourceKey.create(Registries.DIMENSION, Port.MARS), d.origin()) : null;
        });
    }

    public static java.util.Set<String> places() {
        return PLACES.keySet();
    }

    @Nullable
    private static GlobalPos anchor(MinecraftServer s, String name) {
        return overworld(Anchors.block(s.overworld().getSeed(), name).orElse(null));
    }

    @Nullable
    private static GlobalPos overworld(@Nullable BlockPos pos) {
        return pos == null ? null : GlobalPos.of(Level.OVERWORLD, pos);
    }

    /** Adds to the game's own /locate, which keeps its own permission. */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var ours = Commands.literal("allclear");
        for (String place : PLACES.keySet()) ours.then(Commands.literal(place).executes(ctx -> find(ctx.getSource(), place)));
        dispatcher.register(Commands.literal("locate").requires(src -> src.hasPermission(2)).then(ours));
        dispatcher.register(Commands.literal("allclear").requires(src -> src.hasPermission(2))
                .then(Commands.literal("goto").then(Commands.literal("lab").executes(ctx -> lab(ctx.getSource())))));
    }

    /** {@code /allclear goto lab}: at CRADLE-01's gate, facing in. */
    private static int lab(CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrException();
        var d = CradleSite.Data.get(src.getServer());
        if (d.origin() == null) return find(src, "cradle_01");     // says there is none, or none yet
        var level = src.getServer().overworld();
        BlockPos at = CradleStory.gateAt(d.origin(), d.rotation());
        level.getChunk(at);
        // Not drawn yet: on the ground that is there.
        if (level.getBlockState(at.below()).isAir()) at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, d.rotation().rotate(net.minecraft.core.Direction.EAST).toYRot(), 0F);
        return 1;
    }

    private static int find(CommandSourceStack src, String place) {
        Component name = Component.translatable("command.allclear.locate.place." + place);
        GlobalPos at = PLACES.get(place).apply(src.getServer());
        if (at == null) {
            // The lab is the one place a world can be without for good.
            boolean never = place.equals("cradle_01") && CradleSite.none(src.getServer());
            src.sendFailure(Component.translatable(never ? "command.allclear.locate.never" : "command.allclear.locate.none", name));
            return 0;
        }
        BlockPos p = at.pos();
        String y = p.getY() == 0 ? "~" : String.valueOf(p.getY());
        boolean here = src.getLevel().dimension() == at.dimension();
        // The two in the sky are drawn as somebody comes near: their own command draws them first, so there is a floor to land on.
        String go = place.equals("porchlight") || place.equals("canopy") ? "/allclear goto " + place
                : (here ? "/tp @s " : "/execute in " + at.dimension().location() + " run tp @s ") + p.getX() + " " + y + " " + p.getZ();
        Component where = ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", p.getX(), y, p.getZ()))
                .withStyle(s -> s.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, go))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.coordinates.tooltip"))));
        if (!here) {
            src.sendSuccess(() -> Component.translatable("command.allclear.locate.elsewhere", name, where, at.dimension().location().toString()), false);
            return 1;
        }
        double dx = p.getX() - src.getPosition().x, dz = p.getZ() - src.getPosition().z;
        int far = (int) Math.sqrt(dx * dx + dz * dz);
        src.sendSuccess(() -> Component.translatable("command.allclear.locate.here", name, where, far), false);
        return Math.max(1, far);
    }
}
