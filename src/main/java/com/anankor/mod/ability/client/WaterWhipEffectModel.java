package com.anankor.mod.ability.client;

import com.anankor.mod.ability.WaterWhipEffectEntity;
import com.anankor.mod.anankor;
import com.geckolib.model.DefaultedEntityGeoModel;
import net.minecraft.resources.Identifier;

/**
 * GeckoLib model definition for the Water Whip curved water ribbon effect.
 */
public class WaterWhipEffectModel extends DefaultedEntityGeoModel<WaterWhipEffectEntity> {
    public WaterWhipEffectModel() {
        super(Identifier.fromNamespaceAndPath(anankor.MODID, "water_whip_effect"));
    }
}
