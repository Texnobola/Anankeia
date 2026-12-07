package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxUsageContext;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Authoritative server-side implementation of the Water Nature Water Whip ability.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class WaterWhipAbility {
    public static final Identifier FLUX_SOURCE_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "water_whip");
    public static final float FLUX_COST = 12.0F;
    public static final FluxUsageContext FLUX_USAGE_CONTEXT =
            FluxUsageContext.abilityActivation(FLUX_SOURCE_ID, FLUX_COST);
    public static final int COOLDOWN_TICKS = 30;
    public static final double RANGE = 4.5;
    public static final float DAMAGE = 4.0F;
    public static final double KNOCKBACK_STRENGTH = 0.55;
    public static final int SLOW_DURATION_TICKS = 30;
    public static final int SLOW_AMPLIFIER = 0;

    // Matches the ~+/-50 deg swept water ribbon arc plus ribbon edge width
    private static final double FORWARD_ARC_MIN_DOT = 0.56;
    private static final double MIN_SWEEP_REACH = 0.25;
    private static final double VERTICAL_BAND_BASE = 1.05;
    private static final double VERTICAL_BAND_PER_BLOCK = 0.24;

    private static final DustParticleOptions IMPACT_WATER_DUST = new DustParticleOptions(0x6AF2FF, 1.2F);
    private static final DustParticleOptions IMPACT_FOAM_DUST = new DustParticleOptions(0xEAFCFF, 1.0F);

    private static final Map<UUID, Integer> COOLDOWN_UNTIL_TICK = new HashMap<>();

    private WaterWhipAbility() {
    }

    /**
     * Validates player state, WATER Nature, cooldown, and Flux on the server before consuming Flux
     * and executing a forward sweeping water lash.
     */
    public static void tryActivate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.WATER) {
            return;
        }

        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(player.getUUID(), Integer.MIN_VALUE);
        if (currentTick < cooldownUntil) {
            return;
        }

        if (!FluxApi.canAfford(player, FLUX_USAGE_CONTEXT)
                || !FluxApi.consumeFlux(player, FLUX_USAGE_CONTEXT).succeeded()) {
            return;
        }

        COOLDOWN_UNTIL_TICK.put(player.getUUID(), currentTick + COOLDOWN_TICKS);

        Vec3 origin = player.getEyePosition();
        Vec3 forward = player.getLookAngle();
        if (forward.lengthSqr() < 1.0E-6) {
            forward = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        } else {
            forward = forward.normalize();
        }

        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 sweepNormal = right.cross(forward).normalize();

        player.swing(InteractionHand.MAIN_HAND, true);

        WaterWhipEffectEntity.spawnForCaster(serverLevel, player);
        sweepTargets(player, serverLevel, origin, forward, sweepNormal);
    }

    private static void sweepTargets(
            ServerPlayer player,
            ServerLevel serverLevel,
            Vec3 origin,
            Vec3 forward,
            Vec3 sweepNormal
    ) {
        AABB searchArea = player.getBoundingBox().inflate(RANGE + 1.0);
        List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                target -> target != player && target.isAlive() && !target.isSpectator() && target.isAttackable()
        );

        Set<UUID> hitTargets = new HashSet<>();
        DamageSource damageSource = serverLevel.damageSources().playerAttack(player);

        for (LivingEntity target : candidates) {
            if (!hitTargets.add(target.getUUID())) {
                continue;
            }

            AABB targetBox = target.getBoundingBox();
            Vec3 closestPoint = new Vec3(
                    Mth.clamp(origin.x, targetBox.minX, targetBox.maxX),
                    Mth.clamp(origin.y, targetBox.minY, targetBox.maxY),
                    Mth.clamp(origin.z, targetBox.minZ, targetBox.maxZ)
            );

            double distanceSqr = origin.distanceToSqr(closestPoint);
            if (distanceSqr > RANGE * RANGE) {
                continue;
            }

            Vec3 toPoint = closestPoint.subtract(origin);
            double distance = toPoint.length();
            if (distance < MIN_SWEEP_REACH) {
                toPoint = targetBox.getCenter().subtract(origin);
                distance = toPoint.length();
                if (distance < 1.0E-5) {
                    continue;
                }
            }

            Vec3 direction = toPoint.scale(1.0 / distance);
            if (forward.dot(direction) < FORWARD_ARC_MIN_DOT) {
                continue;
            }

            double verticalDeviation = Math.abs(toPoint.dot(sweepNormal));
            if (verticalDeviation > VERTICAL_BAND_BASE + distance * VERTICAL_BAND_PER_BLOCK) {
                continue;
            }

            BlockHitResult blockCheck = serverLevel.clip(new ClipContext(
                    origin, closestPoint, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
            ));
            if (blockCheck.getType() != HitResult.Type.MISS) {
                continue;
            }

            if (target.hurtServer(serverLevel, damageSource, DAMAGE)) {
                double kx = player.getX() - target.getX();
                double kz = player.getZ() - target.getZ();
                target.knockback(KNOCKBACK_STRENGTH, kx, kz, damageSource, DAMAGE);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_DURATION_TICKS, SLOW_AMPLIFIER), player);

                Vec3 impactPos = closestPoint.lerp(targetBox.getCenter(), 0.35);
                spawnImpactEffects(serverLevel, impactPos);
            }
        }
    }

    private static void spawnImpactEffects(ServerLevel serverLevel, Vec3 impactPos) {
        serverLevel.sendParticles(ParticleTypes.SPLASH, impactPos.x, impactPos.y, impactPos.z, 20, 0.28, 0.28, 0.28, 0.18);
        serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, impactPos.x, impactPos.y, impactPos.z, 8, 0.22, 0.22, 0.22, 0.06);
        serverLevel.sendParticles(IMPACT_WATER_DUST, impactPos.x, impactPos.y, impactPos.z, 10, 0.26, 0.24, 0.26, 0.03);
        serverLevel.sendParticles(IMPACT_FOAM_DUST, impactPos.x, impactPos.y, impactPos.z, 6, 0.20, 0.20, 0.20, 0.04);

        float pitchJitter = (serverLevel.getRandom().nextFloat() - 0.5F) * 0.14F;
        serverLevel.playSound(
                null,
                impactPos.x,
                impactPos.y,
                impactPos.z,
                SoundEvents.FISHING_BOBBER_SPLASH,
                SoundSource.PLAYERS,
                0.9F,
                1.1F + pitchJitter
        );
        serverLevel.playSound(
                null,
                impactPos.x,
                impactPos.y,
                impactPos.z,
                SoundEvents.PLAYER_SPLASH,
                SoundSource.PLAYERS,
                0.65F,
                1.25F + pitchJitter
        );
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
}
