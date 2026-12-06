package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, AllClear.MODID);

    /** Scent masked: the Restless can barely smell you. Given by the scent mask item. */
    public static final DeferredHolder<MobEffect, MobEffect> MASKED =
            EFFECTS.register("masked", () -> new PlainEffect(MobEffectCategory.BENEFICIAL, 0x6B5A3A));

    /** MobEffect's constructor is protected. */
    private static final class PlainEffect extends MobEffect {
        PlainEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    private ModEffects() {}
}
