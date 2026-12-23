package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.CanopyItems;
import com.tmac2k.allclear.registry.RelayParts;
import com.tmac2k.allclear.story.Scenes;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The chapter that happens aboard CANOPY (Line of Sight, slice E): coming aboard, the staff, the Message Archive,
 * the two ways to loosen the carrier (power or timing), STEWARD's offer at the Switching Core, and then either the
 * wait or the hold ({@link CanopyHold}), and a real person on the channel.
 *
 * <p>One station, one story: the route, the offer and the hold are the world's, kept in {@link Canopy.Data#story};
 * the events are each player's. Anyone who boards later is caught up with what the world has already done.
 */
public final class CanopyStory {
    private CanopyStory() {}

    /** Every event of the chapter, in order. Each is a story advancement and a world key of the same name. */
    public static final String[] EVENTS = {"canopy_aboard", "canopy_staff", "canopy_archive", "canopy_route", "canopy_route_power",
            "canopy_route_timing", "canopy_offer", "canopy_offer_accept", "canopy_offer_refuse", "carrier_cut"};
    static final String[] STEPS = {"power", "timing", "offer", "accept", "refuse", "win", "fail", "skip_wait", "phase3", "breach", "wave", "pull", "spools", "reset"};

    public static final String ROUTE = "Route", OFFER = "Offer", HOLD = "Hold", WAIT = "Wait";
    public static final int POWER = 1, TIMING = 2;
    public static final int OFFERED = 1, ACCEPTED = 2, REFUSED = 3;
    /** How long the accepted message takes to go: two minutes alone with STEWARD. */
    public static final int WAIT_TICKS = 2400;
    /** Per-player: which spools are in the case, and what has been said to them once. */
    public static final String SPOOLS_TAG = "CanopySpools", ABOARD_TAG = "CanopyAboard", TABLE_TAG = "CanopyTable", CAUGHT_TAG = "CanopyCaught",
            UPSTAIRS_TAG = "CanopyUpstairs";

    private static final Map<UUID, Long> CLICKED = new HashMap<>();

    static void init(IEventBus bus) {
        CanopyItems.init();
        bus.addListener(CanopyStory::onUse);
        bus.addListener(CanopyStory::onDeath);
    }

    public static void resetForTests() { reset(); }

    static void reset() {
        CanopyHold.clear();
        CanopyTram.reset();
        CLICKED.clear();
    }

    // ---------------------------------------------------------------- events

    /** Awards an event to one player, and marks it in the world. */
    static void event(ServerPlayer p, String event) {
        Story.award(p, event);
        AllClearState.get(p.server).firstTime(event);
    }

    /** Everyone on or about the station. */
    static List<ServerPlayer> aboard(ServerLevel level, Canopy.Data d) {
        return level.players().stream().filter(p -> !p.isSpectator() && near(d, p, 200)).toList();
    }

    static boolean near(Canopy.Data d, Player p, int range) {
        if (d.origin == null) return false;
        double dx = p.getX() - d.origin.getX(), dz = p.getZ() - d.origin.getZ();
        return dx * dx + dz * dz <= (double) range * range && p.getY() > d.origin.getY() - 40;
    }

    static void eventAll(ServerLevel level, Canopy.Data d, String event) {
        AllClearState.get(level.getServer()).firstTime(event);
        for (ServerPlayer p : aboard(level, d)) Story.award(p, event);
    }

    static void sayAll(ServerLevel level, Canopy.Data d, String id, int voice) {
        for (ServerPlayer p : aboard(level, d)) Thoughts.speak(p, id, voice);
    }

    static void bar(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.AQUA), true);
    }

    // ---------------------------------------------------------------- the relay on the ground

    /** The carrier is still up for this player: their own relay is spoken over, not heard. */
    public static boolean carrierUp(ServerPlayer p) {
        return Canopy.origin(p.server) != null && !AllClearState.get(p.server).has("carrier_cut") && !Story.has(p, "marian_contact");
    }

    /** What using a Long-Range Relay does while the carrier is up: the player learns where the voice comes from. */
    public static void spokenOver(ServerPlayer p) {
        AllClearState.get(p.server).firstTime("horizon_known");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1F, 0.6F);
        Thoughts.think(p, "canopy_spoken_over");
        Thoughts.think(p, "canopy_look_up");
        BlockPos o = Canopy.origin(p.server);
        if (o == null) return;
        double dx = o.getX() - p.getX(), dz = o.getZ() - p.getZ();
        String[] points = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        int point = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
        p.sendSystemMessage(Component.translatable("message.allclear.canopy.bearing", points[point], (int) Math.sqrt(dx * dx + dz * dz), o.getY()).withStyle(ChatFormatting.AQUA));
    }

    /** Old saves: somebody who already has Marian on the line is past all this, and is given every event of it. */
    public static void onLogin(ServerPlayer p) {
        if (!Story.has(p, "marian_contact") || Story.has(p, "carrier_cut")) return;
        for (String e : EVENTS) event(p, e);
        AllClearState.get(p.server).firstTime("horizon_known");
        CompoundTag data = StoryEvents.data(p);
        data.putBoolean(ABOARD_TAG, true);
        data.putBoolean(TABLE_TAG, true);
        data.putBoolean(CAUGHT_TAG, true);
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.story.getInt(HOLD) != CanopyHold.DONE) {
            d.story.putInt(HOLD, CanopyHold.DONE);
            d.story.putInt(OFFER, REFUSED);
            d.bits = d.bits & ~(CanopyStation.PYLONS | CanopyStation.EXTERIOR | CanopyStation.SPLICED) | CanopyStation.AMBER;
            d.setDirty();
            Canopy.tellSky(p.server);
        }
    }

    // ---------------------------------------------------------------- coming aboard

    /** Every quarter second, for each player about the station. */
    static void near(ServerLevel level, ServerPlayer p, Canopy.Data d, int[] l, long tick) {
        if (!CanopyStation.inside(l[0], l[1], l[2])) return;
        CompoundTag data = StoryEvents.data(p);
        if (!data.getBoolean(ABOARD_TAG)) {
            data.putBoolean(ABOARD_TAG, true);
            event(p, "canopy_aboard");
            FacsimileEntity staff = nearestStaff(level, p, 40);
            if (staff != null) says(p, staff, "dialogue.allclear.settler.canopy.greet");
            Thoughts.say(p, "canopy_aboard_1", Thoughts.STEWARD);
            Thoughts.say(p, "canopy_aboard_2", Thoughts.STEWARD);
            Thoughts.think(p, "canopy_aboard_self");
        }
        if (!data.getBoolean(TABLE_TAG) && Canopy.inBox(l, -15, 0, 128, 15, 8, 157)) {
            data.putBoolean(TABLE_TAG, true);
            event(p, "canopy_staff");
            FacsimileEntity staff = nearestStaff(level, p, 30);
            if (staff != null) says(p, staff, "dialogue.allclear.settler.canopy.table");
            Thoughts.think(p, "canopy_table_self");
        }
        // Somebody who boards after it is all over is told what the world did, and can use their own relay.
        if (!data.getBoolean(CAUGHT_TAG) && d.story.getInt(HOLD) == CanopyHold.DONE) {
            data.putBoolean(CAUGHT_TAG, true);
            for (String e : new String[]{"canopy_route", "canopy_offer", "carrier_cut"}) Story.award(p, e);
            if (d.story.getInt(ROUTE) != 0) Story.award(p, d.story.getInt(ROUTE) == POWER ? "canopy_route_power" : "canopy_route_timing");
            Story.award(p, d.story.getInt(OFFER) == ACCEPTED ? "canopy_offer_accept" : "canopy_offer_refuse");
        }
    }

    @Nullable
    static FacsimileEntity nearestStaff(ServerLevel level, Player p, double range) {
        FacsimileEntity best = null;
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, p.getBoundingBox().inflate(range, 8, range), Canopy::isStaff))
            if (best == null || f.distanceToSqr(p) < best.distanceToSqr(p)) best = f;
        return best;
    }

    static void says(Player p, FacsimileEntity staff, String key) {
        p.sendSystemMessage(Component.translatable("chat.allclear.settler_says", com.tmac2k.allclear.entity.SettlerTalk.nameOf(staff), Component.translatable(key)));
    }

    static final int STAFF_LINES = 10, STAFF_HOLD_LINES = 3, STAFF_AFTER_LINES = 3;

    /** What a settler says instead of its usual line: the station's staff, and the settlement once there has been trouble upstairs. */
    @Nullable
    public static Component staffLine(FacsimileEntity settler, Player player) {
        if (!(player instanceof ServerPlayer p)) return null;
        if (Canopy.isStaff(settler)) {
            if (settler.isFaceOpen()) return null;
            event(p, "canopy_staff");
            StoryEvents.data(p).putBoolean(TABLE_TAG, true);
            CompoundTag s = Canopy.Data.get(p.server).story;
            int hold = s.getInt(HOLD);
            String pool = hold == CanopyHold.ACTIVE ? "canopy_hold" : hold == CanopyHold.DONE ? "canopy_after" : "canopy";
            int size = hold == CanopyHold.ACTIVE ? STAFF_HOLD_LINES : hold == CanopyHold.DONE ? STAFF_AFTER_LINES : STAFF_LINES;
            return Component.translatable("dialogue.allclear.settler." + pool + "." + (1 + settler.getRandom().nextInt(size)));
        }
        if (!AllClearState.get(p.server).has("carrier_cut")) return null;
        CompoundTag data = StoryEvents.data(p);
        if (data.getBoolean(UPSTAIRS_TAG)) return null;
        data.putBoolean(UPSTAIRS_TAG, true);
        return Component.translatable("dialogue.allclear.settler.upstairs");
    }

    // ---------------------------------------------------------------- hands on the station

    /** Which fixture a station cell is: kind * 16 + index, or -1. */
    public static int fixture(BlockPos l) {
        if (l.equals(CanopyStation.CONSOLE)) return 16;
        for (int i = 0; i < 3; i++) if (l.equals(CanopyStation.SPLICES[i])) return 32 + i;
        for (int i = 0; i < 2; i++) if (l.equals(CanopyStation.WHEELS[i])) return 48 + i;
        for (int i = 0; i < 3; i++) if (l.equals(CanopyStation.BREAKERS[i])) return 64 + i;
        if (l.equals(CanopyStation.BRAKE)) return 80;
        for (int i = 0; i < 3; i++) if (l.equals(CanopyStation.CLOCKS[i])) return 96 + i;
        for (int i = 0; i < 8; i++) if (l.equals(CanopyStation.SPOOLS[i])) return 112 + i;
        if (l.getY() == 2) {
            int[] f = CanopyStation.frame(l.getX(), l.getZ());
            if (f[1] == 19 && f[2] == 4) return 128 + f[0];
            if (f[2] == 6 && f[1] >= 106 && f[1] <= 108) return 144 + f[0] * 3 + f[1] - 106;
        }
        return -1;
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Canopy.Data d = Canopy.Data.get(level.getServer());
        if (d.origin == null) return;
        int fixture = fixture(event.getPos().subtract(d.origin));
        if (fixture < 0) return;
        if (fixture < 128) {
            // The station's own switches answer to us, not to the block: a lever here is not just a lever.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        long now = level.getGameTime();
        Long last = CLICKED.put(p.getUUID(), now);
        if (last != null && now - last < 6) return;
        use(level, d, p, fixture);
    }

    /** One use of a fixture (also how the tests press things). */
    public static void use(ServerLevel level, Canopy.Data d, ServerPlayer p, int fixture) {
        int i = fixture & 15;
        switch (fixture >> 4) {
            case 1 -> console(level, d, p);
            case 2 -> CanopyHold.pull(level, d, p, i);
            case 3 -> CanopyHold.seal(level, d, p, i);
            case 4 -> breaker(level, d, p, i);
            case 5 -> CanopyHold.brake(level, d, p);
            case 6 -> nudge(level, d, p, i);
            case 7 -> spool(level, d, p, i, p.isShiftKeyDown());
            case 8 -> tram(level, d, p, i, 0);
            case 9 -> tram(level, d, p, i / 3, 1 + i % 3);
            default -> { }
        }
    }

    private static void tram(ServerLevel level, Canopy.Data d, ServerPlayer p, int q, int kind) {
        if ((d.bits & CanopyStation.HUB_POWER) == 0) bar(p, "message.allclear.canopy.tram_dark");
        else if (d.story.getInt(HOLD) == CanopyHold.ACTIVE) bar(p, "message.allclear.canopy.tram_reserved");
        else if (CanopyTram.ride(level, d.origin, p, q, kind)) bar(p, "message.allclear.canopy.tram_" + kind);
    }

    // ---------------------------------------------------------------- the first way: power

    /** Trips a sector breaker. Three, and the station goes dark: the first way to loosen the carrier. */
    public static void breaker(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        CompoundTag s = d.story;
        if (s.getInt(ROUTE) == TIMING) {
            Thoughts.say(p, "canopy_breaker_sealed", Thoughts.STEWARD);
            bar(p, "message.allclear.canopy.breaker_sealed");
            return;
        }
        long bit = 1L << (CanopyStation.BREAKER_BIT + i);
        if ((d.bits & bit) != 0) {
            bar(p, "message.allclear.canopy.breaker_open", i + 1);
            return;
        }
        BlockPos at = d.origin.offset(CanopyStation.BREAKERS[i]);
        BlockState lever = level.getBlockState(at);
        if (lever.hasProperty(LeverBlock.POWERED)) level.setBlock(at, lever.setValue(LeverBlock.POWERED, true), 3);
        d.bits = (d.bits | bit | CanopyStation.ALARM) & ~(1L << i);
        d.setDirty();
        level.playSound(null, at, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 1.5F, 1.6F);
        level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2F, 0.6F);
        int open = Long.bitCount(d.bits >> CanopyStation.BREAKER_BIT & 7);
        bar(p, "message.allclear.canopy.breaker_tripped", i + 1, open);
        if (open < 3) Thoughts.say(p, "canopy_breaker_" + open, Thoughts.STEWARD);
        else {
            s.putInt(ROUTE, POWER);
            d.bits &= ~CanopyStation.HUB_POWER;
            eventAll(level, d, "canopy_route");
            eventAll(level, d, "canopy_route_power");
            sayAll(level, d, "canopy_power_done_1", Thoughts.STEWARD);
            sayAll(level, d, "canopy_power_done_2", Thoughts.STEWARD);
            for (ServerPlayer q : aboard(level, d)) Thoughts.think(q, "canopy_route_self");
            Scenes.after(300, () -> Canopy.set(level, CanopyStation.ALARM, false));
        }
        Canopy.tellSky(level.getServer());
        Canopy.refresh(level);
    }

    // ---------------------------------------------------------------- the second way: timing

    /** Whether three phases stand a third of a turn apart from one another. */
    public static boolean spread(int a, int b, int c) {
        int ab = Math.floorMod(b - a, 6), ac = Math.floorMod(c - a, 6);
        return ab != ac && (ab == 2 || ab == 4) && (ac == 2 || ac == 4);
    }

    /** Nudges a clock with the tuning crystal: it steps, and the next clock round steps with it. */
    public static void nudge(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        CompoundTag s = d.story;
        if (s.getInt(ROUTE) == POWER) {
            Thoughts.think(p, "canopy_clock_dead");
            bar(p, "message.allclear.canopy.clock_dead");
            return;
        }
        if (s.getInt(ROUTE) == TIMING) {
            bar(p, "message.allclear.canopy.clock_done");
            return;
        }
        if (!p.getMainHandItem().is(RelayParts.CRYSTAL.get()) && !p.getOffhandItem().is(RelayParts.CRYSTAL.get())) {
            Thoughts.think(p, "canopy_clock_crystal");
            bar(p, "message.allclear.canopy.clock_crystal");
            return;
        }
        int[] phase = {CanopyStation.phase(d.bits, 0), CanopyStation.phase(d.bits, 1), CanopyStation.phase(d.bits, 2)};
        phase[i] = (phase[i] + 1) % 6;
        phase[(i + 1) % 3] = (phase[(i + 1) % 3] + 1) % 6;
        for (int k = 0; k < 3; k++) Canopy.phase(level, k, phase[k]);
        BlockPos at = d.origin.offset(CanopyStation.CLOCKS[i]);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1F, 0.6F + phase[i] * 0.15F);
        Thoughts.say(p, "canopy_clock_1", Thoughts.STEWARD);
        bar(p, "message.allclear.canopy.phases", phase[0] * 60, phase[1] * 60, phase[2] * 60);
        if (spread(phase[0], phase[1], phase[2])) {
            s.putInt(ROUTE, TIMING);
            // Out of step: every other pylon drops out of the line.
            d.bits = d.bits & ~CanopyStation.PYLONS | 0x55L << CanopyStation.PYLON_BIT | CanopyStation.TIMED;
            // Breakers somebody had already opened are closed again: the station works, and STEWARD uses it.
            d.bits = d.bits & ~(7L << CanopyStation.BREAKER_BIT | CanopyStation.ALARM) | CanopyStation.SECTORS;
            d.setDirty();
            level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2F, 1.4F);
            eventAll(level, d, "canopy_route");
            eventAll(level, d, "canopy_route_timing");
            sayAll(level, d, "canopy_timing_done_1", Thoughts.STEWARD);
            sayAll(level, d, "canopy_timing_done_2", Thoughts.STEWARD);
            for (ServerPlayer q : aboard(level, d)) Thoughts.think(q, "canopy_route_self");
            Canopy.tellSky(level.getServer());
        }
        Canopy.refresh(level);
    }

    // ---------------------------------------------------------------- the offer

    /** The carrier console in the Switching Core. */
    public static void console(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        CompoundTag s = d.story;
        int hold = s.getInt(HOLD);
        if (hold == CanopyHold.DONE) {
            Thoughts.think(p, s.getInt(OFFER) == ACCEPTED ? "canopy_console_sent" : "canopy_console_dead");
            return;
        }
        if (hold == CanopyHold.ACTIVE) {
            bar(p, "message.allclear.canopy.hold_hint");
            return;
        }
        if (s.getInt(OFFER) == ACCEPTED) {
            bar(p, "message.allclear.canopy.sending", Math.max(1, s.getInt(WAIT) / 20));
            return;
        }
        if (hold == CanopyHold.RECHARGING) {
            long left = s.getLong("Recharge") - level.getGameTime();
            if (left > 0) {
                bar(p, "message.allclear.canopy.recharging", (left + 19) / 20);
                return;
            }
            CanopyHold.start(level, d, p);
            return;
        }
        if (s.getInt(ROUTE) == 0) {
            Thoughts.say(p, "canopy_console_locked", Thoughts.STEWARD);
            Thoughts.think(p, "canopy_console_locked_self");
            bar(p, "message.allclear.canopy.console_locked");
            return;
        }
        if (s.getInt(OFFER) == 0) {
            s.putInt(OFFER, OFFERED);
            d.setDirty();
            eventAll(level, d, "canopy_offer");
            Thoughts.speak(p, "canopy_offer_1", Thoughts.STEWARD);
            Thoughts.speak(p, "canopy_offer_2", Thoughts.STEWARD);
        }
        choice(p);
    }

    /** The two answers, in chat, to click. */
    private static void choice(ServerPlayer p) {
        MutableComponent accept = Component.translatable("message.allclear.canopy.answer_accept").withStyle(st -> st.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/canopyanswer accept")));
        MutableComponent refuse = Component.translatable("message.allclear.canopy.answer_refuse").withStyle(st -> st.withColor(ChatFormatting.GOLD)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/canopyanswer refuse")));
        p.sendSystemMessage(Component.translatable("message.allclear.canopy.offer").withStyle(ChatFormatting.AQUA));
        p.sendSystemMessage(accept);
        p.sendSystemMessage(refuse);
    }

    /** The answer to the offer: leave it on, or take it down. */
    public static boolean answer(ServerPlayer p, boolean accept) {
        ServerLevel level = p.server.overworld();
        Canopy.Data d = Canopy.Data.get(p.server);
        CompoundTag s = d.story;
        if (d.origin == null || s.getInt(OFFER) != OFFERED || s.getInt(HOLD) != CanopyHold.IDLE) return false;
        if (p.level() != level || p.distanceToSqr(d.origin.getX() + 0.5, d.origin.getY() + 26, d.origin.getZ() - 6.5) > 24 * 24) {
            bar(p, "message.allclear.canopy.answer_far");
            return false;
        }
        if (accept) {
            s.putInt(OFFER, ACCEPTED);
            s.putInt(WAIT, WAIT_TICKS);
            d.setDirty();
            eventAll(level, d, "canopy_offer_accept");
            sayAll(level, d, "canopy_accept_1", Thoughts.STEWARD);
            for (ServerPlayer q : aboard(level, d)) bar(q, "message.allclear.canopy.sending", WAIT_TICKS / 20);
        } else {
            s.putInt(OFFER, REFUSED);
            d.setDirty();
            eventAll(level, d, "canopy_offer_refuse");
            CanopyHold.start(level, d, p);
        }
        return true;
    }

    // ---------------------------------------------------------------- the archive

    /** How many spools this player's case may hold: three, and all of them for somebody who took the carrier down. */
    static int caseHolds(ServerPlayer p, Canopy.Data d) {
        return d.story.getInt(HOLD) == CanopyHold.DONE && d.story.getInt(OFFER) == REFUSED ? CanopyItems.SPOOLS : CanopyItems.HOLDS;
    }

    /** A spool on its stand: use it to hear it, sneak and use it to load it into the case (or take it out). */
    static void spool(ServerLevel level, Canopy.Data d, ServerPlayer p, int i, boolean load) {
        CompoundTag data = StoryEvents.data(p);
        int mask = data.getInt(SPOOLS_TAG);
        Thoughts.say(p, "canopy_archive_1", Thoughts.STEWARD);
        if (!hasCase(p)) {
            ItemStack fresh = CanopyItems.caseOf(mask);
            if (!p.getInventory().add(fresh)) p.drop(fresh, false);
            p.sendSystemMessage(Component.translatable("message.allclear.canopy.case_given").withStyle(ChatFormatting.GRAY));
        }
        if (load) {
            toggle(level, d, p, i);
            return;
        }
        level.playSound(null, d.origin.offset(CanopyStation.SPOOLS[i]), SoundEvents.UI_LOOM_SELECT_PATTERN, SoundSource.BLOCKS, 1F, 0.8F);
        p.sendSystemMessage(Component.translatable("spool.allclear.label", Component.translatable("spool.allclear." + (i + 1) + ".title"),
                Component.translatable("spool.allclear." + (i + 1) + ".filed")).withStyle(ChatFormatting.AQUA));
        for (Component page : CanopyItems.letter(i)) p.sendSystemMessage(page.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        boolean in = (mask >> i & 1) != 0;
        p.sendSystemMessage(Component.translatable(in ? "message.allclear.canopy.spool_unload" : "message.allclear.canopy.spool_load", Integer.bitCount(mask), caseHolds(p, d))
                .withStyle(st -> st.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/canopyspool " + (i + 1)))));
    }

    private static boolean hasCase(ServerPlayer p) {
        for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(CanopyItems.SPOOL_CASE.get())) return true;
        return false;
    }

    /** Loads a spool into the player's case, or takes it out again. */
    public static boolean toggle(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        if (i < 0 || i >= CanopyItems.SPOOLS || d.origin == null) return false;
        if (p.distanceToSqr(d.origin.getX() + 0.5, d.origin.getY() + 18, d.origin.getZ() + 0.5) > 16 * 16) {
            bar(p, "message.allclear.canopy.spool_far");
            return false;
        }
        CompoundTag data = StoryEvents.data(p);
        int mask = data.getInt(SPOOLS_TAG), holds = caseHolds(p, d);
        boolean in = (mask >> i & 1) != 0;
        if (!in && Integer.bitCount(mask) >= holds) {
            bar(p, "message.allclear.canopy.case_full", holds);
            Thoughts.say(p, "canopy_archive_full", Thoughts.STEWARD);
            return false;
        }
        mask ^= 1 << i;
        data.putInt(SPOOLS_TAG, mask);
        boolean found = false;
        for (int k = 0; k < p.getInventory().getContainerSize(); k++) {
            ItemStack stack = p.getInventory().getItem(k);
            if (!stack.is(CanopyItems.SPOOL_CASE.get())) continue;
            CanopyItems.set(stack, mask);
            found = true;
        }
        if (!found) {
            ItemStack fresh = CanopyItems.caseOf(mask);
            if (!p.getInventory().add(fresh)) p.drop(fresh, false);
        }
        level.playSound(null, p.blockPosition(), in ? SoundEvents.ITEM_FRAME_REMOVE_ITEM : SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.PLAYERS, 1F, 1.2F);
        bar(p, in ? "message.allclear.canopy.spool_out" : "message.allclear.canopy.spool_in", Component.translatable("spool.allclear." + (i + 1) + ".title"), Integer.bitCount(mask), holds);
        if (Integer.bitCount(mask) >= CanopyItems.HOLDS && Story.award(p, "canopy_archive")) {
            AllClearState.get(p.server).firstTime("canopy_archive");
            Thoughts.say(p, "canopy_archive_done", Thoughts.STEWARD);
            Thoughts.think(p, "canopy_archive_self");
        }
        return true;
    }

    // ---------------------------------------------------------------- afterwards

    /** The counter-move: STEWARD relights one pylon. Returns its core (in the world), or null to fall back to a mast on the ground. */
    @Nullable
    public static BlockPos relightForJam(ServerPlayer p) {
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null || !Story.has(p, "canopy_aboard")) return null;
        ServerLevel level = p.server.overworld();
        int pylon = 1 + p.getRandom().nextInt(7);                                    // never the amber sector's own
        Canopy.relight(level, pylon);
        BlockPos core = CanopyStation.core(pylon);
        Canopy.drawNear(level, core, 0);
        Canopy.refresh(level);
        Thoughts.say(p, "canopy_jam", Thoughts.STEWARD);
        Scenes.afterThoughts(p, 40, () -> Thoughts.think(p, "canopy_jam_self"));
        p.sendSystemMessage(Component.translatable("message.allclear.canopy.relit", pylon + 1).withStyle(ChatFormatting.GOLD));
        return d.origin.offset(core);
    }

    /** A relit pylon's core, cut out by hand. */
    public static void coreCut(ServerLevel level, Canopy.Data d, BlockPos pos) {
        int pylon = CanopyStation.relit(d.bits);
        if (pylon < 0 || !pos.equals(d.origin.offset(CanopyStation.core(pylon)))) return;
        d.bits &= ~(1L << (CanopyStation.PYLON_BIT + pylon));
        Canopy.relight(level, -1);
        // The cell is empty now: dark panel again, once the hand that broke it is out of the way.
        Scenes.after(2, () -> {
            if (level.getBlockState(pos).isAir()) level.setBlock(pos, CanopyStation.UNLIT, 3);
        });
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2F, 0.8F);
    }


    // ---------------------------------------------------------------- ticking

    /** Every quarter second: the hold if there is one, the wait if the offer was taken. */
    static void tick(ServerLevel level, Canopy.Data d, long tick) {
        CompoundTag s = d.story;
        CanopyHold.tick(level, d);
        int wait = s.getInt(WAIT);
        if (wait > 0 && s.getInt(OFFER) == ACCEPTED && s.getInt(HOLD) != CanopyHold.DONE) {
            int left = wait - 5;
            s.putInt(WAIT, left);
            d.setDirty();
            int before = (WAIT_TICKS - wait) / 300, after = (WAIT_TICKS - left) / 300;
            if (after > before && after <= 7) sayAll(level, d, "canopy_wait_" + after, Thoughts.STEWARD);
            if (left <= 0) CanopyHold.finish(level, d, true);
        }
        if (tick % 100 == 0) CanopyTram.sweep(level, d.origin);
    }

    /** Nobody dies of the hold: whoever falls is carried back to the lockers, and it costs a minute. */
    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension() != Level.OVERWORLD) return;
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null || d.story.getInt(HOLD) != CanopyHold.ACTIVE || !near(d, p, 200)) return;
        event.setCanceled(true);
        CanopyHold.back(p.serverLevel(), d, p, true);
    }

    // ---------------------------------------------------------------- dev

    /** Dev and shots: jump the story to a step. */
    static boolean dev(ServerPlayer p, String step) {
        ServerLevel level = p.server.overworld();
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null) return false;
        CompoundTag s = d.story;
        switch (step) {
            case "power" -> { for (int i = 0; i < 3; i++) breaker(level, d, p, i); }
            case "timing" -> {
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(RelayParts.CRYSTAL.get()));
                for (int i : new int[]{0, 0, 2, 2, 2, 2}) nudge(level, d, p, i);
            }
            case "offer" -> console(level, d, p);
            case "accept" -> { return answer(p, true); }
            case "refuse" -> { return answer(p, false); }
            case "win" -> {
                if (s.getInt(HOLD) == CanopyHold.ACTIVE) s.putInt("Prog", CanopyHold.TOTAL);
                else CanopyHold.finish(level, d, false);
            }
            case "fail" -> CanopyHold.fail(level, d, "canopy_fail_left");
            case "skip_wait" -> s.putInt(WAIT, 5);
            case "phase3" -> s.putInt("Prog", CanopyHold.TOTAL * 2 / 3 + 1);
            case "wave" -> s.putInt("NextWave", 0);
            case "pull" -> {
                d.bits &= ~CanopyStation.SPLICED;
                d.setDirty();
                Canopy.refresh(level);
            }
            case "breach" -> {
                s.putInt("Prog", Math.max(s.getInt("Prog"), CanopyHold.TOTAL * 2 / 3 + 1));
                s.putInt("Phase", 2);
                s.putInt("Breach", 2);
                s.putInt("BreachAt", s.getInt("Elapsed") - 160);
                d.bits |= 3L << CanopyStation.OUTER_BIT;
                d.setDirty();
                Canopy.refresh(level);
            }
            case "spools" -> { for (int i = 0; i < 3; i++) toggle(level, d, p, i); }
            case "reset" -> {
                reset();
                d.story = new CompoundTag();
                d.bits = CanopyStation.PRISTINE;
                d.setDirty();
                Canopy.tellSky(p.server);
                Canopy.refresh(level);
            }
            default -> { return false; }
        }
        return true;
    }
}
