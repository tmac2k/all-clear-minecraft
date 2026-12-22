package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.BlankEntity;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.entity.StewardBoltEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, AllClear.MODID);

    /** Hunched night crawler. Hunts humans without the Truce edit; ignores Facsimiles. */
    public static final DeferredHolder<EntityType<?>, EntityType<RestlessEntity>> RESTLESS =
            ENTITY_TYPES.register("restless", () -> EntityType.Builder
                    .of(RestlessEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.4F)
                    .eyeHeight(1.2F)
                    .clientTrackingRange(10)
                    .build(AllClear.id("restless").toString()));

    /** STEWARD's android. Variant "settler" (disguised) or "android" (bare). */
    public static final DeferredHolder<EntityType<?>, EntityType<FacsimileEntity>> FACSIMILE =
            ENTITY_TYPES.register("facsimile", () -> EntityType.Builder
                    .of(FacsimileEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(AllClear.id("facsimile").toString()));

    /** The five missing Pilgrim crew. */
    public static final DeferredHolder<EntityType<?>, EntityType<CrewEntity>> CREW =
            ENTITY_TYPES.register("crew", () -> EntityType.Builder
                    .of(CrewEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(AllClear.id("crew").toString()));

    /** "New humanity" blank. A static white figure. */
    public static final DeferredHolder<EntityType<?>, EntityType<BlankEntity>> BLANK =
            ENTITY_TYPES.register("blank", () -> EntityType.Builder
                    .of(BlankEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build(AllClear.id("blank").toString()));

    /** Adam, the first finished new human (game plan 8.3). Wears the crew's model with a Blank's skin. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.tmac2k.allclear.entity.AdamEntity>> ADAM =
            ENTITY_TYPES.register("adam", () -> EntityType.Builder
                    .of(com.tmac2k.allclear.entity.AdamEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(AllClear.id("adam").toString()));

    /** STEWARD v3: the Directive Monolith, the tower in the vault (docs/steward-boss.md). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.tmac2k.allclear.entity.StewardCoreEntity>> STEWARD_CORE =
            ENTITY_TYPES.register("steward_core", () -> EntityType.Builder
                    .<com.tmac2k.allclear.entity.StewardCoreEntity>of(com.tmac2k.allclear.entity.StewardCoreEntity::new, MobCategory.MISC)
                    .sized(7F, 18F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .fireImmune()
                    .build(AllClear.id("steward_core").toString()));

    /** The squad's ranged shot. */
    public static final DeferredHolder<EntityType<?>, EntityType<StewardBoltEntity>> STEWARD_BOLT =
            ENTITY_TYPES.register("steward_bolt", () -> EntityType.Builder
                    .<StewardBoltEntity>of(StewardBoltEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(10)
                    .build(AllClear.id("steward_bolt").toString()));

    /** Noor Halvorsen, Lifeboat Field's port officer. Stands at her post; never hurt, never pushed. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.tmac2k.allclear.entity.NoorEntity>> NOOR =
            ENTITY_TYPES.register("noor", () -> EntityType.Builder
                    .of(com.tmac2k.allclear.entity.NoorEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(AllClear.id("noor").toString()));

    /** The survey flyer: a one-seat Immersive Aircraft VTOL craft (docs/survey-flyer-spec.md). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.tmac2k.allclear.flyer.SurveyFlyerEntity>> SURVEY_FLYER =
            ENTITY_TYPES.register("survey_flyer", () -> EntityType.Builder
                    .<com.tmac2k.allclear.flyer.SurveyFlyerEntity>of(com.tmac2k.allclear.flyer.SurveyFlyerEntity::new, MobCategory.MISC)
                    .sized(1.75F, 1.2F)
                    .clientTrackingRange(12)
                    .build(AllClear.id("survey_flyer").toString()));

    /** The M-01 Kestrel: a one-seat Immersive Aircraft airplane (docs/kestrel-plan.md). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.tmac2k.allclear.flyer.KestrelEntity>> KESTREL =
            ENTITY_TYPES.register("kestrel", () -> EntityType.Builder
                    .<com.tmac2k.allclear.flyer.KestrelEntity>of(com.tmac2k.allclear.flyer.KestrelEntity::new, MobCategory.MISC)
                    .sized(2.0F, 1.4F)
                    .clientTrackingRange(12)
                    .build(AllClear.id("kestrel").toString()));

    /** The Forgotten: masked scavengers (docs/forgotten-spec.md). Player-sized, on the vanilla player model. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.tmac2k.allclear.entity.ForgottenEntity>> FORGOTTEN =
            ENTITY_TYPES.register("forgotten", () -> EntityType.Builder
                    .<com.tmac2k.allclear.entity.ForgottenEntity>of(com.tmac2k.allclear.entity.ForgottenEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .build(AllClear.id("forgotten").toString()));

    /** The First Settlers: people STEWARD grew before it built the settlement (docs/first-settlers-spec.md). Villager-sized. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.tmac2k.allclear.entity.FirstSettlerEntity>> FIRST_SETTLER =
            ENTITY_TYPES.register("first_settler", () -> EntityType.Builder
                    .<com.tmac2k.allclear.entity.FirstSettlerEntity>of(com.tmac2k.allclear.entity.FirstSettlerEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.62F)
                    .clientTrackingRange(10)
                    .build(AllClear.id("first_settler").toString()));

    private ModEntities() {}
}
