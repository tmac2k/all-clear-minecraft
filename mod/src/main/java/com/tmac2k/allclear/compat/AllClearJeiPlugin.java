package com.tmac2k.allclear.compat;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.StoryGates;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * JEI, in a 240-mod pack, for someone in chapter 1: hundreds of items that say "locked". This plugin
 * hides every listed item whose chapter hasn't opened yet and brings them back the moment it does (each
 * gate sync from the server calls {@link #refresh}). Only what JEI itself listed is ever removed and put
 * back, so nothing JEI hid on purpose reappears. Loaded by JEI only, so the mod runs fine without it.
 */
@JeiPlugin
public class AllClearJeiPlugin implements IModPlugin {
    private static IJeiRuntime runtime;
    /** Everything JEI listed when it started (every component variant), captured once. */
    private static List<ItemStack> listed = List.of();
    private static final List<ItemStack> HIDDEN = new ArrayList<>();
    /** The chapter and gate table the current hiding was worked out for (-1: none yet). */
    private static int lastChapter = -1;
    private static int lastTable;

    @Override
    public ResourceLocation getPluginUid() {
        return AllClear.id("story_gates");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        listed = List.copyOf(jeiRuntime.getIngredientManager().getAllIngredients(VanillaTypes.ITEM_STACK));
        lastChapter = -1;
        StoryGates.onClientSync = () -> Minecraft.getInstance().execute(AllClearJeiPlugin::refresh);
        refresh();
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        HIDDEN.clear();
        listed = List.of();
        StoryGates.onClientSync = null;
    }

    /** Re-works the hidden set when the chapter (or the gate table) has actually changed. */
    static void refresh() {
        if (runtime == null) return;
        var player = Minecraft.getInstance().player;
        boolean creative = player != null && player.getAbilities().instabuild;
        int chapter = creative ? Integer.MAX_VALUE : StoryGates.clientChapter();
        int table = StoryGates.namespaces().hashCode() * 31 + StoryGates.ids().hashCode();
        if (chapter == lastChapter && table == lastTable) return;
        lastChapter = chapter;
        lastTable = table;
        var ingredients = runtime.getIngredientManager();
        if (!HIDDEN.isEmpty()) {
            ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, List.copyOf(HIDDEN));
            HIDDEN.clear();
        }
        for (ItemStack stack : listed) {
            if (StoryGates.chapterFor(stack) > chapter) HIDDEN.add(stack);
        }
        if (!HIDDEN.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, List.copyOf(HIDDEN));
    }
}
