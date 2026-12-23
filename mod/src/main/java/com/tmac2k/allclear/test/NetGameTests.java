package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.RelayParts;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.world.Net;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.design.NetKit;
import com.tmac2k.allclear.worldgen.design.NetStations;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Game tests for the net (Line of Sight, slice C). The net is one saved state for the world, so each test is its
 * own batch, forgets the net first, and raises the station it wants in the air well off the test grid.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class NetGameTests {
    private static final String PLATFORM = "platform";

    private NetGameTests() {}

    /** A fresh net with station {@code slot} raised at its own spot in the sky; returns its origin. */
    private static BlockPos station(GameTestHelper h, int slot) {
        ServerLevel level = h.getLevel();
        Net.autoRaise = false;
        Net.holdTicks = 1800;
        Net.inOrder = false;
        Net.BOOT = 4;
        Net.reset(level);
        return raise(h, slot, 0);
    }

    private static BlockPos raise(GameTestHelper h, int slot, int east) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        BlockPos site = new BlockPos((at.getX() & ~15) + 8 + east, 180, ((at.getZ() - 5000 - slot * 400) & ~15) + 8);
        force(level, site, true);
        Net.place(level, slot, site);
        return site;
    }

    private static void force(ServerLevel level, BlockPos site, boolean on) {
        for (int cx = (site.getX() - 40) >> 4; cx <= (site.getX() + 40) >> 4; cx++)
            for (int cz = (site.getZ() - 40) >> 4; cz <= (site.getZ() + 40) >> 4; cz++) level.setChunkForced(cx, cz, on);
    }

    private static ServerPlayer player(GameTestHelper h, BlockPos site, int x, int y, int z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(h.getLevel(), site.getX() + x + 0.5, site.getY() + y, site.getZ() + z + 0.5, 0F, 0F);
        return p;
    }

    private static BlockState at(GameTestHelper h, BlockPos site, int[] cell) {
        return h.getLevel().getBlockState(site.offset(cell[0], cell[1], cell[2]));
    }

    private static boolean lit(GameTestHelper h, BlockPos site, int[] cell) {
        BlockState s = at(h, site, cell);
        return s.getBlock() instanceof CopperBulbBlock && s.getValue(CopperBulbBlock.LIT);
    }

    private static void done(GameTestHelper h, ServerPlayer... players) {
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        for (BlockPos site : d.site)
            if (site != null) {
                for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, new AABB(site).inflate(140))) r.discard();
                force(level, site, false);
            }
        for (ServerPlayer p : players) level.getServer().getPlayerList().remove(p);
        Net.reset(level);
        Net.holdTicks = 1800;
        Net.inOrder = false;
        Net.BOOT = 4;
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "net_repeater", timeoutTicks = 300)
    public static void repeaterWantsABatteryAndABoard(GameTestHelper h) {
        BlockPos site = station(h, 0);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        ServerPlayer p = player(h, site, 0, 0, -1);
        h.assertTrue(at(h, site, NetStations.Repeater.BATTERY).is(Blocks.WAXED_EXPOSED_COPPER_GRATE), "the battery cradle stands empty");
        h.assertTrue(!lit(h, site, NetStations.Repeater.TOP), "the beacon is dark");
        Net.use(level, p, d, 0);
        h.assertTrue(!d.battery, "an empty hand fits nothing");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.REDSTONE_BLOCK));
        Net.use(level, p, d, 0);
        h.assertTrue(d.battery && at(h, site, NetStations.Repeater.BATTERY).is(Blocks.REDSTONE_BLOCK), "a block of redstone sits in the cradle");
        h.assertTrue(p.getMainHandItem().isEmpty(), "the battery is used up");
        h.assertTrue(!Net.isRestored(level, 1) && !Story.has(p, "net_station_1"), "a battery alone doesn't wake it");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.SIGNAL_BOARD.get()));
        Net.use(level, p, d, 1);
        h.assertTrue(Net.isRestored(level, 1), "battery and board: the repeater is back");
        h.assertTrue(AllClearState.get(level).has("net_station_1"), "the world key is set");
        h.assertTrue(AllClearState.get(level).keysStarting("net_station_").size() == 1 && Net.restored(level) == 1, "one station counted");
        h.assertTrue(Story.has(p, "net_station_1"), "the player has the event");
        h.assertTrue(p.getInventory().contains(new ItemStack(Net.MAP.get())), "the first station hands over the net map");
        h.assertTrue(lit(h, site, NetStations.Repeater.TOP), "the beacon is lit");
        h.assertTrue(site.equals(Net.position(level, 1)), "its position is its origin");
        h.assertTrue(Net.entries(p).stream().anyMatch(e -> e.name().equals("station_1") && e.kind() == Net.RESTORED), "the map shows it amber");
        done(h, p);
    }

    @GameTest(template = PLATFORM, batch = "net_rooftop", timeoutTicks = 300)
    public static void rooftopBreakerSweepsTheCounty(GameTestHelper h) {
        BlockPos site = station(h, 1);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        int[] sw = NetStations.Rooftop.SWITCH;
        ServerPlayer p = player(h, site, sw[0], sw[1] - 1, sw[2] + 1);
        h.assertTrue(at(h, site, sw).is(Blocks.LEVER), "the breaker is on the roof");
        // The climb is there to be made: a ladder on each of the two upper flights, and a gap in floor 2.
        h.assertTrue(level.getBlockState(site.offset(2, 7, -5)).is(Blocks.LADDER) && level.getBlockState(site.offset(-2, 12, -5)).is(Blocks.LADDER), "the ladder runs stand");
        h.assertTrue(level.getBlockState(site.offset(0, 9, 3)).isAir(), "floor 2 has its gap");
        h.assertTrue(Net.landing(level).isEmpty(), "no landing site before the relay is back");
        Net.use(level, p, d, 3);
        h.assertTrue(Net.isRestored(level, 2) && Story.has(p, "net_station_2"), "the breaker restores the relay and awards the event");
        h.assertTrue(at(h, site, sw).getValue(BlockStateProperties.POWERED), "the breaker stays thrown");
        h.assertTrue(Net.landing(level).isPresent(), "the pad is marked for a landing");
        h.assertTrue(d.found(2) && d.found(3), "the sweep lists the tower and the hop");
        h.assertTrue(lit(h, site, NetStations.Rooftop.TOP), "the roof beacon is lit");
        done(h, p);
    }

    @GameTest(template = PLATFORM, batch = "net_tower", timeoutTicks = 400)
    public static void towerGeneratorChargesWhileSomebodyStays(GameTestHelper h) {
        BlockPos site = station(h, 2);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        Net.holdTicks = 80;
        int[] e = NetStations.Tower.ENGINE;
        ServerPlayer p = player(h, site, e[0] - 2, 0, e[2] + 2);
        p.getInventory().add(new ItemStack(RelayParts.MAST.get()));
        Net.use(level, p, d, 4);
        h.assertTrue(Net.generatorRunning(), "the lever starts the generator");
        h.assertTrue(at(h, site, e).getValue(BlockStateProperties.LIT), "the engine is alight");
        h.succeedWhen(() -> {
            h.assertTrue(Net.isRestored(level, 3), "the bank charges and the tower comes back");
            h.assertTrue(!Net.generatorRunning(), "the hold is over");
            h.assertTrue(Story.has(p, "net_station_3"), "the event is awarded");
            h.assertTrue(p.getInventory().countItem(RelayParts.MAST.get()) == 2, "the tower's mast is a spare for a player who has one");
            h.assertTrue(lit(h, site, NetStations.Tower.TOP), "the tower beacon is lit");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_tower_stall", timeoutTicks = 600)
    public static void towerGeneratorStallsSoftly(GameTestHelper h) {
        BlockPos site = station(h, 2);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        Net.holdTicks = 300;
        int[] e = NetStations.Tower.ENGINE;
        ServerPlayer p = player(h, site, e[0] - 2, 0, e[2] + 2);
        Net.use(level, p, d, 4);
        h.runAfterDelay(130, () -> {
            h.assertTrue(d.charge >= 100 && d.charge < 200, "past the first third, short of the second (charge " + d.charge + ")");
            p.teleportTo(level, site.getX() + 120.5, site.getY(), site.getZ() + 0.5, 0F, 0F);   // walks off
        });
        h.runAfterDelay(130 + Net.HOLD_AWAY + 20, () -> {
            h.assertTrue(!Net.generatorRunning(), "nobody by it: the generator stalls");
            h.assertTrue(d.charge == 100, "the bank keeps the third it reached (charge " + d.charge + ")");
            h.assertTrue(!at(h, site, e).getValue(BlockStateProperties.LIT), "the engine is out");
            h.assertTrue(!Net.isRestored(level, 3) && !Story.has(p, "net_station_3"), "a stall restores nothing");
            p.teleportTo(level, site.getX() + e[0] - 1.5, site.getY(), site.getZ() + e[2] + 2.5, 0F, 0F);
            Net.use(level, p, d, 5);
            h.assertTrue(Net.generatorRunning(), "the lever starts her again");
        });
        h.runAfterDelay(130 + Net.HOLD_AWAY + 20 + 215, () -> {
            h.assertTrue(Net.isRestored(level, 3), "the second run finishes from where the bank stood");
            h.assertTrue(p.getInventory().countItem(RelayParts.MAST.get()) == 1, "the tower gives its mast");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_dish", timeoutTicks = 300)
    public static void dishTurnsUntilTheFarEndLights(GameTestHelper h) {
        BlockPos far = station(h, 5).east(0);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        // The near end 200 blocks west of the far end: the far end bears due east, step 4 of 16.
        BlockPos site = new BlockPos(far.getX() - 200, far.getY(), far.getZ());
        force(level, site, true);
        Net.place(level, 3, site);
        h.assertTrue(d.target == 4, "the far end bears east (step " + d.target + ")");
        h.assertTrue(d.step == 4 + NetStations.Dish.LEFT_OFF, "the near dish was left off its mark");
        int[] w = NetStations.Dish.WHEEL;
        ServerPlayer p = player(h, site, w[0], 0, w[2] + 1);
        h.assertTrue(at(h, site, w).is(Blocks.GRINDSTONE), "the hand wheel is on the pedestal");
        Net.use(level, p, d, 6);
        h.assertTrue(d.step == 4 + NetStations.Dish.LEFT_OFF + 1, "the wheel steps the azimuth on");
        h.assertTrue(dishDrawn(level, site, d.step), "the dish stands where the wheel put it");
        h.assertTrue(!dishDrawn(level, site, d.step - 1), "and not where it was");
        p.setShiftKeyDown(true);
        for (int i = 0; i < NetStations.Dish.LEFT_OFF; i++) {
            h.assertTrue(!Net.isRestored(level, 4), "off the mark the hop is down");
            Net.use(level, p, d, 6);
        }
        h.assertTrue(!Net.isRestored(level, 4) && d.step == 5, "one step off: still down");
        Net.use(level, p, d, 6);
        h.assertTrue(d.step == 4 && Net.isRestored(level, 4), "on the mark the hop comes up");
        h.assertTrue(Story.has(p, "net_station_4"), "the event is awarded");
        h.assertTrue(p.getInventory().countItem(RelayParts.CRYSTAL.get()) == 1, "the oven gives up the tuning crystal");
        h.assertTrue(feedLit(level, far, Math.floorMod(4 + NetKit.DISH_STEPS / 2, NetKit.DISH_STEPS)), "the far dish's lamp is lit");
        h.assertTrue(feedLit(level, site, 4), "the near dish's lamp is lit");
        Net.use(level, p, d, 6);
        h.assertTrue(d.step == 4, "a dish on its mark is locked");
        h.assertTrue(Net.entries(p).stream().anyMatch(en -> en.kind() == Net.FAR_END), "the far end's light is sent to the client");
        force(level, site, false);
        done(h, p);
    }

    private static boolean dishDrawn(ServerLevel level, BlockPos site, int step) {
        int[] pv = NetStations.Dish.PIVOT;
        for (NetKit.DishCell c : NetKit.dish(Math.floorMod(step, NetKit.DISH_STEPS)))
            if (level.getBlockState(site.offset(pv[0] + c.x(), pv[1] + c.y(), pv[2] + c.z())).isAir()) return false;
        return true;
    }

    private static boolean feedLit(ServerLevel level, BlockPos site, int step) {
        int[] pv = NetStations.Dish.PIVOT;
        for (NetKit.DishCell c : NetKit.dish(step)) {
            if (c.kind() != 3) continue;
            BlockState s = level.getBlockState(site.offset(pv[0] + c.x(), pv[1] + c.y(), pv[2] + c.z()));
            if (!(s.getBlock() instanceof CopperBulbBlock) || !s.getValue(CopperBulbBlock.LIT)) return false;
        }
        return true;
    }

    @GameTest(template = PLATFORM, batch = "net_bunker", timeoutTicks = 300)
    public static void exchangeGivesTheCoreAndTheBigDish(GameTestHelper h) {
        BlockPos site = station(h, 4);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        int[] r = NetStations.Exchange.RACK;
        ServerPlayer p = player(h, site, r[0], r[1] - 1, r[2] + 2);
        h.assertTrue(at(h, site, r).is(com.tmac2k.allclear.registry.ModBlocks.COMMS_RACK.get()), "Set 5 is on the north wall");
        h.assertTrue(level.getBlockState(site.offset(0, -10, -11)).isAir() && level.getBlockState(site.offset(0, -10, -18)).isAir(), "the stair opens on the guard room, and that on the exchange");
        h.assertTrue(level.getBlockEntity(site.offset(0, -10, -20)) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity l && !l.getBook().isEmpty(), "the traffic log is on the long desk");
        h.assertTrue(!level.getEntitiesOfClass(RestlessEntity.class, new AABB(site.offset(0, -10, -22)).inflate(20)).isEmpty(), "it is not empty down there");
        h.assertTrue(!AllClearState.get(level).has(Net.HORIZON_KEY), "the big dish isn't known yet");
        Net.use(level, p, d, 8);
        h.assertTrue(Net.isRestored(level, 5) && Story.has(p, "net_station_5"), "waking the set restores the exchange and awards the event");
        h.assertTrue(p.getInventory().countItem(RelayParts.CORE.get()) == 1, "the set gives up its core");
        h.assertTrue(AllClearState.get(level).has(Net.HORIZON_KEY), "HORIZON-01 is known to the world");
        h.assertTrue(lit(h, site, NetStations.Exchange.TOP), "the stub mast's beacon is lit");
        done(h, p);
    }

    @GameTest(template = PLATFORM, batch = "net_late", timeoutTicks = 300)
    public static void aPlayerWhoWalksUpLaterIsCountedIn(GameTestHelper h) {
        BlockPos site = station(h, 1);
        ServerLevel level = h.getLevel();
        ServerPlayer first = player(h, site, 0, 21, 0), late = player(h, site, 300, 0, 0);
        Net.restore(level, 2, first);
        h.assertTrue(Story.has(first, "net_station_2") && !Story.has(late, "net_station_2"), "only who was there is counted");
        late.teleportTo(level, site.getX() + 10.5, site.getY(), site.getZ() + 0.5, 0F, 0F);
        h.runAfterDelay(30, () -> {
            h.assertTrue(Story.has(late, "net_station_2"), "walking up to a restored station counts you in");
            h.assertTrue(late.getInventory().contains(new ItemStack(Net.MAP.get())), "and gives you the map");
            Net.restore(level, 2, late);
            h.assertTrue(Net.restored(level) == 1, "restoring twice counts once");
            done(h, first, late);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_saved", timeoutTicks = 100)
    public static void theNetSurvivesASaveAndALoad(GameTestHelper h) {
        BlockPos site = station(h, 0);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        d.battery = true;
        d.charge = 640;
        d.step = 7;
        d.target = 11;
        var registries = level.registryAccess();
        Net.Data back = Net.Data.load(d.save(new net.minecraft.nbt.CompoundTag(), registries), registries);
        h.assertTrue(site.equals(back.site[0]) && back.site[1] == null, "the sites come back");
        h.assertTrue(back.battery && !back.board && back.charge == 640 && back.step == 7 && back.target == 11, "and the repairs half done");
        h.assertTrue(back.found(0) == d.found(0), "and what has been found");
        done(h);
    }

    @GameTest(template = PLATFORM, batch = "net_anchors", timeoutTicks = 300)
    public static void anchorsAreBackFilledForAnOldWorld(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        Map<String, ChunkPos> old = new LinkedHashMap<>();
        old.put(Anchors.CRASH_SITE, new ChunkPos(10, 10));
        old.put(Anchors.SETTLEMENT, new ChunkPos(35, 10));        // 400 blocks east
        old.put(Anchors.FACILITY, new ChunkPos(-170, 10));
        h.assertTrue(Net.anchors(level, old), "an old world's map gains the stations");
        Map<String, ChunkPos> again = new LinkedHashMap<>();
        again.put(Anchors.CRASH_SITE, new ChunkPos(10, 10));
        again.put(Anchors.SETTLEMENT, new ChunkPos(35, 10));
        Net.anchors(level, again);
        BlockPos crash = new ChunkPos(10, 10).getMiddleBlockPosition(0);
        for (int n = 1; n <= Net.COUNT; n++) {
            ChunkPos c = old.get(Net.anchor(n));
            h.assertTrue(c != null, "station " + n + " has an anchor");
            h.assertTrue(c.equals(again.get(Net.anchor(n))), "station " + n + " lands on the same chunk every time");
            double dist = Math.hypot(c.getMiddleBlockX() - crash.getX(), c.getMiddleBlockZ() - crash.getZ());
            h.assertTrue(Math.abs(dist - Net.DISTANCE[n - 1]) < 300, "station " + n + " is about " + Net.DISTANCE[n - 1] + " out (" + (int) dist + ")");
        }
        ChunkPos one = old.get(Net.anchor(1));
        h.assertTrue(one.getMiddleBlockX() < crash.getX() + 200, "station 1 is not out toward the settlement");
        ChunkPos near = old.get(Net.anchor(4)), far = old.get(Net.FAR_ANCHOR);
        double hop = Math.hypot(near.getMiddleBlockX() - far.getMiddleBlockX(), near.getMiddleBlockZ() - far.getMiddleBlockZ());
        h.assertTrue(hop >= 150 && hop <= 250, "the hop is 150 to 250 blocks long (" + (int) hop + ")");
        h.assertTrue(!Net.anchors(level, old), "a map that has them gains nothing");
        h.succeed();
    }
}
