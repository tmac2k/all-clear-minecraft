package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.RelayParts;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.RelayKit;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StewardOffer;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wave 2: STEWARD's Offer, the siege of the first mine (D1), and the relay in three parts (D2). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class StewardOfferGameTests {
    private static final String PLATFORM = "platform";

    private StewardOfferGameTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setPos(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        return p;
    }

    /** The siege is the next night after the beacon signs the base off; once per player, once per base. */
    @GameTest(template = PLATFORM, batch = "offer_schedule")
    public static void theSiegeComesTheNextNight(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos base = h.absolutePos(new BlockPos(2, 2, 2));
        StewardOffer.onLandingMarked(p, base);
        var d = StoryEvents.data(p);
        long now = h.getLevel().getDayTime(), day = now / 24000L;
        h.assertTrue(d.contains("OfferBase") && d.getLong("OfferBase") == base.asLong(), "no siege scheduled");
        h.assertTrue(d.getLong("OfferDay") == day + (now % 24000L >= StoryEvents.SUNSET ? 2 : 1), "the siege isn't the next night");
        ServerPlayer q = player(h);
        StewardOffer.onLandingMarked(q, base.offset(10, 0, 0));
        h.assertFalse(StoryEvents.data(q).contains("OfferBase"), "a second siege for a base already besieged");
        h.succeed();
    }

    /** No STEWARD, no offer. */
    @GameTest(template = PLATFORM, batch = "offer_no_steward")
    public static void noOfferWithStewardGone(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        boolean was = state.isStewardDestroyed();
        state.setStewardDestroyed(true);
        try {
            ServerPlayer p = player(h);
            StewardOffer.onLandingMarked(p, h.absolutePos(new BlockPos(2, 2, 2)).offset(500, 0, 0));
            h.assertFalse(StoryEvents.data(p).contains("OfferBase"), "a siege with STEWARD destroyed");
        } finally {
            state.setStewardDestroyed(was);
        }
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "offer_waves")
    public static void waveSizesAndTheCap(GameTestHelper h) {
        h.assertTrue(StewardOffer.waveSize(1, 1, StewardOffer.CAP) == 4, "wave one alone should be 4");
        h.assertTrue(StewardOffer.waveSize(2, 1, StewardOffer.CAP) == 5, "wave two alone should be 5");
        h.assertTrue(StewardOffer.waveSize(1, 3, StewardOffer.CAP) == 6, "wave one for three should be 6");
        h.assertTrue(StewardOffer.waveSize(2, 3, StewardOffer.CAP - 6) == 6, "wave two for three should be 6");
        h.assertTrue(StewardOffer.waveSize(2, 12, StewardOffer.CAP - 9) == 3, "the cap should hold at 12");
        h.succeed();
    }

    /** Accept: the siege breaks off and goes, one watcher on the roof, the base watched, readiness +8 once; kill it and the base is open. */
    @GameTest(template = PLATFORM, batch = "offer_accept", timeoutTicks = 400)
    public static void acceptingPostsAWatcher(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int readiness = state.getReadiness();
        state.setReadiness(20);
        ServerPlayer p = player(h);
        BlockPos rel = new BlockPos(2, 2, 2);
        BlockPos base = h.absolutePos(rel);
        var d = StoryEvents.data(p);
        d.putLong("OfferBase", base.asLong());
        d.putInt("OfferStage", 3);
        RestlessEntity r = ModEntities.RESTLESS.get().spawn(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4)), MobSpawnType.EVENT);
        r.getPersistentData().putBoolean(StewardOffer.SIEGE_TAG, true);
        h.assertTrue(StewardOffer.answer(p, "accept"), "the offer couldn't be accepted");
        h.assertFalse(StewardOffer.answer(p, "refuse"), "a second answer was taken");
        h.assertTrue(state.getReadiness() == 28, "readiness should move by 8, is " + state.getReadiness());
        h.assertTrue(StewardOffer.watched(h.getLevel(), base.offset(60, 0, 0), StewardOffer.PARTY), "the base isn't watched");
        h.assertFalse(StewardOffer.watched(h.getLevel(), base.offset(70, 0, 0), StewardOffer.PARTY), "watched too far out");
        h.assertTrue(Story.has(p, "steward_offer_accepted") && Story.has(p, "offer_answered"), "no answer events");
        var watchers = h.getLevel().getEntitiesOfClass(FacsimileEntity.class, new AABB(base).inflate(8), StewardOffer::isWatcher);
        h.assertTrue(watchers.size() == 1, "expected one watcher, got " + watchers.size());
        final BlockPos b = base;
        h.runAfterDelay(210, () -> {
            h.assertFalse(r.isAlive(), "the siege Restless didn't leave");
            watchers.get(0).kill();
            h.assertFalse(StewardOffer.watched(h.getLevel(), b, StewardOffer.PARTY), "killing the watcher didn't open the base");
            state.setReadiness(readiness);
            h.succeed();
        });
    }

    /** Refuse, hold, and at first light with the beacon still standing: We Held It. */
    @GameTest(template = PLATFORM, batch = "offer_refuse")
    public static void refusingAndHoldingTillDawn(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos rel = new BlockPos(2, 2, 2), base = h.absolutePos(rel);
        h.setBlock(rel, StoryItems.SURVEY_BEACON.get().defaultBlockState());
        var d = StoryEvents.data(p);
        d.putLong("OfferBase", base.asLong());
        d.putInt("OfferStage", 3);
        h.assertTrue(StewardOffer.answer(p, "refuse"), "the offer couldn't be refused");
        h.assertTrue(Story.has(p, "steward_offer_refused"), "no refusal event");
        h.assertFalse(StewardOffer.watched(h.getLevel(), base, StewardOffer.PARTY), "a refused base is watched");
        h.assertTrue(d.getLong("HeldBase") == base.asLong(), "nothing waits for dawn");
        StewardOffer.tick(p, h.getLevel());
        h.assertFalse(Story.has(p, "base_held"), "held before dawn");
        d.putLong("HeldDay", h.getLevel().getDayTime() / 24000L - 1);   // first light
        StewardOffer.tick(p, h.getLevel());
        h.assertTrue(Story.has(p, "base_held"), "no We Held It at dawn");
        h.succeed();
    }

    /** D2: the rack gives each player one core; the relay is made from the three parts. */
    @GameTest(template = PLATFORM, batch = "relay_parts")
    public static void theRackGivesOneCoreEach(GameTestHelper h) {
        ServerPlayer p = player(h), q = player(h);
        h.assertTrue(RelayKit.useRack(p), "the rack gave nothing");
        h.assertTrue(p.getInventory().countItem(RelayParts.CORE.get()) == 1, "no core in the pack");
        h.assertFalse(RelayKit.useRack(p), "the rack gave a second core");
        h.assertTrue(Story.has(p, "part_core"), "the core didn't tick");
        h.assertTrue(RelayKit.useRack(q), "a teammate got nothing");
        // The test server has no AE2, so the recipe never loads here: read its file.
        var res = h.getLevel().getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath(AllClear.MODID, "recipe/long_range_relay.json"));
        h.assertTrue(res.isPresent(), "no relay recipe");
        String json;
        try (var in = res.get().open()) {
            json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        for (var part : RelayParts.all()) h.assertTrue(json.contains(part.getId().toString()), "the relay doesn't take " + part.getId());
        h.succeed();
    }

    /** D2: the card's relay line shows in chapters 3-6 after the reveal, with a bit per part. */
    @GameTest(template = PLATFORM, batch = "relay_card")
    public static void theCardCarriesTheRelayParts(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int chapter = state.getChapter(), act = state.getAct();
        try {
            ServerPlayer p = player(h);
            state.setChapter(4);
            h.assertTrue(RelayKit.bits(p) == -1, "shown before the reveal");
            Story.award(p, "the_reveal");
            h.assertTrue(RelayKit.bits(p) == 0, "no parts should be 0");
            Story.award(p, "part_mast");
            Story.award(p, "part_core");
            h.assertTrue(RelayKit.bits(p) == 5, "mast and core should be 5, is " + RelayKit.bits(p));
            Story.award(p, "relay_online");
            h.assertTrue(RelayKit.bits(p) == -1, "shown after the relay exists");
        } finally {
            state.setChapter(chapter);
            state.setAct(act);
        }
        h.succeed();
    }
}
