package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.FireballEntity;
import com.anankor.mod.anankor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Client renderer for the glowing orange-red voxel Fireball projectile.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class FireballRenderer extends EntityRenderer<FireballEntity, FireballRenderState> {
    private static final Identifier TEXTURE_LOCATION =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/fireball.png");
    private static final RenderType GLOW_RENDER_TYPE = RenderTypes.entityTranslucent(TEXTURE_LOCATION, false);

    private final FireballModel model;

    public FireballRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new FireballModel(context.bakeLayer(FireballModel.LAYER_LOCATION));
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FireballModel.LAYER_LOCATION, FireballModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.FIREBALL.get(), FireballRenderer::new);
    }

    @Override
    protected int getBlockLightLevel(FireballEntity entity, BlockPos blockPos) {
        return 15;
    }

    @Override
    public FireballRenderState createRenderState() {
        return new FireballRenderState();
    }

    @Override
    public void extractRenderState(FireballEntity entity, FireballRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        state.xRot = entity.getXRot(partialTicks);
    }

    @Override
    public void submit(FireballRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.225F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.xRot));

        float pulse = 0.82F + 0.06F * Mth.sin(state.ageInTicks * 0.65F);
        poseStack.scale(-pulse, -pulse, pulse);

        submitNodeCollector.submitModel(
                this.model,
                state,
                poseStack,
                TEXTURE_LOCATION,
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor,
                null
        );

        poseStack.scale(1.32F, 1.32F, 1.32F);
        submitNodeCollector.order(1).submitModel(
                this.model,
                state,
                poseStack,
                GLOW_RENDER_TYPE,
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                0x88FF6A1A,
                null,
                state.outlineColor,
                null
        );

        poseStack.popPose();
        super.submit(state, poseStack, submitNodeCollector, camera);
    }
}
