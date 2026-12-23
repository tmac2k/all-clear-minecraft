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
        Net.wheelGap = 0;
        Net.markTicks = 160;
        Net.dryCheck = (l, q) -> true;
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

    /** Whether one of {@code item} lies on the ground within a few blocks of a station cell. */
    private static boolean dropped(GameTestHelper h, BlockPos site, int[] cell, net.minecraft.world.item.Item item) {
        return !h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(site.offset(cell[0], cell[1], cell[2])).inflate(6),
                e -> e.getItem().is(item)).isEmpty();
    }

    private static void sweep(GameTestHelper h, BlockPos site) {
        for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(site).inflate(60))) e.discard();
        for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(site).inflate(60))) e.discard();
    }

    private static void done(GameTestHelper h, ServerPlayer... players) {
        for (BlockPos s : Net.Data.get(h.getLevel()).site) if (s != null) sweep(h, s);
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
        h.assertTrue(level.getBlockState(site.offset(3, 7, -5)).is(Blocks.LADDER) && level.getBlockState(site.offset(-3, 12, -5)).is(Blocks.LADDER), "the ladder runs stand");
        for (int x = -2; x <= 1; x++) h.assertTrue(level.getBlockState(site.offset(x, 9, 1)).isAir(), "floor 2 has its gap, four wide past the one plank");
        h.assertTrue(level.getBlockState(site.offset(2, 9, 1)).is(Blocks.SPRUCE_PLANKS), "somebody laid a plank");
        // The leg outside: through the east wall at floors 3, 4 and 5, with something to climb between.
        for (int y = 15; y <= 25; y += 5) h.assertTrue(level.getBlockState(site.offset(6, y, -3)).isAir() && level.getBlockState(site.offset(6, y + 1, -3)).isAir(), "the wall is open at " + y);
        for (int y = 15; y <= 24; y++) h.assertTrue(level.getBlockState(site.offset(7, y, -4)).is(Blocks.LADDER), "the scaffold stands at " + y);
        for (int y = 25; y <= 29; y++) h.assertTrue(level.getBlockState(site.offset(-2, y, 5)).is(Blocks.LADDER), "the last ladder reaches the hatch");
        h.assertTrue(level.getBlockEntity(site.offset(NetStations.Rooftop.LOG[0], NetStations.Rooftop.LOG[1], NetStations.Rooftop.LOG[2])) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity,
                "the watch log is in the watch room");
        h.assertTrue(Net.guarded(d, site.offset(NetStations.Rooftop.LOG[0], NetStations.Rooftop.LOG[1], NetStations.Rooftop.LOG[2])), "and it is kept");
        h.assertTrue(Net.landing(level).isEmpty(), "no landing site before the relay is back");
        Net.use(level, p, d, 3);
        h.assertTrue(Net.isRestored(level, 2) && Story.has(p, "net_station_2"), "the breaker restores the relay and awards the event");
        h.assertTrue(at(h, site, sw).getValue(BlockStateProperties.POWERED), "the breaker stays thrown");
        h.assertTrue(Net.landing(level).isPresent() && Net.landings(level).size() == 1, "the pad is marked for a landing");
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
        int[] cage = NetStations.Tower.CAGE, frame = NetStations.Tower.FRAME;
        h.assertTrue(at(h, site, cage).is(Blocks.IRON_BARS), "the spare mast is behind bars");
        // An entity is only found once its chunk is ticking, a moment after it is forced.
        h.runAfterDelay(10, () -> h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(site.offset(frame[0], frame[1], frame[2])))
                .stream().anyMatch(f -> f.getItem().is(RelayParts.MAST.get())), "and can be seen there"));
        Net.use(level, p, d, 4);
        // One that came to the noise and has seen them: held still, so only the engine stopping can call it off.
        var hunter = com.tmac2k.allclear.registry.ModEntities.RESTLESS.get().create(level);
        hunter.setPos(site.getX() + e[0] - 8.5, site.getY(), site.getZ() + e[2] + 0.5);
        hunter.setNoAi(true);
        hunter.setPersistenceRequired();
        level.addFreshEntity(hunter);
        hunter.setTarget(p);
        h.assertTrue(hunter.getTarget() == p, "it hunts while she runs");
        h.assertTrue(Net.generatorRunning(), "the lever starts the generator");
        h.assertTrue(at(h, site, e).getValue(BlockStateProperties.LIT), "the engine is alight");
        int[] coughs = {0};
        h.onEachTick(() -> {
            if (!Net.generatorCoughing()) return;
            // She coughs at each third: lever off, engine dark, the bank's lamps for that third lit. Somebody throws it again.
            coughs[0]++;
            h.assertTrue(!at(h, site, e).getValue(BlockStateProperties.LIT), "a cough puts the engine out");
            h.assertTrue(!at(h, site, NetStations.Tower.LEVER).getValue(BlockStateProperties.POWERED), "and the lever off");
            h.assertTrue(lit(h, site, NetStations.Tower.BANK[0][0]), "the first platform is lit by the first third");
            Net.use(level, p, d, 4);
            h.assertTrue(!Net.generatorCoughing() && at(h, site, e).getValue(BlockStateProperties.LIT), "the lever catches her again");
        });
        h.succeedWhen(() -> {
            h.assertTrue(Net.isRestored(level, 3), "the bank charges and the tower comes back");
            h.assertTrue(coughs[0] == 2, "she coughed at each third (" + coughs[0] + ")");
            h.assertTrue(!Net.generatorRunning(), "the hold is over");
            h.assertTrue(hunter.isAlive() && hunter.getTarget() == null && hunter.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "she stops, and they stop");
            h.assertTrue(!at(h, site, e).getValue(BlockStateProperties.LIT), "and she is shut down: quiet");
            h.assertTrue(Story.has(p, "net_station_3"), "the event is awarded");
            h.assertTrue(at(h, site, cage).isAir(), "the bars let go");
            h.assertTrue(dropped(h, site, cage, RelayParts.MAST.get()), "the mast comes out of its rack");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new AABB(site.offset(frame[0], frame[1], frame[2])))
                    .stream().allMatch(f -> f.getItem().isEmpty()), "and the frame is empty");
            h.assertTrue(lit(h, site, NetStations.Tower.TOP), "the tower beacon is lit");
            h.assertTrue(Net.landings(level).size() == 1, "the tower's own pad is lit for a landing");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_tower_cough", timeoutTicks = 400)
    public static void aCoughLeftAloneStallsHer(GameTestHelper h) {
        BlockPos site = station(h, 2);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        Net.holdTicks = 90;
        int[] e = NetStations.Tower.ENGINE;
        ServerPlayer p = player(h, site, e[0] - 2, 0, e[2] + 2);
        Net.use(level, p, d, 4);
        h.runAfterDelay(45, () -> h.assertTrue(Net.generatorCoughing() && d.charge == 30, "she coughs at the first third and waits (charge " + d.charge + ")"));
        h.runAfterDelay(45 + Net.HOLD_AWAY + 20, () -> {
            h.assertTrue(!Net.generatorRunning() && d.charge == 30, "nobody throws the lever: she stalls, and the bank keeps its third");
            h.assertTrue(!d.hold, "and the hold is not left standing");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_restart", timeoutTicks = 200)
    public static void aRestartMidHoldLeavesAStalledEngine(GameTestHelper h) {
        BlockPos site = station(h, 2);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        Net.holdTicks = 300;
        int[] e = NetStations.Tower.ENGINE;
        ServerPlayer p = player(h, site, e[0] - 2, 0, e[2] + 2);
        Net.use(level, p, d, 4);
        h.runAfterDelay(20, () -> {
            h.assertTrue(d.hold, "a running hold is saved as running");
            Net.serverStopped();                                  // the server goes down on it
            h.assertTrue(!Net.generatorRunning(), "nothing runs across a restart");
            h.assertTrue(at(h, site, e).getValue(BlockStateProperties.LIT), "but the world was saved with the engine alight");
            Net.catchUp(level);
            h.assertTrue(!d.hold && !at(h, site, e).getValue(BlockStateProperties.LIT), "on the way back up she is found stalled, not looking alive");
            h.assertTrue(!at(h, site, NetStations.Tower.LEVER).getValue(BlockStateProperties.POWERED), "with the lever off, ready to throw");
            Net.use(level, p, d, 4);
            h.assertTrue(Net.generatorRunning(), "and she starts again");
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
        h.onEachTick(() -> { if (Net.generatorCoughing() && p.distanceToSqr(site.getX() + e[0], site.getY(), site.getZ() + e[2]) < 400) Net.use(level, p, d, 4); });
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
        h.runAfterDelay(130 + Net.HOLD_AWAY + 20 + 230, () -> {
            h.assertTrue(Net.isRestored(level, 3), "the second run finishes from where the bank stood");
            h.assertTrue(dropped(h, site, NetStations.Tower.CAGE, RelayParts.MAST.get()), "the tower gives its mast");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_dish", timeoutTicks = 300)
    public static void dishTurnsUntilTheFarEndLights(GameTestHelper h) {
        BlockPos far = station(h, 5).east(0);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        // The near end 200 blocks west of the far end: the far end bears due east, step 8 of 32.
        BlockPos site = new BlockPos(far.getX() - 200, far.getY(), far.getZ());
        force(level, site, true);
        Net.place(level, 3, site);
        int east = NetKit.DISH_STEPS / 4;
        h.assertTrue(d.target == east, "the far end bears east (step " + d.target + ")");
        h.assertTrue(d.step == east + NetStations.Dish.LEFT_OFF, "the near dish was left off its mark");
        int[] w = NetStations.Dish.WHEEL;
        ServerPlayer p = player(h, site, w[0], NetStations.Dish.DECK, w[2] + 1);
        h.assertTrue(at(h, site, w).is(Blocks.GRINDSTONE), "the hand wheel is up on the deck");
        h.assertTrue(!level.getBlockState(site.offset(w[0], NetStations.Dish.DECK - 1, w[2] + 1)).isAir(), "with a deck to stand on");
        for (int y = 0; y < NetStations.Dish.DECK; y++) h.assertTrue(level.getBlockState(site.offset(-3, y, 0)).is(Blocks.LADDER), "and a ladder up to it");
        h.assertTrue(Net.guarded(d, Net.support(d, 6)), "what the wheel hangs on is kept");
        // Knock the wheel off: the next look at the station puts it back.
        level.setBlock(site.offset(w[0], w[1], w[2]), Blocks.AIR.defaultBlockState(), 3);
        Net.mend(level, d, 3);
        h.assertTrue(at(h, site, w).is(Blocks.GRINDSTONE), "a lost wheel is mended");
        d.find(3);
        h.assertTrue(Net.entries(p).stream().anyMatch(en -> en.kind() == Net.FAR_FAINT && en.name().equals("far_0")), "the far end is sent faint, with no signal yet");
        Net.use(level, p, d, 6);
        h.assertTrue(d.step == east + NetStations.Dish.LEFT_OFF + 1, "the wheel steps the azimuth on");
        h.assertTrue(dishDrawn(level, site, d.step), "the dish stands where the wheel put it");
        h.assertTrue(!dishDrawn(level, site, d.step - 1), "and not where it was");
        p.setShiftKeyDown(true);
        for (int i = 0; i < NetStations.Dish.LEFT_OFF; i++) {
            h.assertTrue(!Net.isRestored(level, 4), "off the mark the hop is down");
            Net.use(level, p, d, 6);
        }
        h.assertTrue(!Net.isRestored(level, 4) && d.step == east + 1, "one step off: still down");
        h.assertTrue(Net.entries(p).stream().anyMatch(en -> en.kind() == Net.FAR_FAINT && en.name().equals("far_4")), "but the far lamp has come up with the signal");
        Net.use(level, p, d, 6);
        h.assertTrue(d.step == east && !Net.isRestored(level, 4), "on the mark nothing locks until somebody looks down the hop");
        h.assertTrue(Net.entries(p).stream().anyMatch(en -> en.kind() == Net.FAR_FAINT && en.name().equals("far_5")), "the far lamp shows at full");
        // Facing the column, as the wheel leaves you: nothing. Then turn and look along the dish at the far hill.
        p.setShiftKeyDown(false);
        p.setYRot(90F);
        p.setXRot(0F);
        h.runAfterDelay(15, () -> {
            h.assertTrue(!Net.isRestored(level, 4), "looking the wrong way, the hop waits");
            p.setYRot(-90F);
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(Net.isRestored(level, 4), "a look down the hop and it carries");
            h.assertTrue(Story.has(p, "net_station_4"), "the event is awarded");
            h.assertTrue(dropped(h, site, NetStations.Dish.WHEEL, RelayParts.CRYSTAL.get()) || p.getInventory().contains(new net.minecraft.world.item.ItemStack(RelayParts.CRYSTAL.get())),
                    "the head under the wheel gives up the tuning crystal, on the deck where the player stands");
            h.assertTrue(lit(h, site, NetStations.Dish.OVEN_LAMP), "the oven's lamp is lit");
            h.assertTrue(feedLit(level, far, Math.floorMod(east + NetKit.DISH_STEPS / 2, NetKit.DISH_STEPS)), "the far dish's lamp is lit");
            h.assertTrue(feedLit(level, site, east), "the near dish's lamp is lit");
            Net.use(level, p, d, 6);
            h.assertTrue(d.step == east, "a dish on its mark is locked");
            h.assertTrue(Net.entries(p).stream().anyMatch(en -> en.kind() == Net.FAR_END), "the far end's light is sent to the client");
            force(level, site, false);
            done(h, p);
        });
    }

    /** Left on its mark and never looked along, the hop still comes up after a while. */
    @GameTest(template = PLATFORM, batch = "net_dish_wait", timeoutTicks = 300)
    public static void aDishLeftOnItsMarkLocksInTheEnd(GameTestHelper h) {
        BlockPos far = station(h, 5);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        BlockPos site = new BlockPos(far.getX() - 200, far.getY(), far.getZ());
        force(level, site, true);
        Net.place(level, 3, site);
        Net.markTicks = 30;
        int[] w = NetStations.Dish.WHEEL;
        ServerPlayer p = player(h, site, w[0], NetStations.Dish.DECK, w[2] + 1);
        p.setYRot(90F);
        p.setShiftKeyDown(true);
        for (int i = 0; i < NetStations.Dish.LEFT_OFF; i++) Net.use(level, p, d, 6);
        h.assertTrue(d.step == d.target && !Net.isRestored(level, 4), "on the mark, not yet locked");
        // One more click takes it off again: that cancels the lock.
        Net.use(level, p, d, 6);
        p.setShiftKeyDown(false);
        h.runAfterDelay(40, () -> {
            h.assertTrue(!Net.isRestored(level, 4), "moved off the mark, nothing locks");
            Net.use(level, p, d, 6);
        });
        h.runAfterDelay(60, () -> h.assertTrue(!Net.isRestored(level, 4), "back on the mark the wait starts again"));
        h.runAfterDelay(80, () -> {
            h.assertTrue(Net.isRestored(level, 4), "held on the mark, the hop comes up by itself");
            force(level, site, false);
            done(h, p);
        });
    }

    /** The wheel takes a step, then a moment: the head is seen to move. */
    @GameTest(template = PLATFORM, batch = "net_dish_gap", timeoutTicks = 100)
    public static void theWheelTurnsAStepAtATime(GameTestHelper h) {
        BlockPos far = station(h, 5);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        BlockPos site = new BlockPos(far.getX() - 200, far.getY(), far.getZ());
        force(level, site, true);
        Net.place(level, 3, site);
        Net.wheelGap = 8;
        int[] w = NetStations.Dish.WHEEL;
        ServerPlayer p = player(h, site, w[0], NetStations.Dish.DECK, w[2] + 1);
        int start = d.step;
        h.runAfterDelay(10, () -> {
            Net.use(level, p, d, 6);
            Net.use(level, p, d, 6);
            Net.use(level, p, d, 6);
            h.assertTrue(d.step == start + 1, "three clicks in one tick are one step");
        });
        h.runAfterDelay(20, () -> {
            Net.use(level, p, d, 6);
            h.assertTrue(d.step == start + 2, "and the next step comes after the gap");
            force(level, site, false);
            done(h, p);
        });
    }

    /** Review 2 M1: station plant is exactly the machines the design set down, and only while they are still there. */
    @GameTest(template = PLATFORM, batch = "net_plant", timeoutTicks = 100)
    public static void onlyTheStationsOwnMachinesAreFixed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Net.autoRaise = false;
        Net.reset(level);
        var before = Net.foreign;
        // No other mods here: the repeater's solar panels (daylight detectors) and "ore from another mod" (diamond ore) stand in for them.
        Net.foreign = s -> s.is(Blocks.DAYLIGHT_DETECTOR) || s.is(Blocks.DIAMOND_ORE);
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        BlockPos site = new BlockPos((at.getX() & ~15) + 8, 180, ((at.getZ() - 7000) & ~15) + 8);
        force(level, site, true);
        BlockPos ore = site.offset(7, -3, 7), panel = site.offset(3, 2, -3);
        level.setBlock(ore, Blocks.DIAMOND_ORE.defaultBlockState(), 3);              // in the ground before the station came
        Net.place(level, 0, site);
        Net.foreign = before;
        Net.Data d = Net.Data.get(level);
        ServerPlayer p = player(h, site, 0, 0, 3);
        h.assertTrue(level.getBlockState(panel).is(Blocks.DAYLIGHT_DETECTOR) && Net.plant(level, d, panel), "a machine the design set down is station plant");
        h.assertTrue(level.getBlockState(ore).is(Blocks.DIAMOND_ORE) && !Net.plant(level, d, ore), "ore that was in the ground first is not");
        h.assertTrue(p.gameMode.destroyBlock(ore) && level.getBlockState(ore).isAir(), "and it can be mined");
        h.assertTrue(!p.gameMode.destroyBlock(panel) && level.getBlockState(panel).is(Blocks.DAYLIGHT_DETECTOR), "the station's own machine stays");
        // A player's own machines, set down inside the station: a two-block one, and one a piston has since pushed a cell along.
        BlockPos mine = site.offset(-4, 0, -3);
        level.setBlock(mine, Blocks.DAYLIGHT_DETECTOR.defaultBlockState(), 3);
        level.setBlock(mine.above(), Blocks.DAYLIGHT_DETECTOR.defaultBlockState(), 3);
        level.setBlock(mine.east(), Blocks.DAYLIGHT_DETECTOR.defaultBlockState(), 3);
        h.assertTrue(!Net.plant(level, d, mine) && !Net.plant(level, d, mine.above()) && !Net.plant(level, d, mine.east()), "a player's machines here are their own");
        h.assertTrue(p.gameMode.destroyBlock(mine.above()) && p.gameMode.destroyBlock(mine) && p.gameMode.destroyBlock(mine.east()), "both halves and the moved one can be taken back");
        // The rule is the block, not the cell: with the machine gone from it, the cell is ordinary again.
        level.setBlock(panel, Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(!Net.plant(level, d, panel) && p.gameMode.destroyBlock(panel), "a cell that no longer holds the design's block is not protected");
        // And the list is saved with the net.
        Net.Data back = Net.Data.load(d.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()), level.registryAccess());
        h.assertTrue(back.plant.size() == d.plant.size() && !back.plant.isEmpty(), "the plant list survives a save and a load (" + back.plant.size() + ")");
        done(h, p);
    }

    /** Review 2 M2: with all the ground round its anchor refused, the hop's far dish is paired again with the near one, in sight of it. */
    @GameTest(template = PLATFORM, batch = "net_hop_site", timeoutTicks = 200)
    public static void theFarDishIsPairedAgainWhenItsGroundIsRefused(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Net.autoRaise = false;
        Net.dryCheck = (l, q) -> true;
        Net.reset(level);
        Net.Data d = Net.Data.get(level);
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        int cx = (at.getX() & ~15) + 8, cz = ((at.getZ() - 11000) & ~15) + 8;
        // The near dish stands; the far one's anchor is 200 blocks east, and everything within 112 of that is lived in.
        BlockPos near = new BlockPos(cx - 200, 180, cz);
        force(level, near, true);
        Net.place(level, 3, near);
        for (int x = (cx - 112) >> 4; x <= (cx + 112) >> 4; x++) for (int z = (cz - 112) >> 4; z <= (cz + 112) >> 4; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z).setInhabitedTime(1_000_000L);
        }
        BlockPos home = Net.ground(level, cx, cz);
        for (int i = 0; i < 6; i++) h.assertTrue(!Net.tryRaise(level, Net.FAR, home, home), "lived-in ground is refused, try " + i);
        h.assertTrue(d.site[Net.FAR] == null && d.moved[Net.FAR] != null, "the far dish moves on");
        double apart = Math.hypot(d.moved[Net.FAR].getX() - near.getX(), d.moved[Net.FAR].getZ() - near.getZ());
        h.assertTrue(apart >= Net.HOP_MIN && apart <= Net.HOP_MAX, "to somewhere the near dish can see it (" + (int) apart + " blocks)");
        // However long it goes on, the search has an end: past the bounded moves it stops being particular.
        d.shift[Net.FAR] = Net.MOVES;
        BlockPos built = Net.ground(level, cx, cz - 70);
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) level.setBlock(built.below().offset(dx, 0, dz), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        for (int x = (cx - 112) >> 4; x <= (cx + 112) >> 4; x++) for (int z = (cz - 112) >> 4; z <= (cz + 112) >> 4; z++) level.getChunk(x, z).setInhabitedTime(0L);
        h.assertTrue(!Net.free(level, built, Net.FAR), "a floor somebody laid is refused while there is a choice");
        h.assertTrue(Net.free(level, built, Net.FAR, true), "and taken when there is none: dry, and nobody lives there");
        level.setBlock(built, Blocks.CHEST.defaultBlockState(), 3);
        h.assertTrue(!Net.free(level, built, Net.FAR, true), "but never somebody's chest");
        level.setBlock(built, Blocks.AIR.defaultBlockState(), 3);
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) level.setBlock(built.below().offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        // The world border: nothing is sited across it.
        var border = level.getWorldBorder();
        double size = border.getSize(), bx = border.getCenterX(), bz = border.getCenterZ();
        border.setCenter(cx - 500, cz);
        border.setSize(200);
        boolean outside = Net.free(level, built, Net.FAR, true);
        border.setCenter(bx, bz);
        border.setSize(size);
        h.assertTrue(!outside, "ground outside the world border is refused");
        for (int x = (cx - 112) >> 4; x <= (cx + 112) >> 4; x++) for (int z = (cz - 112) >> 4; z <= (cz + 112) >> 4; z++) level.setChunkForced(x, z, false);
        sweep(h, near);
        force(level, near, false);
        Net.reset(level);
        h.succeed();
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
        int[] door = NetStations.Exchange.DOOR;
        h.assertTrue(level.getBlockState(site.offset(0, -10, -11)).isAir(), "the stair opens on the guard room");
        h.assertTrue(at(h, site, door).is(Blocks.IRON_DOOR) && !at(h, site, door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "the exchange is behind a shut iron door");
        h.assertTrue(level.getBlockEntity(site.offset(0, -10, -20)) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity l && !l.getBook().isEmpty(), "the traffic log is on the long desk");
        h.assertTrue(level.getEntitiesOfClass(RestlessEntity.class, new AABB(site.offset(0, -10, -22)).inflate(20)).size() == 1, "one of them was left down there (" + level.getEntitiesOfClass(RestlessEntity.class, new AABB(site).inflate(80)).stream().map(q -> q.blockPosition().subtract(site).toShortString()).toList() + " diff " + level.getDifficulty() + ")");
        h.assertTrue(!AllClearState.get(level).has(Net.HORIZON_KEY), "the big dish isn't known yet");
        // Room by room: the door first.
        Net.use(level, p, d, 11);
        h.assertTrue(!d.door, "the door does not open by hand");
        Net.use(level, p, d, 8);
        h.assertTrue(!Net.isRestored(level, 5), "Set 5 is dark without its feed");
        Net.use(level, p, d, 9);
        h.assertTrue(d.door && at(h, site, door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "the release at the guard desk opens it for good");
        h.assertTrue(at(h, site, NetStations.Exchange.DOOR_LEVER).getValue(BlockStateProperties.POWERED), "and the lever stays over");
        Net.use(level, p, d, 10);
        h.assertTrue(d.feed && at(h, site, NetStations.Exchange.CHANGEOVER).getValue(BlockStateProperties.POWERED), "the changeover is thrown");
        int[] lamp = {0, NetStations.Exchange.LOW + 2, -27};
        h.assertTrue(!lit(h, site, lamp), "the feed takes a moment to reach the set");
        h.runAfterDelay(70, () -> {
            h.assertTrue(lit(h, site, lamp), "the lamp over Set 5 comes on");
            h.assertTrue(level.getBlockState(site.offset(-3, NetStations.Exchange.LOW + 3, -24)).is(com.tmac2k.allclear.registry.ModBlocks.LIGHT_STRIPS.get("orange").get()), "along an amber cable to follow");
            h.assertTrue(!lit(h, site, new int[] {-3, NetStations.Exchange.LOW + 3, -13}), "and nothing else: the guard room stays dark");
            h.assertTrue(level.getEntitiesOfClass(RestlessEntity.class, new AABB(site).inflate(12)).size() >= 2, "something up top heard the relays: two come down the stair");
            Net.use(level, p, d, 8);
            h.assertTrue(!Net.isRestored(level, 5), "the set takes its time coming up");
        });
        h.runAfterDelay(100, () -> {
            h.assertTrue(Net.isRestored(level, 5) && Story.has(p, "net_station_5"), "waking the set restores the exchange and awards the event");
            h.assertTrue(dropped(h, site, NetStations.Exchange.RACK_FRONT, RelayParts.CORE.get()), "the set gives up its core");
            h.assertTrue(AllClearState.get(level).has(Net.HORIZON_KEY), "HORIZON-01 is known to the world");
            h.assertTrue(lit(h, site, NetStations.Exchange.TOP), "the stub mast's beacon is lit");
            h.assertTrue(level.getBlockState(site.offset(0, NetStations.Exchange.LOW + 3, -23)).is(Blocks.REDSTONE_LAMP)
                    && !level.getBlockState(site.offset(0, NetStations.Exchange.LOW + 3, -23)).getValue(BlockStateProperties.LIT), "the exchange room keeps its dark: the screens and one amber set");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_order", timeoutTicks = 300)
    public static void powerTravelsAndTheBeaconComesLast(GameTestHelper h) {
        BlockPos site = station(h, 1);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        Net.inOrder = true;
        int[] sw = NetStations.Rooftop.SWITCH, cabinet = {0, sw[1] + 1, -5}, pad = {NetStations.Rooftop.LANDING[0] - 3, -1, -3};
        ServerPlayer p = player(h, site, sw[0], sw[1] - 1, sw[2] + 1);
        Net.use(level, p, d, 3);
        h.assertTrue(Net.isRestored(level, 2) && Net.lighting(2), "thrown once: the relay is back, and its lamps are on their way");
        h.assertTrue(!lit(h, site, cabinet) && !lit(h, site, NetStations.Rooftop.TOP), "a second of nothing first");
        h.runAfterDelay(26, () -> {
            h.assertTrue(lit(h, site, cabinet), "the cabinet lamp, nearest the breaker, comes on first");
            h.assertTrue(!lit(h, site, pad) && !lit(h, site, NetStations.Rooftop.TOP), "the pad and the beacon are still to come");
        });
        h.runAfterDelay(60, () -> h.assertTrue(!lit(h, site, pad) && Net.lighting(2), "it goes down the building a block a tick: not at the pad yet"));
        h.runAfterDelay(170, () -> {
            h.assertTrue(lit(h, site, pad) && lit(h, site, NetStations.Rooftop.TOP) && !Net.lighting(2), "then down the riser to the pad, lamp by lamp, and the beacon last");
            // A lost map is printed again at any station that is back.
            p.getInventory().clearContent();
            Net.use(level, p, d, 3);
            h.assertTrue(p.getInventory().contains(new ItemStack(Net.MAP.get())), "a restored station prints another chart for a player who lost theirs");
            Net.inOrder = false;
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "net_radio", timeoutTicks = 100)
    public static void theRadioLeadsToEveryDeadStation(GameTestHelper h) {
        BlockPos site = station(h, 0);
        ServerLevel level = h.getLevel();
        Net.Data d = Net.Data.get(level);
        ServerPlayer p = player(h, site, 200, 0, 0), other = player(h, site, 220, 0, 0);
        d.find(0);                                                // somebody walked past it once
        int chapter = AllClearState.get(level).getChapter();
        AllClearState.get(level).setChapter(Math.max(1, chapter));
        h.assertTrue(Net.dead(p).contains(1) && Net.dead(other).contains(1), "a station found and still dead is still pointed at, for everyone");
        h.assertTrue(Net.entries(p).stream().anyMatch(e -> e.name().equals("station_1") && e.kind() == Net.FOUND), "and is on the chart grey");
        long roll = Net.entries(p).stream().filter(e -> e.name().startsWith("station_") && e.name().length() == 9).count();
        h.assertTrue(roll == Net.COUNT, "the chart lists all five, heard or not (" + roll + ")");
        h.assertTrue(Net.hint(p), "the radio gives a bearing to it");
        Net.restore(level, 1, null);
        h.assertTrue(!Net.dead(p).contains(1), "once it answers the radio stops pointing at it");
        // The chart goes down the wire whole.
        var sent = new Net.NetMap(true, Net.entries(p));
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        Net.NetMap.CODEC.encode(buf, sent);
        var back = Net.NetMap.CODEC.decode(buf);
        h.assertTrue(back.open() && back.entries().equals(sent.entries()), "the map payload round-trips");
        AllClearState.get(level).setChapter(chapter);
        done(h, p, other);
    }

    @GameTest(template = PLATFORM, batch = "net_site", timeoutTicks = 200)
    public static void aStationNeverLandsOnSomebodysGround(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Net.autoRaise = false;
        Net.dryCheck = (l, q) -> true;
        Net.reset(level);
        Net.Data d = Net.Data.get(level);
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        int cx = (at.getX() & ~15) + 8, cz = ((at.getZ() - 9000) & ~15) + 8;
        for (int x = (cx - 112) >> 4; x <= (cx + 112) >> 4; x++) for (int z = (cz - 112) >> 4; z <= (cz + 112) >> 4; z++) level.setChunkForced(x, z, true);
        BlockPos centre = Net.ground(level, cx, cz);
        h.assertTrue(Net.free(level, centre, 2) && Net.site(level, centre, 2, 16) != null, "open ground takes a station");
        // A base: a chest and a bed on the spot.
        level.setBlock(centre, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(centre.east(2), Blocks.RED_BED.defaultBlockState(), 3);
        h.assertTrue(!Net.free(level, centre, 2) && !Net.free(level, centre.north(10), 2), "ground with somebody's chest on it is refused");
        for (int i = 0; i < 12 && d.site[2] == null; i++) Net.tryRaise(level, 2, centre, centre);
        h.assertTrue(level.getBlockState(centre).is(Blocks.CHEST) && level.getBlockState(centre.east(2)).is(Blocks.RED_BED), "however often it is tried, the base is never built over");
        if (d.site[2] != null)
            h.assertTrue(Math.max(Math.abs(d.site[2].getX() - centre.getX()), Math.abs(d.site[2].getZ() - centre.getZ())) > NetStations.Tower.RADIUS, "the tower went up clear of it (" + d.site[2] + ")");
        level.setBlock(centre, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(centre.east(2), Blocks.AIR.defaultBlockState(), 3);
        if (d.site[2] != null) sweep(h, d.site[2]);
        // Water.
        BlockPos pond = Net.ground(level, cx - 80, cz - 80);
        h.assertTrue(Net.free(level, pond, 0), "dry ground is free");
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) level.setBlock(pond.below().offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), 3);
        h.assertTrue(!Net.free(level, pond, 0) && Net.site(level, pond, 0, 0) == null, "a station is never stood in water (free " + Net.free(level, pond, 0) + ", site " + Net.site(level, pond, 0, 0) + ", ground " + Net.ground(level, pond.getX(), pond.getZ()) + " pond " + pond + " " + level.getBlockState(pond.below()) + ")");
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) level.setBlock(pond.below().offset(dx, 0, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        // Lived-in chunks, everywhere the search can reach: it gives up on this ground and moves, and raises nothing meanwhile.
        Net.reset(level);
        for (int x = (cx - 112) >> 4; x <= (cx + 112) >> 4; x++) for (int z = (cz - 112) >> 4; z <= (cz + 112) >> 4; z++) level.getChunk(x, z).setInhabitedTime(1_000_000L);
        for (int i = 0; i < 6; i++) h.assertTrue(!Net.tryRaise(level, 0, centre, centre), "lived-in ground is refused, try " + i);
        Net.Data now = Net.Data.get(level);
        h.assertTrue(now.site[0] == null, "nothing was raised on it");
        h.assertTrue(now.moved[0] != null && !now.moved[0].equals(centre), "after six refusals the search moves somewhere else");
        h.assertTrue(Math.hypot(now.moved[0].getX() - centre.getX(), now.moved[0].getZ() - centre.getZ()) >= 90, "a good way off (" + now.moved[0] + ")");
        for (int x = (cx - 112) >> 4; x <= (cx + 112) >> 4; x++) for (int z = (cz - 112) >> 4; z <= (cz + 112) >> 4; z++) {
            level.getChunk(x, z).setInhabitedTime(0L);
            level.setChunkForced(x, z, false);
        }
        Net.reset(level);
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "net_late", timeoutTicks = 300)
    public static void aPlayerWhoWalksUpLaterIsCountedIn(GameTestHelper h) {
        BlockPos site = station(h, 1);
        ServerLevel level = h.getLevel();
        ServerPlayer first = player(h, site, 0, NetStations.Rooftop.SWITCH[1] - 1, 0), late = player(h, site, 300, 0, 0);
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
        d.find(0);
        d.find(3);
        d.door = true;
        d.hold = true;
        d.charge = 640;
        d.step = 7;
        d.target = 11;
        var registries = level.registryAccess();
        Net.Data back = Net.Data.load(d.save(new net.minecraft.nbt.CompoundTag(), registries), registries);
        h.assertTrue(site.equals(back.site[0]) && back.site[1] == null, "the sites come back");
        h.assertTrue(back.battery && !back.board && back.charge == 640 && back.step == 7 && back.target == 11, "and the repairs half done");
        h.assertTrue(back.found(0) && back.found(3) && !back.found(1), "and what has been found");
        h.assertTrue(back.door && !back.feed && back.hold, "and the exchange's door, and a hold that was running");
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
            h.assertTrue(Math.abs(dist - Net.DISTANCE[n - 1]) < 150, "station " + n + " is about " + Net.DISTANCE[n - 1] + " out (" + (int) dist + ")");
        }
        ChunkPos one = old.get(Net.anchor(1));
        BlockPos settlement = new ChunkPos(35, 10).getMiddleBlockPosition(0);
        h.assertTrue(Math.hypot(one.getMiddleBlockX() - settlement.getX(), one.getMiddleBlockZ() - settlement.getZ()) > 400, "station 1 is further from the settlement than the crash is");
        ChunkPos near = old.get(Net.anchor(4)), far = old.get(Net.FAR_ANCHOR);
        double hop = Math.hypot(near.getMiddleBlockX() - far.getMiddleBlockX(), near.getMiddleBlockZ() - far.getMiddleBlockZ());
        h.assertTrue(hop >= 150 && hop <= 250, "the hop is 150 to 250 blocks long (" + (int) hop + ")");
        h.assertTrue(!Net.anchors(level, old), "a map that has them gains nothing");
        h.succeed();
    }
}
