package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CustodianEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Endings;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Review fixes to the endings: one Keystone answered per facility, squads tidied, the Custodian's opening. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class EndingsGameTests {
    private static final String PLATFORM = "platform";

    private EndingsGameTests() {}

    private static ServerPlayer survivor(GameTestHelper h, double x, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(x, 2, z));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        return p;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 1; x <= 11; x++) for (int z = 1; z <= 11; z++) {
            h.setBlock(x, 1, z, Blocks.STONE);
            for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
    }

    private static void cleanUp(GameTestHelper h, ServerPlayer... players) {
        for (ServerPlayer p : players) {
            Endings.abortDefence(p);
            h.getLevel().getServer().getPlayerList().remove(p);
        }
        for (var f : h.getLevel().getEntitiesOfClass(FacsimileEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(32))) f.discard();
    }

    /** Multiplayer: while one player's defence runs in a facility, STEWARD won't answer another there; once it's gone, nothing needing it opens. */
    @GameTest(template = PLATFORM, batch = "endings_lock", timeoutTicks = 60)
    public static void keystoneLockAndStewardGone(GameTestHelper h) {
        floor(h);
        AllClearState state = AllClearState.get(h.getLevel());
        ServerPlayer a = survivor(h, 4.5, 4.5), b = survivor(h, 8.5, 8.5);
        try {
            Endings.choose(a, "fight");
            h.assertTrue(a.getPersistentData().contains("allclear_defence"), "the first player's defence runs");
            a.getPersistentData().putLong("allclear_defence_facility", 4242L);
            h.assertTrue(Endings.answering(b, 4242L) == a, "STEWARD is already answering someone in this facility");
            h.assertTrue(Endings.answering(b, 7L) == null, "another facility is free");
            h.assertTrue(Endings.answering(b, null) == null, "outside a facility nothing is locked");
            h.assertTrue(Endings.answering(a, 4242L) == null, "nobody is locked out by their own fight");
            Endings.abortDefence(a);
            h.assertTrue(Endings.answering(b, 4242L) == null, "the lock lifts when the fight resets");
            // STEWARD destroyed by someone: the endings that need it close; Leave doesn't.
            Story.award(b, "forged_vesper");
            h.assertTrue(Endings.available(b, "fight"), "Vesper forged opens Stay and fight");
            state.setStewardDestroyed(true);
            h.assertTrue(!Endings.available(b, "fight") && !Endings.available(b, "amend")
                    && !Endings.available(b, "cure"), "with STEWARD gone, nothing that needs it is open");
            // A teammate is never left without an ending: theirs is the one that was won, launched or not, forged or not, and with no second fight.
            h.assertTrue(Endings.available(b, "destroy"), "with STEWARD gone, its end can be shared");
            Endings.choose(b, "destroy");
            h.assertTrue(Story.has(b, "ending_destroy") && Endings.ended(b), "sharing it is an ending");
            h.assertTrue(!b.getPersistentData().contains("allclear_defence"), "and brings no fight");
            h.assertTrue(com.tmac2k.allclear.story.StoryEvents.data(b).getString("FlightOwed").equals("destroy"), "and the flight home follows it");
            h.succeed();
        } finally {
            state.setStewardDestroyed(false);
            cleanUp(h, a, b);
        }
    }

    /** No clock in the last defence: nobody else comes while the first wave stands, and the next comes once it is beaten. */
    @GameTest(template = PLATFORM, batch = "endings_waves", timeoutTicks = 1200)
    public static void theNextWaveWaitsForThisOne(GameTestHelper h) {
        floor(h);
        ServerPlayer p = survivor(h, 6.5, 6.5);
        p.getAbilities().invulnerable = true;
        Endings.choose(p, "fight");
        h.runAfterDelay(620, () -> {
            var squad = p.getPersistentData().getList("allclear_defence", Tag.TAG_STRING).copy();
            h.assertTrue(squad.size() == Endings.WAVE, "half a minute on, only the first wave has come: " + squad.size());
            for (Tag t : squad) if (h.getLevel().getEntity(java.util.UUID.fromString(t.getAsString())) instanceof FacsimileEntity f) f.kill();
        });
        h.runAfterDelay(720, () -> {
            try {
                int now = p.getPersistentData().getList("allclear_defence", Tag.TAG_STRING).size();
                h.assertTrue(now == 2 * Endings.WAVE, "with it beaten the next comes: " + now);
            } catch (RuntimeException e) {
                cleanUp(h, p);
                throw e;
            }
            // Two that vanish without dying: never counted as beaten, but others come, or the fight could not go on.
            for (var f : h.getLevel().getEntitiesOfClass(FacsimileEntity.class, p.getBoundingBox().inflate(32), FacsimileEntity::isAlive)) f.discard();
        });
        h.runAfterDelay(1080, () -> {
            try {
                var squad = p.getPersistentData().getList("allclear_defence", Tag.TAG_STRING);
                int dead = 0, up = 0;
                for (Tag t : squad) {
                    if (AllClearState.get(h.getLevel()).has("squad_dead:" + t.getAsString())) dead++;
                    else if (h.getLevel().getEntity(java.util.UUID.fromString(t.getAsString())) != null) up++;
                }
                h.assertTrue(dead == Endings.WAVE && up == Endings.WAVE, "others come for the two that vanished: " + dead + " beaten, " + up + " standing");
                h.succeed();
            } finally {
                cleanUp(h, p);
            }
        });
    }

    /** Saved data: a reset fight forgets its squad's death records; a logout stands the squad down and login brings it back. */
    @GameTest(template = PLATFORM, batch = "endings_squad", timeoutTicks = 60)
    public static void squadRecordsClearAndLogoutWithdraws(GameTestHelper h) {
        floor(h);
        AllClearState state = AllClearState.get(h.getLevel());
        ServerPlayer p = survivor(h, 6.5, 6.5);
        try {
            Endings.choose(p, "fight");
            var squad = p.getPersistentData().getList("allclear_defence", Tag.TAG_STRING).copy();
            h.assertTrue(squad.size() >= Endings.WAVE, "a wave came");
            for (Tag t : squad) if (h.getLevel().getEntity(java.util.UUID.fromString(t.getAsString())) instanceof FacsimileEntity f) f.kill();
            for (Tag t : squad) h.assertTrue(state.has("squad_dead:" + t.getAsString()), "a real kill is recorded");
            Endings.abortDefence(p);
            for (Tag t : squad) h.assertTrue(!state.has("squad_dead:" + t.getAsString()), "a reset fight leaves no death records behind");

            // Logout: the standing squad goes; login sends a wave back.
            Endings.choose(p, "fight");
            int before = p.getPersistentData().getList("allclear_defence", Tag.TAG_STRING).size();
            int withdrawn = Endings.withdrawSquad(p);
            h.assertTrue(withdrawn == before, "every standing member is stood down (" + withdrawn + " of " + before + ")");
            h.assertTrue(p.getPersistentData().getList("allclear_defence", Tag.TAG_STRING).isEmpty(), "stood-down members are off the list");
            h.assertTrue(h.getLevel().getEntitiesOfClass(FacsimileEntity.class, p.getBoundingBox().inflate(16), FacsimileEntity::isAlive).isEmpty(),
                    "nobody is left hunting an empty facility");
            Endings.resume(p);
            h.assertTrue(p.getPersistentData().getList("allclear_defence", Tag.TAG_STRING).size() >= Endings.WAVE, "back online, a wave comes back");
            h.succeed();
        } finally {
            cleanUp(h, p);
        }
    }

    /** The Custodian's opening: after a ground slam it stands spent and takes more; its slam spares the crew. */
    @GameTest(template = PLATFORM, batch = "custodian_recovery", timeoutTicks = 120)
    public static void custodianRecoversAfterASlam(GameTestHelper h) {
        CustodianEntity c = h.spawn(StoryItems.CUSTODIAN.get(), new BlockPos(4, 2, 4));
        var victim = h.spawn(net.minecraft.world.entity.EntityType.VILLAGER, new BlockPos(5, 2, 4));
        var crew = h.spawn(ModEntities.CREW.get(), new BlockPos(4, 2, 5));
        float crewBefore = crew.getHealth();
        c.doHurtTarget(victim);
        h.runAfterDelay(CustodianEntity.WINDUP + 3, () -> {
            h.assertTrue(c.recovering(), "it stands spent after the slam");
            h.assertTrue(crew.getHealth() == crewBefore, "the slam spares the crew");
            c.doHurtTarget(victim);
            h.assertTrue(!c.windingUp(), "no new blow while it recovers");
            float hp = c.getHealth();
            c.hurt(h.getLevel().damageSources().magic(), 10F);
            float spent = hp - c.getHealth();
            h.assertTrue(Math.abs(spent - 10F * CustodianEntity.RECOVERY_DAMAGE) < 0.01F, "it takes 1.5x in the opening, took " + spent);
            h.runAfterDelay(CustodianEntity.RECOVERY + 2, () -> {
                h.assertTrue(!c.recovering(), "the opening closes");
                float hp2 = c.getHealth();
                c.hurt(h.getLevel().damageSources().magic(), 10F);
                h.assertTrue(Math.abs(hp2 - c.getHealth() - 10F) < 0.01F, "normal damage after, took " + (hp2 - c.getHealth()));
                h.succeed();
            });
        });
    }
}
