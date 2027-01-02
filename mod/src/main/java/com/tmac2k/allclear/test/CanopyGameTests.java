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
        // A test that failed leaves its visitors standing where they were.
        for (ServerPlayer left : java.util.List.copyOf(level.players())) if (left.blockPosition().closerThan(site, 400)) level.getServer().getPlayerList().remove(left);
        Canopy.place(level, site);
        for (String key : KEYS) com.tmac2k.allclear.world.AllClearState.get(level.getServer()).forgetOnce(key);
        return site;
    }

    /** The station at its test site, the hub drawn (or all of it). */
    static BlockPos station(GameTestHelper h, boolean whole) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        if (site == null) site = new BlockPos(at.getX() & ~15, Canopy.baseY(level), (at.getZ() - 6000) & ~15);
        // A test that failed leaves its visitors standing where they were.
        for (ServerPlayer left : java.util.List.copyOf(level.players())) if (left.blockPosition().closerThan(site, 400)) level.getServer().getPlayerList().remove(left);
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
        for (var f : CanopyHold.squad(h.getLevel(), data(h))) f.discard();
        for (ServerPlayer p : players) h.getLevel().getServer().getPlayerList().remove(p);
        for (String key : KEYS) com.tmac2k.allclear.world.AllClearState.get(h.getLevel().getServer()).forgetOnce(key);
        BlockPos o = Canopy.origin(h.getLevel().getServer());
        if (o != null) force(h.getLevel(), o, false);
        h.succeed();
    }

    /** The suit is upgraded at a smithing table long before the ring: the visor has to come along, and any helmet takes one. */
    @GameTest(template = "platform", batch = "canopy_visor")
    public static void theVisorSurvivesAnUpgrade(GameTestHelper h) {
        var level = h.getLevel();
        java.util.function.Function<String, ItemStack> item = id -> new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id)));
        var in = new net.minecraft.world.item.crafting.SmithingRecipeInput(item.apply("allclear:cradle_upgrade_template"), sealedHelmet(), item.apply("allclear:cradlium_plating"));
        var recipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMITHING, in, level);
        h.assertTrue(recipe.isPresent(), "the survey helmet upgrades");
        ItemStack out = recipe.get().value().assemble(in, level.registryAccess());
        h.assertTrue(out.is(item.apply("allclear:cradlium_helmet").getItem()) && com.tmac2k.allclear.item.DomeglassVisorItem.sealed(out), "and keeps its visor, got " + out);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setItemSlot(EquipmentSlot.HEAD, item.apply("allclear:vigilite_helmet"));
        h.assertTrue(com.tmac2k.allclear.item.DomeglassVisorItem.fitWorn(p) && com.tmac2k.allclear.item.DomeglassVisorItem.sealed(p), "a Vigil helmet takes one");
        level.getServer().getPlayerList().remove(p);
        h.succeed();
    }

    // ---------------------------------------------------------------- the design, walked

    private static boolean lockShut;
    /** Walk it as it is once every machine that can be taken has been. */
    private static boolean stripped;

    private static boolean blocks(ServerLevel level, int x, int y, int z) {
        if (lockShut && x == CanopyStation.LOCK_OUTER_X && Math.abs(z) <= 1 && y >= 9 && y <= 11) return true;
        int zone = CanopyStation.zone(x, y, z);
        BlockState s;
        if (zone >= 0) s = CanopyStation.state(zone, CanopyStation.PRISTINE);
        else {
            if (stripped && CanopyStation.machine(level, x, y, z)) return false;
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

    /** With every machine gone and the airlock shut, the hull still holds: where a walker gets out, or null. */
    static BlockPos wayOutWhenStripped(ServerLevel level) {
        lockShut = stripped = true;
        try {
            for (long cell : walk(level)) {
                BlockPos p = BlockPos.of(cell);
                if (!CanopyStation.inside(p.getX(), p.getY(), p.getZ())) return p;
            }
            return null;
        } finally {
            lockShut = stripped = false;
        }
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

    /** /locate allclear: knows every place by name, gives the ring's own position, and the game's own /locate is still there. */
    @GameTest(template = PLATFORM, batch = "canopy_locate")
    public static void locateKnowsOurPlaces(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(0, 0, 0)).above(300);
        BlockPos was = Canopy.origin(level.getServer());
        Canopy.place(level, o);
        java.util.List<net.minecraft.network.chat.Component> said = new java.util.ArrayList<>();
        var source = new net.minecraft.commands.CommandSource() {
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component c) { said.add(c); }
            @Override public boolean acceptsSuccess() { return true; }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        };
        var commands = level.getServer().getCommands();
        var stack = level.getServer().createCommandSourceStack().withSource(source);
        var lang = net.minecraft.locale.Language.getInstance();
        for (String place : com.tmac2k.allclear.command.LocateCommand.places()) {
            said.clear();
            commands.performPrefixedCommand(stack, "locate allclear " + place);
            h.assertTrue(said.size() == 1, place + " has one answer, got " + said);
            h.assertTrue(lang.has("command.allclear.locate.place." + place), place + " has a name");
            var line = said.get(0).getSiblings().isEmpty() ? said.get(0) : said.get(0).getSiblings().get(0);   // a refusal comes wrapped, in red
            h.assertTrue(line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents, place + " is answered in words, got " + said);
            var key = ((net.minecraft.network.chat.contents.TranslatableContents) line.getContents()).getKey();
            h.assertTrue(key.startsWith("command.allclear.locate."), place + " is answered by our command, got " + said);
            if (place.equals("cradle_01") && com.tmac2k.allclear.cradle.CradleSite.none(level.getServer()))
                h.assertTrue(key.endsWith(".never"), "a world without the lab says so, got " + said);
            if (place.equals("canopy")) {
                h.assertTrue(key.endsWith(".here"), "the ring is found, got " + said);
                h.assertTrue(said.get(0).toString().contains(String.valueOf(o.getX())) && said.get(0).toString().contains(String.valueOf(o.getZ())), "at its own place " + o + ", got " + said);
            }
        }
        for (String to : new String[]{"lab", "horizon", "canopy", "place"})
            h.assertTrue(commands.getDispatcher().findNode(java.util.List.of("allclear", "goto", to)) != null, "/allclear goto has " + to);
        h.assertTrue(commands.getDispatcher().findNode(java.util.List.of("locate", "structure")) != null, "the game's own /locate is still there");
        if (was != null) Canopy.place(level, was);
        else Canopy.forgetForTests(level);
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

    /** The lever, pulled. The staff are sent home so nothing but STEWARD's own people is in the count. */
    private static void refuse(GameTestHelper h, ServerPlayer p) {
        CanopyStory.console(h.getLevel(), data(h), p);
        h.assertTrue(CanopyHold.active(data(h)), "one pull of the lever starts it");
    }

    /** STEWARD's people, beaten as fast as they come. */
    private static void beatThem(GameTestHelper h, Canopy.Data d) {
        for (var f : CanopyHold.squad(h.getLevel(), d)) f.kill();
    }

    /** The breakers, the clocks and the links are only what they look like: none of them does anything, or has to be done first. */
    @GameTest(template = PLATFORM, batch = "canopy_reclose", timeoutTicks = 100)
    public static void onlyTheLeverMatters(GameTestHelper h) {
        BlockPos o = station(h, false);
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        long bits = d.bits();
        for (int i = 0; i < 3; i++) for (int kind : new int[]{32, 64, 96}) CanopyStory.use(h.getLevel(), d, p, kind + i);
        h.assertTrue(d.bits() == bits && !has(p, "canopy_offer") && d.story().getInt(CanopyStory.HOLD) == CanopyHold.IDLE, "links, breakers and clocks change nothing");
        CanopyStory.use(h.getLevel(), d, p, CanopyStory.CONSOLE_FIXTURE);
        h.assertTrue(CanopyHold.active(d), "the lever does, with nothing done before it");
        done(h, p);
    }

    /** One lever, one fight, and a real person answers. Nobody who comes late misses anything. */
    @GameTest(template = PLATFORM, batch = "canopy_power", timeoutTicks = 1300)
    public static void oneLeverOneFight(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        p.setGameMode(GameType.CREATIVE);                                                   // nobody's target: the fight is over when they are gone
        ServerPlayer mid = visitor(h, o, 1000, 25, 0, true), late = visitor(h, o, 1000, 25, 4, true);
        mid.setGameMode(GameType.CREATIVE);
        var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
        h.assertTrue(CanopyStory.carrierUp(p), "the carrier is up");
        h.assertTrue(!CanopyStory.answer(p, true), "there is no offer to take before it is made");
        p.teleportTo(level, o.getX() + 0.5, o.getY() + 9, o.getZ() - 4.5, 0F, 0F);
        h.assertTrue(!CanopyStory.answer(p, false), "it is not done from another floor");
        p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 3.5, 0F, 0F);
        refuse(h, p);
        h.assertTrue(has(p, "canopy_offer") && has(p, "canopy_offer_refuse") && !has(p, "canopy_offer_accept"), "and that is the answer");
        h.assertTrue(CanopyHold.busy(level, d) && !state.has("carrier_cut"), "somebody is sent, and it is not over yet");
        CanopyStory.console(level, d, p);
        h.assertTrue(CanopyHold.active(d) && d.story().getInt("Serial") == 1, "pulling it again changes nothing");
        CanopyStory.send(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.OFFER) == CanopyStory.REFUSED, "nor does the button");
        var saved = Canopy.roundTrip(d, level.registryAccess());
        h.assertTrue(saved.story().equals(d.story()) && saved.bits() == d.bits(), "a save in the middle of it keeps all of it");
        mid.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 2.5, 0F, 0F);
        h.runAfterDelay(110, () -> {
            var squad = CanopyHold.squad(level, d);
            h.assertTrue(squad.size() == 4, "four come for two players, and no more: " + squad.size());
            for (var f : squad) h.assertTrue(f.getKind() == com.tmac2k.allclear.entity.FacsimileEntity.SquadKind.BRAWLER && f.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "each is there to fight, and can be seen through the walls");
            var card = com.tmac2k.allclear.story.Guidance.current(p);
            h.assertTrue(card.id().equals("ring_cut") && card.target() != null, "the card says to fight, with an arrow, got " + card);
            squad.get(0).kill();
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(CanopyHold.active(d) && !state.has("carrier_cut"), "with one down and three standing it is not over");
            beatThem(h, d);
        });
        h.runAfterDelay(260, () -> {
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE, "the last one down ends it: nothing more to pull");
            h.assertTrue(state.has("carrier_cut") && has(p, "carrier_cut") && has(mid, "carrier_cut"), "carrier_cut, for the world and everyone aboard");
            h.assertTrue(has(mid, "canopy_offer_refuse"), "the one who came late has the answer the world gave");
            h.assertTrue(has(p, "mission_link"), "the link is theirs");
            h.assertTrue(!has(p, "marian_contact"), "but first, four seconds of nothing");
            h.assertTrue(Canopy.skyMode(level.getServer()) == 2, "the ring is dark but for one amber sector");
            h.assertTrue((d.bits() & CanopyStation.CONTACT) != 0 && at(h, o, 0, 31, -6) == CanopyStation.AMBER_LIGHT, "one amber lamp over the console");
            h.assertTrue(!CanopyStory.carrierUp(p), "the carrier is no longer up");
            // STEWARD says it is dark: so it is, inside as well as out, and not only for the first few seconds.
            h.assertTrue((d.bits() & CanopyStation.SECTORS) == 1, "one sector of the ring keeps its lights");
            // Somebody who boards after it is all over.
            late.teleportTo(level, o.getX() + 0.5, o.getY() + 9, o.getZ() + 2.5, 0F, 0F);
        });
        h.runAfterDelay(290, () -> {
            for (String e : new String[]{"canopy_aboard", "canopy_route", "canopy_offer", "canopy_offer_refuse", "carrier_cut"})
                h.assertTrue(has(late, e), "somebody who boards afterwards is given " + e);
            h.assertTrue(!has(late, "canopy_offer_accept"), "and only the answer the world gave");
        });
        h.runAfterDelay(900, () -> {
            h.assertTrue(has(p, "marian_contact") && has(mid, "marian_contact"), "a real person answers, on the station");
            h.assertTrue((d.bits() & CanopyStation.HUB_POWER) != 0 && (d.bits() & CanopyStation.BLACKOUT) == 0, "the tram and the airlock have power again");
            int rooms = 0;
            for (BlockPos at : BlockPos.betweenClosed(-21, 0, -21, 21, 40, 21)) {
                int zone = CanopyStation.zone(at.getX(), at.getY(), at.getZ());
                if (zone != 89 && (zone < 73 || zone > 76)) continue;
                rooms++;
                h.assertTrue(at(h, o, at.getX(), at.getY(), at.getZ()) != CanopyStation.PANEL, "a room of the hub is still lit at " + at.toShortString());
            }
            h.assertTrue(rooms > 100, "every floor was looked at: " + rooms);
            h.assertTrue(at(h, o, 20, 13, 0) == CanopyStation.PANEL, "the way out is lit");
            h.assertTrue(!has(mid, "relay_online"), "their own relay is still theirs to raise");
            Thoughts.drop(p, "");                                                   // a mock player hears nothing: the lines are taken as said
        });
        h.runAfterDelay(1060, () -> {
            // However long ago she asked, the lever asks again: there may be no relay of their own to go to.
            com.tmac2k.allclear.story.StoryEvents.data(p).remove("OfferAt");
            h.assertTrue(CanopyStory.reportsHere(p) && !com.tmac2k.allclear.story.OwnVoice.report(p, "hold"), "nothing is open until they ask");
            CanopyStory.use(level, d, p, CanopyStory.CONSOLE_FIXTURE);
            com.tmac2k.allclear.story.StoryEvents.data(p).putLong("OfferAt", level.getGameTime() - 100000);      // and it stays open
            h.assertTrue(com.tmac2k.allclear.story.OwnVoice.report(p, "hold"), "and the first report can be given where it was offered, at the console");
            done(h, p, mid, late);
        });
    }

    /** The button: STEWARD's offer, then its word kept at once. No fight, no waiting, and the ring stays lit. */
    @GameTest(template = PLATFORM, batch = "canopy_timing", timeoutTicks = 400)
    public static void theButtonIsTheOtherWay(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        int carried = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
        CanopyStory.send(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.OFFER) == CanopyStory.OFFERED && !has(p, "canopy_offer"), "the first press is the offer, and nobody has answered it");
        CanopyStory.send(level, d, p);
        h.assertTrue(d.story().getInt(CanopyStory.OFFER) == CanopyStory.OFFERED, "it is not answered in the same breath");
        h.runAfterDelay(60, () -> {
            CanopyStory.send(level, d, p);
            var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE && CanopyHold.squad(level, d).isEmpty(), "the second sends it, there and then, with nobody sent to stop anyone");
            h.assertTrue(has(p, "canopy_offer_accept") && !has(p, "canopy_offer_refuse"), "the acceptance is awarded, and only that");
            h.assertTrue(state.has("carrier_cut") && has(p, "carrier_cut") && has(p, "mission_link"), "and the chapter moves on");
            h.assertTrue(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == carried, "with nothing put in anybody's hands");
            h.assertTrue(Canopy.skyMode(level.getServer()) == 3, "the ring stays lit, with one amber sector");
            done(h, p);
        });
    }

    /** {@code /allclear play canopy}: a fresh player, at the station's door with the chapters before it done and nothing left over from them. */
    @GameTest(template = PLATFORM, batch = "canopy_start", timeoutTicks = 200)
    public static void playCanopyStartsAtItsDoor(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var state = com.tmac2k.allclear.world.AllClearState.get(level.getServer());
        int chapter = state.getChapter();
        boolean found = state.has("canopy_found");
        long time = level.getDayTime();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        com.tmac2k.allclear.story.Thoughts.think(p, "wake");
        com.tmac2k.allclear.story.ChapterStart.begin(p, true);
        com.tmac2k.allclear.sky.CanopyCommands.go(p, "deck");
        h.assertTrue(state.getChapter() == 6 && p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "chapter 6, in survival");
        h.assertTrue(com.tmac2k.allclear.item.DomeglassVisorItem.sealed(p) && !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "suited, and sealed for the deck");
        var card = com.tmac2k.allclear.story.Guidance.current(p);
        h.assertTrue(card.id().equals("ring_door"), "landed, the card says to go in, got " + card.id());
        h.assertTrue(card.target() != null && card.target().pos().equals(o.offset(CanopyStation.LOCK_OUTER_X + 1, CanopyStation.LOCK_Y0, 0)), "with the arrow on the airlock, got " + card.target());
        h.assertTrue(CanopyStation.at(CanopyStation.LOCK_OUTER_X + 1, CanopyStation.LOCK_Y0, 0) == null && CanopyStation.at(CanopyStation.LOCK_OUTER_X + 1, CanopyStation.DECK_Y, 0) != null, "a spot to stand on, not a wall");
        h.assertTrue(com.tmac2k.allclear.story.Thoughts.queuedIds(p).stream().noneMatch(t -> t.equals("wake")), "nothing left over from the first day");
        h.assertTrue(!com.tmac2k.allclear.story.Story.has(p, "canopy_aboard") && data(h).story().getInt(CanopyStory.HOLD) == CanopyHold.IDLE, "and nothing aboard has been done for them");
        int packed = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
        com.tmac2k.allclear.story.ChapterStart.begin(p, true);
        h.assertTrue(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == packed, "run twice, it hands out no second kit");
        state.setChapter(chapter);
        if (!found) state.forgetOnce("canopy_found");
        level.setDayTime(time);
        done(h, p);
    }

    /** Nothing in it is timed: walked away from, it is exactly where it was; and it is carried over a restart. */
    @GameTest(template = PLATFORM, batch = "canopy_unattended", timeoutTicks = 1800)
    public static void aHoldWaitsForThePlayer(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        p.setGameMode(GameType.CREATIVE);
        var card = com.tmac2k.allclear.story.Guidance.current(p);
        h.runAfterDelay(10, () -> {
            var lever = com.tmac2k.allclear.story.Guidance.current(p);
            h.assertTrue(lever.id().equals("ring_offer") && lever.target() != null && lever.target().pos().equals(o.offset(CanopyStation.CONSOLE)), "aboard, the card points at the lever, got " + lever + " after " + card.id());
            refuse(h, p);
            p.teleportTo(level, o.getX() + 2000.5, o.getY() + 25, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(1000, () -> {
            h.assertTrue(CanopyHold.active(d) && CanopyHold.squad(level, d).isEmpty(), "walked away from: nobody has come up to an empty room, and it is not over");
            CanopyStory.resetForTests();                                                    // a restart
            p.teleportTo(level, o.getX() + 0.5, o.getY() + 25, o.getZ() - 3.5, 0F, 0F);
        });
        h.runAfterDelay(1100, () -> {
            h.assertTrue(CanopyHold.active(d) && CanopyHold.squad(level, d).size() == 3, "they come up now there is somebody to meet: three for one player");
            p.teleportTo(level, o.getX() + 2000.5, o.getY() + 25, o.getZ() + 0.5, 0F, 0F);
        });
        h.runAfterDelay(1300, () -> {
            h.assertTrue(CanopyHold.active(d) && CanopyHold.squad(level, d).size() == 3, "left in the middle of it, they are still there");
            // A hold that ends without anybody standing its people down (a crash, a dev command): the sweep takes them.
            d.story().putInt(CanopyStory.HOLD, CanopyHold.IDLE);
            p.teleportTo(level, o.getX() + 0.5, o.getY() + 9, o.getZ() + 2.5, 0F, 0F);      // the station is only swept while somebody is near it
        });
        h.runAfterDelay(1520, () -> {
            h.assertTrue(CanopyHold.squad(level, d).isEmpty(), "no squad outlives its hold");
            done(h, p);
        });
    }

    /** Worlds saved in an older hold, in a failed try or between two links: STEWARD's people come up once, and beating them ends it. */
    @GameTest(template = PLATFORM, batch = "canopy_fail", timeoutTicks = 300)
    public static void anOldHoldIsTakenUpAgain(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        p.setGameMode(GameType.CREATIVE);
        d.story().putInt(CanopyStory.OFFER, CanopyStory.REFUSED);
        d.story().putInt(CanopyStory.HOLD, 2);
        d.setBits(d.bits() & ~(1L << CanopyStation.SPLICE_BIT) | 3L << CanopyStation.OUTER_BIT | 1L << (CanopyStation.DOOR_BIT + 2));
        h.runAfterDelay(110, () -> {
            h.assertTrue(CanopyHold.active(d) && CanopyHold.squad(level, d).size() == 3, "they come: " + CanopyHold.squad(level, d).size());
            h.assertTrue((d.bits() & (3L << CanopyStation.OUTER_BIT | 15L << CanopyStation.DOOR_BIT)) == 0, "no door of the core is open to the sky, or shut in the way");
            beatThem(h, d);
        });
        h.runAfterDelay(200, () -> {
            h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.DONE, "and it is over");
            done(h, p);
        });
    }

    /** Nobody in the hold dies of it: back to the lockers with everything, and nothing is lost. Anyone else's death is their own. */
    @GameTest(template = PLATFORM, batch = "canopy_death", timeoutTicks = 200)
    public static void dyingReturnsToTheLockers(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        ServerPlayer passing = visitor(h, o, 190, 25, 0, true), flying = visitor(h, o, 60, -30, 0, true), creative = visitor(h, o, 60, -30, 4, true);
        refuse(h, p);
        p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
        p.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
        h.assertTrue(p.isAlive() && p.getHealth() == p.getMaxHealth(), "they are not dead, and whole");
        BlockPos refuge = o.offset(CanopyStation.REFUGE);
        h.assertTrue(p.blockPosition().distSqr(refuge) <= 2, "they are at the refuge lockers");
        h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3, "with everything they had");
        h.assertTrue(CanopyHold.active(d), "and it is still going on");
        h.assertTrue(CanopyHold.squadOf(1, 0) == 3 && CanopyHold.squadOf(1, 3) == 2 && CanopyHold.squadOf(3, 0) == 5 && CanopyHold.squadOf(9, 0) == 6, "three for one, one fewer after three falls, more in company");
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

    /** What is in their way: a boat in the core comes apart, and one of them lost on another floor is brought back up. */
    @GameTest(template = PLATFORM, batch = "canopy_lineman", timeoutTicks = 400)
    public static void nobodySentIsOutOfReach(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        p.setGameMode(GameType.CREATIVE);
        refuse(h, p);
        h.runAfterDelay(90, () -> {
            var squad = CanopyHold.squad(level, d);
            h.assertTrue(squad.size() == 3, "three step out: " + squad.size());
            var boat = EntityType.BOAT.create(level);
            boat.setPos(squad.get(0).getX() - 1, squad.get(0).getY(), squad.get(0).getZ());
            level.addFreshEntity(boat);
            h.assertTrue(!squad.get(0).startRiding(boat), "it does not sit in a boat");
            h.runAfterDelay(40, () -> h.assertTrue(!boat.isAlive(), "and the boat does not stay in the core"));
            var lost = squad.get(1);
            lost.setNoAi(true);
            lost.teleportTo(o.getX() + 0.5, o.getY() + 9, o.getZ() + 2.5);
            h.runAfterDelay(140, () -> {
                h.assertTrue(lost.getY() > o.getY() + 24, "one that is lost below is brought back up: " + lost.blockPosition().subtract(o).toShortString());
                done(h, p);
            });
        });
    }

    /** What is built round a splice before the hold is cleared for it, and the room itself is not. */
    @GameTest(template = PLATFORM, batch = "canopy_clear", timeoutTicks = 200)
    public static void coreIsClearedForTheHold(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> before = new java.util.HashMap<>();
        for (BlockPos at : BlockPos.betweenClosed(o.offset(-22, 25, -22), o.offset(22, 30, 22))) if (!level.getBlockState(at).isAir()) before.put(at.immutable(), level.getBlockState(at));
        BlockPos wall = o.offset(4, 25, 13);
        h.assertTrue(level.getBlockState(wall).isAir(), "the test's wall stands on open floor");
        level.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(CanopyStory.answer(p, false), "the refusal is taken");
        h.assertTrue(level.getBlockState(wall).isAir(), "a wall four blocks off is cleared too");
        for (var e : before.entrySet()) h.assertTrue(!level.getBlockState(e.getKey()).isAir(), "but nothing of the room: " + e.getValue() + " at " + e.getKey().subtract(o).toShortString());
        done(h, p);
    }

    /** Quitting in the dark seconds: where there is power, the lights still come back. */
    @GameTest(template = PLATFORM, batch = "canopy_blackout", timeoutTicks = 300)
    public static void lightsComeBackAfterAStopInTheDark(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = atConsole(h, o);
        refuse(h, p);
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

    /** A letter read aboard is told to whoever it was for: once, with nothing to hold out. */
    @GameTest(template = PLATFORM, batch = "canopy_letters", timeoutTicks = 100)
    public static void lettersReachTheCrew(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        var crew = com.tmac2k.allclear.registry.ModEntities.CREW.get().create(h.getLevel());
        crew.setVariant(1);
        com.tmac2k.allclear.story.StoryEvents.data(p).putInt(CanopyStory.SPOOLS_TAG, 1);
        h.assertTrue(com.tmac2k.allclear.story.CrewTalk.letter(p, crew) && com.tmac2k.allclear.story.Thoughts.queuedIds(p).contains("crew_adeyemi_letter"), "Adeyemi hears hers");
        crew.setVariant(2);
        h.assertTrue(!com.tmac2k.allclear.story.CrewTalk.letter(p, crew), "Voss's was not read, so there is nothing to tell");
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
        com.tmac2k.allclear.story.Story.award(old, "marian_contact");
        CanopyStory.onLogin(old);
        for (String e : CanopyStory.EVENTS) {
            h.assertTrue(has(old, e), "an old save is given " + e);
            h.assertTrue(!has(fresh, e), "a new player is not given " + e);
        }
        h.assertTrue(!CanopyStory.carrierUp(old), "their relay is never spoken over");
        h.assertTrue(d.story().getInt(CanopyStory.HOLD) == CanopyHold.IDLE && !state.has("carrier_cut"), "what somebody else is in the middle of is left alone");
        h.assertTrue(CanopyStory.carrierUp(fresh), "and the carrier is still up for everyone else");
        // The same, in the middle of a hold.
        ServerPlayer older = h.makeMockServerPlayerInLevel();
        d.story().putInt(CanopyStory.OFFER, CanopyStory.REFUSED);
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

    /** The Archive: a spool is read where it stands, and nothing is taken or given. */
    @GameTest(template = PLATFORM, batch = "canopy_archive", timeoutTicks = 100)
    public static void spoolsAreReadWhereTheyStand(GameTestHelper h) {
        BlockPos o = station(h, false);
        ServerLevel level = h.getLevel();
        var d = data(h);
        ServerPlayer p = visitor(h, o, 9, 17, 0, true);
        int carried = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
        CanopyStory.use(level, d, p, 112 + 6);
        h.assertTrue(has(p, "canopy_archive"), "one letter read is enough");
        h.assertTrue(CanopyStory.hasRead(p, 6) && !CanopyStory.hasRead(p, 0), "and it is remembered which");
        for (int i = 0; i < 8; i++) CanopyStory.use(level, d, p, 112 + i);
        h.assertTrue(CanopyStory.hasRead(p, 0) && CanopyStory.hasRead(p, 7), "all of them can be read");
        for (int i = 0; i < 8; i++) h.assertTrue(level.getBlockState(o.offset(CanopyStation.SPOOLS[i])) == CanopyStation.SPOOL, "and every spool is still on its stand");
        h.assertTrue(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == carried, "nothing is put in the player's hands");
        for (int i = 0; i < com.tmac2k.allclear.registry.CanopySpools.SPOOLS; i++)
            h.assertTrue(com.tmac2k.allclear.registry.CanopySpools.letter(i, "wary").size() == com.tmac2k.allclear.registry.CanopySpools.PAGES[i], "spool " + (i + 1) + " reads");
        done(h, p);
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

    /** The tram's lane is clear the whole way. */
    @GameTest(template = PLATFORM, batch = "canopy_tram", timeoutTicks = 600)
    public static void tramLaneIsClear(GameTestHelper h) {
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
        done(h);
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
