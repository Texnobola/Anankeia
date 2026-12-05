package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.RadiantLanceAbility;
import com.anankor.mod.ability.RadiantLanceChargeEffectEntity;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Procedural charge-up renderer for {@link RadiantLanceChargeEffectEntity}.
 * Visually communicates Early (<10t), Medium (10..59t), and Maximum (60t) charge states
 * around the caster's main hand using strictly the Light Nature palette.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class RadiantLanceChargeRenderer extends EntityRenderer<RadiantLanceChargeEffectEntity, RadiantLanceChargeRenderer.ChargeRenderState> {
    private static final Identifier RADIANT_TEXTURE =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/radiant_lance_effect.png");

    private static final RenderType FLARE_RENDER_TYPE = RenderTypes.entityTranslucent(RADIANT_TEXTURE, false);
    private static final RenderType ADDITIVE_RENDER_TYPE = RenderTypes.lightning();

    private static final int FULL_BRIGHT = 15728880;
    private static final int RING_SEGMENTS = 28;

    private static final float IVORY_R = 1.0F;
    private static final float IVORY_G = 0xFD / 255.0F;
    private static final float IVORY_B = 0xF4 / 255.0F;

    private static final float GOLD_R = 1.0F;
    private static final float GOLD_G = 0xD7 / 255.0F;
    private static final float GOLD_B = 0x6A / 255.0F;

    private static final float SUNLIGHT_R = 1.0F;
    private static final float SUNLIGHT_G = 0xF0 / 255.0F;
    private static final float SUNLIGHT_B = 0xB5 / 255.0F;

    private static final float AMBER_R = 0xEF / 255.0F;
    private static final float AMBER_G = 0xB6 / 255.0F;
    private static final float AMBER_B = 0x4F / 255.0F;

    private static final float CRYSTAL_R = 0xC5 / 255.0F;
    private static final float CRYSTAL_G = 0xE8 / 255.0F;
    private static final float CRYSTAL_B = 0xF7 / 255.0F;

    public RadiantLanceChargeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        RadiantLanceChargeEffectEntity.setParticleScaleSupplier(() -> switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.2;
        });
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.RADIANT_LANCE_CHARGE_EFFECT.get(), RadiantLanceChargeRenderer::new);
    }

    @Override
    protected int getBlockLightLevel(RadiantLanceChargeEffectEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected AABB getBoundingBoxForCulling(RadiantLanceChargeEffectEntity entity) {
        return entity.getBoundingBox().inflate(2.5);
    }

    @Override
    public ChargeRenderState createRenderState() {
        return new ChargeRenderState();
    }

    @Override
    public void extractRenderState(RadiantLanceChargeEffectEntity entity, ChargeRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.chargeTicks = entity.getChargeTicks();
        state.maxFlashElapsed = entity.getClientMaxFlashAge() >= 0
                ? Math.max(0.0F, (entity.tickCount + partialTicks) - entity.getClientMaxFlashAge())
                : -1.0F;

        Vec3 entityPos = entity.getPosition(partialTicks);
        Entity owner = entity.getOwnerEntity();
        if (owner != null && owner.isAlive()) {
            Vec3 eye = owner.getEyePosition(partialTicks);
            Vec3 look = owner.getViewVector(partialTicks);
            if (look.lengthSqr() < 1.0E-6) {
                look = Vec3.directionFromRotation(owner.getViewXRot(partialTicks), owner.getViewYRot(partialTicks));
            } else {
                look = look.normalize();
            }
            Vec3 handWorld = RadiantLanceAbility.computeCasterHandOrigin(eye, look);
            state.worldAnchor = handWorld;
            state.handOffset = handWorld.subtract(entityPos);
        } else {
            state.worldAnchor = entityPos;
            state.handOffset = Vec3.ZERO;
        }
    }

    @Override
    public void submit(
            ChargeRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        float timeSec = state.ageInTicks / 20.0F;
        float smoothTicks = Math.min(RadiantLanceAbility.MAX_CHARGE_TICKS,
                Math.max(state.chargeTicks, state.ageInTicks));
        float overallRatio = Mth.clamp(smoothTicks / RadiantLanceAbility.MAX_CHARGE_TICKS, 0.0F, 1.0F);
        boolean minReached = state.chargeTicks >= RadiantLanceAbility.MIN_CHARGE_TICKS;
        boolean maxReached = state.chargeTicks >= RadiantLanceAbility.MAX_CHARGE_TICKS;

        Vec3 cameraLocal = (camera.pos != null)
                ? camera.pos.subtract(state.worldAnchor)
                : new Vec3(0.0, 0.0, -3.0);

        poseStack.pushPose();
        poseStack.translate(state.handOffset.x, state.handOffset.y, state.handOffset.z);

        // Pass 1: Textured soft golden/ivory central solar flare
        collector.submitCustomGeometry(poseStack, FLARE_RENDER_TYPE,
                (pose, buffer) -> renderCoreFlare(pose, buffer, cameraLocal, overallRatio, maxReached, timeSec));

        // Pass 2: Additive rings, converging solar streams, crystalline blue refractions, and unstable max-charge pulse
        collector.order(1).submitCustomGeometry(poseStack, ADDITIVE_RENDER_TYPE,
                (pose, buffer) -> renderAdditiveChargeGeometry(
                        pose, buffer, cameraLocal, overallRatio, minReached, maxReached, timeSec, state.maxFlashElapsed
                ));

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void renderCoreFlare(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 cameraLocal,
            float overallRatio,
            boolean maxReached,
            float timeSec
    ) {
        float pulse = maxReached
                ? (1.0F + 0.14F * Mth.sin(timeSec * 36.0F))
                : (1.0F + 0.06F * Mth.sin(timeSec * 12.0F));
        float radius = Mth.lerp(overallRatio, 0.17F, 0.44F) * pulse;
        int alpha = Mth.clamp(Math.round(Mth.lerp(overallRatio, 165.0F, 250.0F)), 0, 255);
        int color = ARGB.color(alpha, 255, 255, 255);

        emitCameraBillboardQuad(pose, buffer, Vec3.ZERO, cameraLocal, radius, color, 0.0F, 0.50F, 1.0F, 1.0F);
    }

    private static void renderAdditiveChargeGeometry(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 cameraLocal,
            float overallRatio,
            boolean minReached,
            boolean maxReached,
            float timeSec,
            float maxFlashElapsed
    ) {
        Vec3 camDir = cameraLocal.lengthSqr() > 1.0E-6 ? cameraLocal.normalize() : new Vec3(0.0, 0.0, 1.0);
        Vec3 worldUp = Math.abs(camDir.y) > 0.94 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 camRight = worldUp.cross(camDir).normalize();
        Vec3 camUp = camDir.cross(camRight).normalize();

        // Condensed ivory-white inner core diamond (grows brighter & sharper as charge climbs)
        float coreRadius = Mth.lerp(overallRatio, 0.055F, 0.145F)
                * (maxReached ? 1.05F + 0.18F * Mth.sin(timeSec * 42.0F) : 1.0F);
        emitGlowingDiamond(pose, buffer, Vec3.ZERO, camRight, camUp, coreRadius,
                IVORY_R, IVORY_G, IVORY_B, Mth.lerp(overallRatio, 0.72F, 0.98F));

        // Early -> Medium -> Max golden illumination halo ring
        float haloRadius = Mth.lerp(overallRatio, 0.11F, 0.25F);
        emitOrbitRing(pose, buffer, Vec3.ZERO, camRight, camUp, haloRadius, 0.020F + 0.018F * overallRatio,
                timeSec * 1.8F, GOLD_R, GOLD_G, GOLD_B, Mth.lerp(overallRatio, 0.35F, 0.78F), false);

        // Medium+ stage (chargeTicks >= 10): converging golden light streams & soft crystalline-blue refraction
        if (minReached) {
            float mediumFactor = Mth.clamp((overallRatio - 0.16F) / 0.84F, 0.0F, 1.0F);

            // Counter-rotating amber solar containment ring
            Vec3 tiltAxisA = camRight.scale(0.85).add(camUp.scale(0.52)).normalize();
            Vec3 tiltAxisB = camUp.scale(0.82).subtract(camDir.scale(0.57)).normalize();
            float outerRingRadius = Mth.lerp(mediumFactor, 0.26F, 0.36F);
            emitOrbitRing(pose, buffer, Vec3.ZERO, tiltAxisA, tiltAxisB, outerRingRadius, 0.016F + 0.010F * mediumFactor,
                    -timeSec * 3.4F, AMBER_R, AMBER_G, AMBER_B, 0.55F + 0.28F * mediumFactor, true);

            // Soft crystalline-blue faceted refraction shards circling the energy core
            int shardCount = maxReached ? 6 : 4;
            float orbitR = Mth.lerp(mediumFactor, 0.24F, 0.30F);
            for (int i = 0; i < shardCount; i++) {
                double theta = (Math.PI * 2.0 * i / shardCount) + timeSec * (maxReached ? 5.2F : 2.8F);
                Vec3 shardPos = camRight.scale(Math.cos(theta) * orbitR).add(camUp.scale(Math.sin(theta) * orbitR));
                float shardSize = 0.045F + 0.025F * mediumFactor;
                emitGlowingDiamond(pose, buffer, shardPos, camRight, camUp, shardSize,
                        CRYSTAL_R, CRYSTAL_G, CRYSTAL_B, 0.65F + 0.22F * mediumFactor);
            }

            // Converging light streaks pulling into hand
            int streamCount = maxReached ? 6 : 4;
            for (int i = 0; i < streamCount; i++) {
                double phase = ((timeSec * (maxReached ? 3.2F : 2.0F)) + i / (double) streamCount) % 1.0;
                double theta = i * 2.39996 + Math.floor(timeSec * 6.0F) * 0.45;
                Vec3 radial = camRight.scale(Math.cos(theta)).add(camUp.scale(Math.sin(theta)));
                double outerD = (1.0 - phase) * (0.48 + 0.14 * mediumFactor);
                double innerD = Math.max(0.05, outerD - 0.16);
                Vec3 pOuter = radial.scale(outerD);
                Vec3 pInner = radial.scale(innerD);
                Vec3 side = camDir.cross(radial).normalize();
                float w = 0.012F * (1.0F - (float) phase * 0.4F);
                emitPosColorQuad(pose, buffer,
                        pOuter.subtract(side.scale(w)),
                        pOuter.add(side.scale(w)),
                        pInner.add(side.scale(w * 0.4)),
                        pInner.subtract(side.scale(w * 0.4)),
                        SUNLIGHT_R, SUNLIGHT_G, SUNLIGHT_B, 0.70F * (float) Math.sin(Math.PI * phase));
            }
        }

        // Maximum charge (60 ticks): rapid unstable solar corona spikes + expanding max-charge pulse
        if (maxReached) {
            int spikeCount = 8;
            long snap = (long) Math.floor(timeSec * 22.0F);
            for (int i = 0; i < spikeCount; i++) {
                float jitterAngle = ((snap * 131L + i * 73L) % 360) * Mth.DEG_TO_RAD;
                Vec3 dir = camRight.scale(Math.cos(jitterAngle)).add(camUp.scale(Math.sin(jitterAngle)));
                float len = 0.28F + 0.16F * ((i + snap) % 3) * 0.5F;
                Vec3 tip = dir.scale(len);
                Vec3 side = camDir.cross(dir).normalize();
                float baseW = 0.022F;
                boolean blue = (i % 3 == 0);
                emitPosColorQuad(pose, buffer,
                        side.scale(-baseW),
                        side.scale(baseW),
                        tip.add(side.scale(0.004)),
                        tip.subtract(side.scale(0.004)),
                        blue ? CRYSTAL_R : IVORY_R,
                        blue ? CRYSTAL_G : IVORY_G,
                        blue ? CRYSTAL_B : IVORY_B,
                        0.82F);
            }

            // Brief visual indication ring when 60-tick maximum charge is first reached
            if (maxFlashElapsed >= 0.0F && maxFlashElapsed < 9.0F) {
                float flashT = maxFlashElapsed / 9.0F;
                float pulseR = Mth.lerp(flashT, 0.18F, 0.72F);
                float pulseAlpha = (1.0F - flashT) * 0.90F;
                emitOrbitRing(pose, buffer, Vec3.ZERO, camRight, camUp, pulseR, 0.032F * (1.0F - flashT * 0.5F),
                        timeSec * 6.0F, CRYSTAL_R, CRYSTAL_G, CRYSTAL_B, pulseAlpha, false);
                emitOrbitRing(pose, buffer, Vec3.ZERO, camRight, camUp, pulseR * 0.85F, 0.024F * (1.0F - flashT * 0.5F),
                        -timeSec * 6.0F, IVORY_R, IVORY_G, IVORY_B, pulseAlpha, false);
            }
        }
    }

    private static void emitOrbitRing(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            Vec3 axisA,
            Vec3 axisB,
            float radius,
            float halfThickness,
            float angleOffset,
            float r, float g, float b, float alpha,
            boolean dashed
    ) {
        for (int i = 0; i < RING_SEGMENTS; i++) {
            if (dashed && (i % 4 == 3)) {
                continue;
            }
            double a0 = (Math.PI * 2.0 * i / RING_SEGMENTS) + angleOffset;
            double a1 = (Math.PI * 2.0 * (i + 1) / RING_SEGMENTS) + angleOffset;

            Vec3 radial0 = axisA.scale(Math.cos(a0)).add(axisB.scale(Math.sin(a0)));
            Vec3 radial1 = axisA.scale(Math.cos(a1)).add(axisB.scale(Math.sin(a1)));

            float rIn = Math.max(0.01F, radius - halfThickness);
            float rOut = radius + halfThickness;

            emitPosColorQuad(pose, buffer,
                    center.add(radial0.scale(rIn)),
                    center.add(radial0.scale(rOut)),
                    center.add(radial1.scale(rOut)),
                    center.add(radial1.scale(rIn)),
                    r, g, b, alpha);
        }
    }

    private static void emitGlowingDiamond(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            Vec3 right,
            Vec3 up,
            float radius,
            float r, float g, float b, float alpha
    ) {
        emitPosColorQuad(pose, buffer,
                center.subtract(right.scale(radius)),
                center.add(up.scale(radius)),
                center.add(right.scale(radius)),
                center.subtract(up.scale(radius)),
                r, g, b, alpha);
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

    public static final class ChargeRenderState extends EntityRenderState {
        public int chargeTicks;
        public float maxFlashElapsed = -1.0F;
        public Vec3 worldAnchor = Vec3.ZERO;
        public Vec3 handOffset = Vec3.ZERO;
    }
}
