package com.anankor.mod.ability.client;

import com.anankor.mod.ability.RiftStepEffectEntity;
import com.anankor.mod.anankor;
import com.geckolib.model.DefaultedEntityGeoModel;
import net.minecraft.resources.Identifier;

/**
 * GeckoLib model definition for Rift Step's Astral Silver-Blue and Deep Indigo dimensional rift.
 */
public class RiftStepEffectModel extends DefaultedEntityGeoModel<RiftStepEffectEntity> {
    public RiftStepEffectModel() {
        super(Identifier.fromNamespaceAndPath(anankor.MODID, "rift_step_effect"));
    }
}
