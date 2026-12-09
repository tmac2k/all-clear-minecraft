package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.FacsimileEntity.SquadKind;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.story.FacsimileScaling;
import com.tmac2k.allclear.story.StewardFight;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wave 2 of the holistic proposals (docs/proposals): STEWARD's forces scale (B1), and the rest of the mid-game core. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class WaveTwoGameTests {
    private static final String PLATFORM = "platform";

    private WaveTwoGameTests() {}

    static FacsimileEntity squad(GameTestHelper h, SquadKind kind, BlockPos rel) {
        FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(h.getLevel(), h.absolutePos(rel), MobSpawnType.EVENT);
        f.setRole(FacsimileEntity.Role.SQUAD);
        f.setKind(kind);
        f.setNoAi(true);
        return f;
    }

    /** The table: milestone 7 is 90 health, by kind; a Likeness keeps its own; scaling once. */
    @GameTest(template = PLATFORM, batch = "wave2_scaling")
    public static void facsimilesScaleWithTheStory(GameTestHelper h) {
        FacsimileEntity brawler = squad(h, SquadKind.BRAWLER, new BlockPos(1, 2, 1));
        FacsimileScaling.apply(brawler, 7);
        h.assertTrue(Math.abs(brawler.getMaxHealth() - 90) < 0.01, "milestone 7 brawler should have 90, got " + brawler.getMaxHealth());
        h.assertTrue(Math.abs(FacsimileScaling.melee(brawler) - 6.5F) < 0.01, "milestone 7 melee should be 6.5");
        FacsimileEntity gunner = squad(h, SquadKind.GUNNER, new BlockPos(2, 2, 1));
        FacsimileScaling.apply(gunner, 7);
        h.assertTrue(Math.abs(gunner.getMaxHealth() - 63) < 0.01, "a Gunner is 0.7 of the table, got " + gunner.getMaxHealth());
        FacsimileEntity bulwark = squad(h, SquadKind.BULWARK, new BlockPos(3, 2, 1));
        FacsimileScaling.apply(bulwark, 9);
        h.assertTrue(Math.abs(bulwark.getMaxHealth() - 143) < 0.01, "a milestone 9 Bulwark is 1.3 x 110, got " + bulwark.getMaxHealth());
        FacsimileEntity likeness = squad(h, SquadKind.BRAWLER, new BlockPos(1, 2, 3));
        likeness.setCustomName(net.minecraft.network.chat.Component.literal("Someone"));
        double before = likeness.getMaxHealth();
        FacsimileScaling.apply(likeness, 7);
        h.assertTrue(likeness.getMaxHealth() == before, "a Likeness keeps its tuned health");
        h.assertTrue(StewardFight.unitSource(h.getLevel(), brawler, brawler).is(StewardFight.FLOORED), "unit damage isn't floored");
        h.succeed();
    }

    /** A milestone 7 blow on a player in full Vigil lands 2.6 (the 40% floor of 6.5); a raised shield takes all of it. */
    @GameTest(template = PLATFORM, batch = "wave2_melee")
    public static void aBlowLandsThroughTheSuit(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        FacilityDefensesGameTests.vigil(p);
        p.doTick();   // armour attributes follow equipment on a tick
        p.setHealth(20F);
        FacsimileEntity f = squad(h, SquadKind.BRAWLER, new BlockPos(1, 2, 2));
        FacsimileScaling.apply(f, 7);
        p.setPos(f.getX(), f.getY(), f.getZ() + 1.5);
        f.doHurtTarget(p);
        float took = 20F - p.getHealth();
        h.assertTrue(Math.abs(took - 2.6F) < 0.05F, "a milestone 7 blow through Vigil should take 2.6, took " + took);
        h.succeed();
    }

    /** B4: heat is the square-root curve, capped; baffles halve and quarter; the pack goes for the machine when it made half the heat. */
    @GameTest(template = PLATFORM, batch = "wave2_noise")
    public static void machinesMakeNoise(GameTestHelper h) {
        h.assertTrue(com.tmac2k.allclear.story.MachineNoise.heatFor(16) == 6, "W 16 should be 6 heat");
        h.assertTrue(com.tmac2k.allclear.story.MachineNoise.heatFor(10000) == com.tmac2k.allclear.story.MachineNoise.CAP, "heat isn't capped");
        h.assertTrue(com.tmac2k.allclear.story.MachineNoise.heatFor(0) == 0, "silence makes heat");
        BlockPos m = new BlockPos(3, 2, 3);
        var level = h.getLevel();
        var baffle = com.tmac2k.allclear.registry.ModBlocks.CRADLIUM_BAFFLE.get().defaultBlockState();
        h.assertTrue(com.tmac2k.allclear.story.MachineNoise.muffle(level, h.absolutePos(m)) == 1F, "muffled with no baffles");
        h.setBlock(m.east(), baffle);
        h.setBlock(m.west(), baffle);
        h.setBlock(m.north(), baffle);
        h.assertTrue(com.tmac2k.allclear.story.MachineNoise.muffle(level, h.absolutePos(m)) == 0.5F, "three baffles should halve it");
        h.setBlock(m.south(), baffle);
        h.setBlock(m.above(), baffle);
        h.assertTrue(com.tmac2k.allclear.story.MachineNoise.muffle(level, h.absolutePos(m)) == 0.25F, "five baffles should quarter it");
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(1, 2, 1)));
        var data = com.tmac2k.allclear.story.StoryEvents.data(p);
        data.putLong(com.tmac2k.allclear.story.MachineNoise.LOUDEST_KEY, h.absolutePos(m).asLong());
        p.getPersistentData().putInt("allclear_heat", 200);
        data.putInt(com.tmac2k.allclear.story.MachineNoise.MACHINE_HEAT_KEY, 60);
        h.assertTrue(com.tmac2k.allclear.story.MachineNoise.packTarget(p, level) == null, "a pack sent at the machine when it made under half the heat");
        data.putInt(com.tmac2k.allclear.story.MachineNoise.MACHINE_HEAT_KEY, 120);
        h.assertTrue(h.absolutePos(m).equals(com.tmac2k.allclear.story.MachineNoise.packTarget(p, level)), "the pack should go for the loudest machine");
        h.succeed();
    }

    /** B4: a flood strip lights at night while it has power, and only then. */
    @GameTest(template = PLATFORM, batch = "wave2_flood")
    public static void floodStripLightsAtNight(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, com.tmac2k.allclear.registry.ModBlocks.FLOOD_STRIP.get().defaultBlockState());
        var be = (com.tmac2k.allclear.block.FloodStripBlockEntity) h.getBlockEntity(at);
        var state = h.getBlockState(at);
        boolean night = com.tmac2k.allclear.block.FloodStripBlockEntity.night(h.getLevel());
        com.tmac2k.allclear.block.FloodStripBlockEntity.serverTick(h.getLevel(), h.absolutePos(at), state, be);
        h.assertFalse(h.getBlockState(at).getValue(com.tmac2k.allclear.block.FloodStripBlock.LIT), "lit with no power");
        be.energy().receiveEnergy(1000, false);
        com.tmac2k.allclear.block.FloodStripBlockEntity.serverTick(h.getLevel(), h.absolutePos(at), h.getBlockState(at), be);
        h.assertTrue(h.getBlockState(at).getValue(com.tmac2k.allclear.block.FloodStripBlock.LIT) == night, "lit should follow the night once powered");
        if (night) h.assertTrue(be.energy().getEnergyStored() == 1000 - com.tmac2k.allclear.block.FloodStripBlockEntity.DRAW, "a lit strip should drink its draw");
        h.succeed();
    }

    /** A Bulwark's panel turns a blow from the front; from behind it lands. */
    @GameTest(template = PLATFORM, batch = "wave2_bulwark")
    public static void theBulwarkMustBeFlanked(GameTestHelper h) {
        ServerPlayer p = FacilityDefensesGameTests.survivor(h);
        p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        FacsimileEntity f = squad(h, SquadKind.BULWARK, new BlockPos(2, 2, 2));
        FacsimileScaling.apply(f, 7);
        f.setYRot(0);
        f.yBodyRot = 0;   // facing +Z
        float full = f.getHealth();
        p.setPos(f.getX(), f.getY(), f.getZ() + 2);
        h.assertFalse(f.hurt(h.getLevel().damageSources().playerAttack(p), 5F), "a blow from the front got through the panel");
        h.assertTrue(f.getHealth() == full, "the panel let damage through");
        p.setPos(f.getX(), f.getY(), f.getZ() - 2);
        f.yBodyRot = 0;
        h.assertTrue(f.hurt(h.getLevel().damageSources().playerAttack(p), 5F), "a blow from behind didn't land");
        h.succeed();
    }
}
