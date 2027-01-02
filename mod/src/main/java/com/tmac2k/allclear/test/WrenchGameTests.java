package com.tmac2k.allclear.test;

import com.mojang.authlib.GameProfile;
import com.tmac2k.allclear.sky.Canopy;
import com.tmac2k.allclear.sky.Ship;
import com.tmac2k.allclear.worldgen.design.CanopyStation;
import com.tmac2k.allclear.worldgen.design.Porchlight;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * On the Porchlight and CANOPY the machines can be taken, and the hull, doors and controls can't: asked with the mods' own
 * wrenches, and by hand. What is kept is also stood on open ground and wrenched there, so a wrench that does nothing proves
 * nothing.
 * Runs only with the mods loaded: {@code tools/wrench-check.sh}, not with the other tests.
 */
@GameTestHolder("allclear_wrench")
@PrefixGameTestTemplate(false)
public final class WrenchGameTests {
    private WrenchGameTests() {}

    private static final String PLATFORM = "platform";
    private static final String[] TOOLS = {"mekanism:configurator", "powah:wrench", "create:wrench", "ae2:certus_quartz_wrench", "refinedstorage:wrench",
            "mekanism:basic_tier_installer", "mekanism:advanced_tier_installer"};

    private static String id(BlockState s) {
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
    }

    private static ItemStack tool(GameTestHelper h, String id) {
        ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
        h.assertTrue(!s.isEmpty(), id + " is not installed");
        if (id.equals("mekanism:configurator")) {
            // Turned to its wrench, as a player does with the mode key.
            for (int i = 0; i < 12 && !s.canPerformAction(ItemAbility.get("wrench_dismantle")); i++) {
                try {
                    var mode = s.getItem().getClass().getMethod("changeMode", net.minecraft.world.entity.player.Player.class, ItemStack.class, int.class,
                            Class.forName("mekanism.common.item.interfaces.IModeItem$DisplayChange"));
                    mode.invoke(s.getItem(), player(h.getLevel()), s, 1, Class.forName("mekanism.common.item.interfaces.IModeItem$DisplayChange").getEnumConstants()[0]);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
            h.assertTrue(s.canPerformAction(ItemAbility.get("wrench_dismantle")), "the configurator has a wrench mode");
        }
        return s;
    }

    private static FakePlayer player(ServerLevel level) {
        return FakePlayerFactory.get(level, new GameProfile(UUID.fromString("7a3c2c1e-0f0e-4d5b-9a55-3d1a5c1b9e01"), "WrenchCheck"));
    }

    /** One right-click, through the game's own handling. Whether the block is another afterwards. */
    private static boolean wrenched(ServerLevel level, BlockPos pos, ItemStack tool, boolean sneak) {
        FakePlayer p = player(level);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
        p.setShiftKeyDown(sneak);
        p.setPose(sneak ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING);
        p.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
        BlockState before = level.getBlockState(pos);
        p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        boolean gone = level.getBlockState(pos).getBlock() != before.getBlock();
        // A block that stays while the player gets one is a block made from nothing.
        for (ItemStack s : p.getInventory().items)
            if (!gone && !s.isEmpty() && !s.is(tool.getItem())) throw new net.minecraft.gametest.framework.GameTestAssertException(tool + " made " + s + " out of " + id(before));
        return gone;
    }

    /** One block mined by hand, through the game's own handling. Whether it is gone. */
    private static boolean mined(ServerLevel level, BlockPos pos) {
        FakePlayer p = player(level);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
        p.setShiftKeyDown(false);
        p.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
        BlockState before = level.getBlockState(pos);
        p.gameMode.destroyBlock(pos);
        return level.getBlockState(pos).getBlock() != before.getBlock();
    }

    /** One of each kind of block in the box that passes, from other mods or one of the vanilla parts a wrench can lift. */
    private static Map<String, BlockPos> kinds(ServerLevel level, BlockPos a, BlockPos b, java.util.function.Predicate<BlockPos> which) {
        Map<String, BlockPos> kinds = new LinkedHashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(a, b)) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || kinds.containsKey(id(s))) continue;
            boolean vanilla = s.is(Blocks.REDSTONE_LAMP) || s.is(net.minecraft.tags.BlockTags.BUTTONS) || s.is(Blocks.LEVER);
            if ((vanilla || com.tmac2k.allclear.world.Fixtures.fromAnotherMod(s)) && which.test(p)) kinds.put(id(s), p.immutable());
        }
        return kinds;
    }

    private static void check(GameTestHelper h, String site, BlockPos a, BlockPos b, java.util.function.Predicate<BlockPos> own,
            java.util.function.Predicate<BlockPos> keeps, int machines, Set<String> mustTake) {
        ServerLevel level = h.getLevel();
        h.assertTrue(!player(level).isCreative(), "the player is in survival");
        com.tmac2k.allclear.world.AllClearState.get(level).setChapter(20);          // the chapter locks are off: a player this far on can use every one of these tools
        StringBuilder bad = new StringBuilder();

        // Kept: no tool takes it, nor a pickaxe.
        Map<String, BlockPos> kept = kinds(level, a, b, keeps);
        BlockPos open = h.absolutePos(new BlockPos(1, 3, 1));
        Set<String> took = new TreeSet<>();
        for (var kind : kept.entrySet()) {
            BlockPos at = kind.getValue();
            BlockState was = level.getBlockState(at);
            for (String name : TOOLS) {
                ItemStack tool = tool(h, name);
                boolean sneak = !name.contains("installer");
                level.setBlock(open, was, 2 | 16);
                if (wrenched(level, open, tool, sneak)) took.add(name + " > " + kind.getKey());
                level.setBlock(open, Blocks.AIR.defaultBlockState(), 2 | 16);
                if (wrenched(level, at, tool, sneak)) bad.append("\n  ").append(name).append(" took ").append(kind.getKey());
                level.setBlock(at, was, 2 | 16);
            }
            if (mined(level, at)) bad.append("\n  a pickaxe took ").append(kind.getKey());
            level.setBlock(at, was, 2 | 16);
        }

        // Machines: a pickaxe takes every kind, and the configurator every one of Mekanism's that it could anywhere else.
        Map<String, BlockPos> free = kinds(level, a, b, p -> own.test(p) && !keeps.test(p));
        int wrenched = 0;
        for (var kind : free.entrySet()) {
            BlockPos at = kind.getValue();
            BlockState was = level.getBlockState(at);
            for (String name : new String[]{"mekanism:configurator", "powah:wrench", "create:wrench"}) {
                ItemStack tool = tool(h, name);
                level.setBlock(open, was, 2 | 16);
                boolean could = wrenched(level, open, tool, true);
                level.setBlock(open, Blocks.AIR.defaultBlockState(), 2 | 16);
                boolean did = wrenched(level, at, tool, true);
                if (did) wrenched++;
                if (could != did) bad.append("\n  ").append(name).append(could ? " can't take " : " only here takes ").append(kind.getKey()).append(" at ").append(at.toShortString());
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
                level.setBlock(at, was, 2 | 16);
            }
            level.setBlock(open, was, 2 | 16);
            boolean could = mined(level, open);
            level.setBlock(open, Blocks.AIR.defaultBlockState(), 2 | 16);
            if (mined(level, at) != could) bad.append("\n  a pickaxe can't take ").append(kind.getKey());
            if (!could) com.tmac2k.allclear.AllClear.LOGGER.info("[WRENCH] not minable anywhere by this player: {}", kind.getKey());
            level.setBlock(at, was, 2 | 16);
        }
        com.tmac2k.allclear.AllClear.LOGGER.info("[WRENCH] {}: kept {}; to take {} ({} by wrench): {}; on open ground: {}", site, kept.keySet(), free.size(), wrenched, free.keySet(), took);
        h.assertTrue(bad.isEmpty(), site + ":" + bad);
        h.assertTrue(free.size() >= machines && wrenched > 0, site + " has its machines to take, got " + free.size());
        for (String must : mustTake) h.assertTrue(took.contains(must), "the check proves nothing: on open ground nothing did " + must + ", only " + took);
    }

    @GameTest(template = PLATFORM, batch = "wrench_ship", timeoutTicks = 1200)
    public static void thePorchlightsMachinesCanBeTakenAndItsHullCannot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        BlockPos o = new BlockPos(at.getX() & ~15, Ship.BASE_Y, at.getZ() + 4000 & ~15);
        Ship.place(level, o);
        Ship.drawNow(level);
        check(h, "Porchlight", o.offset(Porchlight.MIN_X, 0, Porchlight.MIN_Z), o.offset(Porchlight.MAX_X, Porchlight.TOP, Porchlight.MAX_Z), p -> Ship.isHull(level, p), p -> Ship.keeps(level, p), 40,
                Set.of("create:wrench > minecraft:stone_button"));
        // What a player puts aboard is still theirs to take up.
        BlockPos own = o.offset(40, Porchlight.DECK2 + 1, -8);
        level.setBlock(own, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanism:crusher")).defaultBlockState(), 3);
        h.assertTrue(!Ship.isHull(level, own) && wrenched(level, own, tool(h, "mekanism:configurator"), true), "a player's own machine aboard comes up");
        h.succeed();
    }

    @GameTest(template = PLATFORM, batch = "wrench_canopy", timeoutTicks = 2400)
    public static void canopysMachinesCanBeTakenAndItsHullCannot(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos o = CanopyGameTests.station(h, true);
        check(h, "CANOPY", o.offset(CanopyStation.MIN_X, CanopyStation.MIN_Y, CanopyStation.MIN_Z), o.offset(CanopyStation.MAX_X, CanopyStation.MAX_Y, CanopyStation.MAX_Z), p -> Canopy.isHull(level, p), p -> Canopy.keeps(level, p), 40,
                Set.of("create:wrench > minecraft:polished_blackstone_button", "create:wrench > minecraft:lever", "create:wrench > minecraft:redstone_lamp", "create:wrench > create:cuckoo_clock"));
        h.assertTrue(CanopyGameTests.wayOutWhenStripped(level) == null, "with its machines taken the hull is open at " + CanopyGameTests.wayOutWhenStripped(level));
        CanopyGameTests.force(level, o, false);
        h.succeed();
    }
}
