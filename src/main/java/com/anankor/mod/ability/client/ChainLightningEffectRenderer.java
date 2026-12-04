package com.anankor.mod.ability.client;

import com.anankor.mod.ability.AbilityEntities;
import com.anankor.mod.ability.ChainLightningEffectEntity;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Custom procedural electrical discharge renderer for {@link ChainLightningEffectEntity}.
 * Connects the exact server-confirmed caster origin and struck target positions in order with:
 * - jagged camera-facing electrical arcs with discontinuous snap flicker,
 * - deep-violet outer contrast sheath + pale-blue halo + astral-white central core,
 * - electric-violet and mystic/hot-pink secondary branching arcs and impact starburst flashes,
 * - stronger visual scale/intensity on the initial 5 HP strike than subsequent 3 HP chains.
 */
@EventBusSubscriber(modid = anankor.MODID, value = Dist.CLIENT)
public class ChainLightningEffectRenderer extends EntityRenderer<ChainLightningEffectEntity, ChainLightningEffectRenderer.ChainLightningRenderState> {
    private static final Identifier LIGHTNING_TEXTURE =
            Identifier.fromNamespaceAndPath(anankor.MODID, "textures/entity/chain_lightning_effect.png");

    private static final RenderType SHEATH_RENDER_TYPE = RenderTypes.entityTranslucent(LIGHTNING_TEXTURE, false);
    private static final RenderType BOLT_RENDER_TYPE = RenderTypes.lightning();

    private static final int FULL_BRIGHT = 15728880;

    // Exact Electricity Nature RGB channels
    private static final float WHITE_R = 0xF7 / 255.0F;
    private static final float WHITE_G = 0xFB / 255.0F;
    private static final float WHITE_B = 0xFF / 255.0F;

    private static final float PALE_BLUE_R = 0xA9 / 255.0F;
    private static final float PALE_BLUE_G = 0xDD / 255.0F;
    private static final float PALE_BLUE_B = 0xF7 / 255.0F;

    private static final float ELECTRIC_VIOLET_R = 0x8B / 255.0F;
    private static final float ELECTRIC_VIOLET_G = 0x5C / 255.0F;
    private static final float ELECTRIC_VIOLET_B = 0xF6 / 255.0F;

    private static final float MYSTIC_PINK_R = 0xE8 / 255.0F;
    private static final float MYSTIC_PINK_G = 0x79 / 255.0F;
    private static final float MYSTIC_PINK_B = 0xF9 / 255.0F;

    private static final float HOT_PINK_R = 0xFF / 255.0F;
    private static final float HOT_PINK_G = 0x75 / 255.0F;
    private static final float HOT_PINK_B = 0xB8 / 255.0F;

    public ChainLightningEffectRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ChainLightningEffectEntity.setParticleScaleSupplier(() -> switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.2;
        });
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbilityEntities.CHAIN_LIGHTNING_EFFECT.get(), ChainLightningEffectRenderer::new);
    }

    @Override
    protected int getBlockLightLevel(ChainLightningEffectEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected AABB getBoundingBoxForCulling(ChainLightningEffectEntity entity) {
        List<Vec3> points = entity.getChainPoints();
        if (points.isEmpty()) {
            return entity.getBoundingBox().inflate(18.0);
        }
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (Vec3 p : points) {
            minX = Math.min(minX, p.x);
            minY = Math.min(minY, p.y);
            minZ = Math.min(minZ, p.z);
            maxX = Math.max(maxX, p.x);
            maxY = Math.max(maxY, p.y);
            maxZ = Math.max(maxZ, p.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(2.5);
    }

    @Override
    public ChainLightningRenderState createRenderState() {
        return new ChainLightningRenderState();
    }

    @Override
    public void extractRenderState(ChainLightningEffectEntity entity, ChainLightningRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.boltSeed = entity.getBoltSeed();
        state.localPoints.clear();
        List<Vec3> worldPoints = entity.getChainPoints();
        if (!worldPoints.isEmpty()) {
            Vec3 origin = worldPoints.get(0);
            state.worldOrigin = origin;
            for (Vec3 p : worldPoints) {
                state.localPoints.add(p.subtract(origin));
            }
        } else {
            state.worldOrigin = entity.position();
        }
    }

    @Override
    public void submit(
            ChainLightningRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        if (state.localPoints.size() < 2) {
            return;
        }

        float elapsedSeconds = state.ageInTicks / 20.0F;
        float progress = Mth.clamp(elapsedSeconds / ChainLightningEffectEntity.VISUAL_DURATION_SECONDS, 0.0F, 1.0F);
        if (progress >= 1.0F) {
            return;
        }

        // Quantized time step snaps bolts rapidly instead of sliding smoothly
        long snapStep = (long) Math.floor(state.ageInTicks * 1.45F);
        float flicker = computeFlicker(state.boltSeed, snapStep, progress);
        if (flicker <= 0.03F) {
            return;
        }

        Vec3 cameraLocal = (camera.pos != null)
                ? camera.pos.subtract(state.worldOrigin)
                : new Vec3(0.0, 0.0, -4.0);

        List<PreparedSegment> segments = new ArrayList<>(state.localPoints.size() - 1);
        for (int i = 0; i < state.localPoints.size() - 1; i++) {
            float hopDelay = i * 0.07F;
            if (progress < hopDelay) {
                continue;
            }
            float segProgress = Mth.clamp((progress - hopDelay) / (1.0F - hopDelay), 0.0F, 1.0F);
            boolean isInitial = (i == 0);
            float intensityScale = isInitial ? 1.0F : (i == 1 ? 0.72F : 0.58F);
            long segSeed = mixSeed(state.boltSeed, i * 1315423911L + snapStep * 2654435761L);
            Random rng = new Random(segSeed);

            Vec3 a = state.localPoints.get(i);
            Vec3 b = state.localPoints.get(i + 1);
            List<Vec3> mainPath = buildJaggedPath(a, b, rng, isInitial ? 0.34 : 0.24, isInitial ? 2.1F : 2.3F, 6, 22);
            List<BranchArc> branches = buildBranches(mainPath, rng, isInitial ? 4 : 2, isInitial);

            segments.add(new PreparedSegment(a, b, mainPath, branches, intensityScale, segProgress, isInitial, rng));
        }

        if (segments.isEmpty()) {
            return;
        }

        // Pass 1: Dark-violet contrast sheath + 8-point electrical impact flares
        collector.submitCustomGeometry(poseStack, SHEATH_RENDER_TYPE,
                (pose, buffer) -> renderSheathsAndImpactFlares(pose, buffer, segments, cameraLocal, flicker));

        // Pass 2: Additive electric bolts (pale-blue halo, white core, violet/pink forks, impact sparks)
        collector.order(1).submitCustomGeometry(poseStack, BOLT_RENDER_TYPE,
                (pose, buffer) -> renderAdditiveLightning(pose, buffer, segments, cameraLocal, flicker));

        super.submit(state, poseStack, collector, camera);
    }

    private static void renderSheathsAndImpactFlares(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            List<PreparedSegment> segments,
            Vec3 cameraLocal,
            float flicker
    ) {
        for (PreparedSegment seg : segments) {
            float segFade = computeSegmentFade(seg.progress) * flicker;
            if (segFade <= 0.03F) {
                continue;
            }

            float sheathWidth = (seg.isInitial ? 0.22F : 0.145F) * seg.intensityScale * Mth.lerp(seg.progress, 1.05F, 0.55F);
            int sheathAlpha = Mth.clamp(Math.round(175.0F * segFade), 0, 255);
            int sheathColor = ARGB.color(sheathAlpha, 255, 255, 255);

            emitTexturedRibbonStrip(pose, buffer, seg.mainPath, cameraLocal, sheathWidth, sheathColor);

            // Brief sharp 8-point impact burst flare at the struck target
            float flareLife = 1.0F - Mth.clamp(seg.progress / 0.65F, 0.0F, 1.0F);
            if (flareLife > 0.02F) {
                float flareRadius = (seg.isInitial ? 1.05F : 0.68F) * (0.65F + 0.55F * (1.0F - flareLife));
                int flareAlpha = Mth.clamp(Math.round(235.0F * flareLife * flicker), 0, 255);
                int flareColor = ARGB.color(flareAlpha, 255, 255, 255);
                emitCameraBillboardQuad(pose, buffer, seg.end, cameraLocal, flareRadius, flareColor,
                        0.0F, 0.50F, 1.0F, 1.0F);
            }
        }
    }

    private static void renderAdditiveLightning(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            List<PreparedSegment> segments,
            Vec3 cameraLocal,
            float flicker
    ) {
        for (PreparedSegment seg : segments) {
            float segFade = computeSegmentFade(seg.progress) * flicker;
            if (segFade <= 0.03F) {
                continue;
            }

            float taperWidth = seg.intensityScale * Mth.lerp(seg.progress, 1.08F, 0.42F);

            // 1. Pale-blue outer electrical aura
            float outerHalfW = (seg.isInitial ? 0.115F : 0.095F) * taperWidth;
            emitColoredRibbon(pose, buffer, seg.mainPath, cameraLocal, outerHalfW,
                    PALE_BLUE_R, PALE_BLUE_G, PALE_BLUE_B, 0.72F * segFade, false);

            // 2. Electric-violet edge crackle
            float violetHalfW = (seg.isInitial ? 0.072F : 0.058F) * taperWidth;
            emitColoredRibbon(pose, buffer, seg.mainPath, cameraLocal, violetHalfW,
                    ELECTRIC_VIOLET_R, ELECTRIC_VIOLET_G, ELECTRIC_VIOLET_B, 0.58F * segFade, true);

            // 3. Brilliant astral-white central electrical core
            float coreHalfW = (seg.isInitial ? 0.038F : 0.030F) * taperWidth;
            emitColoredRibbon(pose, buffer, seg.mainPath, cameraLocal, coreHalfW,
                    WHITE_R, WHITE_G, WHITE_B, 0.96F * segFade, false);

            // 4. Secondary violet & mystic/hot pink branching arcs
            for (BranchArc branch : seg.branches) {
                float branchAlpha = 0.78F * segFade * branch.intensity;
                emitColoredRibbon(pose, buffer, branch.points, cameraLocal, 0.036F * taperWidth * branch.intensity,
                        ELECTRIC_VIOLET_R, ELECTRIC_VIOLET_G, ELECTRIC_VIOLET_B, branchAlpha * 0.75F, false);
                emitColoredRibbon(pose, buffer, branch.points, cameraLocal, 0.018F * taperWidth * branch.intensity,
                        branch.hotPink ? HOT_PINK_R : MYSTIC_PINK_R,
                        branch.hotPink ? HOT_PINK_G : MYSTIC_PINK_G,
                        branch.hotPink ? HOT_PINK_B : MYSTIC_PINK_B,
                        branchAlpha, false);
            }

            // 5. Sharp jagged electrical impact discharge needles & flash diamond on target
            float impactFlash = 1.0F - Mth.clamp(seg.progress / 0.55F, 0.0F, 1.0F);
            if (impactFlash > 0.02F) {
                emitImpactDischargeSpikes(pose, buffer, seg.end, cameraLocal, seg.isInitial, impactFlash * flicker, seg.rng);
            }
        }
    }

    private static void emitImpactDischargeSpikes(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            Vec3 center,
            Vec3 cameraLocal,
            boolean isInitial,
            float alpha,
            Random rng
    ) {
        int rayCount = isInitial ? 8 : 5;
        float maxRadius = isInitial ? 1.15F : 0.72F;

        for (int r = 0; r < rayCount; r++) {
            double theta = rng.nextDouble() * Math.PI * 2.0;
            double phi = (rng.nextDouble() - 0.5) * Math.PI * 0.85;
            double cosPhi = Math.cos(phi);
            Vec3 dir = new Vec3(Math.cos(theta) * cosPhi, Math.sin(phi), Math.sin(theta) * cosPhi);
            double len = maxRadius * (0.55 + 0.45 * rng.nextDouble());
            Vec3 tip = center.add(dir.scale(len));

            List<Vec3> spikePath = buildJaggedPath(center, tip, rng, 0.14, 3.0F, 3, 4);
            boolean pink = (r % 3 == 0);
            float cr = pink ? (r % 2 == 0 ? HOT_PINK_R : MYSTIC_PINK_R) : PALE_BLUE_R;
            float cg = pink ? (r % 2 == 0 ? HOT_PINK_G : MYSTIC_PINK_G) : PALE_BLUE_G;
            float cb = pink ? (r % 2 == 0 ? HOT_PINK_B : MYSTIC_PINK_B) : PALE_BLUE_B;

            emitColoredRibbon(pose, buffer, spikePath, cameraLocal, isInitial ? 0.030F : 0.022F, cr, cg, cb, 0.85F * alpha, false);
            emitColoredRibbon(pose, buffer, spikePath, cameraLocal, isInitial ? 0.013F : 0.010F, WHITE_R, WHITE_G, WHITE_B, 0.92F * alpha, false);
        }
    }

    private static List<Vec3> buildJaggedPath(
            Vec3 start,
            Vec3 end,
            Random rng,
            double maxOffset,
            float segmentsPerBlock,
            int minSegs,
            int maxSegs
    ) {
        Vec3 delta = end.subtract(start);
        double length = delta.length();
        int steps = Mth.clamp((int) Math.ceil(length * segmentsPerBlock), minSegs, maxSegs);

        List<Vec3> points = new ArrayList<>(steps + 1);
        points.add(start);

        if (length < 1.0E-4) {
            points.add(end);
            return points;
        }

        Vec3 dir = delta.scale(1.0 / length);
        Vec3 refUp = Math.abs(dir.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 basisU = dir.cross(refUp).normalize();
        Vec3 basisV = dir.cross(basisU).normalize();

        double scaledAmp = maxOffset * Math.min(1.25, 0.45 + length * 0.14);
        int zigzag = rng.nextBoolean() ? 1 : -1;

        for (int i = 1; i < steps; i++) {
            double f = i / (double) steps;
            double envelope = Math.pow(Math.sin(Math.PI * f), 0.60);
            Vec3 base = start.lerp(end, f);

            // Sharp alternating kink + random orthogonal displacement
            double magU = zigzag * (0.35 + 0.65 * rng.nextDouble()) * scaledAmp * envelope;
            double magV = (rng.nextDouble() * 2.0 - 1.0) * scaledAmp * 0.85 * envelope;
            double magLong = (rng.nextDouble() - 0.5) * Math.min(0.18, length / steps * 0.35);

            Vec3 displaced = base
                    .add(basisU.scale(magU))
                    .add(basisV.scale(magV))
                    .add(dir.scale(magLong));
            points.add(displaced);
            zigzag = -zigzag;
        }

        points.add(end);
        return points;
    }

    private static List<BranchArc> buildBranches(List<Vec3> mainPath, Random rng, int count, boolean isInitial) {
        List<BranchArc> branches = new ArrayList<>(count);
        if (mainPath.size() < 4) {
            return branches;
        }

        for (int b = 0; b < count; b++) {
            int idx = 1 + rng.nextInt(mainPath.size() - 2);
            Vec3 root = mainPath.get(idx);
            Vec3 prev = mainPath.get(Math.max(0, idx - 1));
            Vec3 next = mainPath.get(Math.min(mainPath.size() - 1, idx + 1));
            Vec3 tangent = next.subtract(prev);
            double tanLen = tangent.length();
            Vec3 dir = tanLen > 1.0E-4 ? tangent.scale(1.0 / tanLen) : new Vec3(0.0, 1.0, 0.0);

            Vec3 refUp = Math.abs(dir.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
            Vec3 right = dir.cross(refUp).normalize();
            Vec3 up = dir.cross(right).normalize();

            double angle = rng.nextDouble() * Math.PI * 2.0;
            Vec3 radial = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 forkDir = dir.scale(0.55 + rng.nextDouble() * 0.35).add(radial.scale(0.85 + rng.nextDouble() * 0.45)).normalize();
            double forkLen = (isInitial ? 0.75 : 0.52) + rng.nextDouble() * (isInitial ? 0.95 : 0.55);

            Vec3 tip = root.add(forkDir.scale(forkLen));
            List<Vec3> pts = buildJaggedPath(root, tip, rng, 0.16, 3.2F, 3, 5);
            branches.add(new BranchArc(pts, isInitial ? 0.85F : 0.68F, (b % 2 == 1)));
        }
        return branches;
    }

    private static void emitColoredRibbon(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            List<Vec3> path,
            Vec3 cameraLocal,
            float baseHalfWidth,
            float r,
            float g,
            float b,
            float alpha,
            boolean addCrossPlane
    ) {
        if (path.size() < 2 || alpha <= 0.01F || baseHalfWidth <= 0.0005F) {
            return;
        }

        int n = path.size();
        for (int i = 0; i < n - 1; i++) {
            Vec3 p0 = path.get(i);
            Vec3 p1 = path.get(i + 1);
            Vec3 segDir = p1.subtract(p0);
            if (segDir.lengthSqr() < 1.0E-8) {
                continue;
            }
            segDir = segDir.normalize();
            Vec3 mid = p0.lerp(p1, 0.5);
            Vec3 toCam = cameraLocal.subtract(mid);
            Vec3 side = computeSafeBillboardSide(segDir, toCam);

            float t0 = i / (float) (n - 1);
            float t1 = (i + 1) / (float) (n - 1);
            float w0 = baseHalfWidth * (1.0F - 0.32F * t0);
            float w1 = baseHalfWidth * (1.0F - 0.32F * t1);

            emitPosColorQuad(pose, buffer,
                    p0.subtract(side.scale(w0)),
                    p0.add(side.scale(w0)),
                    p1.add(side.scale(w1)),
                    p1.subtract(side.scale(w1)),
                    r, g, b, alpha);

            if (addCrossPlane) {
                Vec3 ortho = segDir.cross(side).normalize();
                float ow0 = w0 * 0.72F;
                float ow1 = w1 * 0.72F;
                emitPosColorQuad(pose, buffer,
                        p0.subtract(ortho.scale(ow0)),
                        p0.add(ortho.scale(ow0)),
                        p1.add(ortho.scale(ow1)),
                        p1.subtract(ortho.scale(ow1)),
                        r, g, b, alpha * 0.75F);
            }
        }
    }

    private static void emitTexturedRibbonStrip(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            List<Vec3> path,
            Vec3 cameraLocal,
            float baseHalfWidth,
            int argbColor
    ) {
        int n = path.size();
        for (int i = 0; i < n - 1; i++) {
            Vec3 p0 = path.get(i);
            Vec3 p1 = path.get(i + 1);
            Vec3 segDir = p1.subtract(p0);
            if (segDir.lengthSqr() < 1.0E-8) {
                continue;
            }
            segDir = segDir.normalize();
            Vec3 mid = p0.lerp(p1, 0.5);
            Vec3 toCam = cameraLocal.subtract(mid);
            Vec3 side = computeSafeBillboardSide(segDir, toCam);
            Vec3 normal = toCam.lengthSqr() > 1.0E-6 ? toCam.normalize() : new Vec3(0.0, 1.0, 0.0);

            float f0 = i / (float) (n - 1);
            float f1 = (i + 1) / (float) (n - 1);
            float w0 = baseHalfWidth * (1.0F - 0.28F * f0);
            float w1 = baseHalfWidth * (1.0F - 0.28F * f1);

            Vec3 v0 = p0.subtract(side.scale(w0));
            Vec3 v1 = p0.add(side.scale(w0));
            Vec3 v2 = p1.add(side.scale(w1));
            Vec3 v3 = p1.subtract(side.scale(w1));

            float u0 = f0 * 3.0F;
            float u1 = f1 * 3.0F;

            buffer.addVertex(pose, (float) v0.x, (float) v0.y, (float) v0.z).setColor(argbColor).setUv(u0, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
            buffer.addVertex(pose, (float) v1.x, (float) v1.y, (float) v1.z).setColor(argbColor).setUv(u0, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
            buffer.addVertex(pose, (float) v2.x, (float) v2.y, (float) v2.z).setColor(argbColor).setUv(u1, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
            buffer.addVertex(pose, (float) v3.x, (float) v3.y, (float) v3.z).setColor(argbColor).setUv(u1, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        }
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

    private static float computeFlicker(long seed, long snapStep, float progress) {
        long hash = mixSeed(seed, snapStep * 6364136223846793005L + 1442695040888963407L);
        float noise = ((hash >>> 16) & 0xFF) / 255.0F;
        if (progress > 0.72F && noise < 0.24F) {
            return 0.18F;
        }
        return 0.72F + 0.28F * noise;
    }

    private static float computeSegmentFade(float segProgress) {
        if (segProgress < 0.35F) {
            return 1.0F;
        }
        float tail = (segProgress - 0.35F) / 0.65F;
        return 1.0F - tail * tail;
    }

    private static long mixSeed(long a, long b) {
        long z = a ^ b;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private record BranchArc(List<Vec3> points, float intensity, boolean hotPink) {
    }

    private record PreparedSegment(
            Vec3 start,
            Vec3 end,
            List<Vec3> mainPath,
            List<BranchArc> branches,
            float intensityScale,
            float progress,
            boolean isInitial,
            Random rng
    ) {
    }

    public static final class ChainLightningRenderState extends EntityRenderState {
        public long boltSeed;
        public Vec3 worldOrigin = Vec3.ZERO;
        public final List<Vec3> localPoints = new ArrayList<>(4);
    }
}
