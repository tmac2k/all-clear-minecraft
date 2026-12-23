package com.tmac2k.allclear.port;

import com.tmac2k.allclear.entity.NoorEntity;
import com.tmac2k.allclear.registry.ModItems;
import com.tmac2k.allclear.story.Endings;
import com.tmac2k.allclear.story.OwnVoice;
import com.tmac2k.allclear.story.Scenes;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;

/**
 * Noor Halvorsen and the arrivals room.
 *
 * <ul>
 *   <li><b>The meeting</b>: the first use of the intercom (or of Noor). What she says depends on what the
 *       player has told Marian. A crew member who never raised Marian from Earth is in contact from here.</li>
 *   <li><b>The intercom is the relay with no delay</b>: reaching Mars gives one fresh report, and after
 *       that the usual one per chapter, answered at once and in person. STEWARD has no voice on Mars.</li>
 *   <li><b>One new line a visit</b>, from a pool keyed to what the player has done on Earth.</li>
 *   <li><b>Cleared</b>: after any ending but too-late, once the truth has been told, Noor comes through
 *       the door. From then on the player is shown the Noor on their side of the glass.</li>
 *   <li><b>Launched</b>: nobody. The intercom plays what she left.</li>
 *   <li>The Pilgrim's <b>manifest</b>, and the returnee <b>locker</b> out by the gantry.</li>
 * </ul>
 */
public final class PortTalk {
    private PortTalk() {}

    /** A visit is counted when the room is entered this long (in game ticks) after the last one began. */
    static final long VISIT_GAP = 24000L;
    /** How long a report offer at the intercom stays open. */
    static final int OFFER_TICKS = 2400;
    /** Game ticks between emergency draws at the locker: two days. */
    static final long EMERGENCY_GAP = 48000L;
    /** New lines Noor has for a player in one visit. */
    static final int LINES_PER_VISIT = 2;
    static final int FUEL_BUCKETS = 3;
    /** Game ticks between loaner rockets for one player: eight days. */
    static final long LOANER_GAP = 192000L;

    /** Noor's visit lines: {id, the story event that unlocks it, or "" for always}. One new one each visit, in this order. */
    static final String[][] VISIT_LINES = {
            {"noor_visit_first", ""},
            {"noor_letter_2", "ana_letter"},   // C8: she found Ana
            // After an ending she has five things to say about it (10.5), before anything else from Earth.
            {"noor_visit_ending_leave", "ending_leave"},
            {"noor_visit_ending_leave_2", "ending_leave"},
            {"noor_visit_ending_leave_3", "ending_leave"},
            {"noor_visit_ending_leave_4", "ending_leave"},
            {"noor_visit_ending_leave_5", "ending_leave"},
            {"noor_visit_ending_destroy", "ending_destroy"},
            {"noor_visit_ending_destroy_2", "ending_destroy"},
            {"noor_visit_ending_destroy_3", "ending_destroy"},
            {"noor_visit_ending_destroy_4", "ending_destroy"},
            {"noor_visit_ending_destroy_5", "ending_destroy"},
            {"noor_visit_ending_fight", "ending_fight"},
            {"noor_visit_ending_fight_2", "ending_fight"},
            {"noor_visit_ending_fight_3", "ending_fight"},
            {"noor_visit_ending_fight_4", "ending_fight"},
            {"noor_visit_ending_fight_5", "ending_fight"},
            {"noor_visit_ending_cure", "ending_cure"},
            {"noor_visit_ending_cure_2", "ending_cure"},
            {"noor_visit_ending_cure_3", "ending_cure"},
            {"noor_visit_ending_cure_4", "ending_cure"},
            {"noor_visit_ending_cure_5", "ending_cure"},
            {"noor_visit_ending_cure_ana", "ending_cure+ana_letter"},
            {"noor_visit_ending_amend", "ending_amend"},
            {"noor_visit_ending_amend_2", "ending_amend"},
            {"noor_visit_ending_amend_3", "ending_amend"},
            {"noor_visit_ending_amend_4", "ending_amend"},
            {"noor_visit_ending_amend_5", "ending_amend"},
            {"noor_visit_ending_amend_ana", "ending_amend+ana_letter"},
            {"noor_visit_ending_amend_flaw_1", "ending_amend+amend_flaw_1"},
            {"noor_visit_ending_amend_flaw_2", "ending_amend+amend_flaw_2"},
            {"noor_visit_ending_amend_flaw_3", "ending_amend+amend_flaw_3"},
            {"noor_visit_ending_amend_clean", "ending_amend+amend_clean"},
            {"noor_visit_night", "survived_night_one"},
            {"noor_visit_settlement", "settlement_reached"},
            {"noor_visit_reveal", "the_reveal"},
            {"noor_visit_bunker", "bunker_found"},
            {"noor_visit_trail", "trail_found"},
            {"noor_visit_crew", "crew_freed"},
            {"noor_visit_likeness", "likeness_met"},
            {"noor_visit_likeness_down", "likeness_down"},
            {"noor_visit_facility", "facility_entered"},
            {"noor_visit_forgotten", "forgotten_seen"},
            {"noor_visit_map", "map_room"},
            {"noor_visit_blanks", "blanks_seen"},
            {"noor_visit_choir", "choir_broken"},
            {"noor_visit_mourning", "saw_mourning"},
            {"noor_visit_custodian", "custodian_woke"},
            {"noor_visit_holds", "holds_5"},
            {"noor_visit_protocol", "protocol_read"},
            {"noor_visit_directive", "directive_read"},
            {"noor_visit_crew_all", "crew_all"},
            {"noor_visit_garden", "garden_planted"},
            {"noor_visit_ledger", "ledger_1"},
            {"noor_visit_quiet_1", ""},
            {"noor_visit_quiet_2", ""},
            {"noor_visit_quiet_3", ""},
    };
    /** Lines in which Noor speaks of what the settlements really are: only said to a player who has told her. */
    static final java.util.Set<String> TRUTH_LINES = java.util.Set.of("noor_visit_reveal", "noor_visit_likeness", "noor_visit_likeness_down",
            "noor_visit_blanks", "noor_visit_protocol", "noor_visit_directive", "noor_visit_facility", "noor_visit_map", "noor_visit_custodian", "noor_visit_mourning", "noor_visit_forgotten",
            // What the silence means: nobody on Mars knows until the player tells them.
            "noor_visit_ending_destroy_3", "noor_visit_ending_destroy_4");
    /** What she left on the intercom besides the first recording: one more each visit, for whoever comes home. */
    static final int MORE_RECORDINGS = 4;
    static final int IDLE_LINES = 4;

    static void register(IEventBus bus) {
        // Each player's own screen and window, sent as their client receives the arrivals room.
        bus.addListener(PortEpilogue::onChunkSent);
    }

    // ---------------------------------------------------------------- who is where

    /** Cleared to come home: an ending other than too-late, and the truth told. */
    public static boolean cleared(ServerPlayer p) {
        if (!Story.has(p, "report_warned") || Story.has(p, "ending_too_late")) return false;
        for (String e : Endings.ALL) if (Story.has(p, "ending_" + e)) return true;
        return false;
    }

    /** Which Noor this player is shown: behind the glass, or in the room once cleared. */
    public static boolean shows(ServerPlayer p, int side) {
        return side == (Story.has(p, "noor_home") ? NoorEntity.WING : NoorEntity.GLASS);
    }

    /** What the player has told Marian so far: "warned", "well", "held" or "silent". */
    public static String reported(ServerPlayer p) {
        if (Story.has(p, "report_warned")) return "warned";
        if (Story.has(p, "report_well")) return "well";
        if (Story.has(p, "report_sent")) return "held";
        return "silent";
    }

    static boolean inRoom(ServerPlayer p, PortData d) {
        if (!d.isHere(p.level())) return false;
        BlockPos l = Port.local(d, p.blockPosition());
        return PortSite.inRoom(l.getX(), l.getY(), l.getZ());
    }

    /** Once a second for each player in the port's dimension: arrivals, the room, visits, pay that was owed. */
    static void presence(ServerPlayer p, ServerLevel level, PortData d) {
        BlockPos l = Port.local(d, p.blockPosition());
        boolean grounded = p.onGround() || p.getVehicle() != null && p.getVehicle().onGround();
        boolean mars = level.dimension().location().equals(Port.MARS);
        CompoundTag pd = Port.data(p);
        if (grounded && mars) Story.award(p, "mars_reached");
        if (grounded && !PortSite.inColumn(l.getX(), l.getZ())) {
            pd.putDouble("GroundX", p.getX());
            pd.putDouble("GroundZ", p.getZ());
        }
        boolean atPort = PortSite.inApron(l.getX(), l.getZ()) && l.getY() >= -2 && l.getY() <= 40;
        if (atPort && grounded && Story.award(p, "port_arrived")) {
            Thoughts.think(p, PortState.state(level.getServer()) == PortSite.LAUNCHED ? "port_touchdown_dark" : "port_touchdown");
        }
        boolean room = PortSite.inRoom(l.getX(), l.getY(), l.getZ());
        boolean was = pd.getBoolean("InRoom");
        if (room == was) return;
        pd.putBoolean("InRoom", room);
        if (!room) return;
        long now = level.getGameTime();
        if (!pd.contains("VisitAt") || now - pd.getLong("VisitAt") >= VISIT_GAP) {
            pd.putLong("VisitAt", now);
            pd.putInt("Visits", pd.getInt("Visits") + 1);
        }
        if (Story.award(p, "port_inside")) Thoughts.think(p, PortState.state(level.getServer()) == PortSite.LAUNCHED ? "port_inside_dark" : "port_inside");
        com.tmac2k.allclear.story.FlightHome.onRoom(p, d);   // stage 16: the first time in after the flight home, the last scene
        PortLedger.payOwed(p, d);
    }

    /**
     * After the homecoming's title: Noor, in person. A first meeting if they never had one; then the door if they're
     * cleared, or the truth to tell if Marian never heard it. Nobody answers once the colony has launched.
     */
    public static void afterHomecoming(ServerPlayer p) {
        PortData d = PortData.get(p.server);
        if (!inRoom(p, d) || PortState.state(p.server) == PortSite.LAUNCHED) return;
        if (!Story.has(p, "noor_met")) meeting(p);
        Scenes.afterThoughts(p, 20, () -> {
            if (!inRoom(p, d)) return;
            if (cleared(p) && !Story.has(p, "noor_home")) home(p, d);
            else if (Story.has(p, "noor_met")) offer(p);
        });
    }

    // ---------------------------------------------------------------- the intercom, and Noor

    /** Using the intercom, or Noor herself. */
    public static void talk(ServerPlayer p) {
        PortData d = PortData.get(p.server);
        if (!inRoom(p, d)) {
            Port.tell(p, "intercom_dead");
            return;
        }
        if (!Thoughts.idle(p)) {   // she's still talking
            p.displayClientMessage(Component.translatable("message.allclear.port.intercom_busy").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.VOICE, 0.7F, 1.2F);
        if (PortState.state(p.server) == PortSite.LAUNCHED) {
            recording(p);
            return;
        }
        if (!Story.has(p, "noor_met")) {
            meeting(p);
            return;
        }
        if (cleared(p) && !Story.has(p, "noor_home")) {
            home(p, d);
            return;
        }
        CompoundTag pd = Port.data(p);
        if (pd.getInt("LineVisit") < pd.getInt("Visits")) {
            pd.putInt("LineVisit", pd.getInt("Visits"));
            pd.putInt("LineCount", 0);
        }
        String line = pd.getInt("LineCount") < LINES_PER_VISIT ? nextLine(p, pd) : null;
        if (line != null) {
            pd.putInt("LineCount", pd.getInt("LineCount") + 1);
            pd.putBoolean("Said_" + line, true);
            Thoughts.speak(p, line, Thoughts.MARIAN);
            if (line.equals("noor_letter_2")) Thoughts.speak(p, "noor_letter_ana", Thoughts.MARIAN);   // C8: the recording
            if (line.startsWith("noor_visit_ending_")) Story.award(p, "noor_heard_ending");
        } else {
            Thoughts.speak(p, "noor_idle_" + (1 + p.getRandom().nextInt(IDLE_LINES)), Thoughts.MARIAN);
        }
        Scenes.afterThoughts(p, 20, () -> offer(p));
    }

    /** The next visit line this player hasn't heard and has earned, or null. */
    public static String nextLine(ServerPlayer p, CompoundTag pd) {
        for (String[] l : VISIT_LINES)
            if (!pd.getBoolean("Said_" + l[0]) && needs(p, l[1]) && (!l[0].equals("noor_letter_2") || pd.getInt("Visits") > pd.getInt("LetterVisit")) && (!TRUTH_LINES.contains(l[0]) || Story.has(p, "report_warned"))) return l[0];
        return null;
    }

    /** A visit line's condition: empty, one story event, or several joined with "+". */
    static boolean needs(ServerPlayer p, String cond) {
        if (cond.isEmpty()) return true;
        for (String e : cond.split("[+]")) if (!Story.has(p, e)) return false;
        return true;
    }

    private static void meeting(ServerPlayer p) {
        String kind = reported(p);
        Thoughts.speak(p, "noor_meet_1", Thoughts.MARIAN);
        Thoughts.speak(p, "noor_meet_2_" + kind, Thoughts.MARIAN);
        Thoughts.speak(p, "noor_meet_3", Thoughts.MARIAN);
        Thoughts.speak(p, "noor_meet_4", Thoughts.MARIAN);
        Scenes.afterThoughts(p, 5, () -> transponder(p));   // once she has said it's there
        Thoughts.think(p, "noor_meet_self");
        Story.award(p, "noor_met");
        // A crew member who never built a relay on Earth reaches Marian here, in person.
        Story.award(p, "marian_contact");
        com.tmac2k.allclear.sky.CanopyStory.reachedMars(p);                      // slice E: there is nothing left to keep quiet
        if (Story.has(p, "report_warned")) AllClearState.get(p.server).firstTime(PortState.WARNED);
        OwnVoice.freshSlot(p);   // reaching Mars is worth one report, whatever the chapter
        Endings.lateArrivals(p);
        Scenes.afterThoughts(p, 20, () -> offer(p));
    }

    private static void recording(ServerPlayer p) {
        CompoundTag rd = Port.data(p);
        if (PortEpilogue.ending(p) != null) Story.award(p, "noor_heard_ending");
        // She left more than one: after the first, each new visit plays the next, until there are no more.
        int more = rd.getInt("MoreRecordings");
        if (rd.getBoolean("HeardRecording") && more < MORE_RECORDINGS && rd.getInt("RecordingVisit") < rd.getInt("Visits")) {
            rd.putInt("RecordingVisit", rd.getInt("Visits"));
            rd.putInt("MoreRecordings", more + 1);
            Thoughts.speak(p, "port_recording_more_" + (more + 1), Thoughts.MARIAN);
            return;
        }
        rd.putInt("RecordingVisit", rd.getInt("Visits"));
        Thoughts.speak(p, "port_recording_1", Thoughts.MARIAN);
        Thoughts.speak(p, "port_recording_2_" + reported(p), Thoughts.MARIAN);
        Thoughts.speak(p, "port_recording_3", Thoughts.MARIAN);
        CompoundTag pd = Port.data(p);
        if (Story.award(p, "noor_met")) Thoughts.think(p, "port_recording_self");
        else if (!pd.getBoolean("HeardRecording")) Thoughts.think(p, "port_recording_self_known");
        pd.putBoolean("HeardRecording", true);
        Scenes.afterThoughts(p, 5, () -> {
            if (!Port.data(p).getBoolean("Transponder") && !PortArrival.hasTransponder(p)) Port.tell(p, "locker_hint");
            transponder(p);
        });
    }

    /** The hatch by the glass hands a first-time arrival their transponder: nobody leaves without one unasked. */
    private static void transponder(ServerPlayer p) {
        CompoundTag pd = Port.data(p);
        if (pd.getBoolean("Transponder") || PortArrival.hasTransponder(p)) return;
        pd.putBoolean("Transponder", true);
        give(p, new ItemStack(ModItems.PORT_TRANSPONDER.get()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.0F);
        Port.tell(p, "transponder_given");
    }

    /** Cleared: she comes through the door. */
    private static void home(ServerPlayer p, PortData d) {
        Story.award(p, "noor_home");
        ServerLevel level = p.serverLevel();
        BlockPos door = Port.world(d, PortSite.SERVICE_DOOR);
        // She says to stand back, then the door goes and she is in the room.
        Scenes.after(p, 100, () -> {
            level.playSound(null, door, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.9F);
            PortState.refreshNoor(level, d);
        });
        Thoughts.speak(p, "noor_home_1", Thoughts.MARIAN);
        Thoughts.speak(p, "noor_home_2", Thoughts.MARIAN);
        Thoughts.think(p, "noor_home_self");
    }

    /** What the player can tell her now: the three reports while one is due, or the truth after an ending. */
    static void offer(ServerPlayer p) {
        PortData d = PortData.get(p.server);
        if (!inRoom(p, d) || PortState.state(p.server) == PortSite.LAUNCHED) return;
        if (Endings.ended(p)) {
            if (Story.has(p, "report_warned")) return;
            Port.tell(p, "truth_prompt");
            p.sendSystemMessage(button("truth", "/allclear_port truth", ChatFormatting.RED));
            Port.data(p).putLong("OfferAt", p.level().getGameTime());
            return;
        }
        CompoundTag pd = Port.data(p);
        boolean told = pd.getInt("ReadyVisit") == pd.getInt("Visits") && pd.contains("ReadyVisit");
        pd.putInt("ReadyVisit", pd.getInt("Visits"));
        if (!OwnVoice.reportDue(p)) {
            // Once a visit is enough to hear that there's nothing new to say.
            if (!told) {
                OwnVoice.readinessLine(p);
                Port.tell(p, "report_done");
            }
            return;
        }
        OwnVoice.readinessLine(p);
        Port.data(p).putLong("OfferAt", p.level().getGameTime());
        Port.tell(p, "report_prompt");
        p.sendSystemMessage(Component.empty()
                .append(button("warn", "/allclear_port report warn", ChatFormatting.RED)).append("   ")
                .append(button("hold", "/allclear_port report hold", ChatFormatting.YELLOW)).append("   ")
                .append(button("well", "/allclear_port report well", ChatFormatting.AQUA)));
    }

    private static Component button(String key, String command, ChatFormatting color) {
        return Component.translatable("message.allclear.port.choice." + key).withStyle(Style.EMPTY.withColor(color).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("message.allclear.port.hover." + key))));
    }

    private static boolean offerOpen(ServerPlayer p, PortData d) {
        CompoundTag pd = Port.data(p);
        return inRoom(p, d) && pd.contains("OfferAt") && p.level().getGameTime() - pd.getLong("OfferAt") <= OFFER_TICKS
                && PortState.state(p.server) != PortSite.LAUNCHED;
    }

    /** {@code /allclear_port report <choice>}: a report through the intercom. Noor answers at once. */
    public static boolean report(ServerPlayer p, String choice) {
        PortData d = PortData.get(p.server);
        if (!offerOpen(p, d)) {
            Port.tell(p, "at_intercom");
            return false;
        }
        if (!OwnVoice.report(p, choice, true)) return false;
        Port.data(p).remove("OfferAt");
        return true;
    }

    /** {@code /allclear_port truth}: after an ending, the truth can still be told. It changes no number; it opens the door. */
    public static boolean truth(ServerPlayer p) {
        PortData d = PortData.get(p.server);
        if (!offerOpen(p, d) || !Endings.ended(p) || Story.has(p, "report_warned")) {
            Port.tell(p, "at_intercom");
            return false;
        }
        Port.data(p).remove("OfferAt");
        Story.award(p, "report_sent");
        Story.award(p, "report_warned");
        AllClearState.get(p.server).firstTime(PortState.WARNED);
        Port.tell(p, Story.has(p, "forgotten_seen") ? "truth_sent_forgotten" : "truth_sent");
        Thoughts.speak(p, "noor_truth_1", Thoughts.MARIAN);
        Thoughts.speak(p, "noor_truth_2", Thoughts.MARIAN);
        if (cleared(p)) Scenes.afterThoughts(p, 40, () -> {
            if (inRoom(p, d) && !Story.has(p, "noor_home")) home(p, d);
        });
        return true;
    }

    // ---------------------------------------------------------------- the manifest

    /** The Pilgrim's six, as Marian has them: you, arrived; the five, by whether they've been found. */
    public static void manifest(ServerPlayer p) {
        AllClearState st = AllClearState.get(p.server);
        boolean launched = PortState.state(p.server) == PortSite.LAUNCHED;
        Port.tell(p, "manifest.title");
        p.sendSystemMessage(Component.translatable("message.allclear.port.manifest.you", p.getGameProfile().getName()).withStyle(ChatFormatting.WHITE));
        for (int n = 1; n <= 5; n++) {
            boolean found = st.has("crew_freed:" + n);
            boolean flown = st.has(com.tmac2k.allclear.story.FlightHome.FLOWN + n);   // stage 16: came home on the flight
            p.sendSystemMessage(Component.translatable("message.allclear.port.manifest.crew_" + n + (flown ? ".home" : found ? ".found" : ".missing"))
                    .withStyle(found || flown ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            // Once they're found, someone has written beside the name. Nobody is here to write after the launch.
            if (found && !launched) p.sendSystemMessage(Component.translatable("message.allclear.port.manifest.crew_" + n + ".note")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
        if (Story.award(p, "manifest_read")) Thoughts.think(p, "manifest_read");
    }

    // ---------------------------------------------------------------- the returnee locker

    /**
     * A7: the first use gives the returnee's allotment: fuel for one launch, a transponder if they carry none,
     * and a loaner rocket if they have no rocket at all. After that the emergency shelf opens every two days:
     * fuel topped up to one launch, and a rocket for someone who has none.
     */
    public static void locker(ServerPlayer p) {
        CompoundTag pd = Port.data(p);
        // The locker's days are days on the clock, so a night in the bunk counts. A clock set back counts as time passed.
        long now = p.server.overworld().getDayTime();
        if (pd.contains("EmergencyAt") && now < pd.getLong("EmergencyAt")) pd.putLong("EmergencyAt", now - EMERGENCY_GAP);
        if (pd.contains("LoanerAt") && now < pd.getLong("LoanerAt")) pd.putLong("LoanerAt", now - LOANER_GAP);
        Item fuel = item("ad_astra:fuel_bucket");
        boolean gave = false;
        if (!PortArrival.hasTransponder(p)) {
            give(p, new ItemStack(ModItems.PORT_TRANSPONDER.get()));
            pd.putBoolean("Transponder", true);
            Port.tell(p, "locker.transponder");
            gave = true;
        }
        if (!pd.getBoolean("Allotment")) {
            // The returnee's allotment: one launch of fuel, whatever they carry. It starts the emergency clock.
            pd.putBoolean("Allotment", true);
            pd.putLong("EmergencyAt", now);
            if (fuel != null) for (int i = 0; i < FUEL_BUCKETS; i++) give(p, new ItemStack(fuel));
            p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.0F);
            Port.tell(p, "locker.first");
            // Someone who arrives with no rocket at all doesn't wait two days for one.
            if (item("ad_astra:tier_1_rocket") != null && !hasRocket(p)) {
                pd.putLong("LoanerAt", now);
                give(p, new ItemStack(item("ad_astra:tier_1_rocket")));
                Port.tell(p, "locker.loaner");
            }
            return;
        }
        // Emergency: topped up to one launch of fuel, and a rocket for someone who has none, every two days.
        int have = fuel == null ? FUEL_BUCKETS : p.getInventory().countItem(fuel);
        // The loaner has a longer clock of its own: a rocket hidden in a chest is not worth eight days' wait.
        boolean stranded = item("ad_astra:tier_1_rocket") != null && !hasRocket(p)
                && (!pd.contains("LoanerAt") || now - pd.getLong("LoanerAt") >= LOANER_GAP);
        if (have < FUEL_BUCKETS || stranded) {
            if (now - pd.getLong("EmergencyAt") < EMERGENCY_GAP) {
                long days = Math.max(1, (EMERGENCY_GAP - (now - pd.getLong("EmergencyAt")) + 23999) / 24000);
                if (gave) p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.0F);
                Port.tell(p, "locker.wait", days);
                return;
            }
            pd.putLong("EmergencyAt", now);
            for (int i = have; i < FUEL_BUCKETS; i++) give(p, new ItemStack(fuel));
            if (stranded) {
                pd.putLong("LoanerAt", now);
                give(p, new ItemStack(item("ad_astra:tier_1_rocket")));
                Port.tell(p, "locker.loaner");
            } else Port.tell(p, "locker.emergency");
            gave = true;
        }
        // No rocket, and the loaner shelf not yet open again: say when.
        if (!stranded && item("ad_astra:tier_1_rocket") != null && !hasRocket(p)) {
            long days = Math.max(1, (LOANER_GAP - (now - pd.getLong("LoanerAt")) + 23999) / 24000);
            Port.tell(p, "locker.loaner_wait", days);
            if (gave) p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.0F);
            return;
        }
        if (gave) p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.0F);
        else Port.tell(p, "locker.empty");
    }

    /** A rocket in the pack, or one (or a lander, which carries one) standing anywhere on the port. */
    private static boolean hasRocket(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
            if (id.getNamespace().equals("ad_astra") && id.getPath().endsWith("_rocket")) return true;
        }
        PortData d = PortData.get(p.server);
        if (!d.isHere(p.level())) return false;
        BlockPos o = d.origin();
        net.minecraft.world.phys.AABB field = new net.minecraft.world.phys.AABB(o.getX() + PortSite.APRON_X0, o.getY() - 4, o.getZ() + PortSite.APRON_Z0,
                o.getX() + PortSite.APRON_X1 + 1, o.getY() + 80, o.getZ() + PortSite.APRON_Z1 + 1);
        // A crewmate's rocket is not yours: one on the field counts for whoever stands nearest it.
        return !p.level().getEntities((net.minecraft.world.entity.Entity) null, field, e -> {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
            if (!id.getNamespace().equals("ad_astra") || !(id.getPath().contains("rocket") || id.getPath().equals("lander"))) return false;
            return p.level().getNearestPlayer(e, -1) == p;
        }).isEmpty();
    }

    /** An item by id, or null when its mod isn't loaded. */
    static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(null);
    }

    static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }
}
