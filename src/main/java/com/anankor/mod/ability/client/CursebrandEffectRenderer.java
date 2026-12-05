package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.CursebrandAbility;
import com.anankor.mod.ability.CursebrandEffectEntity;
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
 * Custom occult sigil & dark corruption renderer for {@link CursebrandEffectEntity}.
 * Smoothly follows the affected target and displays an underfoot arcane seal,
 * a glowing chest-bound cursed brand sigil facing outward, spiraling dark-violet corruption
 * tendrils, 20-tick pulse ripples, and a fractured expiration burst on natural completion.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class CursebrandEffectRenderer extends EntityRenderer<CursebrandEffectEntity, CursebrandEffectRenderer.CursebrandRenderState> {
    private static final Identifier CURSE_TEXTURE =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/cursebrand_effect.png");

    private static final RenderType BASE_CURSE_TYPE = RenderTypes.entityTranslucent(CURSE_TEXTURE, false);
    private static final RenderType GLOW_SIGIL_TYPE = RenderTypes.entityTranslucentEmissive(CURSE_TEXTURE, false);
    private static final RenderType PULSE_RAY_TYPE = RenderTypes.lightning();

    private static final int FULL_BRIGHT = 15728880;
    private static final int RING_SEGMENTS = 32;

    // Dark Nature palette channels for additive pulse/detonation flashes
    private static final float UMBRAL_R = 0x70 / 255.0F;
    private static final float UMBRAL_G = 0x45 / 255.0F;
    private static final float UMBRAL_B = 0x8B / 255.0F;

    private static final float PALE_AMETHYST_R = 0xC4 / 255.0F;
    private static final float PALE_AMETHYST_G = 0xA5 / 255.0F;
    private static final float PALE_AMETHYST_B = 0xE5 / 255.0F;

    private static final float SILVER_R = 0xD7 / 255.0F;
    private static final float SILVER_G = 0xCB / 255.0F;
    private static final float SILVER_B = 0xE3 / 255.0F;

    public CursebrandEffectRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        CursebrandEffectEntity.setParticleScaleSupplier(() -> switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.2;
        });
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.CURSEBRAND_EFFECT.get(), CursebrandEffectRenderer::new);
    }

    @Override
    protected int getBlockLightLevel(CursebrandEffectEntity entity, BlockPos pos) {
        return 12;
    }

    @Override
    protected AABB getBoundingBoxForCulling(CursebrandEffectEntity entity) {
        return entity.getBoundingBox().inflate(3.0);
    }

    @Override
    public CursebrandRenderState createRenderState() {
        return new CursebrandRenderState();
    }

    @Override
    public void extractRenderState(CursebrandEffectEntity entity, CursebrandRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.elapsedTicks = entity.getElapsedTicks();
        state.pulseFlash = entity.getPulseFlashIntensity();
        state.detonating = entity.isDetonating();
        state.detonationProgress = state.detonating
                ? Mth.clamp((entity.getDetonationTicks() + partialTicks) / CursebrandEffectEntity.DETONATION_DURATION_TICKS, 0.0F, 1.0F)
                : 0.0F;

        Vec3 entityPos = entity.getPosition(partialTicks);
        Entity target = entity.getTargetEntity();
        if (target != null && target.isAlive()) {
            Vec3 targetCenter = target.getPosition(partialTicks).add(0.0, target.getBbHeight() * 0.55, 0.0);
            state.worldAnchor = targetCenter;
            state.followOffset = targetCenter.subtract(entityPos);
            state.targetRadius = Math.max(0.35F, target.getBbWidth() * 0.55F);
            state.targetHalfHeight = Math.max(0.45F, target.getBbHeight() * 0.55F);
            state.targetScale = Mth.clamp(Math.max(target.getBbWidth() * 1.15F, target.getBbHeight() * 0.58F), 0.72F, 2.35F);
        } else {
            state.worldAnchor = entityPos;
            state.followOffset = Vec3.ZERO;
            state.targetRadius = 0.45F;
            state.targetHalfHeight = 0.85F;
            state.targetScale = 1.0F;
        }
    }

    @Override
    public void submit(
            CursebrandRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        float timeSec = state.ageInTicks / 20.0F;
        Vec3 cameraLocal = (camera.pos != null)
                ? camera.pos.subtract(state.worldAnchor)
                : new Vec3(0.0, 0.0, -3.0);

        poseStack.pushPose();
        poseStack.translate(state.followOffset.x, state.followOffset.y, state.followOffset.z);

        if (state.detonating) {
            float d = state.detonationProgress;
            if (d < 1.0F) {
                collector.submitCustomGeometry(poseStack, GLOW_SIGIL_TYPE,
                        (pose, buffer) -> renderDetonationBurst(pose, buffer, state, cameraLocal, d));
                collector.order(1).submitCustomGeometry(poseStack, PULSE_RAY_TYPE,
                        (pose, buffer) -> renderDetonationRays(pose, buffer, state, cameraLocal, d));
            }
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
            return;
        }

        float spawnFade = Mth.clamp(state.ageInTicks / 5.0F, 0.0F, 1.0F);
        float progress = Mth.clamp(state.elapsedTicks / (float) CursebrandAbility.DURATION_TICKS, 0.0F, 1.0F);
        float breathe = 0.84F + 0.16F * Mth.sin(timeSec * 5.2F) + 0.30F * state.pulseFlash;

        // Pass 1: Dark obsidian/abyssal underfoot arcane ring + spiraling corruption tendrils
        collector.submitCustomGeometry(poseStack, BASE_CURSE_TYPE,
                (pose, buffer) -> renderBaseOccultAura(pose, buffer, state, cameraLocal, timeSec, spawnFade, progress, breathe));

        // Pass 2: Glowing cursed sigil chest-mark & periodic 20-tick pulse wave
        collector.order(1).submitCustomGeometry(poseStack, GLOW_SIGIL_TYPE,
                (pose, buffer) -> renderGlowingSigilMark(pose, buffer, state, cameraLocal, timeSec, spawnFade, breathe));

        // Pass 3: Subtle pulse burst rays during 20-tick damage pulses
        if (state.pulseFlash > 0.02F) {
            collector.order(2).submitCustomGeometry(poseStack, PULSE_RAY_TYPE,
                    (pose, buffer) -> renderPulseRing(pose, buffer, state, cameraLocal, state.pulseFlash));
        }

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void renderBaseOccultAura(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            CursebrandRenderState state,
            Vec3 cameraLocal,
            float timeSec,
            float spawnFade,
            float progress,
            float breathe
    ) {
        float groundY = -state.targetHalfHeight + 0.03F;
        float sealRadius = (0.72F + 0.06F * progress) * state.targetScale * Mth.lerp(spawnFade, 0.45F, 1.0F);
        int ringAlpha = Mth.clamp(Math.round(215.0F * spawnFade * Math.min(1.0F, breathe)), 0, 255);
        int ringColor = ARGB.color(ringAlpha, 255, 255, 255);

        // Underfoot Outer Rune Ring (Tile 0,0 -> u:0..0.5, v:0..0.5)
        emitHorizontalRotatingQuad(pose, buffer, new Vec3(0.0, groundY, 0.0), sealRadius, timeSec * 0.85F,
                ringColor, 0.0F, 0.0F, 0.5F, 0.5F);

        // Underfoot Inner Brand Seal (Tile 1,0 -> u:0.5..1.0, v:0..0.5) at slight +0.018 separation
        emitHorizontalRotatingQuad(pose, buffer, new Vec3(0.0, groundY + 0.018F, 0.0), sealRadius * 0.72F, -timeSec * 1.25F,
                ringColor, 0.5F, 0.0F, 1.0F, 0.5F);

        // 3 dark-violet corruption tendrils spiraling upward around the cursed target
        int tendrilAlpha = Mth.clamp(Math.round(175.0F * spawnFade), 0, 255);
        int tendrilColor = ARGB.color(tendrilAlpha, 255, 255, 255);
        int segs = 12;
        float rBase = state.targetRadius + 0.14F;
        float hBottom = -state.targetHalfHeight + 0.08F;
        float hTop = state.targetHalfHeight * 0.62F;

        for (int t = 0; t < 3; t++) {
            double baseAngle = (Math.PI * 2.0 * t / 3.0) + timeSec * 1.35F;
            for (int i = 0; i < segs; i++) {
                float f0 = i / (float) segs;
                float f1 = (i + 1) / (float) segs;

                double a0 = baseAngle + f0 * 2.4;
                double a1 = baseAngle + f1 * 2.4;
                float r0 = rBase * (1.0F + 0.14F * Mth.sin(f0 * 4.0F + timeSec * 3.0F));
                float r1 = rBase * (1.0F + 0.14F * Mth.sin(f1 * 4.0F + timeSec * 3.0F));

                Vec3 p0 = new Vec3(Math.cos(a0) * r0, Mth.lerp(f0, hBottom, hTop), Math.sin(a0) * r0);
                Vec3 p1 = new Vec3(Math.cos(a1) * r1, Mth.lerp(f1, hBottom, hTop), Math.sin(a1) * r1);
                Vec3 segDir = p1.subtract(p0).normalize();
                Vec3 toCam = cameraLocal.subtract(p0.lerp(p1, 0.5));
                Vec3 side = computeSafeBillboardSide(segDir, toCam);
                Vec3 norm = toCam.lengthSqr() > 1.0E-6 ? toCam.normalize() : new Vec3(0.0, 1.0, 0.0);

                float hw0 = 0.085F * state.targetScale * Mth.sin(f0 * (float) Math.PI);
                float hw1 = 0.085F * state.targetScale * Mth.sin(f1 * (float) Math.PI);
                float u0 = f0 * 0.5F;
                float u1 = f1 * 0.5F;

                Vec3 v0 = p0.subtract(side.scale(hw0));
                Vec3 v1 = p0.add(side.scale(hw0));
                Vec3 v2 = p1.add(side.scale(hw1));
                Vec3 v3 = p1.subtract(side.scale(hw1));

                buffer.addVertex(pose, (float) v0.x, (float) v0.y, (float) v0.z).setColor(tendrilColor).setUv(u0, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
                buffer.addVertex(pose, (float) v1.x, (float) v1.y, (float) v1.z).setColor(tendrilColor).setUv(u0, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
                buffer.addVertex(pose, (float) v2.x, (float) v2.y, (float) v2.z).setColor(tendrilColor).setUv(u1, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
                buffer.addVertex(pose, (float) v3.x, (float) v3.y, (float) v3.z).setColor(tendrilColor).setUv(u1, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) norm.x, (float) norm.y, (float) norm.z);
            }
        }
    }

    private static void renderGlowingSigilMark(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            CursebrandRenderState state,
            Vec3 cameraLocal,
            float timeSec,
            float spawnFade,
            float breathe
    ) {
        // Place the chest-brand sigil just outside the target's torso facing toward the viewer
        Vec3 camHoriz = new Vec3(cameraLocal.x, 0.0, cameraLocal.z);
        Vec3 frontNormal = camHoriz.lengthSqr() > 1.0E-5 ? camHoriz.normalize() : new Vec3(0.0, 0.0, 1.0);
        Vec3 markCenter = frontNormal.scale(state.targetRadius + 0.16F).add(0.0, 0.08 * state.targetHalfHeight, 0.0);

        float markRadius = (0.42F + 0.08F * state.pulseFlash) * state.targetScale * Mth.lerp(spawnFade, 0.40F, 1.0F);
        int sigilAlpha = Mth.clamp(Math.round(235.0F * spawnFade * Math.min(1.0F, breathe)), 0, 255);
        int sigilColor = ARGB.color(sigilAlpha, 255, 255, 255);

        // Outer rune halo in front of chest
        emitOrientedRotatedQuad(pose, buffer, markCenter, frontNormal, markRadius, -timeSec * 1.15F,
                sigilColor, 0.0F, 0.0F, 0.5F, 0.5F);
        // Inner glowing cursed brand crest depth-separated slightly toward viewer
        emitOrientedRotatedQuad(pose, buffer, markCenter.add(frontNormal.scale(0.025)), frontNormal,
                markRadius * 0.78F, timeSec * 1.65F, sigilColor, 0.5F, 0.0F, 1.0F, 0.5F);
    }

    private static void renderPulseRing(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            CursebrandRenderState state,
            Vec3 cameraLocal,
            float pulseFlash
    ) {
        float age = 1.0F - pulseFlash;
        float radius = Mth.lerp(age, 0.42F, 1.25F) * state.targetScale;
        float alpha = pulseFlash * 0.72F;

        Vec3 axisU = new Vec3(1.0, 0.0, 0.0);
        Vec3 axisV = new Vec3(0.0, 0.0, 1.0);
        emitAxisRing(pose, buffer, Vec3.ZERO, axisU, axisV, radius, 0.028F * state.targetScale,
                PALE_AMETHYST_R, PALE_AMETHYST_G, PALE_AMETHYST_B, alpha);

        Vec3 camDir = cameraLocal.lengthSqr() > 1.0E-6 ? cameraLocal.normalize() : new Vec3(0.0, 0.0, 1.0);
        Vec3 worldUp = Math.abs(camDir.y) > 0.94 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 camR = worldUp.cross(camDir).normalize();
        Vec3 camU = camDir.cross(camR).normalize();
        emitAxisRing(pose, buffer, Vec3.ZERO, camR, camU, radius * 0.76F, 0.022F * state.targetScale,
                SILVER_R, SILVER_G, SILVER_B, alpha * 0.85F);
    }

    private static void renderDetonationBurst(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            CursebrandRenderState state,
            Vec3 cameraLocal,
            float d
    ) {
        float fade = 1.0F - d * d;
        float radius = Mth.lerp(d, 0.65F, 2.05F) * state.targetScale;
        int alpha = Mth.clamp(Math.round(245.0F * fade), 0, 255);
        int color = ARGB.color(alpha, 255, 255, 255);

        // Fractured detonation burst flare facing camera + expanding ground seal shatter
        Vec3 look = cameraLocal.lengthSqr() > 1.0E-6 ? cameraLocal.normalize() : new Vec3(0.0, 0.0, 1.0);
        emitOrientedRotatedQuad(pose, buffer, Vec3.ZERO, look, radius, d * 2.2F, color,
                0.5F, 0.5F, 1.0F, 1.0F);
        emitHorizontalRotatingQuad(pose, buffer, new Vec3(0.0, -state.targetHalfHeight + 0.04F, 0.0),
                radius * 0.92F, -d * 3.0F, color, 0.5F, 0.5F, 1.0F, 1.0F);
    }

    private static void renderDetonationRays(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            CursebrandRenderState state,
            Vec3 cameraLocal,
            float d
    ) {
        float alpha = (1.0F - d) * 0.85F;
        if (alpha <= 0.02F) {
            return;
        }
        int rayCount = 8;
        float reach = Mth.lerp(d, 0.45F, 1.85F) * state.targetScale;
        for (int i = 0; i < rayCount; i++) {
            double theta = Math.PI * 2.0 * i / rayCount + d * 0.8;
            double pitch = (i % 2 == 0 ? 0.38 : -0.25);
            Vec3 dir = new Vec3(Math.cos(theta) * Math.cos(pitch), Math.sin(pitch), Math.sin(theta) * Math.cos(pitch)).normalize();
            Vec3 tip = dir.scale(reach);
            Vec3 side = computeSafeBillboardSide(dir, cameraLocal);
            float baseW = 0.055F * state.targetScale * (1.0F - d * 0.5F);
            boolean bright = (i % 2 == 0);
            emitPosColorQuad(pose, buffer,
                    side.scale(-baseW),
                    side.scale(baseW),
                    tip.add(side.scale(0.006)),
                    tip.subtract(side.scale(0.006)),
                    bright ? SILVER_R : UMBRAL_R,
                    bright ? SILVER_G : UMBRAL_G,
                    bright ? SILVER_B : UMBRAL_B,
                    alpha);
        }
    }

    private static void emitHorizontalRotatingQuad(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            float radius,
            float angleRad,
            int argbColor,
            float u0, float v0, float u1, float v1
    ) {
        float c = Mth.cos(angleRad) * radius;
        float s = Mth.sin(angleRad) * radius;

        Vec3 p0 = center.add(-c + s, 0.0, -s - c);
        Vec3 p1 = center.add(c + s, 0.0, s - c);
        Vec3 p2 = center.add(c - s, 0.0, s + c);
        Vec3 p3 = center.add(-c - s, 0.0, -s + c);

        // Top face
        buffer.addVertex(pose, (float) p0.x, (float) p0.y, (float) p0.z).setColor(argbColor).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        buffer.addVertex(pose, (float) p1.x, (float) p1.y, (float) p1.z).setColor(argbColor).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        buffer.addVertex(pose, (float) p2.x, (float) p2.y, (float) p2.z).setColor(argbColor).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        buffer.addVertex(pose, (float) p3.x, (float) p3.y, (float) p3.z).setColor(argbColor).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);

        // Bottom face
        buffer.addVertex(pose, (float) p3.x, (float) p3.y, (float) p3.z).setColor(argbColor).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
        buffer.addVertex(pose, (float) p2.x, (float) p2.y, (float) p2.z).setColor(argbColor).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
        buffer.addVertex(pose, (float) p1.x, (float) p1.y, (float) p1.z).setColor(argbColor).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
        buffer.addVertex(pose, (float) p0.x, (float) p0.y, (float) p0.z).setColor(argbColor).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
    }

    private static void emitOrientedRotatedQuad(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            Vec3 normal,
            float radius,
            float angleRad,
            int argbColor,
            float u0, float v0, float u1, float v1
    ) {
        Vec3 worldUp = Math.abs(normal.y) > 0.94 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 right = worldUp.cross(normal).normalize();
        Vec3 up = normal.cross(right).normalize();

        float c = Mth.cos(angleRad);
        float s = Mth.sin(angleRad);
        Vec3 rotRight = right.scale(c).add(up.scale(s)).scale(radius);
        Vec3 rotUp = up.scale(c).subtract(right.scale(s)).scale(radius);

        Vec3 p0 = center.subtract(rotRight).subtract(rotUp);
        Vec3 p1 = center.add(rotRight).subtract(rotUp);
        Vec3 p2 = center.add(rotRight).add(rotUp);
        Vec3 p3 = center.subtract(rotRight).add(rotUp);

        float nx = (float) normal.x;
        float ny = (float) normal.y;
        float nz = (float) normal.z;

        buffer.addVertex(pose, (float) p0.x, (float) p0.y, (float) p0.z).setColor(argbColor).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, (float) p1.x, (float) p1.y, (float) p1.z).setColor(argbColor).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, (float) p2.x, (float) p2.y, (float) p2.z).setColor(argbColor).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, (float) p3.x, (float) p3.y, (float) p3.z).setColor(argbColor).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    private static void emitAxisRing(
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

    private static Vec3 computeSafeBillboardSide(Vec3 segDir, Vec3 toCam) {
        Vec3 side = segDir.cross(toCam);
        if (side.lengthSqr() < 1.0E-6) {
            Vec3 fallback = Math.abs(segDir.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
            side = segDir.cross(fallback);
        }
        return side.normalize();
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

    public static final class CursebrandRenderState extends EntityRenderState {
        public int elapsedTicks;
        public float pulseFlash;
        public boolean detonating;
        public float detonationProgress;
        public Vec3 worldAnchor = Vec3.ZERO;
        public Vec3 followOffset = Vec3.ZERO;
        public float targetRadius = 0.45F;
        public float targetHalfHeight = 0.85F;
        public float targetScale = 1.0F;
    }
}
