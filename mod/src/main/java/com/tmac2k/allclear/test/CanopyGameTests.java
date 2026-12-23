package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.SurveySuit;
import com.tmac2k.allclear.sky.Canopy;
import com.tmac2k.allclear.sky.CanopyHold;
import com.tmac2k.allclear.sky.CanopyStory;
import com.tmac2k.allclear.sky.CanopyTram;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Game tests for CANOPY the station (Line of Sight, slice E, stage 1). The station reads one saved site, so each
 * test is its own batch and puts it where it wants it, far off the test grid.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CanopyGameTests {
    private static final String PLATFORM = "platform";

    private CanopyGameTests() {}

    private static BlockPos site;

    /** The station given its test site and nothing drawn: for tests of the story that touch no blocks (and so stall nothing). */
    static BlockPos placed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        if (site == null) site = new BlockPos(at.getX() & ~15, Canopy.baseY(level), (at.getZ() - 6000) & ~15);
        Canopy.place(level, site);
        for (String key : new String[]{"carrier_cut", "horizon_known", "canopy_archive"}) com.tmac2k.allclear.world.AllClearState.get(level.getServer()).forgetOnce(key);
        return site;
    }

    /** The station at its test site, the hub drawn (or all of it). */
    static BlockPos station(GameTestHelper h, boolean whole) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        if (site == null) site = new BlockPos(at.getX() & ~15, Canopy.baseY(level), (at.getZ() - 6000) & ~15);
        Canopy.place(level, site);
        for (String key : new String[]{"carrier_cut", "horizon_known", "canopy_archive"}) com.tmac2k.allclear.world.AllClearState.get(level.getServer()).forgetOnce(key);
        if (whole) Canopy.drawNow(level);
        else Canopy.drawNear(level, BlockPos.ZERO, 80);
        force(level, site, true);
        return site;
    }

    /** Keeps the hub's chunks (and the landing deck's) loaded: a mock player holds no chunk tickets. */
    static void force(ServerLevel level, BlockPos o, boolean on) {
        for (int cx = (o.getX() - 80) >> 4; cx <= (o.getX() + 80) >> 4; cx++)
            for (int cz = (o.getZ() - 80) >> 4; cz <= (o.getZ() + 80) >> 4; cz++) level.setChunkForced(cx, cz, on);
    }

    static BlockState at(GameTestHelper h, BlockPos origin, int x, int y, int z) {
        return h.getLevel().getBlockState(origin.offset(x, y, z));
    }

    static ServerPlayer visitor(GameTestHelper h, BlockPos origin, int x, int y, int z, boolean sealed) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        if (sealed) p.setItemSlot(EquipmentSlot.HEAD, sealedHelmet());
        p.teleportTo(h.getLevel(), origin.getX() + x + 0.5, origin.getY() + y, origin.getZ() + z + 0.5, 0F, 0F);
        return p;
    }

    static ItemStack sealedHelmet() {
        ItemStack helmet = new ItemStack(SurveySuit.HELMET.get());
        CustomData.update(DataComponents.CUSTOM_DATA, helmet, tag -> tag.putBoolean("allclear_domeglass", true));
        return helmet;
    }

    static void done(GameTestHelper h, ServerPlayer... players) {
        for (ServerPlayer p : players) h.getLevel().getServer().getPlayerList().remove(p);
        for (String key : new String[]{"carrier_cut", "horizon_known", "canopy_archive"}) com.tmac2k.allclear.world.AllClearState.get(h.getLevel().getServer()).forgetOnce(key);
        BlockPos o = Canopy.origin(h.getLevel().getServer());
        if (o != null) force(h.getLevel(), o, false);
        h.succeed();
    }

    // ---------------------------------------------------------------- the design, walked

    private static boolean lockShut;

    private static boolean blocks(ServerLevel level, int x, int y, int z) {
        if (lockShut && x == CanopyStation.LOCK_OUTER_X && Math.abs(z) <= 1 && y >= 9 && y <= 11) return true;
        int zone = CanopyStation.zone(x, y, z);
        BlockState s;
        if (zone >= 0) s = CanopyStation.state(zone, CanopyStation.PRISTINE);
        else {
            var fitting = CanopyStation.fitting(level, x, y, z);
            s = fitting != null ? fitting.defaultBlockState() : CanopyStation.at(x, y, z);
        }
        return s != null && s != CanopyStation.HATCH && s.blocksMotion();
    }

    private static boolean stands(ServerLevel level, int x, int y, int z) {
        return !blocks(level, x, y, z) && !blocks(level, x, y + 1, z) && blocks(level, x, y - 1, z);
    }

    /** Everywhere a walker can get to from the refuge lockers, stepping up one and dropping up to three. */
    private static java.util.Set<Long> walk(ServerLevel level) {
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<>();
        open.add(CanopyStation.REFUGE);
        seen.add(CanopyStation.REFUGE.asLong());
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            for (int[] s : steps)
                for (int dy = 1; dy >= -3; dy--) {
                    int x = p.getX() + s[0], y = p.getY() + dy, z = p.getZ() + s[1];
                    if (Math.abs(x) > 170 || Math.abs(z) > 170) break;
                    if (dy < 0 && blocks(level, x, y + 2, z)) break;                 // no headroom to step off
                    if (!stands(level, x, y, z)) continue;
                    if (seen.add(BlockPos.asLong(x, y, z))) open.add(new BlockPos(x, y, z));
                    break;
                }
        }
        return seen;
    }

    private static boolean reached(java.util.Set<Long> seen, BlockPos target, int within) {
        for (int dx = -within; dx <= within; dx++)
            for (int dy = -2; dy <= 1; dy++)
                for (int dz = -within; dz <= within; dz++)
                    if (seen.contains(BlockPos.asLong(target.getX() + dx, target.getY() + dy, target.getZ() + dz))) return true;
        return false;
    }

    /** Every room and every fixture can be walked to from the lockers: no sealed room, no stair that doesn't climb. */
    @GameTest(template = PLATFORM, batch = "canopy_walk", timeoutTicks = 600)
    public static void everythingCanBeWalkedTo(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        java.util.Set<Long> seen = walk(level);
        java.util.Map<String, BlockPos> want = new java.util.LinkedHashMap<>();
        want.put("landing deck", new BlockPos(50, 9, 0));
        want.put("brake", CanopyStation.BRAKE);
        want.put("console", CanopyStation.CONSOLE);
        for (int i = 0; i < 3; i++) want.put("splice " + i, CanopyStation.SPLICES[i]);
        for (int i = 0; i < 2; i++) want.put("wheel " + i, CanopyStation.WHEELS[i]);
        for (int i = 0; i < 3; i++) want.put("breaker " + i, CanopyStation.BREAKERS[i]);
        for (int i = 0; i < 3; i++) want.put("clock " + i, CanopyStation.CLOCKS[i]);
        for (int i = 0; i < 8; i++) want.put("spool " + i, CanopyStation.SPOOLS[i]);
        for (int i = 0; i < 8; i++) want.put("pylon core " + i, CanopyStation.core(i));
        for (int i = 0; i < CanopyStation.POSTS.length; i++) want.put("post " + i, new BlockPos(CanopyStation.POSTS[i][0], CanopyStation.POSTS[i][1], CanopyStation.POSTS[i][2]));
        want.put("garden far end", new BlockPos(0, 1, -154));
        want.put("commons far end", new BlockPos(0, 1, 154));
        want.put("quarters far end", new BlockPos(-154, 1, 0));
        want.put("power far end", new BlockPos(154, 1, 0));
        StringBuilder missing = new StringBuilder();
        want.forEach((name, pos) -> { if (!reached(seen, pos, 2)) missing.append(name).append(' ').append(pos.toShortString()).append("; "); });
        h.assertTrue(missing.isEmpty(), "cannot be walked to from the lockers (" + seen.size() + " cells reached): " + missing);
        // And with the airlock shut nobody can walk out of the hull.
        lockShut = true;
        java.util.Set<Long> sealed = walk(level);
        lockShut = false;
        for (long cell : sealed) {
            BlockPos p = BlockPos.of(cell);
            h.assertTrue(CanopyStation.inside(p.getX(), p.getY(), p.getZ()), "a walker gets outside the hull at " + p.toShortString());
        }
        h.succeed();
    }

    /** The posts and fixtures are where the design says: nothing stands in a post, each fixture's cell is its own. */
    @GameTest(template = PLATFORM, batch = "canopy_hull", timeoutTicks = 1200)
    public static void stationDrawsAndHolds(GameTestHelper h) {
        BlockPos o = station(h, true);
        ServerLevel level = h.getLevel();
        h.assertTrue(at(h, o, 23, 10, 0) == CanopyStation.HATCH, "the outer hatch is shut");
        h.assertTrue(at(h, o, 24, 26, 0) == CanopyStation.OUTER, "the core's outer door is shut");
        h.assertTrue(at(h, o, 0, 26, 11) == CanopyStation.SPLICE_IN, "a splice is in");
        h.assertTrue(at(h, o, 0, 64, 0) == CanopyStation.LIT, "the mast head is lit");
        h.assertTrue(at(h, o, 0, 2, 5).is(net.minecraft.world.level.block.Blocks.LEVER), "the tram brake is a lever");
        h.assertTrue(at(h, o, 157, 3, 0).is(net.minecraft.world.level.block.Blocks.LEVER), "a breaker is a lever");
        h.assertTrue(at(h, o, 158, 0, 0).is(com.tmac2k.allclear.registry.ModBlocks.BLACK_GLOSSY_PANEL.get()), "the hull is black panel");
        for (int[] post : CanopyStation.POSTS)
            h.assertTrue(at(h, o, post[0], post[1], post[2]).isAir() && at(h, o, post[0], post[1] + 1, post[2]).isAir()
                    && !at(h, o, post[0], post[1] - 1, post[2]).isAir(), "a post is somewhere to stand: " + post[0] + " " + post[1] + " " + post[2]);
        // The hull holds, a fitting holds, and something of the player's own does not.
        h.assertTrue(Canopy.isHull(level, o.offset(157, 0, 0)), "hull is protected");
        h.assertTrue(Canopy.isHull(level, o.offset(0, 2, 5)), "the brake is protected");
        h.assertTrue(Canopy.isHull(level, o.offset(0, 26, 11)), "a splice is protected");
        level.setBlock(o.offset(121, 1, 30), net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState(), 3);
        h.assertTrue(!Canopy.isHull(level, o.offset(121, 1, 30)), "a block somebody put down is theirs");
        level.removeBlock(o.offset(121, 1, 30), false);
        // Nothing wild is made aboard; STEWARD's own are let in.
        var zombie = EntityType.ZOMBIE.spawn(level, o.offset(121, 1, 30), MobSpawnType.EVENT);
        h.assertTrue(zombie == null || !zombie.isAlive() || zombie.isRemoved() || level.getEntity(zombie.getUUID()) == null, "a zombie does not join the ring");
        var staff = com.tmac2k.allclear.registry.ModEntities.FACSIMILE.get().spawn(level, o.offset(121, 1, 34), MobSpawnType.EVENT);
        h.assertTrue(staff != null && level.getEntity(staff.getUUID()) != null, "a Facsimile does");
        staff.discard();
        // The switched cells follow the bits.
        Canopy.set(level, CanopyStation.HUB_POWER, false);
        Canopy.refresh(level);
        h.assertTrue(at(h, o, 0, 64, 0) == CanopyStation.LIT, "the mast is the pylons', not the hub's");
        h.assertTrue(at(h, o, 20, 13, 0) == CanopyStation.UNLIT, "the hub goes dark");
        Canopy.set(level, 1L << CanopyStation.OUTER_BIT, true);
        Canopy.refresh(level);
        h.assertTrue(at(h, o, 24, 26, 0).isAir(), "the outer door opens");
        Canopy.relight(level, 3);
        Canopy.refresh(level);
        h.assertTrue(level.getBlockState(o.offset(CanopyStation.core(3))) == CanopyStation.JAMMER, "a relit pylon shows a core to cut");
        h.assertTrue(!Canopy.isHull(level, o.offset(CanopyStation.core(3))), "and the core can be cut");
        done(h);
    }

    /** The airlock opens for whoever waits on the deck, one hatch at a time, and passes them through. */
    @GameTest(template = PLATFORM, batch = "canopy_lock", timeoutTicks = 600)
    public static void airlockLetsAVisitorIn(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerPlayer p = visitor(h, o, 26, 9, 0, true);
        h.runAfterDelay(30, () -> {
            h.assertTrue(at(h, o, 23, 10, 0).isAir(), "the outer hatch opens for somebody on the deck");
            h.assertTrue(at(h, o, 18, 10, 0) == CanopyStation.HATCH, "the inner hatch stays shut");
            p.teleportTo(h.getLevel(), o.getX() + 20.5, o.getY() + 9, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(140, () -> {
            h.assertTrue(at(h, o, 23, 10, 0) == CanopyStation.HATCH, "the outer hatch shuts behind them");
            h.assertTrue(at(h, o, 18, 10, 0).isAir(), "and the inner hatch opens");
            h.assertTrue(Canopy.aboard(p), "the chamber is aboard");
            done(h, p);
        });
    }

    /** Thin air: warned at once, slowed at fifteen seconds, hurt from thirty; a sealed suit and a hull are both fine. */
    @GameTest(template = PLATFORM, batch = "canopy_air", timeoutTicks = 600)
    public static void thinAirWarnsThenHurts(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerPlayer open = visitor(h, o, 50, 9, 6, false), sealed = visitor(h, o, 50, 9, -6, true), inside = visitor(h, o, 11, 9, 0, false);
        h.assertTrue(Canopy.thin(open) && Canopy.thin(sealed) && !Canopy.thin(inside), "the deck is thin air, the lockers are not");
        h.runAfterDelay(25, () -> {
            h.assertTrue(open.getPersistentData().getInt(Canopy.EXPOSURE_TAG) > 0, "an open suit counts exposure");
            h.assertTrue(open.getPersistentData().contains(Canopy.WARNED_TAG), "and is warned at once");
            h.assertTrue(sealed.getPersistentData().getInt(Canopy.EXPOSURE_TAG) == 0, "a sealed suit counts none");
            h.assertTrue(inside.getPersistentData().getInt(Canopy.EXPOSURE_TAG) == 0, "nor does anyone in the hull");
            h.assertTrue(open.getHealth() == open.getMaxHealth(), "a warning is not harm");
            open.getPersistentData().putInt(Canopy.EXPOSURE_TAG, Canopy.HURT_AT - 1);
        });
        h.runAfterDelay(120, () -> {
            h.assertTrue(open.getHealth() < open.getMaxHealth(), "after thirty seconds it hurts");
            h.assertTrue(open.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "and slows");
            h.assertTrue(sealed.getHealth() == sealed.getMaxHealth() && !sealed.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "the sealed suit is untouched");
            // Back in a hull it clears.
            open.teleportTo(h.getLevel(), o.getX() + 11.5, o.getY() + 9, o.getZ() + 2.5, 0F, 0F);
            int was = open.getPersistentData().getInt(Canopy.EXPOSURE_TAG);
            h.runAfterDelay(40, () -> {
                h.assertTrue(open.getPersistentData().getInt(Canopy.EXPOSURE_TAG) < was, "exposure clears inside");
                done(h, open, sealed, inside);
            });
        });
    }

    /** The ring in the sky is the state of the world. */
    @GameTest(template = PLATFORM, batch = "canopy_sky", timeoutTicks = 200)
    public static void skyFollowsTheWorld(GameTestHelper h) {
        placed(h);
        ServerLevel level = h.getLevel();
        var server = level.getServer();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        h.assertTrue(Canopy.skyMode(server) == 1, "cyan while the carrier is up");
        Canopy.set(level, CanopyStation.EXTERIOR | CanopyStation.PYLONS, false);
        Canopy.set(level, CanopyStation.AMBER, true);
        h.assertTrue(Canopy.skyMode(server) == 2, "dark with one amber sector after a refusal");
        Canopy.set(level, CanopyStation.EXTERIOR, true);
        h.assertTrue(Canopy.skyMode(server) == 3, "cyan with one amber sector after an acceptance");
        int[] modes = {4, 5, 5, 6, 7};
        String[] endings = {"destroy", "fight", "leave", "amend", "cure"};
        for (int i = 0; i < endings.length; i++) {
            Canopy.ending(p, endings[i]);
            h.assertTrue(Canopy.skyMode(server) == modes[i], endings[i] + " colours the ring");
        }
        Canopy.ending(p, "too_late");
        h.assertTrue(Canopy.skyMode(server) == 7, "an ending that says nothing of the ring leaves it");
        done(h, p);
    }

    // ---------------------------------------------------------------- the chapter's second half

    private static com.tmac2k.allclear.sky.Canopy.Data data(GameTestHelper h) {
        return Canopy.Data.get(h.getLevel().getServer());
    }

    private static boolean has(ServerPlayer p, String event) {
        return com.tmac2k.allclear.story.Story.has(p, event);
    }

    /** A sealed visitor standing at the carrier console in the Switching Core. */
    private static ServerPlayer atConsole(GameTestHelper h, BlockPos o) {
        return visitor(h, o, 0, 25, -4, true);
    }

    private static void route(GameTestHelper h, ServerPlayer p, boolean power) {
        var d = data(h);
        if (power) for (int i = 0; i < 3; i++) CanopyStory.breaker(h.getLevel(), d, p, i);
        else {
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(com.tmac2k.allclear.registry.RelayParts.CRYSTAL.get()));
            for (int i : new int[]{0, 0, 2, 2, 2, 2}) CanopyStory.nudge(h.getLevel(), d, p, i);
        }
    }

    /** The power way, the refusal, a splice pulled by hand, and the carrier down: a real person answers. */
    @GameTest(template = PLATFORM, batch = "canopy_power", timeoutTicks = 800)
    public static void powerRouteRefusalAndTheHold(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
        CanopyStory.console(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.OFFER) == 0, "the console is locked while the carrier is sound");
        h.assertTrue(CanopyStory.carrierUp(p), "the carrier is up");
        CanopyStory.breaker(level, d, p, 0);
        CanopyStory.breaker(level, d, p, 1);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == 0, "two breakers are not a route");
        CanopyStory.breaker(level, d, p, 2);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == CanopyStory.POWER, "three breakers: the power way");
        h.assertTrue(has(p, "canopy_route") && has(p, "canopy_route_power") && !has(p, "canopy_route_timing"), "the power way is awarded, and only that");
        h.assertTrue(!Canopy.has(level, CanopyStation.HUB_POWER), "the station is dark");
        h.assertTrue((Canopy.Data.get(level.getServer()).bits() & CanopyStation.PYLONS) == CanopyStation.PYLONS, "the pylons have their own supply");
        route(h, p, false);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == CanopyStory.POWER && !has(p, "canopy_route_timing"), "choosing one way closes the other");
        CanopyStory.console(level, d, p);
        h.assertTrue(has(p, "canopy_offer") && d.story().getInt(CanopyStory.OFFER) == CanopyStory.OFFERED, "the offer is made");
        h.assertTrue(CanopyStory.answer(p, false), "the refusal is taken");
        h.assertTrue(has(p, "canopy_offer_refuse") && !has(p, "canopy_offer_accept"), "the refusal is awarded, and only that");
        h.assertTrue(CanopyHold.active(d), "the hold begins");
        h.assertTrue(!CanopyStory.answer(p, true), "the answer cannot be changed");
        p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() + 9.5, 0F, 0F);
        CanopyHold.pull(level, d, p, 0);
        h.runAfterDelay(20, () -> h.assertTrue((d.bits() >> CanopyStation.SPLICE_BIT & 1) != 0, "a splice takes a short hold to pull"));
        h.runAfterDelay(60, () -> {
            h.assertTrue((d.bits() >> CanopyStation.SPLICE_BIT & 1) == 0, "the splice is out");
            Canopy.refresh(level);
            h.assertTrue(at(h, o, 0, 26, 11) == CanopyStation.SPLICE_OUT, "and looks it");
            h.assertTrue(d.story().getInt("Prog") > 0, "the carrier bleeds while a splice is out");
            h.assertTrue(!state.has("carrier_cut"), "not cut yet");
            d.story().putInt("Prog", CanopyHold.TOTAL - 1);
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE, "the carrier is down");
            h.assertTrue(state.has("carrier_cut") && has(p, "carrier_cut"), "carrier_cut, for the world and the player");
            h.assertTrue(has(p, "mission_link"), "the link is theirs");
            h.assertTrue(Canopy.skyMode(level.getServer()) == 2, "the ring is dark but for one amber sector");
            h.assertTrue(!CanopyStory.carrierUp(p), "the carrier is no longer up");
            h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "STEWARD's people stand down");
        });
        h.runAfterDelay(700, () -> {
            h.assertTrue(has(p, "marian_contact"), "a real person answers, on the station");
            done(h, p);
        });
    }

    /** The timing way and the offer taken: two minutes of STEWARD's company, then contact, and the ring stays lit. */
    @GameTest(template = PLATFORM, batch = "canopy_timing", timeoutTicks = 400)
    public static void timingRouteAndTheOfferTaken(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        CanopyStory.nudge(level, d, p, 0);
        h.assertTrue(CanopyStation.phase(d.bits(), 0) == 0, "a clock does not move without a tuning crystal");
        route(h, p, false);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == CanopyStory.TIMING, "the clocks a third of a turn apart: the timing way");
        h.assertTrue(has(p, "canopy_route") && has(p, "canopy_route_timing") && !has(p, "canopy_route_power"), "the timing way is awarded, and only that");
        h.assertTrue(Canopy.has(level, CanopyStation.HUB_POWER), "the station keeps working");
        CanopyStory.breaker(level, d, p, 0);
        h.assertTrue((d.bits() >> CanopyStation.BREAKER_BIT & 7) == 0, "the breakers are sealed after the clocks");
        CanopyStory.console(level, d, p);
        h.assertTrue(CanopyStory.answer(p, true), "the offer is taken");
        h.assertTrue(has(p, "canopy_offer_accept") && !has(p, "canopy_offer_refuse"), "the acceptance is awarded, and only that");
        h.assertTrue(!CanopyHold.active(d) && d.story().getInt(CanopyStory.WAIT) == CanopyStory.WAIT_TICKS, "no hold: a wait of two minutes");
        h.assertTrue(CanopyStory.carrierUp(p), "the carrier is still up while STEWARD talks");
        d.story().putInt(CanopyStory.WAIT, 20);
        h.runAfterDelay(40, () -> {
            var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE, "the message is sent");
            h.assertTrue(state.has("carrier_cut") && has(p, "carrier_cut") && has(p, "mission_link"), "and the chapter moves on for them too");
            h.assertTrue(Canopy.skyMode(level.getServer()) == 3, "the ring stays lit, with one amber sector");
            done(h, p);
        });
    }

    /** A failed try: the relay recharges, half the ground is kept, and the console starts it again. */
    @GameTest(template = PLATFORM, batch = "canopy_fail", timeoutTicks = 200)
    public static void holdFailsSoftAndRestarts(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        route(h, p, true);
        CanopyStory.console(level, d, p);
        CanopyStory.answer(p, false);
        d.setBits(d.bits() & ~CanopyStation.SPLICED);
        d.story().putInt("Prog", 6000);
        CanopyHold.arrive(level, d, 0, 1, 1);
        h.assertTrue(CanopyHold.squad(level, d).size() == 2, "a car's worth step off");
        CanopyHold.fail(level, d, "canopy_fail_left");
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.RECHARGING, "the relay recharges");
        h.assertTrue(d.story().getInt("Prog") == 3000, "half the ground is kept");
        h.assertTrue((d.bits() & CanopyStation.SPLICED) == CanopyStation.SPLICED, "the splices are back in");
        h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "the squads go");
        h.assertTrue(!com.tmac2k.allclear.world.AllClearState.get(level.getServer()).has("carrier_cut"), "nothing is cut");
        CanopyStory.console(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.RECHARGING, "not while it recharges");
        d.story().putLong("Recharge", level.getGameTime());
        CanopyStory.console(level, d, p);
        h.assertTrue(CanopyHold.active(d) && d.story().getInt("Prog") == 3000, "the console starts it again, from where it was");
        // A restart in the middle: nothing but the saved story is needed to carry on.
        CanopyStory.resetForTests();
        h.runAfterDelay(20, () -> {
            h.assertTrue(CanopyHold.active(d), "the hold carries on after its transient state is lost");
            done(h, p);
        });
    }

    /** Nobody dies of the hold: back to the lockers with everything, and it costs a minute. */
    @GameTest(template = PLATFORM, batch = "canopy_death", timeoutTicks = 200)
    public static void dyingReturnsToTheLockers(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        route(h, p, true);
        CanopyStory.console(level, d, p);
        CanopyStory.answer(p, false);
        d.story().putInt("Prog", 6000);
        p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
        p.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "they are not dead, and whole");
        BlockPos refuge = o.offset(CanopyStation.REFUGE);
        h.assertTrue(p.blockPosition().distSqr(refuge) <= 2, "they are at the refuge lockers");
        h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3, "with everything they had");
        h.assertTrue(d.story().getInt("Prog") == 6000 - CanopyHold.MINUTE, "and it cost a minute");
        h.assertTrue(CanopyHold.active(d), "the hold goes on");
        done(h, p);
    }

    /** The last third: the outer doors open only on sealed visors, and are sealed again by hand. */
    @GameTest(template = PLATFORM, batch = "canopy_breach", timeoutTicks = 400)
    public static void outerDoorsOpenOnlyOnTheSealed(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        route(h, p, true);
        CanopyStory.console(level, d, p);
        CanopyStory.answer(p, false);
        d.story().putInt("Prog", CanopyHold.TOTAL * 2 / 3 + 1);
        long doors = 3L << CanopyStation.OUTER_BIT;
        h.runAfterDelay(20, () -> {
            h.assertTrue(d.story().getInt("Breach") == 1, "it says what it will do first");
            h.assertTrue((d.bits() & doors) == 0, "and the doors are still shut");
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue((d.bits() & doors) == doors, "the outer doors are open");
            CanopyHold.seal(level, d, p, 0);
            CanopyHold.seal(level, d, p, 1);
            h.assertTrue((d.bits() & doors) == 0, "sealed by hand");
        });
        h.runAfterDelay(220, () -> {
            h.assertTrue(d.story().getInt("Breach") == 3, "and it is over");
            // Again, with somebody whose visor is not sealed: it will not.
            CanopyHold.fail(level, d, "canopy_fail_left");
            d.story().putLong("Recharge", level.getGameTime());
            d.story().putInt("Breach", 0);
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            CanopyStory.console(level, d, p);
            d.story().putInt("Breach", 0);
            d.story().putInt("Prog", CanopyHold.TOTAL * 2 / 3 + 1);
        });
        h.runAfterDelay(240, () -> h.assertTrue(d.story().getInt("Breach") == 3, "an unsealed visor: it says it will not"));
        h.runAfterDelay(390, () -> {
            h.assertTrue((d.bits() & doors) == 0, "and it does not");
            done(h, p);
        });
    }

    /** A Lineman at a pulled splice puts it back; a wave is the size the route and the company call for. */
    @GameTest(template = PLATFORM, batch = "canopy_lineman", timeoutTicks = 400)
    public static void linemenPutSplicesBack(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(0, 1, CanopyStory.POWER), new int[]{1, 0}), "first third, alone: one Lineman");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(1, 1, CanopyStory.POWER), new int[]{1, 1}), "second third: a sentry with it");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 1, CanopyStory.POWER), new int[]{2, 1}), "last third: two Linemen");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 2, CanopyStory.POWER), new int[]{3, 2}), "one more of each for a second player");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 9, CanopyStory.POWER), new int[]{5, 4}), "capped");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 1, CanopyStory.TIMING), new int[]{2, 0}), "fewer on the timing way");
        ServerPlayer p = atConsole(h, o);
        route(h, p, true);
        CanopyStory.console(level, d, p);
        CanopyStory.answer(p, false);
        d.setBits(d.bits() & ~(1L << CanopyStation.SPLICE_BIT));
        CanopyHold.arrive(level, d, 0, 1, 0);
        var squad = CanopyHold.squad(level, d);
        h.assertTrue(squad.size() == 1 && squad.get(0).getKind() == com.tmac2k.allclear.entity.FacsimileEntity.SquadKind.LINEMAN, "a Lineman steps off");
        BlockPos splice = o.offset(CanopyStation.SPLICES[0]);
        h.assertTrue(squad.get(0).getPersistentData().getLong(com.tmac2k.allclear.entity.ai.facsimile.LinemanGoal.BREAKER_TAG) == splice.asLong(), "and is sent to the splice that is out");
        squad.get(0).teleportTo(splice.getX() + 0.5, o.getY() + 25, splice.getZ() - 1.5);
        h.runAfterDelay(160, () -> {
            h.assertTrue((d.bits() >> CanopyStation.SPLICE_BIT & 1) != 0, "the Lineman has put the splice back");
            done(h, p);
        });
    }

    /** Old saves: somebody with Marian already on the line is past every gate and holds every event. */
    @GameTest(template = PLATFORM, batch = "canopy_old", timeoutTicks = 100)
    public static void oldSavesArePastIt(GameTestHelper h) {
        placed(h);
        ServerLevel level = h.getLevel();
        ServerPlayer fresh = h.makeMockServerPlayerInLevel(), old = h.makeMockServerPlayerInLevel();
        com.tmac2k.allclear.story.Story.award(old, "marian_contact");
        CanopyStory.onLogin(fresh);
        h.assertTrue(CanopyStory.carrierUp(fresh), "a new player's relay is spoken over");
        CanopyStory.onLogin(old);
        for (String e : CanopyStory.EVENTS) {
            h.assertTrue(has(old, e), "an old save is given " + e);
            h.assertTrue(!has(fresh, e), "a new player is not given " + e);
        }
        h.assertTrue(!CanopyStory.carrierUp(old), "and their relay is never spoken over");
        h.assertTrue(!CanopyStory.carrierUp(fresh) && data(h).story().getInt(CanopyStory.HOLD) == CanopyHold.DONE, "and the world is past it with them");
        h.assertTrue(com.tmac2k.allclear.world.AllClearState.get(level.getServer()).has("horizon_known"), "the horizon is known");
        done(h, fresh, old);
    }

    /** The relay on the ground: spoken over while the carrier is up, a real person once it is cut. */
    @GameTest(template = PLATFORM, batch = "canopy_relay", timeoutTicks = 100)
    public static void relayIsSpokenOverUntilTheCarrierIsCut(GameTestHelper h) {
        placed(h);
        ServerLevel level = h.getLevel();
        var d = data(h);
        var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        BlockPos ground = h.absolutePos(new BlockPos(1, 2, 1));
        BlockPos relay = new BlockPos(ground.getX(), 150, ground.getZ());
        for (int k = 1; k <= com.tmac2k.allclear.story.OwnVoice.ANTENNA; k++) level.setBlock(relay.above(k), net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState(), 3);
        int chapter = state.getChapter();
        state.setChapter(6);
        com.tmac2k.allclear.story.OwnVoice.use(p, level, relay);
        h.assertTrue(has(p, "relay_online"), "the relay is on line");
        h.assertTrue(!has(p, "mission_link"), "but nobody real is on it");
        h.assertTrue(state.has("horizon_known"), "and now they know where the voice comes from");
        CanopyHold.finish(level, d, false);
        h.assertTrue(state.has("carrier_cut") && !CanopyStory.carrierUp(p), "the carrier comes down");
        h.assertTrue(!has(p, "carrier_cut"), "somebody on the ground did not cut it");
        com.tmac2k.allclear.story.OwnVoice.use(p, level, relay);
        h.assertTrue(has(p, "mission_link"), "afterwards any relay reaches Marian");
        state.setChapter(chapter);
        for (int k = 1; k <= com.tmac2k.allclear.story.OwnVoice.ANTENNA; k++) level.removeBlock(relay.above(k), false);
        done(h, p);
    }

    /** The Archive: eight spools, and a case that holds three. */
    @GameTest(template = PLATFORM, batch = "canopy_archive", timeoutTicks = 100)
    public static void spoolCaseHoldsThree(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = visitor(h, o, 9, 17, 0, true);
        h.assertTrue(CanopyStory.toggle(level, d, p, 0) && CanopyStory.toggle(level, d, p, 6), "two spools go in");
        h.assertTrue(!has(p, "canopy_archive"), "two is not the choice made");
        h.assertTrue(CanopyStory.toggle(level, d, p, 7), "a third goes in");
        h.assertTrue(has(p, "canopy_archive"), "three: the choice is made");
        h.assertTrue(!CanopyStory.toggle(level, d, p, 3), "a fourth does not");
        ItemStack held = ItemStack.EMPTY;
        for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(com.tmac2k.allclear.registry.CanopyItems.SPOOL_CASE.get())) held = p.getInventory().getItem(k);
        h.assertTrue(!held.isEmpty() && com.tmac2k.allclear.registry.CanopyItems.mask(held) == (1 | 1 << 6 | 1 << 7), "the case holds those three");
        h.assertTrue(CanopyStory.toggle(level, d, p, 0) && CanopyStory.toggle(level, d, p, 3), "one out, another in");
        h.assertTrue(com.tmac2k.allclear.registry.CanopyItems.mask(held) == (1 << 3 | 1 << 6 | 1 << 7), "and the case follows");
        for (int i = 0; i < com.tmac2k.allclear.registry.CanopyItems.SPOOLS; i++)
            h.assertTrue(com.tmac2k.allclear.registry.CanopyItems.letter(i).size() == com.tmac2k.allclear.registry.CanopyItems.PAGES[i], "spool " + (i + 1) + " reads");
        p.teleportTo(level, o.getX() + 100.5, o.getY() + 1, o.getZ() + 0.5, 0F, 0F);
        h.assertTrue(!CanopyStory.toggle(level, d, p, 6), "the spools do not leave the Archive");
        done(h, p);
    }

    /** STEWARD's counter-move: one pylon relit, to be gone up to and cut; a mast on the ground only for those never aboard. */
    @GameTest(template = PLATFORM, batch = "canopy_relit", timeoutTicks = 200)
    public static void relitPylonIsCutByHand(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        CanopyHold.finish(level, d, false);
        h.assertTrue(CanopyStory.relightForJam(p) == null, "never aboard: the mast is on the ground");
        com.tmac2k.allclear.story.Story.award(p, "canopy_aboard");
        BlockPos core = CanopyStory.relightForJam(p);
        h.assertTrue(core != null, "aboard once: a pylon is relit");
        int pylon = CanopyStation.relit(d.bits());
        h.assertTrue(pylon >= 1 && core.equals(o.offset(CanopyStation.core(pylon))), "and its core is where it says");
        h.assertTrue((d.bits() >> (CanopyStation.PYLON_BIT + pylon) & 1) != 0, "the pylon is lit");
        h.assertTrue(level.getBlockState(core) == CanopyStation.JAMMER, "the core is there to break");
        level.removeBlock(core, false);
        CanopyStory.coreCut(level, d, core);
        h.assertTrue(CanopyStation.relit(d.bits()) < 0 && (d.bits() >> (CanopyStation.PYLON_BIT + pylon) & 1) == 0, "cut: the pylon is dark again");
        done(h, p);
    }

    /** The tram's lane is clear the whole way, and on the timing way a wave comes in by it. */
    @GameTest(template = PLATFORM, batch = "canopy_tram", timeoutTicks = 400)
    public static void tramLaneIsClearAndBringsAWave(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        StringBuilder blocked = new StringBuilder();
        for (int q = 0; q < 4; q++) {
            for (int u = 16; u <= 114; u++)
                for (int y = 1; y <= 3; y++) {
                    int x = CanopyStation.frameX(q, u, -5), z = CanopyStation.frameZ(q, u, -5);
                    if (blocks(level, x, y, z) && blocked.length() < 300) blocked.append(" spoke ").append(q).append(" u ").append(u).append(" y ").append(y);
                }
            for (int step = 0; step <= 18; step++) {
                double a = Math.toRadians(q * 90 + step * 5);
                int x = (int) Math.floor(0.5 + Math.cos(a) * 115), z = (int) Math.floor(0.5 + Math.sin(a) * 115);
                for (int y = 1; y <= 3; y++)
                    if (blocks(level, x, y, z) && blocked.length() < 300) blocked.append(" arc ").append(q).append(" step ").append(step).append(" y ").append(y);
            }
        }
        h.assertTrue(blocked.length() == 0, "the tram lane is blocked at" + blocked);
        ServerPlayer p = atConsole(h, o);
        route(h, p, false);
        CanopyStory.console(level, d, p);
        CanopyStory.answer(p, false);
        d.story().putInt("NextWave", 0);
        h.runAfterDelay(20, () -> {
            h.assertTrue(CanopyTram.waveOnItsWay(), "a car is on its way in");
            h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "and nobody has stepped off yet");
        });
        h.runAfterDelay(170, () -> {
            h.assertTrue(!CanopyHold.squad(level, d).isEmpty(), "the car's people step off at the hub");
            h.assertTrue(!CanopyTram.waveOnItsWay(), "and the car is gone");
            done(h, p);
        });
    }
}
