package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.cradle.CradleControls.How;
import com.tmac2k.allclear.cradle.kit.Kit;
import com.tmac2k.allclear.cradle.kit.Props;
import com.tmac2k.allclear.worldgen.Builder;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** CRADLE-01's kit without the other mods: its switches, and that every prop set can be drawn with what the game itself has. The full pack's own checks are in {@code tools/cradle-check.sh}. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CradleKitGameTests {
    private CradleKitGameTests() {}

    private static void click(ServerLevel level, String who, BlockPos at) {
        var p = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(who.getBytes()), who));
        p.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 1.5);
        p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.SOUTH, at, false));
    }

    private static boolean lit(ServerLevel level, BlockPos p) { return level.getBlockState(p).getValue(RedstoneLampBlock.LIT); }

    @GameTest(template = "platform", timeoutTicks = 100)
    public static void cradleSwitchesAreOneForAllAndRemember(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        String id = "test:" + at.toShortString();
        BlockPos[] lever = {at, at.offset(1, 0, 0), at.offset(2, 0, 0)}, lamp = {at.above(), at.offset(1, 1, 0), at.offset(2, 1, 0)};
        How[] how = {How.FLIP, How.PRESS, How.ONCE};
        var off = Blocks.REDSTONE_LAMP.defaultBlockState();
        for (int i = 0; i < 3; i++) {
            level.setBlock(lever[i].below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(lever[i], Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR), Block.UPDATE_ALL);
            CradleControls.bind(level, lever[i], id + i, how[i]);
            CradleControls.show(level, lamp[i], id + i, off, off.setValue(RedstoneLampBlock.LIT, true));
        }
        click(level, "Ada", lever[0]);
        h.assertTrue(lit(level, lamp[0]) && level.getBlockState(lever[0]).getValue(LeverBlock.POWERED), "one click turns the lever and its lamp on");
        h.assertFalse(lit(level, lamp[1]), "and no other lamp");
        click(level, "Ben", lever[0]);
        h.assertFalse(lit(level, lamp[0]), "another player's click turns it off");
        click(level, "Ben", lever[0]);
        click(level, "Ben", lever[1]);
        click(level, "Ada", lever[2]);
        click(level, "Ben", lever[2]);
        h.assertTrue(lit(level, lamp[1]) && lit(level, lamp[2]), "a bell rings; a once-only switch stays on when clicked again");

        var saved = CradleControls.Data.load(CradleControls.Data.get(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        String again = saved.save(new CompoundTag(), level.registryAccess()).getList("On", 8).toString();
        h.assertTrue(again.contains(id + 0) && again.contains(id + 2) && !again.contains(id + 1), "on and once-only are saved, a ringing bell is not: " + again);

        h.runAfterDelay(30, () -> {
            h.assertFalse(lit(level, lamp[1]), "the bell stops");
            level.setBlock(lever[0], Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            click(level, "Ada", lever[0]);
            h.assertTrue(CradleControls.on(level, id + 0) && level.getBlockState(lever[0]).is(Blocks.OAK_PLANKS), "a block a player put there is theirs and works nothing");
            h.succeed();
        });
    }

    @GameTest(template = "platform", timeoutTicks = 100)
    public static void cradlePropsDrawWithoutOtherMods(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(0, 0, 0)).offset(0, 60, 0);
        Builder b = Builder.live(h.getLevel(), BoundingBox.fromCorners(at.offset(-8, -1, -8), at.offset(8, 8, 8)), at, Rotation.NONE);
        h.assertTrue(Props.ALL.size() >= 60, "at least sixty prop sets, there are " + Props.ALL.size());
        for (var s : Props.ALL.values()) for (int k = 0; k < 3; k++) for (Direction way : Direction.Plane.HORIZONTAL) s.draw().draw(Kit.at(b, 0, 0, 0, way), k);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, -1, -8), at.offset(8, 8, 8))) h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(at).inflate(10), e -> e instanceof net.minecraft.world.entity.decoration.ItemFrame || e instanceof net.minecraft.world.entity.decoration.ArmorStand).forEach(net.minecraft.world.entity.Entity::discard);
        h.succeed();
    }
}
