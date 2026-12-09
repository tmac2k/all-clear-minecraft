package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.flyer.KestrelEntity;
import com.tmac2k.allclear.flyer.SurveyFlyerEntity;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.StructurePlacer;
import com.tmac2k.allclear.worldgen.design.ScoutLander;
import com.tmac2k.allclear.worldgen.design.StarterAircraft;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The two starter aircraft on the skiff's deck (docs/kestrel-plan.md). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class AirfieldGameTests {
    private static final String PLATFORM = "platform";

    private AirfieldGameTests() {}

    @GameTest(template = PLATFORM, batch = "airfield", timeoutTicks = 600)
    public static void bothAircraftOnTheDeck(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = new BlockPos(9000, 0, 9000);
        level.getChunk(at);
        var start = StructurePlacer.place(level, AllClear.id("crash_site"), at);
        h.assertTrue(start != null, "crash site failed to generate");
        h.assertTrue(start.getPieces().stream().noneMatch(p -> p instanceof BuildPiece bp && bp.design().equals("airfield")),
                "the Kestrel's strip is gone (owner, Dec 4) but an airfield piece was laid");
        BuildPiece deck = start.getPieces().stream().filter(p -> p instanceof BuildPiece bp && bp.design().equals("scout_lander"))
                .map(p -> (BuildPiece) p).findFirst().orElse(null);
        h.assertTrue(deck != null, "no skiff deck at the crash site");
        // Ruin clusters keep off the deck by working out the crash site's rotation again from the seed: it must match.
        var rot = com.tmac2k.allclear.worldgen.Layouts.crashRotation(level.getSeed(), new net.minecraft.world.level.ChunkPos(at));
        h.assertTrue(rot.getRotated(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90) == deck.rot(),
                "crashRotation gives " + rot + " but the deck turned " + deck.rot());

        // The Kestrel on the port side and the survey flyer on its pad, once each. Boilers empty, engines off, a box of coal by each.
        KestrelEntity kestrel = one(h, level, KestrelEntity.class, deck, ScoutLander.KESTREL_X, ScoutLander.KESTREL_Z);
        SurveyFlyerEntity flyer = one(h, level, SurveyFlyerEntity.class, deck, ScoutLander.FLYER_X + 0.5, ScoutLander.FLYER_Z + 0.5);
        empty(h, kestrel, "Kestrel");
        empty(h, flyer, "survey flyer");
        fuelBox(h, level, deck, ScoutLander.KESTREL_FUEL_X, ScoutLander.KESTREL_FUEL_Z, "Kestrel");
        fuelBox(h, level, deck, ScoutLander.FLYER_FUEL_X, ScoutLander.FLYER_FUEL_Z, "survey flyer");
        h.assertTrue(kestrel.getEnginePower() == 0, "the Kestrel's engine is running");
        h.assertTrue(Math.abs(kestrel.getY() - (deck.origin().getY() + ScoutLander.CRAFT_Y)) < 0.6, "the Kestrel isn't standing on the deck: y " + kestrel.getY());
        // Its takeoff lane down the deck is clear: nothing standing in the first 6 blocks over it, nose to the stern rim.
        int cz = (int) Math.floor(ScoutLander.KESTREL_Z);
        for (int x = (int) Math.floor(ScoutLander.KESTREL_X) - 3; x >= -24; x--)
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos p = deck.origin().offset(new BlockPos(x, ScoutLander.DECK, cz + dz).rotate(deck.rot()));
                if (level.getBlockState(p).isAir()) continue;   // past the deck's edge
                for (int y = 1; y <= 6; y++)
                    if (!level.getBlockState(p.above(y)).getCollisionShape(level, p.above(y)).isEmpty()) {
                        h.fail("the Kestrel's lane is blocked at local " + x + ", " + (cz + dz) + " y +" + y + ": " + level.getBlockState(p.above(y)));
                    }
            }
        h.succeed();
    }

    /** With the dev pack's config (vanilla fuels accepted) the best fuel per slot is a stack of coal blocks. */
    @GameTest(template = PLATFORM, batch = "airfield")
    public static void starterFuelIsCoalBlocks(GameTestHelper h) {
        h.assertTrue(StarterAircraft.bestFuel() == Items.COAL_BLOCK, "starter fuel is " + StarterAircraft.bestFuel());
        h.succeed();
    }

    /**
     * Flight check (spec p.11: liftoff within 100 blocks, full stop within 120). Armour stands fly the craft (see
     * {@link Pilot}) side by side on a long forceloaded stone strip in the sky, all at full throttle: Kestrels with
     * no pitch input and pulling up each way from 30 blocks, the stock biplane the same way for comparison, and a
     * Kestrel that accelerates to 60 blocks on the ground, then cuts the throttle and brakes to a stop.
     */
    @GameTest(template = PLATFORM, batch = "airfield_flight", timeoutTicks = 1800)
    public static void kestrelTakesOffAndStopsOnTheRunway(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(15000, 250, 15000);
        java.util.List<net.minecraft.world.level.ChunkPos> forced = new java.util.ArrayList<>();
        for (int cx = (base.getX() - 40) >> 4; cx <= (base.getX() + 40) >> 4; cx++)
            for (int cz = (base.getZ() - 24) >> 4; cz <= (base.getZ() + 420) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
                forced.add(new net.minecraft.world.level.ChunkPos(cx, cz));
            }
        for (int x = -38; x <= 38; x++)
            for (int z = -12; z <= 420; z++) level.setBlock(base.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
        // {name, craft (0 Kestrel, 1 biplane), pitch input from 30 blocks}
        Object[][] runs = {{"Kestrel, no pull-up", 0, 0f}, {"Kestrel, pitch +1", 0, 1f}, {"Kestrel, pitch -1", 0, -1f},
                {"biplane, no pull-up", 1, 0f}, {"biplane, pitch +1", 1, 1f}, {"biplane, pitch -1", 1, -1f}};
        java.util.List<net.minecraft.world.entity.Entity> crafts = new java.util.ArrayList<>();
        for (int i = 0; i < runs.length; i++) crafts.add(craftAt(level, base.offset(-35 + 10 * i, 1, 0), (int) runs[i][1]));
        var stop = craftAt(level, base.offset(35, 1, 0), 0);
        double y0 = stop.getY(), z0 = stop.getZ();
        double[] liftoff = new double[runs.length], top = new double[runs.length];
        java.util.Arrays.fill(liftoff, -1);
        double[] brakeAt = {-1}, stopped = {-1};
        int[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            boolean allDone = true;
            for (int i = 0; i < runs.length; i++) {
                var c = crafts.get(i);
                double d = c.getZ() - z0;
                ((Pilot) c).inputs(1, d >= 30 && liftoff[i] < 0 ? (float) runs[i][2] : 0);
                top[i] = Math.max(top[i], c.getDeltaMovement().horizontalDistance());
                if (liftoff[i] < 0 && c.getY() > y0 + 1.0) liftoff[i] = d;
                allDone &= liftoff[i] >= 0 || d > 400;
            }
            double ds = stop.getZ() - z0;
            if (brakeAt[0] < 0 && ds >= 60) brakeAt[0] = ds;
            ((Pilot) stop).inputs(brakeAt[0] < 0 ? 1 : -1, 0);
            if (brakeAt[0] >= 0 && stopped[0] < 0 && stop.getDeltaMovement().horizontalDistance() < 0.01) stopped[0] = ds - brakeAt[0];
            allDone &= stopped[0] >= 0 || ds > 400;
            if (allDone || tick[0] > 1600) {
                StringBuilder report = new StringBuilder("Flight check:");
                for (int i = 0; i < runs.length; i++)
                    report.append(String.format(" [%s: liftoff %.1f blocks, top ground speed %.2f b/t]", runs[i][0], liftoff[i], top[i]));
                report.append(String.format(" [Kestrel braking from %.1f blocks: stopped in %.1f blocks] %d ticks", brakeAt[0], stopped[0], tick[0]));
                AllClear.LOGGER.info(report.toString());
                forced.forEach(c -> level.setChunkForced(c.x, c.z, false));
                crafts.forEach(net.minecraft.world.entity.Entity::discard);
                stop.discard();
                // Pulling back is pitch -1 (the biplane lifts sooner that way).
                h.assertTrue(liftoff[2] >= 0 && liftoff[2] <= 100, "the Kestrel doesn't lift off within 100 blocks when pulled up: " + report);
                h.assertTrue(stopped[0] >= 0 && stopped[0] <= 120, "the Kestrel doesn't stop within 120 blocks: " + report);
                h.succeed();
            }
        });
    }

    /**
     * Landing thrusters: a Kestrel and a stock biplane, engines off, dropped from 40 blocks onto a stone pad. IA turns
     * any touchdown faster than about 0.05 blocks a tick (plus gravity) into collision damage, so the Kestrel must
     * touch down under 0.09; the biplane's touchdown speed is logged for comparison.
     */
    @GameTest(template = PLATFORM, batch = "airfield_landing", timeoutTicks = 600)
    public static void stalledKestrelTouchesDownSoftly(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(15496, 150, 15496);   // middle of a chunk: both crafts tick in the forced one
        level.getChunk(base);
        level.setChunkForced(base.getX() >> 4, base.getZ() >> 4, true);
        for (int x = -8; x <= 8; x++)
            for (int z = -8; z <= 8; z++) level.setBlock(base.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
        var kestrel = craftAt(level, base.offset(-4, 41, 0), 0);
        var biplane = craftAt(level, base.offset(4, 41, 0), 1);
        double[] last = new double[2], touchdown = {-1, -1}, fastest = new double[2];
        int[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            var crafts = java.util.List.of(kestrel, biplane);
            for (int i = 0; i < 2; i++) {
                var c = crafts.get(i);
                if (touchdown[i] < 0 && c.onGround()) touchdown[i] = last[i];
                last[i] = -c.getDeltaMovement().y;
                fastest[i] = Math.max(fastest[i], last[i]);
            }
            if ((touchdown[0] >= 0 && touchdown[1] >= 0) || tick[0] > 500) {
                String report = String.format("Landing check: Kestrel touched down at %.3f b/t (fastest fall %.3f), biplane at %.3f b/t (fastest %.3f), %d ticks",
                        touchdown[0], fastest[0], touchdown[1], fastest[1], tick[0]);
                AllClear.LOGGER.info(report);
                level.setChunkForced(base.getX() >> 4, base.getZ() >> 4, false);
                kestrel.discard();
                biplane.discard();
                h.assertTrue(touchdown[0] >= 0, "the Kestrel never landed: " + report);
                h.assertTrue(touchdown[0] < 0.09, "the Kestrel lands hard enough to take collision damage: " + report);
                h.succeed();
            }
        });
    }

    /**
     * A craft the test can fly. IA zeroes a non-player pilot's inputs every tick (its tickPilot) before the
     * controller reads them, so the test's inputs are applied inside the controller instead, like a held key.
     */
    interface Pilot {
        void inputs(float throttle, float pitch);
    }

    static final class FlownKestrel extends KestrelEntity implements Pilot {
        private float throttle, pitch;

        FlownKestrel(ServerLevel level) {
            super(com.tmac2k.allclear.registry.ModEntities.KESTREL.get(), level);
        }

        @Override
        public void inputs(float throttle, float pitch) {
            this.throttle = throttle;
            this.pitch = pitch;
        }

        @Override
        protected void updateController() {
            setInputs(0, throttle, pitch);
            super.updateController();
        }
    }

    static final class FlownBiplane extends immersive_aircraft.entity.BiplaneEntity implements Pilot {
        private float throttle, pitch;

        @SuppressWarnings("unchecked")
        FlownBiplane(ServerLevel level) {
            super((net.minecraft.world.entity.EntityType<? extends immersive_aircraft.entity.AircraftEntity>)
                    net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("immersive_aircraft:biplane")), level);
        }

        @Override
        public void inputs(float throttle, float pitch) {
            this.throttle = throttle;
            this.pitch = pitch;
        }

        @Override
        protected void updateController() {
            setInputs(0, throttle, pitch);
            super.updateController();
        }
    }

    private static net.minecraft.world.entity.Entity craftAt(ServerLevel level, BlockPos at, int kind) {
        InventoryVehicleEntity k = kind == 0 ? new FlownKestrel(level) : new FlownBiplane(level);
        k.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        StarterAircraft.fillFuel(k);
        level.addFreshEntity(k);
        var pilot = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
        pilot.moveTo(k.position());
        level.addFreshEntity(pilot);
        pilot.startRiding(k, true);
        return k;
    }


    /** A seated passenger's eye sits inside the canopy: above the cabin floor, below the roof glass (model units 8 and 31). */
    @GameTest(template = PLATFORM, batch = "airfield")
    public static void kestrelPilotEyeIsInsideTheCanopy(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        KestrelEntity k = new KestrelEntity(com.tmac2k.allclear.registry.ModEntities.KESTREL.get(), level);
        k.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(k);
        var husk = net.minecraft.world.entity.EntityType.HUSK.create(level);
        husk.moveTo(k.position());
        level.addFreshEntity(husk);
        h.assertTrue(husk.startRiding(k, true), "a husk can't board the Kestrel");
        k.positionRider(husk);
        double eye = (husk.getEyeY() - k.getY()) * 16, head = (husk.getY() + husk.getBbHeight() - k.getY()) * 16;
        AllClear.LOGGER.info(String.format("Kestrel seat: rider feet %.1f, eye %.1f, head top %.1f model units above the skids", (husk.getY() - k.getY()) * 16, eye, head));
        h.assertTrue(eye > 14 && eye < 30, String.format("pilot eye at %.1f model units, outside the canopy (14..30)", eye));
        husk.discard(); k.discard();
        h.succeed();
    }

    /**
     * The hitboxes cover the model's extremities, so the player can click (board, open, break) any part of it:
     * points in model blocks (+x is the pilot's left, +z the nose) on the prong tips, wingtips, pod rears, fin
     * tops and the canopy roof, each inside one of the craft's shapes. IA centres each box on its descriptor's y.
     */
    @GameTest(template = PLATFORM, batch = "airfield")
    public static void kestrelHitboxesCoverTheModel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        KestrelEntity k = new KestrelEntity(com.tmac2k.allclear.registry.ModEntities.KESTREL.get(), level);
        k.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(k);
        double[][] points = {{0.5, 0.6, 2.6}, {2.35, 0.65, -1.4}, {0.9, 0.6, -2.6}, {0.85, 2.05, -2.3},
                {0, 1.9, 0.0}, {0, 0.6, -2.6}, {1.1, 0.6, 0.3}, {0, 1.2, 0.9}, {1.6, 0.65, -1.0}};
        var shapes = k.getShapes();
        StringBuilder missed = new StringBuilder();
        for (double[] p : points)
            for (int side : new int[]{1, -1}) {
                Vec3 world = k.position().add(side * p[0], p[1], p[2]);
                if (shapes.stream().noneMatch(b -> b.contains(world)))
                    missed.append(String.format(" (%.2f, %.2f, %.2f)", side * p[0], p[1], p[2]));
            }
        k.discard();
        h.assertTrue(missed.isEmpty(), "no Kestrel hitbox covers model points" + missed + " of " + shapes.size() + " boxes");
        h.succeed();
    }

    /**
     * Collision: a Kestrel at full throttle on the ground runs into a three-block wall 20 blocks ahead and stops
     * against it rather than passing through.
     */
    @GameTest(template = PLATFORM, batch = "airfield_flight", timeoutTicks = 600)
    public static void kestrelStopsAgainstAWall(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = new BlockPos(16000, 250, 16000);
        java.util.List<net.minecraft.world.level.ChunkPos> forced = new java.util.ArrayList<>();
        for (int cx = (base.getX() - 8) >> 4; cx <= (base.getX() + 8) >> 4; cx++)
            for (int cz = (base.getZ() - 8) >> 4; cz <= (base.getZ() + 40) >> 4; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
                forced.add(new net.minecraft.world.level.ChunkPos(cx, cz));
            }
        int wallZ = 20;
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 30; z++) level.setBlock(base.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
            for (int y = 1; y <= 3; y++) level.setBlock(base.offset(x, y, wallZ), Blocks.STONE.defaultBlockState(), 2);
        }
        var craft = craftAt(level, base.offset(0, 1, 0), 0);
        double[] maxFront = {-1e9}, impact = {0};
        int[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            ((Pilot) craft).inputs(1, 0);
            maxFront[0] = Math.max(maxFront[0], craft.getBoundingBox().maxZ);
            impact[0] = Math.max(impact[0], craft.getDeltaMovement().horizontalDistance());
            if (tick[0] == 400) {
                double wall = base.getZ() + wallZ;
                AllClear.LOGGER.info(String.format("Wall check: front reached %.2f (wall face %.0f), top speed %.2f b/t, alive %s",
                        maxFront[0], wall, impact[0], craft.isAlive()));
                boolean through = craft.getZ() > wall || maxFront[0] > wall + 0.01;
                craft.discard();
                forced.forEach(c -> level.setChunkForced(c.x, c.z, false));
                h.assertTrue(!through, "the Kestrel went into or through the wall: front reached " + maxFront[0] + " vs face " + wall);
                h.succeed();
            }
        });
    }

    /**
     * Saving and loading: a Kestrel written to NBT and read back (what a chunk save and reload does) keeps its
     * type, facing, health and full boiler, and comes back as one entity, not two.
     */
    @GameTest(template = PLATFORM, batch = "airfield")
    public static void kestrelSurvivesSaveAndReload(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
        KestrelEntity k = new KestrelEntity(com.tmac2k.allclear.registry.ModEntities.KESTREL.get(), level);
        k.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90F, 0F);
        StarterAircraft.fillFuel(k);
        level.addFreshEntity(k);
        var tag = new net.minecraft.nbt.CompoundTag();
        h.assertTrue(k.save(tag), "the Kestrel won't save");
        float health = k.getHealth();
        k.discard();
        var back = net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, level, e -> e);
        h.assertTrue(back instanceof KestrelEntity, "reloaded as " + back);
        KestrelEntity r = (KestrelEntity) back;
        level.addFreshEntity(r);
        h.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(r.getYRot() - 90F)) < 0.5F, "facing lost: " + r.getYRot());
        h.assertTrue(Math.abs(r.getHealth() - health) < 1e-3, "health " + r.getHealth() + " vs " + health);
        full(h, r, "the reloaded Kestrel");
        int count = level.getEntitiesOfClass(KestrelEntity.class, new AABB(at).inflate(8)).size();
        r.discard();
        h.assertTrue(count == 1, count + " Kestrels after the reload, expected 1");
        h.succeed();
    }

    private static <E extends InventoryVehicleEntity> E one(GameTestHelper h, ServerLevel level, Class<E> type, BuildPiece strip, double lx, double lz) {
        Vec3 local = new Vec3(lx, 0, lz);
        BlockPos block = strip.origin().offset(BlockPos.containing(local).rotate(strip.rot()));
        AABB around = new AABB(block).inflate(4, 4, 4);
        var found = level.getEntitiesOfClass(type, around);
        var all = level.getEntitiesOfClass(type, new AABB(strip.origin()).inflate(200, 80, 200));
        h.assertTrue(found.size() == 1, found.size() + " " + type.getSimpleName() + " on its bay (expected 1); " + all.size() + " nearby");
        h.assertTrue(all.size() == 1, all.size() + " " + type.getSimpleName() + " at the crash site, expected 1");
        return found.get(0);
    }

    private static void empty(GameTestHelper h, InventoryVehicleEntity v, String name) {
        for (var s : v.getInventoryDescription().getSlots(VehicleInventoryDescription.BOILER))
            h.assertTrue(v.getInventory().getItem(s.index()).isEmpty(), name + "'s boiler holds " + v.getInventory().getItem(s.index()) + ", expected empty");
    }

    /** A shulker box full of coal at its spot on the deck, and the Forgotten won't rummage in it. */
    private static void fuelBox(GameTestHelper h, ServerLevel level, BuildPiece deck, int lx, int lz, String name) {
        BlockPos p = deck.origin().offset(new BlockPos(lx, ScoutLander.CRAFT_Y, lz).rotate(deck.rot()));
        var be = level.getBlockEntity(p);
        h.assertTrue(be instanceof net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity, "no fuel box for the " + name + " at " + p + ": " + level.getBlockState(p));
        var box = (net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity) be;
        h.assertTrue(box.countItem(net.minecraft.world.item.Items.COAL) == 64 * StarterAircraft.FUEL_BOX_STACKS, "the " + name + "'s fuel box holds " + box.countItem(net.minecraft.world.item.Items.COAL) + " coal");
        h.assertTrue(com.tmac2k.allclear.forgotten.ForgottenLoot.container(level, p) == null, "the Forgotten would rummage in the " + name + "'s fuel box");
    }

    private static void full(GameTestHelper h, InventoryVehicleEntity v, String name) {
        var slots = v.getInventoryDescription().getSlots(VehicleInventoryDescription.BOILER);
        h.assertTrue(!slots.isEmpty(), name + " has no boiler slot");
        for (var s : slots) {
            var stack = v.getInventory().getItem(s.index());
            h.assertTrue(stack.getItem() == StarterAircraft.bestFuel() && stack.getCount() == stack.getMaxStackSize(),
                    name + "'s boiler holds " + stack + ", expected a full stack of " + StarterAircraft.bestFuel());
        }
    }
}
