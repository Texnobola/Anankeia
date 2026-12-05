package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers entity types for Anankor abilities.
 */
public final class AbilityEntities {
    public static final DeferredRegister.Entities ENTITY_TYPES = DeferredRegister.createEntities(anankor.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<FireballEntity>> FIREBALL = ENTITY_TYPES.registerEntityType(
            "fireball",
            FireballEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .sized(0.45F, 0.45F)
                    .eyeHeight(0.225F)
                    .clientTrackingRange(6)
                    .updateInterval(2)
    );

    public static final DeferredHolder<EntityType<?>, EntityType<WaterWhipEffectEntity>> WATER_WHIP_EFFECT = ENTITY_TYPES.registerEntityType(
            "water_whip_effect",
            WaterWhipEffectEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .noSave()
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    public static final DeferredHolder<EntityType<?>, EntityType<StoneGuardEffectEntity>> STONE_GUARD_EFFECT = ENTITY_TYPES.registerEntityType(
            "stone_guard_effect",
            StoneGuardEffectEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .noSave()
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    public static final DeferredHolder<EntityType<?>, EntityType<RiftStepEffectEntity>> RIFT_STEP_EFFECT = ENTITY_TYPES.registerEntityType(
            "rift_step_effect",
            RiftStepEffectEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .noSave()
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    public static final DeferredHolder<EntityType<?>, EntityType<ChainLightningEffectEntity>> CHAIN_LIGHTNING_EFFECT = ENTITY_TYPES.registerEntityType(
            "chain_lightning_effect",
            ChainLightningEffectEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .noSave()
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
    );

    public static final DeferredHolder<EntityType<?>, EntityType<RadiantLanceChargeEffectEntity>> RADIANT_LANCE_CHARGE_EFFECT = ENTITY_TYPES.registerEntityType(
            "radiant_lance_charge_effect",
            RadiantLanceChargeEffectEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .noSave()
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    public static final DeferredHolder<EntityType<?>, EntityType<RadiantLanceBeamEffectEntity>> RADIANT_LANCE_BEAM_EFFECT = ENTITY_TYPES.registerEntityType(
            "radiant_lance_beam_effect",
            RadiantLanceBeamEffectEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .noSave()
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
    );

    public static final DeferredHolder<EntityType<?>, EntityType<CursebrandEffectEntity>> CURSEBRAND_EFFECT = ENTITY_TYPES.registerEntityType(
            "cursebrand_effect",
            CursebrandEffectEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .noLootTable()
                    .noSave()
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    private AbilityEntities() {
    }
}
