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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The chapter aboard CANOPY (Line of Sight, slice E): coming aboard, the staff, the Message Archive and its spools,
 * the two ways to loosen the carrier (power or timing), STEWARD's offer at the Switching Core, and then either the
 * wait or the hold ({@link CanopyHold}), and a real person on the channel.
 *
 * <p>One station, one story: the route, the offer and the hold are the world's, kept in {@link Canopy.Data#story};
 * the events are each player's. Anyone who boards later is caught up with what the world has already done, and
 * nobody is ever left without an event the chapter needs: not a late arrival, not somebody who walked away during
 * the wait, not an old save.
 */
public final class CanopyStory {
    private CanopyStory() {}

    /** Every event of the chapter, in order. Each is a story advancement and a world key of the same name. */
    public static final String[] EVENTS = {"canopy_aboard", "canopy_staff", "canopy_archive", "canopy_route", "canopy_route_power",
            "canopy_route_timing", "canopy_offer", "canopy_offer_accept", "canopy_offer_refuse", "carrier_cut"};
    static final String[] STEPS = {"power", "timing", "offer", "accept", "refuse", "win", "fail", "skip_wait", "phase3", "breach", "wave", "lift", "pull",
            "spools", "reset"};

    public static final String ROUTE = "Route", OFFER = "Offer", HOLD = "Hold", WAIT = "Wait";
    public static final int POWER = 1, TIMING = 2;
    public static final int OFFERED = 1, ACCEPTED = 2, REFUSED = 3;
    /** How long the accepted message takes to go: two minutes alone with STEWARD. */
    public static final int WAIT_TICKS = 2400;
    /** Per-player: which spools are in the case, and what has been said to them once. */
    public static final String SPOOLS_TAG = "CanopySpools", ABOARD_TAG = "CanopyAboard", TABLE_TAG = "CanopyTable", CAUGHT_TAG = "CanopyCaughtTo",
            UPSTAIRS_TAG = "CanopyUpstairs", SEALED_TAG = "CanopySealed", GREETED_TAG = "CanopyGreeted", PAST_TAG = "CanopyPast";
    /** How far the world's story has gone, as a late arrival is told it: 1 a route, 2 the offer made, 3 answered, 4 over. */
    static final int ROUTE_DONE = 1, OFFER_MADE = 2, ANSWERED = 3, OVER = 4;

    private static final Map<UUID, Long> CLICKED = new HashMap<>();

    static void init(IEventBus bus) {
        CanopyItems.init();
        bus.addListener(CanopyStory::onUse);
        bus.addListener(EventPriority.HIGHEST, CanopyStory::onDeath);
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
        if (d.origin == null || p.level().dimension() != Level.OVERWORLD) return false;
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

    /** STEWARD, aboard: silent once it is gone. */
    private static void steward(ServerPlayer p, String id) {
        if (!AllClearState.get(p.server).isStewardDestroyed()) Thoughts.say(p, id, Thoughts.STEWARD);
    }

    static void bar(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.AQUA), true);
    }

    /** How far the world's story has gone. */
    static int stage(Canopy.Data d) {
        CompoundTag s = d.story;
        if (s.getInt(HOLD) == CanopyHold.DONE) return OVER;
        int offer = s.getInt(OFFER);
        return offer >= ACCEPTED ? ANSWERED : offer == OFFERED ? OFFER_MADE : s.getInt(ROUTE) != 0 ? ROUTE_DONE : 0;
    }

    private static boolean pair(ServerPlayer p, boolean known, boolean first, String a, String b) {
        if (known) return Story.award(p, first ? a : b);
        // The world never recorded which: both, so that neither branch of the quest book is left open.
        if (Story.has(p, a) || Story.has(p, b)) return false;
        return Story.award(p, a) | Story.award(p, b);
    }

    /**
     * Gives one player every event the world's story has already earned: somebody who came aboard after the route was
     * found, after the offer, after it was all over; somebody who took part and was elsewhere when it ended. With
     * {@code tell}, a caption says what happened here.
     */
    static void catchUp(ServerPlayer p, Canopy.Data d, boolean tell) {
        int stage = stage(d);
        CompoundTag data = StoryEvents.data(p);
        if (data.getInt(CAUGHT_TAG) >= stage) return;
        data.putInt(CAUGHT_TAG, stage);
        CompoundTag s = d.story;
        int route = s.getInt(ROUTE), offer = s.getInt(OFFER);
        boolean fresh = false;
        if (stage >= ROUTE_DONE) {
            fresh |= Story.award(p, "canopy_route");
            fresh |= pair(p, route != 0, route == POWER, "canopy_route_power", "canopy_route_timing");
        }
        if (stage >= ANSWERED) fresh |= Story.award(p, "canopy_offer");
        if (stage >= ANSWERED) fresh |= pair(p, offer >= ACCEPTED, offer == ACCEPTED, "canopy_offer_accept", "canopy_offer_refuse");
        if (stage >= OVER) fresh |= Story.award(p, "carrier_cut");
        if (fresh && tell) p.sendSystemMessage(Component.translatable("message.allclear.canopy.caught." + stage
                + (offer == ACCEPTED ? ".accept" : stage == ANSWERED ? ".refuse" : "")).withStyle(ChatFormatting.AQUA));
    }

    // ---------------------------------------------------------------- the relay on the ground

    /** The carrier is still up for this player: their own relay is spoken over, not heard. */
    public static boolean carrierUp(ServerPlayer p) {
        return Canopy.origin(p.server) != null && !AllClearState.get(p.server).has("carrier_cut") && !Story.has(p, "marian_contact");
    }

    /** What using a Long-Range Relay does while the carrier is up: the player learns that the voice comes from above. */
    public static void spokenOver(ServerPlayer p) {
        AllClearState.get(p.server).firstTime("horizon_known");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1F, 0.6F);
        // Before the dish finds the ring it is only a hail that nobody answers.
        Thoughts.think(p, Story.has(p, "canopy_found") ? "canopy_look_up" : "canopy_no_reply");
        bar(p, "message.allclear.canopy.no_reply");
    }

    /** The carrier console, for the first report offered aboard. */
    public static boolean isConsole(ServerPlayer p, BlockPos pos) {
        BlockPos o = Canopy.origin(p.server);
        return o != null && p.level().dimension() == Level.OVERWORLD && pos.equals(o.offset(CanopyStation.CONSOLE));
    }

    /** The price of leaving the carrier up: STEWARD adds a line to everything that goes out, and says so. */
    public static void appended(ServerPlayer p) {
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.story.getInt(OFFER) != ACCEPTED || AllClearState.get(p.server).isStewardDestroyed()) return;
        p.sendSystemMessage(Component.translatable("message.allclear.canopy.appended").withStyle(ChatFormatting.AQUA));
    }

    /** Where the guidance card points once the player has found the station for themselves. */
    @Nullable
    public static GlobalPos guide(ServerPlayer p) {
        BlockPos o = Canopy.origin(p.server);
        return o == null || !Story.has(p, "canopy_aboard") ? null : GlobalPos.of(Level.OVERWORLD, o.offset(40, 9, 0));
    }

    /** Where each step of the chapter aboard is: the marker goes to the thing itself, not to the middle of the station. */
    @Nullable
    public static GlobalPos step(ServerPlayer p, String step) {
        Canopy.Data d = Canopy.Data.get(p.server);
        BlockPos o = d.origin;
        if (o == null || !Story.has(p, "canopy_found")) return null;
        BlockPos l = !Story.has(p, "canopy_aboard") ? new BlockPos(40, 9, 0) : switch (step) {
            case "staff" -> new BlockPos(0, 1, 136);
            case "archive" -> new BlockPos(0, 17, -7);
            case "route" -> {
                BlockPos power = new BlockPos(154, 1, 0), lab = new BlockPos(0, 33, 0);
                if (d.story.getInt("Links") != 0) yield power;
                if (d.story.getInt("Nudges") != 0) yield lab;
                yield p.blockPosition().distSqr(o.offset(power)) < p.blockPosition().distSqr(o.offset(lab)) ? power : lab;      // whichever they are nearer
            }
            case "cut" -> {
                if (d.story.getInt(HOLD) == CanopyHold.ACTIVE)
                    for (int i = 0; i < 3; i++) if ((d.bits >> CanopyStation.SPLICE_BIT + i & 1) != 0) yield CanopyStation.SPLICES[i];
                yield CanopyStation.CONSOLE;
            }
            default -> CanopyStation.CONSOLE;
        };
        return GlobalPos.of(Level.OVERWORLD, o.offset(l));
    }

    public static void onLogin(ServerPlayer p) {
        oldSaves(p.server, Canopy.Data.get(p.server));
    }

    /**
     * Old saves, and anyone who reaches Marian some other way: a player who already has her on the line is past all
     * this and is given every event of it, theirs alone. The station itself moves on only if nobody in this world has
     * started its story; a world where others are playing the chapter is left exactly as it is.
     */
    static void oldSaves(MinecraftServer server, Canopy.Data d) {
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        // Whether the world itself is past it is decided once, by who is there the first time anybody is.
        boolean veteran = false, judged = d.story.getBoolean("Judged");
        if (!judged) {
            d.story.putBoolean("Judged", true);
            d.setDirty();
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (d.origin != null && CanopyHold.tookPart(d, p)) catchUp(p, d, false);
            if (!Story.has(p, "marian_contact")) continue;
            CompoundTag data = StoryEvents.data(p);
            if (data.getBoolean(PAST_TAG)) continue;
            data.putBoolean(PAST_TAG, true);
            if (!Story.has(p, "canopy_aboard")) {
                // Never set foot on it: the whole chapter is behind them, the optional parts too.
                veteran = true;
                for (String e : new String[]{"canopy_aboard", "canopy_staff", "canopy_archive"}) Story.award(p, e);
            }
            for (String e : new String[]{"canopy_route", "canopy_offer", "carrier_cut"}) Story.award(p, e);
            pair(p, false, false, "canopy_route_power", "canopy_route_timing");
            pair(p, false, false, "canopy_offer_accept", "canopy_offer_refuse");
        }
        if (veteran && !judged) skipWorld(server);
    }

    /** Somebody has met Marian in person. The carrier comes down with them, unless a friend here has the ring still ahead of them. */
    public static void reachedMars(ServerPlayer p) {
        for (ServerPlayer q : p.server.getPlayerList().getPlayers()) if (!Story.has(q, "marian_contact")) return;
        skipWorld(p.server);
    }

    /** The world is past the chapter: the carrier is down and the ring shows it. Only if nobody here has started it. */
    public static void skipWorld(MinecraftServer server) {
        Canopy.Data d = Canopy.Data.get(server);
        CompoundTag s = d.story;
        AllClearState state = AllClearState.get(server);
        if (s.getInt(ROUTE) != 0 || s.getInt(OFFER) != 0 || s.getInt(HOLD) != CanopyHold.IDLE || s.getInt(WAIT) != 0 || state.has("canopy_aboard")) return;
        s.putInt(HOLD, CanopyHold.DONE);
        s.putInt(OFFER, REFUSED);
        // An ending has already lit or darkened the hull its own way: only the carrier goes.
        if (d.ending.isEmpty()) d.bits = d.bits & ~(CanopyStation.PYLONS | CanopyStation.EXTERIOR | CanopyStation.SPLICED) | CanopyStation.AMBER;
        else d.bits &= ~(CanopyStation.PYLONS | CanopyStation.SPLICED);
        d.setDirty();
        state.firstTime("carrier_cut");
        state.firstTime("horizon_known");
        Canopy.tellSky(server);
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
            if (staff != null) {
                says(p, staff, "dialogue.allclear.settler.canopy.greet");
                greeted(p, staff);
            }
            steward(p, "canopy_aboard_1");
            // Somebody who reached Mars before ever coming here is told why it is dark.
            steward(p, data.getBoolean(PAST_TAG) && d.story.getInt(ROUTE) == 0 && d.story.getInt(HOLD) == CanopyHold.DONE ? "canopy_aboard_past"
                    : d.story.getInt(HOLD) == CanopyHold.DONE && d.story.getInt(OFFER) != ACCEPTED ? "canopy_aboard_down" : "canopy_aboard_2");
            Thoughts.think(p, "canopy_aboard_self");
        }
        if (!data.getBoolean(TABLE_TAG) && Canopy.inBox(l, -15, 0, 128, 15, 8, 157)) {
            data.putBoolean(TABLE_TAG, true);
            event(p, "canopy_staff");
            FacsimileEntity staff = nearestStaff(level, p, 30);
            if (staff != null) says(p, staff, "dialogue.allclear.settler.canopy.table");
            Thoughts.think(p, Canopy.supperTime(level) ? "canopy_table_supper" : "canopy_table_self");
        }
        // Somebody who boards after the world has moved on is told what was done here, and misses nothing for it.
        catchUp(p, d, true);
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
    /** What each post talks about, by post: nobody in Power Distribution has opinions about the garden. */
    static final int[][] POST_LINES = {{2, 6}, {2, 6}, {2, 6}, {2, 6}, {4, 8}, {1, 4}, {3, 10}, {1, 4}, {7}, {8, 3}, {8, 3}, {3}, {9}, {5}};

    private static boolean greeted(ServerPlayer p, FacsimileEntity staff) {
        int post = Canopy.post(staff);
        if (post < 0) return true;
        CompoundTag data = StoryEvents.data(p);
        int mask = data.getInt(GREETED_TAG);
        if ((mask >> post & 1) != 0) return true;
        data.putInt(GREETED_TAG, mask | 1 << post);
        return false;
    }

    /** What a settler says instead of its usual line: the station's staff, and the settlement once there has been trouble upstairs. */
    @Nullable
    public static Component staffLine(FacsimileEntity settler, Player player) {
        if (!(player instanceof ServerPlayer p)) return null;
        if (Canopy.isStaff(settler)) {
            if (settler.isFaceOpen()) return null;
            if (settler.getTags().contains(Canopy.SUPPER_TAG) && Canopy.supperTime(p.serverLevel())) return Component.translatable("dialogue.allclear.settler.canopy.supper");
            CompoundTag s = Canopy.Data.get(p.server).story;
            int hold = s.getInt(HOLD);
            if (hold == CanopyHold.ACTIVE) return Component.translatable("dialogue.allclear.settler.canopy_hold." + (1 + settler.getRandom().nextInt(STAFF_HOLD_LINES)));
            // The first thing any of them says to you is good morning. At any hour.
            boolean met = greeted(p, settler);
            if (Integer.bitCount(StoryEvents.data(p).getInt(GREETED_TAG)) >= 4) event(p, "canopy_staff");      // the one at the hatch and three more
            if (!met) return Component.translatable("dialogue.allclear.settler.canopy.greet");
            if (hold == CanopyHold.DONE) return Component.translatable((accepted(p.server) ? "dialogue.allclear.settler.canopy_after_accept." : "dialogue.allclear.settler.canopy_after.") + (1 + settler.getRandom().nextInt(STAFF_AFTER_LINES)));
            int post = Canopy.post(settler);
            int[] lines = post >= 0 && post < POST_LINES.length ? POST_LINES[post] : new int[]{1};
            return Component.translatable("dialogue.allclear.settler.canopy." + lines[settler.getRandom().nextInt(lines.length)]);
        }
        if (!AllClearState.get(p.server).has("carrier_cut") || Canopy.Data.get(p.server).story.getInt(ROUTE) == 0) return null;      // nobody did anything up there
        CompoundTag data = StoryEvents.data(p);
        if (data.getBoolean(UPSTAIRS_TAG)) return null;
        data.putBoolean(UPSTAIRS_TAG, true);
        return Component.translatable(accepted(p.server) ? "dialogue.allclear.settler.upstairs_accept" : "dialogue.allclear.settler.upstairs");
    }

    // ---------------------------------------------------------------- hands on the station

    /** The button beside the carrier lever: leave it on, and STEWARD sends your message. */
    public static final BlockPos SEND = new BlockPos(-2, 26, -7);
    /** After the carrier: the rooms say so too. The signs are rewritten where they hang; nothing redraws them. */
    static void afterSigns(ServerLevel level, Canopy.Data d, boolean accepted) {
        if (d.origin == null || d.story.getBoolean("Signs")) return;
        // All three or not yet: tried again until somebody has the hub loaded.
        for (BlockPos l : new BlockPos[]{new BlockPos(-8, 11, 4), new BlockPos(0, 25, -8), new BlockPos(-4, 25, -8)})
            if (!level.isLoaded(d.origin.offset(l)) || !(level.getBlockEntity(d.origin.offset(l)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity)) return;
        d.story.putBoolean("Signs", true);
        d.setDirty();
        sign(level, d.origin.offset(-8, 11, 4), "MARS BAND", accepted ? "SHARED" : "CLEAR", accepted ? "ONE LIGHT" : "SINCE TODAY", accepted ? "IS YOURS" : "");
        sign(level, d.origin.offset(-8, 10, 4), accepted ? "INBOUND: OPEN" : "INBOUND: LIVE", "OUTBOUND:", accepted ? "SIGNED TWICE" : "AS SPOKEN");
        sign(level, d.origin.offset(-8, 11, -4), "TRAFFIC CONTROL", accepted ? "OUTBOUND:" : "NOTHING TO", accepted ? "YOURS AND MINE" : "CONTROL");
        sign(level, d.origin.offset(-2, 25, -8), "SEND", accepted ? "SENT" : "NOT USED");
        if (accepted) sign(level, d.origin.offset(0, 19, -4), "MESSAGE ARCHIVE", "RECEIVED 14,612", "DELIVERED 1", "LOST 0");
        sign(level, d.origin.offset(0, 25, -8), "CARRIER", accepted ? "STILL UP" : "DOWN", accepted ? "ONE VOICE ADDED" : "SINCE TODAY");
        sign(level, d.origin.offset(-4, 25, -8), "SWITCHING CORE", accepted ? "8 PYLONS" : "0 PYLONS", accepted ? "1 CARRIER" : "0 CARRIER", "1 VOICE");
    }

    private static void sign(ServerLevel level, BlockPos at, String... lines) {
        if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) return;
        var text = sign.getFrontText();
        for (int i = 0; i < 4; i++) text = text.setMessage(i, Component.literal(i < lines.length ? lines[i] : ""));
        sign.setText(text, true);
        level.sendBlockUpdated(at, sign.getBlockState(), sign.getBlockState(), 3);
    }

    public static final int CONSOLE_FIXTURE = 16, SEND_FIXTURE = 17, BRAKE_FIXTURE = 80;

    /** Which fixture a station cell is: kind * 16 + index, or -1. */
    public static int fixture(BlockPos l) {
        if (l.equals(CanopyStation.CONSOLE)) return CONSOLE_FIXTURE;
        if (l.equals(SEND)) return SEND_FIXTURE;
        for (int i = 0; i < 3; i++) if (l.equals(CanopyStation.SPLICES[i])) return 32 + i;
        for (int i = 0; i < 2; i++) if (l.equals(CanopyStation.WHEELS[i])) return 48 + i;
        for (int i = 0; i < 3; i++) if (l.equals(CanopyStation.BREAKERS[i])) return 64 + i;
        if (l.equals(CanopyStation.BRAKE) || l.equals(CanopyStation.BRAKE_REPEATER)) return BRAKE_FIXTURE;
        for (int i = 0; i < 3; i++) if (l.equals(CanopyStation.CLOCKS[i])) return 96 + i;
        // A spool, or the stand it left: an empty stand still takes its spool back.
        for (int i = 0; i < 8; i++) {
            BlockPos spool = CanopyStation.SPOOLS[i];
            if (l.getX() == spool.getX() && l.getZ() == spool.getZ() && (l.getY() == spool.getY() || l.getY() == spool.getY() - 1)) return 112 + i;
        }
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
        // A held button trips a breaker; it does not pull the link as well.
        if (fixture >> 4 == 4 && d.story.getLong("Reclose" + (fixture & 15)) > now + RECLOSE_TICKS - 20) return;
        use(level, d, p, fixture);
    }

    /** One use of a fixture (also how the tests press things). */
    public static void use(ServerLevel level, Canopy.Data d, ServerPlayer p, int fixture) {
        int i = fixture & 15;
        switch (fixture >> 4) {
            case 1 -> {
                if (i == 0) console(level, d, p);
                else send(level, d, p);
            }
            case 2 -> CanopyHold.pull(level, d, p, i);
            case 3 -> CanopyHold.wheel(level, d, p, i);
            case 4 -> breaker(level, d, p, i);
            case 5 -> CanopyHold.brake(level, d, p, CanopyHold.BRAKE_TICKS_LEVER);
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

    /** How long a tripped breaker stands open before the staff close it again. */
    public static final int RECLOSE_TICKS = 300;

    /**
     * Trips a sector breaker, and the attendant will close it again in a few seconds; used once more while it stands
     * open, its link comes out and it stays open. Three links, and the station goes dark: the first way to loosen the
     * carrier.
     */
    public static void breaker(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        CompoundTag s = d.story;
        if (s.getInt(ROUTE) == TIMING) {
            Thoughts.say(p, "canopy_breaker_sealed", Thoughts.STEWARD);
            bar(p, "message.allclear.canopy.breaker_sealed");
            return;
        }
        long bit = 1L << (CanopyStation.BREAKER_BIT + i);
        BlockPos at = d.origin.offset(CanopyStation.BREAKERS[i]);
        int links = s.getInt("Links");
        if ((links >> i & 1) != 0 || s.getInt(ROUTE) == POWER) {
            bar(p, "message.allclear.canopy.breaker_open", i + 1);
            return;
        }
        if ((d.bits & bit) == 0) {
            leverAt(level, at, true);
            d.bits = (d.bits | bit | CanopyStation.ALARM) & ~(1L << i);
            s.putLong("Reclose" + i, level.getGameTime() + RECLOSE_TICKS);
            d.setDirty();
            level.playSound(null, at, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 1.5F, 1.6F);
            level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2F, 0.6F);
            bar(p, "message.allclear.canopy.breaker_tripped", i + 1);
            Thoughts.say(p, "canopy_breaker_1", Thoughts.STEWARD);
            Canopy.tellSky(level.getServer());
            Canopy.refresh(level);
            return;
        }
        links |= 1 << i;
        s.putInt("Links", links);
        s.remove("Reclose" + i);
        d.setDirty();
        level.playSound(null, at, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F);
        level.playSound(null, at, SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.BLOCKS, 1.5F, 0.6F);
        int open = Integer.bitCount(links);
        bar(p, "message.allclear.canopy.breaker_link", i + 1, open);
        if (open == 2) Thoughts.say(p, "canopy_breaker_2", Thoughts.STEWARD);
        if (open == 3) {
            s.putInt(ROUTE, POWER);
            d.bits &= ~CanopyStation.HUB_POWER;
            eventAll(level, d, "canopy_route");
            eventAll(level, d, "canopy_route_power");
            sign(level, d.origin.offset(128, 3, 4), "POWER", "DISTRIBUTION", "THREE SECTORS", "ALL OPEN");
            sayAll(level, d, "canopy_power_done_1", Thoughts.STEWARD);
            sayAll(level, d, "canopy_power_done_2", Thoughts.STEWARD);
            for (ServerPlayer q : aboard(level, d)) Thoughts.think(q, "canopy_route_self");
            Scenes.after(300, () -> {
                if (!CanopyHold.active(d)) Canopy.set(level, CanopyStation.ALARM, false);
            });
        }
        Canopy.tellSky(level.getServer());
        Canopy.refresh(level);
    }

    private static void leverAt(ServerLevel level, BlockPos at, boolean open) {
        if (!level.isLoaded(at)) return;
        BlockState lever = level.getBlockState(at);
        if (lever.hasProperty(LeverBlock.POWERED)) level.setBlock(at, lever.setValue(LeverBlock.POWERED, open), 3);
    }

    /** The staff close what is only tripped: a breaker whose link is still in goes back after fifteen seconds. */
    private static void reclose(ServerLevel level, Canopy.Data d) {
        CompoundTag s = d.story;
        int owed = s.getInt("LeverOwed");
        for (int i = 0; i < 3 && owed != 0; i++) {
            BlockPos at = d.origin.offset(CanopyStation.BREAKERS[i]);
            if ((owed >> i & 1) == 0 || !level.isLoaded(at)) continue;
            if ((d.bits >> (CanopyStation.BREAKER_BIT + i) & 1) == 0) leverAt(level, at, false);
            s.putInt("LeverOwed", owed &= ~(1 << i));
            d.setDirty();
        }
        boolean any = false;
        for (int i = 0; i < 3; i++) {
            long due = s.getLong("Reclose" + i), bit = 1L << (CanopyStation.BREAKER_BIT + i);
            if (due == 0 || level.getGameTime() < due) continue;
            s.remove("Reclose" + i);
            d.setDirty();
            if ((d.bits & bit) == 0 || s.getInt(ROUTE) != 0) continue;
            BlockPos at = d.origin.offset(CanopyStation.BREAKERS[i]);
            if (level.isLoaded(at)) leverAt(level, at, false);
            else s.putInt("LeverOwed", s.getInt("LeverOwed") | 1 << i);              // nobody there: the lever goes up when somebody comes back
            d.bits = d.bits & ~bit | 1L << i;
            if ((d.bits >> CanopyStation.BREAKER_BIT & 7) == 0) d.bits &= ~CanopyStation.ALARM;
            level.playSound(null, at, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2F, 0.8F);
            for (ServerPlayer p : aboard(level, d))
                if (p.distanceToSqr(at.getX(), at.getY(), at.getZ()) < 40 * 40) bar(p, "message.allclear.canopy.breaker_reclosed", i + 1);
            any = true;
        }
        if (!any) return;
        Canopy.tellSky(level.getServer());
        Canopy.refresh(level);
    }

    /** The lab hums, and the hum beats: quick while the three clocks agree, slow when only two do, hardly at all when none. */
    private static void hum(ServerLevel level, Canopy.Data d, long tick) {
        if (d.story.getInt(ROUTE) != 0 || d.story.getInt(HOLD) != CanopyHold.IDLE) return;
        int a = CanopyStation.phase(d.bits, 0), b = CanopyStation.phase(d.bits, 1), c = CanopyStation.phase(d.bits, 2);
        int agree = (a == b ? 1 : 0) + (b == c ? 1 : 0) + (a == c ? 1 : 0);
        if (tick / 5 % (agree == 3 ? 2 : agree == 1 ? 5 : 12) != 0) return;
        for (ServerPlayer p : aboard(level, d)) {
            int y = p.getBlockY() - d.origin.getY();
            if (y < 32 || y > 40) continue;
            level.playSound(null, d.origin.offset(0, 34, 0), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.BLOCKS, 0.6F, agree == 3 ? 0.6F : agree == 1 ? 0.55F : 0.5F);
            return;
        }
    }

    /** Each clock's own phase, on the plate beside it. */
    private static void plates(ServerLevel level, Canopy.Data d) {
        int[][] at = {{-1, 33, -13}, {-13, 33, 1}, {13, 33, -1}};
        for (int k = 0; k < 3; k++)
            sign(level, d.origin.offset(at[k][0], at[k][1], at[k][2]), "CLOCK " + (char) ('A' + k), "PHASE " + CanopyStation.phase(d.bits, k) * 60, "PLEASE DO", "NOT ADJUST");
    }

    // ---------------------------------------------------------------- the second way: timing

    /** Whether three phases stand a third of a turn apart from one another. */
    public static boolean spread(int a, int b, int c) {
        int ab = Math.floorMod(b - a, 6), ac = Math.floorMod(c - a, 6);
        return ab != ac && (ab == 2 || ab == 4) && (ac == 2 || ac == 4);
    }

    /** Whether one more nudge would do it: STEWARD only says so when it is true. */
    static boolean oneFrom(int[] phase) {
        if (spread(phase[0], phase[1], phase[2])) return false;
        for (int i = 0; i < 3; i++) {
            int[] next = phase.clone();
            next[i]++;
            next[(i + 1) % 3]++;
            if (spread(next[0], next[1], next[2])) return true;
        }
        return false;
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
        plates(level, d);
        BlockPos at = d.origin.offset(CanopyStation.CLOCKS[i]);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1F, 0.6F + phase[i] * 0.15F);
        // It asks, then it explains, then it tells you where you stand: so the last step is a decision.
        int nudges = s.getInt("Nudges") + 1;
        s.putInt("Nudges", nudges);
        Thoughts.say(p, oneFrom(phase) ? "canopy_clock_5" : nudges >= 3 ? "canopy_clock_3" : "canopy_clock_1", Thoughts.STEWARD);
        if (!spread(phase[0], phase[1], phase[2])) {
            // The pylons the two moved clocks keep blink out for half a second: seen from the lab's windows.
            long blink = 0;
            for (int k = 0; k < 8; k++) if (k % 3 == i || k % 3 == (i + 1) % 3) blink |= 1L << CanopyStation.PYLON_BIT + k;
            long dropped = d.bits & blink;
            if (dropped != 0) {
                Canopy.set(level, dropped, false);
                Scenes.after(10, () -> {
                    if (d.origin != null && d.story.getInt(ROUTE) == 0 && d.story.getInt(HOLD) == CanopyHold.IDLE) Canopy.set(level, dropped, true);
                });
            }
        }
        bar(p, "message.allclear.canopy.phases", phase[0] * 60, phase[1] * 60, phase[2] * 60);
        if (spread(phase[0], phase[1], phase[2])) {
            s.putInt(ROUTE, TIMING);
            // Out of step: every other pylon drops out of the line.
            d.bits = d.bits & ~CanopyStation.PYLONS | 0x55L << CanopyStation.PYLON_BIT | CanopyStation.TIMED;
            // Breakers somebody had already opened are closed again: the station works, and STEWARD uses it.
            for (int k = 0; k < 3; k++) {
                s.remove("Reclose" + k);
                BlockPos lever = d.origin.offset(CanopyStation.BREAKERS[k]);
                if (level.isLoaded(lever)) leverAt(level, lever, false);
                else s.putInt("LeverOwed", s.getInt("LeverOwed") | 1 << k);
            }
            s.remove("Links");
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

    /** How long after the offer begins before either control answers it: nobody refuses a question by double-clicking. */
    static final int OFFER_BEAT = 40;

    /** What either control says when it is not the moment for it. Returns true when the control has been dealt with. */
    private static boolean notYet(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        CompoundTag s = d.story;
        if (s.getInt(HOLD) == CanopyHold.DONE) {
            // Somebody who won it and was gone before she spoke: the console still has her.
            if (StoryEvents.data(p).getBoolean(SEALED_TAG) && !Story.has(p, "marian_contact") && level.getGameTime() > s.getLong("BarUntil") + 400) {
                Story.award(p, "mission_link");
                com.tmac2k.allclear.story.OwnVoice.answered(p, d.origin.offset(CanopyStation.CONSOLE), "canopy_marian_go");
                return true;
            }
            Thoughts.think(p, s.getInt(OFFER) == ACCEPTED ? "canopy_console_sent" : "canopy_console_dead");
            return true;
        }
        if (s.getInt(OFFER) == ACCEPTED) {
            bar(p, "message.allclear.canopy.sending", Math.max(1, s.getInt(WAIT) / 20));
            return true;
        }
        // With no relay of anybody's on the air there is no reply to keep the channel open for.
        if (s.getInt(HOLD) == CanopyHold.IDLE && s.getInt(ROUTE) != 0 && aboard(level, d).stream().noneMatch(q -> Story.has(q, "relay_online"))) {
            Thoughts.think(p, "canopy_no_relay");
            bar(p, "message.allclear.canopy.no_relay");
            return true;
        }
        if (s.getInt(HOLD) == CanopyHold.IDLE && s.getInt(ROUTE) == 0) {
            Thoughts.say(p, "canopy_console_locked", Thoughts.STEWARD);
            Thoughts.think(p, "canopy_console_locked_self");
            bar(p, "message.allclear.canopy.console_locked");
            return true;
        }
        if (s.getInt(HOLD) == CanopyHold.IDLE && s.getInt(OFFER) == 0) {
            offer(level, d, p);
            return true;
        }
        return false;
    }

    /** STEWARD makes its offer, to everyone in the hub. Every member of staff in the core stops and turns to listen. */
    private static void offer(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        CompoundTag s = d.story;
        s.putInt(OFFER, OFFERED);
        s.putLong("OfferAt", level.getGameTime());
        d.setDirty();
        List<ServerPlayer> hub = new ArrayList<>(CanopyHold.inHub(level, d));
        if (!hub.contains(p)) hub.add(p);
        for (ServerPlayer q : hub) {
            for (int k = 1; k <= 5; k++) Thoughts.speak(q, "canopy_offer_" + k, Thoughts.STEWARD);
            q.sendSystemMessage(Component.translatable("message.allclear.canopy.offer").withStyle(ChatFormatting.AQUA));
        }
        for (FacsimileEntity f : CanopyHold.hubStaff(level, d))
            if (CanopyHold.inCore(d, f)) {
                f.getNavigation().stop();
                f.getLookControl().setLookAt(p, 30F, 30F);
            }
        level.playSound(null, d.origin.offset(CanopyStation.CONSOLE), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5F, 1.2F);
    }

    /** The carrier lever: take it down. In a hold it is the tram brake's repeater. */
    public static void console(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        CompoundTag s = d.story;
        int hold = s.getInt(HOLD);
        if (hold == CanopyHold.ACTIVE) {
            CanopyHold.brake(level, d, p, CanopyHold.BRAKE_TICKS);
            return;
        }
        if (hold == CanopyHold.RECHARGING) {
            long left = s.getLong("Recharge") - level.getGameTime();
            if (left > 0) bar(p, "message.allclear.canopy.recharging", (left + 19) / 20);
            else CanopyHold.start(level, d, p);
            return;
        }
        if (notYet(level, d, p)) return;
        if (level.getGameTime() - s.getLong("OfferAt") < OFFER_BEAT) return;
        answer(p, false);
    }

    /** The button: leave it on. */
    public static void send(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        int hold = d.story.getInt(HOLD);
        if (hold == CanopyHold.ACTIVE || hold == CanopyHold.RECHARGING) {
            bar(p, "message.allclear.canopy.send_late");
            return;
        }
        if (notYet(level, d, p)) return;
        if (level.getGameTime() - d.story.getLong("OfferAt") < OFFER_BEAT) return;
        answer(p, true);
    }

    /** The answer to the offer, given in the Switching Core: leave it on, or take it down. */
    public static boolean answer(ServerPlayer p, boolean accept) {
        ServerLevel level = p.server.overworld();
        Canopy.Data d = Canopy.Data.get(p.server);
        CompoundTag s = d.story;
        if (d.origin == null || s.getInt(OFFER) != OFFERED || s.getInt(HOLD) != CanopyHold.IDLE) return false;
        if (p.level() != level || !CanopyHold.inCore(d, p)) {
            bar(p, "message.allclear.canopy.answer_far");
            return false;
        }
        for (ServerPlayer q : aboard(level, d)) CanopyHold.took(d, q);
        eventAll(level, d, "canopy_offer");                                       // it is answered now, not when it is made
        if (accept) {
            s.putInt(OFFER, ACCEPTED);
            s.putInt(WAIT, WAIT_TICKS);
            // The price: the other five stay filed. STEWARD takes the copies back off every case and leaves each their own letter.
            d.bits = d.bits & ~CanopyStation.TAKEN | 1L << (CanopyStation.SPOOL_BIT + 5);
            d.setDirty();
            eventAll(level, d, "canopy_offer_accept");
            for (ServerPlayer q : aboard(level, d)) {
                setCase(q, 1 << 5);
                if (!hasCase(q)) {                                                   // whoever never went to the Archive is handed theirs
                    ItemStack fresh = CanopyItems.caseOf(1 << 5, first(q), true);
                    if (!q.getInventory().add(fresh)) q.drop(fresh, false);
                }
                Thoughts.drop(q, "canopy_offer_");
                Thoughts.speak(q, "canopy_accept_1", Thoughts.STEWARD);
                bar(q, "message.allclear.canopy.sending", WAIT_TICKS / 20);
            }
            level.playSound(null, d.origin.offset(SEND), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 1.4F);
            Canopy.refresh(level);
        } else {
            s.putInt(OFFER, REFUSED);
            d.setDirty();
            eventAll(level, d, "canopy_offer_refuse");
            for (ServerPlayer q : aboard(level, d)) Thoughts.drop(q, "canopy_offer_");
            BlockPos at = d.origin.offset(CanopyStation.CONSOLE);
            BlockState lever = level.getBlockState(at);
            if (lever.hasProperty(LeverBlock.POWERED)) level.setBlock(at, lever.setValue(LeverBlock.POWERED, true), 3);
            CanopyHold.start(level, d, p);
        }
        return true;
    }

    // ---------------------------------------------------------------- the archive

    /** How many spools a case holds: three. It stays three. */
    static int caseHolds(ServerPlayer p, Canopy.Data d) {
        return CanopyItems.HOLDS;
    }

    private static void setCase(ServerPlayer p, int mask) {
        StoryEvents.data(p).putInt(SPOOLS_TAG, mask);
        for (int k = 0; k < p.getInventory().getContainerSize(); k++) {
            ItemStack stack = p.getInventory().getItem(k);
            if (stack.is(CanopyItems.SPOOL_CASE.get())) CanopyItems.set(stack, mask, first(p), accepted(p.server));
        }
    }

    /** What this player told Marian the first time, for the spool that has it. */
    private static String first(ServerPlayer p) {
        return StoryEvents.data(p).getString(com.tmac2k.allclear.story.Welcome.FIRST_KEY);
    }

    /** Whether the world took STEWARD's offer: it keeps its word from then on. */
    public static boolean accepted(MinecraftServer server) {
        return Canopy.Data.get(server).story.getInt(OFFER) == ACCEPTED;
    }

    private static boolean hasCase(ServerPlayer p) {
        for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(CanopyItems.SPOOL_CASE.get())) return true;
        return false;
    }

    /** A spool on its stand: use it to read it; sneak and use it to lift it into the case, or to put it back on its empty stand. */
    static void spool(ServerLevel level, Canopy.Data d, ServerPlayer p, int i, boolean load) {
        CompoundTag data = StoryEvents.data(p);
        steward(p, "canopy_archive_1");
        if (!hasCase(p)) {
            ItemStack fresh = CanopyItems.caseOf(data.getInt(SPOOLS_TAG), first(p), accepted(p.server));
            if (!p.getInventory().add(fresh)) p.drop(fresh, false);
            p.sendSystemMessage(Component.translatable("message.allclear.canopy.case_given").withStyle(ChatFormatting.GRAY));
        }
        if (load) {
            toggle(level, d, p, i);
            return;
        }
        // The racks copy what is asked for: a stand somebody else has emptied still has its letter for the next.
        boolean mine = (data.getInt(SPOOLS_TAG) >> i & 1) != 0;
        level.playSound(null, d.origin.offset(CanopyStation.SPOOLS[i]), SoundEvents.UI_LOOM_SELECT_PATTERN, SoundSource.BLOCKS, 1F, 0.8F);
        read(p, i);
        if (data.getBoolean(SEALED_TAG) || accepted(p.server)) bar(p, "message.allclear.canopy.case_sealed");
        else bar(p, mine ? "message.allclear.canopy.spool_unload" : "message.allclear.canopy.spool_load", Integer.bitCount(data.getInt(SPOOLS_TAG)), CanopyItems.HOLDS);
    }

    /** Opens a spool's letter as a book: a page for the label, then the letter. Nothing is put in the player's hands. */
    static void read(ServerPlayer p, int i) {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(Component.translatable("spool.allclear.label", Component.translatable("spool.allclear." + (i + 1) + ".title"),
                CanopyItems.filed(i, accepted(p.server)))));
        for (Component page : CanopyItems.letter(i, first(p))) pages.add(Filterable.passThrough(page));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Spool " + (i + 1)), "STEWARD", 0, pages, true));
        int slot = p.getInventory().selected;
        // The book screen reads the hand: the hand is shown the book for one packet, and then what it really holds.
        p.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, slot, book));
        p.connection.send(new ClientboundOpenBookPacket(InteractionHand.MAIN_HAND));
        p.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, slot, p.getInventory().getItem(slot).copy()));
    }

    /** Lifts a spool off its stand into the player's case, or puts it back. */
    public static boolean toggle(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        if (i < 0 || i >= CanopyItems.SPOOLS || d.origin == null) return false;
        if (p.level().dimension() != Level.OVERWORLD || p.distanceToSqr(d.origin.getX() + 0.5, d.origin.getY() + 18, d.origin.getZ() + 0.5) > 16 * 16) {
            bar(p, "message.allclear.canopy.spool_far");
            return false;
        }
        CompoundTag data = StoryEvents.data(p);
        if (data.getBoolean(SEALED_TAG) || d.story.getInt(OFFER) == ACCEPTED) {
            bar(p, "message.allclear.canopy.case_sealed");
            steward(p, "canopy_archive_sealed");
            return false;
        }
        int mask = data.getInt(SPOOLS_TAG);
        long bit = 1L << (CanopyStation.SPOOL_BIT + i);
        boolean in = (mask >> i & 1) != 0;
        if (!in && Integer.bitCount(mask) >= CanopyItems.HOLDS) {
            bar(p, "message.allclear.canopy.case_full", CanopyItems.HOLDS);
            steward(p, "canopy_archive_full");
            return false;
        }
        mask ^= 1 << i;
        d.bits = in ? d.bits & ~bit : d.bits | bit;
        d.setDirty();
        boolean found = hasCase(p);
        setCase(p, mask);
        if (!found) {
            ItemStack fresh = CanopyItems.caseOf(mask, first(p), accepted(p.server));
            if (!p.getInventory().add(fresh)) p.drop(fresh, false);
        }
        level.playSound(null, p.blockPosition(), in ? SoundEvents.ITEM_FRAME_REMOVE_ITEM : SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.PLAYERS, 1F, 1.2F);
        bar(p, in ? "message.allclear.canopy.spool_out" : "message.allclear.canopy.spool_in", Component.translatable("spool.allclear." + (i + 1) + ".title"), Integer.bitCount(mask), CanopyItems.HOLDS);
        if (Integer.bitCount(mask) >= CanopyItems.HOLDS && Story.award(p, "canopy_archive")) {
            AllClearState.get(p.server).firstTime("canopy_archive");
            steward(p, "canopy_archive_done");
            Thoughts.think(p, "canopy_archive_self");
        }
        Canopy.refresh(level);
        return true;
    }

    // ---------------------------------------------------------------- afterwards

    /** The counter-move: STEWARD relights one pylon. Returns its core (in the world), or null to fall back to a mast on the ground. */
    @Nullable
    public static BlockPos relightForJam(ServerPlayer p) {
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null || !Story.has(p, "canopy_aboard")) return null;
        ServerLevel level = p.server.overworld();
        // One pylon at a time: a second player jammed while one is lit is sent to the same one.
        int pylon = CanopyStation.relit(d.bits);
        if (pylon < 0) {
            pylon = 1 + p.getRandom().nextInt(7);                                    // never the amber sector's own
            Canopy.relight(level, pylon);
        }
        BlockPos core = CanopyStation.core(pylon);
        Canopy.drawNear(level, core, 0);
        Canopy.refresh(level);
        Thoughts.say(p, accepted(p.server) ? "canopy_jam_accept" : "canopy_jam", Thoughts.STEWARD);
        Scenes.afterThoughts(p, 40, () -> Thoughts.think(p, accepted(p.server) ? "canopy_jam_self_accept" : "canopy_jam_self"));
        p.sendSystemMessage(Component.translatable("message.allclear.canopy.relit", pylon + 1).withStyle(ChatFormatting.GOLD));
        return d.origin.offset(core);
    }

    /** The jam is over some other way (it ran out, its mast fell): the pylon STEWARD relit for it goes dark again. */
    public static void jamOver(MinecraftServer server) {
        Canopy.Data d = Canopy.Data.get(server);
        int pylon = CanopyStation.relit(d.bits);
        if (d.origin == null || pylon < 0) return;
        ServerLevel level = server.overworld();
        if (!accepted(server)) d.bits &= ~(1L << (CanopyStation.PYLON_BIT + pylon));
        Canopy.relight(level, -1);
        Canopy.refresh(level);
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
        reclose(level, d);
        hum(level, d, tick);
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

    /**
     * Nobody who is in the hold dies of it: whoever falls is carried back to the lockers, and it costs a minute.
     * Somebody passing by, or an operator's /kill, is nobody's business but their own.
     */
    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension() != Level.OVERWORLD) return;
        if (event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null || d.story.getInt(HOLD) != CanopyHold.ACTIVE || !near(d, p, 200) || !CanopyHold.participant(d, p)) return;
        event.setCanceled(true);
        CanopyHold.back(p.serverLevel(), d, p, CanopyHold.MINUTE);
    }

    // ---------------------------------------------------------------- dev

    /** Dev and shots: jump the story to a step. */
    static boolean dev(ServerPlayer p, String step) {
        ServerLevel level = p.server.overworld();
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null) return false;
        CompoundTag s = d.story;
        switch (step) {
            case "power" -> { for (int i = 0; i < 6; i++) breaker(level, d, p, i / 2); }
            case "timing" -> {
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(RelayParts.CRYSTAL.get()));
                for (int i : new int[]{0, 0, 2, 2, 2, 2}) nudge(level, d, p, i);
            }
            case "offer" -> {
                Story.award(p, "relay_online");                                   // the console waits for a relay of somebody's
                notYet(level, d, p);
            }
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
            case "lift" -> CanopyHold.arrive(level, d, 0, 2, 1);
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
            }
            case "spools" -> { for (int i = 0; i < 3; i++) toggle(level, d, p, i); }
            case "reset" -> {
                reset();
                for (FacsimileEntity f : CanopyHold.squad(level, d)) f.discard();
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
