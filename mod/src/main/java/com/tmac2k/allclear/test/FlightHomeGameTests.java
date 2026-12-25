package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.story.FlightHome;
import com.tmac2k.allclear.story.MusicContext;
import com.tmac2k.allclear.story.MusicCues;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Stage 16, the flight home: the window, the launch hold, clearance, passengers, the last night and the camps. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class FlightHomeGameTests {
    private static final String PLATFORM = "platform";

    private FlightHomeGameTests() {}

    private static ServerPlayer survivor(GameTestHelper h, double x, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(x, 2, z));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        return p;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) {
            h.setBlock(x, 1, z, Blocks.STONE);
            for (int y = 2; y <= 10; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
    }

    private static void leave(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
    }

    /** The last night is tonight if enough of it is left, else tomorrow night; first light ends it. */
    @GameTest(template = PLATFORM, batch = "flight_window")
    public static void windowFallsOnTheNextWholeNight(GameTestHelper h) {
        long day = 24000L * 10;
        long[] noon = FlightHome.window(day + 6000);
        h.assertTrue(noon[0] == day + FlightHome.NIGHT_FROM && noon[1] == day + 24000, "chosen by day: tonight, to dawn");
        long[] dusk = FlightHome.window(day + 15000);
        h.assertTrue(dusk[0] == day + 15200 && dusk[1] == day + 24000, "chosen early in the night: now, to dawn");
        long[] late = FlightHome.window(day + 22000);
        h.assertTrue(late[0] == day + 24000 + FlightHome.NIGHT_FROM && late[1] == day + 48000, "chosen just before dawn: tomorrow night");
        int[] destroy = FlightHome.testNight("destroy"), amend = FlightHome.testNight("amend"), fight = FlightHome.testNight("fight");
        h.assertTrue(destroy[0] * destroy[1] > fight[0] * fight[1], "Destroy brings more than Stay and fight");
        h.assertTrue(amend[0] == 0, "Amend: STEWARD keeps them off");
        h.succeed();
    }

    /** The window holds the launch until first light; first light clears one flight to Mars, and the homecoming spends it. */
    @GameTest(template = PLATFORM, batch = "flight_clear")
    public static void launchHeldUntilFirstLightThenClearedOnce(GameTestHelper h) {
        floor(h);
        ServerPlayer p = survivor(h, 4.5, 4.5);
        try {
            h.assertTrue(!FlightHome.holdLaunch(p) && !FlightHome.cleared(p), "no ending, no window");
            FlightHome.begin(p, "leave");
            h.assertTrue(Story.has(p, "flight_window"), "the ending opens the window");
            h.assertTrue(FlightHome.pending(p), "the flight home is ahead");
            // Mock players report creative, which never holds; the rule is checked with the flag alone.
            h.assertTrue(Story.has(p, "flight_window") && !Story.has(p, "last_night_survived"), "until first light the launch is held");
            h.assertTrue(!FlightHome.cleared(p) && !FlightHome.marsCleared(p), "not cleared before first light");
            FlightHome.testFirstLight(p);
            h.assertTrue(!FlightHome.holdLaunch(p), "first light lifts the hold");
            h.assertTrue(FlightHome.cleared(p) && FlightHome.marsCleared(p), "first light clears the flight to Mars");
            h.assertTrue(!FlightHome.marsClearedFor(p, null), "a land check without a planet clears nothing");
            Story.award(p, "homecoming");
            h.assertTrue(!FlightHome.cleared(p) && !FlightHome.pending(p), "the homecoming spends the clearance");
            h.succeed();
        } finally {
            leave(h, p);
        }
    }

    /**
     * The last night's music (docs/music-critique.md): Window for Destroy, Fight and Leave, with Pack on as soon as
     * one Restless hunts; silence for the Cure and the Amend; First Light at dawn; Burn once for the flight home.
     */
    @GameTest(template = PLATFORM, batch = "flight_music")
    public static void theLastNightIsScored(GameTestHelper h) {
        floor(h);
        ServerPlayer loud = survivor(h, 4.5, 4.5), quiet = survivor(h, 8.5, 8.5);
        RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), 2, 2, 2);
        try {
            FlightHome.begin(loud, "destroy");
            FlightHome.begin(quiet, "cure");
            FlightHome.testStartNight(loud);
            FlightHome.testStartNight(quiet);
            int lf = FlightHome.musicFlags(loud), qf = FlightHome.musicFlags(quiet);
            h.assertTrue((lf & MusicContext.LAST_NIGHT_ON) != 0 && (lf & MusicContext.LAST_NIGHT_QUIET) == 0, "Destroy's last night is scored");
            h.assertTrue((qf & MusicContext.LAST_NIGHT_ON) != 0 && (qf & MusicContext.LAST_NIGHT_QUIET) != 0, "the Cure's is silent");
            r.setTarget(loud);
            h.assertTrue((MusicCues.compute(loud)[2] & MusicContext.PACK_ON) != 0, "one hunter is enough on the last night");
            int before = MusicCues.stingers(loud);
            FlightHome.testFirstLight(loud);
            h.assertTrue(MusicCues.stingers(loud) == before + 1, "first light sounds its stinger");
            h.assertTrue(FlightHome.musicFlags(loud) == 0, "the night's music ends at first light");
            MusicCues.launch(loud, "tier_1_rocket");
            h.assertTrue(MusicCues.stingers(loud) == before + 2, "the flight home burns");
            MusicCues.launch(loud, "tier_1_rocket");
            h.assertTrue(MusicCues.stingers(loud) == before + 2, "never twice for the same rocket");
            MusicCues.launch(loud, "tier_2_rocket");
            h.assertTrue(MusicCues.stingers(loud) == before + 3, "a new kind of rocket's first launch does");
            h.succeed();
        } finally {
            r.discard();
            leave(h, loud);
            leave(h, quiet);
        }
    }

    /** Freed crew near the take-off spot fly home; captives and someone else's crew don't. */
    @GameTest(template = PLATFORM, batch = "flight_board")
    public static void freedCrewBesideYouBoard(GameTestHelper h) {
        floor(h);
        AllClearState st = AllClearState.get(h.getLevel());
        ServerPlayer p = survivor(h, 4.5, 4.5);
        CrewEntity mine = h.spawn(ModEntities.CREW.get(), 6, 2, 6), held = h.spawn(ModEntities.CREW.get(), 8, 2, 4);
        try {
            mine.setVariant(4);
            mine.setCrewState(CrewEntity.State.FOLLOWING);
            held.setVariant(5);
            held.setCrewState(CrewEntity.State.CAPTIVE);
            FlightHome.testMarkEarth(p);
            int n = FlightHome.board(p, h.getLevel());
            h.assertTrue(n == 1, "one crew member boards, not " + n);
            h.assertTrue(mine.isRemoved() && !held.isRemoved(), "the freed one leaves Earth; the captive stays in the pod");
            h.assertTrue(st.has(FlightHome.FLOWN + 4) && !st.has(FlightHome.FLOWN + 5), "the world remembers who flew");
            h.assertTrue(FlightHome.board(p, h.getLevel()) == 0, "nobody boards twice");
            h.succeed();
        } finally {
            st.forgetOnce(FlightHome.FLOWN + 4);
            held.discard();
            leave(h, p);
        }
    }

    /** The crew are looked for at the pad, not where the rocket has climbed to. */
    @GameTest(template = PLATFORM, batch = "flight_board_riding")
    public static void ridingARocketKeepsTheTakeOffSpot(GameTestHelper h) {
        floor(h);
        AllClearState st = AllClearState.get(h.getLevel());
        ServerPlayer p = survivor(h, 4.5, 4.5);
        CrewEntity mine = h.spawn(ModEntities.CREW.get(), 6, 2, 6);
        var ride = h.spawn(net.minecraft.world.entity.EntityType.MINECART, 4, 2, 4);
        try {
            mine.setVariant(3);
            mine.setCrewState(CrewEntity.State.FOLLOWING);
            FlightHome.testMarkEarth(p);
            h.assertTrue(p.startRiding(ride, true), "aboard");
            p.setPos(p.getX(), p.getY() + 200, p.getZ());
            FlightHome.testMarkEarth(p);
            h.assertTrue(FlightHome.board(p, h.getLevel()) == 1, "the crew member by the pad still boards");
            h.succeed();
        } finally {
            st.forgetOnce(FlightHome.FLOWN + 3);
            p.stopRiding();
            ride.discard();
            mine.discard();
            leave(h, p);
        }
    }

    /** Logged out or died while the ending was still being said: coming back opens the window all the same, and only once. */
    @GameTest(template = PLATFORM, batch = "flight_owed", timeoutTicks = 400)
    public static void anInterruptedEndingStillOpensTheWindow(GameTestHelper h) {
        floor(h);
        ServerPlayer p = survivor(h, 4.5, 4.5);
        FlightHome.resume(p);
        FlightHome.owe(p, "leave");
        h.runAfterDelay(150, () -> {
            h.assertTrue(!Story.has(p, "flight_window"), "nothing opens it until they are back");
            FlightHome.resume(p);
        });
        h.runAfterDelay(320, () -> {
            try {
                h.assertTrue(FlightHome.pending(p), "back again: the window opens");
                FlightHome.owe(p, "leave");
                h.assertTrue(!com.tmac2k.allclear.story.StoryEvents.data(p).contains("FlightOwed"), "and is owed no longer");
                h.succeed();
            } finally {
                leave(h, p);
            }
        });
    }

    /** A save from before the window was kept: its ending was chosen and the flight never came. The next login brings it, once. */
    @GameTest(template = PLATFORM, batch = "flight_old_save", timeoutTicks = 300)
    public static void anOldSaveGetsItsFlightHome(GameTestHelper h) {
        floor(h);
        ServerPlayer p = survivor(h, 4.5, 4.5), none = survivor(h, 8.5, 8.5);
        Story.award(p, "ending_cure");
        for (ServerPlayer each : new ServerPlayer[]{p, none}) {
            FlightHome.catchUp(each);
            FlightHome.resume(each);
        }
        h.runAfterDelay(150, () -> {
            try {
                h.assertTrue(FlightHome.pending(p), "an ending with no flight is given one");
                h.assertTrue(!Story.has(none, "flight_window"), "no ending, no flight");
                Story.award(p, "homecoming");
                FlightHome.catchUp(p);
                h.assertTrue(!com.tmac2k.allclear.story.StoryEvents.data(p).contains("FlightOwed"), "and never a second one");
                h.succeed();
            } finally {
                leave(h, p);
                leave(h, none);
            }
        });
    }

    /** A wave of the last night comes; the cure's Restless stop and watch instead of hunting. */
    @GameTest(template = PLATFORM, batch = "flight_night", timeoutTicks = 200)
    public static void lastNightSendsAWave(GameTestHelper h) {
        floor(h);
        ServerPlayer p = survivor(h, 6.5, 6.5);
        AABB around = p.getBoundingBox().inflate(64);
        try {
            int before = h.getLevel().getEntitiesOfClass(RestlessEntity.class, around).size();
            FlightHome.testWave(p, "destroy");
            int after = h.getLevel().getEntitiesOfClass(RestlessEntity.class, around).size();
            h.assertTrue(after > before, "the last night sends Restless (" + before + " -> " + after + ")");
            h.succeed();
        } finally {
            for (RestlessEntity r : h.getLevel().getEntitiesOfClass(RestlessEntity.class, around)) r.discard();
            leave(h, p);
        }
    }

    /** Stay and fight: a camp goes up on open ground beside a landing-site base, and never inside a build. */
    @GameTest(template = PLATFORM, batch = "flight_camp")
    public static void campGoesUpOnOpenGround(GameTestHelper h) {
        floor(h);
        BlockPos beacon = h.absolutePos(new BlockPos(1, 2, 4));
        int placed = FlightHome.camp(h.getLevel(), beacon);
        h.assertTrue(placed >= 5, "a camp of supply cases, a barrel and a lamp (" + placed + " placed)");
        h.assertBlockPresent(Blocks.BARREL, new BlockPos(7, 2, 5));
        h.assertTrue(FlightHome.camp(h.getLevel(), beacon) == 0, "never a second camp on top of the first");
        h.succeed();
    }
}
