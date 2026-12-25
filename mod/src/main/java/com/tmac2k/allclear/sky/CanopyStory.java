package com.tmac2k.allclear.sky;

import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.CanopySpools;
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
 * and the lever in the Switching Core. Pull it and STEWARD sends its people ({@link CanopyHold}); beat them and the
 * carrier is down, with a real person on the channel. The button beside the lever is the other way: STEWARD's offer.
 *
 * <p>One station, one story: the answer and the hold are the world's, kept in {@link Canopy.Data#story};
 * the events are each player's. Anyone who boards later is caught up with what the world has already done, and
 * nobody is ever left without an event the chapter needs: not a late arrival, not somebody who walked
 * away, not an old save.
 */
public final class CanopyStory {
    private CanopyStory() {}

    /** Every event of the chapter, in order. Each is a story advancement and a world key of the same name. */
    public static final String[] EVENTS = {"canopy_aboard", "canopy_staff", "canopy_archive", "canopy_route", "canopy_route_power",
            "canopy_route_timing", "canopy_offer", "canopy_offer_accept", "canopy_offer_refuse", "carrier_cut"};
    static final String[] STEPS = {"offer", "accept", "refuse", "win", "lift", "clear", "reset"};

    public static final String ROUTE = "Route", OFFER = "Offer", HOLD = "Hold";
    /** How the carrier was loosened, in worlds from when that was a step of its own. */
    public static final int POWER = 1, TIMING = 2;
    public static final int OFFERED = 1, ACCEPTED = 2, REFUSED = 3;
    /** Per-player: which letters they have read, and what has been said to them once. */
    public static final String SPOOLS_TAG = "CanopySpools", ABOARD_TAG = "CanopyAboard", TABLE_TAG = "CanopyTable", CAUGHT_TAG = "CanopyCaughtTo",
            UPSTAIRS_TAG = "CanopyUpstairs", SEALED_TAG = "CanopySealed", GREETED_TAG = "CanopyGreeted", PAST_TAG = "CanopyPast";
    /** How far the world's story has gone, as a late arrival is told it: 3 answered, 4 over. */
    static final int ANSWERED = 3, OVER = 4;

    private static final Map<UUID, Long> CLICKED = new HashMap<>();

    static void init(IEventBus bus) {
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

    /** The carrier came down (if it has) without anybody having touched it. */
    private static boolean nobodyDid(Canopy.Data d) {
        return d.story.getInt("Serial") == 0 && d.story.getInt(OFFER) != ACCEPTED;
    }

    /** How far the world's story has gone. */
    static int stage(Canopy.Data d) {
        CompoundTag s = d.story;
        if (s.getInt(HOLD) == CanopyHold.DONE) return OVER;
        return s.getInt(OFFER) >= ACCEPTED ? ANSWERED : 0;
    }

    private static boolean pair(ServerPlayer p, boolean known, boolean first, String a, String b) {
        if (known) return Story.award(p, first ? a : b);
        // The world never recorded which: both, so that neither branch of the quest book is left open.
        if (Story.has(p, a) || Story.has(p, b)) return false;
        return Story.award(p, a) | Story.award(p, b);
    }

    /**
     * Gives one player every event the world's story has already earned: somebody who came aboard after the lever was
     * pulled, or after it was all over; somebody who took part and was elsewhere when it ended. With {@code tell}, a
     * caption says what happened here.
     */
    static void catchUp(ServerPlayer p, Canopy.Data d, boolean tell) {
        int stage = stage(d);
        CompoundTag data = StoryEvents.data(p);
        if (stage < ANSWERED || data.getInt(CAUGHT_TAG) >= stage) return;
        data.putInt(CAUGHT_TAG, stage);
        int offer = d.story.getInt(OFFER);
        boolean fresh = Story.award(p, "canopy_route") | Story.award(p, "canopy_offer")
                | pair(p, offer >= ACCEPTED, offer == ACCEPTED, "canopy_offer_accept", "canopy_offer_refuse");
        if (stage >= OVER) fresh |= Story.award(p, "carrier_cut");
        if (fresh && tell) p.sendSystemMessage(Component.translatable("message.allclear.canopy.caught." + stage + (offer == ACCEPTED ? ".accept" : "")).withStyle(ChatFormatting.AQUA));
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

    /** The channel is clear and they are aboard, or have no relay of their own: the lever here is where the first report goes out. */
    public static boolean reportsHere(ServerPlayer p) {
        return Canopy.Data.get(p.server).story.getInt(HOLD) == CanopyHold.DONE
                && (Canopy.aboard(p) || com.tmac2k.allclear.story.Guidance.recall(p, com.tmac2k.allclear.story.Guidance.RELAY_KEY) == null);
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

    /** On the landing deck, on foot or still in the skiff: all that is left of the climb is the walk to the airlock. */
    public static boolean onDeck(ServerPlayer p) {
        BlockPos o = Canopy.origin(p.server);
        if (o == null || p.level().dimension() != Level.OVERWORLD) return false;
        BlockPos at = p.blockPosition().subtract(o);
        return at.getX() > CanopyStation.LOCK_OUTER_X && at.getX() <= CanopyStation.DECK_U1 && Math.abs(at.getZ()) <= CanopyStation.DECK_V
                && at.getY() >= CanopyStation.DECK_Y && at.getY() <= CanopyStation.DECK_Y + 4;
    }

    /** The airlock at the inner end of the landing deck: just outside its door, which opens for whoever walks up. */
    @Nullable
    public static GlobalPos door(ServerPlayer p) {
        BlockPos o = Canopy.origin(p.server);
        return o == null ? null : GlobalPos.of(Level.OVERWORLD, o.offset(CanopyStation.LOCK_OUTER_X + 1, CanopyStation.LOCK_Y0, 0));
    }

    /** Where each step of the chapter aboard is: the marker goes to the thing itself, not to the middle of the station. */
    @Nullable
    public static GlobalPos step(ServerPlayer p, String step) {

        Canopy.Data d = Canopy.Data.get(p.server);
        BlockPos o = d.origin;
        if (o == null || !Story.has(p, "canopy_found") && !Canopy.aboard(p)) return null;
        if (!Story.has(p, "canopy_aboard") && !Canopy.aboard(p)) return GlobalPos.of(Level.OVERWORLD, o.offset(40, 9, 0));
        if (step.equals("fight")) {
            FacsimileEntity near = null;                                         // whoever is left, nearest first
            for (FacsimileEntity f : CanopyHold.squad(p.server.overworld(), d)) if (near == null || f.distanceToSqr(p) < near.distanceToSqr(p)) near = f;
            if (near != null) return GlobalPos.of(Level.OVERWORLD, near.blockPosition());
        }
        return GlobalPos.of(Level.OVERWORLD, o.offset(CanopyStation.CONSOLE));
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
        if (s.getInt(ROUTE) != 0 || s.getInt(OFFER) != 0 || s.getInt(HOLD) != CanopyHold.IDLE || state.has("canopy_aboard")) return;
        s.putInt(HOLD, CanopyHold.DONE);
        s.putInt(OFFER, REFUSED);
        // An ending has already lit or darkened the hull its own way: only the carrier goes.
        if (d.ending.isEmpty()) d.bits = CanopyStation.afterCarrier(d.bits & ~(CanopyStation.PYLONS | CanopyStation.EXTERIOR | CanopyStation.SPLICED) | CanopyStation.AMBER);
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
            steward(p, data.getBoolean(PAST_TAG) && nobodyDid(d) && d.story.getInt(HOLD) == CanopyHold.DONE ? "canopy_aboard_past"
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
        if (!AllClearState.get(p.server).has("carrier_cut") || nobodyDid(Canopy.Data.get(p.server))) return null;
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
        if (l.equals(CanopyStation.BRAKE)) return BRAKE_FIXTURE;
        for (int i = 0; i < 3; i++) if (l.equals(CanopyStation.CLOCKS[i])) return 96 + i;
        // A spool, or its stand.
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
        use(level, d, p, fixture);
    }

    /** One use of a fixture (also how the tests press things). Only the lever and the button do anything to the story. */
    public static void use(ServerLevel level, Canopy.Data d, ServerPlayer p, int fixture) {
        int i = fixture & 15;
        switch (fixture >> 4) {
            case 1 -> {
                if (i == 0) console(level, d, p);
                else send(level, d, p);
            }
            case 2, 4, 6 -> bar(p, d.story.getInt(HOLD) == CanopyHold.DONE ? "message.allclear.canopy.fitting_done" : "message.allclear.canopy.fitting");
            case 3 -> bar(p, "message.allclear.canopy.wheel_shut");
            case 5 -> bar(p, "message.allclear.canopy.brake_idle");
            case 7 -> spool(level, d, p, i);
            case 8 -> tram(level, d, p, i, 0);
            case 9 -> tram(level, d, p, i / 3, 1 + i % 3);
            default -> { }
        }
    }

    private static void tram(ServerLevel level, Canopy.Data d, ServerPlayer p, int q, int kind) {
        if ((d.bits & CanopyStation.HUB_POWER) == 0) bar(p, "message.allclear.canopy.tram_dark");
        else if (CanopyTram.ride(level, d.origin, p, q, kind)) bar(p, "message.allclear.canopy.tram_" + kind);
    }

    // ---------------------------------------------------------------- the offer

    /** How long after the offer begins before the button takes it: nobody answers a question by double-clicking. */
    static final int OFFER_BEAT = 40;

    /** Whether anybody aboard, this player among them, has a relay of their own on the air. */
    public static boolean relayAboard(ServerPlayer p) {
        return Story.has(p, "relay_online") || aboard(p.server.overworld(), Canopy.Data.get(p.server)).stream().anyMatch(q -> Story.has(q, "relay_online"));
    }

    /** What either control says when there is nothing left for it to do, or not yet. Returns true when the control has been dealt with. */
    private static boolean notYet(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        CompoundTag s = d.story;
        if (s.getInt(HOLD) == CanopyHold.DONE) {
            // Somebody who won it and was gone before she spoke: the console still has her.
            if (StoryEvents.data(p).getBoolean(SEALED_TAG) && !Story.has(p, "marian_contact") && level.getGameTime() > s.getLong("BarUntil") + 400) {
                Story.award(p, "mission_link");
                com.tmac2k.allclear.story.OwnVoice.answered(p, d.origin.offset(CanopyStation.CONSOLE), "canopy_marian_go");
                return true;
            }
            // With the channel clear this is the nearest relay there is: the first report can go out from here, whenever they like.
            if (com.tmac2k.allclear.story.Bribes.open(p) || Story.has(p, "marian_contact") && !Story.has(p, "report_sent") && com.tmac2k.allclear.story.OwnVoice.reportDue(p)) {
                com.tmac2k.allclear.story.OwnVoice.offerReport(p, d.origin.offset(CanopyStation.CONSOLE));
                return true;
            }
            Thoughts.think(p, s.getInt(OFFER) == ACCEPTED ? "canopy_console_sent" : "canopy_console_dead");
            return true;
        }
        if (s.getInt(HOLD) == CanopyHold.ACTIVE) {
            bar(p, "message.allclear.canopy.hold_hint");
            return true;
        }
        if (s.getInt(OFFER) == ACCEPTED) return true;
        // With no relay of anybody's on the air there is no reply to clear the channel for.
        if (!relayAboard(p)) {
            Thoughts.think(p, "canopy_no_relay");
            bar(p, "message.allclear.canopy.no_relay");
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
            for (int k = 1; k <= 3; k++) Thoughts.speak(q, "canopy_offer_" + k, Thoughts.STEWARD);
            q.sendSystemMessage(Component.translatable("message.allclear.canopy.offer").withStyle(ChatFormatting.AQUA));
        }
        for (FacsimileEntity f : CanopyHold.hubStaff(level, d))
            if (CanopyHold.inCore(d, f)) {
                f.getNavigation().stop();
                f.getLookControl().setLookAt(p, 30F, 30F);
            }
        level.playSound(null, d.origin.offset(CanopyStation.CONSOLE), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5F, 1.2F);
    }

    /** The carrier lever: pull it, and STEWARD's people come. Nothing has to be done first. */
    public static void console(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        if (!notYet(level, d, p)) answer(p, false);
    }

    /** The button beside it: the other way, without a fight. The first press is STEWARD's offer; the next takes it. */
    public static void send(ServerLevel level, Canopy.Data d, ServerPlayer p) {
        if (notYet(level, d, p)) return;
        if (d.story.getInt(OFFER) != OFFERED) offer(level, d, p);
        else if (level.getGameTime() - d.story.getLong("OfferAt") >= OFFER_BEAT) answer(p, true);
    }

    /** The answer, given in the Switching Core: take the carrier down, or (once STEWARD has offered) leave it on. */
    public static boolean answer(ServerPlayer p, boolean accept) {
        ServerLevel level = p.server.overworld();
        Canopy.Data d = Canopy.Data.get(p.server);
        CompoundTag s = d.story;
        if (d.origin == null || s.getInt(OFFER) > OFFERED || accept && s.getInt(OFFER) != OFFERED || s.getInt(HOLD) != CanopyHold.IDLE) return false;
        if (p.level() != level || !CanopyHold.inCore(d, p)) {
            bar(p, "message.allclear.canopy.answer_far");
            return false;
        }
        for (ServerPlayer q : aboard(level, d)) {
            CanopyHold.took(d, q);
            Thoughts.drop(q, "canopy_offer_");
        }
        s.putInt(OFFER, accept ? ACCEPTED : REFUSED);
        d.setDirty();
        eventAll(level, d, "canopy_route");
        eventAll(level, d, "canopy_offer");
        eventAll(level, d, accept ? "canopy_offer_accept" : "canopy_offer_refuse");
        if (accept) {
            level.playSound(null, d.origin.offset(SEND), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 1.4F);
            CanopyHold.finish(level, d, true);
            return true;
        }
        BlockPos at = d.origin.offset(CanopyStation.CONSOLE);
        BlockState lever = level.getBlockState(at);
        if (lever.hasProperty(LeverBlock.POWERED)) level.setBlock(at, lever.setValue(LeverBlock.POWERED, true), 3);
        CanopyHold.start(level, d, p);
        return true;
    }

    // ---------------------------------------------------------------- the archive

    /** What this player told Marian the first time, for the spool that has it. */
    private static String first(ServerPlayer p) {
        return StoryEvents.data(p).getString(com.tmac2k.allclear.story.Welcome.FIRST_KEY);
    }

    /** Whether the world took STEWARD's offer: it keeps its word from then on. */
    public static boolean accepted(MinecraftServer server) {
        return Canopy.Data.get(server).story.getInt(OFFER) == ACCEPTED;
    }

    /** A spool on its stand: use it to read it. Nothing is taken from the Archive. */
    static void spool(ServerLevel level, Canopy.Data d, ServerPlayer p, int i) {
        CompoundTag data = StoryEvents.data(p);
        steward(p, "canopy_archive_1");
        data.putInt(SPOOLS_TAG, data.getInt(SPOOLS_TAG) | 1 << i);
        level.playSound(null, d.origin.offset(CanopyStation.SPOOLS[i]), SoundEvents.UI_LOOM_SELECT_PATTERN, SoundSource.BLOCKS, 1F, 0.8F);
        read(p, i);
        event(p, "canopy_archive");
    }

    /** Whether this player has read a letter in the Archive (0 to 7). */
    public static boolean hasRead(ServerPlayer p, int spool) {
        return (StoryEvents.data(p).getInt(SPOOLS_TAG) >> spool & 1) != 0;
    }

    /** Opens a spool's letter as a book: a page for the label, then the letter. Nothing is put in the player's hands. */
    static void read(ServerPlayer p, int i) {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(Component.translatable("spool.allclear.label", Component.translatable("spool.allclear." + (i + 1) + ".title"),
                CanopySpools.filed(i, accepted(p.server)))));
        for (Component page : CanopySpools.letter(i, first(p))) pages.add(Filterable.passThrough(page));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Spool " + (i + 1)), "STEWARD", 0, pages, true));
        int slot = p.getInventory().selected;
        // The book screen reads the hand: the hand is shown the book for one packet, and then what it really holds.
        p.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, slot, book));
        p.connection.send(new ClientboundOpenBookPacket(InteractionHand.MAIN_HAND));
        p.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, slot, p.getInventory().getItem(slot).copy()));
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

    public static boolean noneRelit(MinecraftServer server) {
        return CanopyStation.relit(Canopy.Data.get(server).bits) < 0;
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

    /** Every quarter second: the hold if there is one. */
    static void tick(ServerLevel level, Canopy.Data d, long tick) {
        CompoundTag s = d.story;
        // A world saved while STEWARD was still sending, from when that took two minutes: it is sent.
        if (s.getInt(OFFER) == ACCEPTED && s.getInt(HOLD) == CanopyHold.IDLE) CanopyHold.finish(level, d, true);
        CanopyHold.tick(level, d);
        if (tick % 100 == 0) CanopyTram.sweep(level, d.origin);
    }

    /**
     * Nobody who is in the hold dies of it: whoever falls is carried back to the lockers, and loses nothing.
     * Somebody passing by, or an operator's /kill, is nobody's business but their own.
     */
    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.level().dimension() != Level.OVERWORLD) return;
        if (event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null || d.story.getInt(HOLD) != CanopyHold.ACTIVE || !near(d, p, 200) || !CanopyHold.participant(d, p)) return;
        event.setCanceled(true);
        CanopyHold.back(p.serverLevel(), d, p);
    }

    // ---------------------------------------------------------------- dev

    /** Dev and shots: jump the story to a step. */
    static boolean dev(ServerPlayer p, String step) {
        ServerLevel level = p.server.overworld();
        Canopy.Data d = Canopy.Data.get(p.server);
        if (d.origin == null) return false;
        switch (step) {
            case "offer" -> {
                Story.award(p, "relay_online");                                   // the console waits for a relay of somebody's
                send(level, d, p);
            }
            case "accept" -> { return answer(p, true); }
            case "refuse" -> { return answer(p, false); }
            case "win" -> CanopyHold.finish(level, d, false);
            case "lift" -> CanopyHold.arrive(level, d, 0, 3);
            case "clear" -> { for (FacsimileEntity f : CanopyHold.squad(level, d)) f.discard(); }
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
