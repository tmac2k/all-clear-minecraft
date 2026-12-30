package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Guidance;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryGates;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import com.tmac2k.allclear.story.StewardFight;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Game tests for the story layer: chapters, mod gates and story events (game plan stage 0). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class StoryGameTests {
    private static final String PLATFORM = "platform";

    private StoryGameTests() {}

    private static ServerPlayer survivor(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static void remove(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
    }

    /** 0.6: Create opens in chapter 2, everything else in 3 but Ad Astra; archwood logs stay open; creative is never gated. */
    @GameTest(template = PLATFORM, batch = "chapter")
    public static void modGatesOpenWithTheirChapter(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            ResourceLocation cog = ResourceLocation.parse("create:cogwheel");
            ResourceLocation meka = ResourceLocation.parse("mekanism:digital_miner");
            h.assertTrue(StoryGates.chapterFor(cog) == 2, "Create should open in chapter 2, got " + StoryGates.chapterFor(cog));
            h.assertTrue(StoryGates.chapterFor(meka) == 3, "Mekanism should open in chapter 3");
            h.assertTrue(StoryGates.chapterFor(ResourceLocation.parse("ars_nouveau:blue_archwood_log")) == 0, "archwood logs stay open");
            h.assertTrue(StoryGates.chapterFor(ResourceLocation.parse("minecraft:furnace")) == 0, "vanilla is never gated");
            h.assertTrue(StoryGates.chapterFor(ResourceLocation.parse("ad_astra:iron_sliding_door")) == 0, "Ad Astra doors are open from day one");
            h.assertTrue(StoryGates.chapterFor(ResourceLocation.parse("ad_astra:tier_1_rocket")) == 8, "the rest of Ad Astra stays in chapter 8");
            // The survey skiff flies from day one: her controls, hatch and pilot's seat are open; the rest of Aeronautics waits for chapter 3.
            for (String id : new String[] {"simulated:physics_assembler", "simulated:throttle_lever", "simulated:linked_typewriter", "create:train_door", "create:orange_seat"}) {
                int got = StoryGates.chapterFor(ResourceLocation.parse(id));
                h.assertTrue(got == 0, id + " should be open from the start, got chapter " + got);
            }
            h.assertTrue(StoryGates.chapterFor(ResourceLocation.parse("simulated:navigation_table")) == 3, "the rest of Simulated opens in chapter 3");
            h.assertTrue(StoryGates.chapterFor(ResourceLocation.parse("aeronautics:levitite")) == 3, "Aeronautics opens in chapter 3");

            state.setChapter(1);
            h.assertTrue(StoryGates.locked(p, 2), "chapter 2 tools should be locked in chapter 1");
            state.setChapter(2);
            h.assertTrue(!StoryGates.locked(p, 2), "chapter 2 tools should open in chapter 2");
            h.assertTrue(StoryGates.locked(p, 3), "chapter 3 tools stay locked in chapter 2");
            h.assertTrue(state.getAct() >= 2, "chapter 2 should raise the act to 2");
            p.setGameMode(GameType.CREATIVE);
            h.assertTrue(!StoryGates.locked(p, 9), "creative players are never gated");
            h.succeed();
        } finally {
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** Cards whose arrow only marks something the player is already standing beside or in sight of, so the hint needn't send them along it. */
    private static final java.util.Set<String> NEARBY = java.util.Set.of("dawn", "base", "site", "argus", "ear_clear", "ear_turn", "ship_bunk",
            "station_2", "station_3", "station_4", "station_5");

    /** Every card either sends nobody anywhere, or has an arrow, or names in its hint what finds the place. One of the three, not two. */
    @GameTest(template = PLATFORM, batch = "guidance_ways")
    public static void everyCardShowsTheWay(GameTestHelper h) {
        var pointing = Guidance.pointing();
        java.util.List<String> wrong = new java.util.ArrayList<>();
        for (String id : Guidance.allStepIds()) {
            boolean here = Guidance.ON_THE_SPOT.contains(id), arrow = pointing.contains(id), tool = Guidance.TOOLS.containsKey(id);
            if ((here ? 1 : 0) + (arrow ? 1 : 0) + (tool ? 1 : 0) != 1) wrong.add(id + " (on the spot " + here + ", arrow " + arrow + ", tool " + tool + ")");
            String hint = lang("guidance.allclear." + id + ".hint");
            if (arrow && !NEARBY.contains(id) && !hint.toLowerCase(java.util.Locale.ROOT).contains("arrow")) wrong.add(id + " has an arrow and never says so: " + hint);
            if (tool && !hint.contains(Guidance.TOOLS.get(id))) wrong.add(id + " does not name '" + Guidance.TOOLS.get(id) + "': " + hint);
        }
        for (String id : Guidance.ON_THE_SPOT) if (!Guidance.allStepIds().contains(id)) wrong.add(id + " is listed but is no card");
        h.assertTrue(wrong.isEmpty(), "cards that send the player off without the way there: " + String.join("; ", wrong));
        h.succeed();
    }

    private static String lang(String key) {
        for (String ns : new String[] {"allclear_story", "allclear", "allclear_horizon", "allclear_net", "allclear_canopy"})
            try (var in = StoryGameTests.class.getResourceAsStream("/assets/" + ns + "/lang/en_us.json")) {
                if (in == null) continue;
                var o = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has(key)) return o.get(key).getAsString();
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        return "";
    }

    /** Chapter 4: the arrow goes to the hold, then to the heart in it, then to a hold not visited yet once the last one is behind. */
    @GameTest(template = PLATFORM, batch = "guidance_ch4")
    public static void theArrowLeadsThroughTheHolds(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(4);
            p.getInventory().clearContent();
            var hold = net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), p.blockPosition().offset(500, 0, 0).atY(0));
            Guidance.remember(p, com.tmac2k.allclear.story.WayFinder.Place.HOLD.key(), hold);
            Guidance.Objective o = Guidance.current(p);
            h.assertTrue(o.id().equals("holds") && hold.equals(o.target()), "the nearest hold is marked, got " + o);
            Story.award(p, "hold_entered");
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("choir") && hold.equals(o.target()), "no heart yet: still the hold, got " + o);
            var heart = h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
            com.tmac2k.allclear.story.QuietEarth.growChoir(p, h.getLevel(), heart);
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("choir") && o.target() != null && o.target().pos().equals(heart), "the heart itself is marked, got " + o);
            Story.award(p, "choir_broken");
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("allclear:cradlium_pickaxe"))));
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("shards") && hold.equals(o.target()), "shards: a hold to search, got " + o);
            com.tmac2k.allclear.story.WayFinder.leftHoldForTests(p, hold.pos());
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("shards") && !hold.equals(o.target()), "one already searched and left is not marked again, got " + o);
            h.succeed();
        } finally {
            for (var r : h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, p.getBoundingBox().inflate(40))) r.discard();
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 13.3: the visor's objective card follows chapter 1's main line, with a counter for hull plate, and skips ahead. */
    @GameTest(template = PLATFORM, batch = "guidance")
    public static void objectiveCardFollowsChapterOne(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(1);
            p.getInventory().clearContent();
            h.assertTrue(Guidance.current(p).id().equals("seats"), "a new player should be told to look round, got " + Guidance.current(p).id());
            Story.award(p, "seats_seen");
            h.assertTrue(Guidance.current(p).id().equals("log"), "then the captain's log, got " + Guidance.current(p).id());
            boolean wreck = com.tmac2k.allclear.world.WorldEvents.crashPiece(p.server.overworld()) != null;
            h.assertTrue(!wreck || Guidance.current(p).target() != null, "in a world with the wreck, an arrow points to the log");
            Story.award(p, "read_log");
            Guidance.Objective plate = Guidance.current(p);
            h.assertTrue(plate.id().equals("cut_free") && plate.have() == 0 && plate.need() == 12, "then hull plate 0/12, got " + plate);
            p.getInventory().add(new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.ModBlocks.HULL_PLATE.get(), 5));
            h.assertTrue(Guidance.current(p).have() == 5, "the counter should follow the inventory");
            p.getInventory().add(new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.ModBlocks.HULL_PLATE.get(), 7));
            h.assertTrue(Guidance.current(p).id().equals("shelter"), "twelve plates moves on to the shelter, got " + Guidance.current(p).id());
            Story.award(p, "radio_called");
            Story.award(p, "first_dawn");
            h.assertTrue(Guidance.current(p).id().equals("follow"), "with the radio called, the card is the walk to the settlement, got " + Guidance.current(p).id());
            state.setChapter(2);
            h.assertTrue(Guidance.current(p).id().equals("follow"), "chapter 2 moves the card on to Follow the Voice, got " + Guidance.current(p).id());
            h.succeed();
        } finally {
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** The Porchlight comes after the first report, and is optional; and a radio used early never leaves the card on the captain's log. */
    @GameTest(template = PLATFORM, batch = "guidance_light")
    public static void theShipComesAfterTheReport(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        var ship = com.tmac2k.allclear.sky.Ship.Data.get(p.server).origin();
        try {
            state.setChapter(1);
            Story.award(p, "radio_called");
            h.assertTrue(Guidance.current(p).id().equals("follow"), "a radio used early skips the steps before it, got " + Guidance.current(p).id());
            if (ship == null) com.tmac2k.allclear.sky.Ship.place(h.getLevel(), new net.minecraft.core.BlockPos(0, 246, 8000));
            state.setChapter(3);
            Guidance.Objective o = Guidance.current(p);
            h.assertTrue(o.id().equals("porchlight") && o.target() != null && o.target().pos().getY() > 100, "after the report the card points up at the light, got " + o);
            Story.award(p, "porchlight_aboard");
            h.assertTrue(Guidance.current(p).id().equals("ship_bunk"), "then the bunk, got " + Guidance.current(p).id());
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
            h.assertTrue(!Guidance.current(p).id().equals("ship_bunk"), "whoever gets on with the mine is not sent back up");
            h.succeed();
        } finally {
            if (ship == null) com.tmac2k.allclear.sky.Ship.forgetForTests(h.getLevel());
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 13.4: chapter 2's card marks the settlement from the start, and whoever missed the voice (a friend who joined late) is given the compass once. */
    @GameTest(template = PLATFORM, batch = "guidance_ch2")
    public static void settlementMarkedForEveryone(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(2);
            Guidance.Objective o = Guidance.current(p);
            var settlement = com.tmac2k.allclear.worldgen.Anchors.block(h.getLevel().getSeed(), com.tmac2k.allclear.worldgen.Anchors.SETTLEMENT);
            h.assertTrue(o.id().equals("follow") && (settlement.isEmpty() || o.target() != null && o.target().pos().equals(settlement.get())), "the settlement is marked, got " + o);
            for (int i = 0; i < 60; i++) Guidance.directions(p);
            int compasses = p.getInventory().countItem(net.minecraft.world.item.Items.COMPASS);
            h.assertTrue(compasses == (settlement.isPresent() ? 1 : 0), "one compass to it, however long they wait, got " + compasses);
            Story.award(p, "settlement_reached");
            Story.award(p, "settler_talked");
            h.assertTrue(Guidance.current(p).id().equals("gift"), "then the Truce's book, got " + Guidance.current(p).id());
            Story.award(p, "truce_book");
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("report") && (settlement.isEmpty() || o.target() != null), "then the report, marked, got " + o);
            h.succeed();
        } finally {
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 13.8: chapter 9 marks the facility for the Keystone; after an ending, the berth on Mars is marked until opened. */
    @GameTest(template = PLATFORM, batch = "guidance_end")
    public static void keystoneAndBerthMarkers(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        var port = com.tmac2k.allclear.port.PortData.get(h.getLevel().getServer());
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(9);
            h.assertTrue(Guidance.current(p).id().equals("keystone"), "chapter 9: forge the Keystone, got " + Guidance.current(p).id());
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("allclear:keystone"))));
            for (var piece : new String[] {"helmet", "chestplate", "leggings", "boots"})   // the order needs the Sovereign suit
                p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("allclear:hexium_" + piece))));
            Guidance.Objective o = Guidance.current(p);
            var facility = com.tmac2k.allclear.worldgen.Anchors.block(h.getLevel().getSeed(), com.tmac2k.allclear.worldgen.Anchors.FACILITY);
            h.assertTrue(o.id().equals("order") && (facility.isEmpty() || o.target().pos().equals(facility.get())), "then the order, the facility marked, got " + o);
            Story.award(p, "keystone_used");
            h.assertTrue(Guidance.current(p).id().isEmpty(), "the endings are in chat: no card, got " + Guidance.current(p).id());

            // The port, here (far off, so nothing loads), and an ending: the berth is marked.
            port.clearSite();
            port.setSite(h.getLevel().dimension(), h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)).offset(3000, 0, 3000));
            h.assertTrue(!Guidance.current(p).id().equals("berth"), "no ending yet: no berth");
            Story.award(p, "ending_amend");
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("berth") && o.target() != null
                    && o.target().pos().equals(com.tmac2k.allclear.port.Port.world(port, com.tmac2k.allclear.port.PortSite.BERTH)), "after an ending: the berth, marked, got " + o);
            Story.award(p, "berth_claimed");
            h.assertTrue(!Guidance.current(p).id().equals("berth"), "opened: the berth card goes, for good");
            h.succeed();
        } finally {
            port.clearSite();
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** Stage 16 guidance: the last night (waves of the ending's night), cleared for Mars, the lock marked, then the berth. */
    @GameTest(template = PLATFORM, batch = "guidance_flight")
    public static void flightHomeCards(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        var port = com.tmac2k.allclear.port.PortData.get(h.getLevel().getServer());
        ServerPlayer p = survivor(h);
        try {
            port.clearSite();
            state.setChapter(9);
            Story.award(p, "keystone_used");
            Story.award(p, "ending_destroy");
            com.tmac2k.allclear.story.FlightHome.begin(p, "destroy");
            Guidance.Objective o = Guidance.current(p);
            h.assertTrue(o.id().equals("last_night") && o.need() == 5 && o.have() == 0, "the ending chosen: the last night, 0/5 waves, got " + o);
            com.tmac2k.allclear.story.FlightHome.testFirstLight(p);
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("launch") && o.target() == null, "first light: cleared for Mars, got " + o);
            // The port, here (far off, so nothing loads): standing in its dimension counts as landed.
            port.setSite(h.getLevel().dimension(), h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)).offset(3000, 0, 3000));
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("home") && o.target() != null
                    && o.target().pos().equals(com.tmac2k.allclear.port.Port.world(port, com.tmac2k.allclear.port.PortSite.OUTER_DOOR)),
                    "landed: the lock marked, not yet the berth, got " + o);
            Story.award(p, "homecoming");
            h.assertTrue(Guidance.current(p).id().equals("berth"), "home: then the berth, got " + Guidance.current(p).id());
            h.succeed();
        } finally {
            port.clearSite();
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 13.9: the objective packet comes back from the wire exactly as sent, checklist and marker included. */
    @GameTest(template = PLATFORM, batch = "guidance_wire")
    public static void objectivePacketRoundTrips(GameTestHelper h) {
        var sent = new com.tmac2k.allclear.network.StoryNetwork.Objective("site", 2, 3, true,
                new net.minecraft.core.BlockPos(120, 105, -340).asLong(), "minecraft:overworld", java.util.List.of("high:105", "sky", "antenna:4"), 0b011, 0b101);   // D2: with the relay line
        var none = new com.tmac2k.allclear.network.StoryNetwork.Objective("", 0, 0, false, 0L, "", java.util.List.of(), 0, -1);
        for (var o : java.util.List.of(sent, none)) {
            var buf = io.netty.buffer.Unpooled.buffer();
            com.tmac2k.allclear.network.StoryNetwork.Objective.CODEC.encode(buf, o);
            var back = com.tmac2k.allclear.network.StoryNetwork.Objective.CODEC.decode(buf);
            h.assertTrue(back.equals(o), "round trip changed " + o + " into " + back);
            h.assertTrue(buf.readableBytes() == 0, "nothing left over after " + o);
        }
        h.succeed();
    }

    /** 13.7: chapter 7's walk is marked and counted once told; inside, the nearest captive crew member is marked. */
    @GameTest(template = PLATFORM, batch = "guidance_ch7")
    public static void facilityWalkAndPods(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(7);
            Guidance.Objective o = Guidance.current(p);
            h.assertTrue(o.id().equals("enter") && o.target() == null && o.need() == 0, "untold: no marker, no count, got " + o);
            boolean anchored = com.tmac2k.allclear.worldgen.Anchors.block(h.getLevel().getSeed(), com.tmac2k.allclear.worldgen.Anchors.FACILITY).isPresent();
            Guidance.directions(p);
            Guidance.directions(p);
            int compasses = 0;
            for (var stack : p.getInventory().items) if (com.tmac2k.allclear.world.Waypoints.isFacilityCompass(stack)) compasses += stack.getCount();
            h.assertTrue(compasses == (anchored ? 1 : 0), "nobody has to find a page for the way there: one compass, got " + compasses);
            if (!anchored) Guidance.remember(p, Guidance.FACILITY_KEY, net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), p.blockPosition()));
            o = Guidance.current(p);
            if (anchored) h.assertTrue(o.target() != null && o.have() == 0, "told: the next leg is marked, got " + o);
            int pylons = com.tmac2k.allclear.world.Waypoints.targets(h.getLevel().getSeed()).size();
            h.assertTrue(o.need() == Math.min(31, pylons), "the card counts the line's pylons (" + pylons + "), got " + o);
            p.getPersistentData().putInt(com.tmac2k.allclear.world.Waypoints.PLAYER_KEY, 0b11);
            h.assertTrue(Guidance.current(p).have() == 2, "two pylons reached, got " + Guidance.current(p));
            Story.award(p, "facility_entered");
            var crew = com.tmac2k.allclear.registry.ModEntities.CREW.get().create(h.getLevel());
            crew.setCrewState(com.tmac2k.allclear.entity.CrewEntity.State.CAPTIVE);
            var at = h.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
            crew.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            h.getLevel().addFreshEntity(crew);
            p.teleportTo(at.getX() + 4.5, at.getY(), at.getZ() + 0.5);
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("pods") && o.need() == 5 && o.target() != null && o.target().pos().equals(crew.blockPosition()),
                    "inside: the crew counted of five, the captive marked, got " + o);
            crew.discard();
            Story.award(p, "likeness_down");
            h.assertTrue(Guidance.current(p).id().equals("blanks"), "the Likeness down: on to the growth chambers, got " + Guidance.current(p).id());
            h.succeed();
        } finally {
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 13.6: chapter 5 marks the bunker once the player's been told where it is, and ends on claiming Signed. */
    @GameTest(template = PLATFORM, batch = "guidance_ch5")
    public static void bunkerMarkerOnceTold(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(5);
            Guidance.Objective o = Guidance.current(p);
            h.assertTrue(o.id().equals("bunker") && o.target() == null, "untold: find a bunker, no marker, got " + o);
            var bunker = net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)).offset(400, 0, 0));
            Guidance.remember(p, Guidance.BUNKER_KEY, bunker);
            o = Guidance.current(p);
            h.assertTrue(bunker.equals(o.target()), "told: the bunker is on the marker, got " + o);
            Story.award(p, "bunker_found");
            Story.award(p, "seven_days_seen");
            Story.award(p, "field_log_read");
            h.assertTrue(Guidance.current(p).id().equals("protocol"), "the Protocol still to take, got " + Guidance.current(p).id());
            Story.award(p, "protocol_read");
            h.assertTrue(Guidance.current(p).id().equals("protocol"), "the core is still in the comms rack: the card stays, got " + Guidance.current(p).id());
            var here = net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new net.minecraft.core.BlockPos(1, 3, 1)));
            h.getLevel().setBlockAndUpdate(here.pos(), com.tmac2k.allclear.registry.ModBlocks.COMMS_RACK.get().defaultBlockState());
            Guidance.remember(p, Guidance.BUNKER_KEY, here);
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("protocol") && here.equals(o.target()), "a rack with the core in it: the card points there, got " + o);
            // A bunker from before the racks holds nobody up.
            h.getLevel().setBlockAndUpdate(here.pos(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            ServerPlayer old = survivor(h);
            for (String done : new String[] {"wake", "bunker_found", "seven_days_seen", "protocol_read", "field_log_read"}) Story.award(old, done);
            Guidance.remember(old, Guidance.BUNKER_KEY, here);
            String next = Guidance.current(old).id();
            remove(h, old);
            h.assertTrue(next.equals("first_listener"), "a bunker with no rack should hold nobody up, got " + next);
            h.getLevel().setBlockAndUpdate(here.pos(), com.tmac2k.allclear.registry.ModBlocks.COMMS_RACK.get().defaultBlockState());
            com.tmac2k.allclear.story.RelayKit.useRack(p);
            h.assertTrue(Guidance.current(p).id().equals("first_listener"), "both documents: the First Listener next, got " + Guidance.current(p).id());
            Story.award(p, "listener_down");
            h.assertTrue(Guidance.current(p).id().equals("signed"), "the Listener down: claim Signed, got " + Guidance.current(p).id());
            h.succeed();
        } finally {
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 13.6: chapter 6's site step reads the relay's checks live, with their numbers, and marks it. */
    @GameTest(template = PLATFORM, batch = "guidance_ch6")
    public static void relaySiteChecksLive(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(6);
            p.getInventory().clearContent();
            h.assertTrue(Guidance.current(p).id().equals("fluix"), "chapter 6 starts with fluix, got " + Guidance.current(p).id());
            var rel = new net.minecraft.core.BlockPos(1, 2, 1);
            h.setBlock(rel, com.tmac2k.allclear.registry.StoryItems.RELAY.get());
            var relay = h.absolutePos(rel);
            Guidance.remember(p, Guidance.RELAY_KEY, net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), relay));
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2:fluix_crystal")), 2));
            Story.award(p, "relay_online");   // skips fluix, the Armistice and relay
            Guidance.Objective o = Guidance.current(p);
            h.assertTrue(o.id().equals("ear"), "online: nothing hears it, so the ear next, got " + o.id());
            for (String e : new String[]{"horizon_found", "horizon_cleared", "horizon_power", "horizon_lens", "horizon_linked", "canopy_found"}) Story.award(p, e);
            o = Guidance.current(p);
            if (o.id().equals("ring_visor")) {
                h.assertTrue(o.target() != null, "no visor: an arrow to the bunk that has one");
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, com.tmac2k.allclear.item.DomeglassVisorItem.fitted());
                o = Guidance.current(p);
            }
            h.assertTrue(o.id().equals("ring_aboard"), "the ear done: up to what it found, got " + o.id());
            String[][] beats = {{"canopy_aboard", "ring_offer"}, {"canopy_offer", "ring_cut"}, {"carrier_cut", "contact"}};
            for (String[] b : beats) {
                Story.award(p, b[0]);
                o = Guidance.current(p);
                h.assertTrue(o.id().equals(b[1]), "after " + b[0] + " comes " + b[1] + ", got " + o.id());
            }
            h.assertTrue(o.id().equals("contact"), "the ear done: Marian next, got " + o.id());
            // A second player with the relay placed but not online: the site checklist.
            ServerPlayer q = survivor(h);
            try {
                Guidance.remember(q, Guidance.RELAY_KEY, net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), relay));
                o = Guidance.current(q);   // a placed relay counts for fluix and the relay itself, but not for the Armistice
                h.assertTrue(o.id().equals("armistice"), "a placed relay doesn't skip the Armistice, got " + o.id());
                Story.award(q, "armistice_down");
                o = Guidance.current(q);
                h.assertTrue(o.id().equals("site") && o.need() == 3, "a placed relay: the site checks, got " + o);
                h.assertTrue(o.checks().get(0).equals("high:" + relay.getY()) && (o.ticked() & 1) == 0, "low ground: height shown, not met, got " + o);
                h.assertTrue(o.checks().get(2).equals("antenna:0") && relay.equals(o.target().pos()), "no mast yet, relay marked, got " + o);
                for (int i = 1; i <= 6; i++) h.setBlock(rel.above(i), net.minecraft.world.level.block.Blocks.LIGHTNING_ROD);
                o = Guidance.current(q);
                h.assertTrue(o.checks().get(2).equals("antenna:6") && (o.ticked() & 4) != 0, "six rods: the antenna is met, got " + o);
            } finally {
                remove(h, q);
            }
            h.succeed();
        } finally {
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 13.5: chapter 3's base step ticks the beacon's checks live, then the suit counts, then the reward is claimed. */
    @GameTest(template = PLATFORM, batch = "guidance_ch3")
    public static void baseChecklistTicksLive(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getChapter(), actBefore = state.getAct();
        ServerPlayer p = survivor(h);
        Story.award(p, "porchlight_bunk");   // been up already, if this world has the ship
        try {
            state.setChapter(3);
            p.getInventory().clearContent();
            h.assertTrue(Guidance.current(p).id().equals("edge"), "chapter 3 starts with a diamond pickaxe, got " + Guidance.current(p).id());
            var beacon = h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
            Guidance.onBeaconPlaced(p, beacon);
            Story.award(p, "beacon_placed");
            Guidance.forgetScans();
            Guidance.Objective o = Guidance.current(p);
            h.assertTrue(o.id().equals("base") && o.ticked() == 0 && o.need() == 4 && o.checks().size() == 4, "a bare beacon: nothing ticked, got " + o);
            h.assertTrue(o.target() != null && o.target().pos().equals(beacon), "the beacon is on the marker");
            h.setBlock(new net.minecraft.core.BlockPos(2, 2, 1), net.minecraft.world.level.block.Blocks.CHEST);
            h.setBlock(new net.minecraft.core.BlockPos(0, 2, 1), net.minecraft.world.level.block.Blocks.FURNACE);
            Guidance.forgetScans();
            o = Guidance.current(p);
            h.assertTrue(o.ticked() == (2 | 4) && o.have() == 2, "a chest and a furnace tick storage and smelting, got " + o);
            Story.award(p, "base_mining");
            Story.award(p, "base_power");
            o = Guidance.current(p);
            h.assertTrue(o.id().equals("suit") && o.have() == 0 && o.need() == 4, "then the Cradle suit 0/4, got " + o);
            for (String piece : new String[] {"helmet", "chestplate", "leggings", "boots"})
                p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("allclear:cradlium_" + piece))));
            h.assertTrue(Guidance.current(p).id().equals("landing"), "with the suit, claim the reward, got " + Guidance.current(p).id());
            p.getInventory().clearContent();
            h.assertTrue(Guidance.current(p).id().equals("landing"), "a step once done stays done when its items go");
            h.succeed();
        } finally {
            state.setChapter(before);
            state.setAct(actBefore);
            remove(h, p);
        }
    }

    /** 0.4: a story event is a hidden advancement, awarded once; waking is awarded on joining. */
    @GameTest(template = PLATFORM, batch = "story")
    public static void storyEventsAreAwardedOnce(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        try {
            h.assertTrue(Story.has(p, "wake"), "joining should award waking");
            h.assertTrue(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(com.tmac2k.allclear.registry.SurveySuit.HELMET.get())
                    && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).is(com.tmac2k.allclear.registry.SurveySuit.BOOTS.get()), "a new player wakes in the survey suit");
            h.assertTrue(!Story.has(p, "mission_link"), "a new player has no link home yet");
            h.assertTrue(Story.award(p, "mission_link"), "first award should be new");
            h.assertTrue(Story.has(p, "mission_link"), "the event should stick");
            h.assertTrue(!Story.award(p, "mission_link"), "second award should not be new");
            h.assertTrue(!Story.award(p, "no_such_event"), "unknown events are ignored");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    @GameTest(template = PLATFORM, batch = "chapter_act")
    public static void chaptersMapToActs(GameTestHelper h) {
        int[] expected = {1, 1, 2, 2, 2, 3, 3, 4, 5, 5};
        for (int c = 0; c < expected.length; c++) {
            h.assertTrue(AllClearState.actForChapter(c) == expected[c], "chapter " + c + " should be act " + expected[c]);
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- stage 1: shelter and claws

    /**
     * A hollow box, 5 wide inside, walls of {@code wall}, roofed, from local (2,1,2) to (8,5,8), on a
     * stone floor at y 0 (the platform's own ground is a block lower).
     */
    private static void box(GameTestHelper h, net.minecraft.world.level.block.Block wall) {
        for (int x = 2; x <= 8; x++)
            for (int z = 2; z <= 8; z++) h.setBlock(x, 0, z, net.minecraft.world.level.block.Blocks.STONE);
        for (int x = 2; x <= 8; x++)
            for (int y = 1; y <= 5; y++)
                for (int z = 2; z <= 8; z++) {
                    boolean shell = x == 2 || x == 8 || z == 2 || z == 8 || y == 5;
                    h.setBlock(x, y, z, shell ? wall : net.minecraft.world.level.block.Blocks.AIR);
                }
    }

    /** 1.4: a closed stone box is sealed and solid; a hole makes it leak; a dirt wall makes it soft. */
    @GameTest(template = PLATFORM, batch = "shelter")
    public static void shelterCheckFindsGapsAndSoftWalls(GameTestHelper h) {
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        box(h, stone);
        var inside = h.absolutePos(new net.minecraft.core.BlockPos(5, 1, 5));
        var r = com.tmac2k.allclear.story.Shelter.check(h.getLevel(), inside);
        if (!r.sealed()) {
            StringBuilder where = new StringBuilder();
            for (var d : r.drafts().subList(0, Math.min(6, r.drafts().size()))) where.append(h.relativePos(d).toShortString()).append(" ").append(h.getLevel().getBlockState(d.below())).append("; ");
            h.fail("a closed stone box should be sealed (drafts " + r.drafts().size() + ", cells " + r.cells() + ") at " + where);
        }
        h.assertTrue(r.solid(), "stone walls aren't soft");
        h.setBlock(8, 2, 5, net.minecraft.world.level.block.Blocks.AIR);
        h.setBlock(8, 3, 5, net.minecraft.world.level.block.Blocks.AIR);
        r = com.tmac2k.allclear.story.Shelter.check(h.getLevel(), inside);
        // The test arena has its own roof, so the doorway opens onto a bigger closed room rather than the sky:
        // check the fill got out of the box. (CockpitShelterTest covers real open sky.)
        h.assertTrue(r.cells() > 150, "a doorway should open the box to the space outside it (cells " + r.cells() + ")");
        h.setBlock(8, 2, 5, net.minecraft.world.level.block.Blocks.DIRT);
        h.setBlock(8, 3, 5, net.minecraft.world.level.block.Blocks.OAK_PLANKS);
        r = com.tmac2k.allclear.story.Shelter.check(h.getLevel(), inside);
        h.assertTrue(r.sealed(), "patched with dirt and planks it's sealed again");
        h.assertTrue(r.softWalls().size() == 1, "the dirt is the one soft wall (planks hold), got " + r.softWalls().size());
        h.succeed();
    }

    /**
     * A hunt pack never spawns inside the shelter the player shut themself into: a long sealed room (like the
     * Pilgrim's cockpit with its hatch closed) has open floor 14+ blocks from the player, which the tunnel
     * placement used to take. They spawn outside and have to get in.
     */
    @GameTest(template = PLATFORM, batch = "pack_sealed")
    public static void packNeverSpawnsInsideSealedRoom(GameTestHelper h) {
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        for (int x = 0; x <= 19; x++)
            for (int y = 0; y <= 3; y++)
                for (int z = 3; z <= 7; z++) {
                    boolean shell = x == 0 || x == 19 || y == 0 || y == 3 || z == 3 || z == 7;
                    h.setBlock(x, y, z, shell ? stone : net.minecraft.world.level.block.Blocks.AIR);
                }
        ServerPlayer p = survivor(h);
        var feet = h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 5));
        p.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        int spawned = com.tmac2k.allclear.story.StoryEvents.spawnPack(h.getLevel(), p, 3, true);
        var room = new net.minecraft.world.phys.AABB(h.absolutePos(new net.minecraft.core.BlockPos(1, 1, 4)).getCenter(),
                h.absolutePos(new net.minecraft.core.BlockPos(18, 2, 6)).getCenter()).inflate(0.6);
        int inside = h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, room).size();
        for (var r : h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, p.getBoundingBox().inflate(64))) r.discard();
        remove(h, p);
        h.assertTrue(spawned > 0, "the pack should still spawn (outside)");
        h.assertTrue(inside == 0, inside + " of " + spawned + " Restless spawned inside the sealed room");
        h.succeed();
    }

    /**
     * Someone the Restless hunt, shut in the box. A freed crew member stands in for the player: the
     * test helper's mock player always counts as creative, and the melee goal drops creative targets.
     */
    private static com.tmac2k.allclear.entity.CrewEntity quarry(GameTestHelper h) {
        var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), 5, 1, 5);
        crew.setNoAi(true);
        return crew;
    }

    /** 1.4: a Restless hunting someone inside a dirt hut claws its way in. */
    @GameTest(template = PLATFORM, batch = "claw_dirt", timeoutTicks = 500)
    public static void restlessClawsThroughDirt(GameTestHelper h) {
        h.setNight();
        box(h, net.minecraft.world.level.block.Blocks.DIRT);
        var crew = quarry(h);
        var r = h.spawn(com.tmac2k.allclear.registry.ModEntities.RESTLESS.get(), 10, 1, 5);
        r.setTarget(crew);
        h.succeedWhen(() -> {
            int dirt = 0;
            for (int x = 2; x <= 8; x++) for (int y = 1; y <= 5; y++) for (int z = 2; z <= 8; z++)
                if (h.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).is(net.minecraft.world.level.block.Blocks.DIRT)) dirt++;
            h.assertTrue(dirt < countShell(), "the Restless hasn't dug into the hut yet (target " + r.getTarget() + ")");
        });
    }

    /** 1.4: the same Restless can't get through stone, and breaks nothing trying. */
    @GameTest(template = PLATFORM, batch = "claw_stone", timeoutTicks = 300)
    public static void restlessCantClawStone(GameTestHelper h) {
        h.setNight();
        box(h, net.minecraft.world.level.block.Blocks.STONE);
        var crew = quarry(h);
        var r = h.spawn(com.tmac2k.allclear.registry.ModEntities.RESTLESS.get(), 10, 1, 5);
        r.setTarget(crew);
        h.runAfterDelay(250, () -> {
            int stone = 0;
            for (int x = 2; x <= 8; x++) for (int y = 1; y <= 5; y++) for (int z = 2; z <= 8; z++)
                if (h.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).is(net.minecraft.world.level.block.Blocks.STONE)) stone++;
            h.assertTrue(stone == countShell(), "a stone wall was broken: " + stone + " of " + countShell());
            h.succeed();
        });
    }

    private static int countShell() {
        int n = 0;
        for (int x = 2; x <= 8; x++) for (int y = 1; y <= 5; y++) for (int z = 2; z <= 8; z++)
            if (x == 2 || x == 8 || z == 2 || z == 8 || y == 5) n++;
        return n;
    }

    /** 1.6: a quiet day brings three Restless on night one, a loud one up to six. */
    @GameTest(template = PLATFORM, batch = "noise")
    public static void dayNoiseSizesNightOne(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        try {
            h.assertTrue(com.tmac2k.allclear.story.Noise.nightOnePack(p) == 3, "a silent day brings three");
            com.tmac2k.allclear.story.Noise.add(p, com.tmac2k.allclear.story.Noise.PER_EXTRA * 2);
            h.assertTrue(com.tmac2k.allclear.story.Noise.nightOnePack(p) == 5, "noise adds Restless");
            com.tmac2k.allclear.story.Noise.add(p, 10_000);
            h.assertTrue(com.tmac2k.allclear.story.Noise.nightOnePack(p) == 6, "never more than six on night one");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    /** 1.9: the Packleader is tough, and when it dies the pack nearby drops the hunt. */
    @GameTest(template = PLATFORM, batch = "packleader", timeoutTicks = 100)
    public static void packleaderDeathScattersThePack(GameTestHelper h) {
        h.setNight();
        var leader = h.spawn(com.tmac2k.allclear.registry.StoryItems.PACKLEADER.get(), 6, 1, 6);
        var follower = h.spawn(com.tmac2k.allclear.registry.ModEntities.RESTLESS.get(), 9, 1, 6);
        var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), 2, 1, 2);
        crew.setNoAi(true);
        h.assertTrue(leader.getMaxHealth() >= 70, "the Packleader should have 70 health, has " + leader.getMaxHealth());
        follower.setTarget(crew);
        leader.hurt(h.getLevel().damageSources().generic(), 1000F);
        h.runAfterDelay(2, () -> {
            h.assertTrue(!leader.isAlive(), "the Packleader should be dead");
            h.assertTrue(follower.getTarget() == null, "the pack should break off the hunt when the Packleader dies");
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- stage 2: the reveal

    /**
     * 2.3: the first report. The settlers nearby stop and turn, the nearest one's face opens, and when
     * STEWARD has finished speaking they go back to their day, the reveal is recorded, the first
     * mission objective is done and chapter 3 opens.
     */
    @GameTest(template = PLATFORM, batch = "reveal", timeoutTicks = 2600)
    public static void firstReportRevealsSteward(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int chapterBefore = state.getChapter(), actBefore = state.getAct();
        state.setChapter(2);
        var near = h.spawn(com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get(), 4, 1, 4);
        var far = h.spawn(com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get(), 9, 1, 9);
        ServerPlayer p = survivor(h);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 1, 3.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        com.tmac2k.allclear.story.Welcome.firstReport(p, h.absolutePos(new net.minecraft.core.BlockPos(3, 1, 3)));
        h.runAfterDelay(200, () -> {
            h.assertTrue(near.isFaceOpen(), "the nearest settler's face should be open while STEWARD speaks");
            h.assertTrue(near.isNoAi() && far.isNoAi(), "every settler nearby should stop and watch");
        });
        h.runAfterDelay(2400, () -> {   // the mock player never ticks, so the scene waits out its thought queue
            try {
                h.assertTrue(Story.has(p, "the_reveal"), "the reveal should be recorded");
                h.assertTrue(Story.has(p, "mission_confirm"), "the first report confirms the all-clear (mission objective 1)");
                h.assertTrue(state.getChapter() == 3, "chapter 3 should open, got " + state.getChapter());
                h.assertTrue(!near.isFaceOpen() && !near.isNoAi(), "the settler should go back to its day");
                h.succeed();
            } finally {
                state.setChapter(chapterBefore);
                state.setAct(actBefore);
                remove(h, p);
            }
        });
    }

    // ---------------------------------------------------------------- stage 3: the mining base

    /**
     * 3.3: the survey beacon sees a chest and a furnace as storage and smelting (no drill or power in
     * this test world), and the first beacon a player places brings STEWARD's cache and two settlers.
     */
    @GameTest(template = PLATFORM, batch = "beacon", timeoutTicks = 800)
    public static void surveyBeaconBringsStewardsHelp(GameTestHelper h) {
        // A stone pad to stand the base on.
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
        var beacon = new net.minecraft.core.BlockPos(6, 2, 6);
        h.setBlock(beacon, com.tmac2k.allclear.registry.StoryItems.SURVEY_BEACON.get());
        h.setBlock(9, 2, 6, net.minecraft.world.level.block.Blocks.FURNACE);
        var above = new net.minecraft.core.BlockPos(6, 13, 6);   // 11 up: "within 12 blocks" is up and down too
        h.setBlock(above, net.minecraft.world.level.block.Blocks.BARREL);
        h.assertTrue(com.tmac2k.allclear.story.MiningBase.scan(h.getLevel(), h.absolutePos(beacon)).storage(), "a barrel 11 blocks up counts");
        h.setBlock(above, net.minecraft.world.level.block.Blocks.AIR);
        var status = com.tmac2k.allclear.story.MiningBase.scan(h.getLevel(), h.absolutePos(beacon));
        h.assertTrue(status.smelting() && !status.drill() && !status.power(), "furnace is smelting, nothing else yet: " + status);
        ServerPlayer p = survivor(h);
        com.tmac2k.allclear.story.MiningBase.onBeaconPlaced(p, h.absolutePos(beacon));
        h.runAfterDelay(700, () -> {
            try {
                var s = com.tmac2k.allclear.story.MiningBase.scan(h.getLevel(), h.absolutePos(beacon));
                StringBuilder seen = new StringBuilder();
                for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    var g = com.tmac2k.allclear.story.MiningBase.ground(h.getLevel(), h.absolutePos(beacon).relative(d, 4));
                    seen.append(d).append(" ").append(h.relativePos(g).toShortString()).append(" ").append(h.getLevel().getBlockState(g)).append("; ");
                }
                h.assertTrue(s.storage(), "STEWARD's cache should stand beside the beacon: " + seen);
                int settlers = h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class,
                        new net.minecraft.world.phys.AABB(h.absolutePos(beacon)).inflate(8)).size();
                h.assertTrue(settlers == 2, "two settlers should come to help, found " + settlers);
                h.assertTrue(Story.has(p, "steward_cache") && Story.has(p, "base_settlers"), "both beats recorded");
                h.succeed();
            } finally {
                remove(h, p);
            }
        });
    }

    /** Quit seconds after placing the first beacon: nothing comes while away, and STEWARD's help comes once they're back at it. */
    @GameTest(template = PLATFORM, batch = "beacon_back", timeoutTicks = 1200)
    public static void helpMissedByLeavingComesBackAtTheBeacon(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
        var beacon = new net.minecraft.core.BlockPos(6, 2, 6);
        h.setBlock(beacon, com.tmac2k.allclear.registry.StoryItems.SURVEY_BEACON.get());
        var at = h.absolutePos(beacon);
        var box = new net.minecraft.world.phys.AABB(at).inflate(8);
        ServerPlayer first = survivor(h);
        first.moveTo(at.getX() + 2.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        com.tmac2k.allclear.story.MiningBase.onBeaconPlaced(first, at);
        h.runAfterDelay(20, () -> remove(h, first));
        h.runAfterDelay(260, () -> {
            h.assertTrue(!com.tmac2k.allclear.story.MiningBase.scan(h.getLevel(), at).storage(), "nothing comes for a player who has left");
            ServerPlayer back = survivor(h);
            back.moveTo(at.getX() + 2.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
            Story.award(back, "beacon_placed");   // as their save remembers
            h.runAfterDelay(800, () -> {
                try {
                    h.assertTrue(Story.has(back, "steward_cache") && com.tmac2k.allclear.story.MiningBase.scan(h.getLevel(), at).storage(), "the cache comes");
                    int settlers = h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, box).size();
                    h.assertTrue(Story.has(back, "base_settlers") && settlers == 2, "and two settlers, once: " + settlers);
                    h.succeed();
                } finally {
                    remove(h, back);
                }
            });
        });
    }

    // ---------------------------------------------------------------- stage 4: the quiet Earth

    /** 4.2: an illager arrives as a Restless; an evoker as a Packleader. No living humans. */
    @GameTest(template = PLATFORM, batch = "recast", timeoutTicks = 60)
    public static void illagersArriveAsRestless(GameTestHelper h) {
        h.spawn(net.minecraft.world.entity.EntityType.PILLAGER, 4, 1, 4);
        h.spawn(net.minecraft.world.entity.EntityType.EVOKER, 8, 1, 8);
        h.succeedWhen(() -> {
            var box = new net.minecraft.world.phys.AABB(h.absolutePos(new net.minecraft.core.BlockPos(6, 1, 6))).inflate(10);
            h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.AbstractIllager.class, box).isEmpty(), "illagers still present");
            h.assertTrue(h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.PackleaderEntity.class, box).size() == 1, "the evoker should be a Packleader");
            h.assertTrue(h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, box).size() == 2, "two Restless in all");
        });
    }

    /** 4.5: a skeleton out of the dark stays a Shell; one from a spawner is still recast as a Restless. */
    @GameTest(template = PLATFORM, batch = "recast", timeoutTicks = 60)
    public static void shellsStayButSpawnerSkeletonsAreRecast(GameTestHelper h) {
        var level = h.getLevel();
        java.util.function.BiConsumer<net.minecraft.world.entity.MobSpawnType, net.minecraft.core.BlockPos> spawn = (type, rel) -> {
            var s = net.minecraft.world.entity.EntityType.SKELETON.create(level);
            var at = h.absolutePos(rel);
            s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            s.setNoAi(true);
            // The way real spawns go: through NeoForge's hook, which fires FinalizeSpawnEvent.
            net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(s, level, level.getCurrentDifficultyAt(at), type, null);
            level.addFreshEntity(s);
        };
        spawn.accept(net.minecraft.world.entity.MobSpawnType.NATURAL, new net.minecraft.core.BlockPos(3, 1, 3));
        spawn.accept(net.minecraft.world.entity.MobSpawnType.SPAWNER, new net.minecraft.core.BlockPos(9, 1, 9));
        h.succeedWhen(() -> {
            var box = new net.minecraft.world.phys.AABB(h.absolutePos(new net.minecraft.core.BlockPos(6, 1, 6))).inflate(10);
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.monster.Skeleton.class, box).size() == 1, "the natural skeleton should stay a Shell");
            h.assertTrue(level.getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, box).size() == 1, "the spawner skeleton should be a Restless");
        });
    }

    /** 4.6: holding the Vigilite lens makes nearby Restless glow. */
    @GameTest(template = PLATFORM, batch = "lens")
    public static void lensShowsTheRestless(GameTestHelper h) {
        h.setNight();
        var r = h.spawn(com.tmac2k.allclear.registry.ModEntities.RESTLESS.get(), 8, 1, 8);
        r.setNoAi(true);
        ServerPlayer p = survivor(h);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 1, 3.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        try {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.StoryItems.VIGILITE_LENS.get()));
            com.tmac2k.allclear.story.QuietEarth.lens(p, h.getLevel());
            h.assertTrue(r.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "the Restless should glow");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    /** 4.7: the Choir's heart heals the ring; breaking it breaks the ring. */
    @GameTest(template = PLATFORM, batch = "choir")
    public static void breakingTheHeartBreaksTheChoir(GameTestHelper h) {
        var heart = new net.minecraft.core.BlockPos(6, 2, 6);
        h.setBlock(heart, com.tmac2k.allclear.registry.StoryItems.VIGILITE_HEART.get());
        var r = h.spawn(com.tmac2k.allclear.registry.ModEntities.RESTLESS.get(), 8, 2, 6);
        r.getPersistentData().putBoolean("allclear_choir", true);
        var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), 2, 2, 2);
        crew.setNoAi(true);
        r.setTarget(crew);
        com.tmac2k.allclear.story.QuietEarth.choirPulse(h.getLevel(), h.absolutePos(heart));
        h.assertTrue(r.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), "the heart should heal the ring");
        ServerPlayer p = survivor(h);
        try {
            com.tmac2k.allclear.story.QuietEarth.choirBroken(h.getLevel(), h.absolutePos(heart), p);
            h.assertTrue(r.getTarget() == null, "the ring should break off");
            h.assertTrue(r.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "and be weakened");
            h.assertTrue(Story.has(p, "choir_broken"), "the Choir quest completes");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    // ---------------------------------------------------------------- stage 6: Keystone

    /** 6.2: the Custodian is a heavy guard, not anyone's golem: it doesn't defend players and doesn't despawn. */
    @GameTest(template = PLATFORM, batch = "custodian")
    public static void custodianIsAHeavyGuard(GameTestHelper h) {
        var c = h.spawn(com.tmac2k.allclear.registry.StoryItems.CUSTODIAN.get(), 6, 2, 6);
        h.assertTrue(c.getMaxHealth() >= com.tmac2k.allclear.entity.CustodianEntity.HEALTH, "the Custodian should have its full health, has " + c.getMaxHealth());
        // One out of an older save, half dead: today's numbers, and still half dead.
        var hp = net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;
        var hit = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
        c.getAttribute(hp).setBaseValue(160);
        c.getAttribute(hit).setBaseValue(12);
        c.setHealth(80);
        var saved = c.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        for (int again = 0; again < 2; again++) {
            c.load(saved);
            h.assertTrue(c.getMaxHealth() == com.tmac2k.allclear.entity.CustodianEntity.HEALTH && Math.abs(c.getHealth() - c.getMaxHealth() / 2) < 0.5F,
                    "an old one is brought up to date as hurt as it was, got " + c.getHealth() + " of " + c.getMaxHealth());
            h.assertTrue(c.getAttributeBaseValue(hit) == com.tmac2k.allclear.entity.CustodianEntity.SLAM_DAMAGE, "and hits as hard, got " + c.getAttributeBaseValue(hit));
            saved = c.saveWithoutId(new net.minecraft.nbt.CompoundTag());   // and once is enough
        }
        h.assertTrue(!c.isPlayerCreated(), "nobody built it");
        h.assertTrue(!c.removeWhenFarAway(1000), "it never despawns");
        h.assertTrue(c.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal),
                "it has no village to wander");
        h.succeed();
    }

    // ---------------------------------------------------------------- persona critique: fear that lasts

    /** H2: soft walls go in seconds, wood takes a long while, stone never; claw-proof story blocks never. */
    @GameTest(template = PLATFORM, batch = "claw_rules")
    public static void clawTimesScaleWithHardness(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3));
        var dirt = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        var planks = net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState();
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        h.assertTrue(com.tmac2k.allclear.story.Shelter.clawable(level, at, dirt) && com.tmac2k.allclear.story.Shelter.clawTicks(level, at, dirt) <= 70, "dirt goes fast");
        h.assertTrue(com.tmac2k.allclear.story.Shelter.clawable(level, at, planks) && com.tmac2k.allclear.story.Shelter.clawTicks(level, at, planks) >= 400, "wood holds a while");
        h.assertTrue(!com.tmac2k.allclear.story.Shelter.clawable(level, at, stone), "stone holds");
        h.assertTrue(!com.tmac2k.allclear.story.Shelter.clawable(level, at, com.tmac2k.allclear.registry.ModBlocks.HOLOGRAM_LAND.get().defaultBlockState()),
                "the map room hologram is claw-proof");
        h.succeed();
    }

    /** Owner, Dec 21: no Restless breaks a pipe, cable, belt or shaft, however soft. The mods are checked when they're loaded. */
    @GameTest(template = PLATFORM, batch = "claw_rules")
    public static void pipesAreClawProof(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3));
        int checked = 0;
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
            if (!java.util.Set.of("pipez", "oritech", "mekanism", "refinedstorage", "ae2", "powah").contains(id.getNamespace())
                    || !id.getPath().matches(".*(pipe|cable|_transporter|pressurized_tube).*")) continue;
            h.assertTrue(!com.tmac2k.allclear.story.Shelter.clawable(level, at, block.defaultBlockState()), id + " can be clawed through");
            checked++;
        }
        AllClear.LOGGER.info("[TEST] {} pipes and cables checked claw-proof", checked);
        h.succeed();
    }

    /** H13: only a real grave (pot, turned earth, headstone) draws mourners. */
    @GameTest(template = PLATFORM, batch = "grave_rule")
    public static void onlyRealGravesDrawMourners(GameTestHelper h) {
        h.setBlock(4, 2, 4, net.minecraft.world.level.block.Blocks.DECORATED_POT);
        h.assertTrue(!com.tmac2k.allclear.entity.ai.MournGoal.isGrave(h.getLevel(), h.absolutePos(new net.minecraft.core.BlockPos(4, 2, 4))), "a bare pot isn't a grave");
        h.setBlock(4, 1, 4, net.minecraft.world.level.block.Blocks.COARSE_DIRT);
        h.setBlock(4, 2, 3, net.minecraft.world.level.block.Blocks.COBBLESTONE_WALL);
        h.assertTrue(com.tmac2k.allclear.entity.ai.MournGoal.isGrave(h.getLevel(), h.absolutePos(new net.minecraft.core.BlockPos(4, 2, 4))), "pot, earth and headstone is");
        h.succeed();
    }

    /** H7, H11: the Listener is blind; an ordinary Restless sees far less in the dark than in the light. */
    @GameTest(template = PLATFORM, batch = "sight_rules")
    public static void sightDependsOnLightAndTheListenerIsBlind(GameTestHelper h) {
        var listener = h.spawn(com.tmac2k.allclear.registry.StoryItems.LISTENER.get(), 2, 2, 2);
        var restless = h.spawn(com.tmac2k.allclear.registry.ModEntities.RESTLESS.get(), 4, 2, 4);
        var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), 6, 2, 6);
        h.assertTrue(listener.sightRange(crew) < 2, "the Listener can't see");
        h.assertTrue(restless.sightRange(crew) >= 8 && restless.sightRange(crew) <= 24, "sight between 8 and 24, got " + restless.sightRange(crew));
        h.succeed();
    }

    // ---------------------------------------------------------------- stage 7: our own voice

    /** 7.1: the relay counts its antenna and knows when it's too low (this arena is far below y 100). */
    @GameTest(template = PLATFORM, batch = "relay")
    public static void relayChecksItsSite(GameTestHelper h) {
        var relay = new net.minecraft.core.BlockPos(6, 2, 6);
        h.setBlock(relay, com.tmac2k.allclear.registry.StoryItems.RELAY.get());
        for (int i = 1; i <= 6; i++) h.setBlock(relay.above(i), net.minecraft.world.level.block.Blocks.LIGHTNING_ROD);
        var site = com.tmac2k.allclear.story.OwnVoice.check(h.getLevel(), h.absolutePos(relay));
        h.assertTrue(site.antenna() == 6, "six lightning rods make the antenna, counted " + site.antenna());
        h.assertTrue(!site.high() && !site.ok(), "a relay at y " + h.absolutePos(relay).getY() + " is too low");
        h.succeed();
    }

    /**
     * 7.2: reports move Marian's launch readiness: the truth pulls it down, "all is well" pushes it up,
     * and completing a mission objective pushes it up too.
     */
    @GameTest(template = PLATFORM, batch = "readiness")
    public static void reportsMoveLaunchReadiness(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getReadiness(), chapter = state.getChapter(), act = state.getAct();
        ServerPlayer p = survivor(h);
        var relay = new net.minecraft.core.BlockPos(6, 2, 6);
        h.setBlock(relay, com.tmac2k.allclear.registry.StoryItems.RELAY.get());
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 2, 6.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        try {
            state.setChapter(6);
            state.setReadiness(50);
            h.assertTrue(!com.tmac2k.allclear.story.OwnVoice.report(p, "warn"), "no report before Marian has answered");
            Story.award(p, "marian_contact");
            h.assertTrue(!com.tmac2k.allclear.story.OwnVoice.report(p, "warn"), "no report without standing at the relay");
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            h.assertTrue(com.tmac2k.allclear.story.OwnVoice.report(p, "warn"), "the warning should go out");
            h.assertTrue(state.getReadiness() == 38, "the truth pulls readiness down 25, and STEWARD claws back 13 at once: 38, got " + state.getReadiness());
            h.assertTrue(Story.has(p, "report_sent") && Story.has(p, "report_warned"), "both recorded");
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            h.assertTrue(!com.tmac2k.allclear.story.OwnVoice.report(p, "hold"), "one report per chapter");
            com.tmac2k.allclear.story.StoryEventsTestAccess.clearLastReport(p);
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            h.assertTrue(com.tmac2k.allclear.story.OwnVoice.report(p, "well"), "all is well goes out too");
            h.assertTrue(state.getReadiness() == 53, "all is well pushes it to 53, got " + state.getReadiness());
            state.forgetOnce("mission_power");
            Story.award(p, "mission_power");
            h.assertTrue(state.getReadiness() == 63, "a mission objective adds 10, got " + state.getReadiness());
            h.succeed();
        } finally {
            state.setReadiness(before);
            state.setChapter(chapter);
            state.setAct(act);
            remove(h, p);
        }
    }

    /**
     * Review round 3: The Last Report needs a real report after ARGUS. A report already sent this
     * chapter mustn't block it, and it's recorded as report_free only once STEWARD can't forge it.
     */
    @GameTest(template = PLATFORM, batch = "lastreport")
    public static void lastReportAfterArgus(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int before = state.getReadiness(), chapter = state.getChapter(), act = state.getAct();
        boolean argusWas = state.has("argus_down");
        ServerPlayer p = survivor(h);
        var relay = new net.minecraft.core.BlockPos(6, 2, 6);
        h.setBlock(relay, com.tmac2k.allclear.registry.StoryItems.RELAY.get());
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 2, 6.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        try {
            state.setChapter(8);
            state.setReadiness(50);
            state.forgetOnce("argus_down");
            Story.award(p, "marian_contact");
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            h.assertTrue(com.tmac2k.allclear.story.OwnVoice.report(p, "hold"), "a report before ARGUS goes out");
            h.assertTrue(!Story.has(p, "report_free"), "STEWARD can still forge it: not free");
            state.firstTime("argus_down");
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            h.assertTrue(com.tmac2k.allclear.story.OwnVoice.report(p, "warn"), "after ARGUS one more report is due, same chapter or not");
            h.assertTrue(Story.has(p, "report_free"), "the honest report is recorded");
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            h.assertTrue(!com.tmac2k.allclear.story.OwnVoice.report(p, "well"), "and then it's one per chapter again");
            h.succeed();
        } finally {
            if (!argusWas) state.forgetOnce("argus_down");
            state.setReadiness(before);
            state.setChapter(chapter);
            state.setAct(act);
            remove(h, p);
        }
    }

    /** V10: a shipment takes the sample at once, pays at once, and only once a day. */
    @GameTest(template = PLATFORM, batch = "shipment")
    public static void shipmentsPayAtOnceOnceADay(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int chapter = state.getChapter(), act = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(6);
            Story.award(p, "marian_contact");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.item.ItemStack(com.tmac2k.allclear.registry.StoryItems.CRADLIUM_BLOCK_ITEM.get(), 2));
            var relay = h.absolutePos(new net.minecraft.core.BlockPos(6, 2, 6));
            h.assertTrue(com.tmac2k.allclear.story.StoryEventsTestAccess.ship(p, relay), "the first shipment goes");
            h.assertTrue(p.getMainHandItem().getCount() == 1, "one block used");
            h.assertTrue(Story.has(p, "shipment_sent"), "recorded");
            com.tmac2k.allclear.story.StoryEventsTestAccess.ship(p, relay);
            h.assertTrue(p.getMainHandItem().getCount() == 1, "not twice in a day");
            h.succeed();
        } finally {
            state.setChapter(chapter);
            state.setAct(act);
            remove(h, p);
        }
    }

    /** Critique fix: a missed night one (offline, another dimension) never blocks sleep for good. */
    @GameTest(template = PLATFORM, batch = "sleep_lock")
    public static void missedNightOneNeverBlocksSleep(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        try {
            long sunset = com.tmac2k.allclear.story.StoryEvents.SUNSET;
            h.assertTrue(com.tmac2k.allclear.story.StoryEventsTestAccess.nightOneBlocks(p, 2, null, 2 * 24000L + sunset + 100),
                    "the wake day after sunset is night one");
            h.assertTrue(!com.tmac2k.allclear.story.StoryEventsTestAccess.nightOneBlocks(p, 2, null, 5 * 24000L + sunset + 100),
                    "days later, with dusk never recorded, sleep is allowed");
            h.assertTrue(!com.tmac2k.allclear.story.StoryEventsTestAccess.nightOneBlocks(p, 2, 2L, 3 * 24000L + sunset + 100),
                    "the night after the dusk day is not night one");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    /** Critique fix: endings only in chapter 9; the forged-alloy flag (not the item) opens destroy. */
    @GameTest(template = PLATFORM, batch = "ending_gate")
    public static void endingsNeedChapterNineAndForgedAlloys(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int chapter = state.getChapter(), act = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(7);
            Story.award(p, "keystone_used");
            Story.award(p, "forged_mandate");
            h.assertTrue(com.tmac2k.allclear.story.Endings.available(p, "destroy"), "Mandate forged once keeps destroy open, Keystone or not");
            h.assertTrue(!com.tmac2k.allclear.story.EndingsTestAccess.canChoose(p, "destroy"), "no ending before chapter 9");
            h.succeed();
        } finally {
            state.setChapter(chapter);
            state.setAct(act);
            remove(h, p);
        }
    }

    /** Critique fix: the last defence counts only real deaths; a member that's just gone missing still stands. */
    @GameTest(template = PLATFORM, batch = "defence_missing", timeoutTicks = 200)
    public static void lastDefenceCountsOnlyRealKills(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
        AllClearState state = AllClearState.get(h.getLevel());
        ServerPlayer p = survivor(h);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 2, 6.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        Story.award(p, "forged_mandate");
        com.tmac2k.allclear.story.Endings.choose(p, "destroy");
        var squad = h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(16));
        h.assertTrue(squad.size() >= com.tmac2k.allclear.story.Endings.WAVE, "STEWARD should defend itself, a wave at a time");
        // Removed without dying (as an unloaded chunk would look): no credit.
        squad.forEach(f -> f.discard());
        h.runAfterDelay(120, () -> {
            try {
                h.assertTrue(!state.isStewardDestroyed(), "missing defenders aren't dead ones");
                com.tmac2k.allclear.story.Endings.choose(p, "destroy");
                h.assertTrue(h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(16)).isEmpty(),
                        "a second order doesn't spawn a second defence");
                h.succeed();
            } finally {
                p.getPersistentData().remove("allclear_defence"); p.getPersistentData().remove("allclear_fight_ending"); p.getPersistentData().remove("allclear_next_wave");
                state.setStewardDestroyed(false);
                remove(h, p);
            }
        });
    }

    /** Stay and fight (id "fight") goes through STEWARD's defence too, not straight to its ending. */
    @GameTest(template = PLATFORM, batch = "defence_fight", timeoutTicks = 60)
    public static void stayAndFightIsDefended(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
        ServerPlayer p = survivor(h);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 2, 6.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        try {
            com.tmac2k.allclear.story.Endings.choose(p, "fight");
            h.assertTrue(p.getPersistentData().contains("allclear_defence"), "Stay and fight skipped STEWARD's defence");
            h.assertTrue(!Story.has(p, "ending_fight"), "the ending played before the fight");
        } finally {
            for (var f : h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(24))) f.discard();
            p.getPersistentData().remove("allclear_defence"); p.getPersistentData().remove("allclear_fight_ending"); p.getPersistentData().remove("allclear_next_wave");
            remove(h, p);
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- stage 8: the facility

    /** 8.2: freeing the first crew member brings the Likeness: hostile, wearing the player's name and gear. */
    @GameTest(template = PLATFORM, batch = "likeness")
    public static void firstPodBringsTheLikeness(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
        ServerPlayer p = survivor(h);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 2.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
        var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), 3, 2, 3);
        try {
            com.tmac2k.allclear.story.Facility.onCrewFreed(p, crew);
            var found = h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(20),
                    f -> f.getPersistentData().getBoolean("allclear_likeness"));
            h.assertTrue(found.size() == 1, "the Likeness should come, found " + found.size());
            var l = found.get(0);
            h.assertTrue(l.getRole() == com.tmac2k.allclear.entity.FacsimileEntity.Role.SQUAD, "it's hostile");
            h.assertTrue(l.getName().getString().equals(p.getName().getString()), "it wears the player's name");
            h.assertTrue(l.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.IRON_HELMET), "and their helmet");
            h.assertTrue(Story.has(p, "crew_freed"), "the pod quest completes");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    // ---------------------------------------------------------------- stage 10: the endings

    /** 10.4: endings are earned: amend is always there; destroy needs Mandate; choosing records the ending. */
    @GameTest(template = PLATFORM, batch = "ending_amend")
    public static void endingsAreEarned(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        try {
            h.assertTrue(!com.tmac2k.allclear.story.Endings.available(p, "amend"), "the true ending is the hard one");
            h.assertTrue(!com.tmac2k.allclear.story.Endings.available(p, "destroy"), "destroying STEWARD needs Mandate");
            h.assertTrue(!com.tmac2k.allclear.story.Endings.available(p, "leave"), "leaving needs the truth told and Earth left once");
            Story.award(p, "forged_mandate");
            h.assertTrue(com.tmac2k.allclear.story.Endings.available(p, "destroy"), "with Mandate forged it's open");
            Story.award(p, "crew_all");
            Story.award(p, "report_warned");
            Story.award(p, "directive_read");
            h.assertTrue(com.tmac2k.allclear.story.Endings.available(p, "amend"), "with the crew home, the truth told and the memo read, it opens");
            com.tmac2k.allclear.story.Endings.choose(p, "amend");
            h.assertTrue(com.tmac2k.allclear.story.Hearing.running(p), "Amend opens with the hearing (C10)");
            com.tmac2k.allclear.story.Hearing.abort(p);
            com.tmac2k.allclear.story.Endings.play(p, "amend");   // what the hearing ends in
            h.assertTrue(Story.has(p, "ending_amend") && com.tmac2k.allclear.story.Endings.ended(p), "the ending is recorded");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    /** D: the arena maps the hall's cells to the world and back in every orientation, and knows who's inside. */
    @GameTest(template = PLATFORM, batch = "arena")
    public static void arenaFindsTheHallInEveryRotation(GameTestHelper h) {
        var hall = com.tmac2k.allclear.worldgen.design.Facility.HEX_HALL;
        h.assertTrue(hall.x0() == com.tmac2k.allclear.worldgen.design.StewardArena.X0 && hall.x1() == com.tmac2k.allclear.worldgen.design.StewardArena.X1
                && hall.z0() == com.tmac2k.allclear.worldgen.design.StewardArena.Z0 && hall.z1() == com.tmac2k.allclear.worldgen.design.StewardArena.Z1,
                "the arena's box is the hex hall's");
        ServerPlayer p = survivor(h);
        try {
            var origin = h.absolutePos(new net.minecraft.core.BlockPos(6, 1, 6));
            for (var r : net.minecraft.world.level.block.Rotation.values()) {
                var a = new com.tmac2k.allclear.story.Arena(origin, r);
                for (int[] c : new int[][] {{-34, 0, 18}, {5, 27, 33}, {-13, 6, 32}, {0, 0, 17}}) {
                    var w = a.world(c[0], c[1], c[2]);
                    h.assertTrue(a.local(w).equals(new net.minecraft.core.BlockPos(c[0], c[1], c[2])), r + ": local undoes world at " + c[0] + "," + c[2]);
                }
                var in = a.world(-14, 1, 25);
                p.moveTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 0F, 0F);
                h.assertTrue(a.contains(p), r + ": a player in the hall is inside");
                var door = a.world(0, 1, com.tmac2k.allclear.worldgen.design.StewardArena.SEAL_Z);
                p.moveTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5, 0F, 0F);
                h.assertTrue(!a.contains(p), r + ": a player in the doorway is outside");
            }
            h.assertTrue(!com.tmac2k.allclear.story.Arena.sealed(p), "nothing sealed without a fight");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    private static void clearArena(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
    }

    /** D: in STEWARD's fight a crew member goes down instead of dying, and gets up healed when it ends. */
    @GameTest(template = PLATFORM, batch = "crew_fight")
    public static void fightingCrewGoDownNotDie(GameTestHelper h) {
        clearArena(h);
        ServerPlayer p = survivor(h);
        try {
            var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), new net.minecraft.world.phys.Vec3(6.5, 2, 6.5));
            crew.joinFight(p);
            h.assertTrue(crew.isStanding(), "a crew member who joins the fight is standing in it");
            crew.hurt(h.getLevel().damageSources().generic(), 100F);
            h.assertTrue(crew.isAlive() && crew.isDowned(), "a killing blow puts them down, not dead");
            h.assertTrue(crew.getHealth() >= 1F, "down with health left");
            float hp = crew.getHealth();
            crew.hurt(h.getLevel().damageSources().generic(), 5F);
            h.assertTrue(crew.getHealth() == hp, "no one hits a crew member who's down");
            crew.leaveFight();
            h.assertTrue(!crew.isFighting() && !crew.isDowned() && crew.getHealth() == crew.getMaxHealth(), "up and healed when the fight ends");
            crew.invulnerableTime = 0;
            crew.hurt(h.getLevel().damageSources().generic(), 100F);
            h.assertTrue(crew.isAlive() && crew.getHealth() >= 1F, "outside the fight a killing blow leaves them on 1 health, not dead");
            crew.kill();
            h.assertTrue(!crew.isAlive(), "/kill still removes a crew member");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    /** D: a fighting crew member goes for a squad Facsimile and lands a blow. */
    @GameTest(template = PLATFORM, batch = "crew_fight", timeoutTicks = 200)
    public static void fightingCrewHitTheSquad(GameTestHelper h) {
        clearArena(h);
        ServerPlayer p = survivor(h);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 2.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), new net.minecraft.world.phys.Vec3(3.5, 2, 3.5));
        crew.joinFight(p);
        var f = h.spawn(com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get(), new net.minecraft.world.phys.Vec3(8.5, 2, 8.5));
        f.setRole(com.tmac2k.allclear.entity.FacsimileEntity.Role.SQUAD);
        f.setNoAi(true);
        h.succeedWhen(() -> {
            h.assertTrue(f.getHealth() < f.getMaxHealth(), "the crew haven't hit the Facsimile yet");
            remove(h, p);
        });
    }

    /** D: phase 2 calls the crew near you into the fight; the fight's end stands them down and sends stand-ins home. */
    @GameTest(template = PLATFORM, batch = "crew_fight")
    public static void rallyCallsTheCrewAndTheEndReleasesThem(GameTestHelper h) {
        clearArena(h);
        ServerPlayer p = survivor(h);
        try {
            var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 2, 6.5));
            p.moveTo(at.x, at.y, at.z, 0F, 0F);
            var crew = h.spawn(com.tmac2k.allclear.registry.ModEntities.CREW.get(), new net.minecraft.world.phys.Vec3(4.5, 2, 4.5));
            crew.setVariant(3);
            crew.setCrewState(com.tmac2k.allclear.entity.CrewEntity.State.FOLLOWING);
            int came = StewardFight.rally(p);
            h.assertTrue(came >= 1 && crew.isFighting(), "the crew member near you joins the fight");
            h.assertTrue(StewardFight.crew(p).contains(crew), "the fight knows who's fighting beside you");
            StewardFight.end(p);
            h.assertTrue(!crew.isFighting() && crew.isAlive(), "the end stands the crew down");
            var box = p.getBoundingBox().inflate(StewardFight.CREW_CALL);
            h.assertTrue(h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.CrewEntity.class, box,
                    c -> c.isAlive() && c.getPersistentData().contains(StewardFight.STAND_IN_TAG)).isEmpty(), "stand-ins go when the fight ends");
            h.succeed();
        } finally {
            remove(h, p);
        }
    }

    /** 10.2: destroying STEWARD means getting through its last defence; then every Facsimile goes dark. */
    @GameTest(template = PLATFORM, batch = "ending_destroy", timeoutTicks = 200)
    public static void destroyingStewardNeedsTheLastDefenceDown(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.AIR);
        }
        AllClearState state = AllClearState.get(h.getLevel());
        ServerPlayer p = survivor(h);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(6.5, 2, 6.5));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        Story.award(p, "forged_mandate");
        com.tmac2k.allclear.story.Endings.choose(p, "destroy");
        var squad = h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(16));
        h.assertTrue(squad.size() >= com.tmac2k.allclear.story.Endings.WAVE, "STEWARD should defend itself, " + squad.size() + " defenders");
        h.assertTrue(!state.isStewardDestroyed(), "not yet");
        squad.forEach(f -> f.kill());
        // A wave comes once the last is beaten; bring the rest in now and put them down too.
        for (int w = 0; w < com.tmac2k.allclear.story.Endings.SQUAD_TOTAL; w++) {
            com.tmac2k.allclear.story.Endings.spawnWave(p);
            h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, p.getBoundingBox().inflate(16)).forEach(f -> f.kill());
        }
        h.runAfterDelay(120, () -> {
            try {
                h.assertTrue(state.isStewardDestroyed(), "with the defence down, STEWARD goes dark");
                h.assertTrue(Story.has(p, "ending_destroy"), "the ending is recorded");
                h.succeed();
            } finally {
                state.setStewardDestroyed(false);
                remove(h, p);
            }
        });
    }

    /** 10.4: if launch readiness reaches the top after chapter 6, Marian launches: too late. */
    @GameTest(template = PLATFORM, batch = "ending_too_late")
    public static void tooLateWhenReadinessPeaks(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int chapter = state.getChapter(), act = state.getAct(), readiness = state.getReadiness();
        ServerPlayer p = survivor(h);
        try {
            state.forgetOnce("warned_90");
            state.forgetOnce("launched");
            state.setChapter(6);
            state.setReadiness(85);
            Story.award(p, "marian_contact");
            var relay = new net.minecraft.core.BlockPos(6, 2, 6);
            h.setBlock(relay, com.tmac2k.allclear.registry.StoryItems.RELAY.get());
            var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 2, 6.5));
            p.moveTo(at.x, at.y, at.z, 0F, 0F);
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            com.tmac2k.allclear.story.OwnVoice.report(p, "well");
            h.assertTrue(!Story.has(p, "ending_too_late") && state.getReadiness() == 99,
                    "a jump past 90 stops at 99 with Marian's warning first, got " + state.getReadiness());
            com.tmac2k.allclear.story.StoryEventsTestAccess.openOffer(p, h.absolutePos(relay));
            com.tmac2k.allclear.story.OwnVoice.report(p, "well");   // the warning re-opened a report
            h.assertTrue(Story.has(p, "ending_too_late"), "after the warning, readiness 100: they launch");
            h.assertTrue(state.has("launched"), "the launch is recorded for the world");
            // The launch is a world event, not an ending (fun review r1, P0-2).
            h.assertFalse(com.tmac2k.allclear.story.Endings.ended(p), "the launch shouldn't end the player's story");
            h.assertTrue(com.tmac2k.allclear.story.RestlessScaling.milestone(h.getLevel()) == 7, "the Restless should be a step stronger after the launch");
            Story.award(p, "report_warned");
            Story.award(p, "left_earth");
            h.assertFalse(com.tmac2k.allclear.story.Endings.available(p, "leave"), "Leave closes once Marian has launched");
            boolean setVesper = state.firstTime("forged_vesper");
            h.assertTrue(com.tmac2k.allclear.story.Endings.available(p, "fight"), "the other endings stay open");
            if (setVesper) state.forgetOnce("forged_vesper");
            h.succeed();
        } finally {
            state.forgetOnce("warned_90");
            state.forgetOnce("launched");
            state.setChapter(chapter);
            state.setAct(act);
            state.setReadiness(readiness);
            remove(h, p);
        }
    }

    /** Builds a two-row lattice wall and starts the fight for a survivor standing before it, with this ending. */
    private static ServerPlayer wallFight(GameTestHelper h, String ending) {
        var node = com.tmac2k.allclear.registry.ModBlocks.STEWARD_HEX_NODE.get();
        for (int y = 2; y <= 4; y += 2)
            for (int x = 0; x <= 14; x++)
                h.setBlock(new net.minecraft.core.BlockPos(x, y, 6), x % 2 == 0 ? net.minecraft.world.level.block.Blocks.SEA_LANTERN : node);
        ServerPlayer p = survivor(h);
        net.minecraft.core.BlockPos feet = h.absolutePos(new net.minecraft.core.BlockPos(7, 1, 3));
        p.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        p.getPersistentData().putString("allclear_fight_ending", ending);
        h.assertTrue(StewardFight.start(p, 10), "a lattice wall near should start phase 1");
        return p;
    }

    /** The Custodian winds up before its blow lands, so it can be dodged. */
    @GameTest(template = PLATFORM, batch = "custodian_tell", timeoutTicks = 100)
    public static void custodianWindsUpBeforeItStrikes(GameTestHelper h) {
        var cust = h.spawn(com.tmac2k.allclear.registry.StoryItems.CUSTODIAN.get(), new net.minecraft.core.BlockPos(4, 2, 4));
        var victim = h.spawn(net.minecraft.world.entity.EntityType.VILLAGER, new net.minecraft.core.BlockPos(5, 2, 4));
        float before = victim.getHealth();
        cust.doHurtTarget(victim);
        h.assertTrue(cust.windingUp(), "it rears back first");
        h.assertTrue(victim.getHealth() == before, "nothing lands at once");
        h.runAfterDelay(com.tmac2k.allclear.entity.CustodianEntity.WINDUP + 5, () -> {
            h.assertTrue(!cust.windingUp(), "the wind-up ends");
            h.assertTrue(!victim.isAlive() || victim.getHealth() < before, "the slam lands on whoever stayed");
            h.succeed();
        });
    }

    /** Music (docs/music-design.md): the fight's phases go out as cues, an unchanged cue isn't re-sent, the end clears it. */
    @GameTest(template = PLATFORM, batch = "music_cues")
    public static void stewardFightCuesItsScore(GameTestHelper h) {
        ServerPlayer p = wallFight(h, "destroy");
        try {
            com.tmac2k.allclear.story.MusicCues.refresh(p);
            h.assertTrue(com.tmac2k.allclear.story.MusicCues.last(p)[1] == 1, "phase 1 cues Directive I");
            int sent = com.tmac2k.allclear.story.MusicCues.sent(p);
            com.tmac2k.allclear.story.MusicCues.refresh(p);
            h.assertTrue(com.tmac2k.allclear.story.MusicCues.sent(p) == sent, "an unchanged cue isn't sent again");
            wallAndLikenesses(h, p);
            com.tmac2k.allclear.story.MusicCues.refresh(p);
            h.assertTrue(com.tmac2k.allclear.story.MusicCues.last(p)[1] == 3, "phase 3 cues Directive III");
            h.assertTrue(com.tmac2k.allclear.story.MusicCues.sent(p) >= sent + 2, "phases 2 and 3 each sent a cue");
            StewardFight.end(p);
            h.assertTrue(com.tmac2k.allclear.story.MusicCues.last(p)[1] == 0, "the end of the fight clears the score");
            com.tmac2k.allclear.story.MusicCues.ending(p, false);
            int[] end = com.tmac2k.allclear.story.MusicCues.last(p);
            h.assertTrue(com.tmac2k.allclear.story.MusicContext.ending(end[2]) == com.tmac2k.allclear.story.MusicContext.ENDING, "an ending cues its score");
        } finally { endWallFight(h, p); }
        h.succeed();
    }

    /** A full-charge blow: the fight's spam guard forgets the last one first. */
    private static boolean blow(ServerPlayer p, net.minecraft.core.BlockPos at) {
        StewardFight.rest(p);
        return StewardFight.strike(p, at);
    }

    /** No click-spam, a death resets the wall, the overload needs you alive. */
    @GameTest(template = PLATFORM, batch = "steward_rules")
    public static void stewardFightResetsAndResistsSpam(GameTestHelper h) {
        ServerPlayer p = wallFight(h, "destroy");
        try {
            net.minecraft.core.BlockPos lit = null;
            for (int y = 2; y <= 4; y += 2) for (int x = 1; x <= 13; x += 2)
                if (lit == null && h.getBlockState(new net.minecraft.core.BlockPos(x, y, 6)).is(StewardFight.LIT_NODE)) lit = h.absolutePos(new net.minecraft.core.BlockPos(x, y, 6));
            h.assertTrue(lit != null, "a node is lit");
            blow(p, lit);
            StewardFight.strike(p, lit);   // same tick: swallowed
            h.assertTrue(p.getPersistentData().getCompound("allclear_steward_fight").getInt("hits") == 1, "a second blow in the same instant doesn't count");
            for (int k = 0; k < StewardFight.hitsNeeded(p); k++) blow(p, lit);
            h.assertTrue(h.getLevel().getBlockState(lit).is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE), "the node goes out");
            StewardFight.reset(p);
            h.assertTrue(!StewardFight.active(p), "a reset drops the fight");
            h.assertTrue(h.getLevel().getBlockState(lit).is(com.tmac2k.allclear.registry.ModBlocks.STEWARD_HEX_NODE.get()), "a reset puts the dead node back in the wall");
            h.assertTrue(StewardFight.start(p, 10), "and a new fight finds all six nodes again");
            wallAndLikenesses(h, p);
            var d = p.getPersistentData().getCompound("allclear_steward_fight");
            d.putFloat("core", 1F);
            d.putLong("overload", 1);
            p.setHealth(0F);
            StewardFight.step(p);
            p.setHealth(p.getMaxHealth());
            h.assertTrue(!StewardFight.done(p) && StewardFight.coreHealth(p) > 1F, "an overload that runs out while you're dead doesn't end STEWARD");
        } finally { endWallFight(h, p); }
        h.succeed();
    }

    private static void endWallFight(GameTestHelper h, ServerPlayer p) {
        StewardFight.end(p);
        p.getPersistentData().remove("allclear_fight_ending");
        remove(h, p);
    }

    /** Phase 1 by melee, then phase 2's Likenesses killed; leaves the fight at the start of phase 3. */
    private static void wallAndLikenesses(GameTestHelper h, ServerPlayer p) {
        java.util.Set<Long> struck = new java.util.HashSet<>();
        for (int n = 0; n < StewardFight.NODES; n++) {
            net.minecraft.core.BlockPos lit = null;
            for (int y = 2; y <= 4; y += 2) for (int x = 1; x <= 13; x += 2)
                if (lit == null && h.getBlockState(new net.minecraft.core.BlockPos(x, y, 6)).is(StewardFight.LIT_NODE)) lit = h.absolutePos(new net.minecraft.core.BlockPos(x, y, 6));
            h.assertTrue(lit != null, "one node should be lit (node " + n + ")");
            h.assertTrue(struck.add(lit.asLong()), "a broken node never lights again");
            for (int k = 0; k < StewardFight.hitsNeeded(p); k++) h.assertTrue(blow(p, lit), "strikes on the lit node count");
            h.assertTrue(h.getLevel().getBlockState(lit).is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE), "five strikes put a node out");
        }
        h.assertTrue(StewardFight.down(p) == StewardFight.NODES, "all six down");
        h.assertTrue(StewardFight.style(p).equals("melee"), "all melee strikes standing still read as melee, got " + StewardFight.style(p));
        var likes = StewardFight.likenesses(p);
        h.assertTrue(StewardFight.phase(p) == 2 && likes.size() == StewardFight.LIKENESSES, "phase 2 brings three Likenesses, got " + likes.size());
        h.assertTrue(likes.get(0).getMaxHealth() == StewardFight.LIKENESS_HP * StewardFight.scale(p) && likes.get(0).getMainHandItem().is(net.minecraft.world.item.Items.IRON_SWORD), "a melee player meets sword-carrying Likenesses with 100 hp");
        for (var f : likes) f.kill();
        h.assertTrue(!StewardFight.done(p), "not won at the end of phase 2");
        StewardFight.step(p);
        h.assertTrue(StewardFight.phase(p) == 3, "phase 3 follows the Likenesses");
    }


    /** Destroy: nodes, Likenesses, the core and its overload; floor pulses and styles. */
    @GameTest(template = PLATFORM, batch = "steward_wall")
    public static void stewardWallNodesBreak(GameTestHelper h) {
        ServerPlayer p = wallFight(h, "destroy");
        try {
            wallAndLikenesses(h, p);
            h.assertTrue(StewardFight.style(10, 20, 30).equals("ranged"), "more arrows than blows is ranged");
            h.assertTrue(StewardFight.hitsFor(1) == StewardFight.HITS && StewardFight.hitsFor(3) == StewardFight.HITS + 4, "each extra player adds two strikes a node");
            h.assertTrue(StewardFight.strikers(p).get(0) == p, "the owner is always a striker");
            h.assertTrue(StewardFight.style(30, 0, 400).equals("mobile"), "lots of running between blows is mobile");
            h.assertTrue(StewardFight.scale(1) == 1F && Math.abs(StewardFight.scale(3) - 1.7F) < 1e-4, "each extra player adds 35%");
            h.assertTrue(StewardFight.coreScale(1) == 1F && Math.abs(StewardFight.coreScale(3) - 1.4F) < 1e-4, "each extra player adds 20% to the core");
            var core = StewardFight.core(p);
            h.assertTrue(h.getLevel().getBlockState(core).is(net.minecraft.world.level.block.Blocks.BEACON), "the core shows");
            int blows = 0;
            while (p.getPersistentData().getCompound("allclear_steward_fight").getLong("overload") == 0 && blows < 500) { blow(p, core); blows++; }
            h.assertTrue(blows > 50 && blows < 500, "the core takes many capped blows to overload, took " + blows);
            float hp = StewardFight.coreHealth(p);
            blow(p, core);
            h.assertTrue(StewardFight.coreHealth(p) == hp && !StewardFight.done(p), "the overload can't be hurt, only survived");
            p.getPersistentData().getCompound("allclear_steward_fight").putLong("overload", 1);
            StewardFight.step(p);
            h.assertTrue(StewardFight.done(p), "surviving the overload wins Destroy");
            StewardFight.strikeFloor(h.getLevel(), java.util.List.of(p.position()), java.util.List.of(p));
            h.assertTrue(p.getDeltaMovement().y > 0.5, "a floor pulse under you throws you up");
        } finally { endWallFight(h, p); }
        h.succeed();
    }

    /** Stay and fight: the socket's three ring cycles; a missed charge ejects and relights the ring. */
    @GameTest(template = PLATFORM, batch = "steward_socket")
    public static void stewardSocketHoldsOverThreeCycles(GameTestHelper h) {
        ServerPlayer p = wallFight(h, "fight");
        try {
            wallAndLikenesses(h, p);
            h.assertTrue(h.getLevel().getBlockState(StewardFight.core(p)).is(net.minecraft.world.level.block.Blocks.LODESTONE), "the socket shows");
            h.assertTrue(p.getPersistentData().getCompound("allclear_steward_fight").getInt("ring") == 0, "no ring before the Vesper is seated");
            StewardFight.seat(p);
            // Let the charge run out once: the ring relights, nothing won.
            p.getPersistentData().getCompound("allclear_steward_fight").putLong("eject", 1);
            StewardFight.step(p);
            h.assertTrue(StewardFight.phase(p) == 3 && p.getPersistentData().getCompound("allclear_steward_fight").getInt("cycle") == 0, "an ejection costs the cycle");
            for (int c = 0; c < StewardFight.CYCLES; c++) {
                java.util.List<net.minecraft.core.BlockPos> lit = new java.util.ArrayList<>();
                for (int y = 2; y <= 4; y += 2) for (int x = 1; x <= 13; x += 2) {
                    var at = h.absolutePos(new net.minecraft.core.BlockPos(x, y, 6));
                    if (h.getLevel().getBlockState(at).is(StewardFight.LIT_NODE)) lit.add(at);
                }
                h.assertTrue(lit.size() == StewardFight.RING, "each cycle lights a ring of three, got " + lit.size());
                for (var at : lit) for (int k = 0; k < StewardFight.RING_HITS; k++) h.assertTrue(blow(p, at), "ring strikes count");
            }
            h.assertTrue(StewardFight.done(p), "three cycles hold STEWARD");
            h.assertTrue(h.getLevel().getBlockState(StewardFight.core(p)).is(net.minecraft.world.level.block.Blocks.CRYING_OBSIDIAN), "the socket is sealed");
        } finally { endWallFight(h, p); }
        h.succeed();
    }

    /** Review fixes: a teammate's blows count toward the owner's fight; only arrows count as shots, spaced out. */
    @GameTest(template = PLATFORM, batch = "steward_team")
    public static void stewardTeammatesAndShotsCount(GameTestHelper h) {
        ServerPlayer p = wallFight(h, "destroy");
        ServerPlayer mate = survivor(h);
        try {
            net.minecraft.core.BlockPos feet = h.absolutePos(new net.minecraft.core.BlockPos(5, 1, 3));
            mate.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
            net.minecraft.core.BlockPos lit = null;
            for (int y = 2; y <= 4; y += 2) for (int x = 1; x <= 13; x += 2)
                if (lit == null && h.getBlockState(new net.minecraft.core.BlockPos(x, y, 6)).is(StewardFight.LIT_NODE)) lit = h.absolutePos(new net.minecraft.core.BlockPos(x, y, 6));
            h.assertTrue(lit != null, "a node is lit");
            h.assertTrue(StewardFight.owner(h.getLevel(), lit) == p, "the lit node belongs to the fighter's fight");
            h.assertTrue(!StewardFight.active(mate) && blow(mate, lit), "a teammate's blow on the lit node is taken");
            var d = p.getPersistentData().getCompound("allclear_steward_fight");
            h.assertTrue(d.getInt("hits") == 1, "and counts toward the owner's fight, got " + d.getInt("hits"));
            // Shots: one counts, a second within the gap is swallowed.
            StewardFight.rest(mate);
            h.assertTrue(StewardFight.strike(mate, lit, true, 1F), "an arrow on the lit node counts");
            StewardFight.strike(mate, lit, true, 1F);
            h.assertTrue(d.getInt("hits") == 2, "a second arrow inside the gap doesn't, got " + d.getInt("hits"));
            var arrow = new net.minecraft.world.entity.projectile.Arrow(net.minecraft.world.entity.EntityType.ARROW, h.getLevel());
            var snowball = new net.minecraft.world.entity.projectile.Snowball(net.minecraft.world.entity.EntityType.SNOWBALL, h.getLevel());
            h.assertTrue(StewardFight.countsAsShot(arrow) && !StewardFight.countsAsShot(snowball), "arrows count, snowballs don't");
            h.assertTrue(StewardFight.shotPower(new net.minecraft.world.phys.Vec3(0, 0, 3)) == 1F
                    && StewardFight.shotPower(new net.minecraft.world.phys.Vec3(0, 0, 0.6)) < 0.25F, "a weak shot hits the core weakly");
            h.assertTrue(StewardFight.likenessArmour(0)[1] == net.minecraft.world.item.Items.IRON_CHESTPLATE
                    && StewardFight.likenessArmour(20)[1] == net.minecraft.world.item.Items.DIAMOND_CHESTPLATE
                    && StewardFight.likenessArmour(24)[1] == net.minecraft.world.item.Items.NETHERITE_CHESTPLATE, "Likeness armour follows yours by value");
        } finally {
            remove(h, mate);
            endWallFight(h, p);
        }
        h.succeed();
    }

    /** Review fix: a bolt breaks on cover between the core and the player, and lands in the open. */
    @GameTest(template = PLATFORM, batch = "steward_cover")
    public static void stewardBoltBreaksOnCover(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        try {
            h.setBlock(new net.minecraft.core.BlockPos(7, 2, 8), net.minecraft.world.level.block.Blocks.BEACON);
            net.minecraft.core.BlockPos core = h.absolutePos(new net.minecraft.core.BlockPos(7, 2, 8));
            net.minecraft.core.BlockPos feet = h.absolutePos(new net.minecraft.core.BlockPos(7, 1, 3));
            p.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
            var target = p.position().add(0, 1, 0);
            h.setBlock(new net.minecraft.core.BlockPos(7, 2, 5), net.minecraft.world.level.block.Blocks.STONE);
            h.assertFalse(StewardFight.land(h.getLevel(), core, target, p, StewardFight.BOLT_DAMAGE), "a bolt breaks on cover");
            h.setBlock(new net.minecraft.core.BlockPos(7, 2, 5), net.minecraft.world.level.block.Blocks.AIR);
            h.assertTrue(StewardFight.land(h.getLevel(), core, target, p, StewardFight.BOLT_DAMAGE), "in the open the bolt lands");
        } finally { remove(h, p); }
        h.succeed();
    }

    // ---------------------------------------------------------------- stage 11: sound

    /** 11.1: the recall tone plays note by note, never two motifs at once, and the big turns pick their variant. */
    @GameTest(template = PLATFORM, batch = "motif", timeoutTicks = 200)
    public static void recallMotifPlaysNoteByNote(GameTestHelper h) {
        h.assertTrue(com.tmac2k.allclear.story.Motif.forEvent("the_reveal") == com.tmac2k.allclear.story.Motif.Variant.WRONG, "the reveal plays it wrong");
        h.assertTrue(com.tmac2k.allclear.story.Motif.forEvent("marian_contact") == com.tmac2k.allclear.story.Motif.Variant.WARM, "Marian plays it warm");
        h.assertTrue(com.tmac2k.allclear.story.Motif.forEvent("ending_cure") == null, "endings play their motif with the title, not the event");
        h.assertTrue(com.tmac2k.allclear.story.Motif.forEvent("ending_too_late") == null, "too late plays its motif with the title, not the event");
        h.assertTrue(com.tmac2k.allclear.story.Motif.forEvent("mission_link") == null, "missions keep their toast");
        ServerPlayer p = survivor(h);
        var recall = com.tmac2k.allclear.story.Motif.Variant.RECALL;
        int before = com.tmac2k.allclear.story.Motif.heard(p);
        h.assertTrue(com.tmac2k.allclear.story.Motif.play(p, recall), "the motif should play");
        h.assertTrue(com.tmac2k.allclear.story.Motif.heard(p) - before == 1, "only the first note at once");
        h.assertTrue(!com.tmac2k.allclear.story.Motif.play(p, com.tmac2k.allclear.story.Motif.Variant.WRONG), "a second motif waits its turn");
        h.runAfterDelay(recall.length() + 2, () -> {
            try {
                int heard = com.tmac2k.allclear.story.Motif.heard(p) - before;
                h.assertTrue(heard == recall.notes(), "all " + recall.notes() + " notes should have played, heard " + heard);
                h.succeed();
            } finally {
                remove(h, p);
            }
        });
    }

    /** 11.1: each book chapter has its own bed; outdoors a player hears one, indoors nothing. */
    @GameTest(template = PLATFORM, batch = "ambience")
    public static void chapterAmbienceFitsTheChapter(GameTestHelper h) {
        var r = net.minecraft.util.RandomSource.create(7);
        for (int i = 0; i < 20; i++) {
            var one = com.tmac2k.allclear.story.Ambience.bedFor(1, i % 2 == 0, false, r);
            h.assertTrue(one == com.tmac2k.allclear.story.Ambience.Bed.WIND || one == com.tmac2k.allclear.story.Ambience.Bed.WIND_AND_CALL, "chapter 1 is wind, got " + one);
            h.assertTrue(i % 2 == 0 || one == com.tmac2k.allclear.story.Ambience.Bed.WIND, "Restless calls only at night");
            h.assertTrue(com.tmac2k.allclear.story.Ambience.bedFor(4, false, true, r) == com.tmac2k.allclear.story.Ambience.Bed.HUM, "chapter 2 hums at the base");
            var away = com.tmac2k.allclear.story.Ambience.bedFor(4, false, false, r);
            h.assertTrue(away != com.tmac2k.allclear.story.Ambience.Bed.HUM, "no hum away from the base");
            h.assertTrue(com.tmac2k.allclear.story.Ambience.bedFor(7, true, false, r) == com.tmac2k.allclear.story.Ambience.Bed.CYAN, "chapter 3 is the cyan tone at night");
        }
        AllClearState state = AllClearState.get(h.getLevel());
        int chapter = state.getChapter(), act = state.getAct();
        ServerPlayer p = survivor(h);
        try {
            state.setChapter(0);
            boolean sky = h.getLevel().canSeeSky(net.minecraft.core.BlockPos.containing(p.getEyePosition()));
            int before = com.tmac2k.allclear.story.Ambience.played(p);
            var bed = com.tmac2k.allclear.story.Ambience.play(p);
            if (sky) h.assertTrue(bed != null && com.tmac2k.allclear.story.Ambience.played(p) == before + 1, "outdoors in chapter 1 a bed plays, got " + bed);
            else h.assertTrue(bed == null || bed == com.tmac2k.allclear.story.Ambience.Bed.CALL, "under a roof only the far call plays, got " + bed);
            h.succeed();
        } finally {
            state.setChapter(chapter);
            state.setAct(act);
            remove(h, p);
        }
    }
}
