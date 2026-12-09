package com.tmac2k.allclear.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tmac2k.allclear.AllClear;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Game plan 4.3 and 4.6: loot from another mod's tables, by namespace. Used to put Vigilite (and
 * later pre-war salvage) into the chests of the holds the Restless built (When Dungeons Arise's
 * {@code dungeons_arise:chests/...} tables), without copying or replacing those tables.
 */
public final class HoldLoot {
    private HoldLoot() {}

    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, AllClear.MODID);

    static {
        SERIALIZERS.register("add_in_namespace", () -> AddInNamespace.CODEC);
    }

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }

    /** Adds {@code min..max} of an item, with some chance, to loot from tables in one namespace and path prefix. */
    public static final class AddInNamespace extends LootModifier {
        public static final MapCodec<AddInNamespace> CODEC = RecordCodecBuilder.mapCodec(inst -> codecStart(inst).and(inst.group(
                Codec.STRING.fieldOf("namespace").forGetter(m -> m.namespace),
                Codec.STRING.optionalFieldOf("path_prefix", "").forGetter(m -> m.pathPrefix),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(m -> m.item),
                Codec.INT.fieldOf("min").forGetter(m -> m.min),
                Codec.INT.fieldOf("max").forGetter(m -> m.max),
                Codec.FLOAT.fieldOf("chance").forGetter(m -> m.chance),
                Codec.STRING.optionalFieldOf("story_event", "").forGetter(m -> m.storyEvent)
        )).apply(inst, AddInNamespace::new));

        private final String namespace, pathPrefix;
        private final Item item;
        private final int min, max;
        private final float chance;
        private final String storyEvent;   // D9: only when whoever opens it has this story event

        public AddInNamespace(LootItemCondition[] conditions, String namespace, String pathPrefix, Item item, int min, int max, float chance, String storyEvent) {
            super(conditions);
            this.storyEvent = storyEvent;
            this.namespace = namespace;
            this.pathPrefix = pathPrefix;
            this.item = item;
            this.min = min;
            this.max = max;
            this.chance = chance;
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            var id = context.getQueriedLootTableId();
            if (id == null || !id.getNamespace().equals(namespace) || !id.getPath().startsWith(pathPrefix)) return loot;
            if (!storyEvent.isEmpty() && !(context.getParamOrNull(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY)
                    instanceof net.minecraft.server.level.ServerPlayer sp && Story.has(sp, storyEvent))) return loot;
            if (context.getRandom().nextFloat() >= chance) return loot;
            loot.add(new ItemStack(item, min + context.getRandom().nextInt(Math.max(1, max - min + 1))));
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }
}
