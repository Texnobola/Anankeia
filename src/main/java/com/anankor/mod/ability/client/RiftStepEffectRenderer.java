package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.RiftStepEffectEntity;
import com.anankor.mod.anankor;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * GeckoLib renderer for {@link RiftStepEffectEntity}, rendering translucent silver-blue and
 * deep-indigo geometric spatial ruptures with glowing cold-cyan and astral-white rift edges.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class RiftStepEffectRenderer extends GeoEntityRenderer<RiftStepEffectEntity, RiftStepEffectRenderer.RiftStepRenderState> {
    private static final Identifier GLOWMASK_TEXTURE =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/rift_step_effect_glowmask.png");

    public RiftStepEffectRenderer(EntityRendererProvider.Context context) {
        super(context, new RiftStepEffectModel());
        this.withRenderLayer(renderer -> new AutoGlowingGeoLayer<RiftStepEffectEntity, Void, RiftStepRenderState>(renderer) {
            @Override
            protected Identifier getTextureResource(RiftStepRenderState renderState) {
                return GLOWMASK_TEXTURE;
            }
        });
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.RIFT_STEP_EFFECT.get(), RiftStepEffectRenderer::new);
    }

    @Override
    public RiftStepRenderState createRenderState(RiftStepEffectEntity entity, Void relatedObject) {
        return new RiftStepRenderState();
    }

    @Override
    protected int getBlockLightLevel(RiftStepEffectEntity animatable, BlockPos pos) {
        return 15;
    }

    @Override
    protected AABB getBoundingBoxForCulling(RiftStepEffectEntity entity) {
        return entity.getBoundingBox().inflate(2.5);
    }

    @Override
    public RenderType getRenderType(RiftStepRenderState renderState, Identifier texture) {
        return RenderTypes.entityTranslucent(texture);
    }

    /**
     * Subclass of {@link EntityRenderState} typed as {@link GeoRenderState} at compile time;
     * delegates data storage directly to GeckoLib's {@code EntityRenderStateMixin} at runtime.
     */
    public static final class RiftStepRenderState extends EntityRenderState implements GeoRenderState {
    }
}
