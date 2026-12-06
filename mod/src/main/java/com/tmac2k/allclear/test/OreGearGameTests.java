package com.tmac2k.allclear.test;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.OreGear;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The three ore gear sets (docs/gear-sets.md): Allthemodium's numbers, recipes and tags. */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class OreGearGameTests {
    private OreGearGameTests() {}

    private static double total(Item item, Holder<Attribute> attr, EquipmentSlotGroup slot) {
        double[] sum = {0};
        new ItemStack(item).getAttributeModifiers().forEach(slot, (a, m) -> { if (a.equals(attr)) sum[0] += m.amount(); });
        return sum[0];
    }

    @GameTest(template = "platform", batch = "gear")
    public static void gearUsesAllthemodiumNumbers(GameTestHelper h) {
        // swords: base 1 + damage + tier bonus; speed 4 + modifier
        double[][] sword = {{17, -1.4}, {35, -0.4}, {50, 0.4}};
        int[][] armor = {{4, 9, 7, 4}, {6, 11, 9, 6}, {8, 13, 11, 8}};
        double[] toughness = {5, 9, 15};
        OreGear.Set[] sets = {OreGear.CRADLIUM, OreGear.VIGILITE, OreGear.HEXIUM};
        for (int i = 0; i < 3; i++) {
            OreGear.Set s = sets[i];
            Item sw = s.sword.get();
            h.assertTrue(Math.abs(total(sw, Attributes.ATTACK_DAMAGE, EquipmentSlotGroup.MAINHAND) - sword[i][0]) < 0.01,
                    s.sword.getId() + " damage " + total(sw, Attributes.ATTACK_DAMAGE, EquipmentSlotGroup.MAINHAND));
            h.assertTrue(Math.abs(total(sw, Attributes.ATTACK_SPEED, EquipmentSlotGroup.MAINHAND) - sword[i][1]) < 0.01, s.sword.getId() + " speed");
            h.assertTrue(new ItemStack(sw).has(net.minecraft.core.component.DataComponents.UNBREAKABLE), s.sword.getId() + " should be unbreakable");
            h.assertTrue(new ItemStack(s.pickaxe.get()).isCorrectToolForDrops(Blocks.ANCIENT_DEBRIS.defaultBlockState()), s.pickaxe.getId() + " should mine ancient debris");
            h.assertTrue(new ItemStack(s.pickaxe.get()).getDestroySpeed(Blocks.STONE.defaultBlockState()) >= 15F, s.pickaxe.getId() + " speed");
            Item[] pieces = {s.helmet.get(), s.chestplate.get(), s.leggings.get(), s.boots.get()};
            EquipmentSlotGroup[] slots = {EquipmentSlotGroup.HEAD, EquipmentSlotGroup.CHEST, EquipmentSlotGroup.LEGS, EquipmentSlotGroup.FEET};
            for (int k = 0; k < 4; k++) {
                h.assertTrue(total(pieces[k], Attributes.ARMOR, slots[k]) == armor[i][k], pieces[k] + " armour " + total(pieces[k], Attributes.ARMOR, slots[k]));
                h.assertTrue(total(pieces[k], Attributes.ARMOR_TOUGHNESS, slots[k]) == toughness[i], pieces[k] + " toughness");
            }
            h.assertTrue(new ItemStack(s.sword.get()).is(ItemTags.SWORDS), "swords tag");
            h.assertTrue(new ItemStack(s.helmet.get()).is(ItemTags.HEAD_ARMOR), "head_armor tag");
        }
        var recipes = h.getLevel().getRecipeManager();
        for (String id : new String[] {"cradlium_pickaxe", "vigilite_chestplate", "hexium_sword", "unrefined_vigilite",
                "vigilite_ingot_from_smelting", "hexium_lattice", "hexium_ingot_from_blasting"}) {
            h.assertTrue(recipes.byKey(AllClear.id(id)).isPresent(), "missing recipe " + id);
        }
        h.succeed();
    }

    /** The ladder (docs/questline-review.md): each ore takes the pick before it, and each suit is the last one upgraded. */
    @GameTest(template = "platform", batch = "gear")
    public static void eachOreTakesThePickBeforeIt(GameTestHelper h) {
        var cradlite = com.tmac2k.allclear.registry.StoryItems.CRADLITE_ORE.get().defaultBlockState();
        var vigilite = com.tmac2k.allclear.registry.StoryItems.VIGILITE_ORE.get().defaultBlockState();
        var hexium = com.tmac2k.allclear.registry.StoryItems.HEXIUM_ORE.get().defaultBlockState();
        ItemStack iron = new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE), diamond = new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE),
                netherite = new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE);
        ItemStack cradle = new ItemStack(OreGear.CRADLIUM.pickaxe.get()), vigil = new ItemStack(OreGear.VIGILITE.pickaxe.get()),
                sovereign = new ItemStack(OreGear.HEXIUM.pickaxe.get());

        h.assertFalse(iron.isCorrectToolForDrops(cradlite), "iron should not take Cradlite");
        h.assertTrue(diamond.isCorrectToolForDrops(cradlite), "diamond should take Cradlite");
        h.assertFalse(diamond.isCorrectToolForDrops(vigilite), "diamond should not take Vigilite");
        h.assertFalse(netherite.isCorrectToolForDrops(vigilite), "netherite should not take Vigilite");
        h.assertTrue(cradle.isCorrectToolForDrops(vigilite), "a Cradlium pick should take Vigilite");
        h.assertFalse(cradle.isCorrectToolForDrops(hexium), "a Cradlium pick should not take Hexium");
        h.assertFalse(netherite.isCorrectToolForDrops(hexium), "netherite should not take Hexium");
        h.assertTrue(vigil.isCorrectToolForDrops(hexium), "a Vigilite pick should take Hexium");
        h.assertTrue(sovereign.isCorrectToolForDrops(hexium) && sovereign.isCorrectToolForDrops(vigilite), "a Hexium pick takes both");

        // other mods' hand tools are held to the same rule by the grade tags
        var ladder = com.tmac2k.allclear.story.OreLadder.class;
        h.assertTrue("message.allclear.ladder.cradlium".equals(com.tmac2k.allclear.story.OreLadder.missing(vigilite, diamond)), ladder + ": diamond on Vigilite");
        h.assertTrue("message.allclear.ladder.vigilite".equals(com.tmac2k.allclear.story.OreLadder.missing(hexium, cradle)), ladder + ": Cradlium on Hexium");
        h.assertTrue(com.tmac2k.allclear.story.OreLadder.missing(vigilite, cradle) == null, ladder + ": Cradlium on Vigilite");
        h.assertTrue(com.tmac2k.allclear.story.OreLadder.missing(hexium, vigil) == null, ladder + ": Vigilite on Hexium");
        h.assertTrue(com.tmac2k.allclear.story.OreLadder.missing(cradlite, iron) == null, ladder + ": Cradlite is a plain block tag");
        h.succeed();
    }

    @GameTest(template = "platform", batch = "gear")
    public static void suitsAreUpgradedAtTheSmithingTable(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        for (String metal : new String[] {"cradlium", "vigilite", "hexium"}) {
            for (String piece : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
                var r = recipes.byKey(AllClear.id(metal + "_" + piece));
                h.assertTrue(r.isPresent(), "missing recipe " + metal + "_" + piece);
                h.assertTrue(r.get().value().getType() == net.minecraft.world.item.crafting.RecipeType.SMITHING, metal + "_" + piece + " should be a smithing upgrade");
            }
            h.assertTrue(recipes.byKey(AllClear.id(metal + "_plating")).isPresent(), "missing recipe " + metal + "_plating");
        }
        for (String tier : new String[] {"cradle", "vigil", "sovereign"}) {
            h.assertTrue(recipes.byKey(AllClear.id(tier + "_upgrade_template")).isPresent(), "missing crafted fallback for the " + tier + " upgrade");
            h.assertTrue(recipes.byKey(AllClear.id(tier + "_upgrade_template_copy")).isPresent(), "missing copy recipe for the " + tier + " upgrade");
        }
        // the Cradle upgrade takes the survey suit, and plain iron if the suit was lost
        var base = net.minecraft.tags.ItemTags.create(AllClear.id("suit_base/helmet"));
        h.assertTrue(new ItemStack(com.tmac2k.allclear.registry.SurveySuit.HELMET.get()).is(base), "the survey suit helmet should take the Cradle upgrade");
        h.assertTrue(new ItemStack(net.minecraft.world.item.Items.IRON_HELMET).is(base), "an iron helmet should take the Cradle upgrade");
        h.succeed();
    }

    /**
     * Anything of ours that wears out or gets used up can be made again: every damageable All Clear item, and the
     * flare, is the result of some recipe. A tool that breaks must never be gone for good.
     */
    @GameTest(template = "platform", batch = "gear")
    public static void everythingThatWearsOutCanBeCraftedAgain(GameTestHelper h) {
        var level = h.getLevel();
        var made = new java.util.HashSet<Item>();
        for (var holder : level.getRecipeManager().getRecipes()) {
            var out = holder.value().getResultItem(level.registryAccess());
            if (!out.isEmpty()) made.add(out.getItem());
        }
        var missing = new java.util.ArrayList<String>();
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if (!key.getNamespace().equals(AllClear.MODID)) continue;
            // Flares burn out and aircraft get wrecked: they count as wearing out too.
            boolean wears = new ItemStack(item).isDamageableItem() || java.util.Set.of("flare", "kestrel").contains(key.getPath());
            if (wears && !made.contains(item)) missing.add(key.toString());
        }
        h.assertTrue(missing.isEmpty(), "no recipe makes " + missing);
        h.succeed();
    }

    /**
     * The Keystone takes the Uplink only once it is tuned (by standing at a built Quantum Computer and Assembler
     * Matrix): an Uplink fresh off the bench doesn't fit.
     */
    @GameTest(template = "platform", batch = "gear")
    public static void keystoneNeedsATunedUplink(GameTestHelper h) {
        var level = h.getLevel();
        var recipe = level.getRecipeManager().byKey(AllClear.id("keystone"));
        h.assertTrue(recipe.isPresent(), "no Keystone recipe");
        java.util.function.Function<ItemStack, net.minecraft.world.item.crafting.CraftingInput> grid = uplink -> {
            java.util.function.Function<String, ItemStack> it = id -> new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(AllClear.id(id)));
            return net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.List.of(
                    it.apply("hexium_ingot"), it.apply("mandate_seal"), it.apply("hexium_ingot"),
                    it.apply("concord_seal"), it.apply("cradlium_block"), it.apply("vesper_seal"),
                    uplink, it.apply("sky_vane"), it.apply("keystone_cell")));
        };
        @SuppressWarnings("unchecked")
        var crafting = (net.minecraft.world.item.crafting.Recipe<net.minecraft.world.item.crafting.CraftingInput>) recipe.get().value();
        ItemStack raw = new ItemStack(com.tmac2k.allclear.registry.KeystoneParts.MARIAN_UPLINK.get());
        h.assertFalse(crafting.matches(grid.apply(raw), level), "an untuned Uplink fits the Keystone");
        ItemStack tuned = raw.copy();
        com.tmac2k.allclear.story.UplinkTuning.tune(tuned);
        h.assertTrue(com.tmac2k.allclear.story.UplinkTuning.isTuned(tuned), "tune() didn't mark the Uplink");
        h.assertTrue(crafting.matches(grid.apply(tuned), level), "a tuned Uplink doesn't fit the Keystone");
        h.succeed();
    }

    /** The survey beacon's job on the ladder: it points at the nearest Cradlite below it. */
    @GameTest(template = "platform", batch = "gear")
    public static void beaconSurveysForCradlite(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        var ore = new net.minecraft.core.BlockPos(at.getX() + 6, at.getY() - 3, at.getZ() - 6);   // the test world is flat and shallow
        var before = level.getBlockState(ore);
        var MB = com.tmac2k.allclear.story.MiningBase.class;
        // the flat test world has no Cradlite of its own: plant one block below and to the north-east
        level.setBlockAndUpdate(ore, com.tmac2k.allclear.registry.StoryItems.CRADLITE_ORE.get().defaultBlockState());
        var found = com.tmac2k.allclear.story.MiningBase.survey(level, at);
        level.setBlockAndUpdate(ore, before);
        h.assertTrue(ore.equals(found), MB + ": survey should find the planted ore, got " + found);
        h.assertTrue("ne".equals(com.tmac2k.allclear.story.MiningBase.compass(6, -6)), "east and north should read north-east");
        h.assertTrue("s".equals(com.tmac2k.allclear.story.MiningBase.compass(0, 9)), "positive z should read south");
        h.assertTrue("w".equals(com.tmac2k.allclear.story.MiningBase.compass(-9, 1)), "negative x should read west");
        h.succeed();
    }

    @GameTest(template = "platform", batch = "gear")
    public static void suitIsOnlyAsGoodAsItsWeakestPiece(GameTestHelper h) {
        var SG = com.tmac2k.allclear.story.SuitGates.class;
        var p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) == 0, SG + ": no armour is no suit");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(OreGear.HEXIUM.helmet.get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(OreGear.HEXIUM.chestplate.get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(OreGear.HEXIUM.leggings.get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(OreGear.VIGILITE.boots.get()));
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) == com.tmac2k.allclear.story.SuitGates.VIGIL,
                "Sovereign with Vigil boots should count as Vigil");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(OreGear.HEXIUM.boots.get()));
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) == com.tmac2k.allclear.story.SuitGates.SOVEREIGN,
                "a full Hexium suit is the Sovereign suit");
        h.succeed();
    }

    @GameTest(template = "platform", batch = "gear")
    public static void restlessGrowWithTheStory(GameTestHelper h) {
        var r = com.tmac2k.allclear.registry.ModEntities.RESTLESS.get().create(h.getLevel());
        h.assertTrue(r != null, "no Restless");
        double baseHealth = r.getMaxHealth(), baseDamage = r.getAttributeValue(Attributes.ATTACK_DAMAGE);
        com.tmac2k.allclear.story.RestlessScaling.apply(r, 6);
        h.assertTrue(Math.abs(r.getMaxHealth() - baseHealth * 2.5) < 0.01, "milestone 6 should be 2.5x health, got " + r.getMaxHealth());
        h.assertTrue(Math.abs(r.getAttributeValue(Attributes.ATTACK_DAMAGE) - baseDamage * 2.8) < 0.01, "milestone 6 should be 2.8x damage");
        h.assertTrue(Math.abs(r.getHealth() - r.getMaxHealth()) < 0.01, "a scaled Restless spawns at full health");
        com.tmac2k.allclear.story.RestlessScaling.apply(r, 9);
        h.assertTrue(Math.abs(r.getMaxHealth() - baseHealth * 3.25) < 0.01, "scaling replaces, never stacks");
        h.succeed();
    }

    private static void wear(net.minecraft.world.entity.player.Player p, OreGear.Set s) {
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(s.helmet.get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(s.chestplate.get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(s.leggings.get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(s.boots.get()));
    }

    @GameTest(template = "platform", batch = "gear")
    public static void facilityFieldTurnsBackAnythingLessThanVigil(GameTestHelper h) {
        var SG = com.tmac2k.allclear.story.SuitGates.class;
        // Mock server players always count as creative, which the gates exempt: check the suit rule and the burn directly.
        var p = h.makeMockServerPlayerInLevel();
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.facility(p), SG + ": creative players are never gated");
        wear(p, OreGear.CRADLIUM);
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) < com.tmac2k.allclear.story.SuitGates.VIGIL, "a Cradle suit is below the facility's bar");
        com.tmac2k.allclear.story.SuitGates.burn(p);
        h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.WITHER), "the field should burn a Cradle suit");
        p.removeAllEffects();
        wear(p, OreGear.VIGILITE);
        int vigil = com.tmac2k.allclear.story.SuitGates.VIGIL, sovereign = com.tmac2k.allclear.story.SuitGates.SOVEREIGN;
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) >= vigil, "a Vigil suit holds the field out");
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) < sovereign, "a Vigil suit can't give the order");
        wear(p, OreGear.HEXIUM);
        h.assertTrue(com.tmac2k.allclear.story.SuitGates.suitTier(p) >= sovereign, "a Sovereign suit gives the order, and counts for the facility");
        h.succeed();
    }

    @GameTest(template = "platform", batch = "gear_scaling")
    public static void restlessSpawnWithTheWorldsMilestone(GameTestHelper h) {
        var level = h.getLevel();
        var state = com.tmac2k.allclear.world.AllClearState.get(level);
        int chapter = state.getChapter(), act = state.getAct();
        try {
            state.setChapter(6);
            var r = com.tmac2k.allclear.registry.ModEntities.RESTLESS.get().spawn(level, h.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)),
                    net.minecraft.world.entity.MobSpawnType.EVENT);
            h.assertTrue(r != null, "no Restless spawned");
            double base = r.getAttributeBaseValue(Attributes.MAX_HEALTH);
            h.assertTrue(Math.abs(r.getMaxHealth() - base * 2.5) < 0.01, "a Restless spawned at milestone 6 should have 2.5x health, got " + r.getMaxHealth());
            r.discard();
        } finally {
            state.setChapter(chapter);
            state.setAct(act);
        }
        h.succeed();
    }
}
