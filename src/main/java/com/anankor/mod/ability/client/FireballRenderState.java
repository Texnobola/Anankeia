package com.anankor.mod.ability.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Extracted render state for {@link com.anankor.mod.ability.FireballEntity}.
 */
@OnlyIn(Dist.CLIENT)
public class FireballRenderState extends EntityRenderState {
    public float xRot;
    public float yRot;
}
