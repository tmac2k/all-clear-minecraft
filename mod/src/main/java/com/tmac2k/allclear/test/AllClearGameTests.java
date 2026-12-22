package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.CrewPodBlock;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.entity.ai.facsimile.SentryWatchGoal;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEffects;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless checks for the mob behavior: {@code ./gradlew runGameTestServer}. Each test that changes
 * world-wide story state runs in its own batch so they don't run at the same time.
 * They run on data/allclear/structure/platform.nbt (built by mod/tools/BuildTestPlatform.java).
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class AllClearGameTests {
    private static final String PLATFORM = "platform";

    private AllClearGameTests() {}

    private static ServerPlayer player(GameTestHelper h, double x, double y, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 abs = h.absoluteVec(new Vec3(x, y, z));
        p.moveTo(abs.x, abs.y, abs.z, 0F, 0F);
        return p;
    }

    private static void removePlayer(GameTestHelper h, Player p) {
        if (p instanceof ServerPlayer sp) h.getLevel().getServer().getPlayerList().remove(sp);
    }

    private static void wallAtX(GameTestHelper h, int x) {
        // From y 0: the platform's floor is a block lower than it looks, and a gap under the wall let
        // the masked-scent test fail now and then (the player dropped into it, close to the Restless).
        for (int y = 0; y <= 4; y++)
            for (int z = 0; z < 13; z++) h.setBlock(x, y, z, Blocks.STONE);
    }

    // ---------------------------------------------------------------- R2 scent

    @GameTest(template = PLATFORM, batch = "scent_unmasked", timeoutTicks = 200)
    public static void restlessSmellsPlayerThroughWall(GameTestHelper h) {
        h.setNight();
        wallAtX(h, 6);
        RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), 4, 1, 6);
        ServerPlayer p = player(h, 8.5, 1, 6.5);
        h.succeedWhen(() -> {
            h.assertTrue(r.getTarget() == p, "Restless hasn't smelled the player yet (dist " + Math.sqrt(r.distanceToSqr(p)) + ", creative " + p.isCreative() + ", invuln " + p.getAbilities().invulnerable + ", canAttack " + r.canAttack(p) + ", diff " + h.getLevel().getDifficulty() + ")");
            removePlayer(h, p);
        });
    }

    @GameTest(template = PLATFORM, batch = "scent_masked", timeoutTicks = 200)
    public static void restlessCantSmellMaskedPlayer(GameTestHelper h) {
        h.setNight();
        // No hunt night: it doubles scent range, and a masked 1.5 becomes 3, past the wall's 2.8. A random
        // hunt moon, or another test's mock player on its story hunt night, made this fail now and then.
        AllClearState state = AllClearState.get(h.getLevel());
        AllClearState.HuntMode mode = state.getHuntMode();
        state.setHuntMode(AllClearState.HuntMode.OFF);
        wallAtX(h, 6);
        // The wall alone ends with the platform, and a strolling Restless could walk round it and see the
        // player. A closed pen, every wall at least 2.8 blocks from the player: out of reach of a masked scent.
        for (int y = 0; y <= 4; y++) {
            for (int z = 3; z <= 10; z++) h.setBlock(11, y, z, Blocks.STONE);
            for (int x = 6; x <= 11; x++) {
                h.setBlock(x, y, 3, Blocks.STONE);
                h.setBlock(x, y, 10, Blocks.STONE);
            }
        }
        // Restless climb: one that went up the wall (after the player's landing thud, or a stroll) looked
        // straight down into an open pen and saw the player, which is what still failed this now and then.
        // Roof it, and clear what earlier tests left inside (the test world keeps old blocks).
        for (int x = 7; x <= 10; x++) for (int z = 4; z <= 9; z++) {
            for (int y = 0; y <= 2; y++) h.setBlock(x, y, z, Blocks.AIR);
            h.setBlock(x, 3, z, Blocks.STONE);
        }
        RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), 4, 1, 6);
        r.setNoAi(false);
        ServerPlayer p = player(h, 8.5, 1, 6.5);
        p.addEffect(new MobEffectInstance(ModEffects.MASKED, 2000));
        h.runAfterDelay(120, () -> {
            state.setHuntMode(mode);
            if (r.getTarget() == p) {
                removePlayer(h, p);
                h.fail("Restless found a masked player behind a wall");
            } else {
                removePlayer(h, p);
                h.succeed();
            }
        });
    }

    // ---------------------------------------------------------------- F1 act, F6 squad

    @GameTest(template = PLATFORM, batch = "act", timeoutTicks = 200)
    public static void settlerJoinsSquadAtActFive(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        state.setAct(9);
        h.assertTrue(state.getAct() == 5, "act should clamp to 5");
        FacsimileEntity f = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 6);
        h.succeedWhen(() -> {
            h.assertTrue(f.getRole() == FacsimileEntity.Role.SQUAD, "settler hasn't turned into the squad");
            state.setAct(1);
        });
    }

    // ---------------------------------------------------------------- F7 dark

    @GameTest(template = PLATFORM, batch = "steward", timeoutTicks = 200)
    public static void facsimilesGoDarkWhenStewardDies(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        FacsimileEntity f = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 6);
        state.setStewardDestroyed(true);
        h.succeedWhen(() -> {
            h.assertTrue(f.isDark(), "Facsimile is still awake");
            state.setStewardDestroyed(false);
        });
    }

    // ---------------------------------------------------------------- F5 sentry cone

    @GameTest(template = PLATFORM, batch = "sentry")
    public static void sentrySeesOnlyInsideItsCone(GameTestHelper h) {
        FacsimileEntity s = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 2);
        s.setYRot(0F); // facing +Z (south)
        s.setRole(FacsimileEntity.Role.SENTRY);
        SentryWatchGoal goal = new SentryWatchGoal(s);
        ServerPlayer front = player(h, 6.5, 1, 9.5);
        ServerPlayer behind = player(h, 6.5, 1, 0.5);
        boolean seesFront = goal.canSee(front, 0F);
        boolean seesBehind = goal.canSee(behind, 0F);
        front.setShiftKeyDown(true);
        front.setPose(net.minecraft.world.entity.Pose.CROUCHING);
        boolean seesSneakingFar = goal.canSee(front, 0F);
        removePlayer(h, front);
        removePlayer(h, behind);
        h.assertTrue(seesFront, "sentry should see a player 7 blocks in front (dist " + Math.sqrt(s.distanceToSqr(front)) + ", los " + s.hasLineOfSight(front) + ")");
        h.assertTrue(!seesBehind, "sentry shouldn't see a player behind it");
        h.assertTrue(seesSneakingFar, "7 blocks is inside the sneaking range (8)");
        h.succeed();
    }

    // ---------------------------------------------------------------- W2/W3 pods

    @GameTest(template = PLATFORM, batch = "pod", timeoutTicks = 200)
    public static void breakingPodFreesCrew(GameTestHelper h) {
        var lower = ModBlocks.CREW_POD.get().defaultBlockState()
                .setValue(CrewPodBlock.FACING, Direction.NORTH).setValue(CrewPodBlock.HALF, DoubleBlockHalf.LOWER);
        h.setBlock(6, 1, 6, lower);
        h.setBlock(6, 2, 6, lower.setValue(CrewPodBlock.HALF, DoubleBlockHalf.UPPER));
        CrewEntity crew = h.spawn(ModEntities.CREW.get(), new Vec3(6.5, 1.125, 6.5));
        crew.setCrewState(CrewEntity.State.CAPTIVE);
        h.runAfterDelay(20, () -> {
            h.assertTrue(crew.getCrewState() == CrewEntity.State.CAPTIVE, "crew left the pod on their own");
            h.assertTrue(!crew.hurt(h.getLevel().damageSources().generic(), 5F), "captive crew can be hurt");
            h.destroyBlock(new BlockPos(6, 1, 6));
            h.succeedWhen(() -> {
                h.assertTrue(crew.getCrewState() != CrewEntity.State.CAPTIVE, "crew still captive");
                h.assertBlockNotPresent(ModBlocks.CREW_POD.get(), new BlockPos(6, 2, 6));
            });
        });
    }

    // ---------------------------------------------------------------- W4 carry

    @GameTest(template = PLATFORM, batch = "carry", timeoutTicks = 100)
    public static void rescuerCarriesCrewAndVanishes(GameTestHelper h) {
        // Mock players from earlier batches stay in the world; one close by would keep the rescuer from vanishing.
        for (var sp : java.util.List.copyOf(h.getLevel().players()))
            if (sp.getGameProfile().getName().equals("test-mock-player") && sp.position().distanceTo(h.absoluteVec(new Vec3(6, 1, 6))) < 64)
                h.getLevel().getServer().getPlayerList().remove(sp);
        FacsimileEntity r = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 6);
        r.setRole(FacsimileEntity.Role.RESCUER);
        r.setCarryTo(h.absoluteVec(new Vec3(6.5, 1, 11.5)));
        CrewEntity c = h.spawn(ModEntities.CREW.get(), 6, 2, 6);
        c.setCrewState(CrewEntity.State.CAPTIVE);
        h.assertTrue(c.startRiding(r, true), "crew couldn't be picked up");
        h.assertTrue(!r.hurt(h.getLevel().damageSources().generic(), 5F), "rescuer can be hurt");
        h.succeedWhen(() -> {
            h.assertTrue(r.isRemoved() && c.isRemoved(), "rescuer and crew are still here");
        });
    }

    // ---------------------------------------------------------------- settlers talk

    @GameTest(template = PLATFORM, batch = "ruin_house", timeoutTicks = 40)
    public static void ruinedHouseIsLeftAsOnTheSeventhDay(GameTestHelper h) {
        BlockPos origin = h.absolutePos(new BlockPos(2, 1, 2));
        h.assertTrue(com.tmac2k.allclear.worldgen.Builder.buildNow(h.getLevel(), "ruin", origin,
                net.minecraft.world.level.block.Rotation.NONE, 12345L, 1, 16), "no ruin design");
        int beds = 0, signs = 0, openDoors = 0;
        String calendar = "";
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-1, -1, -1), origin.offset(10, 4, 10))) {
            var s = h.getLevel().getBlockState(p);
            if (s.is(Blocks.WHITE_BED) || s.is(Blocks.LIGHT_GRAY_BED)) beds++;
            if (s.is(Blocks.SPRUCE_DOOR) && s.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) openDoors++;
            if (s.is(Blocks.BIRCH_SIGN)) {
                signs++;
                if (h.getLevel().getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)
                    calendar = sign.getFrontText().getMessage(0, false).getString();
            }
        }
        h.assertTrue(beds == 4, "expected two beds (4 halves), found " + beds);
        h.assertTrue(openDoors == 2, "expected an open front door (2 halves), found " + openDoors);
        h.assertTrue(signs == 1 && !calendar.isEmpty(), "no calendar board (signs " + signs + ", text '" + calendar + "')");
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "restless_mourn", timeoutTicks = 260)
    public static void restlessGatherAtAGraveAtDawn(GameTestHelper h) {
        long before = h.getLevel().getDayTime();
        h.getLevel().setDayTime(23000);
        h.setBlock(11, 0, 6, Blocks.COARSE_DIRT);           // a real grave: turned earth,
        h.setBlock(11, 1, 5, Blocks.COBBLESTONE_WALL);      // a headstone,
        h.setBlock(11, 1, 6, Blocks.DECORATED_POT);         // and the pot
        RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), 2, 1, 6);
        h.runAfterDelay(200, () -> {
            double d = r.position().distanceTo(Vec3.atCenterOf(h.absolutePos(new BlockPos(11, 1, 6))));
            r.discard();
            h.getLevel().setDayTime(before);
            h.assertTrue(d < 4.5, "the Restless didn't go to the grave at dawn (" + Math.round(d) + " blocks away)");
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "settler_talk", timeoutTicks = 60)
    public static void settlerTalksWhenClicked(GameTestHelper h) {
        var settler = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 6);
        settler.setRole(com.tmac2k.allclear.entity.FacsimileEntity.Role.SETTLER);
        ServerPlayer p = player(h, 4, 1, 6);
        var result = p.interactOn(settler, net.minecraft.world.InteractionHand.MAIN_HAND);
        boolean met = p.getPersistentData().getBoolean("allclear_met_settlers");
        removePlayer(h, p);
        settler.discard();
        h.assertTrue(result.consumesAction(), "right-clicking a settler did nothing (" + result + ")");
        h.assertTrue(met, "the first settler didn't greet the player by name");
        h.succeed();
    }

    // ---------------------------------------------------------------- B1 blank

    @GameTest(template = PLATFORM, batch = "blank", timeoutTicks = 260)
    public static void blankFormsAndStaysPut(GameTestHelper h) {
        var blank = h.spawn(ModEntities.BLANK.get(), 6, 1, 6);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("Forming", true);
        blank.readAdditionalSaveData(tag);
        Vec3 start = blank.position();
        h.assertTrue(blank.getFormProgress(0) < 0.1F, "blank should start unformed");
        blank.push(1.0, 0, 1.0);
        h.succeedWhen(() -> {
            h.assertTrue(blank.getFormProgress(0) >= 1F, "blank hasn't finished forming");
            h.assertTrue(blank.position().distanceToSqr(start) < 0.01, "blank moved");
        });
    }

    // ---------------------------------------------------------------- V1 vanilla cleanup

    @GameTest(template = PLATFORM, batch = "worldgen")
    public static void storyBreakingStructuresHaveNoBiomes(GameTestHelper h) {
        var structures = h.getLevel().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        for (var key : java.util.List.of(
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_PLAINS,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_DESERT,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_SAVANNA,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_SNOWY,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.VILLAGE_TAIGA,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.PILLAGER_OUTPOST,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.WOODLAND_MANSION,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.RUINED_PORTAL_STANDARD,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.RUINED_PORTAL_DESERT,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.RUINED_PORTAL_JUNGLE,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.RUINED_PORTAL_SWAMP,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.RUINED_PORTAL_MOUNTAIN,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.RUINED_PORTAL_OCEAN,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.RUINED_PORTAL_NETHER,
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.TRIAL_CHAMBERS)) {
            int n = structures.getHolderOrThrow(key).value().biomes().size();
            h.assertTrue(n == 0, key.location() + " can still generate in " + n + " biomes");
        }
        // Control: structures that fit the story are untouched.
        int wrecks = structures.getHolderOrThrow(
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.SHIPWRECK).value().biomes().size();
        h.assertTrue(wrecks > 0, "shipwrecks were removed too");
        // Chapter 5 sends players to an ancient city for the First Listener, so those have to generate.
        var city = structures.getHolderOrThrow(
                net.minecraft.world.level.levelgen.structure.BuiltinStructures.ANCIENT_CITY).value();
        h.assertTrue(city.biomes().stream().anyMatch(b -> b.is(net.minecraft.world.level.biome.Biomes.DEEP_DARK)),
                "ancient cities can't generate in the deep dark");
        h.succeed();
    }

    // ---------------------------------------------------------------- K1 light strips

    @GameTest(template = PLATFORM)
    public static void lightStripsGlowAndStayThin(GameTestHelper h) {
        for (var strip : ModBlocks.LIGHT_STRIPS.values()) {
            var state = strip.get().defaultBlockState()
                    .setValue(com.tmac2k.allclear.block.LightStripBlock.FACING, Direction.NORTH);
            h.assertTrue(state.getLightEmission() >= 10, strip.getId() + " doesn't glow");
            var box = state.getShape(h.getLevel(), BlockPos.ZERO).bounds();
            h.assertTrue(box.getXsize() * box.getZsize() <= 2.0 / 16 + 1e-6, strip.getId() + " isn't thin: " + box);
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- K2 flickering strip

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void tealStripFlickers(GameTestHelper h) {
        h.setBlock(6, 1, 6, ModBlocks.FLICKERING_STRIP_TEAL.get());
        h.succeedWhen(() -> h.assertBlockProperty(new BlockPos(6, 1, 6),
                com.tmac2k.allclear.block.FlickeringLightStripBlock.LIT, false));
    }

    // ---------------------------------------------------------------- K3 STEWARD panels

    @GameTest(template = PLATFORM)
    public static void stewardPanelsAreHardButBreakable(GameTestHelper h) {
        for (var block : java.util.List.of(ModBlocks.STEWARD_HEX_PANEL.get(), ModBlocks.BLACK_GLOSSY_PANEL.get())) {
            var state = block.defaultBlockState();
            float hardness = state.getDestroySpeed(h.getLevel(), BlockPos.ZERO);
            h.assertTrue(hardness >= 20 && hardness > 0, block + " hardness " + hardness);
            h.assertTrue(state.requiresCorrectToolForDrops(), block + " drops without a pickaxe");
            h.assertTrue(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE)
                    .isCorrectToolForDrops(state), block + " can't be mined with an iron pickaxe");
        }
        h.assertTrue(ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState().getLightEmission() > 0, "hex panel doesn't glow");
        h.succeed();
    }

    // ---------------------------------------------------------------- K4 hull plates

    @GameTest(template = PLATFORM)
    public static void tornHullPlatesLetLightThrough(GameTestHelper h) {
        h.assertTrue(ModBlocks.HULL_PLATE.get().defaultBlockState().canOcclude(), "plain hull plate should be solid");
        h.assertFalse(ModBlocks.TORN_HULL_PLATE.get().defaultBlockState().canOcclude(), "torn hull plate hides its neighbors");
        h.assertFalse(ModBlocks.TORN_HULL_PLATE_ORANGE.get().defaultBlockState().canOcclude(), "torn orange plate hides its neighbors");
        h.succeed();
    }

    // ---------------------------------------------------------------- K5 monitor wall

    @GameTest(template = PLATFORM)
    public static void seventhMonitorIsDark(GameTestHelper h) {
        var monitor = ModBlocks.MONITOR.get().defaultBlockState();
        for (int day = 1; day <= 6; day++)
            h.assertTrue(monitor.setValue(com.tmac2k.allclear.block.MonitorBlock.DAY, day).getLightEmission() > 0,
                    "day " + day + " screen is dark");
        h.assertTrue(monitor.setValue(com.tmac2k.allclear.block.MonitorBlock.DAY, 7).getLightEmission() == 0,
                "day 7 screen glows");
        h.succeed();
    }

    // ---------------------------------------------------------------- K6 still banner

    @GameTest(template = PLATFORM)
    public static void stillBannerHasNoAnimatedRenderer(GameTestHelper h) {
        var banner = ModBlocks.STILL_BANNER.get();
        // Vanilla banners sway because a block entity renderer animates them. Ours has no block entity.
        h.assertFalse(banner instanceof net.minecraft.world.level.block.EntityBlock, "still banner has a block entity");
        h.setBlock(6, 2, 6, banner.defaultBlockState());
        h.assertTrue(h.getBlockState(new BlockPos(6, 2, 6)).getCollisionShape(h.getLevel(), h.absolutePos(new BlockPos(6, 2, 6))).isEmpty(),
                "still banner blocks movement");
        h.succeed();
    }

    // ---------------------------------------------------------------- K7 Truce posters

    @GameTest(template = PLATFORM)
    public static void trucePostersOnlyComeFromStructures(GameTestHelper h) {
        var paintings = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.PAINTING_VARIANT);
        for (String name : java.util.List.of("truce_family", "truce_family_faded", "truce_together", "truce_seven_days", "truce_breathe")) {
            var holder = paintings.getHolder(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.PAINTING_VARIANT, AllClear.id(name)));
            h.assertTrue(holder.isPresent(), name + " isn't registered");
            h.assertFalse(holder.get().is(net.minecraft.tags.PaintingVariantTags.PLACEABLE), name + " is in the placeable tag");
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- L1 crash site

    /**
     * Playtest, Dec 5: skeletons spawned inside the wreck. The cargo bay, tail and loft are lit now, and every
     * hull floor cell counts as "in the hull" for the spawn guard, while the meadow outside does not.
     */
    @GameTest(template = PLATFORM, batch = "crash_site_lights", timeoutTicks = 400)
    public static void wreckIsLitAndGuardedInside(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO).offset(-2000, 0, 0);   // fresh ground each run: the test world persists
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var piece = (com.tmac2k.allclear.worldgen.BuildPiece) start.getPieces().get(0);
        var box = piece.getBoundingBox();
        h.runAfterDelay(60, () -> {
            int floors = 0, dark = 0, lights = 0; var darkAt = new StringBuilder();
            var back = net.minecraft.world.level.block.Rotation.values()[(4 - piece.rot().ordinal()) % 4];
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                var s = level.getBlockState(p);
                String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
                if (s.is(Blocks.END_ROD) || path.startsWith("illuminant_panel") || path.startsWith("rodlamp") || path.equals("light_strip_cyan")) lights++;
                if (!com.tmac2k.allclear.worldgen.design.CrashSite.inHull(piece.origin(), piece.rot(), p)) continue;
                if (!s.isAir() || !level.getBlockState(p.above()).isAir() || !level.getBlockState(p.below()).isSolid()) continue;
                floors++;
                if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p) == 0) {
                    dark++;
                    if (darkAt.length() < 300) darkAt.append(p.subtract(piece.origin()).rotate(back).toShortString()).append("; ");
                }
            }
            h.assertTrue(floors > 100, "only " + floors + " floor cells found inside the hull");
            h.assertTrue(lights >= 12, "only " + lights + " new lights in the cargo bay, tail and loft");
            // Not every cell need be lit (the guard covers the rest), but the hold mustn't be a dark room any more.
            h.assertTrue(dark * 10 < floors, dark + " of " + floors + " hull floor cells are pitch dark, e.g. local " + darkAt);
            BlockPos meadow = piece.origin().offset(new BlockPos(0, com.tmac2k.allclear.worldgen.design.CrashSite.WAKE.getY(), -20).rotate(piece.rot()));
            h.assertFalse(com.tmac2k.allclear.worldgen.design.CrashSite.inHull(piece.origin(), piece.rot(), meadow), "the meadow counts as inside the hull");
            BlockPos wake = piece.origin().offset(com.tmac2k.allclear.worldgen.design.CrashSite.WAKE.rotate(piece.rot()));
            h.assertTrue(com.tmac2k.allclear.worldgen.design.CrashSite.inHull(piece.origin(), piece.rot(), wake), "the cabin doesn't count as inside the hull");
            h.succeed();
        });
    }

    /** Builds the crash site well away from other tests and checks the lander, lockers and ravine. */
    @GameTest(template = PLATFORM, batch = "crash_site", timeoutTicks = 400)
    public static void crashSiteHasLanderLockersAndRavine(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(3000, 0, 3000);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        var box = start.getPieces().get(0).getBoundingBox();   // the crash site alone, not the ruins round it
        BlockPos origin = ((com.tmac2k.allclear.worldgen.BuildPiece) start.getPieces().get(0)).origin();
        int hull = 0, chests = 0, strips = 0; var where = new StringBuilder();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var s = level.getBlockState(p);
            if (s.is(ModBlocks.HULL_PLATE.get()) || s.is(ModBlocks.HULL_PLATE_ORANGE.get())) hull++;
            else if (s.is(Blocks.CHEST) && level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity c && c.getLootTable() != null && c.getLootTable().location().getPath().startsWith("chests/lander")) { chests++; where.append(p.subtract(origin).toShortString()).append("; "); }
            else if (s.getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock) strips++;
        }
        h.assertTrue(hull > 150, "only " + hull + " hull plates");
        h.assertTrue(chests == 3, chests + " lockers, expected 3: " + where);
        h.assertTrue(strips >= 6, "only " + strips + " emergency lights");
        var piece = (com.tmac2k.allclear.worldgen.BuildPiece) start.getPieces().get(0);
        BlockPos wake = piece.origin().offset(com.tmac2k.allclear.worldgen.design.CrashSite.WAKE.rotate(piece.rot()));
        h.assertTrue(level.getBlockState(wake).isAir() && level.getBlockState(wake.above()).isAir(),
                "the wake-up spot in the cabin isn't open: " + level.getBlockState(wake));
        h.assertTrue(level.getBlockState(wake.below()).isSolid(), "nothing to stand on at the wake-up spot: " + level.getBlockState(wake.below()));
        // The player can walk from the cabin, through the bulkhead and up the flight-deck stair, to the pilot's
        // place at the console under the canopy windscreen.
        BlockPos cockpit = piece.origin().offset(com.tmac2k.allclear.worldgen.design.CrashSite.COCKPIT.rotate(piece.rot()));
        BlockPos reached = walkable(level, wake, cockpit, box);
        h.assertTrue(reached.equals(cockpit), "no walkable way from the cabin to the cockpit at " + cockpit.subtract(origin).toShortString()
                + " (world offset); got as close as local " + reached.subtract(origin).rotate(net.minecraft.world.level.block.Rotation.values()[(4 - piece.rot().ordinal()) % 4]).toShortString());
        // The loft (owner, Dec 6): up the ladder from the cargo bay into the aft room, then through the hatch into the fore room.
        var unrot = net.minecraft.world.level.block.Rotation.values()[(4 - piece.rot().ordinal()) % 4];
        for (BlockPos local : new BlockPos[]{com.tmac2k.allclear.worldgen.design.CrashSite.LOFT_AFT, com.tmac2k.allclear.worldgen.design.CrashSite.LOFT_FORE}) {
            BlockPos loft = piece.origin().offset(local.rotate(piece.rot()));
            BlockPos got = walkable(level, wake, loft, box, true);
            if (!got.equals(loft)) {
                var column = new StringBuilder();   // what stands in the ladder's column, floor to loft
                for (int sy = 1; sy <= 10; sy++)
                    column.append(sy).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(piece.origin().offset(
                            new BlockPos(-8, com.tmac2k.allclear.worldgen.design.CrashSite.BASE + 1 + sy, 3).rotate(piece.rot()))).getBlock()).getPath()).append(' ');
                column.append("| hatch row:");    // the loft hatch row, aft to fore, local y 10..15
                for (int x = -9; x <= -5; x++) {
                    column.append(" x").append(x).append('[');
                    for (int y = 10; y <= 15; y++)
                        column.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(piece.origin().offset(new BlockPos(x, y, 0).rotate(piece.rot()))).getBlock()).getPath()).append(y < 15 ? "," : "]");
                }
                h.fail("no way up from the cabin to the loft at local " + local.toShortString()
                        + "; got as close as local " + got.subtract(origin).rotate(unrot).toShortString() + "; ladder column: " + column);
            }
        }
        // L1b: the survey skiff stands on its deck off the port bow, and a player can walk from the deck
        // through the hatch to the pilot's seat. (Here, without the pack's mods, its machines are hull blocks.)
        var skiff = start.getPieces().stream().filter(p -> p instanceof com.tmac2k.allclear.worldgen.BuildPiece bp && bp.design().equals("scout_lander"))
                .map(p -> (com.tmac2k.allclear.worldgen.BuildPiece) p).findFirst().orElse(null);
        h.assertTrue(skiff != null, "no survey skiff piece at the crash site");
        java.util.function.Function<BlockPos, BlockPos> onDeck = local -> skiff.origin().offset(local.rotate(skiff.rot()));
        int cy = com.tmac2k.allclear.worldgen.design.ScoutLander.CRAFT_Y;
        int skiffHull = 0;
        for (var e : com.tmac2k.allclear.worldgen.design.ScoutModel.build().entrySet()) {
            var s = level.getBlockState(onDeck.apply(new BlockPos(e.getKey().x(), cy + e.getKey().y(), e.getKey().z())));
            if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("hull_plate")) skiffHull++;   // the hull family
        }
        h.assertTrue(skiffHull > 250, "only " + skiffHull + " hull blocks in the skiff");
        for (int[] foot : new int[][]{{-5, -2}, {-5, 2}, {5, -2}, {5, 2}})
            h.assertTrue(level.getBlockState(onDeck.apply(new BlockPos(foot[0], cy - 1, foot[1]))).isSolid(), "no deck under the skiff's foot at " + foot[0] + ", " + foot[1]);
        BlockPos deckSpot = onDeck.apply(new BlockPos(-5, cy, -6)), seatSpot = onDeck.apply(new BlockPos(3, cy + 3, 0));
        h.assertTrue(walkable(level, deckSpot, seatSpot, skiff.getBoundingBox()).equals(seatSpot), "no walkable way from the deck into the skiff");
        var check = com.tmac2k.allclear.worldgen.design.ScoutLander.check(level, skiff.origin(), skiff.rot());
        h.assertTrue(check.clean(), "the skiff isn't as built: " + check.summary());
        // Nothing hangs over the deck (owner, Dec 9): no tree crowns, no crew-trail flags.
        int clutter = com.tmac2k.allclear.worldgen.design.ScoutLander.clearAirspace(level, skiff.origin(), skiff.rot());
        h.assertTrue(clutter == 0, clutter + " blocks of trees or markers stood over the deck");
        // The seed-only footprint that keeps trees and trail flags off agrees with the deck as built.
        var anchor = com.tmac2k.allclear.worldgen.Anchors.get(level.getSeed(), com.tmac2k.allclear.worldgen.Anchors.CRASH_SITE);
        if (anchor.isPresent() && anchor.get().equals(start.getChunkPos())) {
            int hx = com.tmac2k.allclear.worldgen.design.ScoutLander.HX, hz = com.tmac2k.allclear.worldgen.design.ScoutLander.HZ;
            for (int[] c : new int[][]{{0, 0}, {hx, hz}, {-hx, hz}, {hx, -hz}, {-hx, -hz}}) {
                BlockPos deckAt = onDeck.apply(new BlockPos(c[0], 0, c[1]));
                h.assertTrue(com.tmac2k.allclear.worldgen.Layouts.overDeck(level.getSeed(), deckAt.getX(), deckAt.getZ(), 0), "deck point " + c[0] + "," + c[1] + " not over the deck");
            }
            BlockPos off = onDeck.apply(new BlockPos(hx + 3, 0, 0));
            h.assertFalse(com.tmac2k.allclear.worldgen.Layouts.overDeck(level.getSeed(), off.getX(), off.getZ(), 2), "a point off the deck's bow reads as over it");
        }
        h.succeed();
    }

    /** Fixes plan 4.2: the anchor search runs once per world; what it found is saved with the world and read back. */
    @GameTest(template = PLATFORM, batch = "anchors_saved")
    public static void anchorsAreSavedWithTheWorld(GameTestHelper h) {
        var reg = h.getLevel().registryAccess();
        var state = new com.tmac2k.allclear.world.AllClearState();
        var found = new java.util.LinkedHashMap<String, net.minecraft.world.level.ChunkPos>();
        found.put(com.tmac2k.allclear.worldgen.Anchors.CRASH_SITE, new net.minecraft.world.level.ChunkPos(12, -40));
        found.put(com.tmac2k.allclear.worldgen.Anchors.FACILITY, new net.minecraft.world.level.ChunkPos(-190, 77));
        state.setAnchors(42L, found);
        var back = com.tmac2k.allclear.world.AllClearState.load(state.save(new net.minecraft.nbt.CompoundTag(), reg), reg);
        h.assertTrue(back.getAnchors(42L).equals(found), "anchors after a save and load: " + back.getAnchors(42L));
        h.assertTrue(back.getAnchors(43L).isEmpty(), "anchors saved for one seed came back for another");
        h.succeed();
    }

    /**
     * The skiff's integrity pass (owner, Dec 6): at each of the four turns, a skiff with snow on its roof, leaves in
     * its box and a missing thruster comes back exactly as built.
     */
    @GameTest(template = PLATFORM, batch = "skiff_repair", timeoutTicks = 200)
    public static void skiffRepairPutsItBackAtEveryTurn(GameTestHelper h) {
        var level = h.getLevel();
        for (var rot : net.minecraft.world.level.block.Rotation.values()) {
            BlockPos origin = new BlockPos(6000 + rot.ordinal() * 64, 150, 3000);
            var box = com.tmac2k.allclear.worldgen.design.ScoutLander.glueBox(origin, rot);
            for (BlockPos c : BlockPos.betweenClosed(box.minX() - 16, 0, box.minZ() - 16, box.maxX() + 16, 0, box.maxZ() + 16)) level.getChunk(c);
            com.tmac2k.allclear.worldgen.design.ScoutLander.repair(level, origin, rot);   // nothing there yet: builds it
            var built = com.tmac2k.allclear.worldgen.design.ScoutLander.check(level, origin, rot);
            h.assertTrue(built.clean(), rot + ": not as built after the first repair: " + built.summary());
            // Snow on every free cell over the roof (much of it falls off again: it can't lie on the Mk II's slopes, panels and conduits), leaves in a
            // corner of the box, a thruster cell knocked out.
            int strays = 0;
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
                if (level.getBlockState(p).isAir() && !level.getBlockState(p.below()).isAir() && p.getY() > box.minY() + 3) {
                    level.setBlock(p, Blocks.SNOW.defaultBlockState(), 2);
                    strays++;
                }
            level.setBlock(new BlockPos(box.minX(), box.minY(), box.minZ()), Blocks.OAK_LEAVES.defaultBlockState(), 2);
            level.setBlock(origin.offset(new BlockPos(0, com.tmac2k.allclear.worldgen.design.ScoutLander.CRAFT_Y + 1, 2).rotate(rot)), Blocks.DIRT.defaultBlockState(), 2);
            var dirty = com.tmac2k.allclear.worldgen.design.ScoutLander.check(level, origin, rot);
            h.assertTrue(!dirty.clean() && dirty.stray().size() + dirty.wrong().size() > strays / 5, rot + ": the check missed the damage: " + dirty.summary());
            com.tmac2k.allclear.worldgen.design.ScoutLander.repair(level, origin, rot);
            var fixed = com.tmac2k.allclear.worldgen.design.ScoutLander.check(level, origin, rot);
            h.assertTrue(fixed.clean(), rot + ": not as built after the repair: " + fixed.summary());
        }
        h.succeed();
    }

    /** How close a player can walk (stepping up one, dropping up to three) from {@code from} to {@code to} inside the box: {@code to} itself if it can be reached. */
    static BlockPos walkable(net.minecraft.server.level.ServerLevel level, BlockPos from, BlockPos to, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        return walkable(level, from, to, box, false);
    }

    /** As above; with {@code climb}, ladders can be climbed and shut doors opened on the way. */
    static BlockPos walkable(net.minecraft.server.level.ServerLevel level, BlockPos from, BlockPos to, net.minecraft.world.level.levelgen.structure.BoundingBox box, boolean climb) {
        java.util.function.Predicate<BlockPos> ladder = p -> climb && level.getBlockState(p).is(net.minecraft.tags.BlockTags.CLIMBABLE);
        java.util.function.Predicate<BlockPos> open = p -> com.tmac2k.allclear.story.Shelter.passable(level, p) || ladder.test(p)
                || climb && level.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
        java.util.function.Predicate<BlockPos> stand = p -> open.test(p) && open.test(p.above()) && (!open.test(p.below()) || ladder.test(p));
        var seen = new java.util.HashSet<BlockPos>();
        var queue = new java.util.ArrayDeque<BlockPos>();
        queue.add(from.immutable());
        seen.add(from.immutable());
        BlockPos best = from.immutable();
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            if (p.equals(to)) return p;
            if (p.distSqr(to) < best.distSqr(to)) best = p;
            if (ladder.test(p))                                                                  // up or down the ladder
                for (BlockPos v : new BlockPos[]{p.above(), p.below()})
                    if (box.isInside(v) && stand.test(v) && seen.add(v)) queue.add(v);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(d);
                if (!box.isInside(n)) continue;
                BlockPos next = null;
                if (stand.test(n)) next = n;
                else if (stand.test(n.above()) && (open.test(p.above(2))                                // a jump up a block, or a walk up a stair or slab
                        || level.getBlockState(n).getBlock() instanceof net.minecraft.world.level.block.StairBlock
                        || level.getBlockState(n).getBlock() instanceof net.minecraft.world.level.block.SlabBlock)) next = n.above();
                else if (open.test(n) && open.test(n.above())) {
                    for (int k = 1; k <= 3 && next == null; k++) if (stand.test(n.below(k))) next = n.below(k);   // a drop
                } else if (open.test(n) && stand.test(n.below())                                       // down off a stair's low half, under a lintel
                        && level.getBlockState(p.below()).getBlock() instanceof net.minecraft.world.level.block.StairBlock) next = n.below();
                if (next != null && seen.add(next)) queue.add(next);
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- A2 ruins

    @GameTest(template = PLATFORM, batch = "ruins", timeoutTicks = 400)
    public static void ruinClustersHaveBuildingsAndRoads(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(-3000, 0, 3000);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("ruins"), at);
        h.assertTrue(start != null, "ruins failed to generate");
        long buildings = start.getPieces().stream()
                .filter(p -> p instanceof com.tmac2k.allclear.worldgen.BuildPiece bp && bp.design().equals("ruin")).count();
        long roads = start.getPieces().stream()
                .filter(p -> p instanceof com.tmac2k.allclear.worldgen.BuildPiece bp && bp.design().equals("road")).count();
        h.assertTrue(buildings >= 1, "no buildings in the cluster");
        h.assertTrue(buildings == 1 || roads >= 1, buildings + " buildings but no roads");
        h.succeed();
    }

    /** P1 over a whole cluster: no block of any building stands unsupported more than 3 above its ground. */
    @GameTest(template = PLATFORM, batch = "ruins_floaters", timeoutTicks = 600)
    public static void ruinClustersLeaveNothingFloating(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(-3600, 0, 2400);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("ruins"), at);
        h.assertTrue(start != null, "ruins failed to generate");
        int total = 0;
        String first = "";
        for (var piece : start.getPieces()) {
            if (!(piece instanceof com.tmac2k.allclear.worldgen.BuildPiece bp) || !bp.design().equals("ruin")) continue;
            var found = com.tmac2k.allclear.worldgen.design.Decay.floaters(level, piece.getBoundingBox(), bp.origin().getY() + 3);
            if (!found.isEmpty() && first.isEmpty()) first = " first at " + found.get(0).toShortString();
            total += found.size();
        }
        h.assertTrue(total == 0, total + " unsupported blocks above y+3" + first);
        h.succeed();
    }

    // ---------------------------------------------------------------- S2 settlement clues

    @GameTest(template = PLATFORM, batch = "settlement", timeoutTicks = 600)
    public static void settlementHasBedsAPatchAndNoKitchens(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(6000, 0, -6000);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("settlement"), at);
        h.assertTrue(start != null, "settlement failed to generate");
        var box = start.getBoundingBox();
        int beds = 0, kitchens = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var s = level.getBlockState(p);
            if (s.getBlock() instanceof net.minecraft.world.level.block.BedBlock) beds++;
            if (s.is(Blocks.FURNACE) || s.is(Blocks.SMOKER) || s.is(Blocks.FARMLAND) || s.is(Blocks.CAMPFIRE) || s.is(Blocks.CHEST))
                kitchens++;
        }
        h.assertTrue(beds >= 32, "only " + beds / 2 + " beds");
        h.assertTrue(kitchens == 0, kitchens + " kitchen or farm blocks in a town that never eats");
        var frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,
                net.minecraft.world.phys.AABB.of(box));
        h.assertTrue(frames.stream().anyMatch(f -> f.getItem().getItem() instanceof com.tmac2k.allclear.item.CrewPatchItem),
                "no crew patch on the hall shelf");
        // S4: the town is lived in (16 houses, the hall, the market and the gate).
        var settlers = level.getEntitiesOfClass(FacsimileEntity.class, net.minecraft.world.phys.AABB.of(box),
                f -> f.getRole() == FacsimileEntity.Role.SETTLER);
        h.assertTrue(settlers.size() >= 20, "only " + settlers.size() + " settlers");
        h.assertTrue(settlers.stream().allMatch(f -> f.getHome() != null), "a settler has no home point");
        h.succeed();
    }

    // ---------------------------------------------------------------- S3 radio

    @GameTest(template = PLATFORM, timeoutTicks = 400)
    public static void radioCrackleThenBlinksBack(GameTestHelper h) {
        BlockPos pos = new BlockPos(6, 1, 6);
        h.setBlock(pos, ModBlocks.RADIO.get());
        ServerPlayer p = player(h, 6.5, 1, 4.5);
        h.useBlock(pos, p);
        var phase = com.tmac2k.allclear.block.RadioBlock.PHASE;
        h.assertTrue(h.getBlockState(pos).getValue(phase) > 0, "radio didn't start calling");
        boolean[] blinked = {false};
        h.onEachTick(() -> {
            if (h.getBlockState(pos).getValue(com.tmac2k.allclear.block.RadioBlock.REPLY)) blinked[0] = true;
        });
        h.succeedWhen(() -> {
            h.assertTrue(blinked[0], "the reply light never blinked");
            h.assertTrue(h.getBlockState(pos).getValue(phase) == 0, "still calling");
            removePlayer(h, p);
        });
    }

    // ---------------------------------------------------------------- P1 Keystone bunker

    @GameTest(template = PLATFORM, batch = "bunker", timeoutTicks = 400)
    public static void bunkerHasTheSevenDayWallAndTheDocuments(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(-6000, 0, -6000);
        raiseGround(level, at, 48, 0);
        var box = drawPiece(level, new com.tmac2k.allclear.worldgen.BuildPiece("bunker", at, net.minecraft.world.level.block.Rotation.NONE,
                42L, 0, -15, -12, -8, 15, 14, 42));
        java.util.Set<Integer> days = new java.util.HashSet<>();
        int books = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var s = level.getBlockState(p);
            if (s.is(ModBlocks.MONITOR.get())) days.add(s.getValue(com.tmac2k.allclear.block.MonitorBlock.DAY));
            if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity l && l.hasBook()) books++;
        }
        h.assertTrue(days.size() == 7, "the monitor wall shows days " + days);
        h.assertTrue(books == 3, books + " documents on lecterns, expected 3");
        h.succeed();
    }

    /** The test world is superflat and shallow: fill stone up to {@code top} round {@code at} so buried rooms fit. */
    private static void raiseGround(net.minecraft.server.level.ServerLevel level, BlockPos at, int r, int top) {
        var stone = Blocks.STONE.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(at.getX() - r, level.getMinBuildHeight() + 1, at.getZ() - r, at.getX() + r, top, at.getZ() + r))
            level.setBlock(p, stone, 2 | 16);
    }

    /** Draws one structure piece at a fixed position into the live world, chunk by chunk. */
    private static net.minecraft.world.level.levelgen.structure.BoundingBox drawPiece(
            net.minecraft.server.level.ServerLevel level, com.tmac2k.allclear.worldgen.BuildPiece piece) {
        var box = piece.getBoundingBox();
        var a = new net.minecraft.world.level.ChunkPos(box.minX() >> 4, box.minZ() >> 4);
        var b = new net.minecraft.world.level.ChunkPos(box.maxX() >> 4, box.maxZ() >> 4);
        net.minecraft.world.level.ChunkPos.rangeClosed(a, b).forEach(c -> piece.postProcess(level, level.structureManager(),
                level.getChunkSource().getGenerator(), level.getRandom(),
                new net.minecraft.world.level.levelgen.structure.BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(),
                        c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c, piece.origin()));
        return box;
    }

    // ---------------------------------------------------------------- T2 facility sentries

    @GameTest(template = PLATFORM, batch = "facility", timeoutTicks = 800)
    public static void facilityCorridorsAreWatchedBySentries(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(9000, 0, 9000);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("facility"), at);
        h.assertTrue(start != null, "facility failed to generate");
        var sentries = level.getEntitiesOfClass(FacsimileEntity.class, net.minecraft.world.phys.AABB.of(start.getBoundingBox()),
                f -> f.getRole() == FacsimileEntity.Role.SENTRY && f.getVariant() == FacsimileEntity.Variant.ANDROID);
        h.assertTrue(sentries.size() >= 10, "only " + sentries.size() + " sentries");
        // T3: the vaults below are walled with racks of cyan lights.
        int lights = 0;
        var cyan = ModBlocks.LIGHT_STRIPS.get("cyan").get();
        var box = drawPiece(level, new com.tmac2k.allclear.worldgen.BuildPiece("facility_vaults", new BlockPos(12000, 0, 12000),
                net.minecraft.world.level.block.Rotation.NONE, 7L, 0, -31, -51, -31, 31, 3, 31));
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
            if (level.getBlockState(p).is(cyan)) lights++;
        h.assertTrue(lights > 1000, "only " + lights + " rack lights in the vaults");
        h.succeed();
    }

    /** Every guide route runs on open floor, gate to goal, in the real facility. */
    @GameTest(template = PLATFORM, batch = "facility_guide", timeoutTicks = 800)
    public static void facilityGuideRoutesRunOnOpenFloor(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(-9000, 0, -9000);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("facility"), at);
        h.assertTrue(start != null, "facility failed to generate");
        com.tmac2k.allclear.worldgen.BuildPiece halls = null;
        for (var piece : start.getPieces())
            if (piece instanceof com.tmac2k.allclear.worldgen.BuildPiece bp && bp.design().equals("facility_halls")) halls = bp;
        h.assertTrue(halls != null, "no halls piece");
        var frame = new com.tmac2k.allclear.story.Arena(halls.origin(), halls.rot());
        String[] names = {"pods", "map", "hex"};
        int[][][] routes = {com.tmac2k.allclear.story.FacilityGuide.PODS, com.tmac2k.allclear.story.FacilityGuide.MAP, com.tmac2k.allclear.story.FacilityGuide.HEX};
        for (int k = 0; k < routes.length; k++) {
            double total = com.tmac2k.allclear.story.FacilityGuide.total(routes[k]);
            for (double s = 3; s <= total; s += 1) {
                double[] pt = com.tmac2k.allclear.story.FacilityGuide.point(routes[k], s);
                int x = (int) Math.floor(pt[0]), z = (int) Math.floor(pt[1]);
                for (int y = 0; y <= 1; y++) {
                    BlockPos w = frame.world(x, y, z);
                    var state = level.getBlockState(w);
                    h.assertTrue(state.getCollisionShape(level, w).isEmpty() || state.getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock,
                            "the " + names[k] + " route is blocked at local " + x + "," + y + "," + z + " by " + state);
                }
            }
        }
        // C5: the map room's door is framed in blue, the growth chambers' in pale green.
        for (String colour : new String[] {"blue", "green"}) {
            var strip = ModBlocks.LIGHT_STRIPS.get(colour).get();
            int n = 0;
            for (int x = -10; x <= 10; x++) for (int z = -25; z <= 20; z++) for (int y = 0; y < 6; y++)
                if (level.getBlockState(frame.world(x, y, z)).is(strip)) n++;
            h.assertTrue(n >= 6, "only " + n + " " + colour + " door-frame strips");
        }
        h.succeed();
    }

    /**
     * Polish plan C7: the real facility gets readable screens in every zone (once), every zone's lines exist, and its
     * light strips run in lines a pulse can travel along.
     */
    @GameTest(template = PLATFORM, batch = "facility_life", timeoutTicks = 800)
    public static void facilityTerminalsReadAndStripsPulse(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(-12000, 0, 12000);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("facility"), at);
        h.assertTrue(start != null, "facility failed to generate");
        com.tmac2k.allclear.worldgen.BuildPiece halls = null;
        for (var piece : start.getPieces())
            if (piece instanceof com.tmac2k.allclear.worldgen.BuildPiece bp && bp.design().equals("facility_halls")) halls = bp;
        h.assertTrue(halls != null, "no halls piece");
        var frame = new com.tmac2k.allclear.story.Arena(halls.origin(), halls.rot());
        AllClearState.get(level).forgetOnce(com.tmac2k.allclear.story.FacilityLife.FITTED + frame.origin().asLong());   // the test world persists between runs
        int placed = com.tmac2k.allclear.story.FacilityLife.fitTerminals(level, frame);
        h.assertTrue(com.tmac2k.allclear.story.FacilityLife.fitTerminals(level, frame) == 0, "terminals fitted twice");
        java.util.Map<String, Integer> perZone = new java.util.HashMap<>();
        java.util.List<String> skipped = new java.util.ArrayList<>();
        for (var t : com.tmac2k.allclear.story.FacilityLife.TERMINALS) {
            BlockPos w = frame.world(t.x(), t.y(), t.z());
            if (level.getBlockState(w).is(ModBlocks.MONITOR.get())) {
                perZone.merge(t.zone(), 1, Integer::sum);
                h.assertTrue(com.tmac2k.allclear.story.FacilityLife.zone(frame.local(w)).equals(t.zone()), "screen at " + t + " reads as " + com.tmac2k.allclear.story.FacilityLife.zone(frame.local(w)));
            } else skipped.add(t.zone() + "@" + t.x() + "," + t.z() + "=" + level.getBlockState(w).getBlock());
        }
        AllClear.LOGGER.info("[TEST] facility terminals: placed {}, per zone {}, skipped {}", placed, perZone, skipped);
        for (String zone : new String[] {"entry", "corridor", "vault_stair", "pods", "growth", "hex_hall"})
            h.assertTrue(perZone.getOrDefault(zone, 0) >= 1, "no screen in " + zone + " (skipped " + skipped + ")");
        // The map room's own six screens read as the map room.
        int map = 0;
        for (int x = -35; x <= -5; x++) for (int z = -15; z <= 16; z++) {
            BlockPos w = frame.world(x, 4, z);
            if (level.getBlockState(w).is(ModBlocks.MONITOR.get()) && com.tmac2k.allclear.story.FacilityLife.zone(frame.local(w)).equals("map")) map++;
        }
        h.assertTrue(map >= 4, "only " + map + " map-room screens");
        // Every line a screen can show exists in the story's lang file.
        try (var in = AllClearGameTests.class.getResourceAsStream("/assets/allclear_story/lang/en_us.json")) {
            h.assertTrue(in != null, "story lang file not found");
            var lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            h.assertTrue(lang.has("message.allclear.terminal.dark"), "no NO SIGNAL line");
            for (var e : com.tmac2k.allclear.story.FacilityLife.LINES.entrySet())
                for (int n = 0; n < e.getValue(); n++) {
                    String key = com.tmac2k.allclear.story.FacilityLife.line(e.getKey(), n);
                    h.assertTrue(lang.has(key), "missing line " + key);
                }
        } catch (java.io.IOException ex) {
            throw new RuntimeException(ex);
        }
        // Pulses: the corridor's strips near the entry run in lines.
        var strips = com.tmac2k.allclear.story.FacilityLife.strips(level, frame.world(0, 1, -12));
        int runs = 0;
        for (BlockPos p : strips) if (com.tmac2k.allclear.story.FacilityLife.runFrom(level, p, true) != null) runs++;
        h.assertTrue(runs >= 10, "only " + runs + " of " + strips.size() + " strip cells can carry a pulse");
        h.succeed();
    }

    /** C7: a watching sentry follows you with its head (no alarm), and walks off its post once you hit it. */
    @GameTest(template = PLATFORM, batch = "sentry_watch", timeoutTicks = 500)
    public static void watchingSentryFollowsThenPatrolsWhenHit(GameTestHelper h) {
        // A clear floor: an earlier batch on this spot can leave blocks standing in it.
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 4; y++) h.setBlock(x, y, z, Blocks.AIR);
        FacsimileEntity s = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 6);
        s.setYRot(0F);
        s.setVariant(FacsimileEntity.Variant.ANDROID);
        s.setRole(FacsimileEntity.Role.SENTRY);
        s.setHome(s.blockPosition());
        s.setWatcher(true);
        BlockPos home = s.blockPosition();
        ServerPlayer p = player(h, 11.5, 1, 11.5);   // in watch range, outside the 6-block stare that rings (H1)
        java.util.List<Float> errors = new java.util.ArrayList<>();
        for (int t : new int[] {40, 55, 70}) {
            h.runAfterDelay(t, () -> {
                Vec3 to = p.getEyePosition().subtract(s.getEyePosition());
                float want = (float) (Math.atan2(to.z, to.x) * (180 / Math.PI)) - 90F;
                errors.add(Math.abs(net.minecraft.util.Mth.wrapDegrees(s.getYHeadRot() - want)));
            });
        }
        h.runAfterDelay(80, () -> {
            for (float e : errors) h.assertTrue(e < 15F, "head not following the player: off by " + errors);
            h.assertTrue(!s.isAlerted(), "alerted before anyone hit it");
            boolean hit = s.hurt(h.getLevel().damageSources().playerAttack(p), 1F);
            h.assertTrue(s.isAlerted(), "hitting a watching sentry didn't alert it (hurt " + hit + ", removed " + s.isRemoved() + ", hp " + s.getHealth() + ", invulnerable " + s.isInvulnerable() + ", watcher " + s.isWatcher() + ", role " + s.getRole() + ")");
            h.succeedWhen(() -> {
                h.assertTrue(s.blockPosition().distSqr(home) >= 4, "the alerted sentry is still at its post");
                removePlayer(h, p);
            });
        });
    }

    // ---------------------------------------------------------------- T4 pods and growth chambers

    @GameTest(template = PLATFORM, batch = "facility_wing", timeoutTicks = 400)
    public static void facilityHoldsTheCrewAndTheBlanks(GameTestHelper h) {
        var level = h.getLevel();
        var box = drawPiece(level, new com.tmac2k.allclear.worldgen.BuildPiece("facility_wing", new BlockPos(-12000, 0, 12000),
                net.minecraft.world.level.block.Rotation.NONE, 9L, 0, 7, -1, -25, 36, 13, 35));
        var area = net.minecraft.world.phys.AABB.of(box).inflate(1);
        var crew = level.getEntitiesOfClass(CrewEntity.class, area);
        h.assertTrue(crew.size() == 5, crew.size() + " crew in pods, expected 5");
        h.assertTrue(crew.stream().map(CrewEntity::getVariant).distinct().count() == 5, "the five crew aren't all different");
        h.assertTrue(crew.stream().allMatch(c -> c.getCrewState() == CrewEntity.State.CAPTIVE), "a crew member is awake");
        int blanks = level.getEntitiesOfClass(com.tmac2k.allclear.entity.BlankEntity.class, area).size();
        h.assertTrue(blanks >= 20, "only " + blanks + " blanks in the growth chambers");
        h.succeed();
    }

    // ---------------------------------------------------------------- T5 hex wall wave

    /** In the real hex hall, from the pad, phase 1 finds six reachable nodes on the wall. */
    @GameTest(template = PLATFORM, batch = "hexhall_fight", timeoutTicks = 100)
    public static void hexHallWallHasSixFightNodes(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos origin = new BlockPos(-14000, 0, 14000);
        drawPiece(level, new com.tmac2k.allclear.worldgen.BuildPiece("facility_halls", origin,
                net.minecraft.world.level.block.Rotation.NONE, 8L, 0, -35, -1, -15, 6, 29, 36));
        net.minecraft.server.level.ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos pad = origin.offset(0, 0, 32);
        p.teleportTo(pad.getX() + 0.5, pad.getY(), pad.getZ() + 0.5);
        try {
            if (!com.tmac2k.allclear.story.StewardFight.start(p)) {
                int n = 0, x0 = 1 << 30, x1 = -x0, y0 = x0, y1 = -x0, z0 = x0, z1 = -x0;
                for (BlockPos q : BlockPos.betweenClosed(origin.offset(-45, -2, -20), origin.offset(10, 30, 40)))
                    if (level.getBlockState(q).is(ModBlocks.STEWARD_HEX_NODE.get())) { n++; x0 = Math.min(x0, q.getX() - origin.getX()); x1 = Math.max(x1, q.getX() - origin.getX()); y0 = Math.min(y0, q.getY()); y1 = Math.max(y1, q.getY()); z0 = Math.min(z0, q.getZ() - origin.getZ()); z1 = Math.max(z1, q.getZ() - origin.getZ()); }
                String nb = "";
                for (BlockPos q : BlockPos.betweenClosed(origin.offset(-30, 0, 34), origin.offset(5, 5, 34)))
                    if (nb.isEmpty() && level.getBlockState(q).is(ModBlocks.STEWARD_HEX_NODE.get()) && (level.getBlockState(q.east()).is(Blocks.SEA_LANTERN) || level.getBlockState(q.west()).is(Blocks.SEA_LANTERN) || level.getBlockState(q.above()).is(Blocks.SEA_LANTERN))) {
                        nb = q.getX() - origin.getX() + "," + q.getY() + ":";
                        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) nb += " " + d + "=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(q.relative(d)).getBlock()).getPath();
                    }
                h.fail("no fight nodes from the pad; " + nb + " | " + n + " nodes in x " + x0 + ".." + x1 + " y " + y0 + ".." + y1 + " z " + z0 + ".." + z1 + "; pad block " + level.getBlockState(pad.below()) + " at " + pad);
            }
            var nodes = p.getPersistentData().getCompound("allclear_steward_fight").getList("nodes", net.minecraft.nbt.Tag.TAG_LONG);
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (int i = 0; i < nodes.size(); i++) {
                BlockPos n = BlockPos.of(((net.minecraft.nbt.LongTag) nodes.get(i)).getAsLong());
                h.assertTrue(seen.add(n.asLong()), "a node picked twice");
                h.assertTrue(n.getY() - pad.getY() <= com.tmac2k.allclear.story.StewardFight.MAX_UP, "node out of reach at " + n);
            }
            com.tmac2k.allclear.story.StewardFight.end(p);
            // Standing 7 up (on a ledge, a pillar, a mod's building) still finds the wall's reachable nodes.
            p.teleportTo(pad.getX() + 0.5, pad.getY() + 7, pad.getZ() - 5.5);
            h.assertTrue(com.tmac2k.allclear.story.StewardFight.start(p), "standing 7 up, no nodes found");
            var high = p.getPersistentData().getCompound("allclear_steward_fight").getList("nodes", net.minecraft.nbt.Tag.TAG_LONG);
            for (int i = 0; i < high.size(); i++) {
                BlockPos n = BlockPos.of(((net.minecraft.nbt.LongTag) high.get(i)).getAsLong());
                h.assertTrue(n.getY() - pad.getY() <= com.tmac2k.allclear.story.StewardFight.MAX_UP, "from up high, node out of reach at " + n);
            }
            h.assertTrue(seen.size() == com.tmac2k.allclear.story.StewardFight.NODES, "picked " + seen.size());
        } finally {
            com.tmac2k.allclear.story.StewardFight.end(p);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template = PLATFORM, timeoutTicks = 600)
    public static void hexWallLightsInAWaveThenFades(GameTestHelper h) {
        var node = ModBlocks.STEWARD_HEX_NODE.get().defaultBlockState();
        for (int x = 2; x <= 10; x++) for (int y = 1; y <= 5; y++) h.setBlock(x, y, 10, node);
        var lit = com.tmac2k.allclear.block.HexNodeBlock.LIT;
        h.setBlock(2, 1, 9, Blocks.REDSTONE_BLOCK);                   // like the plate, at one corner
        h.runAfterDelay(4, () -> h.assertFalse(h.getBlockState(new BlockPos(10, 5, 10)).getValue(lit),
                "the far corner lit at once: no wave"));
        h.runAfterDelay(80, () -> {
            for (int x = 2; x <= 10; x++) for (int y = 1; y <= 5; y++)
                h.assertTrue(h.getBlockState(new BlockPos(x, y, 10)).getValue(lit), "node " + x + "," + y + " never lit");
            h.setBlock(2, 1, 9, Blocks.AIR);
        });
        h.runAfterDelay(450, () -> {
            for (int x = 2; x <= 10; x++) for (int y = 1; y <= 5; y++)
                h.assertFalse(h.getBlockState(new BlockPos(x, y, 10)).getValue(lit), "node " + x + "," + y + " never faded");
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- Act 0 opening

    /**
     * An unfinished opening saved by an older build (a position in the 13-scene cut, no scene id) resumes at
     * the same scene in the 17-scene cut; finished players stay finished; the id survives a save.
     */
    @GameTest(template = PLATFORM, batch = "act0_migrate", timeoutTicks = 20)
    public static void act0PositionOnlySaveMigratesByStableSceneId(GameTestHelper h) {
        java.util.UUID watching = java.util.UUID.randomUUID(), finished = java.util.UUID.randomUUID();
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.CompoundTag intro = new net.minecraft.nbt.CompoundTag();
        intro.putBoolean("WorldEligible", true);
        net.minecraft.nbt.CompoundTag players = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.CompoundTag a = new net.minecraft.nbt.CompoundTag();
        a.putString("Status", "IN_PROGRESS");
        a.putInt("LastScene", 5);   // 06_the_recall in the old cut; history_breaking_point's slot is 4 now
        a.putInt("Starts", 1);
        players.put(watching.toString(), a);
        net.minecraft.nbt.CompoundTag b = new net.minecraft.nbt.CompoundTag();
        b.putString("Status", "COMPLETE");
        b.putInt("CompletionVersion", 1);
        b.putInt("Starts", 1);
        players.put(finished.toString(), b);
        intro.put("Players", players);
        old.put("Intro", intro);

        var registries = h.getLevel().registryAccess();
        AllClearState loaded = AllClearState.load(old, registries);
        h.assertTrue("06_the_recall".equals(loaded.intro().resumeSceneId(watching)),
                "old position 5 should resume at 06_the_recall, got " + loaded.intro().resumeSceneId(watching));
        h.assertTrue(loaded.intro().status(watching) == com.tmac2k.allclear.cinematic.IntroLedger.Status.IN_PROGRESS,
                "migration changed the status");
        h.assertTrue(loaded.intro().status(finished) == com.tmac2k.allclear.cinematic.IntroLedger.Status.COMPLETE,
                "a finished player was reset");
        h.assertFalse(loaded.intro().shouldAutoPlay(finished), "a finished player would see the revised cut again");
        h.assertTrue("".equals(loaded.intro().resumeSceneId(finished)), "completed record got a resume point");

        AllClearState again = AllClearState.load(loaded.save(new net.minecraft.nbt.CompoundTag(), registries), registries);
        h.assertTrue("06_the_recall".equals(again.intro().resumeSceneId(watching)), "scene id lost on save");
        h.succeed();
    }

    /**
     * The server side of the opening: joining can't start it for a client that can't play it, a
     * watching player takes no damage, only the current session's finish counts (once), and the
     * protection ends with it.
     */
    @GameTest(template = PLATFORM, batch = "act0", timeoutTicks = 160)
    public static void act0ProtectsWatcherAndRecordsFinishOnce(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        boolean wasEligible = state.intro().isWorldEligible();
        state.editIntro(i -> i.setWorldEligible(true));
        ServerPlayer p = player(h, 6.5, 1, 6.5);
        java.util.UUID id = p.getUUID();
        h.assertFalse(com.tmac2k.allclear.cinematic.Act0Server.isWatching(p),
                "a mock player (no Act 0 channel) must not get a session on login");
        h.assertTrue(state.intro().status(id) == com.tmac2k.allclear.cinematic.IntroLedger.Status.NOT_STARTED,
                "login without the channel changed the record");

        var start = com.tmac2k.allclear.cinematic.Act0Server.startSession(p);
        h.assertTrue(com.tmac2k.allclear.cinematic.Act0Server.isWatching(p), "no session after start");
        h.assertTrue(state.intro().status(id) == com.tmac2k.allclear.cinematic.IntroLedger.Status.IN_PROGRESS, "not in progress");
        h.assertTrue(com.tmac2k.allclear.cinematic.Act0Server.handleProgress(p,
                new com.tmac2k.allclear.network.Act0Network.Progress(start.session(), 4, "history_breaking_point")), "progress rejected");
        h.assertTrue(state.intro().resumeScene(id) == 4, "progress not kept for resume");
        h.assertTrue("history_breaking_point".equals(state.intro().resumeSceneId(id)), "scene id not kept for resume");
        h.assertFalse(com.tmac2k.allclear.cinematic.Act0Server.handleProgress(p,
                new com.tmac2k.allclear.network.Act0Network.Progress(start.session(), 5, "../bad id")), "malformed scene id accepted");

        // Wait out vanilla's spawn invulnerability so the damage checks mean something.
        h.runAfterDelay(70, () -> {
            float hp = p.getHealth();
            p.hurt(h.getLevel().damageSources().generic(), 5F);
            h.assertTrue(p.getHealth() == hp, "a watching player took damage");

            int skipped = com.tmac2k.allclear.cinematic.CinematicController.Outcome.SKIPPED.ordinal();
            int cancelled = com.tmac2k.allclear.cinematic.CinematicController.Outcome.CANCELLED.ordinal();
            h.assertFalse(com.tmac2k.allclear.cinematic.Act0Server.handleFinish(p,
                    new com.tmac2k.allclear.network.Act0Network.Finish(start.session() ^ 1, skipped, 4, 1)), "wrong session accepted");
            h.assertFalse(com.tmac2k.allclear.cinematic.Act0Server.handleFinish(p,
                    new com.tmac2k.allclear.network.Act0Network.Finish(start.session(), cancelled, 4, 1)), "cancel counted as a finish");
            h.assertFalse(com.tmac2k.allclear.cinematic.Act0Server.handleFinish(p,
                    new com.tmac2k.allclear.network.Act0Network.Finish(start.session(), 99, 4, 1)), "bad outcome accepted");
            h.assertTrue(com.tmac2k.allclear.cinematic.Act0Server.handleFinish(p,
                    new com.tmac2k.allclear.network.Act0Network.Finish(start.session(), skipped, 4, 1)), "finish rejected");
            h.assertFalse(com.tmac2k.allclear.cinematic.Act0Server.handleFinish(p,
                    new com.tmac2k.allclear.network.Act0Network.Finish(start.session(), skipped, 4, 1)), "duplicate finish accepted");

            var r = state.intro().record(id);
            h.assertTrue(r.status == com.tmac2k.allclear.cinematic.IntroLedger.Status.COMPLETE && r.skipped, "not recorded as skipped");
            h.assertFalse(state.intro().shouldAutoPlay(id), "would play again after finishing");
            h.assertFalse(com.tmac2k.allclear.cinematic.Act0Server.isWatching(p), "protection outlived the opening");
            p.hurt(h.getLevel().damageSources().generic(), 5F);
            h.assertTrue(p.getHealth() < hp, "still invulnerable after the opening");

            state.editIntro(i -> {
                i.reset(id);
                i.setWorldEligible(wasEligible);
            });
            removePlayer(h, p);
            h.succeed();
        });
    }

    // ---------------------------------------------------------------- 14 skiff fuel

    /**
     * 14.5: the skiff's thrusters are kept full by topping their tank up to capacity with what it holds (or
     * turpentine when empty). The pack's thrusters aren't loaded here, so a cauldron stands in for a tank:
     * empty, it fills to the brim; full, nothing more goes in.
     */
    @GameTest(template = PLATFORM, batch = "skiff_fuel")
    public static void skiffTanksTopUpToFull(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(4, 1, 4));
        h.getLevel().setBlockAndUpdate(at, Blocks.CAULDRON.defaultBlockState());
        int added = com.tmac2k.allclear.skiff.SkiffFuel.topUp(h.getLevel(), at, net.minecraft.world.level.material.Fluids.WATER);
        h.assertTrue(added == 1000, "an empty tank took " + added + " mB, not 1000");
        var state = h.getLevel().getBlockState(at);
        h.assertTrue(state.is(Blocks.WATER_CAULDRON) && state.getValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL) == 3,
                "the tank isn't full: " + state);
        int again = com.tmac2k.allclear.skiff.SkiffFuel.topUp(h.getLevel(), at, net.minecraft.world.level.material.Fluids.WATER);
        h.assertTrue(again == 0, "a full tank took " + again + " mB more");
        h.succeed();
    }
}
