package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Story;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The boss pass (Dec 9): the First Listener (the Warden) is on chapter 5's main line and the Armistice (the Wither)
 * powers the Keystone Cell. Their deaths are story events, credited to everyone close enough to have fought.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class BossPassGameTests {
    private static final String PLATFORM = "platform";

    private BossPassGameTests() {}

    private static ServerPlayer survivor(GameTestHelper h, double x, double z) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(x, 2, z));
        p.moveTo(at.x, at.y, at.z, 0F, 0F);
        return p;
    }

    /** A Warden or a Wither going down credits the players near it, and nobody far off. */
    @GameTest(template = PLATFORM, batch = "boss_pass", timeoutTicks = 40)
    public static void bossDeathsCreditThoseNear(GameTestHelper h) {
        ServerPlayer near = survivor(h, 2.5, 2.5), far = survivor(h, 2.5, 2.5);
        Vec3 away = near.position().add(200, 0, 0);
        far.moveTo(away.x, away.y, away.z, 0F, 0F);
        try {
            var warden = EntityType.WARDEN.create(h.getLevel());
            Vec3 w = h.absoluteVec(new Vec3(6.5, 2, 6.5));
            warden.moveTo(w.x, w.y, w.z, 0F, 0F);
            h.getLevel().addFreshEntity(warden);
            warden.kill();
            h.assertTrue(Story.has(near, "listener_down"), "the First Listener's death should credit a player beside it");
            h.assertFalse(Story.has(far, "listener_down"), "a player 200 blocks off shouldn't get the First Listener");

            var wither = EntityType.WITHER.create(h.getLevel());
            wither.moveTo(w.x, w.y, w.z, 0F, 0F);
            h.getLevel().addFreshEntity(wither);
            wither.kill();
            h.assertTrue(Story.has(near, "armistice_down"), "the Armistice's death should credit a player beside it");
            h.assertFalse(Story.has(far, "armistice_down"), "a player 200 blocks off shouldn't get the Armistice");
            h.succeed();
        } finally {
            h.getLevel().getServer().getPlayerList().remove(near);
            h.getLevel().getServer().getPlayerList().remove(far);
        }
    }

    /** Where the machine mods are loaded (the full pack), every Keystone Cell recipe asks for the Armistice Star. */
    @GameTest(template = PLATFORM, batch = "boss_pass")
    public static void keystoneCellTakesTheStar(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        var star = net.minecraft.world.item.Items.NETHER_STAR;
        for (String id : new String[] {"keystone_cell", "keystone_cell_oritech", "keystone_cell_relic"}) {
            var r = recipes.byKey(AllClear.id(id));
            if (r.isEmpty()) continue;   // its mod isn't loaded here (the dev test server)
            boolean wantsStar = r.get().value().getIngredients().stream().anyMatch(i -> i.test(new net.minecraft.world.item.ItemStack(star)));
            h.assertTrue(wantsStar, id + " doesn't take the Armistice Star");
        }
        h.succeed();
    }
}
