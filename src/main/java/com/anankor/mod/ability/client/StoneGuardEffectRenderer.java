package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.StoneGuardEffectEntity;
import com.anankor.mod.anankor;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * GeckoLib renderer for {@link StoneGuardEffectEntity}, rendering dark slate and stone plates
 * with subtly glowing golden mineral veins and a defensive impact flash overlay.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class StoneGuardEffectRenderer extends GeoEntityRenderer<StoneGuardEffectEntity, StoneGuardEffectRenderer.StoneGuardRenderState> {
    private static final Identifier GLOWMASK_TEXTURE =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/stone_guard_effect_glowmask.png");

    public StoneGuardEffectRenderer(EntityRendererProvider.Context context) {
        super(context, new StoneGuardEffectModel());
        this.withRenderLayer(renderer -> new AutoGlowingGeoLayer<StoneGuardEffectEntity, Void, StoneGuardRenderState>(renderer) {
            @Override
            protected Identifier getTextureResource(StoneGuardRenderState renderState) {
                return GLOWMASK_TEXTURE;
            }
        });
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.STONE_GUARD_EFFECT.get(), StoneGuardEffectRenderer::new);
    }

    @Override
    public StoneGuardRenderState createRenderState(StoneGuardEffectEntity entity, Void relatedObject) {
        return new StoneGuardRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(StoneGuardEffectEntity entity) {
        return entity.getBoundingBox().inflate(2.5);
    }

    @Override
    public int getPackedOverlay(StoneGuardEffectEntity animatable, Void relatedObject, float u, float partialTick) {
        float flash = animatable.getFlashIntensity();
        if (flash > 0.0F) {
            return OverlayTexture.pack(flash * 0.85F, false);
        }
        return OverlayTexture.NO_OVERLAY;
    }

    /**
     * Subclass of {@link EntityRenderState} typed as {@link GeoRenderState} at compile time;
     * delegates data storage directly to GeckoLib's {@code EntityRenderStateMixin} at runtime.
     */
    public static final class StoneGuardRenderState extends EntityRenderState implements GeoRenderState {
    }
}
