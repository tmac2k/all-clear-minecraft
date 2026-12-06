package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Bestiary;
import com.tmac2k.allclear.story.Thoughts;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bestiary perks: ten Restless down and the player knows them (one thought, +15% damage), through death. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class BestiaryGameTests {
    private static final String PLATFORM = "platform";

    private BestiaryGameTests() {}

    @GameTest(template = PLATFORM, batch = "bestiary", timeoutTicks = 100)
    public static void killingTenRestlessTeachesThem(GameTestHelper h) {
        h.setNight();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        ServerPlayer reborn = null;
        try {
            int need = Bestiary.Kind.RESTLESS.threshold;
            RestlessEntity probe = h.spawn(ModEntities.RESTLESS.get(), 3, 1, 3);
            probe.setNoAi(true);
            h.assertTrue(Bestiary.kindOf(probe) == Bestiary.Kind.RESTLESS, "a Restless should count as Restless");
            var leader = h.spawn(StoryItems.PACKLEADER.get(), 9, 1, 9);
            leader.setNoAi(true);
            h.assertTrue(Bestiary.kindOf(leader) == Bestiary.Kind.PACKLEADER, "a Packleader should count as a Packleader");
            leader.getPersistentData().putBoolean("allclear_elder", true);
            h.assertTrue(Bestiary.kindOf(leader) == Bestiary.Kind.ELDER, "a hold leader should count as an Elder");
            leader.discard();

            for (int i = 0; i < need; i++) {
                h.assertTrue(!Bestiary.knows(p, Bestiary.Kind.RESTLESS), "knew the Restless after only " + i + " kills");
                h.assertTrue(Bestiary.multiplier(p, probe) == 1.0F, "a bonus before knowing them");
                RestlessEntity r = h.spawn(ModEntities.RESTLESS.get(), 6, 1, 6);
                r.setNoAi(true);
                r.hurt(h.getLevel().damageSources().playerAttack(p), 1000F);
                h.assertTrue(!r.isAlive(), "the Restless should be dead");
            }
            h.assertTrue(Bestiary.kills(p, Bestiary.Kind.RESTLESS) == need, "expected " + need + " kills, got " + Bestiary.kills(p, Bestiary.Kind.RESTLESS));
            h.assertTrue(Bestiary.knows(p, Bestiary.Kind.RESTLESS), "ten kills should teach the Restless");
            h.assertTrue(Bestiary.multiplier(p, probe) == Bestiary.BONUS, "knowing them should give the damage bonus");
            h.assertTrue(!Bestiary.knows(p, Bestiary.Kind.PACKLEADER), "knowing the Restless isn't knowing the Packleader");
            // The lesson is queued (or already shown): asking for it again isn't new.
            h.assertTrue(Thoughts.had(p, "bestiary_restless") || !Thoughts.think(p, "bestiary_restless"), "the lesson thought should have been queued");

            // Through death: the respawned player still knows them.
            reborn = h.makeMockServerPlayerInLevel();
            NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(reborn, p, true));
            h.assertTrue(Bestiary.knows(reborn, Bestiary.Kind.RESTLESS), "what the player learned should survive death");
            probe.discard();
            h.succeed();
        } finally {
            h.getLevel().getServer().getPlayerList().remove(p);
            if (reborn != null) h.getLevel().getServer().getPlayerList().remove(reborn);
        }
    }

    /**
     * Design review: one Custodian is enough; sentry-called hunters and STEWARD's fight figures teach nothing and drop
     * nothing; an Elder down is a story event.
     */
    @GameTest(template = PLATFORM, batch = "bestiary_rules", timeoutTicks = 100)
    public static void bestiarySkipsCalledAndFightFigures(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        try {
            h.assertTrue(Bestiary.Kind.CUSTODIAN.threshold == 1, "one Custodian should be enough");
            h.assertTrue(Bestiary.Kind.RESTLESS.threshold == 25, "the Restless should take 25");
            var called = h.spawn(ModEntities.FACSIMILE.get(), 4, 1, 4);
            called.setNoAi(true);
            called.getPersistentData().putBoolean(com.tmac2k.allclear.entity.ai.facsimile.SentryWatchGoal.CALLED_TAG, true);
            h.assertTrue(Bestiary.kindOf(called) == null, "a called hunter shouldn't count");
            var figure = h.spawn(ModEntities.FACSIMILE.get(), 6, 1, 4);
            figure.setNoAi(true);
            figure.getPersistentData().putString("allclear_steward_fight", p.getStringUUID());
            h.assertTrue(Bestiary.kindOf(figure) == null, "a STEWARD fight figure shouldn't count");
            int before = Bestiary.kills(p, Bestiary.Kind.FACSIMILE);
            called.hurt(h.getLevel().damageSources().playerAttack(p), 1000F);
            h.assertTrue(!called.isAlive(), "the called hunter should be dead");
            h.assertTrue(Bestiary.kills(p, Bestiary.Kind.FACSIMILE) == before, "a called hunter was counted");
            var box = called.getBoundingBox().inflate(3);
            h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, box).isEmpty()
                    && h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).isEmpty(), "a called hunter dropped something");
            figure.discard();

            var elder = h.spawn(StoryItems.PACKLEADER.get(), 8, 1, 8);
            elder.setNoAi(true);
            elder.getPersistentData().putBoolean("allclear_elder", true);
            elder.hurt(h.getLevel().damageSources().playerAttack(p), 10000F);
            h.assertTrue(!elder.isAlive(), "the Elder should be dead");
            h.assertTrue(com.tmac2k.allclear.story.Story.has(p, "elder_killed"), "an Elder down should award elder_killed");
            h.succeed();
        } finally {
            h.getLevel().getServer().getPlayerList().remove(p);
        }
    }
}
