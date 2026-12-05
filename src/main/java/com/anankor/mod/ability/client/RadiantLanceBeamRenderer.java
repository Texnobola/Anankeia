package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.RadiantLanceBeamEffectEntity;
import com.anankor.mod.anankor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Custom procedural concentrated sunlight renderer for {@link RadiantLanceBeamEffectEntity}.
 * Renders a brilliant ivory-white core, warm golden outer illumination, pale-sunlight mantle,
 * soft crystalline-blue refraction threads & shock rings, and a focused endpoint impact flash
 * scaled by the server-confirmed charge fraction.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class RadiantLanceBeamRenderer extends EntityRenderer<RadiantLanceBeamEffectEntity, RadiantLanceBeamRenderer.BeamRenderState> {
    private static final Identifier RADIANT_TEXTURE =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/radiant_lance_effect.png");

    private static final RenderType SHEATH_RENDER_TYPE = RenderTypes.entityTranslucent(RADIANT_TEXTURE, false);
    private static final RenderType BEAM_ADDITIVE_TYPE = RenderTypes.lightning();

    private static final int FULL_BRIGHT = 15728880;
    private static final int RING_SEGMENTS = 24;

    private static final float IVORY_R = 1.0F;
    private static final float IVORY_G = 0xFD / 255.0F;
    private static final float IVORY_B = 0xF4 / 255.0F;

    private static final float GOLD_R = 1.0F;
    private static final float GOLD_G = 0xD7 / 255.0F;
    private static final float GOLD_B = 0x6A / 255.0F;

    private static final float SUNLIGHT_R = 1.0F;
    private static final float SUNLIGHT_G = 0xF0 / 255.0F;
    private static final float SUNLIGHT_B = 0xB5 / 255.0F;

    private static final float CRYSTAL_R = 0xC5 / 255.0F;
    private static final float CRYSTAL_G = 0xE8 / 255.0F;
    private static final float CRYSTAL_B = 0xF7 / 255.0F;

    public RadiantLanceBeamRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        RadiantLanceBeamEffectEntity.setParticleScaleSupplier(() -> switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.2;
        });
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.RADIANT_LANCE_BEAM_EFFECT.get(), RadiantLanceBeamRenderer::new);
    }

    @Override
    protected int getBlockLightLevel(RadiantLanceBeamEffectEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected AABB getBoundingBoxForCulling(RadiantLanceBeamEffectEntity entity) {
        Vec3 s = entity.getStartPos();
        Vec3 e = entity.getEndPos();
        if (s.equals(Vec3.ZERO) && e.equals(Vec3.ZERO)) {
            return entity.getBoundingBox().inflate(18.0);
        }
        return new AABB(s, e).inflate(2.5);
    }

    @Override
    public BeamRenderState createRenderState() {
        return new BeamRenderState();
    }

    @Override
    public void extractRenderState(RadiantLanceBeamEffectEntity entity, BeamRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.worldOrigin = entity.getStartPos();
        state.localEnd = entity.getEndPos().subtract(entity.getStartPos());
        state.chargeFraction = entity.getChargeFraction();
        state.hitEntity = entity.isHitEntity();
        state.hitBlock = entity.isHitBlock();
        state.beamSeed = entity.getBeamSeed();
    }

    @Override
    public void submit(
            BeamRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        double length = state.localEnd.length();
        if (length < 0.05) {
            return;
        }

        float elapsedSeconds = state.ageInTicks / 20.0F;
        float progress = Mth.clamp(elapsedSeconds / RadiantLanceBeamEffectEntity.VISUAL_DURATION_SECONDS, 0.0F, 1.0F);
        if (progress >= 1.0F) {
            return;
        }

        float widthSurge = progress < 0.18F
                ? Mth.lerp(progress / 0.18F, 0.70F, 1.15F)
                : Mth.lerp((progress - 0.18F) / 0.82F, 1.15F, 0.25F);
        float alphaFade = progress < 0.22F
                ? 1.0F
                : 1.0F - Mth.square((progress - 0.22F) / 0.78F);

        float powerScale = Mth.lerp(state.chargeFraction, 0.72F, 1.48F);
        float brightness = Mth.lerp(state.chargeFraction, 0.84F, 1.05F) * alphaFade;
        if (brightness <= 0.02F) {
            return;
        }

        Vec3 cameraLocal = (camera.pos != null)
                ? camera.pos.subtract(state.worldOrigin)
                : new Vec3(0.0, 0.0, -4.0);

        // Pass 1: Warm amber/gold translucent solar sheath + focused endpoint flare texture
        collector.submitCustomGeometry(poseStack, SHEATH_RENDER_TYPE,
                (pose, buffer) -> renderSunlightSheathAndFlare(
                        pose, buffer, state, cameraLocal, length, powerScale * widthSurge, brightness
                ));

        // Pass 2: Layered additive ivory core, golden illumination, crystalline refractions, and impact rays
        collector.order(1).submitCustomGeometry(poseStack, BEAM_ADDITIVE_TYPE,
                (pose, buffer) -> renderAdditiveSunlightLance(
                        pose, buffer, state, cameraLocal, length, powerScale * widthSurge, brightness, progress
                ));

        super.submit(state, poseStack, collector, camera);
    }

    private static void renderSunlightSheathAndFlare(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            BeamRenderState state,
            Vec3 cameraLocal,
            double length,
            float widthScale,
            float brightness
    ) {
        Vec3 dir = state.localEnd.scale(1.0 / length);
        int subdivisions = Mth.clamp((int) Math.ceil(length * 1.5), 4, 18);
        float baseHalfWidth = 0.185F * widthScale;
        int sheathAlpha = Mth.clamp(Math.round(195.0F * brightness), 0, 255);
        int sheathColor = ARGB.color(sheathAlpha, 255, 255, 255);

        for (int i = 0; i < subdivisions; i++) {
            float f0 = i / (float) subdivisions;
            float f1 = (i + 1) / (float) subdivisions;
            Vec3 p0 = state.localEnd.scale(f0);
            Vec3 p1 = state.localEnd.scale(f1);

            float w0 = baseHalfWidth * computeShaftProfile(f0);
            float w1 = baseHalfWidth * computeShaftProfile(f1);

            Vec3 mid = p0.lerp(p1, 0.5);
            Vec3 toCam = cameraLocal.subtract(mid);
            Vec3 side = computeSafeBillboardSide(dir, toCam);
            Vec3 norm = toCam.lengthSqr() > 1.0E-6 ? toCam.normalize() : new Vec3(0.0, 1.0, 0.0);

            Vec3 v0 = p0.subtract(side.scale(w0));
            Vec3 v1 = p0.add(side.scale(w0));
            Vec3 v2 = p1.add(side.scale(w1));
            Vec3 v3 = p1.subtract(side.scale(w1));

            float u0 = f0 * 2.5F;
            float u1 = f1 * 2.5F;

            buffer.addVertex(pose, (float) v0.x, (float) v0.y, (float) v0.z).setColor(sheathColor).setUv(u0, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
            buffer.addVertex(pose, (float) v1.x, (float) v1.y, (float) v1.z).setColor(sheathColor).setUv(u0, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
            buffer.addVertex(pose, (float) v2.x, (float) v2.y, (float) v2.z).setColor(sheathColor).setUv(u1, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
            buffer.addVertex(pose, (float) v3.x, (float) v3.y, (float) v3.z).setColor(sheathColor).setUv(u1, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
        }

        // Focused sunlight impact star-flare at entity or block endpoint
        if (state.hitEntity || state.hitBlock) {
            float flareSize = (state.hitEntity ? 0.92F : 0.62F) * widthScale;
            int flareAlpha = Mth.clamp(Math.round(240.0F * brightness), 0, 255);
            emitCameraBillboardQuad(pose, buffer, state.localEnd, cameraLocal, flareSize,
                    ARGB.color(flareAlpha, 255, 255, 255), 0.0F, 0.50F, 1.0F, 1.0F);
        }
    }

    private static void renderAdditiveSunlightLance(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            BeamRenderState state,
            Vec3 cameraLocal,
            double length,
            float widthScale,
            float brightness,
            float progress
    ) {
        Vec3 dir = state.localEnd.scale(1.0 / length);
        int subdivisions = Mth.clamp((int) Math.ceil(length * 1.5), 4, 18);

        // 1. Warm golden outer illumination + orthogonal cross-plane
        emitTaperedBeamLayer(pose, buffer, state.localEnd, dir, cameraLocal, subdivisions,
                0.125F * widthScale, GOLD_R, GOLD_G, GOLD_B, 0.65F * brightness, true);

        // 2. Pale sunlight mid-layer
        emitTaperedBeamLayer(pose, buffer, state.localEnd, dir, cameraLocal, subdivisions,
                0.080F * widthScale, SUNLIGHT_R, SUNLIGHT_G, SUNLIGHT_B, 0.80F * brightness, false);

        // 3. Brilliant radiant ivory-white central beam
        emitTaperedBeamLayer(pose, buffer, state.localEnd, dir, cameraLocal, subdivisions,
                0.042F * widthScale, IVORY_R, IVORY_G, IVORY_B, Math.min(1.0F, 0.98F * brightness), true);

        // 4. Subtle helical crystalline-blue chromatic refraction threads along the lance
        Vec3 refUp = Math.abs(dir.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 axisU = dir.cross(refUp).normalize();
        Vec3 axisV = dir.cross(axisU).normalize();

        int helixSteps = Mth.clamp((int) Math.ceil(length * 2.2), 6, 28);
        float helixRadius = 0.095F * widthScale;
        float phaseShift = progress * 10.0F;
        for (int thread = 0; thread < 2; thread++) {
            double threadAngle = thread * Math.PI;
            for (int i = 0; i < helixSteps; i++) {
                float f0 = i / (float) helixSteps;
                float f1 = (i + 1) / (float) helixSteps;
                double a0 = f0 * length * 1.65 - phaseShift + threadAngle;
                double a1 = f1 * length * 1.65 - phaseShift + threadAngle;

                float r0 = helixRadius * computeShaftProfile(f0);
                float r1 = helixRadius * computeShaftProfile(f1);

                Vec3 p0 = state.localEnd.scale(f0).add(axisU.scale(Math.cos(a0) * r0)).add(axisV.scale(Math.sin(a0) * r0));
                Vec3 p1 = state.localEnd.scale(f1).add(axisU.scale(Math.cos(a1) * r1)).add(axisV.scale(Math.sin(a1) * r1));
                Vec3 segDir = p1.subtract(p0).normalize();
                Vec3 side = computeSafeBillboardSide(segDir, cameraLocal.subtract(p0.lerp(p1, 0.5)));

                float hw = 0.014F * widthScale;
                emitPosColorQuad(pose, buffer,
                        p0.subtract(side.scale(hw)),
                        p0.add(side.scale(hw)),
                        p1.add(side.scale(hw)),
                        p1.subtract(side.scale(hw)),
                        CRYSTAL_R, CRYSTAL_G, CRYSTAL_B, 0.62F * brightness);
            }
        }

        // 5. Concentric solar propulsion shock-rings near caster muzzle sliding forward
        for (int ringIdx = 0; ringIdx < 2; ringIdx++) {
            float ringDistFraction = Math.min(0.85F, 0.05F + progress * 0.42F + ringIdx * 0.14F);
            Vec3 ringCenter = state.localEnd.scale(ringDistFraction);
            float ringR = (0.19F + ringIdx * 0.08F + progress * 0.16F) * widthScale;
            float ringAlpha = (1.0F - progress) * (ringIdx == 0 ? 0.72F : 0.48F);
            emitBeamAxisRing(pose, buffer, ringCenter, axisU, axisV, ringR, 0.016F * widthScale,
                    ringIdx == 0 ? GOLD_R : CRYSTAL_R,
                    ringIdx == 0 ? GOLD_G : CRYSTAL_G,
                    ringIdx == 0 ? GOLD_B : CRYSTAL_B,
                    ringAlpha);
        }

        // 6. Focused impact flash spikes at endpoint
        if (state.hitEntity || state.hitBlock) {
            int spikeCount = state.hitEntity ? 8 : 5;
            float baseLen = (state.hitEntity ? 0.88F : 0.54F) * widthScale;
            for (int r = 0; r < spikeCount; r++) {
                double theta = (Math.PI * 2.0 * r / spikeCount) + (state.beamSeed & 0xFF) * 0.05;
                double phi = ((r % 2 == 0) ? 0.35 : -0.35);
                Vec3 offsetDir = axisU.scale(Math.cos(theta) * Math.cos(phi))
                        .add(axisV.scale(Math.sin(theta) * Math.cos(phi)))
                        .add(dir.scale(-Math.sin(phi)))
                        .normalize();
                Vec3 tip = state.localEnd.add(offsetDir.scale(baseLen));
                Vec3 side = computeSafeBillboardSide(offsetDir, cameraLocal.subtract(state.localEnd));

                boolean crystal = (r % 3 == 0);
                float baseW = 0.030F * widthScale;
                emitPosColorQuad(pose, buffer,
                        state.localEnd.subtract(side.scale(baseW)),
                        state.localEnd.add(side.scale(baseW)),
                        tip.add(side.scale(0.004)),
                        tip.subtract(side.scale(0.004)),
                        crystal ? CRYSTAL_R : IVORY_R,
                        crystal ? CRYSTAL_G : IVORY_G,
                        crystal ? CRYSTAL_B : IVORY_B,
                        0.88F * brightness);
            }
        }
    }

    private static void emitTaperedBeamLayer(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 localEnd,
            Vec3 dir,
            Vec3 cameraLocal,
            int subdivisions,
            float baseHalfWidth,
            float r, float g, float b, float alpha,
            boolean addCrossPlane
    ) {
        for (int i = 0; i < subdivisions; i++) {
            float f0 = i / (float) subdivisions;
            float f1 = (i + 1) / (float) subdivisions;
            Vec3 p0 = localEnd.scale(f0);
            Vec3 p1 = localEnd.scale(f1);

            float w0 = baseHalfWidth * computeShaftProfile(f0);
            float w1 = baseHalfWidth * computeShaftProfile(f1);

            Vec3 mid = p0.lerp(p1, 0.5);
            Vec3 side = computeSafeBillboardSide(dir, cameraLocal.subtract(mid));

            emitPosColorQuad(pose, buffer,
                    p0.subtract(side.scale(w0)),
                    p0.add(side.scale(w0)),
                    p1.add(side.scale(w1)),
                    p1.subtract(side.scale(w1)),
                    r, g, b, alpha);

            if (addCrossPlane) {
                Vec3 ortho = dir.cross(side).normalize();
                float ow0 = w0 * 0.72F;
                float ow1 = w1 * 0.72F;
                emitPosColorQuad(pose, buffer,
                        p0.subtract(ortho.scale(ow0)),
                        p0.add(ortho.scale(ow0)),
                        p1.add(ortho.scale(ow1)),
                        p1.subtract(ortho.scale(ow1)),
                        r, g, b, alpha * 0.65F);
            }
        }
    }

    private static void emitBeamAxisRing(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            Vec3 axisU,
            Vec3 axisV,
            float radius,
            float halfThick,
            float r, float g, float b, float alpha
    ) {
        float rIn = Math.max(0.01F, radius - halfThick);
        float rOut = radius + halfThick;
        for (int i = 0; i < RING_SEGMENTS; i++) {
            double a0 = Math.PI * 2.0 * i / RING_SEGMENTS;
            double a1 = Math.PI * 2.0 * (i + 1) / RING_SEGMENTS;
            Vec3 rad0 = axisU.scale(Math.cos(a0)).add(axisV.scale(Math.sin(a0)));
            Vec3 rad1 = axisU.scale(Math.cos(a1)).add(axisV.scale(Math.sin(a1)));

            emitPosColorQuad(pose, buffer,
                    center.add(rad0.scale(rIn)),
                    center.add(rad0.scale(rOut)),
                    center.add(rad1.scale(rOut)),
                    center.add(rad1.scale(rIn)),
                    r, g, b, alpha);
        }
    }

    private static float computeShaftProfile(float f) {
        if (f < 0.08F) {
            return Mth.lerp(f / 0.08F, 0.55F, 1.05F);
        }
        return Mth.lerp((f - 0.08F) / 0.92F, 1.05F, 0.62F);
    }

    private static Vec3 computeSafeBillboardSide(Vec3 segDir, Vec3 toCam) {
        Vec3 side = segDir.cross(toCam);
        if (side.lengthSqr() < 1.0E-6) {
            Vec3 fallback = Math.abs(segDir.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
            side = segDir.cross(fallback);
        }
        return side.normalize();
    }

    private static void emitCameraBillboardQuad(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            Vec3 cameraLocal,
            float halfSize,
            int argbColor,
            float u0, float v0, float u1, float v1
    ) {
        Vec3 look = cameraLocal.subtract(center);
        if (look.lengthSqr() < 1.0E-6) {
            look = new Vec3(0.0, 0.0, 1.0);
        } else {
            look = look.normalize();
        }
        Vec3 worldUp = Math.abs(look.y) > 0.94 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 right = worldUp.cross(look).normalize();
        Vec3 up = look.cross(right).normalize();

        Vec3 p0 = center.subtract(right.scale(halfSize)).subtract(up.scale(halfSize));
        Vec3 p1 = center.add(right.scale(halfSize)).subtract(up.scale(halfSize));
        Vec3 p2 = center.add(right.scale(halfSize)).add(up.scale(halfSize));
        Vec3 p3 = center.subtract(right.scale(halfSize)).add(up.scale(halfSize));

        float nx = (float) look.x;
        float ny = (float) look.y;
        float nz = (float) look.z;

        buffer.addVertex(pose, (float) p0.x, (float) p0.y, (float) p0.z).setColor(argbColor).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, (float) p1.x, (float) p1.y, (float) p1.z).setColor(argbColor).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, (float) p2.x, (float) p2.y, (float) p2.z).setColor(argbColor).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, (float) p3.x, (float) p3.y, (float) p3.z).setColor(argbColor).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    private static void emitPosColorQuad(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 v0, Vec3 v1, Vec3 v2, Vec3 v3,
            float r, float g, float b, float a
    ) {
        buffer.addVertex(pose.pose(), (float) v0.x, (float) v0.y, (float) v0.z).setColor(r, g, b, a);
        buffer.addVertex(pose.pose(), (float) v1.x, (float) v1.y, (float) v1.z).setColor(r, g, b, a);
        buffer.addVertex(pose.pose(), (float) v2.x, (float) v2.y, (float) v2.z).setColor(r, g, b, a);
        buffer.addVertex(pose.pose(), (float) v3.x, (float) v3.y, (float) v3.z).setColor(r, g, b, a);
    }

    public static final class BeamRenderState extends EntityRenderState {
        public Vec3 worldOrigin = Vec3.ZERO;
        public Vec3 localEnd = Vec3.ZERO;
        public float chargeFraction;
        public boolean hitEntity;
        public boolean hitBlock;
        public long beamSeed;
    }
}
