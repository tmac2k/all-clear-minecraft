package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.registry.KeystoneParts;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.CrewChannels;
import com.tmac2k.allclear.story.CrewJobs;
import com.tmac2k.allclear.story.CrewTalk;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.story.UplinkTuning;
import com.tmac2k.allclear.world.AllClearState;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wave 2: thought arguments and crew voices (C0), the crew as people (C1), the crew band (C2), crew jobs (C3). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class CrewGameTests {
    private static final String PLATFORM = "platform";

    private CrewGameTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setPos(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        return p;
    }

    private static CrewEntity crew(GameTestHelper h, int variant, BlockPos rel) {
        CrewEntity c = ModEntities.CREW.get().spawn(h.getLevel(), h.absolutePos(rel), MobSpawnType.EVENT);
        c.setVariant(variant);
        c.stayHome(h.absolutePos(rel));
        c.setNoAi(true);
        return c;
    }

    /** C0: a crew line's name survives the logout save and the wire; the player's own thoughts never carry one. */
    @GameTest(template = PLATFORM, batch = "crew_args")
    public static void thoughtArgsSurvive(GameTestHelper h) {
        h.assertTrue(List.of("Sam").equals(Thoughts.roundTrip("crew_channel_frag_5", Thoughts.crew(1), "Sam")), "args lost in the logout save");
        h.assertTrue(Thoughts.roundTrip("dawn", Thoughts.SELF, "Sam").isEmpty(), "a thought of my own carried a name");
        h.assertTrue(List.of().equals(Thoughts.roundTrip("crew_voss_idle", Thoughts.crew(2))), "a line without args grew some");
        var sent = new StoryNetwork.Thought("thought.allclear.crew_channel_frag_5", Thoughts.crew(1), List.of("Sam"));
        var buf = io.netty.buffer.Unpooled.buffer();
        StoryNetwork.Thought.CODEC.encode(buf, sent);
        h.assertTrue(sent.equals(StoryNetwork.Thought.CODEC.decode(buf)), "the thought packet didn't round-trip");
        h.succeed();
    }

    /** C1: freeing Castillo first still plays Castillo's line; the fifth out brings Haddad's. */
    @GameTest(template = PLATFORM, batch = "crew_freed")
    public static void freedByPerson(GameTestHelper h) {
        ServerPlayer p = player(h);
        CrewTalk.freed(p, 3, 1);
        h.assertTrue(Thoughts.queuedIds(p).contains("crew_castillo_freed"), "Castillo's line didn't play: " + Thoughts.queuedIds(p));
        h.assertTrue(Thoughts.queuedIds(p).contains("crew_name_castillo"), "no thought of who it was");
        CrewTalk.freed(p, 2, 5);
        h.assertTrue(Thoughts.queuedIds(p).contains("crew_all_out"), "the fifth out didn't bring Haddad's line");
        h.succeed();
    }

    /** C1: sneak-use toggles follow and stay; plain use talks and leaves them be. */
    @GameTest(template = PLATFORM, batch = "crew_use")
    public static void sneakTogglesPlainTalks(GameTestHelper h) {
        ServerPlayer p = player(h);
        CrewEntity c = crew(h, 4, new BlockPos(2, 2, 2));
        h.assertTrue(c.getCrewState() == CrewEntity.State.SETTLED, "not settled to start");
        c.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(c.getCrewState() == CrewEntity.State.SETTLED, "plain use moved them");
        h.assertTrue(Thoughts.queuedIds(p).contains("crew_mori_freed"), "plain use didn't talk: " + Thoughts.queuedIds(p));
        p.setShiftKeyDown(true);
        c.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(c.getCrewState() == CrewEntity.State.FOLLOWING, "sneak-use didn't toggle follow");
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(AllClear.MODID, "crew_patch_4"))));
        c.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(Thoughts.queuedIds(p).contains("crew_mori_patch"), "their patch got no line");
        h.succeed();
    }

    /** C1: two crew by the Keystone argue twice; the ending line is only for the ending argued for. */
    @GameTest(template = PLATFORM, batch = "crew_keystone")
    public static void crewAtTheKeystone(GameTestHelper h) {
        ServerPlayer p = player(h);
        crew(h, 2, new BlockPos(3, 2, 1));
        crew(h, 5, new BlockPos(1, 2, 3));
        h.assertTrue(CrewTalk.keystone(p) == 2, "two crew should speak at the Keystone");
        h.assertTrue(CrewTalk.keystone(p) == 0, "the Keystone lines came twice");
        h.assertTrue(CrewTalk.endingLine(p, "destroy"), "Voss had nothing for Destroy");
        h.assertFalse(CrewTalk.endingLine(p, "cure"), "a line for Cure with Castillo not there");
        h.succeed();
    }

    /** C2: the band needs a helmet, night, height and open sky; the facility gets no more fragments once you're in. */
    @GameTest(template = PLATFORM, batch = "crew_band")
    public static void theCrewBand(GameTestHelper h) {
        ServerPlayer p = player(h);
        var level = h.getLevel();
        long time = level.getDayTime();
        try {
            level.setDayTime(time - time % 24000L + 18000L);
            for (var slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                String piece = switch (slot) { case HEAD -> "helmet"; case CHEST -> "chestplate"; case LEGS -> "leggings"; default -> "boots"; };
                p.setItemSlot(slot, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(AllClear.MODID, "cradlium_" + piece))));
            }
            h.assertTrue(CrewChannels.due(p) == 0, "fragment one isn't due in a full Cradle suit");
            if (p.getBlockY() < CrewChannels.MIN_Y) h.assertFalse(CrewChannels.canHear(p), "heard low down");
            p.setPos(p.getX(), 200, p.getZ());
            if (!level.isRaining()) h.assertTrue(CrewChannels.canHear(p), "not heard high under open sky at night");
            CrewChannels.play(p, 0);
            h.assertTrue(CrewChannels.heard(p, 5), "Haddad's fragment didn't count");
            Story.award(p, "choir_broken");
            h.assertTrue(CrewChannels.due(p) == 1, "fragment two isn't due");
            Story.award(p, "facility_entered");
            h.assertTrue(CrewChannels.due(p) == -1, "a fragment after the facility");
        } finally {
            level.setDayTime(time);
        }
        h.succeed();
    }

    /** C3: Voss tunes the Uplink by the relay only with the Quantum Computer formed; trades only take what they pay for. */
    @GameTest(template = PLATFORM, batch = "crew_jobs")
    public static void crewJobs(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        boolean hadQuantum = state.has(UplinkTuning.QUANTUM);
        try {
            if (hadQuantum) state.forgetOnce(UplinkTuning.QUANTUM);
            CrewEntity voss = crew(h, 2, new BlockPos(2, 2, 2));
            h.setBlock(new BlockPos(4, 2, 2), StoryItems.RELAY.get().defaultBlockState());
            h.setBlock(new BlockPos(2, 2, 4), Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) h.getBlockEntity(new BlockPos(2, 2, 4));
            chest.setItem(0, new ItemStack(KeystoneParts.MARIAN_UPLINK.get()));
            h.assertFalse(CrewJobs.work(h.getLevel(), voss, 2, 1), "tuned with no Quantum Computer");
            state.firstTime(UplinkTuning.QUANTUM);
            h.assertTrue(CrewJobs.work(h.getLevel(), voss, 2, 1), "Voss didn't tune it");
            h.assertTrue(UplinkTuning.isTuned(chest.getItem(0)), "the Uplink isn't tuned");
            h.assertFalse(CrewJobs.work(h.getLevel(), voss, 2, 2), "tuned twice");
            chest.clearContent();
            chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
            chest.setItem(1, new ItemStack(Items.GOLD_INGOT, 5));
            h.assertTrue(CrewJobs.trade(chest, 4, new ItemStack(Items.EMERALD), new CrewJobs.Need(s -> s.is(Items.DIAMOND), 1),
                    new CrewJobs.Need(s -> s.is(Items.GOLD_INGOT), 1)), "no trade");
            int emeralds = 0, gold = 0, diamonds = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                var s = chest.getItem(i);
                if (s.is(Items.EMERALD)) emeralds += s.getCount();
                if (s.is(Items.GOLD_INGOT)) gold += s.getCount();
                if (s.is(Items.DIAMOND)) diamonds += s.getCount();
            }
            h.assertTrue(emeralds == 3 && gold == 2 && diamonds == 0, "trade off: " + emeralds + " out, " + gold + " gold, " + diamonds + " diamonds left");
        } finally {
            if (!hadQuantum) state.forgetOnce(UplinkTuning.QUANTUM);
            else state.firstTime(UplinkTuning.QUANTUM);
        }
        h.succeed();
    }
}
