package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxConsumptionResult;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative server-side implementation of the Light Nature Radiant Lance hold-to-charge ability.
 * Tracks charge start tick, server-tick Flux drain, automatic minimum-charge firing on Flux depletion,
 * incomplete charge cancellation/refund, linear damage scaling, single-target precision raycasting,
 * Glowing status application, and lifecycle cleanup.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class RadiantLanceAbility {
    public static final Identifier FLUX_SOURCE_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "radiant_lance");
    public static final float FLUX_PER_CHARGE_TICK = 0.5F;
    public static final FluxUsageContext FLUX_CHARGE_TICK_CONTEXT =
            FluxUsageContext.channeledTick(FLUX_SOURCE_ID, FLUX_PER_CHARGE_TICK);
    public static final int MIN_CHARGE_TICKS = 10;
    public static final int MAX_CHARGE_TICKS = 60;
    public static final float MIN_DAMAGE = 4.0F;
    public static final float MAX_DAMAGE = 14.0F;
    public static final int COOLDOWN_TICKS = 100;
    public static final double MAX_RANGE = 16.0;
    public static final int GLOWING_DURATION_TICKS = 20;

    private static final float BEAM_HIT_MARGIN = 0.10F;

    private static final Map<UUID, Integer> COOLDOWN_UNTIL_TICK = new HashMap<>();
    private static final Map<UUID, ChargeSession> ACTIVE_CHARGES = new HashMap<>();

    private RadiantLanceAbility() {
    }

    /**
     * Begins a hold-to-charge session after validating player state, LIGHT Nature,
     * absence of an existing charge session, expired cooldown, and at least 1 tick of Flux.
     */
    public static void startCharge(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        UUID uuid = player.getUUID();
        if (ACTIVE_CHARGES.containsKey(uuid)) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.LIGHT) {
            return;
        }

        int currentTick = serverLevel.getServer().getTickCount();
        int cooldownUntil = COOLDOWN_UNTIL_TICK.getOrDefault(uuid, Integer.MIN_VALUE);
        if (currentTick < cooldownUntil) {
            return;
        }

        if (!FluxApi.canAfford(player, FLUX_CHARGE_TICK_CONTEXT)) {
            return;
        }

        RadiantLanceChargeEffectEntity chargeEntity = RadiantLanceChargeEffectEntity.spawnForOwner(serverLevel, player);
        ACTIVE_CHARGES.put(uuid, new ChargeSession(currentTick, currentTick - 1, 0, 0.0F, chargeEntity.getId()));
    }

    /**
     * Releases an active charge session. Fires a scaled Radiant Lance if minimum charge (10 ticks)
     * was reached; otherwise cancels the charge and refunds Flux consumed during charging.
     */
    public static void releaseCharge(ServerPlayer player) {
        UUID uuid = player.getUUID();
        ChargeSession session = ACTIVE_CHARGES.remove(uuid);
        if (session == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        discardChargeEntity(serverLevel, session.effectEntityId);

        if (!player.isAlive() || player.isSpectator()) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.LIGHT || session.chargedTicks < MIN_CHARGE_TICKS) {
            refundFlux(player, session.refundableFlux);
            return;
        }

        int effectiveTicks = Math.min(MAX_CHARGE_TICKS, session.chargedTicks);
        fireBeam(player, serverLevel, effectiveTicks);
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        UUID uuid = player.getUUID();
        ChargeSession session = ACTIVE_CHARGES.get(uuid);
        if (session == null) {
            return;
        }

        if (!player.isAlive() || player.isSpectator()) {
            cancelSession(player, serverLevel, false);
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.LIGHT) {
            cancelSession(player, serverLevel, true);
            return;
        }

        int currentTick = serverLevel.getServer().getTickCount();
        if (currentTick <= session.lastProcessedTick) {
            return;
        }
        session.lastProcessedTick = currentTick;

        if (session.chargedTicks < MAX_CHARGE_TICKS) {
            FluxConsumptionResult chargeResult = FluxApi.consumeFlux(player, FLUX_CHARGE_TICK_CONTEXT);
            if (chargeResult.succeeded()) {
                session.chargedTicks++;
                session.refundableFlux += chargeResult.refundableAmount();
                syncChargeEntity(serverLevel, session.effectEntityId, session.chargedTicks);
            } else {
                // Out of Flux mid-charge: auto-release if minimum reached, otherwise cancel and refund
                ACTIVE_CHARGES.remove(uuid);
                discardChargeEntity(serverLevel, session.effectEntityId);
                if (session.chargedTicks >= MIN_CHARGE_TICKS) {
                    fireBeam(player, serverLevel, session.chargedTicks);
                } else {
                    refundFlux(player, session.refundableFlux);
                }
            }
        } else {
            // Maximum charge reached: keep ready without draining extra Flux
            syncChargeEntity(serverLevel, session.effectEntityId, MAX_CHARGE_TICKS);
        }
    }

    private static void fireBeam(ServerPlayer player, ServerLevel serverLevel, int effectiveTicks) {
        int clampedTicks = Mth.clamp(effectiveTicks, MIN_CHARGE_TICKS, MAX_CHARGE_TICKS);
        float chargeFraction = (float) (clampedTicks - MIN_CHARGE_TICKS)
                / (float) (MAX_CHARGE_TICKS - MIN_CHARGE_TICKS);
        float damage = Math.min(MAX_DAMAGE, Mth.lerp(chargeFraction, MIN_DAMAGE, MAX_DAMAGE));

        int currentTick = serverLevel.getServer().getTickCount();
        COOLDOWN_UNTIL_TICK.put(player.getUUID(), currentTick + COOLDOWN_TICKS);

        player.swing(InteractionHand.MAIN_HAND, true);

        Vec3 eyePos = player.getEyePosition();
        Vec3 forward = getNormalizedLook(player);
        Vec3 handOrigin = computeCasterHandOrigin(eyePos, forward);
        Vec3 maxEnd = eyePos.add(forward.scale(MAX_RANGE));

        BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                eyePos, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));
        boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
        Vec3 blockStop = hitBlock ? blockHit.getLocation() : maxEnd;

        DamageSource damageSource = serverLevel.damageSources().playerAttack(player);
        AABB searchArea = new AABB(eyePos, blockStop).inflate(1.0);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                serverLevel,
                player,
                eyePos,
                blockStop,
                searchArea,
                entity -> entity != player
                        && entity instanceof LivingEntity living
                        && living.isAlive()
                        && !living.isSpectator()
                        && living.isAttackable()
                        && !living.isInvulnerableTo(serverLevel, damageSource),
                BEAM_HIT_MARGIN
        );

        Vec3 visualEndpoint = blockStop;
        boolean struckEntity = false;
        boolean struckBlock = hitBlock;

        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
            visualEndpoint = entityHit.getLocation();
            struckBlock = false;
            if (target.hurtServer(serverLevel, damageSource, damage)) {
                struckEntity = true;
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOWING_DURATION_TICKS, 0), player);
            }
        }

        if (handOrigin.distanceToSqr(visualEndpoint) < 0.04) {
            handOrigin = eyePos;
        }

        RadiantLanceBeamEffectEntity.spawn(
                serverLevel,
                handOrigin,
                visualEndpoint,
                chargeFraction,
                struckEntity,
                struckBlock,
                serverLevel.getRandom().nextLong()
        );
    }

    private static void cancelSession(ServerPlayer player, ServerLevel level, boolean refundIncomplete) {
        ChargeSession session = ACTIVE_CHARGES.remove(player.getUUID());
        if (session == null) {
            return;
        }
        discardChargeEntity(level, session.effectEntityId);
        if (refundIncomplete && session.refundableFlux > 0.0F) {
            refundFlux(player, session.refundableFlux);
        }
    }

    private static void refundFlux(ServerPlayer player, float amount) {
        if (amount > 0.0F) {
            FluxApi.addFlux(player, amount);
        }
    }

    private static void syncChargeEntity(ServerLevel level, int entityId, int chargeTicks) {
        Entity existing = level.getEntity(entityId);
        if (existing instanceof RadiantLanceChargeEffectEntity chargeEntity) {
            chargeEntity.setChargeTicks(chargeTicks);
        }
    }

    private static void discardChargeEntity(ServerLevel level, int entityId) {
        Entity existing = level.getEntity(entityId);
        if (existing instanceof RadiantLanceChargeEffectEntity chargeEntity) {
            chargeEntity.discard();
        }
    }

    public static Vec3 computeCasterHandOrigin(Vec3 eyePos, Vec3 forward) {
        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();
        return eyePos.add(right.scale(0.28)).add(up.scale(-0.18)).add(forward.scale(0.50));
    }

    private static Vec3 getNormalizedLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6) {
            return Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        }
        return look.normalize();
    }

    public static boolean isCharging(ServerPlayer player) {
        return isCharging(player.getUUID());
    }

    public static boolean isCharging(UUID playerUuid) {
        return ACTIVE_CHARGES.containsKey(playerUuid);
    }

    public static int getCurrentChargeTicks(ServerPlayer player) {
        ChargeSession session = ACTIVE_CHARGES.get(player.getUUID());
        return session == null ? 0 : session.chargedTicks;
    }

    public static int getRemainingCooldownTicks(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        Integer cooldownUntil = COOLDOWN_UNTIL_TICK.get(player.getUUID());
        if (cooldownUntil == null) {
            return 0;
        }
        int currentTick = serverLevel.getServer().getTickCount();
        return Math.max(0, cooldownUntil - currentTick);
    }

    public static void clearCooldown(ServerPlayer player) {
        COOLDOWN_UNTIL_TICK.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        cancelSession(player, serverLevel, false);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        cancelSession(player, serverLevel, false);
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel currentLevel)) {
            return;
        }
        ChargeSession session = ACTIVE_CHARGES.remove(player.getUUID());
        if (session == null) {
            return;
        }
        ServerLevel fromLevel = currentLevel.getServer().getLevel(event.getFrom());
        if (fromLevel != null) {
            discardChargeEntity(fromLevel, session.effectEntityId);
        }
        if (session.refundableFlux > 0.0F) {
            refundFlux(player, session.refundableFlux);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        COOLDOWN_UNTIL_TICK.clear();
        ACTIVE_CHARGES.clear();
    }

    private static final class ChargeSession {
        final int startTick;
        int lastProcessedTick;
        int chargedTicks;
        float refundableFlux;
        final int effectEntityId;

        ChargeSession(int startTick, int lastProcessedTick, int chargedTicks, float refundableFlux, int effectEntityId) {
            this.startTick = startTick;
            this.lastProcessedTick = lastProcessedTick;
            this.chargedTicks = chargedTicks;
            this.refundableFlux = refundableFlux;
            this.effectEntityId = effectEntityId;
        }
    }
}
