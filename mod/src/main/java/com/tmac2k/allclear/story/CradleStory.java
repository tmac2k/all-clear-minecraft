package com.tmac2k.allclear.story;

import com.tmac2k.allclear.block.SurveyBeaconBlock;
import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradlePlan;
import com.tmac2k.allclear.cradle.CradleSite;
import com.tmac2k.allclear.cradle.rooms.Tunneler;
import java.util.Collection;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * CRADLE-01 in the story: ten quests and the way there. Four of them are on the story's main line, and Chapter 2's last
 * page waits for them: the gate, the Deep Hall, the Tunneler, the Reactor Hall. Nobody can be stuck on them: a world with no lab
 * gives all four, and a Tunneler already driven off counts as started. The lab becomes
 * known once a player has placed a Survey Beacon and the world has a place for it; without one, nothing is said.
 * Boxes are in the lab's own frame ({@link CradlePlan}) and turned with the site.
 */
public final class CradleStory {
    private CradleStory() {}

    static final BlockPos GATE = new BlockPos(-4, CradlePlan.TERRACE, 116);
    /** Walking into this has reached the gate. */
    private static final CradlePlan.Box AT_GATE = new CradlePlan.Box(-14, 97, 106, 8, 108, 126);
    /** Nobody further than this from the middle of the site is looked at. */
    static final int NEAR = 300;
    /** How near a switch a player stands to be there when it is pulled. */
    static final int BY = 32;
    /** One corner of the reactor shell in the Reactor Hall: a formed reactor answers from any of its casing. */
    public static final BlockPos REACTOR = new BlockPos(37, 15, 153);
    /** How near a running reactor a player has to be to have been there. */
    static final int WARM = 64;
    /** What the main line waits for. */
    static final List<String> REQUIRED = List.of("cradle_heard", "cradle_found", "cradle_deep", "cradle_drive", "cradle_reactor");
    static final String LOOP = "W2:main", ORE = "W5:line";

    public static void register(IEventBus bus) {
        bus.addListener((ServerTickEvent.Post e) -> {
            int now = e.getServer().getTickCount();
            CradleSite.Data d = null;
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) {
                if ((now + p.getId()) % 20 != 0 || p.level().dimension() != Level.OVERWORLD || p.isSpectator()) continue;
                if (d == null) d = CradleSite.Data.get(e.getServer());
                look(p, d.origin(), d.rotation());
            }
        });
        bus.addListener(CradleStory::placed);
        bus.addListener(CradleStory::used);
        for (String id : List.of(LOOP, Tunneler.SWITCH, ORE))
            CradleControls.when(id, (level, at, on, player) -> pulled(id, at, player, level.players()));
    }

    // ---------------------------------------------------------------- where

    static BlockPos world(BlockPos origin, Rotation r, BlockPos lab) {
        return origin.offset(lab.rotate(r));
    }

    public static BlockPos lab(BlockPos origin, Rotation r, BlockPos world) {
        Rotation back = r == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : r == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : r;
        return world.subtract(origin).rotate(back);
    }

    private static boolean in(CradlePlan.Box b, BlockPos p) {
        return p.getX() >= b.x0() && p.getX() <= b.x1() && p.getY() >= b.y0() && p.getY() <= b.y1() && p.getZ() >= b.z0() && p.getZ() <= b.z1();
    }

    private static boolean in(String card, BlockPos p) {
        return CradlePlan.CARDS.get(card).boxes().stream().anyMatch(b -> in(b, p));
    }

    // ---------------------------------------------------------------- the events

    /** One look at a player: the lab heard of, and where they are in it. */
    public static void look(ServerPlayer p, @Nullable BlockPos origin, Rotation r) {
        if (origin == null) {
            if (Story.has(p, "beacon_placed") && CradleSite.none(p.server)) for (String e : REQUIRED) Story.award(p, e);
            return;
        }
        if (!Story.has(p, "cradle_heard") && Story.has(p, "beacon_placed")) {
            Story.award(p, "cradle_heard");
            Thoughts.think(p, "cradle_heard");
            tellWay(p, world(origin, r, GATE));
        }
        BlockPos middle = world(origin, r, new BlockPos((CradlePlan.X0 + CradlePlan.X1) / 2, 0, (CradlePlan.Z0 + CradlePlan.Z1) / 2));
        double dx = p.getX() - middle.getX(), dz = p.getZ() - middle.getZ();
        if (dx * dx + dz * dz > NEAR * NEAR) return;
        BlockPos at = lab(origin, r, p.blockPosition());
        if (in(AT_GATE, at)) reached(p, "cradle_found");
        if (in("D1", at)) {
            reached(p, "cradle_deep");
            if (!Story.has(p, "cradle_drive") && CradleSite.tunnelerGone(p.serverLevel())) reached(p, "cradle_drive");
        }
        if (in("H3", at)) reached(p, "cradle_reactor");
        if (in("T12", at)) reached(p, "cradle_garden");
        if (at.closerThan(REACTOR, WARM) && !Story.has(p, "cradle_lit") && burning(p.level(), world(origin, r, REACTOR))) reached(p, "cradle_lit");
        if (Story.has(p, "cradle_lit") && !Story.has(p, "cradle_pellet") && p.blockPosition().closerThan(world(origin, r, com.tmac2k.allclear.cradle.rooms.Plant.CHAMBER), 12) && com.tmac2k.allclear.cradle.CradlePlant.pellet(p.serverLevel(), world(origin, r, com.tmac2k.allclear.cradle.rooms.Plant.CHAMBER))) reached(p, "cradle_pellet");
    }

    /** Anything done in the lab has found it too: whoever digs in, or never placed a beacon, still gets the quests. */
    private static void reached(ServerPlayer p, String event) {
        Story.award(p, "cradle_heard");
        Story.award(p, "cradle_found");
        Story.award(p, event);
        if (SAID.contains(event)) Thoughts.think(p, event);
    }

    /** The moments of the main path, each with a line of the player's own. */
    private static final java.util.Set<String> SAID = java.util.Set.of("cradle_found", "cradle_deep", "cradle_drive", "cradle_reactor", "cradle_lit", "cradle_pellet");

    /** Whether the reactor this casing belongs to is whole and burning fuel. Mekanism by name: it is not there to build against. */
    static boolean burning(Level level, BlockPos casing) {
        if (!level.isLoaded(casing)) return false;
        var be = level.getBlockEntity(casing);
        if (be == null || !BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getNamespace().equals("mekanismgenerators")) return false;
        try {
            Object m = be.getClass().getMethod("getMultiblock").invoke(be);
            return (boolean) m.getClass().getMethod("isFormed").invoke(m) && m.getClass().getField("lastBurnRate").getDouble(m) > 0;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** A switch pulled by somebody, either way: everyone near it was there. */
    public static void pulled(String id, BlockPos at, @Nullable ServerPlayer by, Collection<ServerPlayer> others) {
        if (by == null) return;
        var there = new java.util.HashSet<ServerPlayer>();
        there.add(by);
        for (ServerPlayer p : others) if (p.blockPosition().closerThan(at, BY)) there.add(p);
        for (ServerPlayer p : there) {
            if (id.equals(LOOP)) reached(p, "cradle_loop");
            else if (id.equals(ORE)) reached(p, "cradle_ore");
            else if (id.equals(Tunneler.SWITCH)) reached(p, "cradle_drive");
        }
    }

    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().dimension() != Level.OVERWORLD || !e.getPlacedBlock().hasBlockEntity()) return;
        var d = CradleSite.Data.get(p.server);
        put(p, e.getPos(), e.getPlacedBlock(), d.origin(), d.rotation());
    }

    /** A block with insides set down by a player: a Builder in the pit, or a machine on a marked square. */
    public static void put(ServerPlayer p, BlockPos pos, BlockState state, @Nullable BlockPos origin, Rotation r) {
        if (origin == null) return;
        BlockPos at = lab(origin, r, pos);
        if (at.getX() < CradlePlan.X0 || at.getX() > CradlePlan.X1 || at.getZ() < CradlePlan.Z0 || at.getZ() > CradlePlan.Z1) return;
        if (BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("rftoolsbuilder:builder") && in("C4", at))
            reached(p, "cradle_pit");
        if (onSquare(p.level(), pos.below())) reached(p, "cradle_square");
    }

    /** A marked square is a small plate in a white line with orange corners, so there is orange within two of any of it. */
    private static boolean onSquare(Level level, BlockPos floor) {
        BlockState f = level.getBlockState(floor);
        if (!f.is(Blocks.ORANGE_CONCRETE) && !f.is(Blocks.WHITE_CONCRETE) && !f.is(Blocks.GRAY_CONCRETE)
                && !BuiltInRegistries.BLOCK.getKey(f.getBlock()).toString().equals("create:industrial_iron_block")) return false;
        for (BlockPos q : BlockPos.betweenClosed(floor.offset(-2, 0, -2), floor.offset(2, 0, 2)))
            if (level.getBlockState(q).is(Blocks.ORANGE_CONCRETE)) return true;
        return false;
    }

    // ---------------------------------------------------------------- the way there

    /** Where the gate of a lab sited here stands. */
    public static BlockPos gateAt(BlockPos origin, Rotation r) {
        return world(origin, r, GATE);
    }

    /** The gate, while there is a lab this player has heard of and not reached; else null. */
    @Nullable
    static GlobalPos gate(ServerPlayer p) {
        if (!Story.has(p, "cradle_heard") || Story.has(p, "cradle_found")) return null;
        var d = CradleSite.Data.get(p.server);
        return d.origin() == null ? null : GlobalPos.of(Level.OVERWORLD, world(d.origin(), d.rotation(), GATE));
    }

    /** The four cards of the main line, each with the way to the next place. Done by themselves where there is no lab. */
    static List<Guidance.Step> steps() {
        return List.of(step("cradle", "cradle_found"), step("cradle_deep", "cradle_deep"), step("cradle_drive", "cradle_drive"), step("cradle_reactor", "cradle_reactor"));
    }

    private static Guidance.Step step(String id, String event) {
        return Guidance.Step.when(id, p -> Story.has(p, event) || CradleSite.none(p.server)).at(p -> {
            if (id.equals("cradle")) return WayFinder.to(p, WayFinder.Place.CRADLE);
            var d = CradleSite.Data.get(p.server);
            if (d.origin() == null) return null;
            return GlobalPos.of(Level.OVERWORLD, world(d.origin(), d.rotation(), way(id, lab(d.origin(), d.rotation(), p.blockPosition()))));
        });
    }

    private static final BlockPos DEEP_TOP = new BlockPos(171, CradlePlan.WORKS, 139), DEEP_FOOT = new BlockPos(170, CradlePlan.DEEP, 138), HOT_TOP = new BlockPos(7, CradlePlan.WORKS, 116),
            REACTOR_HALL = new BlockPos(29, 15, 157);

    /** Where a card points from this height in the lab: the lift to take, or the place itself once on its level. */
    public static BlockPos way(String id, int y) {
        boolean deep = y < -10;
        return switch (id) {
            case "cradle_deep" -> deep ? DEEP_FOOT : DEEP_TOP;
            case "cradle_drive" -> deep ? Tunneler.LEVER : DEEP_TOP;
            case "cradle_reactor" -> deep ? DEEP_FOOT : y < 45 ? REACTOR_HALL : HOT_TOP;
            default -> GATE;
        };
    }

    /** The same from outdoors: the building whose lift is least out of the way, as the lifts down are all in the main hall. */
    public static BlockPos way(String id, BlockPos at) {
        BlockPos to = way(id, at.getY());
        if (at.getY() < 90 || to.getY() > 90) return to;
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (var l : CradlePlan.LIFTS) {
            if (!l.people() || !l.id().matches("L[0-9]+")) continue;
            boolean north = l.box().z0() < 112;
            BlockPos door = new BlockPos(l.box().x0() + 1, CradlePlan.TERRACE, north ? l.box().z1() + 2 : l.box().z0() - 2);
            double d = Math.sqrt(door.distSqr(at)) + Math.sqrt(door.atY(0).distSqr(to.atY(0)));
            if (d < least) {
                least = d;
                best = door;
            }
        }
        return best == null ? to : best;
    }

    /** The card when the story has nothing else on it: it never takes the place of a story step. */
    static Guidance.Objective idle(ServerPlayer p, Guidance.Objective otherwise) {
        GlobalPos gate = WayFinder.to(p, WayFinder.Place.CRADLE);
        return gate == null ? otherwise : new Guidance.Objective("cradle", 0, 0, gate, List.of(), 0, -1);
    }

    /** The beacon heard it, so any beacon gives the way, every time it is asked: also to somebody who has been there, or never placed one. */
    private static void used(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof SurveyBeaconBlock)) return;
        var d = CradleSite.Data.get(p.server);
        asked(p, d.origin(), d.rotation());
    }

    /** A beacon used by this player. Nothing where there is no lab. */
    public static void asked(ServerPlayer p, @Nullable BlockPos origin, Rotation r) {
        if (origin == null || p.level().dimension() != Level.OVERWORLD) return;
        if (Story.award(p, "cradle_heard")) Thoughts.think(p, "cradle_heard");
        tellWay(p, world(origin, r, GATE));
    }

    private static void tellWay(ServerPlayer p, BlockPos gate) {
        double dx = gate.getX() - p.getX(), dz = gate.getZ() - p.getZ();
        int bearing = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz))), 360);
        p.sendSystemMessage(Component.translatable("message.allclear.cradle.way", (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 10) * 10,
                Component.translatable("message.allclear.radio.dir." + com.tmac2k.allclear.block.RadioBlock.compass(bearing)),
                gate.getX(), gate.getZ()).withStyle(net.minecraft.ChatFormatting.AQUA));
    }
}
