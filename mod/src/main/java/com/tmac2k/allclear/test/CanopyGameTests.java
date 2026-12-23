package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.SurveySuit;
import com.tmac2k.allclear.sky.Canopy;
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

    /** The station at its test site, the hub drawn (or all of it). */
    static BlockPos station(GameTestHelper h, boolean whole) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        if (site == null) site = new BlockPos(at.getX() & ~15, Canopy.baseY(level), (at.getZ() - 6000) & ~15);
        Canopy.place(level, site);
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
        station(h, false);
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
}
