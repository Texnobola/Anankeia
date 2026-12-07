package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxUsageContext;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Authoritative server-side implementation of the Electricity Nature Chain Lightning ability.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class ChainLightningAbility {
    public static final Identifier FLUX_SOURCE_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "chain_lightning");
    public static final float FLUX_COST = 18.0F;
    public static final FluxUsageContext FLUX_USAGE_CONTEXT =
            FluxUsageContext.abilityActivation(FLUX_SOURCE_ID, FLUX_COST);
    public static final int COOLDOWN_TICKS = 100;
    public static final float INITIAL_DAMAGE = 5.0F;
    public static final float CHAIN_DAMAGE = 3.0F;
    public static final int MAX_TARGETS = 3;
    public static final double MAX_INITIAL_RANGE = 12.0;
    public static final double MAX_CHAIN_RANGE = 4.0;
    public static final int SLOW_DURATION_TICKS = 10;
    public static final int SLOW_AMPLIFIER = 0;

    // ~25.8 degree half-angle forward targeting cone
    private static final double INITIAL_CONE_MIN_DOT = 0.90;

    private static final Map<UUID, Integer> COOLDOWN_UNTIL_TICK = new HashMap<>();

    private ChainLightningAbility() {
    }

    /**
     * Validates player state, ELECTRICITY Nature, cooldown, Flux, and an initial valid target
     * on the server before consuming Flux, starting cooldown, applying damage/chaining,
     * and spawning the synchronized electrical arc visual entity.
     */
    public static void tryActivate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.ELECTRICITY) {
            return;
        }

        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        if (currentTick < cooldownUntil) {
            return;
        }

        if (!FluxApi.canAfford(player, FLUX_USAGE_CONTEXT)) {
            return;
        }

        Vec3 eyePos = player.getEyePosition();
        Vec3 forward = getNormalizedLook(player);
        DamageSource damageSource = serverLevel.damageSources().playerAttack(player);

        List<InitialCandidate> initialCandidates = findInitialCandidates(serverLevel, player, eyePos, forward, damageSource);
        if (initialCandidates.isEmpty()) {
            return;
        }

        if (!FluxApi.consumeFlux(player, FLUX_USAGE_CONTEXT).succeeded()) {
            return;
        }

        COOLDOWN_UNTIL_TICK.put(player.getUUID(), currentTick + COOLDOWN_TICKS);

        player.swing(InteractionHand.MAIN_HAND, true);

        Vec3 casterOrigin = computeCasterOrigin(eyePos, forward);
        List<Vec3> boltPoints = new ArrayList<>(MAX_TARGETS + 1);
        boltPoints.add(casterOrigin);

        Set<UUID> hitOrAttemptedUuids = new HashSet<>();
        hitOrAttemptedUuids.add(player.getUUID());

        LivingEntity currentSource = null;
        Vec3 currentAnchor = null;

        for (InitialCandidate candidate : initialCandidates) {
            LivingEntity entity = candidate.entity();
            hitOrAttemptedUuids.add(entity.getUUID());
            if (applyShock(serverLevel, player, entity, damageSource, INITIAL_DAMAGE)) {
                currentSource = entity;
                currentAnchor = getBoltAnchor(entity);
                boltPoints.add(currentAnchor);
                break;
            }
        }

        // Fallback visual spark arc toward best visible target if damage was blocked post-validation
        if (currentSource == null) {
            boltPoints.add(getBoltAnchor(initialCandidates.get(0).entity()));
            ChainLightningEffectEntity.spawn(serverLevel, boltPoints, serverLevel.getRandom().nextLong());
            return;
        }

        int struckTargets = 1;
        while (struckTargets < MAX_TARGETS) {
            List<LivingEntity> chainCandidates = findChainCandidates(
                    serverLevel,
                    player,
                    currentSource,
                    currentAnchor,
                    hitOrAttemptedUuids,
                    damageSource
            );

            LivingEntity nextTarget = null;
            for (LivingEntity candidate : chainCandidates) {
                hitOrAttemptedUuids.add(candidate.getUUID());
                if (applyShock(serverLevel, player, candidate, damageSource, CHAIN_DAMAGE)) {
                    nextTarget = candidate;
                    break;
                }
            }

            if (nextTarget == null) {
                break;
            }

            currentSource = nextTarget;
            currentAnchor = getBoltAnchor(nextTarget);
            boltPoints.add(currentAnchor);
            struckTargets++;
        }

        ChainLightningEffectEntity.spawn(serverLevel, boltPoints, serverLevel.getRandom().nextLong());
    }

    private static List<InitialCandidate> findInitialCandidates(
            ServerLevel level,
            ServerPlayer caster,
            Vec3 eyePos,
            Vec3 forward,
            DamageSource damageSource
    ) {
        AABB searchArea = caster.getBoundingBox().inflate(MAX_INITIAL_RANGE + 1.5);
        List<LivingEntity> nearby = level.getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                target -> isValidLivingTarget(level, caster, target, damageSource)
        );

        List<InitialCandidate> valid = new ArrayList<>();
        for (LivingEntity target : nearby) {
            AABB box = target.getBoundingBox();
            Vec3 closestPoint = clampToBox(eyePos, box);
            double minDistSqr = eyePos.distanceToSqr(closestPoint);
            if (minDistSqr > MAX_INITIAL_RANGE * MAX_INITIAL_RANGE) {
                continue;
            }

            Vec3 center = box.getCenter();
            Vec3 targetEye = target.getEyePosition();
            Vec3 anchor = getBoltAnchor(target);

            double dotClosest = computeAimDot(eyePos, forward, closestPoint);
            double dotCenter = computeAimDot(eyePos, forward, center);
            double dotEye = computeAimDot(eyePos, forward, targetEye);
            double bestDot = Math.max(dotClosest, Math.max(dotCenter, dotEye));

            if (bestDot < INITIAL_CONE_MIN_DOT) {
                continue;
            }

            if (!hasClearLineOfSight(level, caster, eyePos, anchor, box)) {
                continue;
            }

            double distance = Math.sqrt(minDistSqr);
            double score = bestDot - (distance / MAX_INITIAL_RANGE) * 0.08;
            valid.add(new InitialCandidate(target, score));
        }

        valid.sort(Comparator.comparingDouble(InitialCandidate::score).reversed());
        return valid;
    }

    private static List<LivingEntity> findChainCandidates(
            ServerLevel level,
            ServerPlayer caster,
            LivingEntity previousTarget,
            Vec3 prevAnchor,
            Set<UUID> excludedUuids,
            DamageSource damageSource
    ) {
        AABB searchArea = previousTarget.getBoundingBox().inflate(MAX_CHAIN_RANGE + 1.5);
        List<LivingEntity> nearby = level.getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                target -> !excludedUuids.contains(target.getUUID())
                        && isValidLivingTarget(level, caster, target, damageSource)
        );

        List<ChainCandidate> valid = new ArrayList<>();
        double maxDistSqr = MAX_CHAIN_RANGE * MAX_CHAIN_RANGE;

        for (LivingEntity candidate : nearby) {
            AABB box = candidate.getBoundingBox();
            Vec3 closest = clampToBox(prevAnchor, box);
            if (prevAnchor.distanceToSqr(closest) > maxDistSqr) {
                continue;
            }

            Vec3 candidateAnchor = getBoltAnchor(candidate);
            if (!hasClearLineOfSight(level, previousTarget, prevAnchor, candidateAnchor, box)) {
                continue;
            }

            valid.add(new ChainCandidate(candidate, prevAnchor.distanceToSqr(candidateAnchor)));
        }

        valid.sort(Comparator.comparingDouble(ChainCandidate::distSqr));
        List<LivingEntity> ordered = new ArrayList<>(valid.size());
        for (ChainCandidate entry : valid) {
            ordered.add(entry.entity());
        }
        return ordered;
    }

    private static boolean isValidLivingTarget(
            ServerLevel level,
            ServerPlayer caster,
            LivingEntity target,
            DamageSource damageSource
    ) {
        return target != caster
                && target.isAlive()
                && !target.isSpectator()
                && target.isAttackable()
                && !target.isInvulnerableTo(level, damageSource);
    }

    private static boolean applyShock(
            ServerLevel level,
            ServerPlayer caster,
            LivingEntity target,
            DamageSource damageSource,
            float damage
    ) {
        if (target.hurtServer(level, damageSource, damage)) {
            target.addEffect(
                    new MobEffectInstance(MobEffects.SLOWNESS, SLOW_DURATION_TICKS, SLOW_AMPLIFIER),
                    caster
            );
            return true;
        }
        return false;
    }

    private static boolean hasClearLineOfSight(
            ServerLevel level,
            LivingEntity viewer,
            Vec3 from,
            Vec3 primaryTo,
            AABB targetBox
    ) {
        if (isSegmentClear(level, viewer, from, primaryTo)) {
            return true;
        }
        Vec3 upperPoint = new Vec3(
                (targetBox.minX + targetBox.maxX) * 0.5,
                Mth.lerp(0.82, targetBox.minY, targetBox.maxY),
                (targetBox.minZ + targetBox.maxZ) * 0.5
        );
        return isSegmentClear(level, viewer, from, upperPoint);
    }

    private static boolean isSegmentClear(ServerLevel level, LivingEntity contextEntity, Vec3 from, Vec3 to) {
        BlockHitResult hit = level.clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, contextEntity
        ));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static double computeAimDot(Vec3 eyePos, Vec3 forward, Vec3 point) {
        Vec3 delta = point.subtract(eyePos);
        double lenSqr = delta.lengthSqr();
        if (lenSqr < 1.0E-6) {
            return 1.0;
        }
        return forward.dot(delta.scale(1.0 / Math.sqrt(lenSqr)));
    }

    private static Vec3 clampToBox(Vec3 point, AABB box) {
        return new Vec3(
                Mth.clamp(point.x, box.minX, box.maxX),
                Mth.clamp(point.y, box.minY, box.maxY),
                Mth.clamp(point.z, box.minZ, box.maxZ)
        );
    }

    private static Vec3 getBoltAnchor(LivingEntity target) {
        AABB box = target.getBoundingBox();
        return new Vec3(
                (box.minX + box.maxX) * 0.5,
                Mth.lerp(0.58, box.minY, box.maxY),
                (box.minZ + box.maxZ) * 0.5
        );
    }

    private static Vec3 getNormalizedLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6) {
            return Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        }
        return look.normalize();
    }

    private static Vec3 computeCasterOrigin(Vec3 eyePos, Vec3 forward) {
        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();
        return eyePos.add(right.scale(0.28)).add(up.scale(-0.22)).add(forward.scale(0.42));
    }

    public static int getRemainingCooldownTicks(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        return Math.max(0, cooldownUntil - currentTick);
    }

    public static void clearCooldown(ServerPlayer player) {
        COOLDOWN_UNTIL_TICK.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        COOLDOWN_UNTIL_TICK.clear();
    }

    private record InitialCandidate(LivingEntity entity, double score) {
    }

    private record ChainCandidate(LivingEntity entity, double distSqr) {
    }
}
