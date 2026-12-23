package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.AdamEntity;
import com.tmac2k.allclear.story.Adam;
import com.tmac2k.allclear.story.Arena;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.BuildPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Game plan 8.3: Adam wakes once in the real growth chambers, is gentle until hurt, and the choice is recorded. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class AdamGameTests {
    private static final String PLATFORM = "platform";

    private AdamGameTests() {}

    @GameTest(template = PLATFORM, batch = "adam", timeoutTicks = 900)
    public static void adamWakesOnceIsPassiveUntilHitAndTheChoiceIsRecorded(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = new BlockPos(15000, 0, -15000);
        level.getChunk(at);
        var start = com.tmac2k.allclear.worldgen.StructurePlacer.place(level, AllClear.id("facility"), at);
        h.assertTrue(start != null, "facility failed to generate");
        BuildPiece halls = null;
        for (var piece : start.getPieces())
            if (piece instanceof BuildPiece bp && bp.design().equals("facility_halls")) halls = bp;
        h.assertTrue(halls != null, "no halls piece");
        Arena frame = new Arena(halls.origin(), halls.rot());
        // The test world persists between runs: forget the last run's Adam.
        AllClearState.get(level).forgetOnce(Adam.WOKEN + frame.origin().asLong());
        AABB room = new AABB(frame.world(8, -1, 6).getCenter(), frame.world(34, 12, 34).getCenter()).inflate(2);
        level.getEntitiesOfClass(AdamEntity.class, room).forEach(AdamEntity::discard);

        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 900, 4));
        BlockPos stand = frame.world(20, 0, 20);   // down the aisle, eleven blocks from his spot
        p.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0F, 0F);

        // Not before the player has properly entered the facility.
        Adam.onGrowth(p, level, frame);
        h.assertTrue(level.getEntitiesOfClass(AdamEntity.class, room).isEmpty(), "Adam woke for a player who never entered the facility");
        Story.award(p, "facility_entered");
        Adam.onGrowth(p, level, frame);
        Adam.onGrowth(p, level, frame);
        var adams = level.getEntitiesOfClass(AdamEntity.class, room);
        h.assertTrue(adams.size() == 1, adams.size() + " Adams in the growth chambers, expected one");
        AdamEntity adam = adams.get(0);
        h.assertTrue(adam.blockPosition().equals(frame.world(Adam.X, Adam.Y, Adam.Z)), "Adam isn't in the aisle: " + frame.local(adam.blockPosition()));
        h.assertTrue(Story.has(p, "adam_met"), "meeting Adam wasn't recorded");

        // Far from the test's own platform: keep his chunks ticking while the test runs.
        net.minecraft.world.level.ChunkPos c0 = new net.minecraft.world.level.ChunkPos(adam.blockPosition());
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.setChunkForced(c0.x + dx, c0.z + dz, true);
        Runnable unforce = () -> { for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.setChunkForced(c0.x + dx, c0.z + dz, false); };

        h.runAfterDelay(60, () -> {
            h.assertTrue(!adam.isRemoved(), "Adam was removed: " + adam.getRemovalReason());
            h.assertTrue(adam.isAlive() && !adam.isTurned() && adam.getTarget() == null,
                    "Adam turned on a player who did nothing (alive " + adam.isAlive() + ", turned " + adam.isTurned() + ", target " + adam.getTarget() + ", hp " + adam.getHealth() + ")");
            h.assertTrue(p.getHealth() >= p.getMaxHealth(), "Adam hurt a player who did nothing");
            h.assertTrue(!adam.hurt(level.damageSources().generic(), 5F) && adam.getHealth() >= adam.getMaxHealth(), "something other than a player hurt Adam");
            // Take him: he follows, and he counts at the endings that answer for him.
            Adam.choose(p, adam);
            h.assertTrue(adam.isFollowing(p) && Story.has(p, "adam_kept"), "taking Adam wasn't recorded");
            h.assertTrue(Adam.near(p), "Adam isn't near the player who took him");
            h.assertTrue("ending_amend_adam".equals(Adam.endingLineKey("amend", true, true, false, false, true)), "Amend lost Adam's line");
            h.assertTrue("ending_cure_adam".equals(Adam.endingLineKey("cure", true, true, false, false, true)), "the cure lost Adam's line");
            h.assertTrue(Adam.endingLineKey("cure", true, true, false, false, false) == null, "the cure counted an Adam who wasn't there");
            h.assertTrue("ending_destroy_adam_kept".equals(Adam.endingLineKey("destroy", true, true, false, false, true)), "Destroy gave the Adam beside you no line");
            h.assertTrue("ending_destroy_adam_left".equals(Adam.endingLineKey("destroy", true, false, false, true, false)), "Destroy forgot the Adam left behind");
            h.assertTrue("ending_destroy_adam_left_base".equals(Adam.endingLineKey("destroy", true, true, false, true, false, false, true)), "Destroy put the Adam left at your base back in the chambers");
            h.assertTrue(Adam.endingLineKey("destroy", true, true, false, false, false, true, false) == null, "Destroy mourned an Adam someone else took");
            h.assertTrue("ending_destroy_adam_killed".equals(Adam.endingLineKey("destroy", true, true, true, false, false)), "Destroy forgot the Adam you killed");
            h.assertTrue(Adam.endingLineKey("leave", true, true, false, false, true) == null, "an ending that isn't one of his got a line");

            // Friendly fire: his leader's arrow doesn't touch him, and one punch is an accident.
            var arrow = new net.minecraft.world.entity.projectile.Arrow(level, p, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
            h.assertTrue(!adam.hurt(level.damageSources().arrow(arrow, p), 4F), "his leader's arrow hurt Adam");
            arrow.discard();
            h.assertTrue(!adam.isTurned() && adam.isFollowing(p) && adam.getHealth() >= adam.getMaxHealth(), "an arrow from his leader turned Adam");
            h.assertTrue(!adam.hurt(level.damageSources().playerAttack(p), 1F) && !adam.isTurned(), "a hit that wasn't the player's own swing (a sweep) counted");
            p.attack(adam);
            h.assertTrue(!adam.isTurned() && adam.isFollowing(p), "one hit turned Adam");
        });
        h.runAfterDelay(85, () -> {
            // The second deliberate hit inside the window: he turns on you, then gives out. No loot.
            p.attack(adam);
            h.assertTrue(adam.isTurned() && adam.getTarget() == p && !adam.isFollowing(p), "two hits didn't turn Adam");
            h.succeedWhen(() -> {
                h.assertTrue(!adam.isAlive(), "Adam still alive " + AdamEntity.TURN_TICKS + " ticks after he was hit");
                h.assertTrue(Story.has(p, "adam_killed"), "killing Adam wasn't recorded");
                h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, adam.getBoundingBox().inflate(4)).isEmpty(), "Adam dropped something");
                level.getServer().getPlayerList().remove(p);
                unforce.run();
            });
        });
    }

    /** An Adam on the test platform, standing at {@code rel}. */
    private static AdamEntity spawn(GameTestHelper h, BlockPos rel) {
        AdamEntity adam = com.tmac2k.allclear.registry.ModEntities.ADAM.get().create(h.getLevel());
        BlockPos at = h.absolutePos(rel);
        adam.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        adam.stay(at);
        h.getLevel().addFreshEntity(adam);
        return adam;
    }

    /** A kept Adam left far behind is brought to his leader; one whose chunk never loads is carried on, never doubled. */
    @GameTest(template = PLATFORM, batch = "adam_kept_far", timeoutTicks = 600)
    public static void keptAdamFollowsAcrossDistanceAndIsNeverDoubled(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        BlockPos base = h.absolutePos(new BlockPos(2, 1, 2));
        p.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0F, 0F);
        AdamEntity adam = spawn(h, new BlockPos(3, 1, 3));
        Adam.choose(p, adam);
        h.assertTrue(adam.isFollowing(p), "taking Adam didn't make him follow");

        BlockPos far = base.offset(100, 0, 0);
        // A real player has the chunks round them loaded; a mock doesn't, and "beside" can cross a chunk edge.
        // Forced, not just loaded: entities in a chunk with no ticking ticket stay hidden from entity searches.
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
            level.getChunk((far.getX() >> 4) + cx, (far.getZ() >> 4) + cz);   // generated now, not in a few ticks
            level.setChunkForced((far.getX() >> 4) + cx, (far.getZ() >> 4) + cz, true);
        }
        // However long the tickets take: until then an entity put there is hidden from searches.
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(far), "the far chunk never started ticking")).thenExecute(() -> {
        p.moveTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0F, 0F);
        Adam.keepUp(p);
        h.assertTrue(!adam.isRemoved() && adam.distanceToSqr(p) < 8 * 8, "Adam was left " + (int) Math.sqrt(adam.distanceToSqr(p)) + " blocks behind");

        // His chunk unloads and never comes back: after a few checks a copy is carried on, the old UUID retired.
        java.util.UUID old = adam.getUUID();
        adam.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        for (int i = 0; i < Adam.RESUMMON_AFTER; i++) Adam.keepUp(p);
        // The copy goes into the world this tick; entity searches see it once its chunk section is tracked, so look a
        // moment later, as the game does (keepUp runs every few seconds).
        int seenAtOnce = level.getEntitiesOfClass(AdamEntity.class, p.getBoundingBox().inflate(16), AdamEntity::isAlive).size();
        h.runAfterDelay(10, () -> {
        var adams = level.getEntitiesOfClass(AdamEntity.class, p.getBoundingBox().inflate(16), AdamEntity::isAlive);
        if (seenAtOnce != 1) com.tmac2k.allclear.AllClear.LOGGER.info("[TEST] carried-on Adam seen at once: {}, ten ticks on: {}", seenAtOnce, adams.size());
        if (adams.size() != 1) {
            var d = p.getPersistentData();
            StringBuilder all = new StringBuilder();
            for (var e : level.getAllEntities()) if (e instanceof AdamEntity a) all.append(a.blockPosition().toShortString()).append(a.isAlive() ? " alive " : " dead ").append(a.isRemoved() ? a.getRemovalReason() : "").append("; ");
            h.fail(adams.size() + " Adams beside the player at " + p.blockPosition().toShortString() + ", expected one. data=" + d + " all=[" + all + "]");
        }
        h.assertTrue(!adams.get(0).getUUID().equals(old) && adams.get(0).isFollowing(p), "the carried-on Adam isn't new or isn't following");
        h.assertTrue(Adam.isGone(level, old), "the stranded Adam's UUID wasn't retired, so he could come back as a second");
        Adam.keepUp(p);
        h.assertTrue(level.getEntitiesOfClass(AdamEntity.class, p.getBoundingBox().inflate(16), AdamEntity::isAlive).size() == 1, "a second check made a second Adam");
        adams.get(0).discard();
        level.getServer().getPlayerList().remove(p);
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) level.setChunkForced((far.getX() >> 4) + cx, (far.getZ() >> 4) + cz, false);
        h.succeed();
        });
        });
    }

    /** Two hits turn him; the attacker who logs out during the turn still learns he killed him. */
    @GameTest(template = PLATFORM, batch = "adam_fate", timeoutTicks = 300)
    public static void adamsFateOutlivesTheAttackersLogout(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 4));
        BlockPos base = h.absolutePos(new BlockPos(2, 1, 2));
        p.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0F, 0F);
        AdamEntity adam = spawn(h, new BlockPos(3, 1, 3));
        p.attack(adam);
        h.assertTrue(!adam.isTurned(), "one hit turned Adam");
        h.runAfterDelay(30, () -> {
            p.attack(adam);
            h.assertTrue(adam.isTurned(), "a second hit inside the window didn't turn Adam");
            level.getServer().getPlayerList().remove(p);   // and logs out before he gives out
            h.succeedWhen(() -> {
                h.assertTrue(!adam.isAlive(), "Adam still alive");
                h.assertTrue(AllClearState.get(level).has(Adam.KILLED_BY + p.getUUID()), "the world didn't record who killed Adam");
                h.assertTrue(AllClearState.get(level).has(Adam.GONE + adam.getUUID()), "the dead Adam's UUID wasn't retired");
                Adam.catchUp(p);   // as at the next login
                h.assertTrue(Story.has(p, "adam_killed"), "the attacker never learned he killed Adam");
            });
        });
    }

    /** Every line Adam can say exists in the story's lang file. */
    @GameTest(template = PLATFORM, batch = "adam_lines")
    public static void everyAdamLineExists(GameTestHelper h) {
        try (var in = AdamGameTests.class.getResourceAsStream("/assets/allclear_story/lang/en_us.json")) {
            h.assertTrue(in != null, "story lang file not found");
            var lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            java.util.List<String> keys = new java.util.ArrayList<>(java.util.List.of("adam", "steward_adam", "adam_talk_dark", "adam_kept_reply", "adam_kept",
                    "steward_adam_hurt", "adam_last", "adam_killed", "ending_amend_adam", "ending_cure_adam", "ending_destroy_adam_killed", "ending_destroy_adam_left", "ending_destroy_adam_left_base", "ending_destroy_adam_kept"));
            for (int n = 1; n <= Adam.TALK_LINES; n++) keys.add("adam_talk_" + n);
            for (String k : keys) h.assertTrue(lang.has("thought.allclear." + k), "missing thought.allclear." + k);
            for (String k : new String[] {"adam_hint", "adam_follow", "adam_stay"}) h.assertTrue(lang.has("message.allclear." + k), "missing message.allclear." + k);
        } catch (java.io.IOException ex) {
            throw new RuntimeException(ex);
        }
        h.succeed();
    }
}
