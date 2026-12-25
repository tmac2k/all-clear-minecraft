package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RelayBreakerBlock;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.StewardCoreEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.story.Endings;
import com.tmac2k.allclear.story.Monolith;
import com.tmac2k.allclear.story.Monolith.State;
import com.tmac2k.allclear.story.Monolith.Vault;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.worldgen.BuildPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** STEWARD v3, the Directive Monolith (docs/steward-build-spec.md section 9): the loop, the caps, the reset, both endings, attacks. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class MonolithGameTests {
    private static final String PLATFORM = "platform";

    private MonolithGameTests() {}

    /** A real vault piece, drawn far from everything, with the arena laid in and the tower on it. */
    private static StewardCoreEntity arena(GameTestHelper h, int x, Rotation rot) {
        ServerLevel level = h.getLevel();
        Vault v = new Vault(new BlockPos(x, 0, 16000), rot);
        BuildPiece piece = new BuildPiece("facility_vaults", v.origin(), rot, 7L, 0, -31, -51, -31, 31, 3, 31);
        BoundingBox box = piece.getBoundingBox();
        ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                .forEach(c -> piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                        new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()),
                        c, piece.origin()));
        for (var old : level.getEntitiesOfClass(StewardCoreEntity.class, v.box())) old.discard();
        Monolith.dress(level, v);
        return Monolith.spawnCore(level, v);
    }

    /** A survival player standing at local (x, h, z) in the core's vault. */
    private static ServerPlayer at(GameTestHelper h, StewardCoreEntity c, int x, int hh, int z, boolean invulnerable) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().invulnerable = invulnerable;
        move(p, new Vault(c.origin, c.rot), x, hh, z);
        return p;
    }

    private static void move(ServerPlayer p, Vault v, int x, int hh, int z) {
        BlockPos w = v.world(x, hh, z);
        p.moveTo(w.getX() + 0.5, w.getY(), w.getZ() + 0.5, 0F, 0F);
    }

    private static void faceAt(StewardCoreEntity c, ServerPlayer p) {
        c.setYRot(Monolith.yaw(p.position().subtract(c.position())));
    }

    private static void done(GameTestHelper h, StewardCoreEntity c, ServerPlayer... players) {
        for (ServerPlayer p : players) {
            Endings.abortDefence(p);
            h.getLevel().getServer().getPlayerList().remove(p);
        }
        Monolith.abort(c);
        for (var f : h.getLevel().getEntitiesOfClass(FacsimileEntity.class, c.getBoundingBox().inflate(40))) f.discard();
        c.discard();
    }

    /** Two minutes on, with the player kept alive through what STEWARD throws: longer than any of the old clocks. */
    private static void later(StewardCoreEntity c, ServerPlayer p) {
        for (int i = 0; i < 2400; i++) {
            p.setHealth(p.getMaxHealth());
            Monolith.tick(c);
        }
    }

    /** One full cycle: wake, relays, window; the window shuts at its share of health (15%, six hits, the last one partial); outsiders can't hurt it. */
    @GameTest(template = PLATFORM, batch = "monolith_cycle", timeoutTicks = 100)
    public static void monolithCycleAndWindowCaps(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 16000, Rotation.CLOCKWISE_90);
        ServerPlayer p = at(h, c, 0, 2, -12, true);
        ServerPlayer out = h.makeMockServerPlayerInLevel();
        try {
            h.assertTrue(h.getLevel().getBlockState(Monolith.breaker(c, 2)).is(ModBlocks.RELAY_BREAKER.get()), "the NW breaker is in place");
            h.assertTrue(h.getLevel().getBlockState(Monolith.socket(c)).is(ModBlocks.STEWARD_SOCKET.get()), "the socket is in place");
            Monolith.start(c, p, "destroy", 1);
            Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.INIT, "it wakes when its owner is in the vault, not " + Monolith.state(c));
            Monolith.testState(c, State.DISCONNECT);
            for (int i = 0; i < 4; i++)
                h.assertTrue(h.getLevel().getBlockState(Monolith.breaker(c, i)).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.OPEN, "breaker " + i + " opens");
            faceAt(c, p);
            h.assertFalse(c.hurt(p.damageSources().playerAttack(p), 10F), "shielded in the disconnect step");
            h.assertTrue(Monolith.strikeBreaker(p, Monolith.breaker(c, 0), false), "breaker 0 trips");
            // No clock: a long while later the other three are still open.
            later(c, p);
            h.assertTrue(Monolith.state(c) == State.DISCONNECT, "the relays wait to be cut, not " + Monolith.state(c));
            h.assertTrue(h.getLevel().getBlockState(Monolith.breaker(c, 0)).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.TRIPPED, "the cut relay stays cut");
            for (int i = 1; i < 4; i++) h.assertTrue(Monolith.strikeBreaker(p, Monolith.breaker(c, i), i % 2 == 1), "breaker " + i + " trips");
            h.assertTrue(Monolith.state(c) == State.WINDOW, "four relays off open the core, not " + Monolith.state(c));
            later(c, p);
            h.assertTrue(Monolith.state(c) == State.WINDOW, "the core stays open until it is hit, not " + Monolith.state(c));
            float max = c.maxHealth;
            // From behind: shielded.
            c.setYRot(c.getYRot() + 180F);
            h.assertFalse(c.hurt(p.damageSources().playerAttack(p), 10F), "the back of the tower is armoured");
            faceAt(c, p);
            // An outsider (not in the vault) does nothing.
            out.moveTo(c.getX(), c.getY() + 80, c.getZ());
            h.assertFalse(c.hurt(out.damageSources().playerAttack(out), 10F), "damage from outside the vault is ignored");
            Monolith.rest(c);
            h.assertTrue(c.hurt(p.damageSources().playerAttack(p), 50F), "the first hit counts");
            h.assertTrue(Math.abs(c.health - (max - Monolith.HIT_CAP)) < 0.01F, "each hit is capped at 12: " + c.health + " of " + max);
            for (int i = 1; i < 6; i++) {
                Monolith.rest(c);
                h.assertTrue(c.hurt(p.damageSources().playerAttack(p), 50F), "hit " + i + " counts");
            }
            h.assertTrue(Math.abs(c.health - max * (1F - Monolith.WINDOW_SHARE)) < 0.01F, "a window takes its share and no more: " + c.health + " of " + max);
            h.assertTrue(Monolith.state(c) == State.CLOSE, "the window shuts at its share, not " + Monolith.state(c));
            h.assertTrue(Monolith.phase(c) == 1 || Monolith.phase(c) == 2, "still early in the fight");
        } finally {
            done(h, c, p, out);
        }
        h.succeed();
    }

    /** Leaving or dying pauses the fight and puts health back to the top of the phase; coming back wakes it. */
    @GameTest(template = PLATFORM, batch = "monolith_reset", timeoutTicks = 100)
    public static void monolithPausesAndResetsThePhase(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 16200, Rotation.NONE);
        ServerPlayer p = at(h, c, 6, 1, -14, true);
        try {
            Monolith.start(c, p, "destroy", 1);
            Monolith.tick(c);
            Monolith.testState(c, State.WINDOW);
            c.health = c.maxHealth * 0.6F;
            p.moveTo(c.getX(), c.getY() + 80, c.getZ());
            Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.PAUSED, "out of the vault, it pauses: " + Monolith.state(c));
            h.assertTrue(Math.abs(c.health - c.maxHealth * 0.75F) < 0.01F, "health back to the top of Adaptation: " + c.health);
            h.assertTrue(c.armour() == 0F, "the armour shuts");
            move(p, new Vault(c.origin, c.rot), 6, 1, -14);
            Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.INIT, "back in the vault, it wakes again: " + Monolith.state(c));
        } finally {
            done(h, c, p);
        }
        h.succeed();
    }

    /**
     * The lock holds against what the player events miss (review r4): poured fluids, dispensers and machines (a raw
     * setBlock), drops from a refused break, pistons. Same-block state changes and the fight's own edits still pass.
     */
    @GameTest(template = PLATFORM, batch = "monolith_lock", timeoutTicks = 60)
    public static void vaultHoldsAgainstMachines(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 17600, Rotation.COUNTERCLOCKWISE_90);
        ServerLevel level = h.getLevel();
        Vault v = new Vault(c.origin, c.rot);
        BlockPos floor = v.world(6, 0, -14), air = v.world(6, 1, -14), above = v.world(6, 2, -14);
        try {
            var floorState = level.getBlockState(floor);
            h.assertFalse(floorState.isAir(), "the floor is there: " + floorState);
            h.assertTrue(level.getBlockState(air).isAir() && level.getBlockState(above).isAir(), "open air over the floor");
            h.assertFalse(level.setBlock(air, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 11), "no water poured in");
            h.assertTrue(level.getBlockState(air).isAir(), "still air after the pour");
            h.assertFalse(level.setBlock(floor, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3), "no machine digs the floor");
            h.assertFalse(level.destroyBlock(floor, true), "no destroyBlock either");
            h.assertTrue(level.getBlockState(floor) == floorState, "the floor stands");
            net.minecraft.world.level.block.Block.dropResources(floorState, level, floor);
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(floor).inflate(2)).isEmpty(),
                    "a refused break drops nothing");
            BlockPos b = Monolith.breaker(c, 0);
            h.assertTrue(level.setBlock(b, level.getBlockState(b).setValue(RelayBreakerBlock.STATE, RelayBreakerBlock.State.OPEN), 3), "a state change on the same block passes");
            // A piston in the vault (laid by the fight's own hand) can't move anything.
            h.assertTrue(Monolith.put(level, air, net.minecraft.world.level.block.Blocks.PISTON.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, net.minecraft.core.Direction.UP), 3), "our own edits pass");
            Monolith.put(level, above, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            var push = new net.neoforged.neoforge.event.level.PistonEvent.Pre(level, air, net.minecraft.core.Direction.UP,
                    net.neoforged.neoforge.event.level.PistonEvent.PistonMoveType.EXTEND);
            h.assertTrue(net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(push).isCanceled(), "the piston is refused");
            Monolith.put(level, air, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            Monolith.put(level, above, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        } finally {
            done(h, c);
        }
        h.succeed();
    }

    /** A respawn by someone in no fight does nothing (an older build threw on every respawn in the game). */
    @GameTest(template = PLATFORM, batch = "monolith_respawn", timeoutTicks = 40)
    public static void respawnOutsideAFightIsQuiet(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        try {
            h.assertFalse(Monolith.respawned(p), "nobody in a fight: not sent anywhere");
        } finally {
            h.getLevel().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** Armour counts against STEWARD, but never takes more than 60% off (review r3: one enchantment decided the fight). */
    @GameTest(template = PLATFORM, batch = "monolith_armour", timeoutTicks = 140)
    public static void armourHasAFloor(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().invulnerable = false;
        // Full diamond, set straight on the attributes (a mock player never ticks, so worn armour wouldn't apply).
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(20);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(8);
        var type = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(com.tmac2k.allclear.story.StewardFight.DAMAGE);
        // Wait out vanilla's spawn invulnerability.
        h.runAfterDelay(70, () -> {
            try {
                p.setHealth(20F);
                p.hurt(new net.minecraft.world.damagesource.DamageSource(type), 10F);
                float lost = 20F - p.getHealth();
                h.assertTrue(lost >= 10F * Monolith.ARMOUR_FLOOR - 0.01F, "full diamond still takes at least 40%: lost " + lost);
                h.assertTrue(lost < 9.9F, "but armour still helps: lost " + lost);
            } finally {
                h.getLevel().getServer().getPlayerList().remove(p);
            }
            h.succeed();
        });
    }

    /** Solo and dead with the fight paused on the pad: the Keystone stands you down and the stairs open (review r3). */
    @GameTest(template = PLATFORM, batch = "monolith_standdown", timeoutTicks = 100)
    public static void keystoneStandsDownAPausedFight(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 17400, Rotation.NONE);
        ServerPlayer p = at(h, c, 0, 1, -14, true);
        try {
            Monolith.start(c, p, "destroy", 1);
            p.getPersistentData().put("allclear_defence", new net.minecraft.nbt.ListTag());
            p.getPersistentData().putBoolean("allclear_monolith", true);
            Monolith.testState(c, State.PAUSED);
            Endings.keystoneInFight(p);
            h.assertFalse(p.getPersistentData().contains("allclear_defence"), "stood down: no longer defending");
            h.assertTrue(Monolith.state(c) == State.DORMANT, "the tower goes back to dormant: " + Monolith.state(c));
        } finally {
            done(h, c, p);
        }
        h.succeed();
    }

    /** A party: one player down doesn't reset the phase while another fights on; the window scales to who's left. */
    @GameTest(template = PLATFORM, batch = "monolith_party", timeoutTicks = 100)
    public static void monolithPartyFightsOn(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 17000, Rotation.NONE);
        ServerPlayer p = at(h, c, 6, 1, -14, true);
        ServerPlayer q = at(h, c, -6, 1, -14, true);
        try {
            Monolith.start(c, p, "destroy", 2);
            Monolith.tick(c);
            h.assertTrue(Monolith.hitsNeeded(c) == 12, "two in the vault: twelve hits a window, not " + Monolith.hitsNeeded(c));
            Monolith.testState(c, State.WINDOW);
            c.health = c.maxHealth * 0.6F;
            p.moveTo(c.getX(), c.getY() + 80, c.getZ());   // the owner is out (dead, or gone up the stairs)
            Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.WINDOW, "a teammate still fighting keeps it going: " + Monolith.state(c));
            h.assertTrue(Math.abs(c.health - c.maxHealth * 0.6F) < 0.01F, "and keeps the damage done");
            h.assertTrue(Monolith.hitsNeeded(c) == 10, "one left: a solo window, not " + Monolith.hitsNeeded(c));
            q.moveTo(c.getX() + 3, c.getY() + 80, c.getZ());
            Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.PAUSED, "nobody left fighting: it pauses, " + Monolith.state(c));
        } finally {
            done(h, c, p, q);
        }
        h.succeed();
    }

    /** Destroy: below 20% the shield is gone for good; at zero it goes dark and the ending plays. */
    @GameTest(template = PLATFORM, batch = "monolith_destroy", timeoutTicks = 120)
    public static void monolithDestroyEnding(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 16400, Rotation.CLOCKWISE_180);
        ServerPlayer p = at(h, c, 2, 2, -8, true);
        try {
            Monolith.start(c, p, "destroy", 1);
            Monolith.tick(c);
            Monolith.testState(c, State.WINDOW);
            c.health = c.maxHealth * 0.22F;
            faceAt(c, p);
            Monolith.rest(c);
            c.hurt(p.damageSources().playerAttack(p), 12F);
            h.assertTrue(Monolith.state(c) == State.UNRESTRICTED, "below 20% it is unrestricted: " + Monolith.state(c));
            h.assertTrue(c.look() == StewardCoreEntity.UNRESTRICTED, "and looks it");
            c.health = 10F;
            faceAt(c, p);
            Monolith.rest(c);
            h.assertTrue(c.hurt(p.damageSources().playerAttack(p), 12F), "unrestricted, the core takes hits outside a window");
            h.assertTrue(Math.abs(c.health - (10F - Monolith.UNRESTRICTED_CAP)) < 0.01F, "the last phase caps each hit lower: " + c.health);
            for (int k = 0; k < 2; k++) { Monolith.rest(c); c.hurt(p.damageSources().playerAttack(p), 12F); }
            h.assertTrue(Monolith.state(c) == State.DEAD, "at zero it goes dark: " + Monolith.state(c));
            for (int i = 0; i <= Monolith.END_TICKS + 1; i++) Monolith.tick(c);
            h.assertTrue(Story.has(p, "ending_destroy"), "the Destroy ending plays");
            h.assertTrue(Monolith.state(c) == State.SPENT, "the tower stays dark");
        } finally {
            done(h, c, p);
            com.tmac2k.allclear.world.AllClearState.get(h.getLevel()).setStewardDestroyed(false);
        }
        h.succeed();
    }

    /** Stay and fight: the core locks at 20%; the Vesper is seated; three ejection attempts are held; contained. */
    @GameTest(template = PLATFORM, batch = "monolith_contain", timeoutTicks = 200)
    public static void monolithContainmentEnding(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 16600, Rotation.COUNTERCLOCKWISE_90);
        ServerPlayer p = at(h, c, 0, 1, -13, true);
        Vault v = new Vault(c.origin, c.rot);
        try {
            Monolith.start(c, p, "fight", 1);
            Monolith.tick(c);
            c.health = c.maxHealth * 0.2F;
            Monolith.testState(c, State.UNRESTRICTED);
            faceAt(c, p);
            Monolith.rest(c);
            h.assertFalse(c.hurt(p.damageSources().playerAttack(p), 12F), "Stay and fight: the core is locked until the Vesper is seated");
            Monolith.useSocket(p, Monolith.socket(c));
            for (int i = 0; i < Monolith.SEAT_TICKS + 2; i++) Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.CONTAIN && c.attempt == 1, "seated: the first ejection attempt, not " + Monolith.state(c) + " " + c.attempt);
            for (int attempt = 1; attempt <= 3; attempt++) {
                h.assertTrue(Monolith.state(c) == State.CONTAIN, "attempt " + attempt + " runs: " + Monolith.state(c));
                later(c, p);
                h.assertTrue(Monolith.state(c) == State.CONTAIN && c.attempt == attempt, "attempt " + attempt + " waits to be beaten: " + Monolith.state(c));
                for (var f : h.getLevel().getEntitiesOfClass(FacsimileEntity.class, v.box(), f -> f.getPersistentData().getBoolean("allclear_monolith"))) f.kill();
                for (int guard = 0; guard < 6 && Monolith.state(c) == State.CONTAIN; guard++) {
                    for (int i = 0; i < 4; i++)
                        if (h.getLevel().getBlockState(Monolith.breaker(c, i)).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.OPEN)
                            Monolith.strikeBreaker(p, Monolith.breaker(c, i), false);
                    Monolith.tick(c);
                }
                h.assertTrue(Monolith.state(c) == State.GAP, "attempt " + attempt + " held: " + Monolith.state(c));
                c.stateTicks = Monolith.GAP_TICKS;
                Monolith.tick(c);
            }
            h.assertTrue(Monolith.state(c) == State.CONTAINED && c.attempt > 3, "contained: " + Monolith.state(c));
            for (int i = 0; i <= Monolith.END_TICKS + 1; i++) Monolith.tick(c);
            h.assertTrue(Story.has(p, "ending_fight"), "the Stay and fight ending plays");
        } finally {
            done(h, c, p);
        }
        h.succeed();
    }

    /** Stay and fight with all the crew out: they cut one lit breaker in each of the first two attempts, and a Likeness that leaves the vault comes back. */
    @GameTest(template = PLATFORM, batch = "monolith_contain_crew", timeoutTicks = 200)
    public static void crewCutABreakerInTheEjections(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 17800, Rotation.NONE);
        ServerPlayer p = at(h, c, 0, 1, -13, true);
        Vault v = new Vault(c.origin, c.rot);
        var st = com.tmac2k.allclear.world.AllClearState.get(h.getLevel());
        java.util.List<String> mine = new java.util.ArrayList<>();
        for (int i = 1; i <= 5; i++) if (st.firstTime("crew_freed:" + i)) mine.add("crew_freed:" + i);
        try {
            Monolith.start(c, p, "fight", 1);
            Monolith.tick(c);
            c.health = c.maxHealth * 0.2F;
            Monolith.testState(c, State.UNRESTRICTED);
            Monolith.useSocket(p, Monolith.socket(c));
            for (int i = 0; i < Monolith.SEAT_TICKS + 2; i++) Monolith.tick(c);
            h.assertTrue(open(h, c) == 2, "two breakers light: " + open(h, c));
            later(c, p);
            h.assertTrue(open(h, c) == 1 && Monolith.state(c) == State.CONTAIN, "the crew cut one and leave you the other: " + open(h, c));
            for (int i = 0; i < 4; i++) Monolith.strikeBreaker(p, Monolith.breaker(c, i), false);
            Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.GAP, "the first is held: " + Monolith.state(c));
            c.stateTicks = Monolith.GAP_TICKS;
            Monolith.tick(c);
            var likes = h.getLevel().getEntitiesOfClass(FacsimileEntity.class, v.box(), f -> f.getPersistentData().getBoolean("allclear_monolith"));
            h.assertTrue(likes.size() == 1 && c.attempt == 2, "one Likeness: " + likes.size());
            FacsimileEntity like = likes.get(0);
            like.setPos(like.getX(), v.floorY() + 60, like.getZ());
            later(c, p);
            h.assertTrue(v.contains(like.position()), "the Likeness is put back in the vault: " + like.position());
            h.assertTrue(open(h, c) == 0 && Monolith.state(c) == State.CONTAIN, "the crew cut the breaker; the Likeness is yours: " + open(h, c) + " " + Monolith.state(c));
            like.kill();
            Monolith.tick(c);
            h.assertTrue(Monolith.state(c) == State.GAP, "the second is held: " + Monolith.state(c));
        } finally {
            for (String k : mine) st.forgetOnce(k);
            done(h, c, p);
        }
        h.succeed();
    }

    private static int open(GameTestHelper h, StewardCoreEntity c) {
        int n = 0;
        for (int i = 0; i < 4; i++) if (h.getLevel().getBlockState(Monolith.breaker(c, i)).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.OPEN) n++;
        return n;
    }

    /** A Purge lands on a player who stands still; the seismic wave catches one on the floor. */
    @GameTest(template = PLATFORM, batch = "monolith_attacks", timeoutTicks = 200)
    public static void monolithAttacksHitStandingPlayers(GameTestHelper h) {
        StewardCoreEntity c = arena(h, 16800, Rotation.NONE);
        ServerPlayer p = at(h, c, 14, 1, -4, false);
        try {   // a fresh mock player never ticks off its spawn protection
            var f = net.minecraft.server.level.ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
        try {
            Monolith.start(c, p, "destroy", 1);
            Monolith.tick(c);
            Monolith.testState(c, State.WINDOW);   // no scripted attacks of its own in the window
            c.stateTicks = -10000;
            float before = p.getHealth();
            Monolith.testAttack(c, "purge", p);
            for (int i = 0; i < 40 && Monolith.attacking(c); i++) { Monolith.tick(c); move(p, new Vault(c.origin, c.rot), 14, 1, -4); }
            h.assertTrue(p.getHealth() < before, "the Purge hit a player who stood still: " + p.getHealth());
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            before = p.getHealth();
            Monolith.testAttack(c, "seismic", p);
            for (int i = 0; i < 120 && Monolith.attacking(c); i++) { Monolith.tick(c); move(p, new Vault(c.origin, c.rot), 14, 1, -4); p.setOnGround(true); }
            h.assertTrue(p.getHealth() < before, "the ground wave hit a player on the floor: " + p.getHealth());
        } finally {
            done(h, c, p);
        }
        h.succeed();
    }
}
