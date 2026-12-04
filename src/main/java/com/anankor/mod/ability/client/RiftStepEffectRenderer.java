package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.RiftStepEffectEntity;
import com.anankor.mod.anankor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Custom procedural mesh renderer for {@link RiftStepEffectEntity}.
 * Renders a continuous 56-segment elliptical dimensional rift composed of:
 * 1) an opaque 3D beveled dark-indigo structural outer ring,
 * 2) a translucent tessellated swirling deep-indigo interior surface, and
 * 3) depth-separated emissive astral silver-blue and cold-cyan inner luminous rims.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class RiftStepEffectRenderer extends EntityRenderer<RiftStepEffectEntity, RiftStepEffectRenderer.RiftStepRenderState> {
    private static final Identifier PORTAL_TEXTURE =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/rift_step_effect.png");

    private static final RenderType OUTER_RING_RENDER_TYPE = RenderTypes.entityCutout(PORTAL_TEXTURE, false);
    private static final RenderType INTERIOR_RENDER_TYPE = RenderTypes.entityTranslucent(PORTAL_TEXTURE, false);
    private static final RenderType LUMINOUS_RIM_RENDER_TYPE = RenderTypes.entityTranslucentEmissive(PORTAL_TEXTURE, false);

    private static final int SEGMENTS = 56;
    private static final int INTERIOR_RINGS = 6;
    private static final int FULL_BRIGHT = 15728880;

    private static final float PORTAL_CENTER_Y = 1.18F;
    private static final float PORTAL_RX = 1.05F;
    private static final float PORTAL_RY = 1.42F;

    private static final float OUTER_INNER_SCALE = 0.77F;
    private static final float OUTER_MID_SCALE = 0.885F;
    private static final float OUTER_RIM_HALF_Z = 0.032F;
    private static final float OUTER_RIDGE_HALF_Z = 0.092F;

    private static final float INNER_RIM_Z = 0.056F;
    private static final float CYAN_EDGE_Z = 0.074F;

    public RiftStepEffectRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        RiftStepEffectEntity.setParticleScaleSupplier(() -> switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.2;
        });
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.RIFT_STEP_EFFECT.get(), RiftStepEffectRenderer::new);
    }

    @Override
    protected int getBlockLightLevel(RiftStepEffectEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected AABB getBoundingBoxForCulling(RiftStepEffectEntity entity) {
        return entity.getBoundingBox().inflate(3.5);
    }

    @Override
    public RiftStepRenderState createRenderState() {
        return new RiftStepRenderState();
    }

    @Override
    public void extractRenderState(RiftStepEffectEntity entity, RiftStepRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        state.arrival = entity.isArrival();
    }

    @Override
    public void submit(RiftStepRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float elapsedSeconds = state.ageInTicks / 20.0F;
        float duration = state.arrival
                ? RiftStepEffectEntity.ARRIVAL_DURATION_SECONDS
                : RiftStepEffectEntity.DEPARTURE_DURATION_SECONDS;
        float progress = Mth.clamp(elapsedSeconds / duration, 0.0F, 1.0F);
        if (progress >= 1.0F) {
            return;
        }

        PortalAnimState anim = computeAnimationState(state.arrival, progress, elapsedSeconds);
        if (anim.masterAlpha <= 0.01F || anim.scaleX <= 0.01F || anim.scaleY <= 0.01F) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.0F, PORTAL_CENTER_Y, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));

        // 1. Opaque 3D beveled dark-indigo outer elliptical ring
        poseStack.pushPose();
        poseStack.scale(anim.scaleX, anim.scaleY, 1.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(anim.outerRotationDeg));
        collector.submitCustomGeometry(poseStack, OUTER_RING_RENDER_TYPE,
                (pose, buffer) -> renderOuterBeveledRing(pose, buffer, state.lightCoords));
        poseStack.popPose();

        // 2. Translucent swirling deep-indigo interior surface (depth-centered inside the outer ring)
        poseStack.pushPose();
        poseStack.scale(anim.scaleX, anim.scaleY, 1.0F);
        collector.order(1).submitCustomGeometry(poseStack, INTERIOR_RENDER_TYPE,
                (pose, buffer) -> renderPortalInterior(pose, buffer, anim, state.arrival, elapsedSeconds));
        poseStack.popPose();

        // 3. Luminous counter-rotating inner silver-blue rim & cold-cyan highlight thread (Z-separated front & back)
        poseStack.pushPose();
        poseStack.scale(anim.scaleX, anim.scaleY, 1.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(anim.innerRotationDeg));
        collector.order(2).submitCustomGeometry(poseStack, LUMINOUS_RIM_RENDER_TYPE,
                (pose, buffer) -> renderLuminousInnerRims(pose, buffer, anim.masterAlpha, anim.rimPulse));
        poseStack.popPose();

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static PortalAnimState computeAnimationState(boolean arrival, float t, float elapsedSeconds) {
        if (!arrival) {
            // Departure: rapid open -> counter-rotating swirl -> inward pinch to dimensional point
            float scaleX;
            float scaleY;
            float alpha;
            if (t < 0.24F) {
                float u = easeOutCubic(t / 0.24F);
                scaleX = Mth.lerp(u, 0.15F, 1.04F);
                scaleY = Mth.lerp(u, 0.25F, 1.02F);
                alpha = Mth.clamp(u * 1.2F, 0.0F, 1.0F);
            } else if (t < 0.62F) {
                float u = (t - 0.24F) / 0.38F;
                scaleX = Mth.lerp(easeInOutSine(u), 1.04F, 0.88F);
                scaleY = Mth.lerp(easeInOutSine(u), 1.02F, 0.94F);
                alpha = 1.0F;
            } else {
                float u = easeInCubic((t - 0.62F) / 0.38F);
                scaleX = Mth.lerp(u, 0.88F, 0.02F);
                scaleY = Mth.lerp(u * u, 0.94F, 0.02F);
                alpha = 1.0F - u;
            }

            float outerRot = t * 42.0F;
            float innerRot = -t * 78.0F;
            float swirl = t * 1.9F;
            float distortZ = -0.055F * easeInOutSine(Mth.clamp((t - 0.20F) / 0.65F, 0.0F, 1.0F));
            float rimPulse = 0.85F + 0.15F * Mth.sin(elapsedSeconds * 16.0F);
            return new PortalAnimState(scaleX, scaleY, alpha, outerRot, innerRot, swirl, distortZ, rimPulse);
        } else {
            // Arrival: narrow vertical slit -> expand into full ellipse -> outward distortion wave -> smooth close
            float scaleX;
            float scaleY;
            float alpha;
            if (t < 0.20F) {
                float u = easeOutCubic(t / 0.20F);
                scaleX = Mth.lerp(u, 0.06F, 0.38F);
                scaleY = Mth.lerp(u, 0.45F, 1.08F);
                alpha = Mth.clamp(u * 1.3F, 0.0F, 1.0F);
            } else if (t < 0.48F) {
                float u = easeOutCubic((t - 0.20F) / 0.28F);
                scaleX = Mth.lerp(u, 0.38F, 1.03F);
                scaleY = Mth.lerp(u, 1.08F, 1.00F);
                alpha = 1.0F;
            } else {
                float u = easeInCubic((t - 0.48F) / 0.52F);
                scaleX = Mth.lerp(u, 1.03F, 0.02F);
                scaleY = Mth.lerp(u, 1.00F, 0.04F);
                alpha = 1.0F - u;
            }

            float outerRot = -t * 36.0F;
            float innerRot = t * 72.0F;
            float swirl = -t * 1.6F;
            float burstWave = Mth.sin(Mth.clamp((t - 0.12F) / 0.45F, 0.0F, 1.0F) * (float) Math.PI);
            float distortZ = 0.070F * burstWave;
            float rimPulse = 0.85F + 0.15F * Mth.cos(elapsedSeconds * 14.0F);
            return new PortalAnimState(scaleX, scaleY, alpha, outerRot, innerRot, swirl, distortZ, rimPulse);
        }
    }

    private static void renderOuterBeveledRing(PoseStack.Pose pose, VertexConsumer buffer, int lightCoords) {
        int ringColor = 0xFFFFFFFF;
        float uTile = 4.0F;

        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) (2.0 * Math.PI * i / SEGMENTS);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / SEGMENTS);
            float u0 = (i / (float) SEGMENTS) * uTile;
            float u1 = ((i + 1) / (float) SEGMENTS) * uTile;

            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            float ix0 = c0 * PORTAL_RX * OUTER_INNER_SCALE;
            float iy0 = s0 * PORTAL_RY * OUTER_INNER_SCALE;
            float ix1 = c1 * PORTAL_RX * OUTER_INNER_SCALE;
            float iy1 = s1 * PORTAL_RY * OUTER_INNER_SCALE;

            float mx0 = c0 * PORTAL_RX * OUTER_MID_SCALE;
            float my0 = s0 * PORTAL_RY * OUTER_MID_SCALE;
            float mx1 = c1 * PORTAL_RX * OUTER_MID_SCALE;
            float my1 = s1 * PORTAL_RY * OUTER_MID_SCALE;

            float ox0 = c0 * PORTAL_RX;
            float oy0 = s0 * PORTAL_RY;
            float ox1 = c1 * PORTAL_RX;
            float oy1 = s1 * PORTAL_RY;

            // Front outer slope (mid ridge -> outer rim, v: 0.125 -> 0.0)
            emitSmoothQuad(pose, buffer, ringColor, lightCoords,
                    mx0, my0, OUTER_RIDGE_HALF_Z, u0, 0.125F,
                    ox0, oy0, OUTER_RIM_HALF_Z, u0, 0.0F,
                    ox1, oy1, OUTER_RIM_HALF_Z, u1, 0.0F,
                    mx1, my1, OUTER_RIDGE_HALF_Z, u1, 0.125F,
                    c0 * 0.35F, s0 * 0.35F, 0.93F);

            // Front inner slope (inner rim -> mid ridge, v: 0.25 -> 0.125)
            emitSmoothQuad(pose, buffer, ringColor, lightCoords,
                    ix0, iy0, OUTER_RIM_HALF_Z, u0, 0.25F,
                    mx0, my0, OUTER_RIDGE_HALF_Z, u0, 0.125F,
                    mx1, my1, OUTER_RIDGE_HALF_Z, u1, 0.125F,
                    ix1, iy1, OUTER_RIM_HALF_Z, u1, 0.25F,
                    -c0 * 0.35F, -s0 * 0.35F, 0.93F);

            // Back outer slope
            emitSmoothQuad(pose, buffer, ringColor, lightCoords,
                    ox0, oy0, -OUTER_RIM_HALF_Z, u0, 0.0F,
                    mx0, my0, -OUTER_RIDGE_HALF_Z, u0, 0.125F,
                    mx1, my1, -OUTER_RIDGE_HALF_Z, u1, 0.125F,
                    ox1, oy1, -OUTER_RIM_HALF_Z, u1, 0.0F,
                    c0 * 0.35F, s0 * 0.35F, -0.93F);

            // Back inner slope
            emitSmoothQuad(pose, buffer, ringColor, lightCoords,
                    mx0, my0, -OUTER_RIDGE_HALF_Z, u0, 0.125F,
                    ix0, iy0, -OUTER_RIM_HALF_Z, u0, 0.25F,
                    ix1, iy1, -OUTER_RIM_HALF_Z, u1, 0.25F,
                    mx1, my1, -OUTER_RIDGE_HALF_Z, u1, 0.125F,
                    -c0 * 0.35F, -s0 * 0.35F, -0.93F);

            // Outer edge wall
            emitSmoothQuad(pose, buffer, ringColor, lightCoords,
                    ox0, oy0, OUTER_RIM_HALF_Z, u0, 0.0F,
                    ox0, oy0, -OUTER_RIM_HALF_Z, u0, 0.05F,
                    ox1, oy1, -OUTER_RIM_HALF_Z, u1, 0.05F,
                    ox1, oy1, OUTER_RIM_HALF_Z, u1, 0.0F,
                    c0, s0, 0.0F);

            // Inner edge wall
            emitSmoothQuad(pose, buffer, ringColor, lightCoords,
                    ix0, iy0, -OUTER_RIM_HALF_Z, u0, 0.20F,
                    ix0, iy0, OUTER_RIM_HALF_Z, u0, 0.25F,
                    ix1, iy1, OUTER_RIM_HALF_Z, u1, 0.25F,
                    ix1, iy1, -OUTER_RIM_HALF_Z, u1, 0.20F,
                    -c0, -s0, 0.0F);
        }
    }

    private static void renderPortalInterior(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            PortalAnimState anim,
            boolean arrival,
            float elapsedSeconds
    ) {
        float maxRadius = OUTER_INNER_SCALE + 0.015F;
        float uvScroll = arrival ? -elapsedSeconds * 1.1F : elapsedSeconds * 1.2F;

        for (int ring = 0; ring < INTERIOR_RINGS; ring++) {
            float f0 = ring / (float) INTERIOR_RINGS;
            float f1 = (ring + 1) / (float) INTERIOR_RINGS;
            float r0 = f0 * maxRadius;
            float r1 = f1 * maxRadius;

            float twist0 = (1.0F - f0) * anim.swirl;
            float twist1 = (1.0F - f1) * anim.swirl;

            float z0 = anim.distortZ * (1.0F - f0 * f0)
                    + 0.018F * Mth.sin(f0 * 8.0F + elapsedSeconds * 10.0F);
            float z1 = anim.distortZ * (1.0F - f1 * f1)
                    + 0.018F * Mth.sin(f1 * 8.0F + elapsedSeconds * 10.0F);

            int a0 = Math.round(Mth.lerp(f0, 175.0F, 215.0F) * anim.masterAlpha);
            int a1 = Math.round(Mth.lerp(f1, 175.0F, 215.0F) * anim.masterAlpha);
            int cInner = ARGB.color(Mth.clamp(a0, 0, 255), 255, 255, 255);
            int cOuter = ARGB.color(Mth.clamp(a1, 0, 255), 255, 255, 255);

            float v0 = 0.75F + f0 * 0.25F;
            float v1 = 0.75F + f1 * 0.25F;

            for (int i = 0; i < SEGMENTS; i++) {
                float baseA0 = (float) (2.0 * Math.PI * i / SEGMENTS);
                float baseA1 = (float) (2.0 * Math.PI * (i + 1) / SEGMENTS);

                float x00 = Mth.cos(baseA0 + twist0) * PORTAL_RX * r0;
                float y00 = Mth.sin(baseA0 + twist0) * PORTAL_RY * r0;
                float x01 = Mth.cos(baseA1 + twist0) * PORTAL_RX * r0;
                float y01 = Mth.sin(baseA1 + twist0) * PORTAL_RY * r0;

                float x10 = Mth.cos(baseA0 + twist1) * PORTAL_RX * r1;
                float y10 = Mth.sin(baseA0 + twist1) * PORTAL_RY * r1;
                float x11 = Mth.cos(baseA1 + twist1) * PORTAL_RX * r1;
                float y11 = Mth.sin(baseA1 + twist1) * PORTAL_RY * r1;

                float u0 = (i / (float) SEGMENTS) * 2.0F + uvScroll;
                float u1 = ((i + 1) / (float) SEGMENTS) * 2.0F + uvScroll;

                buffer.addVertex(pose, x00, y00, z0).setColor(cInner).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
                buffer.addVertex(pose, x10, y10, z1).setColor(cOuter).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
                buffer.addVertex(pose, x11, y11, z1).setColor(cOuter).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
                buffer.addVertex(pose, x01, y01, z0).setColor(cInner).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
            }
        }
    }

    private static void renderLuminousInnerRims(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            float masterAlpha,
            float rimPulse
    ) {
        int silverAlpha = Mth.clamp(Math.round(235.0F * masterAlpha * rimPulse), 0, 255);
        int cyanAlpha = Mth.clamp(Math.round(240.0F * masterAlpha * rimPulse), 0, 255);
        int silverColor = ARGB.color(silverAlpha, 255, 255, 255);
        int cyanColor = ARGB.color(cyanAlpha, 255, 255, 255);

        // Front & back inner astral silver-blue rim (Strip 1: v in [0.25..0.50])
        emitEllipticalStrip(pose, buffer, silverColor, 0.68F, 0.82F, INNER_RIM_Z, 0.25F, 0.50F, 3.0F, true);
        emitEllipticalStrip(pose, buffer, silverColor, 0.68F, 0.82F, -INNER_RIM_Z, 0.25F, 0.50F, 3.0F, false);

        // Front & back thin cold-cyan highlight thread (Strip 2: v in [0.50..0.75])
        emitEllipticalStrip(pose, buffer, cyanColor, 0.63F, 0.72F, CYAN_EDGE_Z, 0.50F, 0.75F, 4.0F, true);
        emitEllipticalStrip(pose, buffer, cyanColor, 0.63F, 0.72F, -CYAN_EDGE_Z, 0.50F, 0.75F, 4.0F, false);
    }

    private static void emitEllipticalStrip(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            int color,
            float rInner,
            float rOuter,
            float z,
            float vInner,
            float vOuter,
            float uTile,
            boolean frontFacing
    ) {
        float nz = frontFacing ? 1.0F : -1.0F;
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = (float) (2.0 * Math.PI * i / SEGMENTS);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / SEGMENTS);
            float u0 = (i / (float) SEGMENTS) * uTile;
            float u1 = ((i + 1) / (float) SEGMENTS) * uTile;

            float ix0 = Mth.cos(a0) * PORTAL_RX * rInner;
            float iy0 = Mth.sin(a0) * PORTAL_RY * rInner;
            float ix1 = Mth.cos(a1) * PORTAL_RX * rInner;
            float iy1 = Mth.sin(a1) * PORTAL_RY * rInner;

            float ox0 = Mth.cos(a0) * PORTAL_RX * rOuter;
            float oy0 = Mth.sin(a0) * PORTAL_RY * rOuter;
            float ox1 = Mth.cos(a1) * PORTAL_RX * rOuter;
            float oy1 = Mth.sin(a1) * PORTAL_RY * rOuter;

            if (frontFacing) {
                emitSmoothQuad(pose, buffer, color, FULL_BRIGHT,
                        ix0, iy0, z, u0, vInner,
                        ox0, oy0, z, u0, vOuter,
                        ox1, oy1, z, u1, vOuter,
                        ix1, iy1, z, u1, vInner,
                        0.0F, 0.0F, nz);
            } else {
                emitSmoothQuad(pose, buffer, color, FULL_BRIGHT,
                        ox0, oy0, z, u0, vOuter,
                        ix0, iy0, z, u0, vInner,
                        ix1, iy1, z, u1, vInner,
                        ox1, oy1, z, u1, vOuter,
                        0.0F, 0.0F, nz);
            }
        }
    }

    private static void emitSmoothQuad(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            int color,
            int lightCoords,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float nx, float ny, float nz
    ) {
        buffer.addVertex(pose, x0, y0, z0).setColor(color).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lightCoords).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x1, y1, z1).setColor(color).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lightCoords).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x2, y2, z2).setColor(color).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lightCoords).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x3, y3, z3).setColor(color).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lightCoords).setNormal(pose, nx, ny, nz);
    }

    private static float easeOutCubic(float x) {
        float inv = 1.0F - x;
        return 1.0F - inv * inv * inv;
    }

    private static float easeInCubic(float x) {
        return x * x * x;
    }

    private static float easeInOutSine(float x) {
        return -(Mth.cos((float) Math.PI * x) - 1.0F) * 0.5F;
    }

    private record PortalAnimState(
            float scaleX,
            float scaleY,
            float masterAlpha,
            float outerRotationDeg,
            float innerRotationDeg,
            float swirl,
            float distortZ,
            float rimPulse
    ) {
    }

    public static final class RiftStepRenderState extends EntityRenderState {
        public float yRot;
        public boolean arrival;
    }
}
