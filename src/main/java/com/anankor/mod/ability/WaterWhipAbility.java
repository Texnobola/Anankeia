package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.neoforged.neoforge.network.PacketDistributor;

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
    public static final float FLUX_COST = 12.0F;
    public static final int COOLDOWN_TICKS = 30;
    public static final double RANGE = 4.5;
    public static final float DAMAGE = 4.0F;
    public static final double KNOCKBACK_STRENGTH = 0.55;
    public static final int SLOW_DURATION_TICKS = 30;
    public static final int SLOW_AMPLIFIER = 1;
    private static final double FORWARD_ARC_MIN_DOT = 0.42;
    private static final DustParticleOptions IMPACT_WATER_DUST = new DustParticleOptions(0x5CE6FF, 1.15F);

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

        if (!FluxApi.hasFlux(player, FLUX_COST) || !FluxApi.consumeFlux(player, FLUX_COST)) {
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

        player.swing(InteractionHand.MAIN_HAND, true);

        playCastAudioAndVisuals(player, serverLevel, origin);
        sweepTargets(player, serverLevel, origin, forward);
    }

    private static void playCastAudioAndVisuals(ServerPlayer player, ServerLevel serverLevel, Vec3 origin) {
        float pitchJitter = (serverLevel.getRandom().nextFloat() - 0.5F) * 0.12F;
        serverLevel.playSound(
                null,
                origin.x,
                origin.y,
                origin.z,
                SoundEvents.TRIDENT_RIPTIDE_1.value(),
                SoundSource.PLAYERS,
                0.8F,
                1.35F + pitchJitter
        );
        serverLevel.playSound(
                null,
                origin.x,
                origin.y,
                origin.z,
                SoundEvents.PLAYER_SPLASH,
                SoundSource.PLAYERS,
                0.55F,
                1.25F + pitchJitter
        );

        Vec3 whipOrigin = origin.add(0.0, -0.22, 0.0);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,
                new WaterWhipVisualPayload(whipOrigin.x, whipOrigin.y, whipOrigin.z, player.getYRot(), player.getXRot())
        );
    }

    private static void sweepTargets(ServerPlayer player, ServerLevel serverLevel, Vec3 origin, Vec3 forward) {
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

            AABB hitBox = target.getBoundingBox().inflate(0.2);
            Vec3 closestPoint = new Vec3(
                    Mth.clamp(origin.x, hitBox.minX, hitBox.maxX),
                    Mth.clamp(origin.y, hitBox.minY, hitBox.maxY),
                    Mth.clamp(origin.z, hitBox.minZ, hitBox.maxZ)
            );
            if (origin.distanceToSqr(closestPoint) > RANGE * RANGE) {
                continue;
            }

            Vec3 toTarget = closestPoint.subtract(origin);
            if (toTarget.lengthSqr() < 1.0E-5) {
                toTarget = target.getBoundingBox().getCenter().subtract(origin);
            }
            if (toTarget.lengthSqr() < 1.0E-5) {
                continue;
            }

            double forwardAlignment = forward.dot(toTarget.normalize());
            if (forwardAlignment < FORWARD_ARC_MIN_DOT) {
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
                spawnImpactEffects(serverLevel, target.getBoundingBox().getCenter());
            }
        }
    }

    private static void spawnImpactEffects(ServerLevel serverLevel, Vec3 hitPos) {
        serverLevel.sendParticles(ParticleTypes.SPLASH, hitPos.x, hitPos.y, hitPos.z, 14, 0.25, 0.25, 0.25, 0.14);
        serverLevel.sendParticles(ParticleTypes.BUBBLE_POP, hitPos.x, hitPos.y, hitPos.z, 6, 0.2, 0.2, 0.2, 0.05);
        serverLevel.sendParticles(IMPACT_WATER_DUST, hitPos.x, hitPos.y, hitPos.z, 8, 0.22, 0.22, 0.22, 0.02);
        serverLevel.playSound(
                null,
                hitPos.x,
                hitPos.y,
                hitPos.z,
                SoundEvents.FISHING_BOBBER_SPLASH,
                SoundSource.PLAYERS,
                0.85F,
                1.1F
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
