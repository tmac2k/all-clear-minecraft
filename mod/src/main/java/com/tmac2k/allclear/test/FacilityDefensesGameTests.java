package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RelayBreakerBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.OreGear;
import com.tmac2k.allclear.story.FacilityDefenses;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * STEWARD's perimeter (docs/facility-defenses.md): the beam's schedule, no healing, missed shots, sectors, the relay
 * override and the Vigil gate, entry, and the spires.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class FacilityDefensesGameTests {
    private static final String PLATFORM = "platform";

    private FacilityDefensesGameTests() {}

    static void protection(ServerPlayer p, int ticks) {
        try {
            var f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p, ticks);
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }

    static ServerPlayer survivor(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().invulnerable = false;
        protection(p, 0);   // a fresh mock player never ticks off its spawn protection
        return p;
    }

    static void vigil(ServerPlayer p) {
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(OreGear.VIGILITE.helmet.get()));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(OreGear.VIGILITE.chestplate.get()));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(OreGear.VIGILITE.leggings.get()));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(OreGear.VIGILITE.boots.get()));
    }

    /**
     * The first lock ever has a long tell, then a shot for most of your max health; no healing while locked; another
     * a few seconds on; leaving drops the lock; coming back is a short tell; creative players are left alone.
     */
    @GameTest(template = PLATFORM, batch = "perimeter_beam", timeoutTicks = 60)
    public static void beamFiresOnASchedule(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h);
        FacilityDefenses.reset(level);
        try {
            BlockPos c = p.blockPosition().offset(30, 0, -20);
            BlockPos far = p.blockPosition().offset(FacilityDefenses.WARN + 400, 0, 0);
            h.assertTrue(FacilityDefenses.covered(level, c, p.blockPosition()), "inside the zone, near lit spires");
            float max = p.getMaxHealth();
            float afterFirst = max * (1 - FacilityDefenses.FIRST), afterRepeat = max * (1 - FacilityDefenses.REPEAT);
            p.setHealth(max);
            long t = 5000;
            h.assertTrue(FacilityDefenses.beam(p, level, far, t) == 0, "out of range: nothing");
            h.assertTrue(FacilityDefenses.beam(p, level, c, t) == 0, "the lock: a tell, no damage yet");
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + FacilityDefenses.TELL) == 0, "the first lock ever tells for longer");
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL) == max * FacilityDefenses.FIRST, "first shot");
            h.assertTrue(Math.abs(p.getHealth() - afterFirst) < 0.01F, "the first shot's share is gone: " + p.getHealth());
            p.heal(6F);
            h.assertTrue(Math.abs(p.getHealth() - afterFirst) < 0.01F, "no healing while locked: " + p.getHealth());
            long s1 = t + FacilityDefenses.FIRST_TELL;
            h.assertTrue(FacilityDefenses.beam(p, level, c, s1 + FacilityDefenses.GAP / 2) == 0, "nothing in the gap");
            p.setHealth(max);   // so the second shot is measured, not fatal
            h.assertTrue(FacilityDefenses.beam(p, level, c, s1 + FacilityDefenses.GAP) == max * FacilityDefenses.REPEAT, "second shot");
            h.assertTrue(Math.abs(p.getHealth() - afterRepeat) < 0.01F, "the repeat's share is gone: " + p.getHealth());
            h.assertTrue(FacilityDefenses.beam(p, level, far, s1 + 300) == 0, "leaving parks the lock");
            p.heal(4F);
            h.assertTrue(p.getHealth() > afterRepeat + 1, "out of range, healing works again");
            p.setHealth(max);
            h.assertTrue(FacilityDefenses.beam(p, level, c, s1 + 400) == 0, "back inside soon after: a tell first");
            h.assertTrue(FacilityDefenses.beam(p, level, c, s1 + 400 + FacilityDefenses.TELL) == max * FacilityDefenses.REPEAT, "the count carried on: a repeat, not a fresh first shot");
            p.setHealth(max);
            long s3 = s1 + 400 + FacilityDefenses.TELL;
            h.assertTrue(FacilityDefenses.beam(p, level, far, s3 + 20) == 0, "out again");
            long back = s3 + 20 + FacilityDefenses.PARK + 20;
            h.assertTrue(FacilityDefenses.beam(p, level, c, back) == 0, "back long after: a new lock");
            h.assertTrue(FacilityDefenses.beam(p, level, c, back + FacilityDefenses.TELL) == 0, "every fresh lock gets the full tell");
            h.assertTrue(FacilityDefenses.beam(p, level, c, back + FacilityDefenses.FIRST_TELL) == max * FacilityDefenses.FIRST, "then a new first shot");
            p.setGameMode(GameType.CREATIVE);
            h.assertTrue(FacilityDefenses.beam(p, level, c, s1 + 1000) == 0, "creative players are left alone");
        } finally {
            FacilityDefenses.reset(level);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /**
     * Getting into the Facility in creative while the perimeter is live doesn't count: back in survival the spires
     * still fire and the way in is still shut. A real entry (the skip cleared) is let alone.
     */
    @GameTest(template = PLATFORM, batch = "perimeter_skipped", timeoutTicks = 60)
    public static void creativeEntryDoesNotCount(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h);
        FacilityDefenses.reset(level);
        try {
            BlockPos c = p.blockPosition().offset(30, 0, -20);
            float max = p.getMaxHealth();
            p.setHealth(max);
            com.tmac2k.allclear.story.Story.award(p, "facility_entered");
            FacilityDefenses.markSkipped(p);
            h.assertFalse(FacilityDefenses.pastLine(p), "a creative entry isn't past the line");
            h.assertTrue(FacilityDefenses.blocksEntry(p, level), "and the way in is still shut");
            long t = 9000;
            h.assertTrue(FacilityDefenses.beam(p, level, c, t) == 0, "the lock: a tell");
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL) == max * FacilityDefenses.FIRST, "the spires fire");
            FacilityDefenses.clearSkipped(p);
            h.assertTrue(FacilityDefenses.pastLine(p), "a real entry is past the line");
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + 200) == 0, "and left alone");
        } finally {
            FacilityDefenses.reset(level);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /**
     * The first shot never kills: it stops half a heart short (absorption taken first), and on half a heart it still lands
     * and counts, so the next one kills.
     */
    @GameTest(template = PLATFORM, batch = "perimeter_nonlethal", timeoutTicks = 60)
    public static void firstShotNeverKills(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h);
        FacilityDefenses.reset(level);
        try {
            BlockPos c = p.blockPosition().offset(30, 0, -20);
            float max = p.getMaxHealth();
            long t = 11000;
            p.setHealth(10F);
            FacilityDefenses.beam(p, level, c, t);
            FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL);
            h.assertTrue(Math.abs(p.getHealth() - 1F) < 0.01F, "hurt already: the first shot leaves half a heart: " + p.getHealth());
            FacilityDefenses.reset(level);
            p.setHealth(max);
            p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(20);   // absorption is capped by it
            p.setAbsorptionAmount(4F);
            t += 1000;
            FacilityDefenses.beam(p, level, c, t);
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL) == max * FacilityDefenses.FIRST, "full health: the full first shot");
            h.assertTrue(Math.abs(p.getHealth() - 6F) < 0.01F, "absorption goes first: " + p.getHealth());
            FacilityDefenses.reset(level);
            p.setAbsorptionAmount(0F);
            p.setHealth(1F);
            t += 1000;
            FacilityDefenses.beam(p, level, c, t);
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL) == 0, "on half a heart: no damage");
            h.assertTrue(p.isAlive() && p.getHealth() == 1F, "still standing");
            FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL + FacilityDefenses.GAP);
            h.assertTrue(p.isDeadOrDying(), "but it counted: the second shot kills");
        } finally {
            FacilityDefenses.reset(level);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** Save-and-quit inside the line buys no grace, and the shots taken carry over; nobody sets a spawn point inside it. */
    @GameTest(template = PLATFORM, batch = "perimeter_relog", timeoutTicks = 60)
    public static void noGraceInsideTheLine(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h);
        FacilityDefenses.reset(level);
        try {
            BlockPos c = p.blockPosition().offset(30, 0, -20);
            float max = p.getMaxHealth();
            p.setHealth(max);
            long t = 14000;
            FacilityDefenses.beam(p, level, c, t);
            FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL);
            FacilityDefenses.loggedOut(p);
            FacilityDefenses.reset(level);   // single player: the server stops with the save and forgets the lock
            p.setHealth(max);
            FacilityDefenses.loggedIn(p, c);
            long now = level.getGameTime();
            h.assertTrue(FacilityDefenses.beam(p, level, c, now + 1) == 0, "logged back in: a lock, not grace (the tell first)");
            FacilityDefenses.beam(p, level, c, now + FacilityDefenses.FIRST_TELL);
            h.assertTrue(p.isDeadOrDying() || p.getHealth() <= max * (1 - FacilityDefenses.REPEAT) + 0.01F, "and the next shot is a repeat, which can kill");
            FacilityDefenses.reset(level);
            ServerPlayer q = survivor(h);
            try {
                h.assertTrue(FacilityDefenses.blocksSpawn(q, c.offset(10, 0, 10), c), "no spawn point inside the live line");
                h.assertFalse(FacilityDefenses.blocksSpawn(q, c.offset(FacilityDefenses.ZONE + 20, 0, 0), c), "outside it, fine");
            } finally {
                level.getServer().getPlayerList().remove(q);
            }
        } finally {
            FacilityDefenses.reset(level);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** A shot that spawn protection swallows isn't counted: it comes again a second later, still the first. */
    @GameTest(template = PLATFORM, batch = "perimeter_protect", timeoutTicks = 60)
    public static void protectedShotIsNotCounted(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = survivor(h);
        FacilityDefenses.reset(level);
        try {
            BlockPos c = p.blockPosition().offset(20, 0, 20);
            float max = p.getMaxHealth();
            p.setHealth(max);
            long t = 7000;
            FacilityDefenses.beam(p, level, c, t);
            protection(p, 60);
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL) == 0, "spawn protection: no damage");
            h.assertTrue(p.getHealth() == max, "health untouched");
            protection(p, 0);
            h.assertTrue(FacilityDefenses.beam(p, level, c, t + FacilityDefenses.FIRST_TELL + 20) == max * FacilityDefenses.FIRST, "a second later: still the first shot");
            FacilityDefenses.grace(p);
            h.assertTrue(FacilityDefenses.beam(p, level, c, level.getGameTime() + 1) == 0
                    && FacilityDefenses.beam(p, level, c, level.getGameTime() + FacilityDefenses.TELL + 1) == 0, "grace after a respawn: no lock");
        } finally {
            FacilityDefenses.reset(level);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /**
     * A relay won't open without a Vigil suit; with one, a strike brings STEWARD's people, and beating them (however long it
     * takes, and whoever left or died on the way) cuts it; a cut darkens its sector; three bring the perimeter down. Entry is barred until then.
     */
    @GameTest(template = PLATFORM, batch = "perimeter_relays", timeoutTicks = 400)
    public static void threeRelaysBringThePerimeterDown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int cx = 18960 >> 4; cx <= 19120 >> 4; cx++) for (int cz = 15960 >> 4; cz <= 16060 >> 4; cz++) level.setChunkForced(cx, cz, true);
        // The figures there are only counted once their ground is loaded.
        h.startSequence().thenWaitUntil(() -> {
            for (int i = 0; i < FacilityDefenses.RELAYS; i++) h.assertTrue(FacilityDefenses.loaded(level, new BlockPos(19000 + i * 40, 120, 16000)) && FacilityDefenses.loaded(level, new BlockPos(19000 + i * 40, 120, 16020)), "the ground loads");
        }).thenExecute(() -> {
            try {
                relays(h, level);
            } finally {
                for (int cx = 18960 >> 4; cx <= 19120 >> 4; cx++) for (int cz = 15960 >> 4; cz <= 16060 >> 4; cz++) level.setChunkForced(cx, cz, false);
            }
        }).thenSucceed();
    }

    private static void relays(GameTestHelper h, ServerLevel level) {
        ServerPlayer p = survivor(h);
        AllClearState st = AllClearState.get(level);
        List<String> kept = FacilityDefenses.relayRecords(level);
        FacilityDefenses.reset(level);
        BlockPos[] breakers = new BlockPos[FacilityDefenses.RELAYS];
        try {
            for (int i = 0; i < FacilityDefenses.RELAYS; i++) {
                BlockPos g = new BlockPos(19000 + i * 40, 120, 16000);
                for (BlockPos q : BlockPos.betweenClosed(g.offset(-20, -1, -22), g.offset(20, -1, 40))) level.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
                breakers[i] = FacilityDefenses.placeRelay(level, g, 180);
                st.firstTime("facility_relay:" + i + ":" + breakers[i].asLong());
                h.assertTrue(level.getBlockState(breakers[i]).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.OPEN, "relay " + i + " starts open");
            }
            h.assertFalse(FacilityDefenses.down(level), "the perimeter starts live");
            h.assertTrue(FacilityDefenses.blocksEntry(p, level), "nobody gets in while it's live");
            h.assertTrue(FacilityDefenses.guarded(level, breakers[0].above(2)), "a live relay can't be taken apart");
            p.teleportTo(level, breakers[0].getX() + 0.5, breakers[0].getY(), breakers[0].getZ() + 3.5, 0, 0);
            h.assertTrue(FacilityDefenses.strike(p, breakers[0]), "the breaker is a perimeter relay");
            beaten(p, level, 2);
            h.assertFalse(FacilityDefenses.cut(level, 0), "without a Vigil suit the relay holds");
            h.assertFalse(FacilityDefenses.strike(p, breakers[0].above(3)), "a cell that isn't a breaker isn't a relay");
            vigil(p);
            // A Vigil suit isn't enough on its own: the lock wants the story first (the chapter 6 report).
            h.assertFalse(FacilityDefenses.authorised(p), "a fresh player hasn't been sent here yet");
            p.teleportTo(level, breakers[0].getX() + 0.5, breakers[0].getY(), breakers[0].getZ() + 3.5, 0, 0);
            h.assertTrue(FacilityDefenses.strike(p, breakers[0]), "the breaker answers");
            h.assertFalse(FacilityDefenses.overriding(level, 0), "but before the story sends them, no override starts");
            com.tmac2k.allclear.story.Story.award(p, "report_sent");
            h.assertTrue(FacilityDefenses.authorised(p), "the chapter 6 report opens the relays");
            for (int i = 0; i < FacilityDefenses.RELAYS; i++) {
                p.teleportTo(level, breakers[i].getX() + 0.5, breakers[i].getY(), breakers[i].getZ() + 3.5, 0, 0);
                h.assertTrue(FacilityDefenses.strike(p, breakers[i]), "relay " + i + " struck");
                BlockPos br = breakers[i];
                int came = FacilityDefenses.squad(level, i, br).size();
                h.assertTrue(came >= 2, "STEWARD's people come: " + came);
                beaten(p, level, 200);
                h.assertFalse(FacilityDefenses.cut(level, i), "waiting it out does nothing: they have to be beaten");
                h.assertTrue(FacilityDefenses.squad(level, i, br).size() == came, "and brings nobody else");
                clearCradle(level, br);
                beaten(p, level, 2);
                h.assertTrue(!FacilityDefenses.cut(level, i) && !FacilityDefenses.squad(level, i, br).isEmpty(), "the first call beaten: the second comes");
                if (i == 0) {
                    // Walking off costs nothing, however long.
                    p.teleportTo(level, br.getX() + 0.5, br.getY(), br.getZ() + 60.5, 0, 0);
                    int left = FacilityDefenses.squad(level, i, br).size();
                    beaten(p, level, 200);
                    h.assertTrue(FacilityDefenses.overriding(level, i) && FacilityDefenses.squad(level, i, br).size() == left, "away: it waits as it was");
                    // Nor does dying or logging out: the breaker picks the fight up where it was, with the same people.
                    FacilityDefenses.loggedOut(p);
                    h.assertFalse(FacilityDefenses.overriding(level, i), "gone: nothing runs");
                    p.teleportTo(level, br.getX() + 0.5, br.getY(), br.getZ() + 3.5, 0, 0);
                    h.assertTrue(FacilityDefenses.strike(p, br) && FacilityDefenses.squad(level, i, br).size() == left, "struck again: the same people, nobody new");
                }
                clearCradle(level, br);
                beaten(p, level, 2);
                h.assertTrue(!FacilityDefenses.cut(level, i) && !FacilityDefenses.squad(level, i, br).isEmpty(), "then the third and last");
                clearCradle(level, br);
                beaten(p, level, 2);
                h.assertTrue(FacilityDefenses.cut(level, i), "relay " + i + " cut once the last of them is down");
                var card = com.tmac2k.allclear.story.Guidance.relayChecks(p);
                int next = FacilityDefenses.nearestLiveIndex(p);
                h.assertTrue(card.ticked() == (1 << i + 1) - 1, "the card ticks relays 1 to " + (i + 1) + ", got " + card);
                h.assertTrue(next == (i < FacilityDefenses.RELAYS - 1 ? i + 1 : -1), "the arrow goes to the next relay along, got " + next);
                for (int k = 0; k < FacilityDefenses.RELAYS; k++)
                    h.assertTrue(card.names().get(k).equals((k == next ? "marked:" : "relay:") + (k + 1)), "only the relay the arrow means is named so, got " + card);
                h.assertTrue(level.getBlockState(breakers[i]).getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.TRIPPED, "relay " + i + "'s breaker trips");
                h.assertTrue(FacilityDefenses.down(level) == (i == FacilityDefenses.RELAYS - 1), "down only once all three are cut");
            }
            h.assertFalse(FacilityDefenses.blocksEntry(p, level), "down: the way in is open");
            BlockPos c = p.blockPosition().offset(10, 0, 10);
            h.assertTrue(FacilityDefenses.beam(p, level, c, 9000) == 0 && FacilityDefenses.beam(p, level, c, 9000 + FacilityDefenses.FIRST_TELL) == 0,
                    "a downed perimeter never fires");
        } finally {
            FacilityDefenses.reset(level);
            FacilityDefenses.restoreRelayRecords(level, kept);
            level.getServer().getPlayerList().remove(p);
        }
    }

    /** Lets the fight at the breakers look round {@code checks} times. */
    private static void beaten(ServerPlayer p, ServerLevel level, int checks) {
        for (int k = 0; k < checks; k++) FacilityDefenses.overrides(p, level);
    }

    /** Beats the Facsimiles an override sent. */
    static void clearCradle(ServerLevel level, BlockPos br) {
        for (var f : level.getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, new net.minecraft.world.phys.AABB(br).inflate(64))) f.discard();
    }

    /** One relay cut darkens its side: the outer ground there is safe, the far side still covered, the core still covered. */
    @GameTest(template = PLATFORM, batch = "perimeter_sector", timeoutTicks = 40)
    public static void aCutRelayOpensItsSector(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        AllClearState st = AllClearState.get(level);
        FacilityDefenses.reset(level);
        try {
            BlockPos c = new BlockPos(30000, 80, 30000);
            // The spires on relay 0's side, and a spot just inside the zone beyond them.
            int k0 = -1;
            for (int k = 0; k < 8; k++) if (FacilityDefenses.spireRelay(level, c, k) == 0) { k0 = k; break; }
            h.assertTrue(k0 >= 0, "relay 0 feeds at least one spire");
            BlockPos ahead = FacilityDefenses.relayTarget(level, c, 0);
            double dx = ahead.getX() - c.getX(), dz = ahead.getZ() - c.getZ(), m = Math.max(Math.abs(dx), Math.abs(dz));
            BlockPos edge = c.offset((int) (dx / m * (FacilityDefenses.ZONE - 2)), 0, (int) (dz / m * (FacilityDefenses.ZONE - 2)));
            BlockPos opposite = c.offset((int) (-dx / m * (FacilityDefenses.ZONE - 2)), 0, (int) (-dz / m * (FacilityDefenses.ZONE - 2)));
            h.assertTrue(FacilityDefenses.covered(level, c, edge), "all lit: relay 0's side is covered");
            st.firstTime("facility_relay_cut:0");
            h.assertFalse(FacilityDefenses.covered(level, c, edge), "relay 0 cut: the outer ground on its side is safe");
            h.assertTrue(FacilityDefenses.covered(level, c, opposite), "the far side is still covered");
            h.assertTrue(FacilityDefenses.covered(level, c, c), "the Facility itself is still covered");
        } finally {
            FacilityDefenses.reset(level);
        }
        h.succeed();
    }

    /** A spire goes up lit, and goes dark (crown cracked off) when its relay is cut. */
    @GameTest(template = PLATFORM, batch = "perimeter_spire", timeoutTicks = 60)
    public static void spireLightsAndGoesDark(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos g = new BlockPos(19400, 120, 16000);
        for (BlockPos q : BlockPos.betweenClosed(g.offset(-2, -1, -2), g.offset(2, -1, 2))) level.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
        FacilityDefenses.placeSpire(level, g);
        BlockPos lamp = g.above(FacilityDefenses.SPIRE_H - 3);
        h.assertTrue(level.getBlockState(lamp).is(Blocks.SEA_LANTERN), "the emitter is lit: " + level.getBlockState(lamp));
        h.assertTrue(level.getBlockState(lamp.above(2)).is(Blocks.CYAN_STAINED_GLASS), "under cyan glass: " + level.getBlockState(lamp.above(2)));
        FacilityDefenses.darkSpire(level, g);
        h.assertTrue(level.getBlockState(lamp).is(Blocks.BLACK_CONCRETE), "dark: the lantern is out");
        h.assertTrue(level.getBlockState(lamp.above(2)).isAir(), "dark: the crown is cracked off");
        h.assertTrue(level.getBlockState(lamp.above()).is(Blocks.CRACKED_DEEPSLATE_TILES), "dark: the top lantern cracked");
        h.assertTrue(level.getBlockState(g.below()).is(Blocks.POLISHED_BLACKSTONE), "darkening leaves the footing alone");
        h.succeed();
    }

    /** A perimeter death's gear goes to the first ground just outside the line. */
    @GameTest(template = PLATFORM, batch = "perimeter_drops", timeoutTicks = 40)
    public static void deathDropsGoOutsideTheLine(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = new BlockPos(31000, 80, 31000);
        for (int x = c.getX() + 100; x <= c.getX() + 140; x += 16)
            for (int z = c.getZ() - 48; z <= c.getZ(); z += 16) level.getChunk(x >> 4, z >> 4);   // the ground out past the line
        BlockPos out = FacilityDefenses.outside(level, c, c.offset(40, 0, -10));
        h.assertFalse(FacilityDefenses.inZone(out, c, FacilityDefenses.ZONE), "outside the zone: " + out);
        h.assertTrue(FacilityDefenses.inZone(out, c, FacilityDefenses.ZONE + 8), "but only just: " + out);
        h.succeed();
    }
}
