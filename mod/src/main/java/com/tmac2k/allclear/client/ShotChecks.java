package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.sky.Canopy;
import com.tmac2k.allclear.story.Guidance;
import com.tmac2k.allclear.worldgen.design.StarterAircraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Development only: the {@link ShotDirector} steps that check the objective cards in the running game.
 * <pre>
 * card [label]            log the card's step, count and arrow
 * await &lt;step|*&gt; &lt;ticks&gt; wait until the card is on that step (* = any) and has an arrow; logs the wait and the slowest tick
 * gomarker [dy]           stand where the arrow points
 * usemarker | breakmarker right-click, or break, the block the arrow points at
 * has &lt;item&gt;              log how many the player holds
 * slow reset|&lt;label&gt;      start timing, or log the slowest server tick and client frame since
 * seekchoir               stand on one floor after another of the hold the arrow is on, until its Choir grows
 * rejoin                  after "leave": open the world just left
 * fly canopy              fly a fuelled Survey Flyer from here to CANOPY's deck and set down, with the player's own keys
 * </pre>
 */
final class ShotChecks {
    private ShotChecks() {}

    private static final int FLIGHT_LIMIT = 7200;
    private static String lastWorld;
    private static boolean opening;
    private static int waited;
    private static volatile long tickStart, slowTick, slowFrame, lastFrame;
    private static volatile Guidance.Objective now = Guidance.Objective.NONE;
    private static volatile BlockPos ring;
    private static int flight = -1, down;
    private static boolean outside;

    static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Pre e) -> tickStart = System.nanoTime());
        bus.addListener((ServerTickEvent.Post e) -> {
            slowTick = Math.max(slowTick, System.nanoTime() - tickStart);
            var players = e.getServer().getPlayerList().getPlayers();
            if (!players.isEmpty() && e.getServer().getTickCount() % 5 == 0) now = Guidance.current(players.get(0));
            ring = Canopy.origin(e.getServer());
        });
        bus.addListener((RenderFrameEvent.Pre e) -> {
            long t = System.nanoTime();
            if (lastFrame != 0) slowFrame = Math.max(slowFrame, t - lastFrame);
            lastFrame = t;
        });
        bus.addListener((ClientTickEvent.Pre e) -> {
            if (flight >= 0) steer(Minecraft.getInstance());
        });
    }

    private static void reset() {
        slowTick = slowFrame = 0;
    }

    private static String slowest() {
        return "slowest server tick " + slowTick / 1_000_000 + " ms, slowest frame " + slowFrame / 1_000_000 + " ms";
    }

    private static String describe(Minecraft mc) {
        var o = now;
        if (o.target() == null) return o.id() + " " + o.have() + "/" + o.need() + " no arrow " + o.checks();
        BlockPos at = o.target().pos();
        return o.id() + " " + o.have() + "/" + o.need() + " arrow " + at.toShortString() + ", "
                + (int) Math.hypot(at.getX() - mc.player.getX(), at.getZ() - mc.player.getZ()) + " blocks away " + o.checks();
    }

    /** Runs one step. Null: not one of these; false: not finished, ask again next tick. */
    static Boolean step(Minecraft mc, String name, String arg) {
        var server = mc.getSingleplayerServer();
        switch (name) {
            case "card" -> AllClear.LOGGER.info("[SHOTS] card {}: {}", arg, describe(mc));
            case "slow" -> {
                if (arg.equals("reset")) reset();
                else AllClear.LOGGER.info("[SHOTS] slow {}: {}", arg, slowest());
            }
            case "await" -> {
                String[] a = arg.split(" ");
                if (waited == 0) reset();
                var o = now;
                boolean there = (a[0].equals("*") || o.id().equals(a[0])) && o.target() != null;
                if (!there && ++waited < Integer.parseInt(a[1])) return false;
                AllClear.LOGGER.info("[SHOTS] await {} {} after {} ticks: {}; {}", a[0], there ? "OK" : "GAVE UP", waited, describe(mc), slowest());
                waited = 0;
            }
            case "has" -> server.execute(() -> {
                var p = player(mc);
                AllClear.LOGGER.info("[SHOTS] has {} = {}", arg, p.getInventory().countItem(BuiltInRegistries.ITEM.get(ResourceLocation.parse(arg))));
            });
            case "gomarker" -> {
                int up = arg.isBlank() ? 0 : Integer.parseInt(arg);
                server.execute(() -> {
                    var p = player(mc);
                    GlobalPos t = Guidance.current(p).target();
                    var level = t == null ? null : server.getLevel(t.dimension());
                    if (level == null) {
                        AllClear.LOGGER.info("[SHOTS] gomarker: no arrow");
                        return;
                    }
                    BlockPos at = t.pos();
                    level.getChunk(at);
                    // 0 and 64 stand for "height not known".
                    int y = at.getY() == 0 || at.getY() == 64 ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) : at.getY();
                    p.teleportTo(level, at.getX() + 0.5, y + up, at.getZ() + 0.5, p.getYRot(), 20);
                    AllClear.LOGGER.info("[SHOTS] gomarker {} y {}", at.toShortString(), y + up);
                });
            }
            case "usemarker", "breakmarker" -> server.execute(() -> {
                var p = player(mc);
                GlobalPos t = Guidance.current(p).target();
                if (t == null) return;
                var state = p.serverLevel().getBlockState(t.pos());
                Object result = name.equals("breakmarker") ? p.gameMode.destroyBlock(t.pos())
                        : p.gameMode.useItemOn(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                                new BlockHitResult(Vec3.atCenterOf(t.pos()), net.minecraft.core.Direction.UP, t.pos(), false));
                AllClear.LOGGER.info("[SHOTS] {} {} at {}: {}", name, state.getBlock(), t.pos().toShortString(), result);
            });
            // A hold's arrow has no height, and its Choir grows only round someone on a floor inside: try floors until it does.
            case "seekchoir" -> {
                var o = now;
                boolean grown = o.id().equals("choir") && o.target() != null && o.target().pos().getY() != 0;
                if (!grown && waited < 1500) {
                    if (waited++ % 125 == 0) server.execute(() -> standInHold(player(mc)));
                    return false;
                }
                AllClear.LOGGER.info("[SHOTS] seekchoir {} after {} ticks: {}", grown ? "OK" : "GAVE UP", waited, describe(mc));
                waited = 0;
            }
            case "rejoin" -> {
                if (!opening) {
                    if (!(mc.screen instanceof TitleScreen) || lastWorld == null) return false;
                    opening = true;
                    mc.createWorldOpenFlows().openWorld(lastWorld, () -> mc.setScreen(new TitleScreen()));
                    return false;
                }
                if (mc.player == null || mc.level == null || mc.screen != null) return false;
                opening = false;
                AllClear.LOGGER.info("[SHOTS] joined {} again", lastWorld);
            }
            case "fly" -> {
                return fly(mc);
            }
            default -> {
                return null;
            }
        }
        return true;
    }

    static void madeWorld(String name) {
        lastWorld = name;
    }

    private static ServerPlayer player(Minecraft mc) {
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
    }

    private static void standInHold(ServerPlayer p) {
        GlobalPos t = Guidance.current(p).target();
        if (t == null) return;
        var level = p.serverLevel();
        var spots = new java.util.ArrayList<BlockPos>();
        for (int dx = -16; dx <= 16; dx += 2)
            for (int dz = -16; dz <= 16; dz += 2) {
                int x = t.pos().getX() + dx, z = t.pos().getZ() + dz, top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                for (int y = top; y > top - 40; y--) {
                    BlockPos at = new BlockPos(x, y, z);
                    if (level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir() && level.getBlockState(at.below()).isSolidRender(level, at.below())
                            && level.structureManager().getAllStructuresAt(at).entrySet().stream().anyMatch(e -> level.structureManager().getStructureWithPieceAt(at, e.getKey()).isValid()))
                        spots.add(at);
                }
            }
        AllClear.LOGGER.info("[SHOTS] seekchoir: {} floors", spots.size());
        if (spots.isEmpty()) return;
        BlockPos at = spots.get(level.random.nextInt(spots.size()));
        p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), 10);
    }

    // ---------------------------------------------------------------- the flight

    private static boolean fly(Minecraft mc) {
        if (flight < 0) {
            if (ring == null) {
                AllClear.LOGGER.info("[SHOTS] fly: CANOPY has no place in this world");
                return true;
            }
            flight = down = 0;
            outside = false;
            mc.getSingleplayerServer().execute(() -> {
                var p = player(mc);
                var craft = ModEntities.SURVEY_FLYER.get().create(p.serverLevel());
                craft.moveTo(p.getX(), p.getY() + 0.5, p.getZ(), p.getYRot(), 0);
                StarterAircraft.fillFuel(craft);
                p.serverLevel().addFreshEntity(craft);
                AllClear.LOGGER.info("[SHOTS] fly: boarded {} at {}, CANOPY at {}", p.startRiding(craft, true), p.blockPosition().toShortString(), ring.toShortString());
            });
        }
        flight++;
        var craft = mc.player.getVehicle();
        if (flight % 100 == 0) AllClear.LOGGER.info("[SHOTS] fly {} ticks: {} riding {} to go {}", flight, mc.player.blockPosition().toShortString(),
                craft != null, (int) Math.hypot(ring.getX() + 50 - mc.player.getX(), ring.getZ() - mc.player.getZ()));
        boolean over = Math.abs(mc.player.getX() - ring.getX() - 50) < 24 && Math.abs(mc.player.getZ() - ring.getZ()) < 12;
        down = craft != null && craft.onGround() && over && craft.getY() > ring.getY() + 6 ? down + 1 : 0;
        if (down < 40 && flight < FLIGHT_LIMIT && (craft != null || flight < 60)) return false;
        AllClear.LOGGER.info("[SHOTS] fly {} after {} ticks at {}, ring {}", down >= 40 ? "LANDED" : craft == null ? "LOST THE CRAFT" : "GAVE UP", flight,
                mc.player.blockPosition().toShortString(), ring.toShortString());
        flight = -1;
        hold(false, false, false);
        return true;
    }

    /** What a player would do: climb above the deck, come in from the east, where the deck is, then let it down. */
    private static void steer(Minecraft mc) {
        if (mc.player == null || mc.player.getVehicle() == null || ring == null) return;
        var p = mc.player;
        double x = ring.getX() + (outside ? 50 : 230), z = ring.getZ(), dx = x - p.getX(), dz = z - p.getZ(), far = Math.hypot(dx, dz);
        if (!outside && far < 30) outside = true;
        double height = ring.getY() + 24 - p.getY();
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        boolean landing = outside && far < 8;
        if (!landing) p.setYRot(p.getYRot() + Mth.clamp(Mth.wrapDegrees(want - p.getYRot()), -6, 6));
        p.setXRot(10);
        boolean faces = Math.abs(Mth.wrapDegrees(want - p.getVehicle().getYRot())) < 25;
        // Near the station only at height; short of the deck, coast in bursts so it stops over it.
        boolean clear = far > 400 || height < 12;
        boolean forward = !landing && faces && clear && (far > 60 || p.tickCount % 20 < 6);
        hold(forward, !landing && height > 2, landing || height < -6);
    }

    private static void hold(boolean forward, boolean up, boolean down) {
        immersive_aircraft.client.KeyBindings.forward.setDown(forward);
        immersive_aircraft.client.KeyBindings.up.setDown(up);
        immersive_aircraft.client.KeyBindings.down.setDown(down);
    }
}
