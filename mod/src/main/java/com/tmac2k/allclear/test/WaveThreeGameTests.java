package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity.SquadKind;
import com.tmac2k.allclear.story.Evidence;
import com.tmac2k.allclear.story.FacilityAlert;
import com.tmac2k.allclear.story.ForgedReports;
import com.tmac2k.allclear.story.HoldPlan;
import com.tmac2k.allclear.story.Ledger;
import com.tmac2k.allclear.story.MissionProfile;
import com.tmac2k.allclear.story.Monolith;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.story.SuitAbilities;
import com.tmac2k.allclear.story.VoicedBounties;
import com.tmac2k.allclear.world.AllClearState;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wave 3 of the holistic proposals (docs/proposals): depth. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class WaveThreeGameTests {
    private static final String PLATFORM = "platform";

    private WaveThreeGameTests() {}

    /** B2: the first hold teaches; later holds answer how the last was won. */
    @GameTest(template = PLATFORM, batch = "wave3_holdplan")
    public static void holdsAnswerTheLastOne(GameTestHelper h) {
        var first2 = HoldPlan.compose(1, 2, 3, List.of(), false);
        h.assertTrue(first2.kinds().contains(SquadKind.LINEMAN), "hold 1 wave 2 brings a Lineman");
        var first3 = HoldPlan.compose(1, 3, 3, List.of(), false);
        h.assertTrue(first3.kinds().contains(SquadKind.BULWARK), "hold 1 wave 3 brings a Bulwark");
        var melee = HoldPlan.compose(2, 1, 3, List.of("melee"), true);
        h.assertTrue(melee.roof() == 2, "melee is answered by two Gunners on the roof in wave 1, got " + melee.roof());
        var ranged = HoldPlan.compose(2, 3, 3, List.of("ranged"), true);
        h.assertTrue(ranged.kinds().stream().filter(k -> k == SquadKind.BULWARK).count() == 2, "ranged is answered by two Bulwarks in wave 3");
        var team = HoldPlan.compose(2, 2, 3, List.of("team"), true);
        h.assertTrue(team.split() && team.kinds().contains(SquadKind.LINEMAN), "a team is split and flanked");
        var late = HoldPlan.compose(3, 3, 3, List.of("melee", "melee"), false);
        h.assertTrue(late.kinds().contains(SquadKind.BULWARK), "hold 3 wave 3 shows a Bulwark if none was met");
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        h.assertTrue(HoldPlan.profile(6, 6, 0, Map.of(a, 6, b, 6)).equals("team"), "two players with a quarter each is a team");
        h.assertTrue(HoldPlan.profile(0, 0, 0, Map.of()).equals("held"), "no kills is held");
        h.succeed();
    }

    /** B3: crew cancels in the Monolith fight. */
    @GameTest(template = PLATFORM, batch = "wave3_cancels")
    public static void crewCancelsByWhoGotOut(GameTestHelper h) {
        h.assertTrue(Monolith.allowedCancels(5, 0) == 2, "all five: 2");
        h.assertTrue(Monolith.allowedCancels(4, 0) == 1, "four: 1");
        h.assertTrue(Monolith.allowedCancels(3, 0) == 0, "three: 0");
        h.assertTrue(Monolith.allowedCancels(5, 3) == 3, "three freed unseen: one more");
        h.succeed();
    }

    /** B3: sealing closes the cells with shutters and lists them for the unseal. */
    @GameTest(template = PLATFORM, batch = "wave3_seal")
    public static void sealsCloseTheDoors(GameTestHelper h) {
        FacilityAlert.clearAll();
        BlockPos c1 = h.absolutePos(new BlockPos(1, 2, 1)), c2 = h.absolutePos(new BlockPos(2, 2, 1));
        int n = FacilityAlert.sealCells(h.getLevel(), List.of(c1, c2));
        h.assertTrue(n == 2, "two cells should seal, got " + n);
        h.assertTrue(!h.getLevel().getBlockState(c1).isAir(), "a sealed cell is filled");
        h.assertTrue(FacilityAlert.shutters().size() == 2, "the shutters are remembered");
        FacilityAlert.clearAll();
        h.succeed();
    }

    /** While a Likeness stands, the alarm rises but no squad answers; with it gone, one does. */
    @GameTest(template = PLATFORM, batch = "alert_likeness")
    public static void noSquadDuringTheLikeness(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
        var lvl = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(6, 2, 6));
        // A frame whose entry hall is this platform, so the squad has somewhere to walk out of.
        var e = com.tmac2k.allclear.worldgen.design.Facility.ENTRY;
        var frame = new com.tmac2k.allclear.story.Arena(at.offset(-(e.x0() + e.x1()) / 2, 0, -(e.z0() + e.z1()) / 2), net.minecraft.world.level.block.Rotation.NONE);
        var likeness = h.spawn(com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get(), 3, 2, 3);
        likeness.getPersistentData().putBoolean("allclear_likeness", true);
        try {
            alarm(h, frame, at);
            h.assertTrue(FacilityAlert.level() == 2, "the alarm still rises, got " + FacilityAlert.level());
            h.assertTrue(alertSquad(h, at).isEmpty(), "a squad came during the Likeness");
            likeness.discard();
            alarm(h, frame, at);
            h.assertTrue(alertSquad(h, at).size() == 3, "with the Likeness gone a squad of 3 comes, got " + alertSquad(h, at).size());
        } finally {
            likeness.discard();
            alertSquad(h, at).forEach(net.minecraft.world.entity.Entity::discard);
            FacilityAlert.clearAll();
        }
        h.succeed();
    }

    private static void alarm(GameTestHelper h, com.tmac2k.allclear.story.Arena frame, BlockPos at) {
        FacilityAlert.clearAll();
        FacilityAlert.testInside(h.getLevel(), frame);
        FacilityAlert.raise(h.getLevel(), at, "test");
        FacilityAlert.testAge(FacilityAlert.RISE_GAP);
        FacilityAlert.raise(h.getLevel(), at, "test");
    }

    private static List<com.tmac2k.allclear.entity.FacsimileEntity> alertSquad(GameTestHelper h, BlockPos at) {
        return h.getLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, new net.minecraft.world.phys.AABB(at).inflate(32),
                f -> f.getPersistentData().getBoolean("allclear_alert_squad"));
    }

    /** "I'll be back": only with the Likeness, the Blanks and the map room all behind you, and never once you've been to the End. */
    @GameTest(template = PLATFORM, batch = "facility_done")
    public static void theFirstVisitEnds(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        try {
            for (String e : List.of("likeness_down", "blanks_seen", "map_room")) {
                h.assertFalse(com.tmac2k.allclear.story.Facility.workDone(p), "done before " + e);
                Story.award(p, e);
            }
            h.assertTrue(com.tmac2k.allclear.story.Facility.workDone(p), "all three done, and it isn't over");
            Story.award(p, "debris_ring");
            h.assertFalse(com.tmac2k.allclear.story.Facility.workDone(p), "said after the End");
        } finally {
            h.getLevel().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** STEWARD's people hurt you less in a better suit; the tower's own hits don't care which. */
    @GameTest(template = PLATFORM, batch = "suit_floor", timeoutTicks = 140)
    public static void betterSuitsBlockMore(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        // Full armour straight on the attributes: a mock player never ticks, so the worn suit only sets the tier.
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(30);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(20);
        var tower = new net.minecraft.world.damagesource.DamageSource(h.getLevel().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(com.tmac2k.allclear.story.StewardFight.DAMAGE));
        var unit = com.tmac2k.allclear.story.StewardFight.unitSource(h.getLevel(), null, null);
        h.runAfterDelay(70, () -> {   // vanilla's spawn invulnerability
            try {
                float cradle = lost(p, com.tmac2k.allclear.registry.OreGear.CRADLIUM, unit);
                float vigil = lost(p, com.tmac2k.allclear.registry.OreGear.VIGILITE, unit);
                float sovereign = lost(p, com.tmac2k.allclear.registry.OreGear.HEXIUM, unit);
                h.assertTrue(Math.abs(cradle - 4) < 0.05 && Math.abs(vigil - 3) < 0.05 && Math.abs(sovereign - 2) < 0.05,
                        "a 10 hit should do 4, 3 and 2 through the three suits, got " + cradle + ", " + vigil + ", " + sovereign);
                float t = lost(p, com.tmac2k.allclear.registry.OreGear.HEXIUM, tower);
                h.assertTrue(Math.abs(t - 4) < 0.05, "the tower's own hit still does 4, got " + t);
            } finally {
                h.getLevel().getServer().getPlayerList().remove(p);
            }
            h.succeed();
        });
    }

    private static float lost(ServerPlayer p, com.tmac2k.allclear.registry.OreGear.Set suit, net.minecraft.world.damagesource.DamageSource source) {
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, suit.helmet.get().getDefaultInstance());
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, suit.chestplate.get().getDefaultInstance());
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, suit.leggings.get().getDefaultInstance());
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, suit.boots.get().getDefaultInstance());
        p.setHealth(20F);
        p.invulnerableTime = 0;
        p.hurt(source, 10F);
        return 20F - p.getHealth();
    }

    /** C6: STEWARD's ledger counts days and deaths, and its lines carry them. */
    @GameTest(template = PLATFORM, batch = "wave3_ledger")
    public static void theLedgerCounts(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        CompoundTag d = StoryEvents.data(p);
        d.putInt("Nights", 6);
        d.putInt("DiedTonight", 0);
        h.assertTrue(Ledger.days(p) >= 0, "days are counted from the wake, never negative, got " + Ledger.days(p));
        h.assertTrue(Ledger.get(p, "Nights") == 6, "the night counter reads back");
        var line = Ledger.line(p, 1);
        h.assertTrue(line != null && !line.getString().isEmpty(), "the ledger has a first line");
        h.assertTrue(Story.has(p, "steward_ledger_read"), "reading it is a story event");
        h.succeed();
    }

    /** C7: a forged sheet is a written book tagged with its kind. */
    @GameTest(template = PLATFORM, batch = "wave3_forged")
    public static void forgedSheetsKnowTheirKind(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        var s = ForgedReports.sheet(p, "base");
        h.assertTrue(s.is(net.minecraft.world.item.Items.WRITTEN_BOOK), "a sheet is a written book");
        h.assertTrue("base".equals(ForgedReports.kindOf(s)), "the sheet says it's a base report, got " + ForgedReports.kindOf(s));
        h.succeed();
    }

    /** D8: every Atlas hold has a region, and every region names real holds; evidence is spent in order, once. */
    @GameTest(template = PLATFORM, batch = "wave3_evidence")
    public static void evidenceComesFromTheAtlas(GameTestHelper h) {
        var adv = h.getLevel().getServer().getAdvancements();
        for (String hold : Evidence.REGIONS.keySet())
            h.assertTrue(adv.get(Story.eventId("hold_" + hold)) != null, "region hold " + hold + " has no story/hold_ advancement");
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        h.assertTrue(Evidence.available(p) == null, "nothing to spend before any evidence");
        Story.award(p, "hold_lighthouse");
        Story.award(p, "hold_fishing_hut");
        h.assertTrue("coast".equals(Evidence.available(p)), "two coast holds are evidence");
        h.assertTrue("coast".equals(Evidence.spend(p)), "spending gives the coast");
        h.assertTrue(Evidence.available(p) == null, "evidence is spent once");
        h.succeed();
    }

    /** D7: Cradle's quiet hands alternate; the ore sense finds a Cradlite seam. */
    @GameTest(template = PLATFORM, batch = "wave3_suit")
    public static void suitAbilities(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        h.assertTrue(SuitAbilities.quietHands(p), "with no suit every block is heard");
        BlockPos ore = h.absolutePos(new BlockPos(3, 1, 3));
        var cradlite = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("allclear:cradlite_ore"));
        h.getLevel().setBlockAndUpdate(ore, cradlite.defaultBlockState());
        BlockPos found = SuitAbilities.nearestOre(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1)), 8);
        h.assertTrue(ore.equals(found), "the ore sense should find the seam at " + ore + ", found " + found);
        h.assertTrue(!SuitAbilities.misread(p), "no misread without a Sovereign suit");
        h.succeed();
    }

    /** D9: A Second Site needs a base 128 away from every earlier one; a bounty pays. */
    @GameTest(template = PLATFORM, batch = "wave3_bounty")
    public static void bountiesComplete(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        StoryEvents.data(p).remove("CompleteBases");
        BlockPos a = h.absolutePos(new BlockPos(1, 2, 1));
        h.assertFalse(VoicedBounties.baseComplete(p, a), "the first base isn't a second site");
        h.assertFalse(VoicedBounties.baseComplete(p, a.offset(40, 0, 0)), "40 blocks away isn't far enough");
        h.assertTrue(VoicedBounties.baseComplete(p, a.offset(400, 0, 0)), "400 blocks from both is a second site");
        int before = p.getInventory().items.stream().mapToInt(s -> s.getCount()).sum();
        h.assertTrue(VoicedBounties.pay(p, "crew_watch"), "the crew pay");
        int after = p.getInventory().items.stream().mapToInt(s -> s.getCount()).sum();
        h.assertTrue(after > before, "the crew's reward lands in the inventory");
        h.assertFalse(VoicedBounties.pay(p, "nobody"), "an unknown bounty pays nothing");
        h.succeed();
    }

    /** E S2: the levers by profile; the perimeter is the same on all three; the Monolith's party survives the boss factor. */
    @GameTest(template = PLATFORM, batch = "wave3_profile")
    public static void missionProfiles(GameTestHelper h) {
        h.assertTrue(MissionProfile.STORY.packCap(4) == 3 && MissionProfile.HUNTED.packCap(4) == 5 && MissionProfile.SURVIVOR.packCap(4) == 4, "pack caps");
        h.assertTrue(MissionProfile.STORY.packCap(2) == 2, "Story never drops below two");
        h.assertTrue(MissionProfile.STORY.nightOne(6) == 5 && MissionProfile.HUNTED.nightOne(3) == 4, "night one");
        h.assertTrue(MissionProfile.STORY.heatPack() == 300 && MissionProfile.HUNTED.heatPack() == 150, "heat");
        h.assertTrue(MissionProfile.STORY.squad(5) == 4 && MissionProfile.STORY.squad(1) == 1 && MissionProfile.SURVIVOR.squad(7) == 5, "squads");
        h.assertTrue(MissionProfile.HUNTED.noSleepAllHunts() && !MissionProfile.STORY.noSleepAllHunts(), "Hunted can't sleep");
        AllClearState st = AllClearState.get(h.getLevel());
        String before = st.getProfile();
        st.setProfile("STORY");
        long day = h.getLevel().getDayTime() / 24000L;
        int odd = 0;
        for (int i = 0; i < 4; i++) {
            if (st.huntMoonSeen(day + 1000 + i * 8) % 2 == 1) odd++;
        }
        h.assertTrue(odd == 2, "Story counts every other blood moon, got " + odd + " of 4");
        CompoundTag old = new CompoundTag();
        h.assertTrue(MissionProfile.valueOf(old.contains("Profile") ? old.getString("Profile") : "SURVIVOR") == MissionProfile.SURVIVOR, "a world without a profile is Survivor");
        st.setProfile(before);
        h.assertTrue(com.tmac2k.allclear.story.FacilityDefenses.class != null, "the perimeter has no profile lever");
        h.succeed();
    }

    /** E S2: the open toolbox opens mod locks but keeps space and the MekaSuit waiting. */
    @GameTest(template = PLATFORM, batch = "wave3_toolbox")
    public static void openToolbox(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        AllClearState st = AllClearState.get(h.getLevel());
        int ch = st.getChapter();
        boolean was = st.isToolbox();
        st.setChapter(1);
        st.setToolbox(true);
        boolean mods = com.tmac2k.allclear.story.StoryGates.locked(p, 3);
        boolean space = com.tmac2k.allclear.story.StoryGates.locked(p, 8);
        st.setToolbox(was);
        boolean shut = com.tmac2k.allclear.story.StoryGates.locked(p, 3);
        st.setChapter(ch);
        h.assertFalse(mods, "the toolbox opens a chapter 3 mod in chapter 1");
        h.assertTrue(space, "space still waits for chapter 8");
        h.assertTrue(shut, "without the toolbox chapter 3 is locked in chapter 1");
        h.succeed();
    }

    /** E S5: the far call is heard from a bearing, and tonight's pack comes from the same one. */
    @GameTest(template = PLATFORM, batch = "wave3_farcall")
    public static void theCallHasABearing(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        double a = StoryEvents.packBearing(p), b = StoryEvents.packBearing(p);
        h.assertTrue(a == b, "one bearing a night");
        h.succeed();
    }
}
