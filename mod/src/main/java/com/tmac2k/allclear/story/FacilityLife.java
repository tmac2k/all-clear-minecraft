package com.tmac2k.allclear.story;

import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.block.MonitorBlock;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.design.Facility.Room;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Polish plan C7, detail and life inside STEWARD's facility, all at run time so it reaches facilities generated
 * before it existed:
 * <ul>
 *   <li><b>Terminals.</b> Screens on the walls of every zone, each with a STEWARD log line of its zone (crew vitals
 *   in the pods, batch counts in the growth chambers, the landing-site list in the map room, ALL CLEAR drafts in
 *   the corridors, directives in the hex hall). Look at one and its line shows over your hotbar; use it to read the
 *   next one into your chat. The facility gets its screens the first time someone walks in ({@link #fitTerminals}),
 *   only on its own wall blocks, and the map room's six screens read too.</li>
 *   <li><b>Moving light.</b> Every couple of seconds a mote of light runs along a strip near you.</li>
 *   <li><b>Sentries.</b> The android sentries near you turn their heads to follow you ({@link FacsimileEntity#setWatcher})
 *   instead of sounding the alarm, and walk a short patrol once alerted: hit one, or start STEWARD's fight.</li>
 * </ul>
 */
public final class FacilityLife {
    private FacilityLife() {}

    /** A screen: the wall cell it replaces (local frame) and the way it faces into the room. */
    public record Terminal(String zone, int x, int y, int z, Direction facing) {}

    /** The screens fitted into each zone's walls; a spot that isn't plain facility wall (a rib, a bay, a strip) is skipped. */
    public static final Terminal[] TERMINALS = {
            new Terminal("entry", -11, 2, -31, Direction.EAST), new Terminal("entry", 11, 2, -31, Direction.WEST),
            new Terminal("corridor", -3, 2, -11, Direction.EAST), new Terminal("corridor", 3, 2, -6, Direction.WEST),
            new Terminal("corridor", 3, 2, -14, Direction.WEST),
            new Terminal("corridor", 9, 2, 0, Direction.WEST),      // the dead end at the cross corridor's east end
            new Terminal("vault_stair", -25, 2, -26, Direction.EAST), new Terminal("vault_stair", -16, 2, -35, Direction.SOUTH),
            new Terminal("pods", 14, 2, -25, Direction.SOUTH), new Terminal("pods", 26, 2, -25, Direction.SOUTH),
            new Terminal("pods", 14, 2, -5, Direction.NORTH), new Terminal("pods", 20, 2, -5, Direction.NORTH),
            new Terminal("growth", 35, 2, 12, Direction.WEST), new Terminal("growth", 35, 2, 26, Direction.WEST),
            new Terminal("growth", 14, 2, 5, Direction.SOUTH), new Terminal("growth", 20, 2, 35, Direction.NORTH),
            new Terminal("hex_hall", -35, 2, 24, Direction.EAST), new Terminal("hex_hall", -35, 2, 29, Direction.EAST),
            new Terminal("hex_hall", -35, 2, 21, Direction.EAST), new Terminal("hex_hall", 6, 2, 26, Direction.WEST),
    };

    /** How many lines each zone's screens carry (message.allclear.terminal.ZONE.N, from 1). */
    public static final Map<String, Integer> LINES = Map.of(
            "entry", 4, "corridor", 4, "vault_stair", 3, "pods", 5, "growth", 4, "map", 4, "hex_hall", 4);

    public static final String FITTED = "facility_terminals:";

    // ---------------------------------------------------------------- terminals

    /** Whether a cell is the facility's own wall: a screen may replace it. Never a player's block, never a light. */
    static boolean wall(BlockState s) {
        return s.is(Blocks.CYAN_TERRACOTTA) || s.is(Blocks.BLACK_CONCRETE) || s.is(Blocks.POLISHED_BLACKSTONE)
                || s.is(ModBlocks.BLACK_GLOSSY_PANEL.get());
    }

    /**
     * Fits the screens into this facility's walls, once per facility (once all their cells are loaded). Returns
     * how many were placed this call.
     */
    public static int fitTerminals(ServerLevel level, Arena frame) {
        var state = com.tmac2k.allclear.world.AllClearState.get(level);
        String key = FITTED + frame.origin().asLong();
        if (state.has(key)) return 0;
        for (Terminal t : TERMINALS) if (!level.isLoaded(frame.world(t.x(), t.y(), t.z()))) return 0;
        int placed = 0;
        for (Terminal t : TERMINALS) {
            BlockPos at = frame.world(t.x(), t.y(), t.z());
            Direction face = frame.rot().rotate(t.facing());
            BlockPos front = at.relative(face);
            if (!wall(level.getBlockState(at)) || !level.getBlockState(front).isAir()) continue;
            // A dim screen: day 6 of the monitor's seven reads calm and low (day 7 is the black one).
            level.setBlock(at, ModBlocks.MONITOR.get().defaultBlockState().setValue(MonitorBlock.FACING, face).setValue(MonitorBlock.DAY, 1 + Math.floorMod(t.x() + t.z(), 6)), Block.UPDATE_ALL);
            placed++;
        }
        state.firstTime(key);
        com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] fitted {} facility terminals at {}", placed, frame.origin());
        return placed;
    }

    /** Which zone a local cell (a screen's, or one just in front of it) belongs to. */
    public static String zone(BlockPos local) {
        for (Terminal t : TERMINALS) if (t.x() == local.getX() && t.y() == local.getY() && t.z() == local.getZ()) return t.zone();
        for (Direction d : new Direction[] {null, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos p = d == null ? local : local.relative(d);
            Room r = FacilityGuide.roomAt(p);
            if (r != null) return r.name();
        }
        return "corridor";
    }

    /** The translation key of line {@code n} (any int) of a zone. */
    public static String line(String zone, int n) {
        int count = LINES.getOrDefault(zone, LINES.get("corridor"));
        if (!LINES.containsKey(zone)) zone = "corridor";
        return "message.allclear.terminal." + zone + "." + (1 + Math.floorMod(n, count));
    }

    /** Which screen each player last read by hand, and how many times, so using it again reads on. */
    private static final Map<UUID, long[]> READ = new HashMap<>();

    /** A screen's own first line: fixed by its position, so neighbours differ. */
    static int base(BlockPos world) {
        return (int) (Math.floorMod(world.asLong() * 0x9E3779B97F4A7C15L >>> 40, 997));
    }

    static Component text(ServerLevel level, String zone, int n) {
        if (com.tmac2k.allclear.world.AllClearState.get(level).isStewardDestroyed())
            return Component.translatable("message.allclear.terminal.dark").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
        return Component.translatable(line(zone, n)).withStyle(ChatFormatting.DARK_AQUA);
    }

    /** The map room's own six screens (local x, y, z), drawn with the room by the facility design. */
    public static final int[][] MAP_SCREENS = {{-27, 4, -14}, {-19, 4, -14}, {-11, 4, -14}, {-34, 4, 9}, {-34, 4, 14}, {-33, 4, -14}};

    /** Whether a local cell is one of the facility's own screens (a fitted terminal or a map-room screen), not a player's monitor. */
    public static boolean isTerminal(BlockPos local) {
        for (Terminal t : TERMINALS) if (t.x() == local.getX() && t.y() == local.getY() && t.z() == local.getZ()) return true;
        for (int[] m : MAP_SCREENS) if (m[0] == local.getX() && m[1] == local.getY() && m[2] == local.getZ()) return true;
        return false;
    }

    /**
     * Using one of the facility's own screens (from {@link StoryEvents}' right-click): reads its next line into chat
     * instead of stepping its day. A monitor a player placed anywhere else steps its day as usual. Returns true when
     * it handled the click.
     */
    public static boolean onMonitor(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        if (!level.getBlockState(pos).is(ModBlocks.MONITOR.get())) return false;
        Arena frame = Arena.find(player);
        if (frame == null || !isTerminal(frame.local(pos))) return false;
        long[] last = READ.get(player.getUUID());
        int clicks = last != null && last[0] == pos.asLong() ? (int) last[1] + 1 : 0;
        READ.put(player.getUUID(), new long[] {pos.asLong(), clicks});
        String zone = zone(frame.local(pos));
        if (line(zone, base(pos) + clicks).equals("message.allclear.terminal.pods.5")) Story.award(player, "log_corrected_seen");   // C4 / C11
        player.sendSystemMessage(Ledger.isLedger(frame.local(pos)) ? Ledger.line(player, clicks) : text(level, zone, base(pos) + clicks));   // C6
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.3F, 1.8F);
        return true;
    }

    /** Looking at a screen within reach: its line over the hotbar, kept up while you read. */
    static void glance(ServerPlayer player, ServerLevel level, Arena frame) {
        if (Endings.defending(player)) return;   // the fight's own prompts have the action bar
        HitResult hit = player.pick(5.0, 0F, false);
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = bh.getBlockPos();
        if (!level.getBlockState(pos).is(ModBlocks.MONITOR.get()) || !isTerminal(frame.local(pos))) return;
        long[] last = READ.get(player.getUUID());
        int clicks = last != null && last[0] == pos.asLong() ? (int) last[1] : 0;
        if (line(zone(frame.local(pos)), base(pos) + clicks).equals("message.allclear.terminal.pods.5")) Story.award(player, "log_corrected_seen");   // C4 / C11
        player.displayClientMessage(Ledger.isLedger(frame.local(pos)) ? Ledger.line(player, clicks) : text(level, zone(frame.local(pos)), base(pos) + clicks), true);   // C6
    }

    // ---------------------------------------------------------------- moving light

    /** Each player's strip cells near them, and where (and when) they were gathered. */
    private record Strips(BlockPos at, long when, List<BlockPos> cells) {}
    private static final Map<UUID, Strips> STRIPS = new HashMap<>();
    static final int STRIP_RANGE = 10;

    /** Every light strip within {@link #STRIP_RANGE} of a point. */
    public static List<BlockPos> strips(ServerLevel level, BlockPos centre) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-STRIP_RANGE, -3, -STRIP_RANGE), centre.offset(STRIP_RANGE, 6, STRIP_RANGE)))
            if (level.getBlockState(p).getBlock() instanceof LightStripBlock) out.add(p.immutable());
        return out;
    }

    /** The axis a strip runs along, from its facing and its quarter turn. */
    public static Direction.Axis runAxis(BlockState s) {
        Direction f = s.getValue(LightStripBlock.FACING);
        boolean across = s.getValue(LightStripBlock.ACROSS);
        return switch (f.getAxis()) {
            case Y -> across ? Direction.Axis.X : Direction.Axis.Z;
            case Z -> across ? Direction.Axis.X : Direction.Axis.Y;
            default -> across ? Direction.Axis.Z : Direction.Axis.Y;
        };
    }

    /**
     * Which way a pulse can run from this strip cell: toward a neighbour that is the same strip, or null on a lone
     * cell. {@code prefer} picks between the two ways when both are open.
     */
    @Nullable
    public static Direction runFrom(ServerLevel level, BlockPos p, boolean prefer) {
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof LightStripBlock)) return null;
        Direction.Axis axis = runAxis(s);
        Direction a = Direction.fromAxisAndDirection(axis, prefer ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        if (level.getBlockState(p.relative(a)).is(s.getBlock())) return a;
        if (level.getBlockState(p.relative(a.getOpposite())).is(s.getBlock())) return a.getOpposite();
        return null;
    }

    /** A mote of light running a few blocks along a strip near the player, every two seconds; sent to them alone. */
    static void pulse(ServerPlayer player, ServerLevel level) {
        if (player.tickCount % 40 != 0) return;
        long now = level.getGameTime();
        Strips s = STRIPS.get(player.getUUID());
        if (s == null || now - s.when() > 200 || now < s.when() || !s.at().closerThan(player.blockPosition(), 4)) {
            s = new Strips(player.blockPosition(), now, strips(level, player.blockPosition()));
            STRIPS.put(player.getUUID(), s);
        }
        if (s.cells().isEmpty()) return;
        var rnd = player.getRandom();
        for (int tries = 0, sent = 0; tries < 6 && sent < 2; tries++) {
            BlockPos p = s.cells().get(rnd.nextInt(s.cells().size()));
            Direction run = runFrom(level, p, rnd.nextBoolean());
            if (run == null) continue;
            Direction f = level.getBlockState(p).getValue(LightStripBlock.FACING);
            double x = p.getX() + 0.5 - f.getStepX() * 0.4, y = p.getY() + 0.5 - f.getStepY() * 0.4, z = p.getZ() + 0.5 - f.getStepZ() * 0.4;
            // count 0: the offsets are the mote's velocity, so it glides along the line and fades.
            // B3: amber once the Facility is alert, red from level 2.
            int alert = FacilityAlert.level();
            boolean surge = LatticeSurge.surging(level, Arena.find(player) == null ? new Arena(BlockPos.ZERO, net.minecraft.world.level.block.Rotation.NONE) : Arena.find(player));   // B7: cyan in a surge
            net.minecraft.core.particles.ParticleOptions mote = surge ? new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.3F, 0.9F, 1F), 1.2F) : alert <= 0 ? ParticleTypes.END_ROD
                    : new net.minecraft.core.particles.DustParticleOptions(alert == 1 ? new org.joml.Vector3f(1F, 0.6F, 0.1F) : new org.joml.Vector3f(0.95F, 0.12F, 0.1F), 1.2F);
            level.sendParticles(player, mote, false, x, y, z, 0, run.getStepX(), run.getStepY(), run.getStepZ(), 0.3);
            sent++;
        }
    }

    // ---------------------------------------------------------------- sentries

    /** The sentries near you watch you; while STEWARD's fight is on they walk. */
    static void sentries(ServerPlayer player, ServerLevel level) {
        boolean fight = Endings.defending(player);
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, player.getBoundingBox().inflate(24),
                e -> e.getRole() == FacsimileEntity.Role.SENTRY && !e.isDark())) {
            f.setWatcher(true);
            if (fight) f.alert(100);
        }
    }

    // ---------------------------------------------------------------- the tick

    /**
     * From {@link FacilityGuide#tick}, once a second, for a player inside a facility's frame. Once STEWARD is gone the
     * screens read NO SIGNAL, the strips stop pulsing and the sentries are dark anyway.
     */
    static void tick(ServerPlayer player, ServerLevel level, Arena frame) {
        BlockPos local = frame.local(player.blockPosition());
        if (local.getY() < -2 || local.getY() > 30) return;
        fitTerminals(level, frame);
        glance(player, level, frame);
        if (com.tmac2k.allclear.world.AllClearState.get(level).isStewardDestroyed()) return;
        pulse(player, level);
        LatticeSurge.tick(player, level, frame);   // B7: the floor surges
        if (player.tickCount % 60 == 0) sentries(player, level);
    }

    static void forget(UUID id) {
        READ.remove(id);
        LatticeSurge.forget(id);
        STRIPS.remove(id);
    }

    /** Server stopped (or another world opened): game times and strip cells from the last one mean nothing here. */
    static void clearAll() {
        READ.clear();
        LatticeSurge.clearAll();
        STRIPS.clear();
    }
}
