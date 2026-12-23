package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.story.Horizon;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.design.Horizon01;
import com.tmac2k.allclear.worldgen.design.HorizonDish;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Game tests for HORIZON-01 (Line of Sight, slice D). The site's rules read one saved site, so each test is its own
 * batch and raises the site afresh at one spot well off the test grid.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class HorizonGameTests {
    private static final String PLATFORM = "platform";
    private static final int DRAWN = 100;

    private HorizonGameTests() {}

    private static BlockPos spot;

    /** The site as it was left, drawn out past the compound, its chunks held. */
    private static BlockPos site(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        if (spot == null) {
            BlockPos at = h.absolutePos(BlockPos.ZERO);
            int x = (at.getX() & ~15) + 8, z = (at.getZ() - 4000 & ~15) + 8;
            level.getChunk(x >> 4, z >> 4);
            spot = new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
        }
        sweep(level);
        Horizon.place(level, spot);
        force(level, true);
        Horizon.drawNow(level, DRAWN);
        return spot;
    }

    private static void force(ServerLevel level, boolean on) {
        for (int cx = spot.getX() - DRAWN >> 4; cx <= spot.getX() + DRAWN >> 4; cx++)
            for (int cz = spot.getZ() - DRAWN >> 4; cz <= spot.getZ() + DRAWN >> 4; cz++) level.setChunkForced(cx, cz, on);
    }

    /** Whatever an earlier test woke in the bowl is gone before the next begins. */
    private static void sweep(ServerLevel level) {
        for (Entity e : level.getEntities((Entity) null, new AABB(spot).inflate(DRAWN + 40, 200, DRAWN + 40), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    private static ServerPlayer visitor(GameTestHelper h, BlockPos o, int x, int y, int z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.CREATIVE);
        p.teleportTo(h.getLevel(), o.getX() + x + 0.5, o.getY() + y, o.getZ() + z + 0.5, 0F, 0F);
        return p;
    }

    private static void done(GameTestHelper h, ServerPlayer... players) {
        for (ServerPlayer p : players) h.getLevel().getServer().getPlayerList().remove(p);
        sweep(h.getLevel());
        force(h.getLevel(), false);
        h.succeed();
    }

    private static BlockState at(GameTestHelper h, BlockPos o, int x, int y, int z) {
        return h.getLevel().getBlockState(o.offset(x, y, z));
    }

    private static boolean lit(GameTestHelper h, int zone) {
        var d = Horizon.data(h.getLevel());
        int seen = 0;
        for (var e : lamps(h).long2IntEntrySet()) {
            if (Horizon01.zone(e.getIntValue()) != zone) continue;
            seen++;
            if (h.getLevel().getBlockState(BlockPos.of(e.getLongKey())) != Horizon01.lamp(e.getIntValue(), true)) return false;
        }
        return seen > 0 && d.origin() != null;
    }

    private static it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap lamps(GameTestHelper h) {
        return Horizon.lamps(h.getLevel());
    }

    // ---------------------------------------------------------------- the dish's shape

    /** In every pose the dish clears its own tower, stays inside its swing, and has one socket for the lens. */
    @GameTest(template = PLATFORM, batch = "horizon_poses")
    public static void posesClearTheMount(GameTestHelper h) {
        for (int az = 0; az < HorizonDish.AZ_STEPS; az++)
            for (int el = 0; el < HorizonDish.EL_STEPS; el++) {
                int lens = 0;
                for (var e : HorizonDish.cells(az, el).long2ByteEntrySet()) {
                    int x = BlockPos.getX(e.getLongKey()), y = BlockPos.getY(e.getLongKey()), z = BlockPos.getZ(e.getLongKey());
                    h.assertTrue(!HorizonDish.mount(x, y, z), "pose " + az + "/" + el + " reaches into the mount at " + x + " " + y + " " + z);
                    h.assertTrue(Math.abs(x) < HorizonDish.REACH && Math.abs(z) < HorizonDish.REACH && y >= 12,
                            "pose " + az + "/" + el + " leaves its swing at " + x + " " + y + " " + z);
                    if (e.getByteValue() == HorizonDish.LENS) {
                        lens++;
                        h.assertTrue(e.getLongKey() == HorizonDish.lensCell(az, el), "pose " + az + "/" + el + ": the socket is not where lensCell says");
                    }
                }
                h.assertTrue(lens == 1, "pose " + az + "/" + el + " has " + lens + " lens sockets");
                if (el == 0) h.assertTrue(HorizonDish.lensCell(az, el) == HorizonDish.SOCKET.asLong(), "stowed at " + az + ", the socket is not over the mast");
            }
        h.assertTrue(HorizonDish.apart(3, 2, 3, 2) < 0.001 && HorizonDish.apart(3, 2, 4, 2) > 5, "apart() does not measure pointing");
        h.succeed();
    }

    // ---------------------------------------------------------------- the site as found

    /** The site as it was left: dark, stowed, nests in the bowl, every control in place, and a ladder all the way to the feed. */
    @GameTest(template = PLATFORM, batch = "horizon_found", timeoutTicks = 400)
    public static void siteStandsAsLeft(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        h.assertTrue(d.el() == 0 && d.az() != d.targetAz() && d.targetEl() >= 2, "left stowed, and not already pointing at the answer");
        for (int id = Horizon01.FUEL; id <= Horizon01.WHEEL_EL; id++) h.assertTrue(Horizon.control(level, id) != null, "control " + id + " is missing");
        for (int i = 0; i < 3; i++)
            h.assertTrue(d.heart(i) != Long.MIN_VALUE && level.getBlockState(BlockPos.of(d.heart(i))) == Horizon01.HEART, "nest " + i + " has no heart");
        h.assertTrue(!lamps(h).isEmpty(), "no lamps were reported");
        for (var e : lamps(h).long2IntEntrySet())
            h.assertTrue(level.getBlockState(BlockPos.of(e.getLongKey())) == Horizon01.lamp(e.getIntValue(), false), "a lamp is lit on a dead site: zone " + Horizon01.zone(e.getIntValue()));
        h.assertTrue(at(h, o, HorizonDish.SOCKET.getX(), HorizonDish.SOCKET.getY(), HorizonDish.SOCKET.getZ()).isAir(), "the lens socket is empty");
        // The climb: one ladder from the tower floor, through the deck and the dish's vertex, to the platform under the feed.
        for (int y = 0; y <= HorizonDish.PLATFORM_Y; y++) {
            BlockState s = at(h, o, 0, y, 1);
            h.assertTrue(s.is(Blocks.LADDER) && s.getValue(LadderBlock.FACING) == net.minecraft.core.Direction.SOUTH, "no ladder at y " + y + ": " + s);
        }
        h.assertTrue(at(h, o, 6, 0, 0).isAir() && at(h, o, 6, 1, 0).isAir(), "the tower door is open");
        h.assertTrue(at(h, o, 0, 0, 2).isAir() && at(h, o, 0, 1, 2).isAir(), "there is room to step onto the ladder");
        // Off the ladder into the bowl: somewhere above the vertex the cell south of the ladder is open with footing under it.
        boolean bowl = false;
        for (int y = HorizonDish.P + HorizonDish.V0; y <= HorizonDish.P + HorizonDish.V0 + 4; y++)
            bowl |= at(h, o, 0, y, 2).isAir() && at(h, o, 0, y + 1, 2).isAir() && !at(h, o, 0, y - 1, 2).isAir();
        h.assertTrue(bowl, "no way off the ladder into the bowl");
        // And onto the platform: open above the ladder's head, floor beside it, the socket within reach.
        int top = HorizonDish.PLATFORM_Y;
        h.assertTrue(at(h, o, 0, top + 1, 1).isAir() && at(h, o, 0, top + 2, 1).isAir(), "the ladder comes out through the platform");
        h.assertTrue(!at(h, o, 1, top, 1).isAir() && at(h, o, 1, top + 1, 1).isAir() && at(h, o, 1, top + 2, 1).isAir(), "there is platform to stand on beside the ladder");
        h.assertTrue(at(h, o, 0, top + 2, 0).isAir() && !at(h, o, 0, top + 4, 0).isAir() && !at(h, o, 1, top + 3, 0).isAir(), "the socket is open from below, in the horn, under the cabin");
        h.assertTrue(HorizonDish.SOCKET.getY() - top <= 4, "the socket is out of reach from the platform");
        // The buildings stand, with their rooms open.
        h.assertTrue(!at(h, o, 50, 2, -11).isAir() && at(h, o, 56, 1, 0).isAir(), "the control building");
        h.assertTrue(!at(h, o, 40, 3, 30).isAir() && at(h, o, 56, 1, 33).isAir(), "the generator hall");
        h.assertTrue(!at(h, o, 54, 2, -33).isAir() && at(h, o, 60, 1, -31).isAir(), "the bunkhouse");
        ServerPlayer p = visitor(h, o, 45, 0, 0);
        h.runAfterDelay(30, () -> {
            h.assertTrue(Story.has(p, Horizon.FOUND), "standing on the site finds it");
            h.assertTrue(!Horizon.turn(level, p, 1, 0), "the dish turned on a dead site");
            done(h, p);
        });
    }

    // ---------------------------------------------------------------- the stages

    /** The three nests go by hand; with the last of them the bowl is clear and everyone on the site is told. */
    @GameTest(template = PLATFORM, batch = "horizon_cleared", timeoutTicks = 400)
    public static void nestsMustGo(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        ServerPlayer p = visitor(h, o, 45, 0, 0);
        BlockPos debris = null;
        for (var e : Horizon.nest(level).long2IntEntrySet()) if (!level.getBlockState(BlockPos.of(e.getLongKey())).isAir()) debris = BlockPos.of(e.getLongKey());
        BlockPos heap = debris;
        h.assertTrue(heap != null, "the nests are only hearts");
        level.setBlock(BlockPos.of(d.heart(0)), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(BlockPos.of(d.heart(1)), Blocks.AIR.defaultBlockState(), 3);
        h.runAfterDelay(25, () -> {
            h.assertTrue(d.nestsDown() == 2 && !d.cleared() && !Story.has(p, Horizon.CLEARED), "two nests down is not a clear bowl");
            h.assertTrue(!level.getEntitiesOfClass(com.tmac2k.allclear.entity.RestlessEntity.class, new AABB(o).inflate(60, 120, 60)).isEmpty(),
                    "breaking a nest wakes what was in it");
            level.setBlock(BlockPos.of(d.heart(2)), Blocks.AIR.defaultBlockState(), 3);
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(d.cleared() && Story.has(p, Horizon.CLEARED), "the last nest clears the bowl");
            h.assertTrue(level.getBlockState(heap).isAir(), "what was heaped round the hearts has fallen apart");
            done(h, p);
        });
    }

    /** Power by hand, in order: fuel then three pulls, the yard's breakers in the order the note gives, the bus, the console. */
    @GameTest(template = PLATFORM, batch = "horizon_power", timeoutTicks = 400)
    public static void powerComesUpInOrder(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        ServerPlayer p = visitor(h, o, 56, 0, 30);
        Horizon.use(level, p, Horizon01.START, false);
        h.assertTrue(d.power() == 0, "it started with the fuel cock shut");
        Horizon.use(level, p, Horizon01.BREAKER_INCOMER, false);
        h.assertTrue(d.power() == 0 && !lit(h, Horizon01.YARD), "a breaker closed on a dead generator");
        Horizon.use(level, p, Horizon01.FUEL, false);
        Horizon.use(level, p, Horizon01.START, false);
        Horizon.use(level, p, Horizon01.START, false);
        h.assertTrue(d.power() == 0 && !lit(h, Horizon01.GEN), "it caught before the third pull");
        Horizon.use(level, p, Horizon01.START, false);
        h.assertTrue(d.power() == 1 && lit(h, Horizon01.GEN), "third pull: the generator runs and the hall lights");
        h.assertTrue(level.getBlockState(Horizon.control(level, Horizon01.START)).getValue(LeverBlock.POWERED), "the start lever stays over");
        h.assertTrue(!lit(h, Horizon01.YARD) && !lit(h, Horizon01.CTRL), "only the hall is lit");
        // Feeder first: everything trips.
        Horizon.use(level, p, Horizon01.BREAKER_INCOMER, false);
        Horizon.use(level, p, Horizon01.BREAKER_FEEDER, false);
        h.assertTrue(d.power() == 1, "the yard closed out of order");
        Horizon.use(level, p, Horizon01.BREAKER_T1, false);
        h.assertTrue(d.power() == 1, "the trip left the incomer closed");
        Horizon.use(level, p, Horizon01.BUS, false);
        Horizon.use(level, p, Horizon01.CONSOLE, false);
        h.assertTrue(d.power() == 1 && !Story.has(p, Horizon.POWER), "the console came up without the yard");
        Horizon.use(level, p, Horizon01.BREAKER_INCOMER, false);
        Horizon.use(level, p, Horizon01.BREAKER_T1, false);
        Horizon.use(level, p, Horizon01.BREAKER_FEEDER, false);
        h.assertTrue(d.power() == 2 && lit(h, Horizon01.YARD) && !lit(h, Horizon01.CTRL), "the yard is live and the road lamps are on");
        Horizon.use(level, p, Horizon01.CONSOLE, false);
        h.assertTrue(d.power() == 2, "the console came up without the bus");
        Horizon.use(level, p, Horizon01.BUS, false);
        Horizon.use(level, p, Horizon01.CONSOLE, false);
        h.assertTrue(d.power() == 3 && lit(h, Horizon01.CTRL) && Story.has(p, Horizon.POWER), "the console is up");
        h.assertTrue(!lit(h, Horizon01.VALLEY) && !lit(h, Horizon01.LINK), "the valley stays dark until the dish finds something");
        // A lever somebody knocks back is put right, and a control cannot be taken away.
        BlockPos bus = Horizon.control(level, Horizon01.BUS);
        level.setBlock(bus, Blocks.AIR.defaultBlockState(), 3);
        h.runAfterDelay(60, () -> {
            h.assertTrue(level.getBlockState(bus).is(Blocks.LEVER) && level.getBlockState(bus).getValue(LeverBlock.POWERED), "the bus breaker was not put back");
            done(h, p);
        });
    }

    /** Domeglass in the feed horn's mouth is the lens. */
    @GameTest(template = PLATFORM, batch = "horizon_lens", timeoutTicks = 400)
    public static void lensSeats(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        ServerPlayer p = visitor(h, o, 45, 0, 0);
        level.setBlock(o.offset(HorizonDish.SOCKET), Blocks.GLASS.defaultBlockState(), 3);
        h.runAfterDelay(15, () -> {
            h.assertTrue(!d.lens(), "any glass will not do");
            level.setBlock(o.offset(HorizonDish.SOCKET), ModBlocks.DOMEGLASS.get().defaultBlockState(), 3);
        });
        h.runAfterDelay(35, () -> {
            h.assertTrue(d.lens() && Story.has(p, Horizon.LENS), "domeglass in the socket is the lens");
            done(h, p);
        });
    }

    /** The link needs two of the net's ground stations, and the console says how many answer. */
    @GameTest(template = PLATFORM, batch = "horizon_link", timeoutTicks = 400)
    public static void linkNeedsTwoStations(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        AllClearState state = AllClearState.get(level);
        List<String> theirs = List.copyOf(state.keysStarting(Horizon.NET_PREFIX));
        for (String k : theirs) state.forgetOnce(k);
        ServerPlayer p = visitor(h, o, 55, 0, 4);
        Horizon.use(level, p, Horizon01.NET, false);
        h.assertTrue(!d.linked(), "a dead console linked the net");
        Horizon.stage(level, "lens", p);
        h.assertTrue(d.power() == 3 && d.lens() && !d.linked(), "the dev stage did not stop before the link");
        Horizon.use(level, p, Horizon01.NET, false);
        h.assertTrue(!d.linked() && !Story.has(p, Horizon.LINKED), "linked with no stations");
        state.firstTime(Horizon.NET_PREFIX + "test_one");
        Horizon.use(level, p, Horizon01.NET, false);
        h.assertTrue(!d.linked(), "linked with one station");
        Horizon.settle(level);
        h.assertTrue(!Horizon.turn(level, p, 1, 0), "the dish turned without a baseline");
        state.firstTime(Horizon.NET_PREFIX + "test_two");
        Horizon.use(level, p, Horizon01.NET, false);
        h.assertTrue(d.linked() && Story.has(p, Horizon.LINKED) && lit(h, Horizon01.LINK), "two stations link the net");
        state.forgetOnce(Horizon.NET_PREFIX + "test_one");
        state.forgetOnce(Horizon.NET_PREFIX + "test_two");
        for (String k : theirs) state.firstTime(k);
        done(h, p);
    }

    /** The dish is turned by hand, a step at a time; the signal rises as it comes round; at lock the valley lights and the ring is found. */
    @GameTest(template = PLATFORM, batch = "horizon_lock", timeoutTicks = 600)
    public static void lockFindsTheRing(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        AllClearState state = AllClearState.get(level);
        boolean had = state.has(Horizon.CANOPY_KEY);
        state.forgetOnce(Horizon.CANOPY_KEY);
        ServerPlayer p = visitor(h, o, 55, 0, 1);
        Horizon.stage(level, "linked", p);
        h.assertTrue(d.signal() > 0 && d.signal() < 100 && !d.locked(), "ready to turn, and not yet on it: " + d.signal());
        h.assertTrue(at(h, o, HorizonDish.SOCKET.getX(), HorizonDish.SOCKET.getY(), HorizonDish.SOCKET.getZ()).is(ModBlocks.DOMEGLASS.get()), "the lens is in the stowed dish");
        // Down to the right elevation, then round the short way.
        int before = d.signal();
        while (d.el() < d.targetEl()) {
            Horizon.settle(level);
            h.assertTrue(Horizon.turn(level, p, 0, 1), "the elevation wheel did not move the dish");
        }
        h.assertTrue(!Horizon.turn(level, p, 0, 1), "the drive moved again before it had stopped");
        h.assertTrue(!at(h, o, HorizonDish.SOCKET.getX(), HorizonDish.SOCKET.getY(), HorizonDish.SOCKET.getZ()).is(ModBlocks.DOMEGLASS.get()), "the dish did not move");
        h.assertTrue(level.getBlockState(o.offset(BlockPos.of(HorizonDish.lensCell(d.az(), d.el())))).is(ModBlocks.DOMEGLASS.get()), "the lens went with the dish");
        int cw = d.targetAz() - d.az() & 15, step = cw <= 8 ? 1 : -1;
        int last = d.signal();
        while (d.az() != d.targetAz()) {
            Horizon.settle(level);
            h.assertTrue(!d.locked(), "locked before it was on the target");
            h.assertTrue(Horizon.turn(level, p, step, 0), "the azimuth wheel did not move the dish");
            h.assertTrue(d.signal() >= last, "the signal fell as the dish came round");
            last = d.signal();
        }
        h.assertTrue(d.locked() && d.signal() == 100 && d.meter() == 8 && before < 100, "on the target, the dish locks");
        h.assertTrue(state.has(Horizon.CANOPY_KEY), "the world knows the ring is found");
        Horizon.settle(level);
        h.assertTrue(!Horizon.turn(level, p, 1, 0), "a locked dish was turned away");
        for (var e : HorizonDish.cells(d.az(), d.el()).long2ByteEntrySet()) {
            BlockPos c = o.offset(BlockPos.of(e.getLongKey()));
            if (HorizonDish.mount(c.getX() - o.getX(), c.getY() - o.getY(), c.getZ() - o.getZ())) continue;
            if (e.getByteValue() == HorizonDish.PANEL) h.assertTrue(!level.getBlockState(c).isAir(), "a hole in the dish at " + c);
        }
        h.runAfterDelay(140, () -> {
            h.assertTrue(Story.has(p, Horizon.CANOPY_FOUND), "the lock awards canopy_found");
            h.assertTrue(d.valley() == 4 && lit(h, Horizon01.VALLEY) && lit(h, Horizon01.LOCK), "the valley is lit");
            if (!had) state.forgetOnce(Horizon.CANOPY_KEY);
            done(h, p);
        });
    }

    /** Somebody who spoke to Marian Colony before there was an ear is given all of it, and nothing waits on the dish. */
    @GameTest(template = PLATFORM, batch = "horizon_retro")
    public static void oldSavesAreNotBlocked(GameTestHelper h) {
        ServerPlayer fresh = h.makeMockServerPlayerInLevel(), old = h.makeMockServerPlayerInLevel();
        Story.award(old, "marian_contact");
        Horizon.retro(fresh);
        Horizon.retro(old);
        for (String e : new String[]{Horizon.FOUND, Horizon.CLEARED, Horizon.POWER, Horizon.LENS, Horizon.LINKED, Horizon.CANOPY_FOUND}) {
            h.assertTrue(Story.has(old, e), "an old save is missing " + e);
            h.assertTrue(!Story.has(fresh, e), "a new player was given " + e);
        }
        h.getLevel().getServer().getPlayerList().remove(fresh);
        h.getLevel().getServer().getPlayerList().remove(old);
        h.succeed();
    }
}
