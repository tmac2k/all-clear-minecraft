package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.recipe.ProvenanceShapedRecipe;
import com.tmac2k.allclear.registry.ModComponents;
import com.tmac2k.allclear.story.BlackBox;
import com.tmac2k.allclear.story.Bribes;
import com.tmac2k.allclear.story.Endings;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryEvents;
import com.tmac2k.allclear.world.AllClearState;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wave 2: STEWARD's bribes (D6) and the black box (E S1). */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class BribesAndBlackBoxGameTests {
    private static final String PLATFORM = "platform";

    private BribesAndBlackBoxGameTests() {}

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setPos(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        return p;
    }

    /** The test server has none of the machine mods, so vanilla items stand in for the offer list. */
    private static final Bribes.Offer[] TEST_OFFERS = {
            new Bribes.Offer("minecraft:blaze_rod", 1, "minecraft:diamond", ""),
            new Bribes.Offer("minecraft:ender_pearl", 2, "minecraft:emerald", ""),
    };

    /** Pick skips what's already made; no offer once ARGUS is down. */
    @GameTest(template = PLATFORM, batch = "bribe_pick")
    public static void bribesOfferWhatYouLack(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack first = Bribes.pick(p, TEST_OFFERS);
        h.assertTrue(first != null && first.is(Items.BLAZE_ROD) && Bribes.marks(first) == 1, "the first offer should be a marked blaze rod");
        p.getInventory().add(new ItemStack(Items.DIAMOND));
        ItemStack second = Bribes.pick(p, TEST_OFFERS);
        h.assertTrue(second != null && second.is(Items.ENDER_PEARL) && second.getCount() == 2, "held parts weren't skipped");
        AllClearState state = AllClearState.get(h.getLevel());
        int chapter = state.getChapter(), act = state.getAct();
        boolean argus = state.has("argus_down");
        try {
            state.setChapter(6);
            if (argus) state.forgetOnce("argus_down");
            h.assertTrue(Bribes.offer(p, null, TEST_OFFERS), "no offer in chapter 6");
            state.firstTime("argus_down");
            h.assertFalse(Bribes.offer(p, null, TEST_OFFERS), "an offer with ARGUS down");
        } finally {
            if (!argus) state.forgetOnce("argus_down");
            state.setChapter(chapter);
            state.setAct(act);
        }
        h.succeed();
    }

    /** Accepting: what was offered, marked, and readiness up 5 at once. */
    @GameTest(template = PLATFORM, batch = "bribe_accept")
    public static void acceptingCostsReadiness(GameTestHelper h) {
        AllClearState state = AllClearState.get(h.getLevel());
        int readiness = state.getReadiness();
        state.setReadiness(30);
        try {
            ServerPlayer p = player(h);
            Story.award(p, "the_reveal");
            var d = StoryEvents.data(p);
            d.putLong("BribeAt", h.getLevel().getGameTime() - 100000);      // however long ago: it does not expire
            d.putLong("BribePos", p.blockPosition().asLong());
            d.putString("BribeItem", "minecraft:ender_pearl");
            d.putInt("BribeCount", 2);
            h.assertTrue(Bribes.accept(p), "couldn't accept");
            h.assertTrue(state.getReadiness() == 35, "readiness should be 35, is " + state.getReadiness());
            boolean marked = false;
            for (ItemStack s : p.getInventory().items) if (s.is(Items.ENDER_PEARL) && s.getCount() == 2 && Bribes.marks(s) == 1) marked = true;
            h.assertTrue(marked, "no marked part in the pack");
            h.assertFalse(Bribes.accept(p), "accepted twice");
        } finally {
            state.setReadiness(readiness);
        }
        h.succeed();
    }

    /** The mark carries through crafting and sums; Amend closes for a marked Keystone. */
    @GameTest(template = PLATFORM, batch = "bribe_mark")
    public static void theMarkCarriesToTheKeystone(GameTestHelper h) {
        var recipe = new ProvenanceShapedRecipe("", CraftingBookCategory.MISC,
                ShapedRecipePattern.of(Map.of('A', Ingredient.of(Items.STICK)), "AA"), new ItemStack(Items.DIAMOND), true);
        ItemStack a = new ItemStack(Items.STICK), b = new ItemStack(Items.STICK);
        a.set(ModComponents.STEWARD_MADE.get(), 1);
        b.set(ModComponents.STEWARD_MADE.get(), 3);
        var input = CraftingInput.of(2, 1, List.of(a, b));
        h.assertTrue(recipe.matches(input, h.getLevel()), "the recipe doesn't match");
        h.assertTrue(Bribes.marks(recipe.assemble(input, h.getLevel().registryAccess())) == 4, "the marks didn't sum");
        var clean = CraftingInput.of(2, 1, List.of(new ItemStack(Items.STICK), new ItemStack(Items.STICK)));
        h.assertTrue(Bribes.marks(recipe.assemble(clean, h.getLevel().registryAccess())) == 0, "a clean craft got a mark");
        ServerPlayer p = player(h);
        for (String e : new String[] {"crew_all", "report_warned", "directive_read"}) Story.award(p, e);
        h.assertTrue(Endings.available(p, "amend"), "Amend closed with a clean Keystone");
        StoryEvents.data(p).putBoolean("KeystoneSteward", true);
        h.assertFalse(Endings.available(p, "amend"), "Amend open with STEWARD's work in the Keystone");
        h.succeed();
    }

    private static List<String> lines() throws java.io.IOException {
        BlackBox.flushNow();
        Path f = BlackBox.file();
        return f == null || !Files.exists(f) ? List.of() : Files.readAllLines(f, StandardCharsets.UTF_8);
    }

    /** One story line an award; nothing while off; stuck after 25 active minutes, not after idling; deaths say what and where. */
    @GameTest(template = PLATFORM, batch = "blackbox", timeoutTicks = 200)
    public static void theBlackBoxRecords(GameTestHelper h) throws Exception {
        var server = h.getLevel().getServer();
        Path tmp = Files.createTempDirectory("allclear-blackbox-test");
        BlackBox.stop(server);
        BlackBox.rootOverride = tmp;
        try {
            BlackBox.start(server);
            h.assertTrue(BlackBox.isOn(), "the box didn't start");
            ServerPlayer p = player(h);
            Story.award(p, "part_crystal");
            long story = lines().stream().filter(l -> l.contains("\"type\":\"story\"") && l.contains("\"event\":\"part_crystal\"")).count();
            h.assertTrue(story == 1, "expected one story line, got " + story);
            BlackBox.stop(server);
            int before = lines().size();
            Story.award(p, "part_mast");
            h.assertTrue(lines().size() == before, "the box wrote while off");
            BlackBox.start(server);
            ServerPlayer idle = player(h);
            long t0 = 1_000_000L;
            Vec3 at = p.position();
            for (int s = 0; s <= 25 * 60 + 5; s++) {
                if (s % 60 == 0) p.setPos(at.add((s / 60) % 2 == 0 ? 3 : 0, 0, 0));
                BlackBox.secondTick(p, t0 + s * 1000L);
                BlackBox.secondTick(idle, t0 + s * 1000L);
            }
            String name = p.getGameProfile().getName(), idleName = idle.getGameProfile().getName();
            List<String> all = lines();
            h.assertTrue(all.stream().anyMatch(l -> l.contains("\"type\":\"stuck\"") && l.contains("\"p\":\"" + name + "\"")), "no stuck line after 25 active minutes");
            if (!name.equals(idleName))
                h.assertFalse(all.stream().anyMatch(l -> l.contains("\"type\":\"stuck\"") && l.contains("\"p\":\"" + idleName + "\"")), "a stuck line while idle");
            BlackBox.death(p, h.getLevel().damageSources().fall());
            h.assertTrue(lines().stream().anyMatch(l -> l.contains("\"type\":\"death\"") && l.contains("\"cause\":\"minecraft:fall\"") && l.contains("\"obj\"")),
                    "the death line lacks its cause or objective");
            var fold = BlackBox.fold(List.of("{\"type\":\"session\",\"what\":\"start\",\"gt\":0}", "not json",
                    "{\"type\":\"death\",\"gt\":1200,\"ch\":2,\"cause\":\"minecraft:fall\"}", "{\"type\":\"leave\",\"gt\":2400,\"active\":7}"));
            h.assertTrue(fold.sessions() == 1 && fold.activeMinutes() == 7 && fold.causes().getOrDefault("fall", 0) == 1, "the fold is off: " + fold);
        } finally {
            BlackBox.stop(server);
            BlackBox.rootOverride = null;
            BlackBox.start(server);
        }
        h.succeed();
    }
}
