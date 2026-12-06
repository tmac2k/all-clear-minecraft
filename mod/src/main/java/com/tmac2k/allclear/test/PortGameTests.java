package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.PortFixtureBlock;
import com.tmac2k.allclear.entity.NoorEntity;
import com.tmac2k.allclear.port.Port;
import com.tmac2k.allclear.port.PortArrival;
import com.tmac2k.allclear.port.PortData;
import com.tmac2k.allclear.port.PortLedger;
import com.tmac2k.allclear.port.PortProtection;
import com.tmac2k.allclear.port.PortSite;
import com.tmac2k.allclear.port.PortState;
import com.tmac2k.allclear.port.PortTalk;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModItems;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.world.AllClearState;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Game tests for Lifeboat Field (the Mars port). The port's rules read its site from {@link PortData}, so
 * they run in the test world's overworld. Each test is its own batch: they share the one saved site.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class PortGameTests {
    private static final String PLATFORM = "platform";

    private PortGameTests() {}

    private static ServerPlayer survivor(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static void remove(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
    }

    /** A site for a test that needs none of the buildings: only the numbers. */
    private static PortData siteAt(GameTestHelper h) {
        PortData d = PortData.get(h.getLevel().getServer());
        d.clearSite();
        d.setSite(h.getLevel().dimension(), h.absolutePos(new BlockPos(1, 2, 1)).offset(3000, 0, 3000));
        return d;
    }

    private static void standIn(ServerPlayer p, PortData d, int x, int y, int z) {
        BlockPos w = Port.world(d, new BlockPos(x, y, z));
        p.moveTo(w.getX() + 0.5, w.getY(), w.getZ() + 0.5, 0F, 0F);
    }

    /** Footprints a lander must never come down on: {x0, z0, x1, z1}. */
    private static final int[][] BUILDINGS = {
            {PortSite.WING_X0 - 3, PortSite.WING_Z0, PortSite.WING_X1, PortSite.WING_Z1},
            {PortSite.GARDEN_X - PortSite.GARDEN_R - 1, PortSite.GARDEN_Z - PortSite.GARDEN_R - 1, PortSite.GARDEN_X + PortSite.GARDEN_R + 1, PortSite.GARDEN_Z + PortSite.GARDEN_R + 1},
            {PortSite.COLONY_X - PortSite.COLONY_R - 1, PortSite.COLONY_Z - PortSite.COLONY_R - 1, PortSite.COLONY_X + PortSite.COLONY_R + 1, PortSite.COLONY_Z + PortSite.COLONY_R + 1},
            {PortSite.TOWER_X - 3, PortSite.TOWER_Z - 3, PortSite.TOWER_X + 3, PortSite.TOWER_Z + 3},
            {PortSite.SHIP_X - 5, PortSite.SHIP_Z - 5, PortSite.SHIP_X + 5, PortSite.SHIP_Z + 5},
            {PortSite.GANTRY_X - 4, PortSite.GANTRY_Z - 4, PortSite.GANTRY_X + 4, PortSite.GANTRY_Z + 4},
            {-58, -13, -32, 13}, // the launch mesa
            {PortSite.LOT_X0, PortSite.LOT_Z0, PortSite.LOT_X1, PortSite.LOT_Z1},
    };

    /** The plan's numbers hold together: stands clear of buildings, air inside the bounds, the lot outside. */
    @GameTest(template = PLATFORM, batch = "port_site")
    public static void portSiteGeometryHoldsTogether(GameTestHelper h) {
        for (PortSite.Stand s : PortSite.STANDS) {
            h.assertTrue(PortSite.inApron(s.x(), s.z()) && PortSite.inColumn(s.x(), s.z()), "stand " + s.id() + " is on the apron, in the braked column");
            for (int[] b : BUILDINGS) {
                int dx = Math.max(0, Math.max(b[0] - s.x(), s.x() - b[2])), dz = Math.max(0, Math.max(b[1] - s.z(), s.z() - b[3]));
                h.assertTrue(Math.max(dx, dz) >= 8, "stand " + s.id() + " should be 8 blocks clear of the building at " + b[0] + "," + b[1]);
            }
            for (PortSite.Stand o : PortSite.STANDS)
                h.assertTrue(o == s || Math.abs(o.x() - s.x()) + Math.abs(o.z() - s.z()) >= 24, "stands " + s.id() + " and " + o.id() + " are apart");
        }
        h.assertTrue(PortSite.airCells().size() > 1500, "the rooms and domes hold a couple of thousand cells of air");
        for (BlockPos c : PortSite.airCells())
            h.assertTrue(PortSite.inBounds(c.getX(), c.getY(), c.getZ()), "air cell " + c + " should be protected");
        h.assertTrue(PortSite.hasAir(43, 1, 0) && PortSite.hasAir(55, 1, 0) && PortSite.hasAir(34, 1, 0)
                && PortSite.hasAir(PortSite.GARDEN_X, 2, PortSite.GARDEN_Z), "room, Noor's room, lock and garden have air");
        h.assertTrue(!PortSite.hasAir(0, 1, 0), "pad 2 is outdoors");
        h.assertTrue(!PortSite.inBounds(PortSite.LOT_X0, 0, PortSite.LOT_Z0) && !PortSite.inBounds(80, 10, 20), "the build lot is the player's");
        h.assertTrue(PortSite.inBounds(PortSite.LOT_X0 - 1, 0, PortSite.LOT_Z0), "beside the lot is port again");
        for (BlockPos f : new BlockPos[]{PortSite.INTERCOM, PortSite.HATCH, PortSite.BOARD, PortSite.MANIFEST, PortSite.BUNK, PortSite.CHEST, PortSite.BENCH})
            h.assertTrue(PortSite.inRoom(f.getX(), f.getY(), f.getZ()), f + " should be in the arrivals room");
        for (int state = 0; state < 3; state++)
            for (int stage = 0; stage <= 5; stage++) {
                int n = PortSite.stateNumber(state, stage);
                h.assertTrue(PortSite.stateOf(n) == state && PortSite.stageOf(n) == stage, "state number " + n + " round trips");
            }
        h.assertTrue(PortSite.stageFor(2) == 0 && PortSite.stageFor(3) == 1 && PortSite.stageFor(39) == 4 && PortSite.stageFor(40) == 5, "ledger stages");
        h.succeed();
    }

    /** Nothing in the port breaks or is built on; the lot is free; the garden takes plants and nothing else. */
    @GameTest(template = PLATFORM, batch = "port_protect")
    public static void portIsProtectedButTheGardenGrows(GameTestHelper h) {
        PortData d = siteAt(h);
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h);
        try {
            BlockState plate = ModBlocks.HULL_PLATE.get().defaultBlockState(), sapling = Blocks.OAK_SAPLING.defaultBlockState();
            BlockPos pad = Port.world(d, new BlockPos(0, 0, 0)), lot = Port.world(d, new BlockPos(80, 0, 20));
            BlockPos garden = Port.world(d, new BlockPos(PortSite.GARDEN_X + 2, 0, PortSite.GARDEN_Z)), room = Port.world(d, new BlockPos(43, 0, 0));
            h.assertTrue(!PortProtection.mayBreak(level, pad, plate, p), "the pad can't be broken");
            h.assertTrue(!PortProtection.mayPlace(level, pad.above(3), plate, p), "nothing is built on the pad");
            h.assertTrue(!PortProtection.mayPlace(level, room, Blocks.CHEST.defaultBlockState(), p), "nothing is placed in the arrivals room");
            h.assertTrue(PortProtection.mayBreak(level, lot, plate, p) && PortProtection.mayPlace(level, lot, plate, p), "the build lot is the player's");
            h.assertTrue(PortProtection.mayBreak(level, pad.offset(0, 0, 4000), plate, p), "far from the port nothing is protected");
            h.assertTrue(PortProtection.mayPlace(level, garden, sapling, p), "the garden takes a sapling");
            h.assertTrue(PortProtection.mayPlace(level, garden, Blocks.WHEAT.defaultBlockState(), p), "the garden takes a crop");
            h.assertTrue(!PortProtection.mayPlace(level, garden, Blocks.CHEST.defaultBlockState(), p), "the garden refuses a chest");
            h.assertTrue(!PortProtection.mayPlace(level, room, sapling, p), "a sapling is refused outside the garden");
            h.assertTrue(PortProtection.mayBreak(level, garden.above(2), Blocks.OAK_LEAVES.defaultBlockState(), p), "what grows in the garden can be harvested");
            h.assertTrue(!PortProtection.mayBreak(level, garden.above(2), Blocks.GLASS.defaultBlockState(), p), "the dome's glass can't");
            h.assertTrue(!PortProtection.mayBreak(level, garden.below(), Blocks.GRASS_BLOCK.defaultBlockState(), p), "the garden's soil can't be dug out");
            h.assertTrue(Port.inPort(level, pad) && !Port.inPort(level, lot), "inPort follows the bounds");
            h.succeed();
        } finally {
            remove(h, p);
            d.clearSite();
        }
    }

    /** Pads fill from the middle out, then overflow, then the open apron; a lander keeps its own stand. */
    @GameTest(template = PLATFORM, batch = "port_stands")
    public static void standsFillFromTheMiddleOut(GameTestHelper h) {
        PortData d = siteAt(h);
        ServerLevel level = h.getLevel();
        try {
            long now = level.getGameTime();
            UUID a = UUID.randomUUID();
            h.assertTrue(PortArrival.pickStand(level, d, a).id() == 2, "the first lander gets pad 2");
            d.reserve(2, a, now);
            h.assertTrue(PortArrival.pickStand(level, d, a).id() == 2, "it keeps pad 2 if asked again");
            int[] expect = {1, 3, 4, 5};
            for (int id : expect) {
                UUID other = UUID.randomUUID();
                int got = PortArrival.pickStand(level, d, other).id();
                h.assertTrue(got == id, "the next lander should get stand " + id + ", got " + got);
                d.reserve(id, other, now);
            }
            PortSite.Stand spill = PortArrival.pickStand(level, d, UUID.randomUUID());
            h.assertTrue(spill.id() == 0 && PortSite.inApron(spill.x(), spill.z()), "with every stand taken a lander still gets a spot on the apron");
            d.reserve(1, UUID.randomUUID(), now - 7000);
            h.assertTrue(PortArrival.pickStand(level, d, UUID.randomUUID()).id() == 0, "a booking is kept while its stand is out of sight (a lander may be parked there)");
            level.getChunk(Port.world(d, new BlockPos(0, 0, -32)));
            h.assertTrue(PortArrival.pickStand(level, d, UUID.randomUUID()).id() == 1, "a reservation lapses after five minutes once the stand is loaded and empty");
            h.succeed();
        } finally {
            d.clearSite();
        }
    }

    /** A2 to A4: first arrival always; then the transponder decides; never onto your own base; the column always. */
    @GameTest(template = PLATFORM, batch = "port_redirect")
    public static void redirectFollowsTheTransponder(GameTestHelper h) {
        PortData d = siteAt(h);
        ServerPlayer p = survivor(h);
        try {
            BlockPos o = d.origin();
            double farX = o.getX() + 1500, farZ = o.getZ() + 700;
            h.assertTrue(PortArrival.shouldRedirect(d, p, farX, farZ), "a first arrival is always brought to the port");
            Story.award(p, "port_arrived");
            h.assertTrue(!PortArrival.shouldRedirect(d, p, farX, farZ), "after that, no transponder means no redirect");
            h.assertTrue(PortArrival.shouldRedirect(d, p, o.getX() + 10, o.getZ() - 20), "a lander already over the port always gets a stand");
            p.getInventory().add(new ItemStack(ModItems.PORT_TRANSPONDER.get()));
            h.assertTrue(PortArrival.hasTransponder(p) && PortArrival.shouldRedirect(d, p, farX, farZ), "carrying the transponder brings you in");
            Port.data(p).putDouble("GroundX", farX + 20);
            Port.data(p).putDouble("GroundZ", farZ - 10);
            h.assertTrue(!PortArrival.shouldRedirect(d, p, farX, farZ), "but never when you're coming down on your own base");
            h.assertTrue(PortArrival.shouldRedirect(d, p, farX + 300, farZ), "elsewhere on Mars it still does");
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.PORT_TRANSPONDER.get()));
            h.assertTrue(PortArrival.hasTransponder(p), "the off hand counts");
            h.succeed();
        } finally {
            remove(h, p);
            d.clearSite();
        }
    }

    /** The hatch: part-fills are kept, a full lot pays the top deliverer and counts, a stage pays everyone who helped. */
    @GameTest(template = PLATFORM, batch = "port_ledger")
    public static void hatchFillsLotsAndTheLedgerCounts(GameTestHelper h) {
        PortData d = siteAt(h);
        ServerPlayer p = survivor(h);
        try {
            standIn(p, d, 43, 0, 0);
            PortLedger.board(p);
            h.assertTrue(d.requests().size() == 3, "the first batch of three goes up on first reading the board, got " + d.requests().size());
            h.assertTrue(d.requests().get(0).key.equals("saplings") && d.requests().get(1).key.equals("bread"), "the pool is asked in order");
            // A part-fill is kept.
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 40));
            PortLedger.deliver(p);
            h.assertTrue(d.requests().get(1).have == 40 && p.getMainHandItem().isEmpty(), "40 bread taken toward the lot");
            h.assertTrue(Story.has(p, "hatch_first"), "the first delivery is a story event");
            h.assertTrue(d.ledger() == 0, "nothing is counted until a lot is full");
            // A full lot pays and counts.
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_SAPLING, 64));
            PortLedger.deliver(p);
            h.assertTrue(d.ledger() == 1 && d.requests().size() == 2, "the sapling lot is filled and leaves the board");
            h.assertTrue(Story.has(p, "ledger_1"), "filling a lot is a story event");
            h.assertTrue(!p.getInventory().isEmpty(), "the top deliverer is paid on the spot");
            // Someone who is away is owed, and a stage pays everyone who delivered during it.
            UUID away = UUID.randomUUID();
            PortData.Request bread = d.requests().get(0);
            bread.by.put(away, 60);
            bread.have = bread.need - 16;   // the first list is a quarter the usual size
            d.setLedger(2);
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 64));
            PortLedger.deliver(p);
            h.assertTrue(d.ledger() == 3 && PortSite.stageFor(d.ledger()) == 1, "the third lot brings the ledger to its first stage");
            h.assertTrue(d.hasOwed(away), "the absent top deliverer is owed their pay and the stage pay");
            h.assertTrue(p.getMainHandItem().getCount() == 48, "only what the lot still needed is taken, " + p.getMainHandItem().getCount() + " left");
            h.assertTrue(d.stageContributors().isEmpty(), "the stage's contributors are paid off");
            // The next batch comes with game time, and never past nine open.
            d.setNextRequests(0);
            PortLedger.post(d);
            PortLedger.post(d);
            PortLedger.post(d);
            PortLedger.post(d);
            h.assertTrue(d.requests().size() <= PortLedger.MAX_OPEN && d.requests().size() >= 7, "requests stop at nine open, got " + d.requests().size());
            h.succeed();
        } finally {
            remove(h, p);
            d.clearSite();
        }
    }

    /** Sharing: with company online, the player who filled two lots of a batch can't finish its third. */
    @GameTest(template = PLATFORM, batch = "port_share")
    public static void nobodyClosesOutABatchAlone(GameTestHelper h) {
        PortData d = siteAt(h);
        ServerPlayer p = survivor(h), friend = survivor(h);
        try {
            standIn(p, d, 43, 0, 0);
            PortLedger.board(p);
            int batch = d.requests().get(0).batch;
            d.addBatchDone(batch, p.getUUID());
            d.addBatchDone(batch, p.getUUID());
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_SAPLING, 64));
            PortLedger.deliver(p);
            h.assertTrue(d.requests().get(0).have == (d.requests().get(0).need - 1) / 2, "half the lot is left for someone else, have " + d.requests().get(0).have);
            friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_SAPLING, 64));
            PortLedger.deliver(friend);
            h.assertTrue(d.ledger() == 1, "the friend finishes it");
            h.succeed();
        } finally {
            remove(h, p);
            remove(h, friend);
            d.clearSite();
        }
    }

    /** The locker: the allotment once, a lost transponder replaced, nothing more for someone who has both. */
    @GameTest(template = PLATFORM, batch = "port_locker")
    public static void lockerGivesTheAllotmentOnce(GameTestHelper h) {
        PortData d = siteAt(h);
        ServerPlayer p = survivor(h);
        try {
            PortTalk.locker(p);
            h.assertTrue(PortArrival.hasTransponder(p), "the first use gives a transponder");
            int count = p.getInventory().countItem(ModItems.PORT_TRANSPONDER.get());
            PortTalk.locker(p);
            h.assertTrue(p.getInventory().countItem(ModItems.PORT_TRANSPONDER.get()) == count, "a second use gives no second transponder");
            p.getInventory().clearContent();
            PortTalk.locker(p);
            h.assertTrue(PortArrival.hasTransponder(p), "a lost transponder is replaced");
            h.succeed();
        } finally {
            remove(h, p);
            d.clearSite();
        }
    }

    /** Cleared: an ending other than too-late and the truth told. Each player is shown one Noor. */
    @GameTest(template = PLATFORM, batch = "port_cleared")
    public static void clearedNeedsAnEndingAndTheTruth(GameTestHelper h) {
        PortData d = siteAt(h);
        ServerPlayer p = survivor(h), late = survivor(h);
        try {
            h.assertTrue(!PortTalk.cleared(p), "nobody starts cleared");
            Story.award(p, "ending_fight");
            h.assertTrue(!PortTalk.cleared(p), "an ending alone isn't enough");
            Story.award(p, "report_warned");
            h.assertTrue(PortTalk.cleared(p), "an ending and the truth told is");
            Story.award(late, "report_warned");
            Story.award(late, "ending_too_late");
            h.assertTrue(!PortTalk.cleared(late), "too late is never cleared");
            h.assertTrue(PortTalk.shows(p, NoorEntity.GLASS) && !PortTalk.shows(p, NoorEntity.WING), "until she comes through the door she's behind the glass");
            Story.award(p, "noor_home");
            h.assertTrue(PortTalk.shows(p, NoorEntity.WING) && !PortTalk.shows(p, NoorEntity.GLASS), "after that she's in the room, and only there");
            h.assertTrue(PortTalk.reported(p).equals("warned") && PortTalk.reported(survivorOnce(h)).equals("silent"), "what was reported is remembered");
            h.succeed();
        } finally {
            remove(h, p);
            remove(h, late);
            d.clearSite();
        }
    }

    private static ServerPlayer survivorOnce(GameTestHelper h) {
        ServerPlayer p = survivor(h);
        remove(h, p);
        return p;
    }

    /** The world state follows the story: prep, holding once the truth is out, launched after the launch. */
    @GameTest(template = PLATFORM, batch = "port_state")
    public static void portStateFollowsTheStory(GameTestHelper h) {
        PortData d = siteAt(h);
        AllClearState st = AllClearState.get(h.getLevel());
        boolean launched = st.has("launched"), warned = st.has(PortState.WARNED), destroyed = st.isStewardDestroyed();
        try {
            st.forgetOnce("launched");
            st.forgetOnce(PortState.WARNED);
            st.setStewardDestroyed(false);
            var server = h.getLevel().getServer();
            h.assertTrue(PortState.state(server) == PortSite.PREP, "a colony that believes the reports is preparing to launch");
            st.firstTime(PortState.WARNED);
            h.assertTrue(PortState.state(server) == PortSite.HOLDING, "the truth puts the port on hold");
            d.setLedger(8);
            h.assertTrue(PortState.number(server, d) == PortSite.stateNumber(PortSite.HOLDING, 2), "eight lots is ledger stage two");
            st.firstTime("launched");
            h.assertTrue(PortState.state(server) == PortSite.LAUNCHED, "a launch outranks everything");
            d.setLedger(40);
            h.assertTrue(PortSite.stageOf(PortState.number(server, d)) == 2, "after the launch the port stops changing with the ledger");
            h.succeed();
        } finally {
            st.forgetOnce("launched");
            st.forgetOnce(PortState.WARNED);
            if (launched) st.firstTime("launched");
            if (warned) st.firstTime(PortState.WARNED);
            st.setStewardDestroyed(destroyed);
            d.clearSite();
        }
    }

    /**
     * The port builds: fittings where the plan says, the arrivals room sealed, the doors in place; and a launch
     * turns the pad lights off and takes the ship.
     */
    @GameTest(template = PLATFORM, batch = "port_build", timeoutTicks = 6000)
    public static void portBuildsSealedAndChangesWithTheState(GameTestHelper h) {
        PortData d = PortData.get(h.getLevel().getServer());
        ServerLevel level = h.getLevel();
        AllClearState st = AllClearState.get(level);
        boolean launched = st.has("launched"), warned = st.has(PortState.WARNED);
        d.clearSite();
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1)).offset(6000, 0, 6000);
        d.setSite(level.dimension(), new BlockPos(base.getX(), 140, base.getZ()));
        try {
            st.forgetOnce("launched");
            st.forgetOnce(PortState.WARNED);
            Port.buildNow(level, d);
            for (var e : java.util.Map.of(PortFixtureBlock.Kind.INTERCOM, PortSite.INTERCOM, PortFixtureBlock.Kind.HATCH, PortSite.HATCH,
                    PortFixtureBlock.Kind.BOARD, PortSite.BOARD, PortFixtureBlock.Kind.MANIFEST, PortSite.MANIFEST, PortFixtureBlock.Kind.LOCKER, PortSite.LOCKER).entrySet()) {
                BlockState s = level.getBlockState(Port.world(d, e.getValue()));
                h.assertTrue(s.getBlock() instanceof PortFixtureBlock f && f.kind() == e.getKey(), "the " + e.getKey() + " should be at " + e.getValue() + ", found " + s);
                h.assertTrue(!level.getBlockState(Port.world(d, e.getValue().below())).isAir(), "the " + e.getKey() + " stands on something");
            }
            h.assertTrue(level.getBlockState(Port.world(d, PortSite.CHEST)).is(Blocks.ENDER_CHEST), "the room has an ender chest");
            for (BlockPos door : new BlockPos[]{PortSite.OUTER_DOOR, PortSite.INNER_DOOR, PortSite.SERVICE_DOOR, PortSite.COLONY_DOOR}) {
                h.assertTrue(level.getBlockState(Port.world(d, door)).getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                        && level.getBlockState(Port.world(d, door.above())).getBlock() instanceof net.minecraft.world.level.block.DoorBlock, "a two-block door at " + door);
            }
            for (PortSite.Stand s : PortSite.STANDS) {
                h.assertTrue(!level.getBlockState(Port.world(d, new BlockPos(s.x(), s.y() - 1, s.z()))).isAir(), "stand " + s.id() + " has something to land on");
                for (int y = s.y(); y < s.y() + 40; y++)
                    h.assertTrue(level.getBlockState(Port.world(d, new BlockPos(s.x(), y, s.z()))).isAir(), "the sky over stand " + s.id() + " is clear at y " + y);
            }
            h.assertTrue(PortArrival.looksBuilt(level, d), "the port recognises itself as built");
            // After the story: the berth over the bunk, the relay screen on the north wall, room for the convoy's crates.
            BlockState berth = level.getBlockState(Port.world(d, PortSite.BERTH));
            h.assertTrue(berth.getBlock() instanceof PortFixtureBlock f && f.kind() == PortFixtureBlock.Kind.BERTH, "the berth should be at " + PortSite.BERTH + ", found " + berth);
            for (int part = 0; part < 6; part++) {
                BlockState s = level.getBlockState(Port.world(d, PortSite.screen(part)));
                h.assertTrue(s.getBlock() instanceof com.tmac2k.allclear.block.PortScreenBlock && s.getValue(com.tmac2k.allclear.block.PortScreenBlock.PART) == part,
                        "screen part " + part + " should be at " + PortSite.screen(part) + ", found " + s);
                h.assertTrue(PortSite.inRoom(PortSite.screen(part).getX(), PortSite.screen(part).getY(), PortSite.screen(part).getZ()), "the screen is in the room");
            }
            for (BlockPos w : PortSite.WINDOW)
                h.assertTrue(level.getBlockState(Port.world(d, w)).isSolidRender(level, Port.world(d, w)), "the light-left-on window is wall for everyone else, at " + w);
            h.assertTrue(level.getBlockState(Port.world(d, PortSite.WINDOW_LAMP)).isAir(), "the window's lamp is only ever shown, never built");
            BlockState lamp = com.tmac2k.allclear.port.PortEpilogue.windowLamp();
            h.assertTrue(lamp.getCollisionShape(level, Port.world(d, PortSite.WINDOW_LAMP)).isEmpty() && lamp.getLightEmission() > 0,
                    "the lamp shown to one player lights the window and stops nobody");
            // An older port, built before the screen and berth: fitted once, where the room has space for them.
            boolean fixturesDone = st.has(com.tmac2k.allclear.port.PortEpilogue.FIXTURES);
            var feed = com.tmac2k.allclear.port.PortEpilogue.worldFeed(level.getServer());
            try {
                st.forgetOnce(com.tmac2k.allclear.port.PortEpilogue.FIXTURES);
                for (int part = 0; part < 6; part++) level.setBlock(Port.world(d, PortSite.screen(part)), Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(Port.world(d, PortSite.BERTH), Blocks.AIR.defaultBlockState(), 2);
                com.tmac2k.allclear.port.PortEpilogue.fixtures(level, d, feed);
                h.assertTrue(level.getBlockState(Port.world(d, PortSite.screen(4))).getBlock() instanceof com.tmac2k.allclear.block.PortScreenBlock
                        && level.getBlockState(Port.world(d, PortSite.BERTH)).getBlock() instanceof PortFixtureBlock, "an older port is fitted with the screen and berth");
                h.assertTrue(st.has(com.tmac2k.allclear.port.PortEpilogue.FIXTURES), "and the world remembers it was done");
                level.setBlock(Port.world(d, PortSite.screen(4)), Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(Port.world(d, PortSite.BERTH), Blocks.AIR.defaultBlockState(), 2);
                com.tmac2k.allclear.port.PortEpilogue.fixtures(level, d, feed);
                h.assertTrue(level.getBlockState(Port.world(d, PortSite.screen(4))).isAir() && level.getBlockState(Port.world(d, PortSite.BERTH)).isAir(),
                        "fitted once only: what a player takes out stays out");
                // A doorway where the screen would go, open air behind the berth: neither is put in.
                for (int part = 0; part < 6; part++) level.setBlock(Port.world(d, PortSite.screen(part)), Blocks.AIR.defaultBlockState(), 2);
                BlockPos behind = Port.world(d, PortSite.screen(4)).north(), behindBerth = Port.world(d, PortSite.BERTH).north();
                BlockState wallWas = level.getBlockState(behind), berthWallWas = level.getBlockState(behindBerth);
                level.setBlock(behind, Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(behindBerth, Blocks.AIR.defaultBlockState(), 2);
                int placed = com.tmac2k.allclear.port.PortEpilogue.retrofit(level, d, feed);
                h.assertTrue(placed == 0 && level.getBlockState(Port.world(d, PortSite.screen(0))).isAir(), "nothing is fitted against an opening, placed " + placed);
                level.setBlock(behind, wallWas, 2);
                level.setBlock(behindBerth, berthWallWas, 2);
                h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.retrofit(level, d, feed) >= 7, "against the wall, the six screen blocks and the berth go in");
            } finally {
                if (fixturesDone) st.firstTime(com.tmac2k.allclear.port.PortEpilogue.FIXTURES);
                else st.forgetOnce(com.tmac2k.allclear.port.PortEpilogue.FIXTURES);
            }
            int crates = com.tmac2k.allclear.port.PortEpilogue.packCrates(level, d);
            h.assertTrue(crates >= 8, "the convoy's crates find room by the colony door, " + crates + " of 10");
            h.assertTrue(level.getBlockState(Port.world(d, PortSite.COLONY_DOOR.south())).isAir(), "and the colony door stays clear");
            // The air: from the middle of the room, nothing leaks out through anything open.
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            BlockPos start = new BlockPos(43, 1, 0);
            queue.add(start);
            seen.add(start);
            while (!queue.isEmpty()) {
                BlockPos l = queue.poll();
                h.assertTrue(seen.size() < 6000, "the arrivals room leaks: the air ran on past " + l);
                h.assertTrue(PortSite.inBounds(l.getX(), l.getY(), l.getZ()) && l.getY() <= 12, "air escapes the port at " + l);
                for (Direction dir : Direction.values()) {
                    BlockPos n = l.relative(dir);
                    if (seen.contains(n)) continue;
                    BlockState s = level.getBlockState(Port.world(d, n));
                    if (s.isAir() || s.getCollisionShape(level, Port.world(d, n)).isEmpty()) {
                        seen.add(n);
                        queue.add(n);
                    }
                }
            }
            for (BlockPos l : seen) h.assertTrue(PortSite.hasAir(l.getX(), l.getY(), l.getZ()), "open space at " + l + " inside the port's rooms has no air set");
            h.assertTrue(seen.contains(new BlockPos(PortSite.GARDEN_X, 1, PortSite.GARDEN_Z)), "the garden is reached from the room without a suit");
            // The walk from pad 2 to the lock is short.
            h.assertTrue(Math.abs(PortSite.OUTER_DOOR.getX() - PortSite.stand(2).x()) + PortSite.PLINTH_HALF < 90, "the walk in is under 90 blocks");
            // State: the lights and the ship.
            int orangeBefore = count(level, d, ModBlocks.LIGHT_STRIPS.get("orange").get().defaultBlockState().getBlock(), -58, 32);
            int shipBefore = solid(level, d);
            h.assertTrue(orangeBefore > 40, "launch prep lights the pads and lines, counted " + orangeBefore);
            h.assertTrue(shipBefore > 200, "the ship stands on its stand, counted " + shipBefore + " blocks");
            st.firstTime("launched");
            PortState.applyNow(level, d);
            int orangeAfter = count(level, d, ModBlocks.LIGHT_STRIPS.get("orange").get().defaultBlockState().getBlock(), -58, 32);
            int red = count(level, d, ModBlocks.LIGHT_STRIP_RED.get(), -58, 32);
            h.assertTrue(orangeAfter == 0, "after the launch no orange is lit on the apron, counted " + orangeAfter);
            h.assertTrue(red > 10, "dim red markers are left, counted " + red);
            h.assertTrue(solid(level, d) < shipBefore / 4, "the ship has gone, " + solid(level, d) + " blocks left on the stand");
            st.forgetOnce("launched");
            PortState.applyNow(level, d);
            h.assertTrue(count(level, d, ModBlocks.LIGHT_STRIPS.get("orange").get().defaultBlockState().getBlock(), -58, 32) == orangeBefore, "and it all comes back exactly");
            h.assertTrue(solid(level, d) == shipBefore, "the ship too");
            h.succeed();
        } finally {
            st.forgetOnce("launched");
            st.forgetOnce(PortState.WARNED);
            if (launched) st.firstTime("launched");
            if (warned) st.firstTime(PortState.WARNED);
            d.clearSite();
        }
    }

    /**
     * After the story (10.5): the screen shows each player their own ending (and the world's feed to everyone
     * else), the berth opens only after an ending and gives its patch once, a keepsake goes to Noor once per
     * kind, and Noor's ending lines come in order, the destroy ones that explain the silence only once she's
     * been told.
     */
    @GameTest(template = PLATFORM, batch = "port_epilogue")
    public static void theEpilogueFollowsEachEnding(GameTestHelper h) {
        PortData d = siteAt(h);
        AllClearState st = AllClearState.get(h.getLevel());
        boolean launched = st.has("launched"), warned = st.has(PortState.WARNED), destroyed = st.isStewardDestroyed();
        ServerPlayer none = survivor(h), cure = survivor(h), destroy = survivor(h), late = survivor(h);
        try {
            st.forgetOnce("launched");
            st.forgetOnce(PortState.WARNED);
            st.setStewardDestroyed(false);
            Story.award(cure, "ending_cure");
            Story.award(destroy, "ending_destroy");
            Story.award(late, "ending_too_late");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.ending(none) == null && "cure".equals(com.tmac2k.allclear.port.PortEpilogue.ending(cure))
                    && "too_late".equals(com.tmac2k.allclear.port.PortEpilogue.ending(late)), "endings are read per player");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.feedFor(none) == com.tmac2k.allclear.block.PortScreenBlock.Feed.CLEAR, "no ending: STEWARD's clear skies");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.feedFor(cure) == com.tmac2k.allclear.block.PortScreenBlock.Feed.KNEEL, "the cure: the Restless kneeling");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.feedFor(destroy) == com.tmac2k.allclear.block.PortScreenBlock.Feed.DARK, "destroy: a dark Earth");
            st.firstTime(PortState.WARNED);
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.feedFor(none) == com.tmac2k.allclear.block.PortScreenBlock.Feed.HOLD
                    && com.tmac2k.allclear.port.PortEpilogue.feedFor(cure) == com.tmac2k.allclear.block.PortScreenBlock.Feed.KNEEL, "the hold for the rest, your ending for you");
            st.firstTime("launched");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.feedFor(cure) == com.tmac2k.allclear.block.PortScreenBlock.Feed.DEPARTED, "once they've gone, static for everyone");
            st.forgetOnce("launched");

            // The berth.
            com.tmac2k.allclear.port.PortEpilogue.berth(none);
            h.assertTrue(none.getInventory().countItem(ModItems.PILGRIM_PATCH.get()) == 0 && !Story.has(none, "berth_claimed"), "the berth is locked before an ending");
            com.tmac2k.allclear.port.PortEpilogue.berth(cure);
            h.assertTrue(cure.getInventory().countItem(ModItems.PILGRIM_PATCH.get()) == 1 && cure.getInventory().countItem(Items.WRITTEN_BOOK) == 1
                    && Story.has(cure, "berth_claimed"), "after an ending it gives the patch and the log");
            com.tmac2k.allclear.port.PortEpilogue.berth(cure);
            h.assertTrue(cure.getInventory().countItem(ModItems.PILGRIM_PATCH.get()) == 1 && cure.getInventory().countItem(Items.WRITTEN_BOOK) == 1, "only once, while you keep the log");
            cure.getInventory().clearContent();
            com.tmac2k.allclear.port.PortEpilogue.berth(cure);
            h.assertTrue(cure.getInventory().countItem(Items.WRITTEN_BOOK) == 1 && cure.getInventory().countItem(ModItems.PILGRIM_PATCH.get()) == 0, "a lost log is printed again, the patch isn't");

            // Keepsakes.
            none.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POPPY, 3));
            h.assertTrue(!com.tmac2k.allclear.port.PortEpilogue.keepsake(none, none.getMainHandItem()), "no keepsakes before an ending");
            cure.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POPPY, 3));
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.keepsake(cure, cure.getMainHandItem()) && cure.getMainHandItem().getCount() == 2
                    && Story.has(cure, "keepsake_delivered"), "a flower from Earth goes to Noor, one of them");
            h.assertTrue(!com.tmac2k.allclear.port.PortEpilogue.keepsake(cure, cure.getMainHandItem()), "one of each kind");
            ItemStack named = new ItemStack(Items.NAME_TAG);
            named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Ada"));
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.keepsakeKind(new ItemStack(Items.BREAD)) == null
                    && "name".equals(com.tmac2k.allclear.port.PortEpilogue.keepsakeKind(named)), "only keepsakes are keepsakes");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.keepsakeKind(new ItemStack(Items.NAME_TAG)) == null, "a blank name tag carries nobody's name");
            h.assertTrue("noor_keepsake_bell_cure".equals(com.tmac2k.allclear.port.PortEpilogue.keepsakeLine(cure, "bell"))
                    && "noor_keepsake_name_cure".equals(com.tmac2k.allclear.port.PortEpilogue.keepsakeLine(cure, "name")), "after the cure, the bell called them back");
            h.assertTrue("noor_keepsake_bell".equals(com.tmac2k.allclear.port.PortEpilogue.keepsakeLine(destroy, "bell"))
                    && "noor_keepsake_name".equals(com.tmac2k.allclear.port.PortEpilogue.keepsakeLine(destroy, "name"))
                    && "noor_keepsake_flower".equals(com.tmac2k.allclear.port.PortEpilogue.keepsakeLine(destroy, "flower")), "after any other ending, she says it plainer");

            // The log's note and added page: written to a crew member, or, once they've launched, to an empty port.
            h.assertTrue("book.allclear.marian_log.note".equals(com.tmac2k.allclear.port.PortEpilogue.noteKey(h.getLevel().getServer()))
                    && "book.allclear.marian_log.added_cure".equals(com.tmac2k.allclear.port.PortEpilogue.addedKey(h.getLevel().getServer(), "cure")), "Noor writes in the log");
            st.firstTime("launched");
            h.assertTrue("book.allclear.marian_log.note_launched".equals(com.tmac2k.allclear.port.PortEpilogue.noteKey(h.getLevel().getServer()))
                    && "book.allclear.marian_log.added_cure_launched".equals(com.tmac2k.allclear.port.PortEpilogue.addedKey(h.getLevel().getServer(), "cure"))
                    && "book.allclear.marian_log.added_too_late".equals(com.tmac2k.allclear.port.PortEpilogue.addedKey(h.getLevel().getServer(), "too_late")),
                    "after the launch, the note left by the last one out and the relay's page to an empty port");
            destroy.setItemInHand(InteractionHand.MAIN_HAND, named.copy());
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.keepsake(destroy, destroy.getMainHandItem()) && destroy.getMainHandItem().isEmpty(), "the empty office takes a keepsake too");
            st.forgetOnce("launched");

            // Each player's own view is sent when it changes, not every second; always when their client gets the room.
            var world = com.tmac2k.allclear.port.PortEpilogue.worldFeed(h.getLevel().getServer());
            com.tmac2k.allclear.port.PortEpilogue.refresh(none, d, world, false);
            h.assertTrue(!com.tmac2k.allclear.port.PortEpilogue.refresh(none, d, world, false), "nothing changed, nothing sent");
            Story.award(none, "ending_leave");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.refresh(none, d, world, false), "an ending changes what you see, so it's sent");
            h.assertTrue(com.tmac2k.allclear.port.PortEpilogue.refresh(none, d, world, true), "and the chunk arriving sends it again");

            // Noor's ending lines: in order, the silence explained only to a player who has told her.
            net.minecraft.nbt.CompoundTag pd = Port.data(destroy);
            pd.putBoolean("Said_noor_visit_first", true);
            h.assertTrue("noor_visit_ending_destroy".equals(PortTalk.nextLine(destroy, pd)), "the ending comes first, got " + PortTalk.nextLine(destroy, pd));
            pd.putBoolean("Said_noor_visit_ending_destroy", true);
            pd.putBoolean("Said_noor_visit_ending_destroy_2", true);
            h.assertTrue("noor_visit_ending_destroy_5".equals(PortTalk.nextLine(destroy, pd)), "untold, she doesn't know what the silence means, got " + PortTalk.nextLine(destroy, pd));
            Story.award(destroy, "report_warned");
            h.assertTrue("noor_visit_ending_destroy_3".equals(PortTalk.nextLine(destroy, pd)), "told, she does, got " + PortTalk.nextLine(destroy, pd));
            h.succeed();
        } finally {
            for (ServerPlayer p : new ServerPlayer[]{none, cure, destroy, late}) remove(h, p);
            st.forgetOnce("launched");
            st.forgetOnce(PortState.WARNED);
            if (launched) st.firstTime("launched");
            if (warned) st.firstTime(PortState.WARNED);
            st.setStewardDestroyed(destroyed);
            d.clearSite();
        }
    }

    /** Blocks of one kind on and just above the apron, between two local x. */
    private static int count(ServerLevel level, PortData d, net.minecraft.world.level.block.Block block, int x0, int x1) {
        int n = 0;
        for (int x = x0; x <= x1; x++)
            for (int z = PortSite.APRON_Z0; z <= PortSite.APRON_Z1; z++)
                for (int y = -1; y <= 3; y++)
                    if (level.getBlockState(Port.world(d, new BlockPos(x, y, z))).is(block)) n++;
        return n;
    }

    /** Solid blocks in the ship's column above its stand. */
    private static int solid(ServerLevel level, PortData d) {
        int n = 0;
        for (int x = PortSite.SHIP_X - 5; x <= PortSite.SHIP_X + 5; x++)
            for (int z = PortSite.SHIP_Z - 5; z <= PortSite.SHIP_Z + 5; z++)
                for (int y = 4; y <= 34; y++)
                    if (!level.getBlockState(Port.world(d, new BlockPos(x, y, z))).isAir()) n++;
        return n;
    }
}
