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
    /** World keys the chapter leaves behind: forgotten before and after each test, so no test (ours or anyone's) inherits another's world. */
    private static final String[] KEYS = {"carrier_cut", "horizon_known", "canopy_aboard", "canopy_staff", "canopy_archive", "canopy_route", "canopy_route_power", "canopy_route_timing",
            "canopy_offer", "canopy_offer_accept", "canopy_offer_refuse"};

    /** The station given its test site and nothing drawn: for tests of the story that touch no blocks (and so stall nothing). */
    static BlockPos placed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        if (site == null) site = new BlockPos(at.getX() & ~15, Canopy.baseY(level), (at.getZ() - 6000) & ~15);
        Canopy.place(level, site);
        for (String key : KEYS) com.tmac2k.allclear.world.AllClearState.get(level.getServer()).forgetOnce(key);
        return site;
    }

    /** The station at its test site, the hub drawn (or all of it). */
    static BlockPos station(GameTestHelper h, boolean whole) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        if (site == null) site = new BlockPos(at.getX() & ~15, Canopy.baseY(level), (at.getZ() - 6000) & ~15);
        Canopy.place(level, site);
        for (String key : KEYS) com.tmac2k.allclear.world.AllClearState.get(level.getServer()).forgetOnce(key);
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
        for (String key : KEYS) com.tmac2k.allclear.world.AllClearState.get(h.getLevel().getServer()).forgetOnce(key);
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

    /** Outside the hub the hull is pale within and black without: no pale face is open to the sky. */
    @GameTest(template = PLATFORM, batch = "canopy_walk", timeoutTicks = 600)
    public static void thePaleLiningIsNeverSeenFromOutside(GameTestHelper h) {
        var pale = com.tmac2k.allclear.registry.ModBlocks.HULL_PLATE.get();
        int lined = 0;
        for (int x = CanopyStation.MIN_X; x <= CanopyStation.MAX_X; x++)
            for (int z = CanopyStation.MIN_Z; z <= CanopyStation.MAX_Z; z++) {
                if ((double) x * x + (double) z * z <= CanopyStation.HUB * CanopyStation.HUB || !CanopyStation.column(x, z)) continue;
                for (int y = 1; y <= CanopyStation.ROOM_TOP; y++) {
                    BlockState s = CanopyStation.at(x, y, z);
                    if (s == null || !s.is(pale) || CanopyStation.zone(x, y, z) >= 0) continue;
                    lined++;
                    for (var side : net.minecraft.core.Direction.values()) {
                        int nx = x + side.getStepX(), ny = y + side.getStepY(), nz = z + side.getStepZ();
                        if (CanopyStation.inside(nx, ny, nz)) continue;
                        h.assertTrue(CanopyStation.column(nx, nz) && (CanopyStation.at(nx, ny, nz) != null || CanopyStation.zone(nx, ny, nz) >= 0),
                                "pale hull open to the sky at " + x + " " + y + " " + z + " towards " + side);
                    }
                }
            }
        h.assertTrue(lined > 5000, "the ring, the spokes and the rooms are lined, " + lined);
        h.succeed();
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
        ServerPlayer p = visitor(h, o, 0, 25, -4, true);
        com.tmac2k.allclear.story.Story.award(p, "relay_online");                  // the console asks for one before it can be cut
        return p;
    }

    private static void route(GameTestHelper h, ServerPlayer p, boolean power) {
        var d = data(h);
        if (power) for (int i = 0; i < 6; i++) CanopyStory.breaker(h.getLevel(), d, p, i / 2);        // the lever, then its link
        else {
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(com.tmac2k.allclear.registry.RelayParts.CRYSTAL.get()));
            for (int i : new int[]{0, 0, 2, 2, 2, 2}) CanopyStory.nudge(h.getLevel(), d, p, i);
        }
    }

    private static void refuse(GameTestHelper h, ServerPlayer p, boolean power) {
        route(h, p, power);
        CanopyStory.console(h.getLevel(), data(h), p);
        h.assertTrue(CanopyStory.answer(p, false), "the refusal is taken");
    }

    /** The power way, the refusal, a splice pulled by hand, and the carrier down: a real person answers. Nobody who comes late misses anything. */
    /** A breaker only tripped is closed again by the staff; one whose link is out stays open. */
    @GameTest(template = PLATFORM, batch = "canopy_reclose", timeoutTicks = 600)
    public static void staffCloseABreakerWhoseLinkIsIn(GameTestHelper h) {
        BlockPos o = station(h, false);
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        CanopyStory.breaker(h.getLevel(), d, p, 0);
        CanopyStory.breaker(h.getLevel(), d, p, 1);
        CanopyStory.breaker(h.getLevel(), d, p, 1);
        h.assertTrue((d.bits() >> CanopyStation.BREAKER_BIT & 7) == 3 && (d.bits() & CanopyStation.SECTORS) == 4, "two sectors are out");
        h.runAfterDelay(CanopyStory.RECLOSE_TICKS + 20, () -> {
            h.assertTrue((d.bits() >> CanopyStation.BREAKER_BIT & 7) == 2 && (d.bits() & CanopyStation.SECTORS) == 5, "only the one with its link out stays open");
            CanopyStory.breaker(h.getLevel(), d, p, 0);
            h.assertTrue((d.bits() >> CanopyStation.BREAKER_BIT & 7) == 3, "and the other can be tripped again");
            done(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "canopy_power", timeoutTicks = 1000)
    public static void powerRouteRefusalAndTheHold(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        ServerPlayer mid = visitor(h, o, 1000, 25, 0, true), late = visitor(h, o, 1000, 25, 4, true);
        var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
        CanopyStory.console(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.OFFER) == 0, "the console is locked while the carrier is sound");
        h.assertTrue(!CanopyStory.answer(p, true), "and there is nothing to answer yet");
        h.assertTrue(CanopyStory.carrierUp(p), "the carrier is up");
        for (int i = 0; i < 3; i++) CanopyStory.breaker(level, d, p, i);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == 0 && Canopy.has(level, CanopyStation.HUB_POWER), "three breakers only tripped are not a route");
        for (int i = 0; i < 2; i++) CanopyStory.breaker(level, d, p, i);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == 0, "nor are two links");
        CanopyStory.breaker(level, d, p, 2);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == CanopyStory.POWER, "three breakers: the power way");
        h.assertTrue(has(p, "canopy_route") && has(p, "canopy_route_power") && !has(p, "canopy_route_timing"), "the power way is awarded, and only that");
        h.assertTrue(!Canopy.has(level, CanopyStation.HUB_POWER), "the station is dark");
        h.assertTrue((Canopy.Data.get(level.getServer()).bits() & CanopyStation.PYLONS) == CanopyStation.PYLONS, "the pylons have their own supply");
        route(h, p, false);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == CanopyStory.POWER && !has(p, "canopy_route_timing"), "choosing one way closes the other");
        // Somebody who boards after the route was found.
        mid.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 2.5, 0F, 0F);
        h.runAfterDelay(10, () -> {
            h.assertTrue(has(mid, "canopy_aboard") && has(mid, "canopy_route") && has(mid, "canopy_route_power"), "a late arrival is given the route the world found");
            h.assertTrue(!has(mid, "canopy_offer") && !has(mid, "carrier_cut"), "and nothing that has not happened yet");
            CanopyStory.console(level, d, p);
            h.assertTrue(!has(p, "canopy_offer") && !has(mid, "canopy_offer") && d.story().getInt(CanopyStory.OFFER) == CanopyStory.OFFERED, "the offer is made, and nobody has answered it yet");
            p.teleportTo(level, o.getX() + 0.5, o.getY() + 9, o.getZ() - 4.5, 0F, 0F);
            h.assertTrue(!CanopyStory.answer(p, false) && d.story().getInt(CanopyStory.OFFER) == CanopyStory.OFFERED, "it is not answered from another floor");
            p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 3.5, 0F, 0F);
            h.assertTrue(CanopyStory.answer(p, false), "the refusal is taken");
            h.assertTrue(has(p, "canopy_offer_refuse") && !has(p, "canopy_offer_accept"), "the refusal is awarded, and only that");
            h.assertTrue(CanopyHold.active(d), "the hold begins");
            h.assertTrue((d.bits() >> (CanopyStation.SPLICE_BIT + 1) & 1) == 0 && Long.bitCount(d.bits() & CanopyStation.SPLICED) == 2, "with the west splice already loose");
            h.assertTrue(!CanopyStory.answer(p, true), "the answer cannot be changed");
            var saved = Canopy.roundTrip(d, level.registryAccess());
            h.assertTrue(saved.story().equals(d.story()) && saved.bits() == d.bits(), "a save in the middle of a hold keeps all of it");
            // (The staff are sent home for this: taking somebody by the arm is theirs to do, and it stops a pull.)
            for (var f : level.getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, new net.minecraft.world.phys.AABB(o).inflate(40), Canopy::isStaff)) f.discard();
            p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() + 9.5, 0F, 0F);
            CanopyHold.pull(level, d, p, 0);
        });
        h.runAfterDelay(30, () -> h.assertTrue((d.bits() >> CanopyStation.SPLICE_BIT & 1) != 0, "a splice takes a short hold to pull"));
        h.runAfterDelay(70, () -> {
            h.assertTrue((d.bits() >> CanopyStation.SPLICE_BIT & 1) == 0, "the splice is out");
            Canopy.refresh(level);
            h.assertTrue(at(h, o, 0, 26, 11) == CanopyStation.SPLICE_OUT, "and looks it");
            h.assertTrue(at(h, o, 0, 31, 11) == CanopyStation.UNLIT, "and so does the lamp over it");
            h.assertTrue(d.story().getInt("Prog") > 0, "the carrier bleeds while a splice is out");
            h.assertTrue(!state.has("carrier_cut"), "not cut yet");
            p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 3.5, 0F, 0F);
            d.story().putInt("Prog", CanopyHold.TOTAL - 1);
        });
        h.runAfterDelay(90, () -> {
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE, "the carrier is down");
            h.assertTrue(state.has("carrier_cut") && has(p, "carrier_cut") && has(mid, "carrier_cut"), "carrier_cut, for the world and everyone aboard");
            h.assertTrue(has(mid, "canopy_offer_refuse"), "the one who came late has the answer the world gave");
            h.assertTrue(has(p, "mission_link"), "the link is theirs");
            h.assertTrue(!has(p, "marian_contact"), "but first, four seconds of nothing");
            h.assertTrue(Canopy.skyMode(level.getServer()) == 2, "the ring is dark but for one amber sector");
            h.assertTrue((d.bits() & CanopyStation.CONTACT) != 0 && at(h, o, 0, 31, -6) == CanopyStation.AMBER_LIGHT, "one amber lamp over the console");
            h.assertTrue(!CanopyStory.carrierUp(p), "the carrier is no longer up");
            // Somebody who boards after it is all over.
            late.teleportTo(level, o.getX() + 0.5, o.getY() + 9, o.getZ() + 2.5, 0F, 0F);
        });
        h.runAfterDelay(110, () -> {
            for (String e : new String[]{"canopy_aboard", "canopy_route", "canopy_route_power", "canopy_offer", "canopy_offer_refuse", "carrier_cut"})
                h.assertTrue(has(late, e), "somebody who boards afterwards is given " + e);
            h.assertTrue(!has(late, "canopy_route_timing") && !has(late, "canopy_offer_accept"), "and only the branches the world took");
        });
        h.runAfterDelay(700, () -> {
            h.assertTrue(has(p, "marian_contact") && has(mid, "marian_contact"), "a real person answers, on the station");
            h.assertTrue(!has(mid, "relay_online"), "their own relay is still theirs to raise");
            Thoughts.drop(p, "");                                                   // a mock player hears nothing: the lines are taken as said
        });
        h.runAfterDelay(860, () -> {
            h.assertTrue(com.tmac2k.allclear.story.OwnVoice.report(p, "hold"), "and the first report can be given where it was offered, at the console");
            done(h, p, mid, late);
        });
    }

    /** The timing way and the offer taken: the price, two minutes of STEWARD's company, then contact, and the ring stays lit. */
    @GameTest(template = PLATFORM, batch = "canopy_timing", timeoutTicks = 400)
    public static void timingRouteAndTheOfferTaken(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o), away = atConsole(h, o);
        CanopyStory.nudge(level, d, p, 0);
        h.assertTrue(CanopyStation.phase(d.bits(), 0) == 0, "a clock does not move without a tuning crystal");
        route(h, p, false);
        h.assertTrue(d.story().getInt(CanopyStory.ROUTE) == CanopyStory.TIMING, "the clocks a third of a turn apart: the timing way");
        h.assertTrue(has(p, "canopy_route") && has(p, "canopy_route_timing") && !has(p, "canopy_route_power"), "the timing way is awarded, and only that");
        h.assertTrue(Canopy.has(level, CanopyStation.HUB_POWER), "the station keeps working");
        CanopyStory.breaker(level, d, p, 0);
        h.assertTrue((d.bits() >> CanopyStation.BREAKER_BIT & 7) == 0, "the breakers are sealed after the clocks");
        p.teleportTo(level, o.getX() + 9.5, o.getY() + 17, o.getZ() + 0.5, 0F, 0F);
        for (int i = 0; i < 3; i++) CanopyStory.toggle(level, d, p, i);
        p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 3.5, 0F, 0F);
        CanopyStory.send(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.OFFER) == CanopyStory.OFFERED, "the first use of either control is the offer");
        CanopyStory.send(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.OFFER) == CanopyStory.OFFERED, "and it is not answered in the same breath");
        h.assertTrue(CanopyStory.answer(p, true), "the offer is taken");
        h.assertTrue(has(p, "canopy_offer_accept") && !has(p, "canopy_offer_refuse"), "the acceptance is awarded, and only that");
        h.assertTrue(!CanopyHold.active(d) && d.story().getInt(CanopyStory.WAIT) == CanopyStory.WAIT_TICKS, "no hold: a wait of two minutes");
        h.assertTrue(com.tmac2k.allclear.story.StoryEvents.data(p).getInt(CanopyStory.SPOOLS_TAG) == 1 << 5, "the price: the copies go back, all but their own letter");
        h.assertTrue((d.bits() & CanopyStation.TAKEN) == 1L << (CanopyStation.SPOOL_BIT + 5), "and the stands show it");
        h.assertTrue(CanopyStory.carrierUp(p), "the carrier is still up while STEWARD talks");
        var saved = Canopy.roundTrip(d, level.registryAccess());
        h.assertTrue(saved.story().equals(d.story()) && saved.bits() == d.bits(), "a save during the wait keeps all of it");
        // One of them walks away before it is sent.
        away.teleportTo(level, o.getX() + 2000.5, o.getY() + 25, o.getZ() + 0.5, 0F, 0F);
        d.story().putInt(CanopyStory.WAIT, 20);
        h.runAfterDelay(40, () -> {
            var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE, "the message is sent");
            h.assertTrue(state.has("carrier_cut") && has(p, "carrier_cut") && has(p, "mission_link"), "and the chapter moves on for them too");
            h.assertTrue(has(away, "carrier_cut") && has(away, "canopy_offer_accept"), "and for the one who walked away");
            h.assertTrue(Canopy.skyMode(level.getServer()) == 3, "the ring stays lit, with one amber sector");
            done(h, p, away);
        });
    }

    /** A failed try: the relay recharges, half the ground is kept, and the console starts it again. Nothing is left behind. */
    @GameTest(template = PLATFORM, batch = "canopy_fail", timeoutTicks = 400)
    public static void holdFailsSoftAndRestarts(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        refuse(h, p, true);
        d.setBits(d.bits() & ~CanopyStation.SPLICED);
        d.story().putInt("Prog", 6000);
        CanopyHold.arrive(level, d, 0, 1, 1);
        h.assertTrue(CanopyHold.squad(level, d).size() == 2, "a lift's worth step out");
        CanopyHold.fail(level, d, "canopy_fail_left");
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.RECHARGING, "the relay recharges");
        h.assertTrue(d.story().getInt("Prog") == 3000, "half the ground is kept");
        h.assertTrue((d.bits() & CanopyStation.SPLICED) == CanopyStation.SPLICED, "the splices are back in");
        h.assertTrue(CanopyHold.squad(level, d).stream().allMatch(f -> f.isNoAi()), "the squad stop where they stand");
        h.assertTrue(!com.tmac2k.allclear.world.AllClearState.get(level.getServer()).has("carrier_cut"), "nothing is cut");
        var saved = Canopy.roundTrip(d, level.registryAccess());
        h.assertTrue(saved.story().equals(d.story()) && saved.bits() == d.bits(), "a save while it recharges keeps all of it");
        CanopyStory.console(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.RECHARGING, "not while it recharges");
        d.story().putLong("Recharge", level.getGameTime());
        CanopyStory.console(level, d, p);
        h.assertTrue(CanopyHold.active(d) && d.story().getInt("Prog") == 3000, "the console starts it again, from where it was");
        h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "and nobody of the last try is still about");
        // A restart in the middle: nothing but the saved story is needed to carry on.
        CanopyStory.resetForTests();
        h.runAfterDelay(20, () -> {
            h.assertTrue(CanopyHold.active(d), "the hold carries on after its transient state is lost");
            // A hold that ends without anybody standing its people down (a crash, a dev command): the sweep takes them.
            CanopyHold.arrive(level, d, 1, 1, 1);
            d.story().putInt(CanopyStory.HOLD, CanopyHold.IDLE);
        });
        h.runAfterDelay(240, () -> {
            h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "no squad outlives its hold");
            done(h, p);
        });
    }

    /** Nobody in the hold dies of it: back to the lockers with everything, and it costs a minute, once. Anyone else's death is their own. */
    @GameTest(template = PLATFORM, batch = "canopy_death", timeoutTicks = 200)
    public static void dyingReturnsToTheLockers(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        ServerPlayer passing = visitor(h, o, 190, 25, 0, true), flying = visitor(h, o, 60, -30, 0, true), creative = visitor(h, o, 60, -30, 4, true);
        refuse(h, p, true);
        d.story().putInt("Prog", 12000);
        p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
        p.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
        h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "they are not dead, and whole");
        BlockPos refuge = o.offset(CanopyStation.REFUGE);
        h.assertTrue(p.blockPosition().distSqr(refuge) <= 2, "they are at the refuge lockers");
        h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3, "with everything they had");
        h.assertTrue(d.story().getInt("Prog") == 12000 - CanopyHold.MINUTE, "and it cost a minute");
        p.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
        h.assertTrue(p.isAlive() && d.story().getInt("Prog") == 12000 - CanopyHold.MINUTE, "a second fall inside the minute costs nothing more");
        CanopyStory.resetForTests();
        CanopyHold.back(level, d, p, CanopyHold.MINUTE);
        h.assertTrue(d.story().getInt("Prog") == CanopyHold.TOTAL / 3, "and a fall never gives back a third already won: " + d.story().getInt("Prog"));
        d.story().putInt("Phase", 1);
        h.assertTrue(CanopyHold.compose(level, d, 0)[1] == 2, "two sentries in the dark");
        d.story().putInt("Falls", 3);
        h.assertTrue(CanopyHold.compose(level, d, 0)[1] == 1, "one fewer after three falls");
        h.assertTrue(CanopyHold.active(d), "the hold goes on");
        passing.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
        h.assertTrue(!passing.isAlive(), "somebody passing by, who is not in it, dies like anyone");
        ServerPlayer faller = atConsole(h, o);
        // Below the ring: a rider and a creative flier are left alone; somebody of the hold who is falling is caught.
        var seat = EntityType.ARMOR_STAND.create(level);
        seat.setPos(flying.getX(), flying.getY(), flying.getZ());
        seat.setNoGravity(true);
        level.addFreshEntity(seat);
        flying.startRiding(seat, true);
        creative.setGameMode(GameType.CREATIVE);
        for (ServerPlayer q : new ServerPlayer[]{flying, creative, faller}) com.tmac2k.allclear.story.StoryEvents.data(q).putInt(CanopyHold.IN_HOLD_TAG, d.story().getInt("Serial"));
        h.runAfterDelay(10, () -> {
            faller.teleportTo(level, o.getX() + 60.5, o.getY() - 30, o.getZ() - 3.5, 0F, 0F);
            faller.fallDistance = 12F;
        });
        h.runAfterDelay(30, () -> {
            h.assertTrue(flying.getY() < o.getY() - 20 && creative.getY() < o.getY() - 20, "nobody is pulled out of an aircraft, or out of creative flight");
            h.assertTrue(faller.blockPosition().distSqr(refuge) <= 2, "somebody of the hold who falls is caught");
            seat.discard();
            p.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            h.assertTrue(!p.isAlive(), "and /kill is /kill");
            done(h, p, passing, flying, creative, faller);
        });
    }

    /** The last third on the timing way: the outer doors open only on sealed visors, with somebody there, and the wheels work them. */
    @GameTest(template = PLATFORM, batch = "canopy_breach", timeoutTicks = 700)
    public static void outerDoorsOpenOnlyOnTheSealed(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        refuse(h, p, false);
        var pushed = new com.tmac2k.allclear.entity.FacsimileEntity[1];
        long doors = 3L << CanopyStation.OUTER_BIT;
        // Nobody in the hub: it does not open the doors on an empty room.
        p.teleportTo(level, o.getX() + 100.5, o.getY() + 1, o.getZ() + 0.5, 0F, 0F);
        d.story().putInt("Prog", CanopyHold.TOTAL * 2 / 3 + 1);
        h.runAfterDelay(20, () -> {
            h.assertTrue(d.story().getInt("Breach") == 0, "nothing is said to an empty room");
            p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 3.5, 0F, 0F);
        });
        h.runAfterDelay(40, () -> {
            int breach = d.story().getInt("Breach");
            h.assertTrue(breach == 1 || breach == 2, "it says what it will do first");
            h.assertTrue((d.bits() & doors) == 0, "and the doors are still shut");
        });
        h.runAfterDelay(230, () -> {
            h.assertTrue((d.bits() & doors) == doors, "the outer doors are open");
            h.assertTrue(!Canopy.inAir(p), "and the core has no air in it");
            // One of STEWARD's own goes out of a door: it is gone, not left drifting.
            for (var f : CanopyHold.squad(level, d)) f.discard();
            CanopyHold.arrive(level, d, 0, 1, 0);
            pushed[0] = CanopyHold.squad(level, d).stream().filter(f -> f.isAlive()).findFirst().orElseThrow();
            pushed[0].teleportTo(o.getX() + 40.5, o.getY() + 26, o.getZ() + 0.5);
        });
        h.runAfterDelay(280, () -> {
            h.assertTrue(!pushed[0].isAlive(), "what goes out of a door is gone inside two seconds");
            // The wheels toggle: three seconds beside one shuts its door.
            p.teleportTo(level, o.getX() + 19.5, o.getY() + 25, o.getZ() + 3.5, 0F, 0F);
            CanopyStory.use(level, d, p, 48);
            h.assertTrue((d.bits() & doors) == doors, "a wheel takes three seconds");
        });
        h.runAfterDelay(360, () -> {
            h.assertTrue((d.bits() >> CanopyStation.OUTER_BIT & 1) == 0 && (d.bits() >> (CanopyStation.OUTER_BIT + 1) & 1) != 0, "the east door is sealed by hand, the west still open");
            // Somebody walks in without a sealed visor: STEWARD shuts the other itself.
            ServerPlayer unsealed = visitor(h, o, 0, 25, 3, false);
            h.runAfterDelay(20, () -> {
                h.assertTrue((d.bits() & doors) == 0, "nobody unsealed is left in an open core");
                h.assertTrue(d.story().getInt("Breach") == 4, "and it is over");
                h.getLevel().getServer().getPlayerList().remove(unsealed);
                // Again, with somebody whose visor is not sealed: it will not.
                CanopyHold.fail(level, d, "canopy_fail_left");
                d.story().putLong("Recharge", level.getGameTime());
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 3.5, 0F, 0F);
                CanopyStory.console(level, d, p);
                d.story().putInt("Prog", CanopyHold.TOTAL * 2 / 3 + 1);
            });
        });
        h.runAfterDelay(420, () -> h.assertTrue(d.story().getInt("Breach") == 4, "an unsealed visor: it says it will not"));
        h.runAfterDelay(650, () -> {
            h.assertTrue((d.bits() & doors) == 0, "and it does not");
            done(h, p);
        });
    }

    /** Linemen walk from the stairs to the splices that are out, each to its own, and put them back. Nothing a player left shields a splice. */
    @GameTest(template = PLATFORM, batch = "canopy_lineman", timeoutTicks = 800)
    public static void linemenPutSplicesBack(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        int power = CanopyStory.POWER, timing = CanopyStory.TIMING;
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(0, 0, 1, power, 0), new int[]{1, 0}), "first third, alone: one Lineman");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(0, 1, 1, power, 0), new int[]{2, 0}), "then two");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(1, 0, 1, power, 0), new int[]{2, 2}), "second third in the dark: two sentries with them");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(1, 0, 1, timing, 0), new int[]{2, 0}), "none yet on the timing way");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 1, 1, timing, 0), new int[]{2, 1}), "last third alone on the timing way: a sentry");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 1, 3, timing, 0), new int[]{4, 3}), "more of each in company");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 1, 1, power, 0), new int[]{2, 2}), "never more than two sentries alone");
        h.assertTrue(java.util.Arrays.equals(CanopyHold.waveOf(2, 1, 1, power, 2), new int[]{2, 1}), "one sentry fewer after a second failed try");
        h.assertTrue(CanopyHold.cost(1) == CanopyHold.MINUTE && CanopyHold.cost(3) == CanopyHold.MINUTE / 3 && CanopyHold.cost(8) == CanopyHold.MINUTE / 3, "a fall costs less each in company");
        ServerPlayer p = atConsole(h, o);
        route(h, p, true);
        CanopyStory.console(level, d, p);
        BlockPos stone = o.offset(1, 26, 11);
        level.setBlock(stone, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(CanopyStory.answer(p, false), "the refusal is taken");
        h.assertTrue(level.getBlockState(stone).isAir(), "what somebody left round a splice is cleared before the hold");
        h.assertTrue(at(h, o, 0, 26, 11) == CanopyStation.SPLICE_IN || at(h, o, 0, 26, 11) == CanopyStation.SPLICE_OUT, "the splice itself is not");
        d.setBits(d.bits() & ~CanopyStation.SPLICED);
        CanopyHold.arrive(level, d, 0, 2, 0);
        CanopyHold.arrive(level, d, 1, 1, 0);
        var squad = CanopyHold.squad(level, d);
        h.assertTrue(squad.size() == 3 && squad.stream().allMatch(f -> f.getKind() == com.tmac2k.allclear.entity.FacsimileEntity.SquadKind.LINEMAN), "three Linemen step out of the two stairs");
        java.util.Set<Integer> sent = new java.util.HashSet<>();
        for (var f : squad) sent.add(CanopyHold.assigned(d, f));
        h.assertTrue(sent.size() == 3 && !sent.contains(-1), "each is sent to a different splice: " + sent);
        h.runAfterDelay(700, () -> {
            h.assertTrue(Long.bitCount(d.bits() & CanopyStation.SPLICED) >= 2, "left alone, they walk to the splices and put them back: " + Long.bitCount(d.bits() & CanopyStation.SPLICED) + " of 3 in");
            done(h, p);
        });
    }

    /** On the timing way one gap is always shut: from either stair a Lineman still finds the way round to the far half. */
    @GameTest(template = PLATFORM, batch = "canopy_bulkhead", timeoutTicks = 1400)
    public static void linemenGoRoundAShutBulkhead(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        refuse(h, p, false);
        // The far gap for each: the north-east stair to the east splice with the east gap shut, and back again.
        d.story().putInt("Elapsed", 800);
        d.story().putInt("NextWave", 1000000);
        d.setBits(d.bits() & ~CanopyStation.SPLICED | 1L << (CanopyStation.SPLICE_BIT) | 1L << (CanopyStation.SPLICE_BIT + 1));
        CanopyHold.arrive(level, d, 0, 1, 0);
        var f = CanopyHold.squad(level, d).get(0);
        h.assertTrue(f.getMaxHealth() == CanopyHold.LINEMAN_HEALTH, "a Lineman of the hold has the health it was given: " + f.getMaxHealth());
        h.assertTrue(CanopyHold.assigned(d, f) == 2, "it is sent to the one splice that is out");
        h.assertTrue(f.getPersistentData().contains(com.tmac2k.allclear.entity.ai.facsimile.LinemanGoal.VIA_TAG), "by way of a gap");
        // A boat in its way is nobody's seat.
        var boat = EntityType.BOAT.create(level);
        boat.setPos(f.getX() - 1, f.getY(), f.getZ());
        level.addFreshEntity(boat);
        h.assertTrue(!f.startRiding(boat), "it does not sit in a boat");
        h.runAfterDelay(40, () -> h.assertTrue(!boat.isAlive(), "and the boat does not stay in the core"));
        h.succeedWhen(() -> {
            h.assertTrue((d.bits() >> (CanopyStation.SPLICE_BIT + 2) & 1) != 0, "the east splice is still out; the Lineman is at " + f.blockPosition().subtract(o).toShortString()
                    + " by " + (f.getPersistentData().contains(com.tmac2k.allclear.entity.ai.facsimile.LinemanGoal.VIA_TAG) ? "a gap" : "no gap") + ", elapsed " + d.story().getInt("Elapsed"));
            done(h, p);
        });
    }

    /** What is built round a splice before the hold is cleared for it, the room itself is not, and neither kind of figure keeps the other out. */
    @GameTest(template = PLATFORM, batch = "canopy_clear", timeoutTicks = 200)
    public static void coreIsClearedAndNoKindCrowdsOutTheOther(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        route(h, p, true);
        CanopyStory.console(level, d, p);
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> before = new java.util.HashMap<>();
        for (BlockPos at : BlockPos.betweenClosed(o.offset(-22, 25, -22), o.offset(22, 30, 22))) if (!level.getBlockState(at).isAir()) before.put(at.immutable(), level.getBlockState(at));
        BlockPos wall = o.offset(4, 25, 13);
        h.assertTrue(level.getBlockState(wall).isAir(), "the test's wall stands on open floor");
        level.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(CanopyStory.answer(p, false), "the refusal is taken");
        h.assertTrue(level.getBlockState(wall).isAir(), "a wall four blocks off is cleared too");
        for (var e : before.entrySet()) h.assertTrue(!level.getBlockState(e.getKey()).isAir(), "but nothing of the room: " + e.getValue() + " at " + e.getKey().subtract(o).toShortString());
        d.story().putInt("Phase", 2);
        for (int k = 0; k < 4; k++) CanopyHold.arrive(level, d, 0, 2, 0);
        int[] of = CanopyHold.compose(level, d, 5);
        h.assertTrue(of[0] == 0 && of[1] == 2, "eight Linemen standing: no more of them, and the sentries still come: " + of[0] + ", " + of[1]);
        done(h, p);
    }

    /** Quitting in the dark seconds: where there is power, the lights still come back. */
    @GameTest(template = PLATFORM, batch = "canopy_blackout", timeoutTicks = 300)
    public static void lightsComeBackAfterAStopInTheDark(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        refuse(h, p, false);
        CanopyHold.finish(level, d, false);
        h.assertTrue((d.bits() & CanopyStation.BLACKOUT) != 0 && (d.bits() & CanopyStation.HUB_POWER) == 0, "dark at contact");
        h.assertTrue(CanopyStation.state(CanopyStation.SPLICE_BIT, d.bits() | CanopyStation.SPLICED) == CanopyStation.SPLICE_OUT, "the splice lamps too");
        com.tmac2k.allclear.story.Scenes.clearForTests();                                 // what a restart does to a scene
        d.story().putLong("BarUntil", level.getGameTime() - 500);
        h.runAfterDelay(120, () -> {
            h.assertTrue((d.bits() & CanopyStation.BLACKOUT) == 0 && (d.bits() & CanopyStation.HUB_POWER) != 0, "the lights are back");
            done(h, p);
        });
    }

    /** Mars before the ring: the carrier comes down with the last one to get there, and not while a friend has it all ahead of them. */
    @GameTest(template = PLATFORM, batch = "canopy_mars", timeoutTicks = 100)
    public static void marsBeforeTheRing(GameTestHelper h) {
        placed(h);
        var state = com.tmac2k.allclear.world.AllClearState.get(h.getLevel().getServer());
        var d = data(h);
        ServerPlayer a = h.makeMockServerPlayerInLevel(), b = h.makeMockServerPlayerInLevel();
        CanopyStory.onLogin(a);
        com.tmac2k.allclear.story.Story.award(a, "marian_contact");
        CanopyStory.reachedMars(a);
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.IDLE && CanopyStory.carrierUp(b), "a friend still has the ring to do");
        // Whoever another test has left online is there too.
        for (ServerPlayer q : h.getLevel().getServer().getPlayerList().getPlayers()) com.tmac2k.allclear.story.Story.award(q, "marian_contact");
        CanopyStory.reachedMars(b);
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE && state.has("carrier_cut"), "with everybody there, the carrier is down");
        done(h, a, b);
    }

    /** The case held out: a crew member hears their own letter, or that it was left. */
    @GameTest(template = PLATFORM, batch = "canopy_letters", timeoutTicks = 100)
    public static void lettersReachTheCrew(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        var crew = com.tmac2k.allclear.registry.ModEntities.CREW.get().create(h.getLevel());
        crew.setVariant(1);
        var held = com.tmac2k.allclear.registry.CanopyItems.caseOf(1, "", false);
        h.assertTrue(com.tmac2k.allclear.story.CrewTalk.letter(p, crew, held) && com.tmac2k.allclear.story.Thoughts.queuedIds(p).contains("crew_adeyemi_letter"), "Adeyemi hears hers");
        crew.setVariant(2);
        h.assertTrue(com.tmac2k.allclear.story.CrewTalk.letter(p, crew, held) && com.tmac2k.allclear.story.Thoughts.queuedIds(p).contains("crew_voss_unread"), "Voss hears his was left");
        done(h, p);
    }

    /** Old saves: somebody with Marian already on the line holds every event. The station moves on with them only if nobody is playing it. */
    @GameTest(template = PLATFORM, batch = "canopy_old", timeoutTicks = 100)
    public static void oldSavesArePastIt(GameTestHelper h) {
        placed(h);
        ServerLevel level = h.getLevel();
        var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
        var d = data(h);
        ServerPlayer fresh = h.makeMockServerPlayerInLevel(), old = h.makeMockServerPlayerInLevel();
        CanopyStory.onLogin(fresh);
        h.assertTrue(CanopyStory.carrierUp(fresh), "a new player's relay is spoken over");
        // A world where the chapter is being played: an old save changes nothing in it.
        d.story().putInt(CanopyStory.ROUTE, CanopyStory.POWER);
        d.story().putInt(CanopyStory.OFFER, CanopyStory.ACCEPTED);
        d.story().putInt(CanopyStory.WAIT, 1000);
        com.tmac2k.allclear.story.Story.award(old, "marian_contact");
        CanopyStory.onLogin(old);
        for (String e : CanopyStory.EVENTS) {
            h.assertTrue(has(old, e), "an old save is given " + e);
            h.assertTrue(!has(fresh, e), "a new player is not given " + e);
        }
        h.assertTrue(!CanopyStory.carrierUp(old), "their relay is never spoken over");
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.IDLE && d.story().getInt(CanopyStory.WAIT) >= 990 && !state.has("carrier_cut"), "the wait somebody else is in is left alone");
        h.assertTrue(CanopyStory.carrierUp(fresh), "and the carrier is still up for everyone else");
        // The same, in the middle of a hold.
        ServerPlayer older = h.makeMockServerPlayerInLevel();
        d.story().putInt(CanopyStory.OFFER, CanopyStory.REFUSED);
        d.story().putInt(CanopyStory.WAIT, 0);
        d.story().putInt(CanopyStory.HOLD, CanopyHold.ACTIVE);
        com.tmac2k.allclear.story.Story.award(older, "marian_contact");
        CanopyStory.onLogin(older);
        h.assertTrue(has(older, "carrier_cut") && CanopyHold.active(d) && !state.has("carrier_cut"), "a hold is never ended by somebody logging in");
        // A world nobody has started, before the station even has its place: it is past the chapter, and stays so when placed.
        // Their save is loaded before they log in, so the world must not have been judged by the mock's own bare login.
        ServerPlayer oldest = h.makeMockServerPlayerInLevel();
        com.tmac2k.allclear.story.Story.award(oldest, "marian_contact");
        Canopy.forgetForTests(level);
        CanopyStory.onLogin(oldest);
        var fresher = data(h);
        h.assertTrue(fresher.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE && state.has("carrier_cut") && state.has("horizon_known"), "an untouched world moves on with its old save");
        Canopy.settle(level, placedSite());
        h.assertTrue(fresher.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE && Canopy.skyMode(level.getServer()) == 2, "and finding the station its place does not undo that");
        h.assertTrue(!CanopyStory.carrierUp(fresh), "so nobody's relay is spoken over there");
        // And a world whose STEWARD is already gone: the ring is found dark.
        Canopy.forgetForTests(level);
        boolean destroyed = state.isStewardDestroyed();
        state.setStewardDestroyed(true);
        Canopy.settle(level, placedSite());
        h.assertTrue(Canopy.skyMode(level.getServer()) == 4, "STEWARD gone before the station was placed: a dark ring");
        state.setStewardDestroyed(destroyed);
        placed(h);
        done(h, fresh, old, older, oldest);
    }

    private static BlockPos placedSite() {
        return site;
    }

    /** The relay on the ground: spoken over while the carrier is up, a real person once it is cut; and always worth its own event. */
    @GameTest(template = PLATFORM, batch = "canopy_relay", timeoutTicks = 100)
    public static void relayIsSpokenOverUntilTheCarrierIsCut(GameTestHelper h) {
        placed(h);
        ServerLevel level = h.getLevel();
        var d = data(h);
        var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
        ServerPlayer p = h.makeMockServerPlayerInLevel(), aboard = h.makeMockServerPlayerInLevel();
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
        // Somebody who first heard her aboard the station, and never raised a relay of their own.
        com.tmac2k.allclear.story.Story.award(aboard, "canopy_aboard");
        com.tmac2k.allclear.story.Story.award(aboard, "marian_contact");
        h.assertTrue(!has(aboard, "relay_online"), "they have not raised a relay");
        com.tmac2k.allclear.story.OwnVoice.use(aboard, level, relay);
        h.assertTrue(has(aboard, "relay_online"), "the first one they do raise still counts");
        state.setChapter(chapter);
        for (int k = 1; k <= com.tmac2k.allclear.story.OwnVoice.ANTENNA; k++) level.removeBlock(relay.above(k), false);
        done(h, p, aboard);
    }

    /** The Archive: eight spools on eight stands, a case that holds three, and three stays three. */
    @GameTest(template = PLATFORM, batch = "canopy_archive", timeoutTicks = 100)
    public static void spoolCaseHoldsThree(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = visitor(h, o, 9, 17, 0, true), other = visitor(h, o, 9, 17, 1, true);
        BlockPos stand = o.offset(CanopyStation.SPOOLS[6]);
        h.assertTrue(level.getBlockState(stand) == CanopyStation.SPOOL, "a spool stands on its stand");
        CanopyStory.use(level, d, p, 112 + 1);
        h.assertTrue(com.tmac2k.allclear.story.StoryEvents.data(p).getInt(CanopyStory.SPOOLS_TAG) == 0, "using a spool reads it, and takes nothing");
        h.assertTrue(CanopyStory.toggle(level, d, p, 0) && CanopyStory.toggle(level, d, p, 6), "two spools go in");
        h.assertTrue(level.getBlockState(stand).isAir(), "and their stands are empty");
        h.assertTrue(CanopyStory.fixture(CanopyStation.SPOOLS[6].below()) == 112 + 6, "an empty stand still answers for its spool");
        h.assertTrue(CanopyStory.toggle(level, d, other, 6), "the racks copy: somebody else can carry the same letter");
        CanopyStory.toggle(level, d, other, 6);                                    // and puts it back
        h.assertTrue(!has(p, "canopy_archive"), "two is not the choice made");
        h.assertTrue(CanopyStory.toggle(level, d, p, 7), "a third goes in");
        h.assertTrue(has(p, "canopy_archive"), "three: the choice is made");
        h.assertTrue(!CanopyStory.toggle(level, d, p, 3), "a fourth does not");
        ItemStack held = ItemStack.EMPTY;
        for (int k = 0; k < p.getInventory().getContainerSize(); k++) if (p.getInventory().getItem(k).is(com.tmac2k.allclear.registry.CanopyItems.SPOOL_CASE.get())) held = p.getInventory().getItem(k);
        h.assertTrue(!held.isEmpty() && com.tmac2k.allclear.registry.CanopyItems.mask(held) == (1 | 1 << 6 | 1 << 7), "the case holds those three");
        h.assertTrue(CanopyStory.toggle(level, d, p, 0) && CanopyStory.toggle(level, d, p, 3), "one back on its stand, another off");
        h.assertTrue(com.tmac2k.allclear.registry.CanopyItems.mask(held) == (1 << 3 | 1 << 6 | 1 << 7), "and the case follows");
        h.assertTrue(level.getBlockState(o.offset(CanopyStation.SPOOLS[0])) == CanopyStation.SPOOL, "the one put back is back");
        for (int i = 0; i < com.tmac2k.allclear.registry.CanopyItems.SPOOLS; i++)
            h.assertTrue(com.tmac2k.allclear.registry.CanopyItems.letter(i, "wary").size() == com.tmac2k.allclear.registry.CanopyItems.PAGES[i], "spool " + (i + 1) + " reads");
        p.teleportTo(level, o.getX() + 100.5, o.getY() + 1, o.getZ() + 0.5, 0F, 0F);
        h.assertTrue(!CanopyStory.toggle(level, d, p, 6), "the spools do not leave the Archive");
        // After the carrier is down by hand: three is still three, and for those who were in it the choice is fixed.
        d.story().putInt(CanopyStory.OFFER, CanopyStory.REFUSED);
        d.story().putInt(CanopyStory.HOLD, CanopyHold.DONE);
        h.assertTrue(CanopyStory.toggle(level, d, other, 1) && CanopyStory.toggle(level, d, other, 2) && CanopyStory.toggle(level, d, other, 4), "somebody else takes three");
        h.assertTrue(!CanopyStory.toggle(level, d, other, 5), "and not a fourth, even now");
        com.tmac2k.allclear.story.StoryEvents.data(other).putBoolean(CanopyStory.SEALED_TAG, true);
        h.assertTrue(!CanopyStory.toggle(level, d, other, 1), "a fixed choice stays fixed");
        done(h, p, other);
    }

    /** STEWARD's counter-move: one pylon relit, to be gone up to and cut; a mast on the ground only for those never aboard. */
    @GameTest(template = PLATFORM, batch = "canopy_relit", timeoutTicks = 200)
    public static void relitPylonIsCutByHand(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = h.makeMockServerPlayerInLevel(), second = h.makeMockServerPlayerInLevel();
        CanopyHold.finish(level, d, false);
        h.assertTrue(CanopyStory.relightForJam(p) == null, "never aboard: the mast is on the ground");
        com.tmac2k.allclear.story.Story.award(p, "canopy_aboard");
        com.tmac2k.allclear.story.Story.award(second, "canopy_aboard");
        BlockPos first = CanopyStory.relightForJam(p);
        h.assertTrue(first != null, "aboard once: a pylon is relit");
        int lit = CanopyStation.relit(d.bits());
        CanopyStory.jamOver(level.getServer());
        h.assertTrue(CanopyStation.relit(d.bits()) < 0 && (d.bits() >> (CanopyStation.PYLON_BIT + lit) & 1) == 0, "a jam that runs out leaves the pylon dark again");
        BlockPos core = CanopyStory.relightForJam(p);
        int pylon = CanopyStation.relit(d.bits());
        h.assertTrue(pylon >= 1 && core.equals(o.offset(CanopyStation.core(pylon))), "and its core is where it says");
        h.assertTrue(core.equals(CanopyStory.relightForJam(second)), "a second player jammed meanwhile is sent to the same pylon");
        h.assertTrue((d.bits() >> (CanopyStation.PYLON_BIT + pylon) & 1) != 0, "the pylon is lit");
        h.assertTrue(level.getBlockState(core) == CanopyStation.JAMMER, "the core is there to break");
        level.removeBlock(core, false);
        CanopyStory.coreCut(level, d, core);
        h.assertTrue(CanopyStation.relit(d.bits()) < 0 && (d.bits() >> (CanopyStation.PYLON_BIT + pylon) & 1) == 0, "cut: the pylon is dark again");
        done(h, p, second);
    }

    /** The tram's lane is clear the whole way; on the timing way a wave comes in by it, and the carrier lever holds the car, once. */
    @GameTest(template = PLATFORM, batch = "canopy_tram", timeoutTicks = 600)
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
        refuse(h, p, false);
        d.story().putInt("Waves", 1);
        d.story().putInt("NextWave", 0);
        h.runAfterDelay(20, () -> {
            h.assertTrue(CanopyTram.waveOnItsWay(), "a car is on its way in");
            h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "and nobody has stepped out yet");
            CanopyStory.console(level, d, p);
            h.assertTrue(CanopyTram.held(), "in a hold the carrier lever is the tram brake");
        });
        h.runAfterDelay(40, () -> {
            CanopyTram.hurry();
            CanopyStory.use(level, d, p, CanopyStory.BRAKE_FIXTURE);
            h.assertTrue(!CanopyTram.held(), "a car is held once, not twice");
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(!CanopyTram.waveOnItsWay(), "the car docks");
            h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "and its people take ten seconds to come up the stair");
        });
        h.runAfterDelay(330, () -> {
            h.assertTrue(!CanopyHold.squad(level, d).isEmpty(), "then they step out on the core's landing");
            // A server stop with a car on its way: nothing of it is carried over, and the hold goes on.
            d.story().putInt("NextWave", 0);
        });
        h.runAfterDelay(350, () -> {
            h.assertTrue(CanopyTram.waveOnItsWay(), "another car sets out");
            CanopyStory.resetForTests();
            h.assertTrue(!CanopyTram.waveOnItsWay(), "a stop leaves no car behind");
        });
        h.runAfterDelay(380, () -> {
            h.assertTrue(CanopyHold.active(d), "and the hold carries on");
            done(h, p);
        });
    }

    /** Left alone, a hold does not sit there: the loose splice is mended, and with all three in the try is over by a minute and a half. */
    @GameTest(template = PLATFORM, batch = "canopy_unattended", timeoutTicks = 2100)
    public static void unattendedHoldFailsSoon(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        refuse(h, p, true);
        h.runAfterDelay(1900, () -> {
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.RECHARGING, "nobody pulling: STEWARD's first Lineman mends the loose splice and the try ends (hold " + d.story().getInt(CanopyStory.HOLD)
                    + ", splices in " + Long.bitCount(d.bits() & CanopyStation.SPLICED) + ")");
            h.assertTrue(d.story().getInt("Fails") == 1, "one failed try");
            done(h, p);
        });
    }

    /** Thin air is open sky: not a mountain top, not a room built on one; and it is forgotten the moment you are out of it. */
    @GameTest(template = PLATFORM, batch = "canopy_ground", timeoutTicks = 100)
    public static void highGroundIsNotThinAir(GameTestHelper h) {
        placed(h);
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(1, 2, 1));
        BlockPos peak = new BlockPos(base.getX(), 240, base.getZ());
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(level, peak.getX() + 0.5, 241, peak.getZ() + 0.5, 0F, 0F);
        h.assertTrue(Canopy.thin(p), "open sky at 241 with the ground far below: thin");
        level.setBlock(peak, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(!Canopy.thin(p), "standing on ground at 241: not thin");
        level.setBlock(peak.above(4), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(!Canopy.thin(p), "under a roof up there: not thin");
        p.teleportTo(level, peak.getX() + 0.5, 244 + Canopy.GROUND_CLEARANCE + 2, peak.getZ() + 0.5, 0F, 0F);
        h.assertTrue(Canopy.thin(p), "well above the highest thing under you: thin");
        h.runAfterDelay(20, () -> {
            h.assertTrue(Canopy.airTold(p) == 1, "and the client is told");
            p.teleportTo(level.getServer().getLevel(net.minecraft.world.level.Level.NETHER), 0.5, 100, 0.5, 0F, 0F);
            h.assertTrue(Canopy.airTold(p) == 0, "leaving the world from thin air clears it at once");
            level.removeBlock(peak, false);
            level.removeBlock(peak.above(4), false);
            done(h, p);
        });
    }
}
