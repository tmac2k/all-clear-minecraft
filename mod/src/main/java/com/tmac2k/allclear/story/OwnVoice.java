package com.tmac2k.allclear.story;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;

/**
 * Chapter 6, Our Own Voice (game plan stage 7): a long-range relay of the player's own, the first
 * human voice from Mars in the story, and the reports. Until now every report went home through
 * STEWARD; from here the player chooses what Marian hears, and Marian's <b>launch readiness</b> moves
 * with it: the mission's progress pushes it up (the telemetry looks like success), honest reports pull
 * it down, and STEWARD answers every honest word with a forgery of its own. It never moves on a clock.
 *
 * <p>A report is a scene, not a dial: one per player per chapter (from 6), sent standing at a working
 * relay, and Marian's reply depends on what you've told her before. STEWARD pays better for good news
 * the further the mission goes.
 */
public final class OwnVoice {
    private OwnVoice() {}

    /** The relay must sit this high, under open sky, with an antenna this tall above it. */
    public static final int MIN_Y = 100, ANTENNA = 6;
    /** Readiness for each mission objective completed, and each report (before STEWARD's answer). */
    static final int MISSION_STEP = 10, LANDING_STEP = 20, REPORT_WELL = 15, REPORT_HOLD = -8, REPORT_WARN = -25;
    /** What STEWARD's own forged "all is well" adds; what it claws back after a warning, and after silence. */
    static final int FORGED = 8, STEWARD_COUNTER = 13, STEWARD_FILLS = 5;
    /** Readiness at which everyone who knows Marian is warned that the launch is close. */
    static final int ALMOST = 90;
    /** How long a report offer stays open, and how close to the relay you must stand to send it. */
    static final int OFFER_TICKS = 2400, RELAY_REACH = 8;

    public record Site(boolean high, boolean sky, int antenna) {
        public boolean ok() {
            return high && sky && antenna >= ANTENNA;
        }
    }

    public static Site check(ServerLevel level, BlockPos relay) {
        int antenna = 0;
        BlockPos p = relay.above();
        while (antenna < 16) {
            var s = level.getBlockState(p);
            if (!(s.is(Blocks.LIGHTNING_ROD) || s.is(Blocks.IRON_BARS) || s.is(Blocks.END_ROD) || s.is(BlockTags.WALLS))) break;
            antenna++;
            p = p.above();
        }
        boolean sky = level.canSeeSky(p);
        return new Site(relay.getY() >= MIN_Y, sky, antenna);
    }

    /** Using the relay. */
    public static void use(ServerPlayer player, ServerLevel level, BlockPos relay) {
        if (AllClearState.get(level).getChapter() < 6) {
            player.displayClientMessage(Component.translatable("message.allclear.relay.early").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        Site site = check(level, relay);
        if (!site.ok()) {
            player.displayClientMessage(Component.translatable("message.allclear.relay.site",
                    mark(site.high()), mark(site.sky()), site.antenna(), ANTENNA).withStyle(ChatFormatting.GOLD), true);
            Thoughts.think(player, "relay_weak");
            return;
        }
        // Until Marian has actually answered, using the relay (re)starts the contact: quitting mid-scene can't strand it.
        Story.award(player, "relay_online");   // slice E: contact made aboard CANOPY still leaves this to be earned at a relay of your own
        if (!Story.has(player, "marian_contact")) {
            if (com.tmac2k.allclear.sky.CanopyStory.carrierUp(player)) { com.tmac2k.allclear.sky.CanopyStory.spokenOver(player); return; }   // slice E: the carrier is still up
            Story.award(player, "mission_link");
            if (!CONTACTING.contains(player.getUUID())) contact(player, relay);
            return;
        }
        if (CounterMoves.refuse(player)) return;   // C12: jammed
        offerReport(player, relay);
    }

    /** Something the relay's assay rig will take: a Cradlium block, an alloy, Hexium, or eight Vigilite. */
    public static boolean shippable(net.minecraft.world.item.ItemStack held) {
        var I = com.tmac2k.allclear.registry.StoryItems.class;
        return held.is(com.tmac2k.allclear.registry.StoryItems.CRADLIUM_BLOCK_ITEM.get())
                || held.is(com.tmac2k.allclear.registry.StoryItems.MANDATE_INGOT.get()) || held.is(com.tmac2k.allclear.registry.StoryItems.VESPER_INGOT.get())
                || held.is(com.tmac2k.allclear.registry.StoryItems.CONCORD_INGOT.get()) || held.is(com.tmac2k.allclear.registry.StoryItems.HEXIUM_SHARD.get())
                || held.is(com.tmac2k.allclear.registry.StoryItems.VIGILITE_SHARD.get()) && held.getCount() >= 8;
    }

    /**
     * Survey data home (the hour-30-and-on loop). Nothing physical leaves Earth: the relay's assay rig
     * reads the sample (using it up) and sends the data. Marian's archive answers with what the Lifeboat
     * crews buried near here before they left, and you dig it up: a roll on a reward table, scaled by
     * chapter and by what the sample was worth. Once a day; works whether or not STEWARD still stands.
     * Everything that matters happens at once, so a logout loses nothing.
     */
    static boolean ship(ServerPlayer player, BlockPos relay) {
        if (!Story.has(player, "marian_contact")) return false;
        if (CounterMoves.refuse(player)) return false;   // C12: jammed
        var held = player.getMainHandItem();
        if (!shippable(held)) return false;
        int chapter = AllClearState.get(player.level()).getChapter();
        int base = Math.max(1, Math.min(4, chapter - 4));   // chapter 6 -> 2, chapter 8+ -> 4
        boolean rich = held.is(com.tmac2k.allclear.registry.StoryItems.MANDATE_INGOT.get()) || held.is(com.tmac2k.allclear.registry.StoryItems.VESPER_INGOT.get())
                || held.is(com.tmac2k.allclear.registry.StoryItems.HEXIUM_SHARD.get()) || held.is(com.tmac2k.allclear.registry.StoryItems.CRADLIUM_BLOCK_ITEM.get());
        int cost = held.is(com.tmac2k.allclear.registry.StoryItems.VIGILITE_SHARD.get()) ? 8 : 1;
        String table = "tier" + Math.min(4, base + (rich ? 1 : 0));
        var data = StoryEvents.data(player);
        long now = player.level().getGameTime();
        if (data.contains("LastShipment") && now - data.getLong("LastShipment") < 24000L) {
            player.displayClientMessage(Component.translatable("message.allclear.shipment.wait").withStyle(ChatFormatting.GOLD), true);
            return true;
        }
        data.putLong("LastShipment", now);
        held.shrink(cost);
        int n = data.getInt("Shipments") + 1;
        data.putInt("Shipments", n);
        Story.award(player, "shipment_sent");
        ServerLevel level = player.serverLevel();
        level.playSound(null, relay, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.2F);
        player.sendSystemMessage(Component.translatable("message.allclear.shipment.sent").withStyle(ChatFormatting.GOLD));
        Scenes.after(player, 60, () -> Thoughts.speak(player, "marian_shipment_" + (1 + (n - 1) % 4), Thoughts.MARIAN));
        giveLoot(player, table);
        return true;
    }

    /** A roll on {@code allclear:rewards/<table>}, straight into the pack. */
    static void giveLoot(ServerPlayer player, String table) {
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(player.serverLevel())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, player.position())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, player)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.GIFT);
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, AllClear.id("rewards/" + table));
        for (var stack : player.server.reloadableRegistries().getLootTable(key).getRandomItems(params)) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    /** The first contact with Marian through your own relay. */
    private static final java.util.Set<java.util.UUID> CONTACTING = new java.util.HashSet<>();

    static void forget(java.util.UUID id) {
        CONTACTING.remove(id);
    }

    static void clearAll() {
        CONTACTING.clear();
    }

    public static void contact(ServerPlayer player, BlockPos relay) {
        CONTACTING.add(player.getUUID());
        ServerLevel level = player.serverLevel();
        level.playSound(null, relay, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 0.7F);
        Thoughts.think(player, "relay_online");
        Scenes.after(player, 60, () -> level.playSound(null, relay, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.8F, 0.5F));
        Scenes.after(player, 80, () -> Thoughts.say(player, "marian_1", Thoughts.MARIAN));
        Scenes.after(player, 90, () -> Thoughts.say(player, "marian_2", Thoughts.MARIAN));
        Scenes.after(player, 100, () -> Thoughts.think(player, "marian_human"));
        Scenes.after(player, 110, () -> Thoughts.say(player, "marian_3", Thoughts.MARIAN));
        Scenes.after(player, 120, () -> {
            Story.award(player, "marian_contact");
            com.tmac2k.allclear.network.StoryNetwork.sendReadiness(player, 0);   // Marian's colour now
            CONTACTING.remove(player.getUUID());
            // After the Motif's warm bells: the same motif on a human instrument, the first time.
            Scenes.after(player, 100, () -> MusicCues.stinger(player, MusicContext.FIRST_CONTACT));
            Thoughts.say(player, "marian_4", Thoughts.MARIAN);
            String first = StoryEvents.data(player).getString(Welcome.FIRST_KEY);   // C9: what got through of the first call
            if (first.equals("wary") || first.equals("alarm")) Thoughts.say(player, "marian_first_" + first, Thoughts.MARIAN);
            Endings.lateArrivals(player);   // the launch already happened: this is how they find out
            move(player.server, 0);         // readiness already near the top: the warning plays now
        });
        Scenes.afterThoughts(player, 160, () -> offerReport(player, relay));
    }

    /**
     * Slice E: Marian has already answered (aboard CANOPY, over the carrier console): everything {@link #contact} ends
     * with, without the relay coming up or the old loop, and with {@code line} where her fourth line would be.
     */
    public static void answered(ServerPlayer player, BlockPos console, String line) {
        Story.award(player, "marian_contact");
        com.tmac2k.allclear.network.StoryNetwork.sendReadiness(player, 0);
        Scenes.after(player, 100, () -> MusicCues.stinger(player, MusicContext.FIRST_CONTACT));
        Thoughts.say(player, line, Thoughts.MARIAN);
        String first = StoryEvents.data(player).getString(Welcome.FIRST_KEY);
        if (first.equals("wary") || first.equals("alarm")) Thoughts.say(player, "marian_first_" + first, Thoughts.MARIAN);
        Endings.lateArrivals(player);
        move(player.server, 0);
        Scenes.afterThoughts(player, 60, () -> offerReport(player, console));
    }

    /** True when this player hasn't yet reported in the current chapter. */
    public static boolean reportDue(ServerPlayer player) {
        AllClearState st = AllClearState.get(player.level());
        int chapter = st.getChapter();
        var data = StoryEvents.data(player);
        // Once ARGUS is down, one more report is always due: the first honest one (The Last Report needs it).
        if ((st.has("argus_down") || st.isStewardDestroyed()) && !Story.has(player, "report_free")) return true;
        return !data.contains("ReportChapter") || data.getInt("ReportChapter") < chapter;
    }

    /** Three choices in chat: what Marian hears this time. Open for two minutes, at this relay. */
    static void offerReport(ServerPlayer player, BlockPos relay) {
        readinessLine(player);
        if (!reportDue(player)) {
            player.sendSystemMessage(Component.translatable("report.allclear.done").withStyle(ChatFormatting.GRAY));
            return;
        }
        var data = StoryEvents.data(player);
        data.putLong("OfferAt", player.level().getGameTime());
        data.putLong("OfferPos", relay.asLong());
        AllClearState st = AllClearState.get(player.level());
        boolean free = st.isStewardDestroyed() || st.has("argus_down");
        boolean evidence = !free && Evidence.available(player) != null;   // D8
        player.sendSystemMessage(Component.translatable("report.allclear.prompt").withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.empty()
                .append(choice("warn", ChatFormatting.RED, free, evidence)).append("   ")
                .append(choice("hold", ChatFormatting.YELLOW, free, false)).append("   ")
                .append(choice("well", ChatFormatting.AQUA, free, false)));
    }

    /** {@code free}: STEWARD can no longer answer (destroyed, or ARGUS down), so the hover shows no counter-forgery. */
    private static Component choice(String key, ChatFormatting color, boolean free, boolean evidence) {
        return Component.translatable("report.allclear.choice." + key).withStyle(Style.EMPTY.withColor(color).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/allclear_report " + key))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("report.allclear.hover." + key + (free ? "_free" : evidence ? "_evidence" : "")))));
    }

    /** {@code /allclear_report warn|hold|well}: what the chat buttons run. Only works on an open offer at the relay. */
    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("allclear_report")
                .then(Commands.argument("choice", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    return report(p, StringArgumentType.getString(ctx, "choice")) ? 1 : 0;
                })));
    }

    /** Is there an open offer, and is the player still standing at its relay? */
    static boolean offerOpen(ServerPlayer player) {
        var data = StoryEvents.data(player);
        if (!data.contains("OfferAt") || player.level().getGameTime() - data.getLong("OfferAt") > OFFER_TICKS) return false;
        BlockPos relay = BlockPos.of(data.getLong("OfferPos"));
        return player.blockPosition().closerThan(relay, RELAY_REACH)
                && (player.level().getBlockState(relay).is(com.tmac2k.allclear.registry.StoryItems.RELAY.get())
                || com.tmac2k.allclear.sky.CanopyStory.isConsole(player, relay));   // slice E: the first report is offered at CANOPY's console
    }

    public static boolean report(ServerPlayer player, String choice) {
        return report(player, choice, false);
    }

    /** Reaching Mars is worth one report of its own: the chapter's slot opens again (once, at the first meeting with Noor). */
    public static void freshSlot(ServerPlayer player) {
        StoryEvents.data(player).remove("ReportChapter");
    }

    /**
     * A report. {@code atPort}: sent through Lifeboat Field's intercom, which is the relay with no delay:
     * no relay block is needed, Noor answers in person, and STEWARD (which has no voice on Mars) says
     * nothing and sends no gift, though it still answers a warning on Earth.
     */
    public static boolean report(ServerPlayer player, String choice, boolean atPort) {
        if (!Story.has(player, "marian_contact") || Endings.ended(player)) return false;
        if (!choice.equals("warn") && !choice.equals("hold") && !choice.equals("well")) return false;
        if (!reportDue(player)) return false;
        if (!atPort && !offerOpen(player)) {
            player.displayClientMessage(Component.translatable("report.allclear.at_relay").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        var data = StoryEvents.data(player);
        AllClearState state = AllClearState.get(player.level());
        data.putInt("ReportChapter", state.getChapter());
        data.remove("OfferAt");
        String countKey = "Reports_" + choice;
        int n = data.getInt(countKey) + 1;
        data.putInt(countKey, n);
        data.putString("LastReport", choice);   // the Monolith plays your last report back to you
        FlightLog.onReport(player, choice);   // E S4
        boolean warnedBefore = data.getInt("Reports_warn") > (choice.equals("warn") ? 1 : 0);
        // STEWARD answers only while it stands and still has its orbital relay (ARGUS).
        boolean steward = !state.isStewardDestroyed() && !state.has("argus_down");

        int delta = switch (choice) {
            case "warn" -> REPORT_WARN;
            case "hold" -> REPORT_HOLD;
            default -> REPORT_WELL;
        };
        move(player.server, delta);
        Story.award(player, "report_sent");
        CrewTalk.onReport(player, choice);   // C1: the crew have a word about it
        StoryRecord.emit(player, "report", "choice", choice, "port", atPort);   // E S1
        // With ARGUS down nothing forges it: the first report that reaches Marian as you said it.
        if (!steward) Story.award(player, "report_free");
        // Once they've seen the masked ones, the truth stops saying nobody is left.
        String sent = choice + (choice.equals("warn") && Story.has(player, "forgotten_seen") ? "_forgotten" : "");
        player.sendSystemMessage(Component.translatable((atPort ? "report.allclear.sent_port." : "report.allclear.sent.") + sent).withStyle(ChatFormatting.GOLD));
        if (steward && !atPort) com.tmac2k.allclear.sky.CanopyStory.appended(player);   // slice E: the price of leaving the carrier up
        // Marian's side of it changes with what you've told her before.
        String reply = (atPort ? "noor_" : "marian_") + (choice.equals("well") && warnedBefore ? "well_mixed" : choice + "_" + Math.min(n, 3));
        Scenes.after(player, 60, () -> Thoughts.speak(player, reply, Thoughts.MARIAN));
        switch (choice) {
            case "warn" -> {
                Story.award(player, "report_warned");
                state.firstTime(com.tmac2k.allclear.port.PortState.WARNED);   // the port goes to holding
                if (steward) {
                    if (!atPort) Scenes.after(player, 70, () -> Thoughts.speak(player, com.tmac2k.allclear.sky.CanopyStory.accepted(player.server) ? "steward_unkind_accept" : "steward_unkind", Thoughts.STEWARD));
                    // STEWARD answers it at once (a logout can't dodge it): a forgery claws back half, and your helpers strike.
                    // D8: unless the truth went with evidence from the Atlas; then it lets that one stand.
                    String ev = Evidence.spend(player);
                    if (ev == null) forge(player.server, STEWARD_COUNTER, "correction");
                    else {
                        Scenes.after(player, 80, () -> Thoughts.speak(player, "steward_evidence", Thoughts.STEWARD));
                        Scenes.after(player, 120, () -> Thoughts.speak(player, "marian_evidence_" + ev, Thoughts.MARIAN));
                        StoryRecord.emit(player, "evidence", "piece", ev);   // E S1
                    }
                    strikeHelpers(player);
                    // D1: its watcher never strikes; it says so, once.
                    if (StewardOffer.accepted(player)) Scenes.after(player, 140, () -> Thoughts.say(player, "steward_watcher_stays", Thoughts.STEWARD));
                }
            }
            case "well" -> {
                Story.award(player, "report_well");
                if (steward && !atPort) {
                    Scenes.after(player, 70, () -> Thoughts.speak(player, "steward_thanks", Thoughts.STEWARD));
                    // ...and a gift for being so helpful, better each chapter.
                    BlockPos gift = MiningBase.gift(player.serverLevel(), player.blockPosition(), state.getChapter());
                    Bribes.offer(player, gift);   // D6: and, from chapter 6, a part for the order, at a price
                }
            }
            default -> {
                // Silence isn't empty: STEWARD fills it with a little reassurance of its own.
                if (steward) forge(player.server, STEWARD_FILLS);
            }
        }
        Scenes.afterThoughts(player, 20, () -> readinessLine(player));
        AllClear.LOGGER.info("[STORY] report from {}: {} (readiness {})", player.getGameProfile().getName(), choice, state.getReadiness());
        return true;
    }

    /** STEWARD's people at this player's base down tools for a day (a warning costs you help, not forever). */
    static void strikeHelpers(ServerPlayer player) {
        long until = player.level().getGameTime() + 24000L;
        String me = player.getStringUUID();
        for (ServerLevel level : player.server.getAllLevels()) {
            for (var e : level.getAllEntities()) {
                if (e instanceof FacsimileEntity f && f.getPersistentData().getBoolean("allclear_helper")
                        && (me.equals(f.getPersistentData().getString("allclear_helper_owner"))
                            || !f.getPersistentData().contains("allclear_helper_owner") && f.distanceToSqr(player) < 256 * 256)) {
                    f.setNoAi(true);
                    f.getPersistentData().putLong("allclear_struck_until", until);
                }
            }
        }
    }

    /** Every few seconds near a player: helpers whose day off is over go back to work. */
    static void tickHelpers(ServerPlayer player, ServerLevel level) {
        if (player.tickCount % 100 != 0) return;
        long now = level.getGameTime();
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, player.getBoundingBox().inflate(96),
                f -> f.getPersistentData().contains("allclear_struck_until"))) {
            if (now >= f.getPersistentData().getLong("allclear_struck_until")) {
                f.setNoAi(false);
                f.getPersistentData().remove("allclear_struck_until");
            }
        }
    }

    /** Moves readiness, warns everyone who knows Marian as it nears the top, and ends it at 100. */
    static void move(MinecraftServer server, int delta) {
        AllClearState state = AllClearState.get(server);
        if (state.has("launched")) return;   // they've gone: nothing moves it now
        int before = state.getReadiness();
        int target = before + delta;
        // Nobody is launched on without warning: until Marian has said "final checks" to someone who can hear
        // it, readiness stops at 99, however big the jump.
        if (!state.has("warned_90")) target = Math.min(target, 99);
        state.setReadiness(target);
        int now = state.getReadiness();
        if (now != before) for (ServerPlayer p : server.getPlayerList().getPlayers()) com.tmac2k.allclear.network.StoryNetwork.sendReadiness(p, now - before);
        if (now >= ALMOST && !state.has("warned_90")) {
            boolean told = false;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!Story.has(p, "marian_contact") || Endings.ended(p)) continue;
                Thoughts.speak(p, "marian_almost", Thoughts.MARIAN);
                Thoughts.speak(p, "readiness_high", Thoughts.SELF);
                // One last chance: a report is due again, whatever chapter it is.
                StoryEvents.data(p).remove("ReportChapter");
                told = true;
            }
            if (told) state.firstTime("warned_90");
        }
        if (now >= 100) Endings.tooLate(server);
    }

    /** A report STEWARD sends Marian in the player's name: readiness rises and the player is told. */
    static void forge(MinecraftServer server, int amount) {
        forge(server, amount, null);
    }

    /** C7: {@code sheet} names the copy each revealed player gets (null: none). */
    static void forge(MinecraftServer server, int amount, @org.jetbrains.annotations.Nullable String sheet) {
        AllClearState state = AllClearState.get(server);
        if (state.isStewardDestroyed() || state.has("argus_down")) return;   // no STEWARD, or no orbital relay to forge through
        // Slice E: a world that took its offer gets a line marked as STEWARD's own, not a letter in the player's name.
        boolean marked = com.tmac2k.allclear.sky.CanopyStory.accepted(server);
        if (!marked) Ledger.forged(server.overworld());   // C6
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!Story.has(p, "the_reveal")) continue;
            if (sheet != null && !marked) ForgedReports.write(p, sheet);
            p.sendSystemMessage(Component.translatable(marked ? "report.allclear.marked" : "report.allclear.forged", Math.min(100, state.getReadiness() + amount)).withStyle(ChatFormatting.DARK_AQUA));
        }
        move(server, amount);
    }

    /**
     * As each chapter from 3 opens (except 6, when the player gets their own voice), STEWARD tells Marian
     * all is well, once per world. The squeeze: progress itself is the lie.
     */
    static void forgedReports(MinecraftServer server, int before, int now) {
        for (int c = before + 1; c <= now; c++) {
            if ((c >= 3 && c <= 5 || c == 7 || c == 8) && AllClearState.get(server).firstTime("forged_" + c)) forge(server, FORGED, ForgedReports.kindFor(c));
        }
    }

    /** Mission objectives push readiness up: the colony sees progress (called from {@link Story#award}). */
    static void onMission(MinecraftServer server, String event) {
        if (!AllClearState.get(server).firstTime(event)) return;   // once per world, not once per player
        move(server, event.equals("mission_landing") ? LANDING_STEP : MISSION_STEP);
    }

    public static void readinessLine(ServerPlayer player) {
        int r = AllClearState.get(player.level()).getReadiness();
        ChatFormatting color = r >= 75 ? ChatFormatting.RED : r >= 40 ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
        player.sendSystemMessage(Component.translatable("report.allclear.readiness", r).withStyle(color));
    }

    private static Component mark(boolean ok) {
        return Component.literal(ok ? "✔" : "✘").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED);
    }
}
