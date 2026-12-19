package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.ForgottenEntity;
import com.tmac2k.allclear.flyer.KestrelEntity;
import com.tmac2k.allclear.forgotten.AircraftFuel;
import com.tmac2k.allclear.forgotten.ForgottenSpawner;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Forgotten (docs/forgotten-spec.md section 9): each behaviour on its own stone pad far from the others. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class ForgottenGameTests {
    private static final String PLATFORM = "platform";

    private ForgottenGameTests() {}

    /** A forceloaded stone pad (2*r+1 square) at base; returns the chunks to release. */
    private static List<ChunkPos> pad(ServerLevel level, BlockPos base, int r) {
        level.setDayTime(level.getDayTime() / 24000L * 24000L + 1000L);   // other batches leave it at midnight
        List<ChunkPos> forced = new ArrayList<>();
        for (int cx = (base.getX() - r) >> 4; cx <= (base.getX() + r) >> 4; cx++)
            for (int cz = (base.getZ() - r) >> 4; cz <= (base.getZ() + r) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
                forced.add(new ChunkPos(cx, cz));
            }
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                level.setBlock(base.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
                for (int y = 1; y <= 6; y++) level.setBlock(base.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        return forced;
    }

    /** A player 30 blocks north of the hut, looking away: near enough for them to dare, too far to spot them. */
    private static ServerPlayer nearbyPlayer(GameTestHelper h, BlockPos base) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() - 30 + 0.5, 180F, 0F);
        p.setInvulnerable(true);
        return p;
    }

    private static void release(ServerLevel level, List<ChunkPos> forced) {
        forced.forEach(c -> level.setChunkForced(c.x, c.z, false));
    }

    /** A full boiler, like the starter aircraft: what makes it worth stealing. */
    private static KestrelEntity fuelled(KestrelEntity k) {
        com.tmac2k.allclear.worldgen.design.StarterAircraft.fillFuel(k);
        return k;
    }

    private static ForgottenEntity forgotten(ServerLevel level, BlockPos at) {
        ForgottenEntity f = ModEntities.FORGOTTEN.get().create(level);
        f.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        f.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        f.setPersistenceRequired();
        level.addFreshEntity(f);
        return f;
    }

    /** A 5x5 stone hut (inside 3x3, 3 high, roofed) with a door on its south wall and a chest inside. */
    private static BlockPos hut(ServerLevel level, BlockPos c, boolean doorOpen, ItemStack... loot) {
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                for (int y = 1; y <= 4; y++) {
                    boolean wall = Math.abs(x) == 2 || Math.abs(z) == 2 || y == 4;
                    level.setBlock(c.offset(x, y, z), wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
        BlockPos door = c.offset(0, 1, 2);
        BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.OPEN, doorOpen);
        level.setBlock(door, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(door.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
        BlockPos chest = c.offset(0, 1, -1);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), 2);
        ChestBlockEntity be = (ChestBlockEntity) level.getBlockEntity(chest);
        for (int i = 0; i < loot.length; i++) be.setItem(i, loot[i]);
        return chest;
    }

    private static int count(ServerLevel level, BlockPos chest, net.minecraft.world.item.Item item) {
        ChestBlockEntity be = (ChestBlockEntity) level.getBlockEntity(chest);
        int n = 0;
        for (int i = 0; i < be.getContainerSize(); i++) if (be.getItem(i).is(item)) n += be.getItem(i).getCount();
        return n;
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 900)
    public static void forgottenCreepInThroughAnOpenDoorAndTakeSomething(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(21000, 120, 21000);
        var forced = pad(level, base, 34);
        BlockPos chest = hut(level, base, true, new ItemStack(Items.BREAD, 20), new ItemStack(Items.COBBLESTONE, 30));
        ServerPlayer p = nearbyPlayer(h, base);
        ForgottenEntity f = forgotten(level, base.offset(0, 1, 12));
        h.onEachTick(() -> {
            if (f.carrying()) {
                int left = count(level, chest, Items.BREAD) + count(level, chest, Items.COBBLESTONE);
                ItemStack held = f.getMainHandItem();
                boolean marked = level.getBlockEntity(chest).getPersistentData().contains(ForgottenEntity.ROBBED);
                p.discard();
                release(level, forced);
                h.assertTrue(marked, "the chest doesn't remember it was robbed");
                f.discard();
                h.assertTrue(held.getCount() <= 8, "took more than 8: " + held);
                h.assertTrue(left == 50 - held.getCount(), "the chest lost " + (50 - left) + " but it holds " + held);
                h.succeed();
            }
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 600)
    public static void aClosedDoorKeepsTheForgottenOut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(21200, 120, 21000);
        var forced = pad(level, base, 34);
        BlockPos chest = hut(level, base, false, new ItemStack(Items.BREAD, 20));
        ServerPlayer p = nearbyPlayer(h, base);
        ForgottenEntity f = forgotten(level, base.offset(0, 1, 12));
        h.runAfterDelay(500, () -> {
            int left = count(level, chest, Items.BREAD);
            boolean carrying = f.carrying();
            boolean alive = f.isAlive();
            p.discard();
            h.assertTrue(alive, "it left before it could try");
            release(level, forced);
            f.discard();
            h.assertTrue(left == 20 && !carrying, "a closed door didn't stop it: chest " + left + ", carrying " + carrying);
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 500)
    public static void theForgottenLeaveAllClearItemsAlone(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(21400, 120, 21000);
        var forced = pad(level, base, 20);
        BlockPos chest = hut(level, base, true, new ItemStack(ModItems.KESTREL.get()));
        ChestBlockEntity be = (ChestBlockEntity) level.getBlockEntity(chest);
        ItemStack named = new ItemStack(Items.BREAD, 3);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Mom's"));
        be.setItem(2, named);
        // Precious (enchanted) and not worth the trip (rotten flesh) either.
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 2);
        be.setItem(3, sword);
        be.setItem(4, new ItemStack(Items.ROTTEN_FLESH, 12));
        ServerPlayer p = nearbyPlayer(h, base);
        ForgottenEntity f = forgotten(level, base.offset(0, 1, 6));
        h.runAfterDelay(400, () -> {
            boolean carrying = f.carrying();
            boolean alive = f.isAlive();
            p.discard();
            h.assertTrue(alive, "it left before it could try");
            ItemStack held = f.getMainHandItem();
            release(level, forced);
            f.discard();
            h.assertTrue(!carrying, "took " + held + " (the Kestrel and named things are off limits)");
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 300)
    public static void theForgottenScatterFromAWatchingPlayer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(21600, 120, 21000);
        var forced = pad(level, base, 30);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() - 10 + 0.5, 0F, 0F);   // facing south (+z)
        List<ForgottenEntity> group = new ArrayList<>();
        for (int i = 0; i < 3; i++) group.add(forgotten(level, base.offset(i - 1, 1, 0)));
        h.runAfterDelay(80, () -> {
            StringBuilder report = new StringBuilder();
            List<Double> bearings = new ArrayList<>();
            boolean allRan = true;
            for (ForgottenEntity f : group) {
                double d = f.position().distanceTo(p.position());
                Vec3 off = f.position().subtract(Vec3.atBottomCenterOf(base.above()));
                bearings.add(Math.toDegrees(Math.atan2(off.x, off.z)));
                report.append(String.format(" [%s %.1f from the player, moved %.1f]", f.state(), d, off.horizontalDistance()));
                allRan &= f.state() == ForgottenEntity.State.SCATTER && d > 13;
            }
            double spread = 0;
            for (int i = 0; i < bearings.size(); i++)
                for (int j = i + 1; j < bearings.size(); j++)
                    spread = Math.max(spread, Math.abs(net.minecraft.util.Mth.wrapDegrees(bearings.get(i) - bearings.get(j))));
            AllClear.LOGGER.info("Forgotten scatter:" + report + String.format(" spread %.0f deg", spread));
            group.forEach(ForgottenEntity::discard);
            p.discard();
            release(level, forced);
            h.assertTrue(allRan, "they didn't all run:" + report);
            h.assertTrue(spread > 30, "they ran the same way (spread " + spread + "):" + report);
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 200)
    public static void aHitForgottenScreamsAndDropsWhatItTook(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(21800, 120, 21000);
        var forced = pad(level, base, 8);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() - 3 + 0.5, 0F, 0F);
        ForgottenEntity f = forgotten(level, base.above());
        f.giveStolen(new ItemStack(Items.IRON_INGOT, 5));
        // Wait for the freshly forceloaded chunk to take entities before the drop.
        long chunk = ChunkPos.asLong(base);
        int[] hitAt = {-1};
        h.onEachTick(() -> {
            if (hitAt[0] < 0 && level.areEntitiesLoaded(chunk) && level.getEntity(f.getId()) != null) {
                f.hurt(level.damageSources().playerAttack(p), 1F);
                hitAt[0] = (int) level.getGameTime();
            }
            if (hitAt[0] < 0 || level.getGameTime() < hitAt[0] + 5) return;
            var drops = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(base).inflate(16), e -> e.getItem().is(Items.IRON_INGOT));
            boolean carrying = f.carrying();
            f.discard();
            p.discard();
            drops.forEach(ItemEntity::discard);
            release(level, forced);
            h.assertTrue(!carrying, "still holding what it took");
            int total = drops.stream().mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(total == 5, "dropped " + total + " iron, not the 5 it took: " + drops.stream().map(e -> e.getItem().getCount() + " age " + e.getAge() + " at " + e.blockPosition()).toList() + " hit at tick " + hitAt[0] + " now " + level.getGameTime());
            h.succeed();
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 300)
    public static void aThiefLeavesInAFuelledKestrelAndItEndsUpInATown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(22000, 120, 21000);
        var forced = pad(level, base, 16);
        KestrelEntity k = new KestrelEntity(ModEntities.KESTREL.get(), level);
        k.moveTo(base.getX() + 6.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(fuelled(k));
        Vec3 start = k.position();
        ForgottenEntity f = forgotten(level, base.above());
        f.giveStolen(new ItemStack(Items.BREAD, 4));
        h.onEachTick(() -> {
            double moved = k.position().distanceTo(start);
            if (moved > 100) {
                boolean thiefGone = f.isRemoved();
                AllClear.LOGGER.info(String.format("Forgotten theft: the Kestrel was left %.0f blocks away at %s", moved, k.blockPosition()));
                BlockPos fire = null, barrel = null;
                for (BlockPos q : BlockPos.betweenClosed(k.blockPosition().offset(-12, -6, -12), k.blockPosition().offset(12, 6, 12))) {
                    if (level.getBlockState(q).is(Blocks.CAMPFIRE)) fire = q.immutable();
                    if (level.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity bb && !bb.isEmpty()) barrel = q.immutable();
                }
                h.assertTrue(level.getEntity(k.getUUID()) == k, "the Kestrel was lost when it was moved");
                h.assertTrue(fire != null, "no signal fire near the Kestrel");
                h.assertTrue(barrel != null && ((net.minecraft.world.Container) level.getBlockEntity(barrel)).countItem(Items.BREAD) == 4,
                        "no barrel with the 4 bread it stole");
                k.discard();
                release(level, forced);
                h.assertTrue(thiefGone, "the thief stayed with the Kestrel: " + f.state() + " riding " + f.getVehicle() + " at " + f.blockPosition() + " alive " + f.isAlive());
                h.succeed();
            }
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 260)
    public static void aKestrelWithAnEmptyBoilerIsLeftAlone(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(22200, 120, 21000);
        var forced = pad(level, base, 12);
        KestrelEntity k = new KestrelEntity(ModEntities.KESTREL.get(), level);
        k.moveTo(base.getX() + 4.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(k);
        ForgottenEntity f = forgotten(level, base.above());
        f.giveStolen(new ItemStack(Items.BREAD, 4));
        h.runAfterDelay(200, () -> {
            boolean thiefIn = k.hasPassenger(f);
            boolean moved = k.position().distanceTo(new Vec3(base.getX() + 4.5, base.getY() + 1, base.getZ() + 0.5)) > 2;
            ServerPlayer p = h.makeMockServerPlayerInLevel();
            p.moveTo(k.getX() + 1, k.getY(), k.getZ());
            boolean playerIn = p.startRiding(k);
            p.stopRiding();
            p.discard();
            f.discard();
            k.discard();
            release(level, forced);
            h.assertTrue(!thiefIn && !moved, "the thief took a Kestrel with no fuel");
            h.assertTrue(playerIn, "a player couldn't board an empty Kestrel");
            h.succeed();
        });
    }

    /** With a player watching from 40 blocks, the stolen Kestrel flies its scripted route: up off the pad. */
    @GameTest(template = PLATFORM, batch = "forgotten_flight", timeoutTicks = 600)
    public static void aWatchedTheftFliesTheKestrelAway(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(22400, 200, 21000);
        var forced = pad(level, base, 40);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(base.getX() - 18.5, base.getY() + 1, base.getZ() + 0.5, 90F, 0F);   // 22 blocks off, facing away (-x)
        KestrelEntity k = new KestrelEntity(ModEntities.KESTREL.get(), level);
        k.moveTo(base.getX() + 3.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(fuelled(k));
        double y0 = k.getY();
        ForgottenEntity f = forgotten(level, base.above());
        f.giveStolen(new ItemStack(Items.BREAD, 4));
        double[] top = {0};
        h.onEachTick(() -> {
            top[0] = Math.max(top[0], k.getY() - y0);
            if (top[0] > 5 || k.position().distanceTo(p.position()) > 90) {
                AllClear.LOGGER.info(String.format("Forgotten flight: climbed %.1f blocks, now %.0f from the player", top[0], k.position().distanceTo(p.position())));
                p.discard();
                f.discard();
                k.discard();
                release(level, forced);
                h.succeed();
            }
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 1000)
    public static void aThiefRowsOffInABoat(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(22600, 120, 23000);
        var forced = pad(level, base, 16);
        for (int x = 3; x <= 12; x++)
            for (int z = -4; z <= 4; z++) level.setBlock(base.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 2);
        Boat b = new Boat(EntityType.BOAT, level);
        b.moveTo(base.getX() + 6.5, base.getY() + 0.6, base.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(b);
        Vec3 start = b.position();
        ForgottenEntity f = forgotten(level, base.above().offset(-2, 0, 0));
        f.giveStolen(new ItemStack(Items.BREAD, 4));
        h.onEachTick(() -> {
            if (b.position().distanceTo(start) > 100) {
                b.discard();
                release(level, forced);
                h.succeed();
            }
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 1000)
    public static void aThiefRidesOffOnASaddledHorseButNotATiedOne(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(22800, 120, 22000);
        var forced = pad(level, base, 16);
        Horse tied = EntityType.HORSE.create(level);
        tied.moveTo(base.getX() + 3.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        tied.setTamed(true);
        tied.equipSaddle(new ItemStack(Items.SADDLE), null);
        level.addFreshEntity(tied);
        level.setBlock(base.offset(3, 1, 3), Blocks.OAK_FENCE.defaultBlockState(), 2);
        var knot = net.minecraft.world.entity.decoration.LeashFenceKnotEntity.getOrCreateKnot(level, base.offset(3, 1, 3));
        tied.setLeashedTo(knot, true);
        Horse loose = EntityType.HORSE.create(level);
        loose.moveTo(base.getX() - 8.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        loose.setTamed(true);
        loose.equipSaddle(new ItemStack(Items.SADDLE), null);
        level.addFreshEntity(loose);
        Vec3 start = loose.position();
        ForgottenEntity f = forgotten(level, base.above());
        f.giveStolen(new ItemStack(Items.BREAD, 4));
        h.onEachTick(() -> {
            if (tied.isVehicle()) h.fail("the thief rode off on a horse tied to a fence");
            if (loose.position().distanceTo(start) > 100) {
                loose.discard();
                tied.discard();
                knot.discard();
                release(level, forced);
                h.succeed();
            }
        });
    }

    /** A dog goes for a thief and makes it drop what it took, but the bite doesn't hurt it. */
    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 400)
    public static void aTamedDogChasesOffAThiefWithoutHurtingIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(23000, 120, 21000);
        var forced = pad(level, base, 12);
        Wolf wolf = EntityType.WOLF.create(level);
        wolf.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        wolf.setTame(true, true);
        level.addFreshEntity(wolf);
        ForgottenEntity f = forgotten(level, base.above().offset(6, 0, 0));
        f.giveStolen(new ItemStack(Items.BREAD, 3));
        boolean[] chased = {false};
        h.onEachTick(() -> {
            if (!chased[0] && wolf.getTarget() == f) {
                chased[0] = true;
                f.hurt(level.damageSources().mobAttack(wolf), 4F);   // the bite, without waiting for it to land
            }
            if (chased[0] && !f.carrying()) {
                float health = f.getHealth();
                boolean alive = f.isAlive();
                wolf.discard();
                f.discard();
                release(level, forced);
                h.assertTrue(alive && health >= f.getMaxHealth(), "the dog hurt it: " + health);
                h.succeed();
            }
        });
    }

    /**
     * A night raid (ForgottenSpawner.spawnRaid): the boarder walks in through the doorway to the spot inside, looks round,
     * finds nothing it can take there and runs; a circler stays out round the "wreck" without going in.
     */
    @GameTest(template = PLATFORM, batch = "forgotten_raid", timeoutTicks = 1200)
    public static void aNightRaiderBoardsTheShipAndRuns(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(25800, 120, 21000);
        var forced = pad(level, base, 26);
        level.setDayTime(level.getDayTime() / 24000L * 24000L + 14000L);
        // The "ship": a roofed 7 by 7 room with a doorway on its south side.
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++) {
                boolean wall = Math.abs(x) == 3 || Math.abs(z) == 3;
                for (int y = 1; y <= 3; y++)
                    if (wall && !(z == 3 && x == 0 && y <= 2)) level.setBlock(base.offset(x, y, z), Blocks.OAK_PLANKS.defaultBlockState(), 2);
                level.setBlock(base.offset(x, 4, z), Blocks.OAK_PLANKS.defaultBlockState(), 2);
            }
        BlockPos inside = base.above();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() - 24 + 0.5, 180F, 0F);   // north of it, facing away
        p.setInvulnerable(true);
        ForgottenEntity boarder = forgotten(level, base.above().offset(0, 0, 16));
        boarder.raid(base, inside, true);
        ForgottenEntity circler = forgotten(level, base.above().offset(14, 0, 8));
        circler.raid(base, inside, false);
        boolean[] seenAboard = {false};
        h.onEachTick(() -> {
            if (circler.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(inside)) < 2 * 2)
                h.fail("a circler went inside");
            if (boarder.aboard()) seenAboard[0] = true;
            if (seenAboard[0] && boarder.state() == ForgottenEntity.State.SCATTER && !boarder.raiding()) {
                h.assertTrue(circler.raiding(), "the circler gave up the raid with the boarder");
                boarder.discard();
                circler.discard();
                p.discard();
                release(level, forced);
                h.succeed();
            }
        });
    }

    /** At dusk a Restless goes for a Forgotten too: they're unturned people. */
    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 300)
    public static void aRestlessHuntsAForgottenAtDusk(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(23800, 120, 21000);
        var forced = pad(level, base, 12);
        level.setDayTime(level.getDayTime() / 24000L * 24000L + 12300L);
        var r = ModEntities.RESTLESS.get().create(level);
        r.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        r.setPersistenceRequired();
        level.addFreshEntity(r);
        ForgottenEntity f = forgotten(level, base.above().offset(8, 0, 0));
        h.onEachTick(() -> {
            if (r.getTarget() == f) {
                r.discard();
                f.discard();
                release(level, forced);
                h.succeed();
            }
        });
    }

    /** Every Restless and every Forgotten leaves rotten flesh, however it dies. */
    @GameTest(template = PLATFORM, batch = "forgotten")
    public static void restlessAndForgottenAlwaysDropRottenFlesh(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(23600, 120, 21000);
        var forced = pad(level, base, 4);
        var area = new net.minecraft.world.phys.AABB(base).inflate(8);
        h.runAfterDelay(20, () -> {   // the pad's chunks need a tick or two before entities there can be found
            String missing = null;
            for (EntityType<? extends net.minecraft.world.entity.Mob> type : List.of(ModEntities.RESTLESS.get(), ModEntities.FORGOTTEN.get()))
                for (int i = 0; i < 20 && missing == null; i++) {
                    var mob = type.create(level);
                    mob.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
                    level.addFreshEntity(mob);
                    mob.kill();
                    var drops = level.getEntitiesOfClass(ItemEntity.class, area);
                    if (drops.stream().noneMatch(d -> d.getItem().is(Items.ROTTEN_FLESH))) missing = type + " kill " + i + " dropped " + drops;
                    drops.forEach(ItemEntity::discard);
                    mob.discard();
                }
            release(level, forced);
            h.assertTrue(missing == null, "no rotten flesh: " + missing);
            h.succeed();
        });
    }

    /** What they take: plain everyday things; never the precious; a scrap of cloth where a stack was emptied. */
    @GameTest(template = PLATFORM, batch = "forgotten")
    public static void theForgottenTakeOnlyEverydayThingsAndLeaveACallingCard(GameTestHelper h) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 1);
        h.assertTrue(com.tmac2k.allclear.forgotten.ForgottenLoot.wontTake(sword), "would take an enchanted sword");
        h.assertTrue(com.tmac2k.allclear.forgotten.ForgottenLoot.wontTake(new ItemStack(Items.TOTEM_OF_UNDYING)), "would take a totem (rare)");
        h.assertTrue(!com.tmac2k.allclear.forgotten.ForgottenLoot.wontTake(new ItemStack(Items.IRON_PICKAXE)), "won't take a plain pickaxe");
        var junk = new net.minecraft.world.SimpleContainer(new ItemStack(Items.ROTTEN_FLESH, 20), new ItemStack(Items.COBBLESTONE, 64));
        h.assertTrue(!com.tmac2k.allclear.forgotten.ForgottenLoot.worthIt(junk), "a chest of rotten flesh and cobble lured them in");
        var food = new net.minecraft.world.SimpleContainer(new ItemStack(Items.BREAD, 5), ItemStack.EMPTY);
        ItemStack took = com.tmac2k.allclear.forgotten.ForgottenLoot.take(food, h.getLevel().random, 8);
        h.assertTrue(took.is(Items.BREAD) && took.getCount() == 5, "took " + took);
        h.assertTrue(food.getItem(0).is(ModItems.TORN_CLOTH.get()), "no scrap of cloth left: " + food.getItem(0));
        h.succeed();
    }

    /** Stepping out of a fuelled aircraft reminds a player to take the fuel out: three times, then never again. */
    @GameTest(template = PLATFORM, batch = "forgotten", timeoutTicks = 40)
    public static void leavingFuelAboardIsRemindedThreeTimes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        KestrelEntity k = new KestrelEntity(ModEntities.KESTREL.get(), level);
        k.moveTo(23400.5, 121, 21000.5, 0F, 0F);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        boolean beforeRadio = AircraftFuel.remind(p, fuelled(k));
        com.tmac2k.allclear.story.Story.award(p, "radio_called");
        KestrelEntity empty = new KestrelEntity(ModEntities.KESTREL.get(), level);
        boolean emptyTank = AircraftFuel.remind(p, empty);
        int given = 0;
        for (int i = 0; i < 5; i++) if (AircraftFuel.remind(p, k)) given++;
        p.discard();
        h.assertTrue(!beforeRadio || level.getDayTime() / 24000L >= 4, "reminded before the Forgotten can be around");
        h.assertTrue(!emptyTank, "reminded about an empty boiler");
        h.assertTrue(given == AircraftFuel.REMINDERS - (beforeRadio ? 1 : 0), "reminded " + given + " times");
        h.assertTrue(AircraftFuel.hasFuel(k) && !AircraftFuel.hasFuel(empty), "fuel check is wrong");
        h.succeed();
    }

    /** Engines spooling: a player at the door pulls the thief out, and it drops what it took. */
    @GameTest(template = PLATFORM, batch = "forgotten_flight", timeoutTicks = 300)
    public static void aPlayerAtTheDoorPullsTheThiefOutDuringSpoolUp(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(23600, 120, 21000);
        var forced = pad(level, base, 14);
        KestrelEntity k = new KestrelEntity(ModEntities.KESTREL.get(), level);
        k.moveTo(base.getX() + 6.5, base.getY() + 1, base.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(fuelled(k));
        Vec3 start = k.position();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.moveTo(base.getX() + 9.5, base.getY() + 1, base.getZ() + 0.5, 90F, 0F);
        p.setInvulnerable(true);
        ForgottenEntity f = forgotten(level, base.above());
        f.giveStolen(new ItemStack(Items.BREAD, 4));
        boolean[] boarded = {false};
        h.onEachTick(() -> {
            boarded[0] |= f.isPassenger();
            if (boarded[0] && !f.isPassenger()) {
                boolean carrying = f.carrying();
                double moved = k.position().distanceTo(start);
                p.discard();
                f.discard();
                k.discard();
                release(level, forced);
                h.assertTrue(!carrying, "pulled out but still holding the bread");
                h.assertTrue(moved < 3, "the Kestrel got away first: moved " + moved);
                h.succeed();
            }
        });
    }

    @GameTest(template = PLATFORM, batch = "forgotten")
    public static void theForgottenOnlyShowUpByDayAfterTheFirstNight(GameTestHelper h) {
        h.assertTrue(!ForgottenSpawner.timeAllows(6000), "they showed up on day one");
        h.assertTrue(ForgottenSpawner.timeAllows(24000 + 6000), "not on day two at noon");
        h.assertTrue(ForgottenSpawner.timeAllows(24000 + 12400), "not at dusk");
        h.assertTrue(!ForgottenSpawner.timeAllows(24000 + 18000), "they showed up at midnight");
        h.succeed();
    }
}
