package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Horizon;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.Thoughts;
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
        // A test that failed leaves its visitors standing where they were.
        for (ServerPlayer left : List.copyOf(level.players())) if (left.blockPosition().closerThan(spot, 400)) level.getServer().getPlayerList().remove(left);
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
        for (int id = Horizon01.FUEL; id <= Horizon01.LOCK_RELAY; id++) h.assertTrue(Horizon.control(level, id) != null, "control " + id + " is missing");
        for (int i = 0; i < 3; i++)
            h.assertTrue(d.heart(i) != Long.MIN_VALUE && level.getBlockState(BlockPos.of(d.heart(i))) == Horizon01.HEART, "nest " + i + " has no heart");
        for (int i = 0; i < 3; i++)
            for (var dir : net.minecraft.core.Direction.values())
                h.assertTrue(!level.getBlockState(BlockPos.of(d.heart(i)).relative(dir)).isAir(), "nest " + i + "'s heart shows on its " + dir + " side");
        h.assertTrue(!lamps(h).isEmpty(), "no lamps were reported");
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++)
            h.assertTrue(at(h, o, Horizon01.PAD[0] + x, 0, Horizon01.PAD[2] + z).isAir() && !at(h, o, Horizon01.PAD[0] + x, -1, Horizon01.PAD[2] + z).isAir(), "the lighter's pad is not clear at " + x + ", " + z);
        h.assertTrue(Horizon.pad(level) == null, "nobody lands at a dead site");
        for (var e : lamps(h).long2IntEntrySet())
            h.assertTrue(level.getBlockState(BlockPos.of(e.getLongKey())) == Horizon01.lamp(e.getIntValue(), false), "a lamp is lit on a dead site: zone " + Horizon01.zone(e.getIntValue()));
        h.assertTrue(at(h, o, HorizonDish.SOCKET.getX(), HorizonDish.SOCKET.getY(), HorizonDish.SOCKET.getZ()) == HorizonDish.OLD_LENS, "the cracked lens is still in the horn");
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
            h.assertTrue(!Horizon.turn(level, 1, 0), "the dish turned on a dead site");
            // The gate's book: opened twice, signed once.
            BlockPos book = o.offset(100, 0, 25);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(book), net.minecraft.core.Direction.UP, book, false);
            for (int k = 0; k < 2; k++)
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, book, hit));
            var pages = ((net.minecraft.world.level.block.entity.LecternBlockEntity) level.getBlockEntity(book)).getBook().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).pages();
            h.assertTrue(pages.size() == 3, "the visitors' book has one page more for one visitor: " + pages.size());
            done(h, p);
        });
    }

    // ---------------------------------------------------------------- the stages

    /** The nests can still be broken by hand before the lever is touched; with the last of them the bowl is clear and everyone on the site is told. */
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

    /** One lever, one fight: pulling it brings the site up and shakes the nests out; with the last of what came down beaten, the dish finds the ring by itself. */
    @GameTest(template = PLATFORM, batch = "horizon_power", timeoutTicks = 1800)
    public static void oneLeverDoesTheRest(GameTestHelper h) {
        var ringWas = Horizon.RING;
        Horizon.RING = l -> null;
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        AllClearState state = AllClearState.get(level);
        boolean had = state.has(Horizon.CANOPY_KEY);
        List<String> theirs = List.copyOf(state.keysStarting(Horizon.NET_PREFIX));
        for (String k : theirs) state.forgetOnce(k);
        ServerPlayer p = visitor(h, o, 55, 0, 1);
        for (int id : new int[]{Horizon01.FUEL, Horizon01.START, Horizon01.BREAKER_FEEDER, Horizon01.BUS}) Horizon.use(level, p, id);
        h.assertTrue(d.power() == 0, "nothing out in the yard has to be touched, or does anything");
        Story.award(p, Horizon.FOUND);
        var card = com.tmac2k.allclear.story.Guidance.current(p);
        h.assertTrue(card.id().equals("ear_start") && card.target().pos().equals(Horizon.control(level, Horizon01.CONSOLE)), "from the start the card points at the lever, got " + card);
        BlockPos heart = BlockPos.of(d.heart(0));
        Horizon.use(level, p, Horizon01.CONSOLE);
        h.assertTrue(d.power() == 3 && d.linked() && lit(h, Horizon01.GEN) && lit(h, Horizon01.YARD) && lit(h, Horizon01.CTRL), "one pull: the whole site is up, with no station of the net answering");
        for (String e : new String[]{Horizon.POWER, Horizon.LENS, Horizon.LINKED}) h.assertTrue(Story.has(p, e), "and " + e + " is theirs");
        h.assertTrue(level.getBlockState(Horizon.control(level, Horizon01.CONSOLE)).getValue(LeverBlock.POWERED), "the lever stays over");
        h.assertTrue(level.getBlockState(heart) != Horizon01.HEART, "the nests are shaken out of the dish");
        h.assertTrue(Horizon.pack(level).size() == 3 && !d.cleared() && !Story.has(p, Horizon.CLEARED), "three come down for one player: " + Horizon.pack(level).size());
        for (var r : Horizon.pack(level)) h.assertTrue(level.noCollision(r) && !r.isSunlit(), "each stands clear of the walls, and the sun does not call it off: " + r.blockPosition().subtract(o).toShortString());
        Horizon.use(level, p, Horizon01.CONSOLE);
        h.assertTrue(Horizon.pack(level).size() == 3, "pulling it again sends nobody else");
        BlockPos bus = Horizon.control(level, Horizon01.BUS);
        level.setBlock(bus, Blocks.AIR.defaultBlockState(), 3);
        int az = d.az(), el = d.el();
        h.runAfterDelay(60, () -> h.assertTrue(level.getBlockState(bus).is(Blocks.LEVER), "a control taken away is put back"));
        h.runAfterDelay(120, () -> {
            var pack = Horizon.pack(level);
            h.assertTrue(pack.size() == 3 && d.az() == az && d.el() == el, "the dish waits while they stand");
            h.assertTrue(pack.get(0).hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "they can be seen through the walls");
            var fight = com.tmac2k.allclear.story.Guidance.current(p);
            h.assertTrue(fight.id().equals("ear_clear") && fight.target() != null, "the card says to fight, got " + fight);
            pack.get(0).teleportTo(o.getX() + 0.5, o.getY() + 60, o.getZ() + 0.5);
        });
        h.runAfterDelay(160, () -> {
            for (var r : Horizon.pack(level)) h.assertTrue(r.getY() < o.getY() + 14, "one that has strayed is brought back");
            for (var r : Horizon.pack(level)) r.kill();
        });
        h.runAfterDelay(230, () -> h.assertTrue(d.cleared() && Story.has(p, Horizon.CLEARED), "the last one down clears the dish"));
        h.runAfterDelay(860, () -> h.assertTrue(d.locked() && d.az() == d.targetAz() && d.el() == d.targetEl(), "it has brought itself round and locked: " + d.stopped));
        h.runAfterDelay(860 + Horizon.SEQUENCE_TICKS + 40, () -> {
            h.assertTrue(Thoughts.had(p, "horizon_whisper"), "the whisper was heard");
            h.assertTrue(Story.has(p, Horizon.CANOPY_FOUND) && told(p, "horizon_ring"), "and the ring is found, from where they stand");
            Horizon.RING = ringWas;
            for (String k : theirs) state.firstTime(k);
            if (!had) state.forgetOnce(Horizon.CANOPY_KEY);
            done(h, p);
        });
    }

    /** A line the player has had, or that is waiting its turn to be shown. */
    private static boolean told(ServerPlayer p, String id) {
        return Thoughts.had(p, id) || Thoughts.queuedIds(p).contains(id);
    }

    private static void night(ServerLevel level, boolean night) {
        level.setDayTime(level.getDayTime() - Math.floorMod(level.getDayTime(), 24000L) + (night ? 14000 : 6000));
    }

    /** Turns the dish onto its target a step at a time, checking each, and returns with seven lamps standing. */
    private static void onto(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        while (d.el() < d.targetEl()) {
            Horizon.settle(level);
            h.assertTrue(Horizon.turn(level, 0, 1), "the dish did not tip");
        }
        int step = (d.targetAz() - d.az() & 15) <= 8 ? 1 : -1, last = d.signal();
        while (d.az() != d.targetAz()) {
            Horizon.settle(level);
            h.assertTrue(Horizon.turn(level, step, 0), "the dish did not turn");
            h.assertTrue(d.signal() >= last, "the signal fell as the dish came round");
            last = d.signal();
        }
        Horizon.settle(level);
    }

    /**
     * The dish turns a step at a time; the signal rises as it comes round; on the target seven lamps stand, and then it
     * locks. The valley lights in its own time, and the ring is found when the lock has played out.
     */
    @GameTest(template = PLATFORM, batch = "horizon_lock", timeoutTicks = 1200)
    public static void lockFindsTheRing(GameTestHelper h) {
        var ringWas = Horizon.RING;
        Horizon.RING = l -> null;
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        AllClearState state = AllClearState.get(level);
        boolean had = state.has(Horizon.CANOPY_KEY);
        state.forgetOnce(Horizon.CANOPY_KEY);
        state.forgetOnce(Horizon.SEEN_KEY);   // another batch may have seen the ring already
        long day = level.getDayTime();
        ServerPlayer p = visitor(h, o, 55, 0, 1);
        Horizon.stage(level, "linked", p);
        h.assertTrue(d.signal() < 100 && !d.locked() && !d.onTarget(), "ready to turn, and not yet on it: " + d.signal());
        int az0 = d.az(), el0 = d.el();
        Horizon.settle(level);
        h.assertTrue(Horizon.turn(level, 0, 1), "the elevation wheel did not move the dish");
        h.assertTrue(!Horizon.turn(level, 0, 1), "the drive moved again before it had stopped");
        h.assertTrue(level.getBlockState(o.offset(BlockPos.of(HorizonDish.lensCell(d.az(), d.el())))) == HorizonDish.OLD_LENS, "the lens went with the dish");
        // Nothing of the old pose is left hanging where the dish was.
        var now = HorizonDish.cells(d.az(), d.el());
        for (var e : HorizonDish.cells(az0, el0).long2ByteEntrySet())
            if (!now.containsKey(e.getLongKey())) h.assertTrue(level.getBlockState(o.offset(BlockPos.of(e.getLongKey()))).isAir(), "a block of the old pose was left behind");
        onto(h);
        h.assertTrue(d.onTarget() && !d.locked() && d.signal() == 100 && d.meter() == 7, "on the target: seven lamps, and and not locked yet");
        h.assertTrue(!Story.has(p, Horizon.CANOPY_FOUND) && !state.has(Horizon.CANOPY_KEY), "turning alone found the ring");
        h.assertTrue(!state.has(Horizon.SEEN_KEY), "the ring was on the chart before anybody saw it");
        night(level, true);
        Horizon.settle(level);
        Horizon.driveNow(level);
        h.assertTrue(d.locked() && d.meter() == 8 && state.has(Horizon.CANOPY_KEY), "the relay closes: the world knows the ring is found");
        h.assertTrue(d.valley() == 0 && !lit(h, Horizon01.VALLEY) && !Story.has(p, Horizon.CANOPY_FOUND), "the valley waits for the dish to light");
        Horizon.settle(level);
        h.assertTrue(!Horizon.turn(level, 1, 0), "a locked dish was turned away");
        for (var e : HorizonDish.cells(d.az(), d.el()).long2ByteEntrySet()) {
            BlockPos c = o.offset(BlockPos.of(e.getLongKey()));
            if (e.getByteValue() == HorizonDish.PANEL) h.assertTrue(!level.getBlockState(c).isAir(), "a hole in the dish at " + c);
        }
        h.runAfterDelay(100, () -> h.assertTrue(d.valley() >= 1 && d.valley() < 4, "the valley lights a wave at a time: " + d.valley()));
        h.runAfterDelay(200, () -> {
            h.assertTrue(d.valley() == 1 && lit(h, Horizon01.VALLEY) && !lit(h, Horizon01.VALLEY + 3) && lit(h, Horizon01.LOCK), "the pad is lit; the valley waits for somebody to walk out: " + d.valley());
            h.assertTrue(!Story.has(p, Horizon.CANOPY_FOUND), "the reward came before the whisper");
        });
        h.runAfterDelay(Horizon.SEQUENCE_TICKS + 30, () -> {
            h.assertTrue(Thoughts.had(p, "horizon_whisper"), "the whisper was never heard");
            // Out under the sky, for the valley.
            p.teleportTo(level, o.getX() + 45.5, o.getY(), o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(Horizon.SEQUENCE_TICKS + 60, () -> h.assertTrue(d.valley() >= 2 && Story.has(p, Horizon.CANOPY_FOUND), "the ring is found, and the valley rolls out: " + d.valley()));
        h.runAfterDelay(Horizon.SEQUENCE_TICKS + 240, () -> {
            h.assertTrue(d.valley() == 4 && lit(h, Horizon01.VALLEY + 3), "the whole valley is lit once somebody is out in it");
            h.assertTrue(Story.has(p, Horizon.CANOPY_FOUND) && told(p, "horizon_ring"), "the ring is found when the lock has played out");
            h.assertTrue(state.has(Horizon.SEEN_KEY), "the ring goes on the chart once it is found");
            Horizon.RING = ringWas;
            if (!had) state.forgetOnce(Horizon.CANOPY_KEY);
            level.setDayTime(day);
            done(h, p);
        });
    }

    /** A world stopped between the lock and the end of the wave comes back with the valley lit, and a late arrival is given all of it. */
    @GameTest(template = PLATFORM, batch = "horizon_restart", timeoutTicks = 600)
    public static void restartAfterTheLock(GameTestHelper h) {
        var ringWas = Horizon.RING;
        Horizon.RING = l -> null;
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        AllClearState state = AllClearState.get(level);
        boolean had = state.has(Horizon.CANOPY_KEY);
        long day = level.getDayTime();
        ServerPlayer p = visitor(h, o, 55, 0, 1);
        Horizon.stage(level, "linked", p);
        onto(h);
        night(level, true);
        Horizon.driveNow(level);
        h.assertTrue(d.locked(), "the relay did not close");
        h.runAfterDelay(20, () -> {
            h.assertTrue(d.valley() < 4, "the wave had already finished");
            // Saved and loaded as it stands: nothing of the lock is lost, and nothing depends on a block id.
            net.minecraft.nbt.CompoundTag junk = new net.minecraft.nbt.CompoundTag();
            junk.putLongArray("ControlBlocks", new long[]{1, 2, 3, 4});
            var r = Horizon.reloaded(level, junk);
            h.assertTrue(r.locked() && r.power() == 3 && r.linked() && r.cleared() && r.az() == d.az() && r.el() == d.el()
                    && r.targetAz() == d.targetAz() && r.targetEl() == d.targetEl() && r.valley() == d.valley() && o.equals(r.origin()), "the site did not come back as it was saved");
            h.getLevel().getServer().getPlayerList().remove(p);
            Horizon.restart(level);
        });
        h.runAfterDelay(110, () -> {
            h.assertTrue(d.valley() == 4 && lit(h, Horizon01.VALLEY) && lit(h, Horizon01.VALLEY + 3) && lit(h, Horizon01.LOCK), "after a restart the valley is lit");
            boolean beacons = false;
            for (var e : HorizonDish.cells(d.az(), d.el()).long2ByteEntrySet())
                if (e.getByteValue() == HorizonDish.BEACON) beacons |= level.getBlockState(o.offset(BlockPos.of(e.getLongKey()))) == HorizonDish.BEACON_LIT;
            h.assertTrue(beacons, "after a restart the dish's own lamps are lit");
            h.assertTrue(level.getBlockState(Horizon.control(level, Horizon01.LOCK_RELAY)).getValue(LeverBlock.POWERED), "the relay is still closed");
            ServerPlayer late = visitor(h, o, 45, 0, 0);
            h.runAfterDelay(40, () -> {
                for (String e : new String[]{Horizon.FOUND, Horizon.CLEARED, Horizon.POWER, Horizon.LENS, Horizon.LINKED, Horizon.CANOPY_FOUND})
                    h.assertTrue(Story.has(late, e), "a late arrival is missing " + e);
                h.assertTrue(told(late, "horizon_late") && told(late, "horizon_bearing_" + d.az()), "a late arrival is told what they walked into, and the bearing");
                Horizon.RING = ringWas;
                if (!had) state.forgetOnce(Horizon.CANOPY_KEY);
                level.setDayTime(day);
                done(h, late);
            });
        });
    }

    /** The dish looks where the ring really is, whenever that becomes known, and never changes its mind afterwards. */
    @GameTest(template = PLATFORM, batch = "horizon_bearing", timeoutTicks = 400)
    public static void bearingFollowsTheRing(GameTestHelper h) {
        var was = Horizon.RING;
        try {
            Horizon.RING = l -> null;
            BlockPos o = site(h);
            ServerLevel level = h.getLevel();
            var d = Horizon.data(level);
            int az = d.targetAz(), el = d.targetEl();
            Horizon.aim(level);
            h.assertTrue(d.targetAz() == az && d.targetEl() == el && Horizon.target(level) == null, "with no ring the bearing is the world's own and stays put");
            // Due east, fifty degrees up.
            BlockPos ring = o.offset(3000, HorizonDish.P + 3575, 0);
            Horizon.RING = l -> ring;
            Horizon.aim(level);
            h.assertTrue(d.targetAz() == 4 && d.targetEl() == 2 && Horizon.bearing(level).equals("E 50"), "the dish does not look at the ring: " + Horizon.bearing(level));
            Horizon.RING = l -> o.offset(0, 4000, -3000);
            Horizon.aim(level);
            h.assertTrue(d.targetAz() == 4 && d.targetEl() == 2, "the target moved after it was taken");
            // A ring with no height of its own gives a compass point and keeps the world's elevation.
            Horizon.RING = l -> o.offset(-2000, 0, 2000);
            site(h);
            h.assertTrue(d.targetAz() == 10 && d.targetEl() == el, "a ring on the ground: " + Horizon.bearing(level));
            done(h);
        } finally {
            Horizon.RING = was;
        }
    }

    /** Height alone does not stop the drive: only somebody on or in the dish does. */
    @GameTest(template = PLATFORM, batch = "horizon_occupied", timeoutTicks = 400)
    public static void onlyTheDishIsKeptClear(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        var d = Horizon.data(level);
        ServerPlayer p = visitor(h, o, 55, 0, 1), above = visitor(h, o, 0, HorizonDish.P + HorizonDish.REACH + 40, 0);
        Horizon.stage(level, "linked", p);
        Horizon.settle(level);
        h.assertTrue(Horizon.turn(level, 1, 0), "somebody flying over the dish stopped it for ever");
        above.teleportTo(level, o.getX() + 60.5, o.getY() + 90, o.getZ() + 0.5, 0F, 0F);
        Horizon.settle(level);
        h.assertTrue(Horizon.turn(level, 1, 0), "somebody on a tower beside the dish stopped it");
        above.teleportTo(level, o.getX() + 0.5, o.getY() + HorizonDish.P + HorizonDish.V0 + 1, o.getZ() + 3.5, 0F, 0F);
        Horizon.settle(level);
        int az = d.az();
        h.assertTrue(!Horizon.turn(level, 1, 0) && d.az() == az && "occupied".equals(d.stopped), "the dish turned with somebody standing in the bowl: " + d.stopped);
        above.teleportTo(level, o.getX() + 45.5, o.getY(), o.getZ() + 0.5, 0F, 0F);
        h.assertTrue(Horizon.turn(level, 1, 0), "the dish stayed stopped after they climbed down: " + d.stopped);
        done(h, p, above);
    }

    /** No blast takes a control, the block it hangs on, or any of the dish; and a control cannot be dug round. */
    @GameTest(template = PLATFORM, batch = "horizon_blast", timeoutTicks = 400)
    public static void blastsSpareTheControls(GameTestHelper h) {
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        BlockPos bus = Horizon.control(level, Horizon01.BUS), wheel = Horizon.control(level, Horizon01.WHEEL_AZ), socket = o.offset(HorizonDish.SOCKET);
        BlockState lever = level.getBlockState(bus), behind = level.getBlockState(bus.south()), lens = level.getBlockState(socket);
        h.assertTrue(lens == HorizonDish.OLD_LENS, "the cracked lens is in the horn");
        h.assertTrue(Horizon.keeps(level, bus) && Horizon.keeps(level, bus.south()) && Horizon.keeps(level, socket) && !Horizon.keeps(level, o.offset(45, 0, 0)), "what the site keeps");
        level.explode(null, bus.getX() + 0.5, bus.getY() + 0.5, bus.getZ() - 0.5, 6F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        level.explode(null, wheel.getX() + 0.5, wheel.getY() + 1.5, wheel.getZ() + 0.5, 6F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        level.explode(null, socket.getX() + 0.5, socket.getY() - 1.5, socket.getZ() + 0.5, 6F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        h.assertTrue(level.getBlockState(bus) == lever && level.getBlockState(bus.south()) == behind, "a blast took the bus breaker or its wall");
        h.assertTrue(level.getBlockState(wheel) == Horizon01.controlState(Horizon01.WHEEL_AZ, false), "a blast took a hand wheel");
        h.assertTrue(level.getBlockState(socket) == lens, "a blast took the lens out of the horn");
        for (var e : HorizonDish.cells(Horizon.data(level).az(), 0).long2ByteEntrySet())
            if (e.getByteValue() == HorizonDish.HORN) h.assertTrue(!level.getBlockState(o.offset(BlockPos.of(e.getLongKey()))).isAir(), "a blast holed the feed horn");
        // A piston set to shove the wall out from behind the breaker does nothing.
        BlockPos piston = bus.south().south(), power = piston.south();
        BlockState pistonWas = level.getBlockState(piston), powerWas = level.getBlockState(power);
        level.setBlock(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
        level.setBlock(power, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        h.runAfterDelay(20, () -> {
            h.assertTrue(level.getBlockState(bus) == lever && level.getBlockState(bus.south()) == behind, "a piston moved the breaker's wall");
            level.setBlock(power, powerWas, 3);
            level.setBlock(piston, pistonWas, 3);
            done(h);
        });
    }

    /** Ground the site may not stand on, chunks that are somebody's, and a home found in the far half of the footprint after the draw began. */
    @GameTest(template = PLATFORM, batch = "horizon_siting", timeoutTicks = 600)
    public static void sitingLeavesHomesAlone(GameTestHelper h) {
        h.assertTrue(!Horizon.buildableGround(1, 0, 0) && !Horizon.buildableGround(1, 0, 7) && Horizon.buildableGround(1, 0, 8), "wet ground is the last resort, and the search does end");
        h.assertTrue(Horizon.buildableGround(0, 20, 0) && !Horizon.buildableGround(0, 21, 0) && Horizon.buildableGround(0, 21, 1), "the slope limit eases as the search widens");
        h.assertTrue(!Horizon.buildableGround(0, 41, 4) && Horizon.buildableGround(0, 200, 5), "steep ground is graded once level ground has been looked for");
        // The world's own block entities are nobody's: nests and hives, wild modded nests, a couple of stray machines.
        net.minecraft.nbt.CompoundTag wild = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag wildBes = new net.minecraft.nbt.ListTag();
        for (String id : new String[]{"minecraft:beehive", "minecraft:decorated_pot", "minecraft:brushable_block", "minecraft:sculk_sensor", "productivebees:sugarbag_nest",
                "productivebees:sugarbag_nest", "productivebees:sugarbag_nest", "productivebees:sugarbag_nest", "mekanism:machine", "mekanism:machine"}) {
            net.minecraft.nbt.CompoundTag be = new net.minecraft.nbt.CompoundTag();
            be.putString("id", id);
            wildBes.add(be);
        }
        wild.put("block_entities", wildBes);
        h.assertTrue(!Horizon.somebodys(wild), "wilderness read as somebody's");
        net.minecraft.nbt.CompoundTag third = new net.minecraft.nbt.CompoundTag();
        third.putString("id", "mekanism:machine");
        wildBes.add(third);
        h.assertTrue(Horizon.somebodys(wild), "three machines in a chunk are a base");
        net.minecraft.nbt.CompoundTag chunk = new net.minecraft.nbt.CompoundTag();
        h.assertTrue(!Horizon.somebodys(chunk), "an empty chunk is nobody's");
        chunk.putLong("InhabitedTime", 20L * 60 * 30);
        h.assertTrue(Horizon.somebodys(chunk), "half an hour lived in a chunk makes it somebody's");
        chunk.putLong("InhabitedTime", 0);
        net.minecraft.nbt.ListTag bes = new net.minecraft.nbt.ListTag();
        net.minecraft.nbt.CompoundTag spawner = new net.minecraft.nbt.CompoundTag(), loot = new net.minecraft.nbt.CompoundTag(), chest = new net.minecraft.nbt.CompoundTag();
        spawner.putString("id", "minecraft:mob_spawner");
        loot.putString("id", "minecraft:chest");
        loot.putString("LootTable", "minecraft:chests/simple_dungeon");
        chest.putString("id", "minecraft:chest");
        bes.add(spawner);
        bes.add(loot);
        chunk.put("block_entities", bes);
        h.assertTrue(!Horizon.somebodys(chunk), "a dungeon is nobody's home");
        bes.add(chest);
        h.assertTrue(Horizon.somebodys(chunk), "a chest somebody filled is a home");
        bes.remove(2);
        net.minecraft.nbt.CompoundTag structures = new net.minecraft.nbt.CompoundTag(), starts = new net.minecraft.nbt.CompoundTag(), start = new net.minecraft.nbt.CompoundTag();
        start.putString("id", "minecraft:mineshaft");
        starts.put("minecraft:mineshaft", start);
        structures.put("starts", starts);
        chunk.put("structures", structures);
        h.assertTrue(!Horizon.somebodys(chunk), "a mineshaft is under the pad, not in its way");
        net.minecraft.nbt.CompoundTag hut = new net.minecraft.nbt.CompoundTag();
        hut.putString("id", "minecraft:swamp_hut");
        starts.put("minecraft:swamp_hut", hut);
        h.assertTrue(Horizon.somebodys(chunk), "a structure standing on the surface is in the way");

        // A chest in a chunk the draw has not reached yet: that chunk is left exactly as it is.
        BlockPos o = site(h);
        ServerLevel level = h.getLevel();
        BlockPos home = new BlockPos(o.getX() + 136, o.getY() + 1, o.getZ());
        int cx = home.getX() >> 4, cz = home.getZ() >> 4;
        level.setChunkForced(cx, cz, true);
        BlockState ground = level.getBlockState(home.below());
        level.setBlock(home, Blocks.BEE_NEST.defaultBlockState(), 3);
        h.assertTrue(!Horizon.somebodys(level, cx, cz, false), "a bee nest made a chunk somebody's");
        level.setBlock(home, Blocks.CHEST.defaultBlockState(), 3);
        h.assertTrue(Horizon.somebodys(level, cx, cz, false) && !Horizon.somebodys(level, cx, cz, true), "a chest stops a site that has not begun, and never one that has");
        level.getChunk(cx, cz).setInhabitedTime(20L * 60 * 30);
        // And a chunk of the dish's own sweep left alone: the dish still turns, round it.
        int sx = o.getX() - 30 >> 4, sz = o.getZ() - 30 >> 4;
        ServerPlayer p = visitor(h, o, 55, 0, 1);
        Horizon.stage(level, "linked", p);
        Horizon.leaveAlone(level, sx, sz);
        Horizon.settle(level);
        Horizon.turn(level, 0, 1);
        h.assertTrue(Horizon.data(level).el() == 1, "a chunk left alone in the sweep stopped the dish: " + Horizon.data(level).stopped);
        h.runAfterDelay(40, () -> {
            h.assertTrue(Horizon.leftAlone(level, cx, cz), "a chunk somebody lives in was drawn over");
            h.assertTrue(level.getBlockState(home).is(Blocks.CHEST) && level.getBlockState(home.below()) == ground, "the chest or the ground under it was touched");
            level.getChunk(cx, cz).setInhabitedTime(0);
        });
        h.runAfterDelay(260, () -> {
            h.assertTrue(!Horizon.leftAlone(level, cx, cz) && !Horizon.leftAlone(level, sx, sz), "a chunk nobody lives in any more stayed left alone");
            level.setBlock(home, Blocks.AIR.defaultBlockState(), 3);
            level.setChunkForced(cx, cz, false);
            done(h, p);
        });
    }

    /** Somebody who spoke to Marian Colony before there was an ear is given all of it, quietly, and nothing waits on the dish. */
    @GameTest(template = PLATFORM, batch = "horizon_retro")
    public static void oldSavesAreNotBlocked(GameTestHelper h) {
        ServerPlayer fresh = h.makeMockServerPlayerInLevel(), old = h.makeMockServerPlayerInLevel();
        Story.award(old, "marian_contact");
        int queued = Thoughts.queued(old), carried = 0;
        for (int i = 0; i < old.getInventory().getContainerSize(); i++) carried += old.getInventory().getItem(i).getCount();
        Horizon.retro(fresh);
        Horizon.retro(old);
        for (String e : new String[]{Horizon.FOUND, Horizon.CLEARED, Horizon.POWER, Horizon.LENS, Horizon.LINKED, Horizon.CANOPY_FOUND}) {
            h.assertTrue(Story.has(old, e), "an old save is missing " + e);
            h.assertTrue(!Story.has(fresh, e), "a new player was given " + e);
        }
        h.assertTrue(Thoughts.queued(old) == queued && !Thoughts.had(old, "horizon_arrive") && !Thoughts.had(old, "horizon_ring"), "the retroactive award said something");
        for (int i = 0; i < old.getInventory().getContainerSize(); i++) carried -= old.getInventory().getItem(i).getCount();
        h.assertTrue(carried == 0, "the retroactive award handed something out");
        h.getLevel().getServer().getPlayerList().remove(fresh);
        h.getLevel().getServer().getPlayerList().remove(old);
        h.succeed();
    }
}
