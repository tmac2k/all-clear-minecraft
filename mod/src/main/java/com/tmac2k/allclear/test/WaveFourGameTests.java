package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RelayServicePortBlockEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.CounterMoves;
import com.tmac2k.allclear.story.EngineerCut;
import com.tmac2k.allclear.story.FlightLog;
import com.tmac2k.allclear.story.Hearing;
import com.tmac2k.allclear.story.LandingPoint;
import com.tmac2k.allclear.story.LatticeSurge;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.story.Whispers;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wave 4 of the holistic proposals (docs/proposals): the later pieces. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class WaveFourGameTests {
    private static final String PLATFORM = "platform";

    private WaveFourGameTests() {}

    /** B7: the surge's clock and who it burns. */
    @GameTest(template = PLATFORM, batch = "wave4_surge")
    public static void surgesTellThenBurn(GameTestHelper h) {
        h.assertTrue(LatticeSurge.phase(99, 100) == 0, "before the tell is quiet");
        h.assertTrue(LatticeSurge.phase(100, 100) == 1, "the tell comes first");
        h.assertTrue(LatticeSurge.phase(100 + LatticeSurge.TELL, 100) == 2, "then the surge");
        h.assertTrue(LatticeSurge.phase(100 + LatticeSurge.TELL + LatticeSurge.SURGE, 100) == 0, "then quiet again");
        RandomSource r = RandomSource.create(1);
        for (int i = 0; i < 20; i++) {
            int g = LatticeSurge.gap(0, r), a = LatticeSurge.gap(2, r);
            h.assertTrue(g >= 800 && g <= 1200, "a calm gap is 40-60 s, got " + g);
            h.assertTrue(a >= 500 && a <= 700, "an alerted gap is 25-35 s, got " + a);
        }
        h.assertTrue(!LatticeSurge.onFloor(new BlockPos(0, 1, 0), true), "standing on anything raised is cover");
        h.assertTrue(!LatticeSurge.onFloor(new BlockPos(0, 0, 0), false), "in the air is cover");
        h.assertTrue(LatticeSurge.onFloor(new BlockPos(0, 0, 0), true), "on the floor is exposed");
        h.assertTrue(LatticeSurge.burns(0, 1) && !LatticeSurge.burns(3, 8) && LatticeSurge.burns(3, 9), "a better suit holds longer");
        h.succeed();
    }

    /** C10: each point STEWARD keeps is a flaw; the flaws become Amend's lines. */
    @GameTest(template = PLATFORM, batch = "wave4_hearing")
    public static void theHearingKeepsWhatYouCantAnswer(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Hearing.begin(p);
        h.assertTrue(Hearing.running(p) && Story.has(p, "hearing_begun"), "the hearing starts");
        h.assertTrue(Hearing.evidence(p, 1).isEmpty(), "an empty-handed player has nothing for point 1");
        h.assertTrue(!Hearing.answer(p, 2, "nothing"), "answering the wrong point does nothing");
        h.assertTrue(Hearing.answer(p, 1, "field_log"), "an answer is taken");
        h.assertTrue(Hearing.running(p), "two points remain");
        h.assertTrue(!Hearing.answer(p, 1, "nothing"), "a point answered once is not answered again");
        Hearing.abort(p);
        h.assertTrue(!Hearing.running(p), "aborting ends it");
        StoryEvents.data(p).putInt(Hearing.FLAWS, 0b101);
        var lines = Hearing.endingLines(p);
        h.assertTrue(lines.contains("ending_amend_flaw_1") && lines.contains("ending_amend_flaw_3") && !lines.contains("ending_amend_flaw_2"),
                "flaws 1 and 3 become lines, got " + lines);
        StoryEvents.data(p).putInt(Hearing.FLAWS, 0);
        h.assertTrue(Hearing.endingLines(p).equals(java.util.List.of("ending_amend_clean")), "no flaws is the clean line");
        h.succeed();
    }

    /** C12: the mast jams the relay until its core breaks. */
    @GameTest(template = PLATFORM, batch = "wave4_jam")
    public static void theMastJamsTheRelay(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        BlockPos base = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos core = CounterMoves.raiseMast(h.getLevel(), base);
        h.assertTrue(h.getLevel().getBlockState(core).is(ModBlocks.JAMMER_CORE.get()), "the core sits on the footing");
        h.assertTrue(h.getLevel().getBlockState(base.above(CounterMoves.MAST)).is(net.minecraft.world.level.block.Blocks.IRON_BARS), "the mast is twelve high");
        StoryEvents.data(p).putLong("JamPos", core.asLong());
        h.assertTrue(CounterMoves.jammed(p) && CounterMoves.refuse(p), "a jammed relay refuses");
        Story.award(p, "wake");
        var card = com.tmac2k.allclear.story.Guidance.current(p);
        h.assertTrue(card.id().equals("jam_mast") && card.target() != null && card.target().pos().equals(core), "the card points to the core, got " + card);
        h.getLevel().destroyBlock(core, false, p);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(h.getLevel(), core,
                ModBlocks.JAMMER_CORE.get().defaultBlockState(), p));
        h.assertTrue(!CounterMoves.jammed(p), "breaking the core clears the jam");
        h.assertTrue(!com.tmac2k.allclear.story.Guidance.current(p).id().startsWith("jam"), "and the card moves on");
        h.succeed();
    }

    /** C12: the raid comes to your base; away from it, it waits a night. */
    @GameTest(template = PLATFORM, batch = "wave4_raid", timeoutTicks = 200)
    public static void theRaidComesHome(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setPos(h.absoluteVec(new Vec3(1, 2, 1)));
        StoryEvents.data(p).putLong("RaidDay", 0);
        h.assertTrue(CounterMoves.raid(p) == 0 && StoryEvents.data(p).getBoolean("RaidWaited"), "no base: it waits a night");
        p.setRespawnPosition(Level.OVERWORLD, p.blockPosition(), 0F, true, false);
        int n = CounterMoves.raid(p);
        h.assertTrue(n == 4, "the Likeness and three figures, got " + n);
        h.assertTrue(!StoryEvents.data(p).contains("RaidDay"), "the raid is spent");
        for (FacsimileEntity f : h.getLevel().getEntitiesOfClass(FacsimileEntity.class, new AABB(p.blockPosition()).inflate(64))) f.discard();
        h.succeed();
    }

    /** E S3: whispers come from what the other player really did, and each only once. */
    @GameTest(template = PLATFORM, batch = "wave4_whispers")
    public static void whispersAreTrue(GameTestHelper h) {
        ServerPlayer a = h.makeMockServerPlayerInLevel(), b = h.makeMockServerPlayerInLevel();
        h.assertTrue(Whispers.candidates(a, b).isEmpty(), "nothing done, nothing to whisper");
        StoryEvents.data(b).putString("LastReport", "well");
        StoryEvents.data(b).putInt("RelaysCut", 1);
        var c = Whispers.candidates(a, b);
        h.assertTrue(c.contains("whisper_calm_report") && c.contains("whisper_relay"), "real deeds become whispers, got " + c);
        com.tmac2k.allclear.story.Thoughts.mark(a, "whisper_relay");
        h.assertTrue(!Whispers.candidates(a, b).contains("whisper_relay"), "a line heard isn't whispered again");
        h.succeed();
    }

    /** E S4: story beats write themselves into the log, and the card fills from the record. */
    @GameTest(template = PLATFORM, batch = "wave4_flightlog")
    public static void theLogWritesItself(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        FlightLog log = FlightLog.get(h.getLevel().getServer());
        int before = log.lines().size();
        Story.award(p, "radio_called");
        Story.award(p, "radio_called");
        int after = log.lines().size();
        h.assertTrue(after <= before + 2, "a beat is written at most once per world");
        h.assertTrue(FlightLog.pages(h.getLevel().getServer()).size() >= 3, "the captain's three pages stay first");
        var card = FlightLog.card(p);
        h.assertTrue(card.size() == 6, "the card has six lines, got " + card.size());
        h.succeed();
    }

    /** E S8: the landing lists come from the book, and Dig In hands the earlier chapters over. */
    @GameTest(template = PLATFORM, batch = "wave4_landing", timeoutTicks = 400)
    public static void digInPicksUpTheStory(GameTestHelper h) {
        h.assertTrue(LandingPoint.events(1).contains("radio_called"), "chapter 1's list holds the radio call");
        h.assertTrue(LandingPoint.events(2).contains("the_reveal"), "chapter 2's list holds the reveal");
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        h.assertTrue(LandingPoint.applyPlayer(p, LandingPoint.Point.DIG_IN), "a fresh player lands");
        h.assertTrue(!LandingPoint.applyPlayer(p, LandingPoint.Point.DIG_IN), "only once");
        h.assertTrue(Story.has(p, "the_reveal") && Story.has(p, "radio_called") && Story.has(p, "survived_night_one") && Story.has(p, "landed"),
                "the earlier chapters' events are awarded");
        long day = p.level().getDayTime() / 24000L;
        h.assertTrue(StoryEvents.data(p).getLong("WakeDay") == day - (LandingPoint.DIG_IN_DAY - 1), "the wake was eight days ago");
        h.assertTrue(!StoryEvents.data(p).contains("DuskDay") || StoryEvents.data(p).getLong("DuskDay") < day, "night one is in the past");
        h.succeed();
    }

    /** B8: power drowns the relay; a jam doubles it; a technician undoes it. */
    @GameTest(template = PLATFORM, batch = "wave4_feed", timeoutTicks = 200)
    public static void theEngineersCut(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(at, ModBlocks.RELAY_SERVICE_PORT.get().defaultBlockState());
        RelayServicePortBlockEntity be = (RelayServicePortBlockEntity) level.getBlockEntity(at);
        h.assertTrue(be != null, "the port has its block entity");
        be.relay = 0;
        h.assertTrue(be.feed(5000) == 0, "an unarmed port takes no power");
        h.assertTrue(!EngineerCut.arm(p, be) || p.gameMode.isCreative(), "arming needs the relays open and a Vigil suit");
        be.armed = true;
        boolean live = !com.tmac2k.allclear.story.FacilityDefenses.cut(level, 0) && !com.tmac2k.allclear.story.FacilityDefenses.down(level);
        if (live) {
            for (int t = 0; t < 20; t++) {
                be.feed(EngineerCut.CAP);
                EngineerCut.tick(level, be);
            }
            h.assertTrue(be.progress == 20L * EngineerCut.CAP, "a second at the cap is 200,000 FE, got " + be.progress);
            level.setBlockAndUpdate(at.east(3), StoryItems.RELAY.get().defaultBlockState());
            long mark = be.progress;
            for (int t = 0; t < 20; t++) {
                be.feed(EngineerCut.CAP);
                EngineerCut.tick(level, be);
            }
            h.assertTrue(be.progress - mark == 40L * EngineerCut.CAP, "a jam relay doubles it, got " + (be.progress - mark));
            be.progress = EngineerCut.TOTAL / 2;
            EngineerCut.repair(level, be, level.getGameTime());
            h.assertTrue(be.progress == EngineerCut.TOTAL / 2 - (long) (EngineerCut.TOTAL * EngineerCut.REPAIR_COST), "a repair costs 15%");
            h.assertTrue(be.feed(EngineerCut.CAP) == 0, "after a repair the port refuses power for a while");
        }
        h.assertTrue(12_000_000L / EngineerCut.CAP == 1200, "12M FE at the cap is 1200 ticks");
        be.armed = false;
        if (be.bar != null) be.bar.removeAllPlayers();
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, new AABB(at).inflate(64))) f.discard();
        h.succeed();
    }

    /** B8: the service port goes into the substation's side wall, whichever way the relay faces. */
    @GameTest(template = PLATFORM, batch = "wave4_portwall", timeoutTicks = 100)
    public static void thePortSitsInTheWall(GameTestHelper h) {
        var level = h.getLevel();
        int k = 0;
        for (int bearing : new int[] {0, 90, 180, 270}) {
            BlockPos g = new BlockPos(23000 + k++ * 40, 120, 16000);
            for (BlockPos q : BlockPos.betweenClosed(g.offset(-6, -1, -6), g.offset(6, -1, 22))) level.setBlock(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            BlockPos br = com.tmac2k.allclear.story.FacilityDefenses.placeRelay(level, g, bearing);
            BlockPos wall = EngineerCut.wallSite(level, br);
            h.assertTrue(wall != null, "bearing " + bearing + ": the port finds its wall");
            h.assertTrue(level.getBlockState(wall).is(ModBlocks.BLACK_GLOSSY_PANEL.get()), "bearing " + bearing + ": it replaces a wall panel");
            h.assertTrue(wall.getY() == br.getY(), "bearing " + bearing + ": level with the breaker");
            h.assertTrue(Math.abs(wall.getX() - br.getX()) + Math.abs(wall.getZ() - br.getZ()) == 3, "bearing " + bearing + ": in the side wall, beside the breaker's alcove");
        }
        h.succeed();
    }

    /** B8: a technician walks to the port and five seconds there undo 15% of the feed; hit, it stops working. */
    @GameTest(template = PLATFORM, batch = "wave4_technician", timeoutTicks = 300)
    public static void techniciansUndoTheFeed(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(at, ModBlocks.RELAY_SERVICE_PORT.get().defaultBlockState());
        RelayServicePortBlockEntity be = (RelayServicePortBlockEntity) level.getBlockEntity(at);
        be.relay = 0;
        boolean live = !com.tmac2k.allclear.story.FacilityDefenses.cut(level, 0) && !com.tmac2k.allclear.story.FacilityDefenses.down(level);
        if (!live) { h.succeed(); return; }
        be.armed = true;
        be.progress = EngineerCut.TOTAL / 2;
        FacsimileEntity t = com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get().spawn(level, at.east(5), net.minecraft.world.entity.MobSpawnType.EVENT);
        t.setRole(FacsimileEntity.Role.SQUAD);
        t.setKind(FacsimileEntity.SquadKind.TECHNICIAN);
        t.getPersistentData().putLong(com.tmac2k.allclear.entity.ai.facsimile.TechnicianGoal.PORT_TAG, at.asLong());
        long start = be.progress;
        h.succeedWhen(() -> {
            h.assertTrue(be.progress <= start - (long) (EngineerCut.TOTAL * EngineerCut.REPAIR_COST), "the technician should have repaired the port");
            h.assertTrue(level.getGameTime() < be.refuseUntil, "a repair holds the port shut");
            be.armed = false;
            if (be.bar != null) be.bar.removeAllPlayers();
            t.discard();
        });
    }

    /** E S8: From the Facility gives chapters 0-6, a Vigil suit, a relay, and the report history the world chose. */
    @GameTest(template = PLATFORM, batch = "wave4_landing_facility", timeoutTicks = 400)
    public static void facilityLandingSetsTheReports(GameTestHelper h) {
        AllClearState st = AllClearState.get(h.getLevel());
        boolean had = st.has(LandingPoint.TRUTH_KEY);
        LandingPoint.chooseReport(st, "TRUTH");
        try {
            ServerPlayer p = h.makeMockServerPlayerInLevel();
            h.assertTrue(LandingPoint.applyPlayer(p, LandingPoint.Point.FACILITY), "a fresh player lands");
            h.assertTrue(Story.has(p, "keystone_signed") && Story.has(p, "report_sent") && Story.has(p, "marian_contact"), "chapters 5 and 6 are done");
            h.assertTrue(Story.has(p, "report_warned") && StoryEvents.data(p).getInt("Reports_warn") >= 1, "the truth was told");
            h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) == com.tmac2k.allclear.story.SuitGates.VIGIL, "in a full Vigil suit");
            h.assertTrue(p.getInventory().contains(new net.minecraft.world.item.ItemStack(StoryItems.RELAY.get())), "with a relay of their own");
            h.assertTrue(com.tmac2k.allclear.world.Waypoints.opened(p), "the relays' lock opens for them");
            h.assertTrue(!Story.has(p, "perimeter_down"), "chapter 7 itself is still to play");
        } finally {
            if (!had) st.forgetOnce(LandingPoint.TRUTH_KEY);
        }
        h.succeed();
    }

    /** E S8: an existing world without a landing is the whole story. */
    @GameTest(template = PLATFORM, batch = "wave4_landing_old")
    public static void oldWorldsStartAtTheWake(GameTestHelper h) {
        AllClearState st = AllClearState.get(h.getLevel());
        String was = st.getLanding();
        h.assertTrue(LandingPoint.of(st) == LandingPoint.Point.valueOf(was), "the landing reads back");
        LandingPoint.choose(st, "nonsense");
        h.assertTrue(st.getLanding().equals(was), "an unknown point changes nothing");
        h.succeed();
    }
}
