package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.world.Waypoints;
import com.tmac2k.allclear.worldgen.AnchoredPlacement;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.design.Waypoint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Finding your way: the Keystone bunker guaranteed near the settlement (game plan 6.1) and the toppled
 * survey pylons on the walk to the facility (fun review backlog 18).
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class NavigationGameTests {
    private static final String PLATFORM = "platform";

    private NavigationGameTests() {}

    @GameTest(template = PLATFORM, batch = "near_bunker")
    public static void nearBunkerIsPlacedInTheSettlementBand(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long seed = level.getSeed();
        boolean was = Anchors.nearBunkerOn(seed);
        try {
            Anchors.setNearBunker(seed, false);
            h.assertTrue(Anchors.get(seed, Anchors.NEAR_BUNKER).isEmpty(), "an older world reports a nearby bunker");
            Anchors.setNearBunker(seed, true);
            var bunker = Anchors.block(seed, Anchors.NEAR_BUNKER);
            var settlement = Anchors.block(seed, Anchors.SETTLEMENT);
            var crash = Anchors.block(seed, Anchors.CRASH_SITE);
            h.assertTrue(bunker.isPresent() && settlement.isPresent() && crash.isPresent(), "anchors missing");
            double d = Waypoints.flatDistance(bunker.get(), settlement.get());
            h.assertTrue(d >= Anchors.NEAR_BUNKER_MIN - 12 && d <= Anchors.NEAR_BUNKER_MAX + 12,
                    "nearby bunker is " + Math.round(d) + " blocks from the settlement");
            h.assertTrue(Waypoints.flatDistance(bunker.get(), crash.get()) >= Anchors.NEAR_BUNKER_CRASH_GAP - 12, "nearby bunker crowds the lander");
            // The structure set puts the ordinary bunker there, so /allclear nearest bunker (the quest reward) finds it too.
            var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET)
                    .get(ResourceKey.create(Registries.STRUCTURE_SET, AllClear.id("near_bunker")));
            h.assertTrue(set != null, "no allclear:near_bunker structure set");
            h.assertTrue(set.placement() instanceof AnchoredPlacement a && a.anchor().equals(Anchors.NEAR_BUNKER), "near_bunker isn't anchored");
            h.assertTrue(set.structures().stream().map(StructureSet.StructureSelectionEntry::structure)
                    .anyMatch(s -> s.is(AllClear.id("bunker"))), "near_bunker doesn't place allclear:bunker");
            var chunk = set.placement() instanceof AnchoredPlacement a ? a.getPotentialStructureChunk(seed, 0, 0) : null;
            h.assertTrue(chunk != null && chunk.equals(Anchors.get(seed, Anchors.NEAR_BUNKER).get()), "placement points elsewhere: " + chunk);
        } finally {
            Anchors.setNearBunker(seed, was);
        }
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "waypoints")
    public static void waypointsRunEveryFiveHundredBlocksTowardTheFacility(GameTestHelper h) {
        var line = Waypoints.targets(BlockPos.ZERO, new BlockPos(3000, 0, 0));
        h.assertTrue(line.size() == 5, "expected 5 waypoints on a 3,000 block line, got " + line);
        for (int i = 0; i < line.size(); i++)
            h.assertTrue(line.get(i).getX() == 500 * (i + 1) && line.get(i).getZ() == 0, "waypoint " + i + " at " + line.get(i));
        var diagonal = Waypoints.targets(new BlockPos(100, 0, 100), new BlockPos(100 + 2000, 0, 100 - 2000));
        h.assertTrue(diagonal.size() == 5, "a 2,828 block diagonal should get 5, got " + diagonal.size());
        h.assertTrue(Math.abs(Waypoints.flatDistance(diagonal.get(0), new BlockPos(100, 0, 100)) - 500) < 2, "first diagonal waypoint not 500 out");
        h.assertTrue(Waypoints.bearing(BlockPos.ZERO, new BlockPos(0, 0, -100)) == 0, "north isn't 0");
        h.assertTrue(Waypoints.bearing(BlockPos.ZERO, new BlockPos(100, 0, 0)) == 90, "east isn't 90");
        h.assertTrue(Waypoints.band(2500).equals("far") && Waypoints.band(1200).equals("closer") && Waypoints.band(500).equals("near"),
                "distance bands wrong");
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "waypoint_pylon", timeoutTicks = 100)
    public static void toppledPylonPointsAlongItsBearing(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int x = -6400, z = -6000;
        for (int cx = (x - 20) >> 4; cx <= (x + 20) >> 4; cx++)
            for (int cz = (z - 20) >> 4; cz <= (z + 20) >> 4; cz++) level.getChunk(cx, cz);
        // The test world persists between runs: take down the pylons (and caches) earlier runs stacked here, and lay
        // the flat world's own floor again (bedrock, two dirt, grass; the first free block is y -60).
        int floor = level.getMinBuildHeight();
        for (int qx = x - 18; qx <= x + 18; qx++)
            for (int qz = z - 18; qz <= z + 18; qz++)
                for (int y = floor; y <= floor + 72; y++) {
                    var want = y == floor ? net.minecraft.world.level.block.Blocks.BEDROCK : y <= floor + 2 ? net.minecraft.world.level.block.Blocks.DIRT
                            : y == floor + 3 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.AIR;
                    BlockPos q = new BlockPos(qx, y, qz);
                    if (!level.getBlockState(q).is(want)) level.setBlock(q, want.defaultBlockState(), 2 | 16);
                }
        BlockPos site = Waypoints.site(level, new BlockPos(x, 0, z));
        h.assertTrue(site != null, "no site on dry flat ground");
        Waypoints.raise(level, site, 90);   // mast falls east
        var light = ModBlocks.STEWARD_HEX_PANEL.get();
        var panel = ModBlocks.BLACK_GLOSSY_PANEL.get();
        h.assertTrue(level.getBlockState(site.above(2)).is(light), "no light on the stump");
        h.assertTrue(level.getBlockState(site.above()).is(panel), "no stump");
        StringBuilder row = new StringBuilder();
        for (int i = 0; i <= Waypoint.LENGTH; i++)
            for (int dy = -1; dy <= 1; dy++) row.append(i).append('/').append(dy).append('=').append(level.getBlockState(site.east(i).above(dy)).getBlock()).append(' ');
        h.assertTrue(level.getBlockState(site.east(Waypoint.LENGTH)).is(light), "the mast's head isn't lit at the end, east: site " + site + " " + row);
        h.assertTrue(level.getBlockState(site.east(5)).is(panel), "no mast lying east");
        h.assertTrue(!level.getBlockState(site.west(5)).is(panel), "mast lies the wrong way");
        // The supply cache beside the stump: food, two flares and the survey note.
        BlockPos cache = null;
        for (BlockPos q : BlockPos.betweenClosed(site.offset(-4, -3, -4), site.offset(4, 3, 4)))
            if (level.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity) { cache = q.immutable(); break; }
        h.assertTrue(cache != null, "no supply cache beside the pylon");
        var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity) level.getBlockEntity(cache);
        int flares = 0, food = 0, notes = 0;
        for (int s = 0; s < barrel.getContainerSize(); s++) {
            var st = barrel.getItem(s);
            if (st.is(com.tmac2k.allclear.registry.StoryItems.FLARE.get())) flares += st.getCount();
            if (st.has(net.minecraft.core.component.DataComponents.FOOD)) food += st.getCount();
            if (st.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) notes++;
        }
        h.assertTrue(flares == 2 && food > 0 && notes == 1, "cache holds " + flares + " flares, " + food + " food, " + notes + " notes");
        // The cache is the pylon's own: it doesn't make the spot count as built on.
        h.assertTrue(Waypoints.site(level, new BlockPos(x, 0, z)) != null, "the pylon's own cache blocks its site");
        h.succeed();
    }

    /** Ground players have lived on gets no pylon. */
    @GameTest(template = PLATFORM, batch = "waypoint_inhabited", timeoutTicks = 100)
    public static void pylonsSkipInhabitedGround(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int x = -6800, z = -6400;
        for (int cx = (x - 40) >> 4; cx <= (x + 40) >> 4; cx++)
            for (int cz = (z - 40) >> 4; cz <= (z + 40) >> 4; cz++) level.getChunk(cx, cz).setInhabitedTime(0);
        h.assertTrue(Waypoints.site(level, new BlockPos(x, 0, z)) != null, "no site on fresh ground");
        var chunk = level.getChunk((x + 20) >> 4, z >> 4);
        chunk.setInhabitedTime(Waypoints.INHABITED_LIMIT + 1);
        try {
            h.assertTrue(Waypoints.site(level, new BlockPos(x, 0, z)) == null, "a pylon went up on someone's ground");
        } finally {
            chunk.setInhabitedTime(0);
        }
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "waypoint_visit", timeoutTicks = 100)
    public static void reachingAWaypointTunesTheFacilityCompass(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var targets = Waypoints.targets(level.getSeed());
        h.assertTrue(targets.size() >= 4, "expected waypoints toward the facility, got " + targets.size());
        Waypoints.Data data = Waypoints.Data.get(level);
        data.clear();
        BlockPos spot = targets.get(0);
        int r = 3;
        for (int cx = (spot.getX() >> 4) - r; cx <= (spot.getX() >> 4) + r; cx++)
            for (int cz = (spot.getZ() >> 4) - r; cz <= (spot.getZ() >> 4) + r; cz++) level.getChunk(cx, cz).setInhabitedTime(0);   // the test world persists between runs
        Waypoints.raiseLoaded(level);
        BlockPos site = data.site(0);
        h.assertTrue(data.decided(0) && site != null, "the first waypoint wasn't raised on loaded flat ground");
        h.assertTrue(level.getBlockState(site.above(2)).is(ModBlocks.STEWARD_HEX_PANEL.get()), "no pylon at " + site);
        BlockPos facility = Anchors.block(level.getSeed(), Anchors.FACILITY).orElseThrow();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            p.setGameMode(GameType.SURVIVAL);
            p.getPersistentData().remove("allclear_waypoints_reached");
            p.moveTo(site.getX() + 3.5, site.getY(), site.getZ() + 3.5, 0F, 0F);
            com.tmac2k.allclear.story.Story.award(p, "report_sent");   // the masts only lead on from chapter 7
            Waypoints.visit(p);
            int compasses = 0;
            String band = null;
            for (int s = 0; s < p.getInventory().getContainerSize(); s++)
                if (Waypoints.isFacilityCompass(p.getInventory().getItem(s))) { compasses++; band = Waypoints.bandOf(p.getInventory().getItem(s)); }
            h.assertTrue(compasses == 1, "expected one facility compass after the waypoint, got " + compasses);
            String want = Waypoints.band(Waypoints.flatDistance(p.blockPosition(), facility));
            h.assertTrue(want.equals(band), "compass band " + band + ", expected " + want);
            // It points at the next pylon down the line, not the facility, until the last one is reached.
            h.assertTrue((p.getPersistentData().getInt(Waypoints.PLAYER_KEY) & 1) != 0, "the first pylon wasn't marked reached");
            BlockPos aim = Waypoints.compassTarget(p, facility);
            h.assertTrue(aim.getX() == targets.get(1).getX() && aim.getZ() == targets.get(1).getZ() || data.site(1) != null && aim.equals(data.site(1)),
                    "compass aims at " + aim + ", not the second pylon " + targets.get(1));
            p.getPersistentData().putInt(Waypoints.PLAYER_KEY, 1 << (targets.size() - 1));
            h.assertTrue(Waypoints.compassTarget(p, facility).equals(facility), "past the last pylon the compass should aim at the facility");
            // Walking on, closer in: the same compass re-tunes, no second one.
            p.moveTo(facility.getX() + 400.5, 80, facility.getZ() + 0.5, 0F, 0F);
            h.assertTrue(!Waypoints.tuneCompass(p, facility), "a second compass was given");
            compasses = 0;
            for (int s = 0; s < p.getInventory().getContainerSize(); s++)
                if (Waypoints.isFacilityCompass(p.getInventory().getItem(s))) { compasses++; band = Waypoints.bandOf(p.getInventory().getItem(s)); }
            h.assertTrue(compasses == 1 && "near".equals(band), "after re-tuning: " + compasses + " compasses, band " + band);
        } finally {
            level.getServer().getPlayerList().remove(p);
            data.clear();
        }
        h.succeed();
    }
}
