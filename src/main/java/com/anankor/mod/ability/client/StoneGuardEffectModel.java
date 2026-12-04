package com.anankor.mod.ability.client;

import com.anankor.mod.ability.StoneGuardEffectEntity;
import com.anankor.mod.anankor;
import com.geckolib.model.DefaultedEntityGeoModel;
import net.minecraft.resources.Identifier;

/**
 * GeckoLib model definition for the Stone Guard floating stone plates effect.
 */
public class StoneGuardEffectModel extends DefaultedEntityGeoModel<StoneGuardEffectEntity> {
    public StoneGuardEffectModel() {
        super(Identifier.fromNamespaceAndPath(anankor.MODID, "stone_guard_effect"));
    }
}
