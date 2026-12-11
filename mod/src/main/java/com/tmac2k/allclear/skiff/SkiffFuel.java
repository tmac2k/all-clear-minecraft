package com.tmac2k.allclear.skiff;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.tmac2k.allclear.AllClear;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The skiff's thrusters never run dry (stage 14). Create Propulsion has no infinite-fuel switch, and its burn
 * rate is pack-wide, so instead the skiff's own thrusters are topped back up to full once a second.
 * <p>
 * A skiff is known by its typewriter ({@link SkiffPilot} finds it the first time someone flies her). Its
 * thrusters are every Create Propulsion thruster in the same Sable plot, found once then. From then on they
 * are kept full whether anyone is at the typewriter or not (a skiff let go of keeps her throttles), until
 * the server stops. Old skiffs need nothing special: they are found the same way. Thrusters players build
 * on other craft are never touched, so they burn fuel as normal.
 */
public final class SkiffFuel {
    /** The thruster block, and the fuel an empty one is given (what ScoutLander fills them with). */
    static final ResourceLocation THRUSTER = ResourceLocation.parse("createpropulsion:thruster");
    static final ResourceLocation TURPENTINE = ResourceLocation.parse("createpropulsion:turpentine");
    /** Ticks between top-ups: at full throttle a thruster burns 20 mB a second, against a 100,000 mB tank. */
    static final int EVERY = 20;
    /** A plot bigger than this many blocks isn't a skiff; it isn't searched. */
    static final int MAX_SCAN = 200_000;

    /** Each known skiff, by its typewriter: its thrusters. */
    private static final Map<GlobalPos, List<BlockPos>> SKIFFS = new HashMap<>();

    private SkiffFuel() {}

    static void clear() {
        SKIFFS.clear();
        SEARCHED.clear();
    }

    /** Remembers a skiff from her typewriter and her plot's bounds (min and max corners), and fills her up now. */
    static void track(ServerLevel level, BlockPos typewriter, BlockPos min, BlockPos max) {
        GlobalPos key = GlobalPos.of(level.dimension(), typewriter.immutable());
        if (SKIFFS.containsKey(key)) return;
        List<BlockPos> thrusters = new ArrayList<>();
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume <= MAX_SCAN) {
            for (BlockPos p : BlockPos.betweenClosed(min, max))
                if (level.isLoaded(p) && isThruster(level, p)) thrusters.add(p.immutable());
        }
        SKIFFS.put(key, thrusters);
        if (!thrusters.isEmpty()) AllClear.LOGGER.info("[SKIFF] keeping {} thrusters full on the craft at {}", thrusters.size(), typewriter);
        for (BlockPos p : thrusters) topUp(level, p, fuel());
    }

    /** Once a second: every known skiff's thrusters back to full. A skiff whose thrusters are all gone is forgotten. */
    static void tick(MinecraftServer server) {
        if (SKIFFS.isEmpty() || server.getTickCount() % EVERY != 0) return;
        Fluid fuel = fuel();
        for (Iterator<Map.Entry<GlobalPos, List<BlockPos>>> it = SKIFFS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            ServerLevel level = server.getLevel(entry.getKey().dimension());
            if (level == null) continue;
            boolean any = false;
            for (BlockPos p : entry.getValue()) {
                if (!level.isLoaded(p)) {
                    any = true;          // unloaded: keep her for later
                    continue;
                }
                if (!isThruster(level, p)) continue;
                any = true;
                topUp(level, p, fuel);
            }
            if (!any) it.remove();
        }
    }

    /** Ticks between looks for craft nobody has flown from the typewriter yet. */
    static final int DISCOVER_EVERY = 100;
    /** Physics plots already searched, by dimension and box: each is searched once. */
    private static final java.util.Set<String> SEARCHED = new java.util.HashSet<>();

    /**
     * Every few seconds, our craft in any physics body not yet searched are found by their typewriter and kept full,
     * so a Pilgrim (or skiff) flown on her throttle levers alone, or after a restart or a park, never runs dry
     * (owner, Dec 10: "unlimited fuel for all thrusters"). Player-built craft have no such typewriter and are left be.
     */
    static void discover(MinecraftServer server) {
        if (server.getTickCount() % DISCOVER_EVERY != 0) return;
        for (ServerLevel level : server.getAllLevels()) {
            List<?> subs;
            try {
                subs = SkiffPilot.subLevels(level);
            } catch (ReflectiveOperationException | RuntimeException e) {
                return;   // no Sable: no craft
            }
            for (Object sub : subs) {
                try {
                    Object box = SkiffPilot.call(SkiffPilot.call(sub, "getPlot"), "getBoundingBox");
                    BlockPos min = new BlockPos((int) SkiffPilot.call(box, "minX"), (int) SkiffPilot.call(box, "minY"), (int) SkiffPilot.call(box, "minZ"));
                    BlockPos max = new BlockPos((int) SkiffPilot.call(box, "maxX"), (int) SkiffPilot.call(box, "maxY"), (int) SkiffPilot.call(box, "maxZ"));
                    String key = level.dimension().location() + " " + min + " " + max;
                    if (SEARCHED.contains(key)) continue;
                    long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
                    if (volume > MAX_SCAN) {
                        SEARCHED.add(key);
                        continue;
                    }
                    boolean loaded = true;
                    BlockPos typewriter = null;
                    for (BlockPos p : BlockPos.betweenClosed(min, max)) {
                        if (!level.isLoaded(p)) {
                            loaded = false;
                            break;
                        }
                        if (SkiffPilot.profileOf(level, p) != null) {
                            typewriter = p.immutable();
                            break;
                        }
                    }
                    if (!loaded) continue;   // try again once it's all loaded
                    SEARCHED.add(key);
                    if (typewriter != null) track(level, typewriter, min, max);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    AllClear.LOGGER.debug("[SKIFF] couldn't search a physics plot for a craft", e);
                }
            }
        }
    }

    static boolean isThruster(ServerLevel level, BlockPos p) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).equals(THRUSTER);
    }

    /** Turpentine, or water if Create Propulsion isn't loaded (then there are no thrusters anyway). */
    static Fluid fuel() {
        Fluid f = BuiltInRegistries.FLUID.get(TURPENTINE);
        return f == Fluids.EMPTY ? Fluids.WATER : f;
    }

    /**
     * Fills the block's first tank to its capacity with what it already holds, or with {@code empty} when it
     * holds nothing. Returns the millibuckets added (0 if it was full or has no tank).
     */
    public static int topUp(ServerLevel level, BlockPos pos, Fluid empty) {
        IFluidHandler tank = handler(level, pos);
        if (tank == null || tank.getTanks() == 0) return 0;
        FluidStack in = tank.getFluidInTank(0);
        int room = tank.getTankCapacity(0) - in.getAmount();
        if (room <= 0) return 0;
        FluidStack add = in.isEmpty() ? new FluidStack(empty, room) : in.copyWithAmount(room);
        return tank.fill(add, IFluidHandler.FluidAction.EXECUTE);
    }

    @Nullable
    private static IFluidHandler handler(ServerLevel level, BlockPos pos) {
        IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        if (h != null) return h;
        for (Direction d : Direction.values()) {
            h = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, d);
            if (h != null) return h;
        }
        return null;
    }
}
