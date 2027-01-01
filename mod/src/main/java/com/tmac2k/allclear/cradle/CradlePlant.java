package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cradle.rooms.Plant;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The lab's power plant ({@link Plant}) as a thing that runs: fills it once it stands, listens to the two levers, and looks in on it
 * four times a second. Nobody using the power must not stop the turbine, or the steam has nowhere to go: what is over, the lab burns.
 * If it does go wrong it is shut down before it is hurt. Mekanism by name only: it is not there to build against.
 */
public final class CradlePlant {
    private CradlePlant() {}

    /** The reactor's own lever, and the red one in the Control Room that stops it. */
    public static final String START = "H3:reactor", SCRAM = "H2:scram";
    /** mB of fuel a tick: forty thousand of steam, and a pellet's waste in about four minutes. */
    public static final double RATE = 2;
    /** What Pranab left in it: enough for one pellet and a little over. */
    public static final long CUPFUL = 12_000;
    private static final String FILLED = "X3:filled";
    /** Kelvin. Mekanism's reactors are hurt from 1,200. */
    private static final double TOO_HOT = 1_000;
    /** Ticks between two words about an empty tank: the fuel line fills it a little at a time. */
    private static final int QUIET = 6_000;
    private static long dry = -QUIET;
    /** When it last had something to burn: the fuel line brings it in drips, and a drip is not an empty tank. */
    private static long fed;
    private static final String PELLET = "X3:first_pellet";

    public static void register(IEventBus bus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> { dry = -QUIET; fed = 0; });
        CradleControls.when(START, (level, at, on, player) -> started(level, CradleSite.Data.get(level.getServer()), at, on, player));
        CradleControls.when(SCRAM, (level, at, on, player) -> { if (on && CradleControls.on(level, START)) CradleControls.turn(level, START, false, at, player); });
    }

    // ---------------------------------------------------------------- the site's own

    /** Four times a second, from the site: at full burn the water lasts two seconds once a pipe is gone. */
    static void tick(ServerLevel level, CradleSite.Data d) {
        if (!d.whole.contains("X3:reactor")) return;
        BlockPos at = d.origin.offset(Plant.REACTOR.rotate(d.rotation));
        if (!level.isPositionEntityTicking(at)) return;
        if (!d.whole.contains(FILLED)) {
            if (!fill(level, d.origin, d.rotation, CUPFUL)) return;
            d.whole.add(FILLED);
            d.setDirty();
        }
        mind(level, d.origin, d.rotation);
        if (!d.whole.contains(PELLET) && level.getGameTime() % 20 < 5 && pellet(level, d.origin.offset(Plant.CHAMBER.rotate(d.rotation)))) {
            d.whole.add(PELLET);
            d.setDirty();
            level.playSound(null, d.origin.offset(Plant.CHAMBER.rotate(d.rotation)), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2F, 1.2F);
            tell(level, d.origin.offset(Plant.REACTOR.rotate(d.rotation)), "pellet");
        }
    }

    /** Whether the chamber in the Pellet Room has a pellet lying in it. */
    public static boolean pellet(ServerLevel level, BlockPos chamber) {
        var in = level.isLoaded(chamber) ? level.getCapability(Capabilities.ItemHandler.BLOCK, chamber, null) : null;
        if (in != null) for (int i = 0; i < in.getSlots(); i++)
            if (BuiltInRegistries.ITEM.getKey(in.getStackInSlot(i).getItem()).toString().equals("mekanism:pellet_polonium")) return true;
        return false;
    }

    /** Everybody near it, and everybody who has ever had it running: they may be counting on its power. */
    private static void tell(ServerLevel level, BlockPos at, String say) {
        for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(at, 160) || com.tmac2k.allclear.story.Story.has(p, "cradle_lit"))
            p.displayClientMessage(Component.translatable("cradle.allclear.reactor." + say), false);
    }

    private static void started(ServerLevel level, CradleSite.Data d, BlockPos at, boolean on, @Nullable ServerPlayer player) {
        if (d.origin != null) lever(level, d.origin, d.rotation, at, on, player);
    }

    // ---------------------------------------------------------------- anybody's, by where it stands

    /** The reactor's lever: what it does, and what the player is told. */
    public static void lever(ServerLevel level, BlockPos origin, Rotation r, BlockPos at, boolean on, @Nullable ServerPlayer player) {
        Object m = whole(level, origin.offset(Plant.REACTOR.rotate(r)));
        String say;
        if (on && CradleControls.on(level, SCRAM)) say = "scram";
        else if (m == null) say = on ? "broken" : null;
        else {
            if (on) water(m);                                                                // what a broken pipe lost
            call(m, "setActive", boolean.class, on);
            dry = -QUIET;
            fed = level.getGameTime();
            if (on && stored(get(m, "fuelTank")) == 0) dry = fed;                               // the lever says so itself
            say = !on ? "off" : stored(get(m, "fuelTank")) > 0 ? "on" : "fuel";
        }
        if (say == null) return;
        if (on && (say.equals("scram") || say.equals("broken"))) CradleControls.turn(level, START, false, at, null);
        else level.playSound(null, at, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 0.6F);
        if (player != null) player.displayClientMessage(Component.translatable("cradle.allclear.reactor." + say), false);
    }

    /** Water to the brim, a cupful of fuel, a gentle rate. False until it is whole. */
    public static boolean fill(ServerLevel level, BlockPos origin, Rotation r, long fuel) {
        Object m = whole(level, origin.offset(Plant.REACTOR.rotate(r)));
        if (m == null || whole(level, origin.offset(Plant.TURBINE.rotate(r))) == null) return false;
        try {
            water(m);
            fuel(level, m, fuel);
            call(m, "setRateLimit", double.class, RATE);
            return true;
        } catch (ReflectiveOperationException e) {
            AllClear.LOGGER.warn("CRADLE-01: could not fill the reactor", e);
            return true;                                                                     // it will not go better next time
        }
    }

    /** It has just been said that the tank is empty. */
    static boolean empty(ServerLevel level) { return dry >= fed && level.getGameTime() - dry < 20; }

    private static void water(Object m) {
        try {
            Object water = call(get(m, "coolantTank"), "getFluidTank");
            var tank = Class.forName("mekanism.api.fluid.IExtendedFluidTank");
            int room = (int) tank.getMethod("getCapacity").invoke(water);
            tank.getMethod("setStack", FluidStack.class).invoke(water, new FluidStack(net.minecraft.world.level.material.Fluids.WATER, room));
        } catch (ReflectiveOperationException e) {
            AllClear.LOGGER.warn("CRADLE-01: no water for the reactor", e);
        }
    }

    static void fuel(ServerLevel level, Object m, long mb) throws ReflectiveOperationException {
        var key = ResourceKey.createRegistryKey(ResourceLocation.parse("mekanism:chemical"));
        Object fuel = level.registryAccess().registryOrThrow(key).getHolder(ResourceLocation.parse("mekanism:fissile_fuel")).orElseThrow();
        Class<?> stack = Class.forName("mekanism.api.chemical.ChemicalStack");
        Class.forName("mekanism.api.chemical.IChemicalTank").getMethod("setStack", stack).invoke(get(m, "fuelTank"), stack.getConstructor(Holder.class, long.class).newInstance(fuel, mb));
    }

    /** One look round. Returns what it stopped the reactor for, or null. */
    @Nullable
    public static String mind(ServerLevel level, BlockPos origin, Rotation r) {
        Object m = whole(level, origin.offset(Plant.REACTOR.rotate(r)));
        if (m == null) return null;
        BlockPos valve = origin.offset(Plant.TURBINE_POWER.rotate(r));
        var power = level.isLoaded(valve) ? level.getCapability(Capabilities.EnergyStorage.BLOCK, valve, null) : null;
        // Only the top of the store goes: the lab is lit by it, and the steam keeps moving.
        if (power != null && power.getEnergyStored() > power.getMaxEnergyStored() / 10 * 9) power.extractEnergy(power.getMaxEnergyStored() / 10, false);
        if (!Boolean.TRUE.equals(call(m, "isActive"))) return null;
        String why = heat(m) > TOO_HOT || (double) get(m, "reactorDamage") > 0 ? "hot" : cold(m) < 0.4 ? "dry" : full(get(m, "wasteTank")) > 0.95 ? "waste" : full(get(m, "heatedCoolantTank")) > 0.9 ? "steam" : null;
        if (stored(get(m, "fuelTank")) > 0 || (double) get(m, "lastBurnRate") > 0 || level.getGameTime() < fed) fed = level.getGameTime();
        if (why == null && level.getGameTime() >= fed + 100 && level.getGameTime() >= dry + QUIET) {
            // It waits, rods up: the next fuel that comes burns at once.
            dry = level.getGameTime();
            tell(level, origin.offset(Plant.REACTOR.rotate(r)), "empty");
        }
        if (why == null) return null;
        call(m, "setActive", boolean.class, false);
        CradleControls.turn(level, START, false, BlockPos.ZERO, null);
        BlockPos at = origin.offset(Plant.REACTOR.rotate(r));
        level.playSound(null, at, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 4F, 0.7F);
        tell(level, at, "stopped_" + why);
        AllClear.LOGGER.info("CRADLE-01: the reactor stopped itself: {}", why);
        return why;
    }

    // ---------------------------------------------------------------- reading another mod's machine

    /** The finished machine a block belongs to, or null while it is not one. */
    @Nullable
    public static Object whole(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return null;
        var be = level.getBlockEntity(p);
        if (be == null || !BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getNamespace().equals("mekanismgenerators")) return null;
        Object m = call(be, "getMultiblock");
        return m != null && Boolean.TRUE.equals(call(m, "isFormed")) ? m : null;
    }

    static double heat(Object m) { return (double) call(get(m, "heatCapacitor"), "getTemperature"); }

    /** How much of its water it still has, 0 to 1. */
    static double cold(Object m) {
        try {
            var tank = Class.forName("mekanism.api.fluid.IExtendedFluidTank");
            Object t = call(get(m, "coolantTank"), "getFluidTank");
            return (int) tank.getMethod("getFluidAmount").invoke(t) / (double) Math.max(1, (int) tank.getMethod("getCapacity").invoke(t));
        } catch (ReflectiveOperationException e) {
            return 1;
        }
    }

    static long stored(Object tank) { return of(tank, "getStored"); }

    static double full(Object tank) { return stored(tank) / (double) Math.max(1, of(tank, "getCapacity")); }

    private static long of(Object tank, String what) {
        try {
            return (long) Class.forName("mekanism.api.chemical.IChemicalTank").getMethod(what).invoke(tank);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    static Object get(Object o, String field) {
        try {
            return o.getClass().getField(field).get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final Map<String, java.lang.reflect.Method> KNOWN = new HashMap<>();

    @Nullable
    static Object call(Object o, String method, Object... typeAndValue) {
        try {
            var f = KNOWN.computeIfAbsent(o.getClass().getName() + "." + method, k -> {
                try {
                    var g = typeAndValue.length == 0 ? o.getClass().getMethod(method) : o.getClass().getMethod(method, (Class<?>) typeAndValue[0]);
                    g.setAccessible(true);
                    return g;
                } catch (NoSuchMethodException e) {
                    throw new IllegalStateException(e);
                }
            });
            return typeAndValue.length == 0 ? f.invoke(o) : f.invoke(o, typeAndValue[1]);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
