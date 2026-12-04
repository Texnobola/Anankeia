package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.WaterWhipEffectEntity;
import com.anankor.mod.anankor;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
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

import java.util.Map;

/**
 * GeckoLib renderer for {@link WaterWhipEffectEntity}, rendering deep-blue water cores
 * and translucent cyan/foam layers oriented along the caster's server-validated aim.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class WaterWhipEffectRenderer extends GeoEntityRenderer<WaterWhipEffectEntity, WaterWhipEffectRenderer.WaterWhipRenderState> {
    public WaterWhipEffectRenderer(EntityRendererProvider.Context context) {
        super(context, new WaterWhipEffectModel());
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.WATER_WHIP_EFFECT.get(), WaterWhipEffectRenderer::new);
    }

    @Override
    public WaterWhipRenderState createRenderState(WaterWhipEffectEntity entity, Void relatedObject) {
        return new WaterWhipRenderState();
    }

    @Override
    protected int getBlockLightLevel(WaterWhipEffectEntity animatable, BlockPos pos) {
        return 15;
    }

    @Override
    protected AABB getBoundingBoxForCulling(WaterWhipEffectEntity entity) {
        return entity.getBoundingBox().inflate(5.0);
    }

    @Override
    public RenderType getRenderType(WaterWhipRenderState renderState, Identifier texture) {
        return RenderTypes.entityTranslucent(texture);
    }

    @Override
    protected void applyRotations(RenderPassInfo<WaterWhipRenderState> renderPassInfo, PoseStack poseStack, float nativeScale) {
        super.applyRotations(renderPassInfo, poseStack, nativeScale);
        float pitch = renderPassInfo.renderState().getOrDefaultGeckolibData(DataTickets.ENTITY_PITCH, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
    }

    public static final class WaterWhipRenderState extends EntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> geckolibData = new Reference2ObjectOpenHashMap<>();

        @Override
        public Map<DataTicket<?>, Object> getDataMap() {
            return this.geckolibData;
        }
    }
}
