package com.tmac2k.allclear.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * D6: a shaped recipe that carries STEWARD's mark. {@link #assemble} sums {@code allclear:steward_made} over the inputs
 * and sets it on the result. Autocrafters call assemble, so the mark survives them. The JSON is a plain shaped recipe
 * with this type, and it is a {@link ShapedRecipe}, so JEI and autocrafters treat it as one.
 */
public class ProvenanceShapedRecipe extends ShapedRecipe {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, AllClear.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, Serializer> SERIALIZER = SERIALIZERS.register("provenance_shaped", Serializer::new);

    private final ShapedRecipePattern shape;
    private final ItemStack output;

    public ProvenanceShapedRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack result, boolean showNotification) {
        super(group, category, pattern, result, showNotification);
        this.shape = pattern;
        this.output = result;
    }

    /** The marks on the inputs, summed. */
    public static int marks(CraftingInput input) {
        int n = 0;
        for (int i = 0; i < input.size(); i++) n += input.getItem(i).getOrDefault(ModComponents.STEWARD_MADE.get(), 0);
        return n;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack out = super.assemble(input, registries);
        int marks = marks(input);
        if (marks > 0) out.set(ModComponents.STEWARD_MADE.get(), marks);
        return out;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<ProvenanceShapedRecipe> {
        private static final MapCodec<ProvenanceShapedRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedRecipe::getGroup),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapedRecipe::category),
                ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.shape),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.output),
                Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(ShapedRecipe::showNotification)
        ).apply(i, ProvenanceShapedRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ProvenanceShapedRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ShapedRecipe::getGroup,
                CraftingBookCategory.STREAM_CODEC, ShapedRecipe::category,
                ShapedRecipePattern.STREAM_CODEC, r -> r.shape,
                ItemStack.STREAM_CODEC, r -> r.output,
                ByteBufCodecs.BOOL, ShapedRecipe::showNotification,
                ProvenanceShapedRecipe::new);

        @Override
        public MapCodec<ProvenanceShapedRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ProvenanceShapedRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
