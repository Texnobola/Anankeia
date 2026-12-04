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

    private AbilityEntities() {
    }
}
