package com.anankor.mod.ability;

import com.anankor.mod.anankor;
import com.anankor.mod.flux.FluxApi;
import com.anankor.mod.flux.FluxUsageContext;
import com.anankor.mod.nature.Nature;
import com.anankor.mod.nature.NatureAttachments;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative server-side implementation of the Dark Nature Cursebrand ability.
 * Validates DARK Nature, cooldown, Flux, aiming cone, range, line of sight, and non-stacking
 * rules before branding one target with Weakness I, periodic 1 HP damage pulses every 20 ticks,
 * and a final 2 HP corruption pulse only when the 100-tick curse completes naturally.
 */
@EventBusSubscriber(modid = anankor.MODID)
public final class CursebrandAbility {
    public static final Identifier FLUX_SOURCE_ID = Identifier.fromNamespaceAndPath(anankor.MODID, "cursebrand");
    public static final float FLUX_COST = 14.0F;
    public static final FluxUsageContext FLUX_USAGE_CONTEXT =
            FluxUsageContext.abilityActivation(FLUX_SOURCE_ID, FLUX_COST);
    public static final int COOLDOWN_TICKS = 140;
    public static final double RANGE = 12.0;
    public static final int DURATION_TICKS = 100;
    public static final int PULSE_INTERVAL_TICKS = 20;
    public static final float PULSE_DAMAGE = 1.0F;
    public static final float FINAL_PULSE_DAMAGE = 2.0F;
    public static final int WEAKNESS_AMPLIFIER = 0;

    // ~23 degree half-angle forward aiming cone
    private static final double AIM_CONE_MIN_DOT = 0.92;

    private static final Map<UUID, Integer> COOLDOWN_UNTIL_TICK = new HashMap<>();
    private static final Map<CurseKey, ActiveCurse> ACTIVE_CURSES = new HashMap<>();

    private CursebrandAbility() {
    }

    /**
     * Validates player state, DARK Nature, cooldown, Flux, and an aimed uncursed living target
     * before consuming Flux, starting cooldown, and applying Cursebrand.
     */
    public static void tryActivate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Nature assignedNature = player.getData(NatureAttachments.PLAYER_NATURE).primaryNature().orElse(null);
        if (assignedNature != Nature.DARK) {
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

        LivingEntity target = findValidTarget(serverLevel, player, eyePos, forward, damageSource);
        if (target == null) {
            return;
        }

        CurseKey key = new CurseKey(player.getUUID(), target.getUUID());
        if (ACTIVE_CURSES.containsKey(key)) {
            return;
        }

        if (!FluxApi.consumeFlux(player, FLUX_USAGE_CONTEXT).succeeded()) {
            return;
        }

        COOLDOWN_UNTIL_TICK.put(player.getUUID(), currentTick + COOLDOWN_TICKS);

        player.swing(InteractionHand.MAIN_HAND, true);

        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DURATION_TICKS, WEAKNESS_AMPLIFIER), player);
        CursebrandEffectEntity effect = CursebrandEffectEntity.spawnForTarget(serverLevel, player, target);

        ACTIVE_CURSES.put(
                key,
                new ActiveCurse(
                        player.getUUID(),
                        target.getUUID(),
                        target.getId(),
                        serverLevel.dimension(),
                        effect.getId()
                )
        );
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (ACTIVE_CURSES.isEmpty()) {
            return;
        }

        MinecraftServer server = event.getServer();
        List<Map.Entry<CurseKey, ActiveCurse>> snapshot = new ArrayList<>(ACTIVE_CURSES.entrySet());

        for (Map.Entry<CurseKey, ActiveCurse> entry : snapshot) {
            CurseKey key = entry.getKey();
            ActiveCurse curse = ACTIVE_CURSES.get(key);
            if (curse == null) {
                continue;
            }

            ServerLevel level = server.getLevel(curse.dimension);
            ServerPlayer caster = server.getPlayerList().getPlayer(curse.casterUuid);
            Entity targetEntity = level != null ? level.getEntity(curse.targetEntityId) : null;

            if (level == null
                    || !isCasterValid(caster, level)
                    || !(targetEntity instanceof LivingEntity target)
                    || !isTargetValid(target, level)) {
                interruptCurse(key, level, targetEntity instanceof LivingEntity living ? living : null);
                continue;
            }

            curse.elapsedTicks++;
            syncEffectProgress(level, curse.effectEntityId, curse.elapsedTicks);

            if (curse.elapsedTicks >= DURATION_TICKS) {
                // Natural expiration at 100 ticks: remove first so final pulse death never triggers interrupt cleanup
                ACTIVE_CURSES.remove(key);
                DamageSource damageSource = level.damageSources().playerAttack(caster);
                target.hurtServer(level, damageSource, FINAL_PULSE_DAMAGE);
                triggerFinalDetonation(level, curse.effectEntityId);
            } else if (curse.elapsedTicks % PULSE_INTERVAL_TICKS == 0) {
                DamageSource damageSource = level.damageSources().playerAttack(caster);
                target.hurtServer(level, damageSource, PULSE_DAMAGE);
                if (!target.isAlive() || target.isRemoved()) {
                    interruptCurse(key, level, null);
                } else {
                    triggerPulseFlash(level, curse.effectEntityId);
                }
            }
        }
    }

    private static @Nullable LivingEntity findValidTarget(
            ServerLevel level,
            ServerPlayer caster,
            Vec3 eyePos,
            Vec3 forward,
            DamageSource damageSource
    ) {
        AABB searchArea = caster.getBoundingBox().inflate(RANGE + 1.5);
        List<LivingEntity> nearby = level.getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                candidate -> candidate != caster
                        && candidate.isAlive()
                        && !candidate.isSpectator()
                        && candidate.isAttackable()
                        && !candidate.isInvulnerableTo(level, damageSource)
        );

        List<AimCandidate> candidates = new ArrayList<>();
        UUID casterUuid = caster.getUUID();

        for (LivingEntity candidate : nearby) {
            AABB box = candidate.getBoundingBox();
            Vec3 closestPoint = clampToBox(eyePos, box);
            double minDistSqr = eyePos.distanceToSqr(closestPoint);
            if (minDistSqr > RANGE * RANGE) {
                continue;
            }

            Vec3 center = box.getCenter();
            Vec3 candidateEye = candidate.getEyePosition();
            double dotClosest = computeAimDot(eyePos, forward, closestPoint);
            double dotCenter = computeAimDot(eyePos, forward, center);
            double dotEye = computeAimDot(eyePos, forward, candidateEye);
            double bestDot = Math.max(dotClosest, Math.max(dotCenter, dotEye));

            if (bestDot < AIM_CONE_MIN_DOT) {
                continue;
            }

            if (!hasClearLineOfSight(level, caster, eyePos, center, box)) {
                continue;
            }

            double distance = Math.sqrt(minDistSqr);
            double score = bestDot - (distance / RANGE) * 0.08;
            candidates.add(new AimCandidate(candidate, score));
        }

        candidates.sort(Comparator.comparingDouble(AimCandidate::score).reversed());
        if (candidates.isEmpty()) {
            return null;
        }

        // Prevent stacking: if the primary aimed entity is already cursed by this caster, do not stack
        LivingEntity primary = candidates.get(0).entity();
        if (isCurseActive(casterUuid, primary.getUUID())) {
            return null;
        }
        return primary;
    }

    private static void interruptCurse(CurseKey key, @Nullable ServerLevel level, @Nullable LivingEntity target) {
        ActiveCurse removed = ACTIVE_CURSES.remove(key);
        if (removed == null) {
            return;
        }

        if (level != null) {
            discardEffectEntity(level, removed.effectEntityId);
        }

        if (target != null && target.isAlive() && !hasAnyCurseOnTarget(target.getUUID())) {
            int remaining = Math.max(0, DURATION_TICKS - removed.elapsedTicks);
            MobEffectInstance weakness = target.getEffect(MobEffects.WEAKNESS);
            if (weakness != null && weakness.getAmplifier() == WEAKNESS_AMPLIFIER && weakness.getDuration() <= remaining + 2) {
                target.removeEffect(MobEffects.WEAKNESS);
            }
        }
    }

    private static void clearCursesForCaster(ServerPlayer caster, @Nullable ServerLevel effectLevel) {
        UUID casterUuid = caster.getUUID();
        Iterator<Map.Entry<CurseKey, ActiveCurse>> it = ACTIVE_CURSES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<CurseKey, ActiveCurse> entry = it.next();
            if (!entry.getKey().casterUuid().equals(casterUuid)) {
                continue;
            }
            ActiveCurse curse = entry.getValue();
            it.remove();

            ServerLevel level = effectLevel != null ? effectLevel
                    : (caster.level() instanceof ServerLevel s ? s.getServer().getLevel(curse.dimension) : null);
            if (level != null) {
                discardEffectEntity(level, curse.effectEntityId);
                Entity targetEntity = level.getEntity(curse.targetEntityId);
                if (targetEntity instanceof LivingEntity living && living.isAlive() && !hasAnyCurseOnTarget(living.getUUID())) {
                    int remaining = Math.max(0, DURATION_TICKS - curse.elapsedTicks);
                    MobEffectInstance weakness = living.getEffect(MobEffects.WEAKNESS);
                    if (weakness != null && weakness.getAmplifier() == WEAKNESS_AMPLIFIER && weakness.getDuration() <= remaining + 2) {
                        living.removeEffect(MobEffects.WEAKNESS);
                    }
                }
            }
        }
    }

    private static void clearCursesForTarget(UUID targetUuid, @Nullable ServerLevel effectLevel) {
        Iterator<Map.Entry<CurseKey, ActiveCurse>> it = ACTIVE_CURSES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<CurseKey, ActiveCurse> entry = it.next();
            if (!entry.getKey().targetUuid().equals(targetUuid)) {
                continue;
            }
            ActiveCurse curse = entry.getValue();
            it.remove();
            if (effectLevel != null) {
                discardEffectEntity(effectLevel, curse.effectEntityId);
            }
        }
    }

    private static boolean hasAnyCurseOnTarget(UUID targetUuid) {
        for (CurseKey key : ACTIVE_CURSES.keySet()) {
            if (key.targetUuid().equals(targetUuid)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCasterValid(@Nullable ServerPlayer caster, ServerLevel expectedLevel) {
        return caster != null
                && caster.isAlive()
                && !caster.isSpectator()
                && !caster.isRemoved()
                && caster.level() == expectedLevel;
    }

    private static boolean isTargetValid(LivingEntity target, ServerLevel expectedLevel) {
        return target.isAlive()
                && !target.isSpectator()
                && !target.isRemoved()
                && target.level() == expectedLevel;
    }

    private static void syncEffectProgress(ServerLevel level, int entityId, int elapsedTicks) {
        if (level.getEntity(entityId) instanceof CursebrandEffectEntity effect) {
            effect.setElapsedTicks(elapsedTicks);
        }
    }

    private static void triggerPulseFlash(ServerLevel level, int entityId) {
        if (level.getEntity(entityId) instanceof CursebrandEffectEntity effect) {
            effect.triggerPulseFlash();
        }
    }

    private static void triggerFinalDetonation(ServerLevel level, int entityId) {
        if (level.getEntity(entityId) instanceof CursebrandEffectEntity effect) {
            effect.beginFinalDetonation();
        }
    }

    private static void discardEffectEntity(ServerLevel level, int entityId) {
        if (level.getEntity(entityId) instanceof CursebrandEffectEntity effect) {
            effect.discard();
        }
    }

    private static boolean hasClearLineOfSight(
            ServerLevel level,
            LivingEntity viewer,
            Vec3 from,
            Vec3 center,
            AABB targetBox
    ) {
        if (isSegmentClear(level, viewer, from, center)) {
            return true;
        }
        Vec3 upper = new Vec3(
                (targetBox.minX + targetBox.maxX) * 0.5,
                Mth.lerp(0.82, targetBox.minY, targetBox.maxY),
                (targetBox.minZ + targetBox.maxZ) * 0.5
        );
        return isSegmentClear(level, viewer, from, upper);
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

    private static Vec3 getNormalizedLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6) {
            return Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        }
        return look.normalize();
    }

    public static boolean isCurseActive(UUID casterUuid, UUID targetUuid) {
        return ACTIVE_CURSES.containsKey(new CurseKey(casterUuid, targetUuid));
    }

    public static boolean isActive(ServerPlayer caster) {
        UUID casterUuid = caster.getUUID();
        for (CurseKey key : ACTIVE_CURSES.keySet()) {
            if (key.casterUuid().equals(casterUuid)) {
                return true;
            }
        }
        return false;
    }

    public static int getRemainingActiveTicks(ServerPlayer caster) {
        UUID casterUuid = caster.getUUID();
        int maxRemaining = 0;
        for (Map.Entry<CurseKey, ActiveCurse> entry : ACTIVE_CURSES.entrySet()) {
            if (entry.getKey().casterUuid().equals(casterUuid)) {
                maxRemaining = Math.max(maxRemaining, Math.max(0, DURATION_TICKS - entry.getValue().elapsedTicks));
            }
        }
        return maxRemaining;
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
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            clearCursesForCaster(player, serverLevel);
        }
        clearCursesForTarget(event.getEntity().getUUID(), serverLevel);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel serverLevel) {
            clearCursesForCaster(player, serverLevel);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel currentLevel) {
            ServerLevel fromLevel = currentLevel.getServer().getLevel(event.getFrom());
            clearCursesForCaster(player, fromLevel);
        }
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel serverLevel && event.getEntity() instanceof LivingEntity living) {
            clearCursesForTarget(living.getUUID(), serverLevel);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        COOLDOWN_UNTIL_TICK.clear();
        ACTIVE_CURSES.clear();
    }

    private record AimCandidate(LivingEntity entity, double score) {
    }

    private record CurseKey(UUID casterUuid, UUID targetUuid) {
    }

    private static final class ActiveCurse {
        final UUID casterUuid;
        final UUID targetUuid;
        final int targetEntityId;
        final ResourceKey<Level> dimension;
        final int effectEntityId;
        int elapsedTicks;

        ActiveCurse(
                UUID casterUuid,
                UUID targetUuid,
                int targetEntityId,
                ResourceKey<Level> dimension,
                int effectEntityId
        ) {
            this.casterUuid = casterUuid;
            this.targetUuid = targetUuid;
            this.targetEntityId = targetEntityId;
            this.dimension = dimension;
            this.effectEntityId = effectEntityId;
        }
    }
}
