package com.tmac2k.allclear.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.world.HuntNight;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /allclear ...}: story state and test commands. Needs permission level 2 (cheats on).
 *
 * <pre>
 * /allclear status
 * /allclear nearest bunker|settlement|facility|crash_site|ruins   (bearing and distance; for quest rewards)
 * /allclear act [1-5]
 * /allclear steward destroyed|online
 * /allclear huntnight [on|off|auto]
 * /allclear facsimile face open|close &lt;targets&gt;
 * /allclear facsimile role &lt;targets&gt; settler|sentry|squad|rescuer
 * /allclear facsimile home &lt;targets&gt; [pos]
 * /allclear scene carry [count]
 * /allclear trail [marker]                 (the crew trail: list markers, or teleport to one)
 * /allclear build &lt;design&gt; &lt;variant&gt;    (dev: build a design in front of you, e.g. ruin 1 = a ruined house)
 * /allclear intro status [player]          (Act 0 opening: world eligibility and the player's record)
 * /allclear intro world on|off             (play the opening for new players in this world)
 * /allclear intro play &lt;player&gt;            (start it now; finishing records it as usual)
 * /allclear intro reset &lt;player&gt;           (forget their record; it plays on their next join if the world is on)
 * </pre>
 */
public final class AllClearCommand {
    private AllClearCommand() {}

    /** {@code /allclear story <event> [players]}: award a story event (tests, and quest rewards). */
    private static int storyEvent(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
        String event = StringArgumentType.getString(ctx, "event");
        int n = 0;
        for (ServerPlayer p : players) if (com.tmac2k.allclear.story.Story.award(p, event)) n++;
        int count = n;
        ctx.getSource().sendSuccess(() -> Component.translatable("command.allclear.story", event, count), false);
        return n;
    }

    /**
     * {@code /allclear gates}: the gate table by chapter, and every item namespace with no gate, so
     * a new mod that slipped past the gates shows up.
     */
    private static int gates(CommandContext<CommandSourceStack> ctx) {
        var byChapter = new java.util.TreeMap<Integer, java.util.TreeSet<String>>();
        com.tmac2k.allclear.story.StoryGates.namespaces().forEach((ns, ch) -> byChapter.computeIfAbsent(ch, k -> new java.util.TreeSet<>()).add(ns));
        var ungated = new java.util.TreeSet<String>();
        for (var key : net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet()) {
            if (com.tmac2k.allclear.story.StoryGates.chapterFor(key) == 0) ungated.add(key.getNamespace());
        }
        byChapter.forEach((ch, set) -> {
            String line = "chapter " + ch + ": " + String.join(", ", set);
            com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] gates {}", line);
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        });
        String open = "open: " + String.join(", ", ungated);
        com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] gates {}", open);
        ctx.getSource().sendSuccess(() -> Component.literal(open), false);
        return byChapter.size();
    }

    /**
     * P2: bearing and distance from the command's position to the nearest All Clear structure. Quests
     * run it (e.g. the Act 3 quest: {@code /allclear nearest bunker}) to point the player somewhere.
     */
    private static int nearest(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        String place = StringArgumentType.getString(ctx, "place");
        // The First Settlers' villages are other people's structures, and only some are lived in: they have their own search.
        if (place.equals("first_settlers")) {
            if (ctx.getSource().getEntity() instanceof ServerPlayer p) com.tmac2k.allclear.story.FirstSettlers.ask(p);
            return 1;
        }
        var level = ctx.getSource().getLevel();
        var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                        com.tmac2k.allclear.AllClear.id(place)));
        if (holder.isEmpty()) {
            ctx.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("command.allclear.nearest.unknown", place));
            return 0;
        }
        net.minecraft.core.BlockPos from = net.minecraft.core.BlockPos.containing(ctx.getSource().getPosition());
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                net.minecraft.core.HolderSet.direct(holder.get()), from, 100, false);
        if (found == null) {
            ctx.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("command.allclear.nearest.none", place));
            return 0;
        }
        int dx = found.getFirst().getX() - from.getX(), dz = found.getFirst().getZ() - from.getZ();
        int distance = (int) Math.round(Math.sqrt((double) dx * dx + (double) dz * dz));
        int bearing = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz))), 360);
        ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("command.allclear.nearest",
                net.minecraft.network.chat.Component.translatable("structure.allclear." + place), String.format("%03d", bearing),
                net.minecraft.network.chat.Component.translatable("message.allclear.radio.dir." + com.tmac2k.allclear.block.RadioBlock.compass(bearing)),
                distance), false);
        // Visor guidance 13.6-13.7: a bunker or the facility you have been told about goes on the marker.
        if ((place.equals("bunker") || place.equals("facility")) && ctx.getSource().getEntity() instanceof ServerPlayer told)
            com.tmac2k.allclear.story.Guidance.remember(told, place.equals("bunker") ? com.tmac2k.allclear.story.Guidance.BUNKER_KEY : com.tmac2k.allclear.story.Guidance.FACILITY_KEY,
                    net.minecraft.core.GlobalPos.of(level.dimension(), found.getFirst()));
        // Backlog 18: the facility's bearing comes with a compass, re-tuned at each waypoint on the way.
        if (place.equals("facility") && ctx.getSource().getEntity() instanceof ServerPlayer p
                && com.tmac2k.allclear.world.Waypoints.tuneCompass(p, com.tmac2k.allclear.worldgen.Anchors.block(level.getSeed(),
                        com.tmac2k.allclear.worldgen.Anchors.FACILITY).orElse(found.getFirst())))
            p.displayClientMessage(Component.translatable("message.allclear.waypoint.compass_new",
                    Component.translatable("item.allclear.facility_compass." + com.tmac2k.allclear.world.Waypoints.band(distance)))
                    .withStyle(net.minecraft.ChatFormatting.GOLD), true);
        return distance;
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("allclear")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("status").executes(AllClearCommand::status))
                .then(Commands.literal("count")
                        .then(Commands.argument("block", StringArgumentType.greedyString()).executes(ctx -> {
                            // dev: how many of a block are within 48 blocks (e.g. checking ore generation)
                            var p = ctx.getSource().getPlayerOrException();
                            var id = net.minecraft.resources.ResourceLocation.parse(StringArgumentType.getString(ctx, "block"));
                            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id);
                            int n = 0, r = 48;
                            var at = p.blockPosition();
                            for (var b : net.minecraft.core.BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r, r)))
                                if (p.serverLevel().getBlockState(b).is(block)) n++;
                            int count = n;
                            com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] count {} within {} of {}: {}", id, r, at, count);
                            ctx.getSource().sendSuccess(() -> Component.literal(id + ": " + count), false);
                            return count;
                        })))
                .then(Commands.literal("shelter").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var r = com.tmac2k.allclear.story.Shelter.check(p.serverLevel(), p.blockPosition());
                    com.tmac2k.allclear.story.Shelter.showDrafts(p.serverLevel(), r);
                    String line = "shelter: sealed " + r.sealed() + ", cells " + r.cells() + ", drafts " + r.drafts().size()
                            + ", soft " + r.softWalls().size() + ", light " + r.light();
                    com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] {}", line);
                    ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                    return r.sealed() ? 1 : 0;
                }))
                .then(Commands.literal("nearest")
                        .then(Commands.argument("place", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"bunker", "settlement", "facility", "crash_site", "ruins", "first_settlers"}, b))
                                .executes(AllClearCommand::nearest)))
                .then(SkiffCommand.node())
                .then(PilgrimCommand.node())
                .then(com.tmac2k.allclear.story.FirstSettlers.node())
                .then(ShotCraftCommand.node())
                .then(Commands.literal("noise").then(Commands.literal("scan").executes(c -> {   // B4: what the machine noise scan counts here
                    var src = c.getSource();
                    for (String line : com.tmac2k.allclear.story.MachineNoise.describe(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition())))
                        src.sendSuccess(() -> net.minecraft.network.chat.Component.literal(line), false);
                    return 1;
                })))
                .then(Commands.literal("timings")
                        .executes(c -> {
                            var lines = new java.util.ArrayList<>(com.tmac2k.allclear.worldgen.GenTimings.report());
                            var srv = c.getSource().getServer();
                            lines.add(0, String.format(java.util.Locale.ROOT, "server: %.1f ms a tick on average, %d chunks loaded, %d entities",
                                    srv.getAverageTickTimeNanos() / 1e6, c.getSource().getLevel().getChunkSource().getLoadedChunksCount(),
                                    com.google.common.collect.Iterables.size(c.getSource().getLevel().getAllEntities())));
                            lines.add(1, com.tmac2k.allclear.worldgen.GenTimings.chunkLine());
                            if (lines.isEmpty()) c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("no timings yet"), false);
                            for (String line : lines) {
                                com.tmac2k.allclear.AllClear.LOGGER.info("[TIMINGS] {}", line);
                                c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(line), false);
                            }
                            return lines.size();
                        })
                        .then(Commands.literal("reset").executes(c -> { com.tmac2k.allclear.worldgen.GenTimings.reset(); return 1; })))
                .then(Commands.literal("build")
                        .then(Commands.argument("design", StringArgumentType.word())
                                .then(Commands.argument("variant", IntegerArgumentType.integer())
                                        .executes(AllClearCommand::build))))
                .then(Commands.literal("dev")
                        // dev: run-time structures on the spot, for screenshots. The caller is left standing on the
                        // grave / stump, so a shot script can frame them with relative teleports.
                        .then(Commands.literal("seventh").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            ServerLevel level = p.serverLevel();
                            BlockPos g = devGround(level, p.getBlockX(), p.getBlockZ());
                            BlockPos room = com.tmac2k.allclear.story.Seventh.devBuild(level, g, net.minecraft.core.Direction.SOUTH);
                            p.teleportTo(level, g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 0F, 0F);
                            com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] dev seventh: grave {} room {}", g, room);
                            return 1;
                        }))
                        .then(Commands.literal("waypoint").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            ServerLevel level = p.serverLevel();
                            BlockPos g = devGround(level, p.getBlockX(), p.getBlockZ());
                            com.tmac2k.allclear.world.Waypoints.raise(level, g, 90);
                            p.teleportTo(level, g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 0F, 0F);
                            com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] dev waypoint at {}", g);
                            return 1;
                        })))
                .then(Commands.literal("trail")
                        .executes(ctx -> trail(ctx, -1))
                        .then(Commands.argument("marker", IntegerArgumentType.integer(0))
                                .executes(ctx -> trail(ctx, IntegerArgumentType.getInteger(ctx, "marker")))))
                .then(Commands.literal("act")
                        .executes(ctx -> reply(ctx, "command.allclear.act.get", state(ctx).getAct()))
                        .then(Commands.argument("act", IntegerArgumentType.integer(AllClearState.MIN_ACT, AllClearState.MAX_ACT))
                                .executes(ctx -> {
                                    int act = IntegerArgumentType.getInteger(ctx, "act");
                                    state(ctx).setAct(act);
                                    return reply(ctx, "command.allclear.act.set", act);
                                })))
                .then(Commands.literal("chapter")
                        .executes(ctx -> reply(ctx, "command.allclear.chapter.get", state(ctx).getChapter()))
                        // Quest rewards use this form: it only ever moves the story forward, so a quest
                        // completing late (or on an older world) can't lock mods that are already open.
                        .then(Commands.argument("chapter", IntegerArgumentType.integer(AllClearState.MIN_CHAPTER, AllClearState.MAX_CHAPTER))
                                .executes(ctx -> {
                                    int chapter = IntegerArgumentType.getInteger(ctx, "chapter");
                                    int now = Math.max(chapter, state(ctx).getChapter());
                                    com.tmac2k.allclear.story.Story.setChapter(ctx.getSource().getServer(), now);
                                    return reply(ctx, "command.allclear.chapter.set", now);
                                }))
                        .then(Commands.literal("force")
                                .then(Commands.argument("chapter", IntegerArgumentType.integer(AllClearState.MIN_CHAPTER, AllClearState.MAX_CHAPTER))
                                        .executes(ctx -> {
                                            int chapter = IntegerArgumentType.getInteger(ctx, "chapter");
                                            com.tmac2k.allclear.story.Story.setChapter(ctx.getSource().getServer(), chapter);
                                            return reply(ctx, "command.allclear.chapter.set", chapter);
                                        }))))
                .then(Commands.literal("story")
                        .then(Commands.argument("event", StringArgumentType.word())
                                .executes(ctx -> storyEvent(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> storyEvent(ctx, EntityArgument.getPlayers(ctx, "players"))))))
                .then(Commands.literal("gates").executes(AllClearCommand::gates))
                // dev: STEWARD's perimeter round the Facility (docs/facility-defenses.md)
                .then(Commands.literal("perimeter")
                        .then(Commands.literal("beam").then(Commands.argument("kind", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 1))
                                .executes(ctx -> com.tmac2k.allclear.story.FacilityDefenses.demoBeam(ctx.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "kind")) ? 1 : 0)))
                        .then(Commands.literal("view").then(Commands.argument("relay", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 3))
                                .executes(ctx -> {
                                    com.tmac2k.allclear.story.FacilityDefenses.view(ctx.getSource().getPlayerOrException(),
                                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "relay"));
                                    return 1;
                                })))
                        .then(Commands.literal("down").executes(ctx -> {
                            com.tmac2k.allclear.story.FacilityDefenses.downAll(ctx.getSource().getLevel());
                            ctx.getSource().sendSuccess(() -> Component.literal("STEWARD's perimeter: every relay cut"), true);
                            return 1;
                        }))
                        .then(Commands.literal("reset").executes(ctx -> {
                            com.tmac2k.allclear.story.FacilityDefenses.reset(ctx.getSource().getLevel());
                            ctx.getSource().sendSuccess(() -> Component.literal("STEWARD's perimeter: relays live again (dark blocks stay dark)"), true);
                            return 1;
                        })))
                .then(Commands.literal("steward")
                        .then(Commands.literal("destroyed").executes(ctx -> {
                            state(ctx).setStewardDestroyed(true);
                            return reply(ctx, "command.allclear.steward.destroyed");
                        }))
                        .then(Commands.literal("online").executes(ctx -> {
                            state(ctx).setStewardDestroyed(false);
                            return reply(ctx, "command.allclear.steward.online");
                        }))
                        // dev: drive the Monolith fight (v3) for shots and testing
                        .then(Commands.literal("monolith")
                                .then(Commands.argument("state", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"attack", "disconnect", "window", "unrestricted", "health75", "health45", "health21", "dress"}, b))
                                        .executes(ctx -> {
                                            var p = ctx.getSource().getPlayerOrException();
                                            String s = StringArgumentType.getString(ctx, "state");
                                            if (s.equals("dress")) {
                                                var v = com.tmac2k.allclear.story.Monolith.locate(p);
                                                if (v == null) return reply(ctx, "command.allclear.steward.no_fight");
                                                com.tmac2k.allclear.story.Monolith.dress(p.serverLevel(), v); com.tmac2k.allclear.story.MonolithHardware.install(p.serverLevel(), v, false);
                                                return 1;
                                            }
                                            if (s.equals("rooms")) {   // the Facility's room hardware, laid in now
                                                var v = com.tmac2k.allclear.story.Monolith.locate(p);
                                                if (v == null) return reply(ctx, "command.allclear.steward.no_fight");
                                                com.tmac2k.allclear.story.FacilityHardware.install(p.serverLevel(), v);
                                                com.tmac2k.allclear.story.TutorialRelay.install(p.serverLevel(), v);
                                                return 1;
                                            }
                                            if (s.equals("hwstate")) {
                                                var v = com.tmac2k.allclear.story.Monolith.locate(p);
                                                if (v != null) com.tmac2k.allclear.story.MonolithHardware.report(p.serverLevel(), v);
                                                return 1;
                                            }
                                            var c = com.tmac2k.allclear.story.Monolith.ownedBy(p);
                                            if (c == null) return reply(ctx, "command.allclear.steward.no_fight");
                                            switch (s) {
                                                case "health75" -> c.health = c.maxHealth * 0.74F;
                                                case "health45" -> c.health = c.maxHealth * 0.44F;
                                                case "health21" -> c.health = c.maxHealth * 0.21F;
                                                default -> com.tmac2k.allclear.story.Monolith.testState(c,
                                                        com.tmac2k.allclear.story.Monolith.State.valueOf(s.toUpperCase(java.util.Locale.ROOT)));
                                            }
                                            return 1;
                                        })))
                        .then(Commands.literal("attack")
                                .then(Commands.argument("kind", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"laser", "purge", "seismic", "sector", "vent"}, b))
                                        .executes(ctx -> {
                                            var p = ctx.getSource().getPlayerOrException();
                                            var c = com.tmac2k.allclear.story.Monolith.ownedBy(p);
                                            if (c == null) return reply(ctx, "command.allclear.steward.no_fight");
                                            com.tmac2k.allclear.story.Monolith.testAttack(c, StringArgumentType.getString(ctx, "kind"), p);
                                            return 1;
                                        })))
                        .then(Commands.literal("phase2").executes(ctx -> {
                            // dev: break phase 1's nodes for you, straight to the Likenesses (and the crew)
                            if (!com.tmac2k.allclear.story.StewardFight.skipPhaseOne(ctx.getSource().getPlayerOrException()))
                                return reply(ctx, "command.allclear.steward.no_fight");
                            return reply(ctx, "command.allclear.steward.phase2");
                        })))
                .then(Commands.literal("huntnight")
                        .executes(AllClearCommand::huntStatus)
                        .then(Commands.argument("mode", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"on", "off", "auto"}, b))
                                .executes(ctx -> {
                                    String mode = StringArgumentType.getString(ctx, "mode");
                                    AllClearState.HuntMode m = switch (mode) {
                                        case "on" -> AllClearState.HuntMode.ON;
                                        case "off" -> AllClearState.HuntMode.OFF;
                                        default -> AllClearState.HuntMode.AUTO;
                                    };
                                    state(ctx).setHuntMode(m);
                                    return huntStatus(ctx);
                                })))
                .then(Commands.literal("facsimile")
                        .then(Commands.literal("face")
                                .then(Commands.literal("open").then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(ctx -> face(ctx, true))))
                                .then(Commands.literal("close").then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(ctx -> face(ctx, false)))))
                        .then(Commands.literal("role").then(Commands.argument("targets", EntityArgument.entities())
                                .then(Commands.argument("role", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                                new String[] {"settler", "sentry", "squad", "rescuer"}, b))
                                        .executes(AllClearCommand::role))))
                        .then(Commands.literal("home").then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> home(ctx, BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> home(ctx, BlockPosArgument.getBlockPos(ctx, "pos")))))))
                .then(Commands.literal("hold")
                        .then(Commands.argument("structure", StringArgumentType.greedyString()).executes(ctx -> {
                            // dev: stand on the surface over the nearest structure of a kind (e.g. dungeons_arise:keep_kayra)
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var level = p.serverLevel();
                            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                                    net.minecraft.resources.ResourceLocation.parse(StringArgumentType.getString(ctx, "structure")));
                            var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolder(key);
                            if (holder.isEmpty()) return 0;
                            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                                    net.minecraft.core.HolderSet.direct(holder.get()), p.blockPosition(), 100, false);
                            if (found == null) return 0;
                            var at = found.getFirst();
                            level.getChunk(at.getX() >> 4, at.getZ() >> 4);
                            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                            p.teleportTo(level, at.getX() + 0.5, y + 1, at.getZ() + 0.5, p.getYRot(), 20F);
                            return 1;
                        })))
                .then(Commands.literal("scene")
                        .then(Commands.literal("carry")
                                .executes(ctx -> carryScene(ctx, 3))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 5))
                                        .executes(ctx -> carryScene(ctx, IntegerArgumentType.getInteger(ctx, "count")))))
                        .then(Commands.literal("keystone").executes(ctx -> {
                            com.tmac2k.allclear.story.Endings.useKeystone(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("relay").executes(ctx -> {
                            // dev: a relay with its mast two blocks ahead, used once
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var at = p.blockPosition().relative(p.getDirection(), 2);
                            p.serverLevel().setBlockAndUpdate(at, com.tmac2k.allclear.registry.StoryItems.RELAY.get().defaultBlockState());
                            for (int i = 1; i <= 6; i++) p.serverLevel().setBlockAndUpdate(at.above(i), net.minecraft.world.level.block.Blocks.LIGHTNING_ROD.defaultBlockState());
                            com.tmac2k.allclear.story.Guidance.remember(p, com.tmac2k.allclear.story.Guidance.RELAY_KEY,
                                    net.minecraft.core.GlobalPos.of(p.level().dimension(), at));   // as using a real relay does
                            com.tmac2k.allclear.story.OwnVoice.use(p, p.serverLevel(), at);
                            return 1;
                        }))
                        .then(Commands.literal("beacon").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var at = p.blockPosition().relative(p.getDirection(), 2);
                            p.serverLevel().setBlockAndUpdate(at, com.tmac2k.allclear.registry.StoryItems.SURVEY_BEACON.get().defaultBlockState());
                            com.tmac2k.allclear.story.MiningBase.onBeaconPlaced(p, at);
                            return 1;
                        }))
                        .then(Commands.literal("report").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            com.tmac2k.allclear.story.Welcome.firstReport(p, p.blockPosition());
                            return 1;
                        })))
                .then(com.tmac2k.allclear.world.Net.command())
                .then(Commands.literal("goto")
                        .then(Commands.argument("place", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(new String[] {"settlement", "facility", "crash_site", "near_bunker", "porchlight", "porchlight_awake", "porchlight_open"}, b))
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    String place = StringArgumentType.getString(ctx, "place");
                                    if (place.startsWith("porchlight")) {
                                        // The hangar deck, just inside the mouth, facing the airlock.
                                        var ship = com.tmac2k.allclear.sky.Ship.Data.get(p.server).origin();
                                        if (ship == null) return 0;
                                        com.tmac2k.allclear.sky.Ship.drawNow(p.server.overworld());                                        if (!place.equals("porchlight")) com.tmac2k.allclear.sky.Ship.wakeNow(p.server.overworld());
                                        if (place.equals("porchlight_open")) com.tmac2k.allclear.sky.Ship.openNow(p.server.overworld());
                                        p.teleportTo(p.server.overworld(), ship.getX() + 132.5, ship.getY() + 13, ship.getZ() + 0.5, 90F, 0F);
                                        return 1;
                                    }
                                    var at = com.tmac2k.allclear.worldgen.Anchors.block(p.serverLevel().getSeed(), place);
                                    if (at.isEmpty()) return 0;
                                    // Just outside, so you walk in: 40 blocks short, toward spawn.
                                    var c = at.get();
                                    var spawn = p.serverLevel().getSharedSpawnPos();
                                    double dx = spawn.getX() - c.getX(), dz = spawn.getZ() - c.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
                                    int x = c.getX() + (int) (dx / len * 40), z = c.getZ() + (int) (dz / len * 40);
                                    p.serverLevel().getChunk(x >> 4, z >> 4);
                                    int y = p.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                                    float yaw = (float) Math.toDegrees(Math.atan2(-(c.getX() - x), c.getZ() - z));
                                    p.teleportTo(p.serverLevel(), x + 0.5, y, z + 0.5, yaw, 0F);
                                    return 1;
                                })))
                .then(Commands.literal("intro")
                        .then(Commands.literal("status")
                                .executes(ctx -> introStatus(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> introStatus(ctx, EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("world")
                                .then(Commands.literal("on").executes(ctx -> introWorld(ctx, true)))
                                .then(Commands.literal("off").executes(ctx -> introWorld(ctx, false))))
                        .then(Commands.literal("play").then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                                    if (!com.tmac2k.allclear.cinematic.Act0Server.playNow(p)) {
                                        ctx.getSource().sendFailure(Component.translatable("command.allclear.intro.unsupported", p.getDisplayName()));
                                        return 0;
                                    }
                                    return reply(ctx, "command.allclear.intro.play", p.getDisplayName());
                                })))
                        .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                                    state(ctx).editIntro(intro -> intro.reset(p.getUUID()));
                                    return reply(ctx, "command.allclear.intro.reset", p.getDisplayName());
                                })))));
    }

    private static int introStatus(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        var intro = state(ctx).intro();
        var r = intro.record(player.getUUID());
        String how = r.failed ? "error" : r.skipped ? "skipped" : "-";
        String last = r.lastSceneId.isEmpty() ? String.valueOf(r.lastScene + 1) : r.lastSceneId;
        return reply(ctx, "command.allclear.intro.status", intro.isWorldEligible() ? "on" : "off",
                player.getDisplayName(), r.status.name().toLowerCase(java.util.Locale.ROOT), how, last, r.starts,
                com.tmac2k.allclear.cinematic.Act0Server.isWatching(player) ? "yes" : "no");
    }

    private static int introWorld(CommandContext<CommandSourceStack> ctx, boolean on) {
        state(ctx).editIntro(intro -> intro.setWorldEligible(on));
        return reply(ctx, on ? "command.allclear.intro.world.on" : "command.allclear.intro.world.off");
    }

    private static AllClearState state(CommandContext<CommandSourceStack> ctx) {
        return AllClearState.get(ctx.getSource().getServer());
    }

    /** Dev: the first free block over the real ground at a column, down through plants, leaves and tree trunks. */
    private static BlockPos devGround(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        while (m.getY() > level.getMinBuildHeight()) {
            var below = level.getBlockState(m.below());
            if (below.isAir() || below.canBeReplaced() || below.is(net.minecraft.tags.BlockTags.LEAVES) || below.is(net.minecraft.tags.BlockTags.LOGS))
                m.move(0, -1, 0);
            else break;
        }
        return m.immutable();
    }

    /** Dev: builds a design (e.g. {@code ruin 1} for a ruined house) a few blocks in front of the caller. */
    private static int build(CommandContext<CommandSourceStack> ctx) {
        String design = StringArgumentType.getString(ctx, "design");
        int variant = IntegerArgumentType.getInteger(ctx, "variant");
        ServerLevel level = ctx.getSource().getLevel();
        Vec3 p = ctx.getSource().getPosition();
        BlockPos at = BlockPos.containing(p.x + 6, p.y, p.z);
        at = new BlockPos(at.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()), at.getZ());
        boolean ok = com.tmac2k.allclear.worldgen.Builder.buildNow(level, design, at, net.minecraft.world.level.block.Rotation.NONE,
                level.getRandom().nextLong(), variant, 48);
        return ok ? reply(ctx, "command.allclear.build.done", design, variant, at.toShortString())
                : reply(ctx, "command.allclear.build.unknown", design);
    }

    /** Lists the crew trail's markers, or with a number, teleports the caller a few blocks short of that marker, facing it. */
    private static int trail(CommandContext<CommandSourceStack> ctx, int index) throws CommandSyntaxException {
        var markers = com.tmac2k.allclear.worldgen.CrewTrailFeature.markers(ctx.getSource().getLevel().getSeed());
        if (markers.isEmpty()) return reply(ctx, "command.allclear.trail.none");
        if (index < 0) {
            for (var m : markers)
                ctx.getSource().sendSuccess(() -> Component.translatable("command.allclear.trail.marker",
                        m.index(), m.kind().name().toLowerCase(java.util.Locale.ROOT), m.x(), m.z()), false);
            return markers.size();
        }
        if (index >= markers.size()) return reply(ctx, "command.allclear.trail.range", markers.size() - 1);
        var m = markers.get(index);
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = ctx.getSource().getLevel();
        level.getChunk(m.x() >> 4, m.z() >> 4);   // generate it first, so the height is real
        double px = m.x() + 0.5 - m.ux() * 5, pz = m.z() + 0.5 - m.uz() * 5;
        int py = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(px), (int) Math.floor(pz));
        player.teleportTo(level, px, py + 0.5, pz, 0, 0);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                new Vec3(m.x() + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.x(), m.z()) + 0.5, m.z() + 0.5));
        return reply(ctx, "command.allclear.trail.marker", m.index(), m.kind().name().toLowerCase(java.util.Locale.ROOT), m.x(), m.z());
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, String key, Object... args) {
        ctx.getSource().sendSuccess(() -> Component.translatable(key, args), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        AllClearState s = state(ctx);
        ServerLevel level = ctx.getSource().getLevel();
        String moon = HuntNight.currentLunarEvent(level).map(Object::toString).orElse("-");
        return reply(ctx, "command.allclear.status", s.getAct(),
                s.isStewardDestroyed() ? "destroyed" : "online",
                s.getHuntMode().name().toLowerCase(), HuntNight.isActive(level) ? "yes" : "no", moon);
    }

    private static int huntStatus(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        return reply(ctx, "command.allclear.huntnight", state(ctx).getHuntMode().name().toLowerCase(),
                HuntNight.isActive(level) ? "yes" : "no",
                HuntNight.currentLunarEvent(level).map(Object::toString).orElse("-"));
    }

    private static int face(CommandContext<CommandSourceStack> ctx, boolean open) throws CommandSyntaxException {
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (e instanceof FacsimileEntity f) {
                f.setFaceOpen(open);
                n++;
            }
        }
        return reply(ctx, open ? "command.allclear.face.open" : "command.allclear.face.close", n);
    }

    private static int role(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        FacsimileEntity.Role role = FacsimileEntity.Role.byId(StringArgumentType.getString(ctx, "role"));
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (e instanceof FacsimileEntity f) {
                if (role == FacsimileEntity.Role.SENTRY) f.setHome(f.blockPosition());
                f.setRole(role);
                n++;
            }
        }
        return reply(ctx, "command.allclear.role", n, role.id());
    }

    private static int home(CommandContext<CommandSourceStack> ctx, BlockPos pos) throws CommandSyntaxException {
        int n = 0;
        for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
            if (e instanceof FacsimileEntity f) {
                f.setHome(pos);
                n++;
            }
        }
        return reply(ctx, "command.allclear.home", n, pos.toShortString());
    }


    /**
     * W4: the Act 1 carry scene. Rescuers appear a short way in front of the player, each with a
     * sleeping crew member over its shoulders, and walk away into the dark until they're gone.
     */
    private static int carryScene(CommandContext<CommandSourceStack> ctx, int count) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        if (look.lengthSqr() < 0.01) look = new Vec3(0, 0, 1);
        Vec3 side = new Vec3(-look.z, 0, look.x);
        AllClearState state = AllClearState.get(level);
        Collection<Entity> spawned = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            double offset = (i - (count - 1) / 2.0) * 2.5;
            Vec3 at = player.position().add(look.scale(8 + (i % 2) * 2)).add(side.scale(offset));
            Vec3 to = at.add(look.scale(80));
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at));
            BlockPos dest = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(to));

            FacsimileEntity rescuer = ModEntities.FACSIMILE.get().create(level);
            CrewEntity crew = ModEntities.CREW.get().create(level);
            if (rescuer == null || crew == null) continue;
            float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
            rescuer.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, yaw, 0F);
            rescuer.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), MobSpawnType.EVENT, null);
            rescuer.setVariant(FacsimileEntity.Variant.ANDROID);
            rescuer.setRole(FacsimileEntity.Role.RESCUER);
            rescuer.setCarryTo(Vec3.atBottomCenterOf(dest));
            level.addFreshEntity(rescuer);

            crew.setVariant(state.takeNextCrewVariant());
            crew.moveTo(rescuer.getX(), rescuer.getY() + 1.5, rescuer.getZ(), yaw, 0F);
            crew.setCrewState(CrewEntity.State.CAPTIVE);
            level.addFreshEntity(crew);
            crew.startRiding(rescuer, true);
            spawned.add(rescuer);
        }
        return reply(ctx, "command.allclear.scene.carry", spawned.size());
    }
}
