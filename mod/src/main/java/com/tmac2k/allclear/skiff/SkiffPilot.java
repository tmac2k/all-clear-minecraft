package com.tmac2k.allclear.skiff;

import com.tmac2k.allclear.AllClear;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Flies the survey skiff from its keyboard. The Linked Typewriter on the dash only captures the keys: a key
 * on a redstone link is all or nothing, and at full power the skiff is too fast to hold (flight test,
 * 14 blocks a second ahead, and a turn that kept spinning). So the keys are bound to a frequency
 * nothing listens to ({@link #MARK}), and each tick this reads which are down and moves the throttle
 * levers beside the typewriter a little, the way a careful pilot would:
 * <ul>
 *   <li>W steps both engines up a notch at a time; the setting holds when the key is let go.</li>
 *   <li>S is the brake. A tap drops a notch. Held, the engines go to idle and the retro thrusters in
 *       the nose push against her way, easing off as she slows, until she stands still; held a second
 *       longer, she backs up slowly. A skiff built before the retros only idles her engines.</li>
 *   <li>Landing assist: engines idle and nothing held, low over the ground, the retros take her way off so
 *       she settles where she was let go instead of skidding on.</li>
 *   <li>A and D turn by a small difference between the engines. With neither held, any spin left over is
 *       cancelled the same way, so the nose stops where it was pointed.</li>
 *   <li>Space lifts to a hover and climbs while held; Ctrl sinks while held, on the descent thruster in the
 *       roof (closing the belly throttle alone only lets her settle at 0.6 blocks a second); let go and she
 *       holds her height. Shift is left free: the client lets go of the typewriter on it ({@code SkiffKeys}).</li>
 *   <li>X closes all the throttles.</li>
 * </ul>
 * The other mods' blocks are worked by reflection, since All Clear doesn't compile against them; without
 * them this does nothing.
 */
public final class SkiffPilot {
    public static final int W = 87, S = 83, A = 65, D = 68, SPACE = 32, CTRL = 341, X = 88;
    /** Every key the typewriter is bound with, by GLFW code. */
    public static final int[] KEYS = {W, S, A, D, SPACE, CTRL, X};
    /** Second item of the frequency the keys are bound to (the first is orange dye): it marks a skiff's typewriter. */
    public static final String MARK = "minecraft:black_dye";

    /** Belly throttle that holds the skiff level (about a fifth), and how much more a held Space adds. */
    // The numbers below come from a calibration flight (tools/shots/scout_calibrate.txt). The levitite
    // drags hard at low speed, so the skiff answers small throttle changes with almost nothing:
    //   belly  0: sinks 0.6 blocks/s   2: creeps down   3: holds   6: +0.3   9: +0.9   12: +2.2   15: about +6
    //   engines (both)  4: 0.8 blocks/s   8: 15, sinking 0.7   12: pitches over and tumbles
    //   under way the belly thrusters bite much harder: at 14 blocks/s, belly 8 climbs 6 blocks/s (about 1.4 a notch)
    //   descent thruster, belly closed  8: sinks about 2 blocks/s
    //   one engine alone  4: turns 0.07 rad/s   8: 0.16   15: 0.5; let go at 0.16, the spin dies in two seconds

    /** Belly throttle that holds the skiff level (about a fifth), and the setting a held Space climbs at. */
    static final int HOVER = 3, CLIMB = 11;
    /** Under way a held Space or Shift moves the belly throttle only this far from the hover setting; FAST is the speed (blocks a second) at which that fully applies. */
    static final int CLIMB_FAST = 3, SINK_FAST = 2;
    /** The descent throttle a held Ctrl opens: standing still, and under way. */
    static final int DESCEND = 12, DESCEND_FAST = 4;
    /** The fastest a held Ctrl lets her sink, in blocks a second: past it the descent thruster shuts (held five seconds she reached 8, too fast to catch near the ground). */
    static final double SINK_MAX = 4;
    /**
     * With neither Space nor Ctrl held she holds her height: for every block a second she is sinking faster
     * than HOLD_REST, HOLD more notches of belly throttle, up to HOLD_MAX. That catches her after a descent
     * (let go at 4 blocks a second she otherwise coasts down another 15 blocks) and carries her under way,
     * where she noses down and sinks about one a second.
     */
    static final double HOLD_REST = 0.25, HOLD = 3;
    static final int HOLD_MAX = 13;
    static final double FAST = 8;
    /** The lowest engine setting that moves her, and the highest W reaches: well short of where she tumbles. */
    static final int CRUISE_MIN = 4, CRUISE_MAX = 7;
    /** Ticks between notches while W or S is held. */
    static final int STEP_TICKS = 8;
    /** A held A or D: the outer engine this far above the inner one, and never above TURN_MAX. */
    static final int TURN = 10, TURN_MAX = 12;
    /** Spin (radians a second about the vertical) above which the pilot stops it, and the engine difference it uses. */
    static final double SPIN_REST = 0.04, SPIN_FAST = 0.15;
    static final int SPIN_STOP = 4, SPIN_STOP_FAST = 8;

    /** Ticks S has to be held before a tap becomes the brake. */
    static final int BRAKE_AFTER = 6;
    /** Forward speed (blocks a second) under which she counts as stopped. */
    static final double STOP = 0.4;
    /**
     * Braking: the retro throttle is RETRO_MIN plus RETRO_GAIN a block a second of way still on her, so it
     * opens wide at cruise and eases off as she slows, and doesn't push her back past a standstill.
     */
    static final int RETRO_MIN = 3, RETRO_MAX = 15;
    static final double RETRO_GAIN = 1.0;
    /** Held this many ticks at a standstill, the brake backs her up at REVERSE blocks a second, the retro never past REVERSE_MAX. */
    static final int REVERSE_AFTER = 20, REVERSE_MAX = 9;
    static final double REVERSE = 2.0;
    /** Drifting backward on the brake, the engines push this far against it (the first notch that moves her). */
    static final int CREEP = CRUISE_MIN;
    /** The landing assist works below this many blocks over the ground. */
    static final int ASSIST_HEIGHT = 6;

    /** How one craft answers the keys: the numbers above, per craft. {@code feetBelow} is how far her feet are under the typewriter. */
    public record Tuning(int hover, int climb, int climbFast, int sinkFast, int descend, int descendFast, double sinkMax,
                         double holdRest, double hold, int holdMax, double fast, int cruiseMin, int cruiseMax, int stepTicks,
                         int turn, int turnMax, double spinRest, double spinFast, int spinStop, int spinStopFast, int brakeAfter,
                         double stop, int retroMin, int retroMax, double retroGain, int reverseAfter, int reverseMax, double reverse,
                         int assistHeight, int feetBelow) {}

    /**
     * The craft this flies, told apart by the frequency their typewriters' keys are bound to: the skiff's
     * (orange dye, {@link #MARK}) and the refitted Pilgrim's ({@code PilgrimRefit.BAND}, {@code PilgrimRefit.MARK}).
     * The Pilgrim is ten times the skiff's mass on keels that drag far less than levitite; her numbers come from
     * her own calibration flight (tools/shots/pilgrim_flight.txt).
     */
    public enum Profile {
        SKIFF("minecraft:orange_dye", MARK, new Tuning(HOVER, CLIMB, CLIMB_FAST, SINK_FAST, DESCEND, DESCEND_FAST, SINK_MAX, HOLD_REST, HOLD,
                HOLD_MAX, FAST, CRUISE_MIN, CRUISE_MAX, STEP_TICKS, TURN, TURN_MAX, SPIN_REST, SPIN_FAST, SPIN_STOP, SPIN_STOP_FAST,
                BRAKE_AFTER, STOP, RETRO_MIN, RETRO_MAX, RETRO_GAIN, REVERSE_AFTER, REVERSE_MAX, REVERSE, ASSIST_HEIGHT, 4)),
        PILGRIM("minecraft:light_blue_dye", "minecraft:cyan_dye", new Tuning(4, 9, 3, 2, 12, 4, 4, 0.25, 3, 13, 8, 4, 7, 8,
                10, 15, 0.03, 0.1, 6, 12, 6, 0.4, 3, 15, 1.0, 20, 9, 2.0, 8, 8));

        public final String band, mark;
        public final Tuning tuning;

        Profile(String band, String mark, Tuning tuning) {
            this.band = band;
            this.mark = mark;
            this.tuning = tuning;
        }
    }

    /** Which craft's typewriter this is (by its W key's frequency), or null if it isn't one we fly. */
    @Nullable
    public static Profile profileOf(ServerLevel level, BlockPos pos) {
        try {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null || !id(level.getBlockState(pos)).equals("simulated:linked_typewriter")) return null;
            Object entry = call(call(be, "getTypewriterEntries"), "getEntry", W);
            if (entry == null) return null;
            String first = BuiltInRegistries.ITEM.getKey(((ItemStack) call(entry, "getFirstAsItemStack")).getItem()).toString();
            String second = BuiltInRegistries.ITEM.getKey(((ItemStack) call(entry, "getSecondAsItemStack")).getItem()).toString();
            for (Profile p : Profile.values()) if (p.band.equals(first) && p.mark.equals(second)) return p;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("[SKIFF] could not read the typewriter at {}", pos, e);
        }
        return null;
    }

    /** One typewriter in use. {@code levers} is null when it isn't a flying skiff's, and then it is left alone. */
    private static final class Flight {
        Profile profile = Profile.SKIFF;
        @Nullable BlockPos[] levers;   // port, lift, starboard, then descent if she has one (the oldest skiffs do not)
        @Nullable BlockPos retro;      // the retro throttle, behind the typewriter (newer skiffs only)
        @Nullable Object body;         // the Sable sub-level the skiff is
        Direction nose = Direction.EAST;   // which way she points, in her plot
        int cruise, trim, held, trimClock;
        int braking, still;            // ticks S has been held; ticks stood still on the brake
        boolean warned;                // told once that an old skiff has no retros
        @Nullable BlockPos keel;       // the Pilgrim's keel lever, beside the retro throttle
        boolean eased;                 // her keel lever is turned down to KEEL_EASED by us, not the pilot
    }

    private static final Map<GlobalPos, Flight> FLIGHTS = new HashMap<>();
    /** Typewriters flown without a player at them (the dev command). */
    private static final Set<GlobalPos> FORCED = new HashSet<>();
    @Nullable private static Method currentTypewriter;
    private static boolean looked;

    private SkiffPilot() {}

    public static void register(IEventBus bus) {
        bus.addListener(SkiffPilot::onTick);
        bus.addListener((ServerStoppedEvent e) -> {
            FLIGHTS.clear();
            FORCED.clear();
            SkiffFuel.clear();
        });
    }

    /** Dev: fly this typewriter from whatever keys are pressed on it, with nobody at it. */
    public static void force(ServerLevel level, BlockPos typewriter) {
        FORCED.add(GlobalPos.of(level.dimension(), typewriter.immutable()));
    }

    private static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        SkiffFuel.tick(server);
        SkiffFuel.discover(server);
        Set<GlobalPos> active = new HashSet<>(FORCED);
        Method hook = hook();
        if (hook != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                try {
                    if (hook.invoke(player) instanceof BlockPos pos) {
                        GlobalPos at = GlobalPos.of(player.level().dimension(), pos.immutable());
                        active.add(at);
                        // The quest for the refitted Pilgrim: at her keys once she is free of the ground.
                        Flight known = FLIGHTS.get(at);
                        if (known != null && known.levers != null && known.profile == Profile.PILGRIM)
                            com.tmac2k.allclear.story.Story.award(player, "pilgrim_flown");
                    }
                } catch (ReflectiveOperationException | RuntimeException e) {
                    AllClear.LOGGER.warn("[SKIFF] could not ask which typewriter a player is at; keyboard flying is off", e);
                    currentTypewriter = null;
                    break;
                }
            }
        }
        if (active.isEmpty() && FLIGHTS.isEmpty()) return;
        for (GlobalPos at : active) {
            ServerLevel level = server.getLevel(at.dimension());
            if (level == null || !level.isLoaded(at.pos())) continue;
            Flight flight = FLIGHTS.computeIfAbsent(at, k -> open(level, k.pos()));
            if (flight.levers == null) {
                FORCED.remove(at);
                continue;
            }
            try {
                fly(level, at.pos(), flight);
            } catch (ReflectiveOperationException | RuntimeException e) {
                AllClear.LOGGER.warn("[SKIFF] could not fly the skiff from its typewriter at {}", at.pos(), e);
                flight.levers = null;
            }
        }
        // A typewriter let go of: leave the throttles where the pilot set them, without the turn.
        for (Iterator<Map.Entry<GlobalPos, Flight>> it = FLIGHTS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            if (active.contains(entry.getKey())) continue;
            Flight flight = entry.getValue();
            ServerLevel level = server.getLevel(entry.getKey().dimension());
            if (flight.levers != null && level != null && level.isLoaded(entry.getKey().pos())) {
                try {
                    set(level, flight, flight.cruise, flight.trim, flight.cruise, 0, 0);
                    keel(level, flight, false);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    AllClear.LOGGER.warn("[SKIFF] could not settle the throttles", e);
                }
            }
            it.remove();
        }
    }

    /** The method Simulated adds to players: the typewriter they are typing at, or null. Null here without the mod. */
    @Nullable
    private static Method hook() {
        if (!looked) {
            looked = true;
            try {
                currentTypewriter = ServerPlayer.class.getMethod("simulated$getCurrentTypewriter");
            } catch (NoSuchMethodException e) {
                currentTypewriter = null;
            }
        }
        return currentTypewriter;
    }

    /** Looks a typewriter over once: a flight with its levers if it is on a flying skiff's dash, an empty one if not. */
    private static Flight open(ServerLevel level, BlockPos pos) {
        Flight flight = new Flight();
        try {
            BlockState state = level.getBlockState(pos);
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null || !id(state).equals("simulated:linked_typewriter")) return flight;
            // A craft's own typewriter has W bound to its marker frequency: the skiff's or the Pilgrim's.
            Profile profile = profileOf(level, pos);
            if (profile == null) return flight;
            flight.profile = profile;
            // Its keys face the pilot, and the throttles stand in a row to its right: port, lift, starboard, descent.
            Direction facing = state.getValues().entrySet().stream().filter(e -> e.getKey().getName().equals("facing"))
                    .map(e -> (Direction) e.getValue()).findFirst().orElse(null);
            if (facing == null) return flight;
            BlockPos[] levers = new BlockPos[4];
            for (int k = 0; k < 4; k++) {
                levers[k] = pos.relative(facing.getCounterClockWise(), k + 1);
                if (id(level.getBlockState(levers[k])).equals("simulated:throttle_lever")) continue;
                if (k < 3) return flight;
                levers = java.util.Arrays.copyOf(levers, 3);
            }
            // Only once she is free of the deck: a parked skiff's blocks are in no physics body.
            flight.body = body(level, pos);
            if (flight.body == null) return flight;
            if (profile == Profile.PILGRIM) {
                var site = com.tmac2k.allclear.world.WorldEvents.crashPiece(level);
                if (site != null) com.tmac2k.allclear.worldgen.design.PilgrimRefit.sweepLeftovers(level, site.origin(), site.rot());
            }
            // Her thrusters never run dry from here on (stage 14).
            Object box = call(call(flight.body, "getPlot"), "getBoundingBox");
            SkiffFuel.track(level, pos, new BlockPos((int) call(box, "minX"), (int) call(box, "minY"), (int) call(box, "minZ")),
                    new BlockPos((int) call(box, "maxX"), (int) call(box, "maxY"), (int) call(box, "maxZ")));
            flight.cruise = Math.min(lever(level, levers[0]), lever(level, levers[2]));
            flight.trim = lever(level, levers[1]);
            // The retro throttle stands one cell behind the typewriter, toward the pilot; the pilot faces the nose.
            BlockPos retro = pos.relative(facing);
            if (id(level.getBlockState(retro)).equals("simulated:throttle_lever")) flight.retro = retro;
            flight.nose = facing.getOpposite();
            flight.levers = levers;
            // The Pilgrim's keel lever: one cell toward the pilot, four along the throttle row.
            BlockPos keel = pos.relative(facing).relative(facing.getCounterClockWise(), 4);
            if (profile == Profile.PILGRIM && id(level.getBlockState(keel)).equals("simulated:throttle_lever")) flight.keel = keel;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("[SKIFF] could not read the typewriter at {}", pos, e);
        }
        return flight;
    }

    private static void fly(ServerLevel level, BlockPos pos, Flight f) throws ReflectiveOperationException {
        Tuning t = f.profile.tuning;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            f.levers = null;
            return;
        }
        List<?> down = (List<?>) call(be, "getPressedKeys");
        boolean w = down.contains(W), s = down.contains(S), a = down.contains(A), d = down.contains(D);
        boolean space = down.contains(SPACE), shift = down.contains(CTRL);
        if (down.contains(X)) f.cruise = f.trim = 0;

        // S: a tap drops a notch, held it is the brake.
        f.braking = s && !w ? f.braking + 1 : 0;
        boolean brake = f.braking > t.brakeAfter();
        if (w != s && !brake) {
            // Settings below t.cruiseMin() do nothing, so the first notch goes straight to it and the last straight to idle.
            if (f.held++ % t.stepTicks() == 0) {
                if (w) f.cruise = Math.max(f.cruise, Math.min(Math.max(f.cruise + 1, t.cruiseMin()), t.cruiseMax()));
                else f.cruise = f.cruise > t.cruiseMin() ? f.cruise - 1 : 0;
            }
        } else f.held = 0;

        // The retros: on the brake, or the landing assist (engines idle, nothing held, low over the ground).
        double ahead = forward(f.body, f.nose);
        int retro = 0, push = 0;
        if (brake) {
            f.cruise = 0;
            if (f.retro == null) warnNoRetro(level, f);
            else if (f.still > t.reverseAfter()) {
                // Backing up: open the retro until she makes t.reverse() blocks a second astern, and no faster.
                retro = Mth.clamp((int) Math.round(t.retroMin() + (ahead + t.reverse()) * t.retroGain() * 2), 0, t.reverseMax());
            } else {
                if (Math.abs(ahead) < t.stop()) f.still++;
                else f.still = 0;
                if (ahead > t.stop()) retro = brakeThrottle(t, ahead);
                else if (ahead < -t.stop()) push = t.cruiseMin();        // drifting astern: hold her
            }
        } else {
            f.still = 0;
            boolean idle = f.cruise == 0 && down.isEmpty();
            if (idle && f.retro != null && ahead > t.stop() && groundGap(level, f.body, pos, t) <= t.assistHeight()) retro = brakeThrottle(t, ahead);
        }

        // Standing still the belly throttle has to move a long way to do anything; under way a notch or two is plenty.
        double fast = Mth.clamp(speed(f.body) / t.fast(), 0, 1);
        int lift = f.trim, descend = 0;
        double sinking = -velocity(f.body, "y");
        if (f.trim > 0 && sinking > t.holdRest()) lift = Math.max(f.trim, Math.min(f.trim + (int) Math.round(sinking * t.hold()), t.holdMax()));
        // The Pilgrim's keels hardly drag: rising, she would coast on up on a trim a shade over her hover, so the belly eases off too.
        else if (f.profile == Profile.PILGRIM && f.trim > 0 && -sinking > t.holdRest()) lift = Math.max(0, f.trim - (int) Math.round(-sinking * t.hold()));
        // The Pilgrim learns her hover: hands off the keys, the trim walks a notch every half second toward whatever holds
        // her height (her weight and keel lift differ from site to site, so a fixed hover setting climbs or sinks).
        if (f.profile == Profile.PILGRIM && !space && !shift && ++f.trimClock >= 10) {
            f.trimClock = 0;
            if (-sinking > 0.15 && f.trim > 0) f.trim--;
            else if (sinking > 0.15 && f.trim < t.holdMax()) f.trim++;
        }
        if (space && !shift) {
            f.trim = Math.max(f.trim, t.hover());
            lift = Math.max(lift, (int) Math.round(Mth.lerp(fast, t.climb(), f.trim + t.climbFast())));
        } else if (shift && !space) {
            lift = (int) Math.round(Mth.lerp(fast, 0, Math.max(f.trim - t.sinkFast(), 0)));
            descend = sinking > t.sinkMax() ? 0 : (int) Math.round(Mth.lerp(fast, t.descend(), t.descendFast()));
        }
        // The Pilgrim's keels carry 97% of her and hardly drag: with the belly off and the descent thrusters on she
        // still took six seconds to stop a climb, and then sank under a block a second (Dec 11). Ctrl eases the keels
        // too, up to her sink limit; hands off and still coasting up after a climb, they ease to brake her.
        if (f.keel != null) {
            boolean ease = shift && !space ? sinking < t.sinkMax() : !space && -sinking > KEEL_BRAKE_RISE;
            keel(level, f, ease);
        }

        // Positive turns the nose to port: the starboard engine runs harder.
        int turn = 0;
        if (a != d) turn = a ? t.turn() : -t.turn();
        else {
            double spin = spin(f.body);
            if (Math.abs(spin) > t.spinRest()) turn = (spin > 0 ? -1 : 1) * (Math.abs(spin) > t.spinFast() ? t.spinStopFast() : t.spinStop());
        }
        int engines = Math.max(f.cruise, push);
        int outer = Math.min(engines + Math.abs(turn), Math.max(engines, t.turnMax())), inner = Math.max(outer - Math.abs(turn), 0);
        set(level, f, turn > 0 ? inner : outer, lift, turn > 0 ? outer : inner, descend, retro);
    }

    /** The retro throttle that takes {@code ahead} blocks a second of way off her: wide at speed, easing off near a stop. */
    static int brakeThrottle(Tuning t, double ahead) {
        return Mth.clamp((int) Math.round(t.retroMin() + ahead * t.retroGain()), 0, t.retroMax());
    }

    /** Once per flight: an older skiff has no retro thrusters, so S only idles her engines. */
    private static void warnNoRetro(ServerLevel level, Flight f) {
        if (f.warned) return;
        f.warned = true;
        net.minecraft.world.phys.Vec3 at = worldPos(f.body, f.levers[0]);
        if (at == null) return;
        for (ServerPlayer player : level.players())
            if (player.distanceToSqr(at) < 16 * 16)
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "This skiff has no retro thrusters: S only idles the engines. Newer skiffs brake.").withStyle(net.minecraft.ChatFormatting.GOLD), true);
    }

    /** Her speed along her nose, in blocks a second: positive ahead, negative astern. */
    private static double forward(@Nullable Object body, Direction nose) {
        if (body == null) return 0;
        try {
            Object pose = call(body, "logicalPose");
            var dir = (net.minecraft.world.phys.Vec3) pose.getClass().getMethod("transformNormal", net.minecraft.world.phys.Vec3.class)
                    .invoke(pose, new net.minecraft.world.phys.Vec3(nose.getStepX(), 0, nose.getStepZ()));
            double len = Math.hypot(dir.x, dir.z);
            if (len < 1e-3) return 0;                       // nose straight up or down: no heading to brake along
            return (velocity(body, "x") * dir.x + velocity(body, "z") * dir.z) / len;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    /** Where a block of her plot is in the world now, or null. */
    @Nullable
    private static net.minecraft.world.phys.Vec3 worldPos(@Nullable Object body, BlockPos plot) {
        if (body == null) return null;
        try {
            Object pose = call(body, "logicalPose");
            return (net.minecraft.world.phys.Vec3) pose.getClass().getMethod("transformPosition", net.minecraft.world.phys.Vec3.class)
                    .invoke(pose, net.minecraft.world.phys.Vec3.atCenterOf(plot));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * How far her feet are above the ground (or water), in blocks; a large number when it's further than the
     * assist looks. The typewriter stands four above her feet (ScoutModel: dash at y 4, feet at y 0).
     */
    private static int groundGap(ServerLevel level, @Nullable Object body, BlockPos typewriter, Tuning t) {
        net.minecraft.world.phys.Vec3 at = worldPos(body, typewriter);
        if (at == null) return Integer.MAX_VALUE;
        BlockPos.MutableBlockPos p = BlockPos.containing(at.x, at.y - t.feetBelow(), at.z).mutable();
        for (int gap = 0; gap <= t.assistHeight() + 1; gap++, p.move(Direction.DOWN)) {
            if (!level.isLoaded(p)) return Integer.MAX_VALUE;
            BlockState here = level.getBlockState(p);
            if (!here.getCollisionShape(level, p).isEmpty() || !here.getFluidState().isEmpty()) return gap;
        }
        return Integer.MAX_VALUE;
    }

    /** How fast the body moves over the ground, in blocks a second. */
    private static double speed(@Nullable Object body) {
        return Math.hypot(velocity(body, "x"), velocity(body, "z"));
    }

    /** One component of the body's velocity, in blocks a second. */
    private static double velocity(@Nullable Object body, String axis) {
        if (body == null) return 0;
        try {
            Object v = body.getClass().getField("latestLinearVelocity").get(body);
            return v.getClass().getField(axis).getDouble(v);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    private static void set(ServerLevel level, Flight f, int port, int lift, int starboard, int descend, int retro) throws ReflectiveOperationException {
        int[] want = {port, lift, starboard, descend};
        for (int k = 0; k < f.levers.length; k++) throttle(level, f.levers[k], want[k]);
        if (f.retro != null) throttle(level, f.retro, retro);
        // A body at rest on the ground goes to sleep, and thrust alone doesn't wake it (the Pilgrim froze on her legs, Dec 10).
        if (port + lift + starboard + descend + retro > 0) wake(level, f.body);
    }

    /** The keel lever's signal while eased: any signal under 15 eases a Lattice Keel. */
    static final int KEEL_EASED = 8;
    /** Hands off, rising faster than this (blocks a second) eases her keels to stop the climb. */
    static final double KEEL_BRAKE_RISE = 1.0;

    /**
     * Eases her keels (lever to {@link #KEEL_EASED}) or gives them their full signal back. Only a lever at full or
     * at our own eased setting is touched: a pilot who has turned the keels off (parked) or set them by hand keeps that.
     */
    private static void keel(ServerLevel level, Flight f, boolean ease) throws ReflectiveOperationException {
        if (f.keel == null) return;
        int now = lever(level, f.keel);
        if (ease && now == com.tmac2k.allclear.block.LatticeKeelBlock.FULL) {
            throttle(level, f.keel, KEEL_EASED);
            f.eased = true;
        } else if (!ease && f.eased) {
            if (now == KEEL_EASED) throttle(level, f.keel, com.tmac2k.allclear.block.LatticeKeelBlock.FULL);
            f.eased = false;
        }
    }

    /** Wakes a Sable body so forces on it act again; no-op without Sable. */
    public static void wake(ServerLevel level, @Nullable Object body) {
        if (body == null) return;
        try {
            Class<?> system = Class.forName("dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem");
            Object pipeline = call(system.getMethod("get", net.minecraft.world.level.Level.class).invoke(null, level), "getPipeline");
            Class.forName("dev.ryanhcode.sable.api.physics.PhysicsPipeline")
                    .getMethod("wakeUp", Class.forName("dev.ryanhcode.sable.api.physics.PhysicsPipelineBody")).invoke(pipeline, body);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!wakeWarned) AllClear.LOGGER.warn("[SKIFF] could not wake a physics body", e);
            wakeWarned = true;
        }
    }

    private static boolean wakeWarned;

    private static void throttle(ServerLevel level, BlockPos at, int want) throws ReflectiveOperationException {
        int signal = Mth.clamp(want, 0, 15);
        BlockEntity lever = level.getBlockEntity(at);
        if (lever == null) throw new IllegalStateException("no throttle at " + at);
        if ((int) call(lever, "getState") != signal) lever.getClass().getMethod("setSignal", int.class).invoke(lever, signal);
    }

    private static int lever(ServerLevel level, BlockPos pos) throws ReflectiveOperationException {
        BlockEntity lever = level.getBlockEntity(pos);
        return lever == null ? 0 : (int) call(lever, "getState");
    }

    /** How fast the body turns about the vertical, in radians a second; positive is nose to port. */
    private static double spin(@Nullable Object body) {
        if (body == null) return 0;
        try {
            Object spin = body.getClass().getField("latestAngularVelocity").get(body);
            return spin.getClass().getField("y").getDouble(spin);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    /** The physics body whose plot holds this block, or null. */
    @Nullable
    private static Object body(ServerLevel level, BlockPos pos) throws ReflectiveOperationException {
        for (Object sub : subLevels(level)) {
            Object box = call(call(sub, "getPlot"), "getBoundingBox");
            if (pos.getX() >= (int) call(box, "minX") && pos.getX() <= (int) call(box, "maxX")
                    && pos.getY() >= (int) call(box, "minY") && pos.getY() <= (int) call(box, "maxY")
                    && pos.getZ() >= (int) call(box, "minZ") && pos.getZ() <= (int) call(box, "maxZ")) return sub;
        }
        return null;
    }

    private static String id(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    /** Every Sable sub-level (physics body) in the level. */
    public static List<?> subLevels(ServerLevel level) throws ReflectiveOperationException {
        Class<?> container = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
        Class<?> server = Class.forName("dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer");
        // Method handles, not getMethod: that also resolves the ClientLevel overload, a class a dedicated server lacks.
        var lookup = java.lang.invoke.MethodHandles.publicLookup();
        var get = lookup.findStatic(container, "getContainer", java.lang.invoke.MethodType.methodType(server, ServerLevel.class));
        var all = lookup.findVirtual(container, "getAllSubLevels", java.lang.invoke.MethodType.methodType(List.class));
        try {
            return (List<?>) all.invoke(get.invoke(level));
        } catch (ReflectiveOperationException | RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new java.lang.reflect.InvocationTargetException(e);
        }
    }

    public static Object call(Object target, String method) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(method);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static Object call(Object target, String method, int arg) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(method, int.class);
        m.setAccessible(true);
        return m.invoke(target, arg);
    }
}
